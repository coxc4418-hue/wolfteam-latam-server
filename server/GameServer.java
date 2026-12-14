/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */

package wtserver;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Timer;
import java.util.TimerTask;
import java.util.logging.Level;
import java.util.logging.Logger;
import wtserver.client.ClientMsg;
import wtserver.client.ServerMsg;
import wtserver.database.GameRules;
import wtserver.database.Users;
import wtserver.database.Users.UserInfo;
import wtserver.server.*;
import wtserver.server.channel.CrestUserInfoAck;
import wtserver.server.channel.EventShopInfoAck;
import wtserver.server.channel.GetPowerUserInfoAck;
import wtserver.server.channel.LoginAck;
import wtserver.server.channel.LogoutAck;
import wtserver.server.channel.SelectCharAck;
import wtserver.server.channel.SnsAccountAck;
import wtserver.server.channel.UdpAddrAck;
import wtserver.server.channel.UdpSuccessAck;
import wtserver.server.channel.UserInfoAck;

/**
 *
 * @author MSI
 */
public class GameServer extends Server {
    
    private ArrayList<Room> rooms;
    
    public GameServer(int port)
    {
        super(port);
        INSTANCE = this;   // single match server; ack builders reach the per-player relay through this
        rooms = new ArrayList<Room>();
        Thread thread = new Thread() {
            public void run() {
                startUdpServer();
            }
        };
        Thread roomsThread = new Thread() {
            public void run() {
                try {
                    while(true)
                    {
                        Thread.sleep(200);   // v1.6.38: was 1 s (time-up and bomb ended 1-2 s late)
                        for (int i = 0; i < rooms.size(); i++) {
                            Room room = rooms.get(i);
                            if (room != null) {
                                try { room.process(); }
                                catch (Exception e) { System.out.println("[ROUND] process error room " + i + ": " + e); }
                            }
                        }
                    }

                    
                }catch(Exception ex)
                {
                    System.out.println(ex.getMessage());
                }
            }
        };
        thread.start();
        roomsThread.start();
    }
    
    public void startUdpServer() {
        try {
            udpSocket = new DatagramSocket(port);
            // Load the LithTech connected-UDP Blowfish schedule (dumped from the client at 0x6AE468).
            // With it we decrypt the client's CONNECT and encrypt a valid CONNECT-ACCEPT.
            try {
                byte[] sched = java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("bf_schedule.bin"));
                matchCrypto = new LTMatchCrypto(sched, true, false);   // LE words, LE block (validated)
                Log.match("[MATCH] loaded bf_schedule.bin (" + sched.length + "B) - connected-UDP crypto ready");
            } catch (Exception e) {
                matchCrypto = null;
                Log.match("[MATCH] bf_schedule.bin NOT loaded (" + e + ") - match packets will only reflect");
            }
            // Second UDP listener on port+1 (40709) = the BOT PEER endpoint (Sec 291). The client keys peers
            // by IP:port and dedups a peer sharing its own relay (40708) -> never CONNECTs. Giving bots a
            // DISTINCT port makes the client fire a real connection-request there; we answer AS the bot from
            // THIS socket (reply must originate from the port the client connected to). Same processUdp/crypto.
            try {
                udpSocket2 = new DatagramSocket(port + 1);
                Thread t2 = new Thread(() -> udpListenLoop(udpSocket2), "udp-botpeer-" + (port + 1));
                t2.setDaemon(true);
                t2.start();
                Log.match("[MATCH] bot-peer UDP listener up on " + (port + 1));
            } catch (Exception e) { Log.match("[MATCH] bot-peer listener bind failed: " + e); }

            // ATLAS: transparent p2p RELAY. Advertise the server's reachable (Hamachi) IP + RELAY_PORT
            // as every REAL peer's endpoint; both clients send their connected-UDP p2p here, and we forward
            // it opaquely to the other player (sending FROM the relay socket so the client sees it arrive
            // from the advertised endpoint). Fixes self-host (loopback) and any case where the two clients
            // can't reach each other directly. Per-connection crypto stays between the clients - we never
            // decrypt. NOTE: single-port relay is correct for 2 players; N>2 would need per-pair ports.
            RELAY_IP = detectRelayIp();
            try {
                relaySocket = new DatagramSocket(RELAY_PORT);          // 0.0.0.0:RELAY_PORT (reachable via Hamachi)
                Thread rt = new Thread(() -> relayLoop(), "udp-relay-" + RELAY_PORT);
                rt.setDaemon(true);
                rt.start();
                Log.match("[RELAY] p2p relay up on " + RELAY_PORT + " advertising peer IP "
                        + ((RELAY_IP)&0xff) + "." + ((RELAY_IP>>8)&0xff) + "." + ((RELAY_IP>>16)&0xff) + "." + ((RELAY_IP>>24)&0xff));
            } catch (Exception e) { Log.match("[RELAY] bind failed on " + RELAY_PORT + ": " + e); }

            // v1.6.31: the clan channel's client does its UDP handshake on the CHANNEL port (like 40707 for the
            // normal ones): same processing, replies from the socket it arrived on.
            final int clanUdp = wtserver.ServerConfig.CLAN_CHANNEL_PORT;
            if (clanUdp > 0 && clanUdp != port && clanUdp != port + 1 && clanUdp != RELAY_PORT) {
                try {
                    final DatagramSocket cu = new DatagramSocket(clanUdp);
                    Thread ct = new Thread(() -> udpListenLoop(cu), "udp-clan-" + clanUdp);
                    ct.setDaemon(true);
                    ct.start();
                    Log.match("[CLAN CHANNEL] UDP listener up on " + clanUdp);
                } catch (Exception e) { Log.match("[CLAN CHANNEL] UDP bind failed on " + clanUdp + ": " + e); }
            }
            udpListenLoop(udpSocket);   // main match relay loop on 40708 (blocks)

        } catch (SocketException ex) {
            System.out.println(ex);
        }
    }

    private void udpListenLoop(DatagramSocket sock) {
        while (true) {
            byte[] receiveData = new byte[2048];
            DatagramPacket receivePacket = new DatagramPacket(receiveData, receiveData.length);
            try {
                sock.receive(receivePacket);
                // Trim to actual received bytes so processUdp sees the real msg.length (not 2048).
                // The type-2 handler has a `msg.length == 16` guard that breaks with a 2048-byte array.
                byte[] trimmed = java.util.Arrays.copyOf(receivePacket.getData(), receivePacket.getLength());
                DatagramPacket pkt = new DatagramPacket(trimmed, trimmed.length,
                        receivePacket.getAddress(), receivePacket.getPort());

                processUdp(pkt, sock);
            } catch (IOException ex) {
                System.out.println(ex);
            }
        }
    }

    @Override
    public void startServer() {
        // v1.6.31: canal de clanes = 2o puerto TCP del MISMO servidor (salas, relay y UDP compartidos)
        final int clanPort = wtserver.ServerConfig.CLAN_CHANNEL_PORT;
        if (clanPort > 0 && clanPort != port) {
            new Thread(() -> {
                try (ServerSocket cs = new ServerSocket(clanPort)) {
                    System.out.println("Clan channel listening on port " + clanPort);
                    while (true) {
                        Socket s2 = cs.accept();
                        Client c2 = new Client(this, s2);
                        c2.clanChannel = true;
                        addClient(c2);
                    }
                } catch (IOException ex) {
                    System.out.println("[CLAN CHANNEL] " + ex);
                }
            }).start();
        }
        try {
            ServerSocket socket = new ServerSocket(port);
            System.out.println("Game Server Started on port " + port);
            while (true) {
                Socket connectionSocket = socket.accept();
                addClient(new Client(this, connectionSocket));
            }
        } catch (IOException ex) {
            System.out.println(ex);
        }
    }
    
    @Override
    public void processMsg(Client client, int msgId, byte buffer [])
    {
        if (msgId >= 0x1700 && msgId <= 0x174B && msgId != ClientMsg.CS_PR_BATTLERESULT_REQ && msgId != 0x1730
                && PrideHandler.handle(client, msgId, buffer)) {
            // clanes (Pride): server/PrideHandler.java
        }else if ((msgId == 0x1A02 || msgId == 0x1A04 || msgId == 0x1A06 || msgId == 0x1A0E || msgId == 0x1748 || msgId == 0x1746) && wtserver.server.GiftHandler.handle(client, msgId, buffer)) {
            // v1.6.48: gift box (REGALOS): server/GiftHandler.java
        }else if (msgId == 0x141E) {
            ItemUseHandler.throwItem(client, buffer);    // v1.6.31: CS_IN_THROWITEM_REQ (borrar item)
        }else if (msgId == 0x141A) {
            ItemUseHandler.handle(client, buffer);       // v1.6.31: CS_IN_USEITEM_REQ (EX items)
        }else if (msgId == ClientMsg.CS_CH_LOGIN_REQ) {
            LoginAck loginAck = new LoginAck(buffer);
            client.setLoginName(loginAck.getLoginName());
            System.out.println("Login Name " + loginAck.getLoginName());
            System.out.println("Login Password: ********");
            byte errorcode = 0;
            Users users = new Users();
            // Use the password the CLIENT actually sent (loginAck.getLoginPassword()), not a hardcoded
            // value. The client transmits the real credentials in the 0x1300 payload; we parse them
            // correctly (LoginAck off-by-one fixed) and authenticate against the DB with them.
            // (No-bypass principle: real password check, not username-only lookup.)
            int user_id = users.getLogin(loginAck.getLoginName(), loginAck.getLoginPassword());
            System.out.println("IP : " + client.getIp() + " User DB ID " + user_id);
            if(user_id <= 0)
                errorcode = 23;
            else if (client.clanChannel && PrideHandler.myPrideById(user_id) <= 0) {
                // v1.6.31: el canal de clanes es solo para jugadores con clan
                System.out.println("[CLAN CHANNEL] " + loginAck.getLoginName() + " rechazado: sin clan");
                errorcode = 23;
            }
            else {
                UserInfo userInfo = users.getUserInfo(user_id);
                client.setUserId(user_id);
                client.setCallsign(userInfo.callsign);
                client.setUserLevel((byte) userInfo.level);
                // (Login-time currency cache omitted: GetGoldCash reads the DB fresh, so no cache needed.)
                // Populate the login ack with the player's REAL data so the 0x1301 carries a valid
                // callsign + stats (the client builds the channel scene from these). Without real,
                // correctly length-prefixed strings the client's wide-string parse overruns and hangs.
                loginAck.setUserData(userInfo.callsign, userInfo.level, userInfo.gp,
                                     userInfo.gold, userInfo.wc, userInfo.cash);
                // Put the user_id at 0x1301 payload[3:7]. The client echoes those 4 bytes into the
                // LAST 4 bytes of its UDP session key, so we match the UDP packet on user_id (the
                // first 2 UDP key bytes are computed client-side - see PROJECT_LOG - so we match on
                // the 4 bytes we control).
                loginAck.setUdpKey(user_id);
            }
            client.write(loginAck.getData(client.getSeqNum(), errorcode, client.getSessionKey()), loginAck.getSize());
            // v1.6.53: NO 0x130D here (1.6.51/1.6.52 sent it right after login and broke matches: 0x130D stops the
            // client's UDP probe, so the server never learned the player's UDP endpoint -> relay drops, no enemy,
            // C114). 0x130D goes only when the probe arrives (Client.UdpAddr) or on the first keepalive, as before.
        }else if (msgId == ClientMsg.CS_CH_UDPADDR_REQ) {
            UdpAddrAck udpAddrAck = new UdpAddrAck();
            client.write(udpAddrAck.getData(client.getSeqNum()), udpAddrAck.getSize());
        }else if (msgId == ClientMsg.CS_CK_UDPSUCCESS_REQ) {
            // 0x1201 UDPSUCCESS_ACK is the match-UDP DESTINATION handoff.
            // We point the client to RELAY_PORT (40710) instead of the bot-peer port (40708).
            // Reason: the relay socket (40710) is the CONFIRMED-REACHABLE UDP endpoint (live logs
            // show [LTNET] QUERY_RESPONSE being sent from it). Using 40708 (bot-peer) would require
            // a separate firewall rule and has proven unreachable in practice. Since relayLoop already
            // calls processUdp() to handle the full LTNet + Blowfish handshake on 40710, we send
            // ALL match-UDP traffic through the single confirmed-open relay port. This fixes C114:
            // the client's match-UDP handshake now completes (QUERY->QUERY_RESP->CONNECT->CONNECT_RESP->
            // BLOWFISH_CONNECT->ACCEPT->PING->PONG), ms is displayed, READY button enables.
            final int   UDP_IP    = client.getAdvertisedIp();   // server's reachable IP for this client
            final int   matchPort = RELAY_PORT;                  // 40710 - confirmed reachable relay port
            final short MATCH_PORT = (short) (((matchPort & 0xff) << 8) | ((matchPort >> 8) & 0xff)); // htons
            UdpSuccessAck udpSuccessAck = new UdpSuccessAck();
            client.write(udpSuccessAck.getData(client.getSeqNum(), UDP_IP, MATCH_PORT, UDP_IP, MATCH_PORT), udpSuccessAck.getSize());
            System.out.println("[UDPBOOT] 0x1200 from " + client.getLoginName()
                    + " -> 0x1201 UDPSUCCESS_ACK (" + client.getAdvertisedIpStr() + ":" + RELAY_PORT + ", global==local)");
        }else if (msgId == ClientMsg.CS_CH_USERINFO_REQ) {
            UserInfoAck userInfoAck = new UserInfoAck(client.getCallsign());
            client.write(userInfoAck.getData(client.getSeqNum(), client), userInfoAck.getSize());
        }else if (msgId == ClientMsg.CS_CH_CRESTUSERINFO_REQ) {
            CrestUserInfoAck crestUserInfoAck = new CrestUserInfoAck();
            client.write(crestUserInfoAck.getData(client.getSeqNum()), crestUserInfoAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_ITEMLIST_REQ) {
            System.out.println("Item List Request");
            ItemListAck itemListAck = new ItemListAck(client.getUserId());
            client.write(itemListAck.getData(client.getSeqNum()), itemListAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_EQUIPLIST_REQ) {
            EquipListAck equipListAck = new EquipListAck();
            client.write(equipListAck.getData(client.getSeqNum(), client.getUserId()), equipListAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_CHARITEMLIST_REQ) {
            CharItemListAck charItemListAck = new CharItemListAck(client.getUserId());
            client.write(charItemListAck.getData(client.getSeqNum()), charItemListAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_CHARINFO_REQ) {
            CharInfoAck charInfoAck = new CharInfoAck(client.getUserId());
            client.write(charInfoAck.getData(client.getSeqNum()), charInfoAck.getSize());
        }else if (msgId == ClientMsg.CS_CH_GETPOWERUSERINFO_REQ) {
            GetPowerUserInfoAck getPowerUserInfoAck = new GetPowerUserInfoAck(client.getUserId());
            client.chatColor = getPowerUserInfoAck.chatColor();   // v1.6.36
            client.chatAdorn = getPowerUserInfoAck.chatAdorn();
            client.write(getPowerUserInfoAck.getData(client.getSeqNum()), getPowerUserInfoAck.getSize());
        }else if (msgId == ClientMsg.CS_CH_SELECTCHAR_REQ) {
            SelectCharAck selectCharAck = new SelectCharAck();
            client.write(selectCharAck.getData(client.getSeqNum(), client.getAdvertisedIpBytes()), selectCharAck.getSize());
        }else if (msgId == ClientMsg.CS_FD_CRM_POPUP_REQ) {
            PopUpAck popUpAck = new PopUpAck();
            client.write(popUpAck.getData(client.getSeqNum()), popUpAck.getSize());
        }else if (msgId == ClientMsg.CS_FD_FIELDLIST_REQ) {
            FieldListAck fieldListAck = new FieldListAck(rooms);
            client.write(fieldListAck.getData(client.getSeqNum()), fieldListAck.getSize());
        }else if (msgId == ClientMsg.CS_CN_ADVERTALL_REQ) {
            ChannelCharsAck channelCharsAck = new ChannelCharsAck();
            client.write(channelCharsAck.getData(client.getSeqNum(), getChannelUsers()), channelCharsAck.getSize());
            AdvertAllAck advertAllAck = new AdvertAllAck();
            client.write(advertAllAck.getData(client.getSeqNum()), advertAllAck.getSize());
        }else if (msgId == ClientMsg.CS_CN_CHANGESHEET_REQ) {
            ChangeSheetAck changeSheetAck = new ChangeSheetAck(buffer);
            client.write(changeSheetAck.getData(client.getSeqNum()), changeSheetAck.getSize());
        }else if (msgId == ClientMsg.CS_CH_CHAT_REQ) {
            ChannelChatAck channelChatAck = new ChannelChatAck(buffer, client.getDisplayName(), client.chatColor, client.chatAdorn);   // v1.6.36: apodo
            int n = client.getRoomNumber();
            final Room gmRoom = n == -1 ? null : getRoomWithNumber((short) n);
            // v1.6.31: GM commands (/aviso, /kick, /ban, /oro...) and "autowin" only for GM accounts
            if ("muerto_test".equals(channelChatAck.getText().trim()) && gmRoom != null
                    && (wtserver.server.PowerItemResolver.isGm(client.getUserId()) || new java.io.File("test_autowin_" + client.getLoginName()).exists())) {
                gmRoom.forceDead(client);   // v1.6.49: prueba de "entrar muerto"
                return;
            }
            if (GmCommands.handle(this, client, channelChatAck.getText(),
                    gmRoom == null ? null : () -> gmRoom.endRound(client.getRoomTeam(), true)))
                return;
            // v1.6.48: clan chat. CShell 0x342d84eb picks the type from the chat mode: all -> 0 (2 when dead),
            // team -> 1 (3 when dead), clan -> 5, whisper -> 6. Type 5 went to the whole room / lobby;
            // now only to the online players of the sender's clan (lobby or match), wherever they are.
            if (channelChatAck.getType() == 5) {
                String pride = client.getPrideName();
                ArrayList<Client> all = getClientList();
                for (int i = 0; i < all.size(); i++) {
                    Client u = all.get(i);
                    if (u == null) continue;
                    boolean same = u == client || (pride != null && !pride.isEmpty() && pride.equals(u.getPrideName()));
                    if (same) try { u.write(channelChatAck.getData(u.getSeqNum()), channelChatAck.getSize()); } catch (Exception ignored) { }
                }
                return;
            }
            if(n == -1)
                writeToChannel(channelChatAck);
            else {
                Room room = getRoomWithNumber((short) n);
                if(room != null)
                {
                    byte ct = channelChatAck.getType();
                    if (ct == 1 || ct == 3) {   // v1.6.48: also in the waiting room
                        // v1.6.36: team chat (type 1) only to the sender's team
                        // v1.6.46: a dead / frozen player's team chat is type 3 (CShell 0x342d8537: 1 alive,
                        // 3 dead) and went to everybody -> the enemy team read the green messages.
                        for (Client u : room.getUsers())
                            if (u.getRoomTeam() == client.getRoomTeam())
                                u.write(channelChatAck.getData(u.getSeqNum()), channelChatAck.getSize());
                    } else {
                        room.write(channelChatAck);
                    }
                }
            }
            //client.write(channelChatAck.getData(client.getSeqNum()), channelChatAck.getSize());
        }else if (msgId == ClientMsg.CS_FD_CREATE_REQ) {
            // dump the full CREATE payload so we can diff plain-Deathmatch vs AI-Deathmatch and find the AI flag
            if (buffer != null) {
                StringBuilder cd = new StringBuilder();
                for (byte b : buffer) cd.append(String.format("%02x ", b & 0xff));
                System.out.println("[CREATE payload " + buffer.length + "B] " + cd.toString().trim());
            }
            // v1.6.27: modes/maps switched off in the panel are replaced before the room exists
            byte[] original = buffer == null ? null : buffer.clone();
            String rulesMsg = GameRules.enforce(buffer);
            CreateAck createAck = new CreateAck(buffer);
            client.write(createAck.getData(client.getSeqNum()), createAck.getSize());
            Room room = createRoom(createAck);
            room.addUser(client);
            client.setRoomNumber(room.getRoomNumber());
            RoomCharsAck charsAck = new RoomCharsAck();
            RECIPIENT.set(client);
            try { client.write(charsAck.getData(client.getSeqNum(), room), charsAck.getSize()); }
            finally { RECIPIENT.remove(); }
            if (rulesMsg != null && original != null) {
                // the creator's screen still shows what it picked: push the corrected rules to it
                ChangeRuleAck fix = new ChangeRuleAck(buffer.clone());
                client.write(fix.getData(client.getSeqNum()), fix.getSize());
                ChannelChatAck note = new ChannelChatAck("SERVIDOR", rulesMsg, true);
                client.write(note.getData(client.getSeqNum()), note.getSize());
            }
            FieldListAck fieldListAck = new FieldListAck(rooms);
            client.write(fieldListAck.getData(client.getSeqNum()), fieldListAck.getSize());
            writeToChannel(fieldListAck);
        }else if (msgId == ClientMsg.CS_FD_UDPSTART_REQ) {
            short n = client.getRoomNumber();
            Room room = getRoomWithNumber(n);
            if(room != null)
            {
                UdpStartAck udpStartAck = new UdpStartAck(room.getUserSlot(client));
                room.write(udpStartAck);
            }else System.out.println("CS_FD_UDPSTART_REQ Room is Null " + n);
        }else if (msgId == ClientMsg.CS_FD_INITFIELD_REQ) {
            // INITFIELD (0x165C) is a POST-start field-load step, NOT the start trigger.
            // Ghidra (FUN_3423e530): the client's 0x165D handler is a header-only no-op, so a
            // bare InitFieldAck is correct. The start is CLIENT-DRIVEN: client sends STARTGAME_REQ
            // (0x1618, bare) -> server replies 0x1619 (handled below). The old auto-start-on-INITFIELD
            // was inverted (it would double-fire StartGameAck + fight the real host->start->load order),
            // so it's removed. Reply header-only 0x165D only.
            System.out.println("Init Field");
            InitFieldAck initFieldAck = new InitFieldAck();
            client.write(initFieldAck.getData(client.getSeqNum()), initFieldAck.getSize());
        }else if (msgId == ClientMsg.CS_FD_ADD_AISLOT_REQ) {
            // REQ (0x1674) is [AI type][client-local value][difficulty][requested team].
            // logs15 proves byte 3 changes 1/2 with the selected team panel;
            // byte 2 remains the difficulty index. Preserve the requested side.
            if (!ServerConfig.AI_BOTS) {   // v1.6.28: AI rooms disabled (room.ai_bots=0)
                System.out.println("[AI] bots desactivados: pedido ignorado de " + client.getLoginName());
                return;
            }
            int nameIdx = (buffer != null && buffer.length > 0) ? (buffer[0] & 0xff) : 1;
            int difficulty = (buffer != null && buffer.length > 2) ? (buffer[2] & 0xff) : 1;
            int requestedTeam = (buffer != null && buffer.length > 3) ? (buffer[3] & 0xff) : 0;
            short rn = client.getRoomNumber();
            Room aroom = getRoomWithNumber(rn);
            // Sec 280: roster-only seating WORKS - bots land at distinct slots 1,2 (Binary-confirmed) and are
            // VISIBLE, but render as PLAYERS not AI. The 0x1675 only added the "is-AI" tag (and its widget
            // path piled them), so it stays SUPPRESSED. Remaining gap = mark the roster entry as an AI bot
            // (flag in the RoomCharsAck record - Binary to name it: the role byte #1 / a per-user flag).
            StringBuilder _rq = new StringBuilder();
            if (buffer != null) for (int i = 0; i < buffer.length; i++) _rq.append(String.format("%02x ", buffer[i] & 0xff));
            System.out.println("[AI] ADD_AISLOT req requestedTeam=" + requestedTeam + " type=" + nameIdx
                    + " difficulty=" + difficulty
                    + " | REQ(" + (buffer == null ? 0 : buffer.length) + ")=" + _rq.toString().trim()
                    + " | 0x1675 suppressed - seating via roster (bots seat at distinct slots as players)");
            if (aroom != null) {
                // Adding an AI bot means this MUST be an AI-Deathmatch room, not WolfHunt. If the room's base
                // mode is anything else (esp. WolfHunt 0x80), the client runs the wrong rules -> "need 4 ready",
                // no teams, AI hardcoded to the enemy side. Force base=Deathmatch (0x02) + AI flag (0x040000).
                if (BOT_FORCE_AIDM_MODE) {
                    int _old = aroom.mode;
                    aroom.mode = (aroom.mode & ~0xFF) | 0x02 | 0x040000;   // DM base + AI flag = 0x..040202
                    if (aroom.mode != _old)
                        System.out.println("[MODE] AI bot added -> forced room to AI-Deathmatch 0x"
                                + Integer.toHexString(aroom.mode) + " (was 0x" + Integer.toHexString(_old)
                                + ", Wolfhunt=" + aroom.isWolfhunt() + ")");
                }
                // Team ownership follows the clicked panel exactly. Capacity
                // checks remain in Room.addBot; no forced balancing is used.
                int teamOneCount = 0;
                int teamTwoCount = 0;
                if (aroom.users != null) {
                    for (Client u : aroom.users) {
                        if (u == null) continue;
                        if (u.getRoomTeam() == 1) {
                            teamOneCount++;
                        } else if (u.getRoomTeam() == 2) {
                            teamTwoCount++;
                        }
                    }
                }
                byte serverTeam;
                // Balance the bots themselves rather than repeatedly
                // compensating for the host. With one red host, total-count
                // balancing picked blue twice (0/1 then 1/1). This alternates
                // bot sides deterministically: blue, red, blue, red …
                if (requestedTeam != 1 && requestedTeam != 2) {
                    System.out.println("[AI] rejected invalid requested team=" + requestedTeam);
                    return;
                }
                serverTeam = (byte) requestedTeam;
                System.out.println("[AI] team decision requestByte=" + requestedTeam
                        + " counts blue/red=" + teamOneCount + "/" + teamTwoCount
                        + " -> serverTeam=" + serverTeam);
                if (BOT_FORCE_TEAM >= 0) {   // test lever: make the team vary to map team->color
                    serverTeam = (byte) BOT_FORCE_TEAM;
                    System.out.println("[AI] BOT_FORCE_TEAM: overriding serverTeam -> " + serverTeam
                                       + " (mapping team value to rendered color)");
                }
                // Sec 296 TEST: field read showed 2 bots byte-identical except slot (both nameIdx=5) -> only 1
                // body paints. Hypothesis: the AI body builder buckets by TYPE (nameIdx), so same-type bots
                // collapse. Force a DISTINCT nameIdx per bot to test distinct-type -> distinct-body. UI is
                // auth-locked to easy, but the client seats whatever nameIdx the ACK carries (no auth re-check
                // on the response). REVERT: change testNameIdx back to nameIdx in both addBot + AddAISlotAck.
                int botCount = 0;
                if (aroom.users != null) for (Client u : aroom.users) if (u != null && u.isBot()) botCount++;
                int testNameIdx = nameIdx;   // REVERTED Sec 296: echo the client's exact nameIdx. It's already the human-easy entry the UI sent; + botCount pushed it past the name table (7,8..) -> blank AI (no name/type/difficulty).
                Client bot = aroom.addBot(serverTeam, testNameIdx);
                if (bot != null) {
                    // AI ACK uses a compact bool: 1=blue, 0=red. Earlier
                    // inversion sent blue as 0 and rendered it red.
                    int aiWireTeam = (serverTeam == 1) ? 1 : 0;
                    // Sec 294: use the SAME proven path real players use on join - broadcast the FULL roster
                    // (0x1605 RoomCharsAck). The additive 0x1607 (EnterSeatAck) double-dispatched on the client
                    // (one frame -> TWO roster entries, Binary-confirmed) AND read its block at the wrong offset
                    // for the additive parser (FUN_3418b9b0). The full RoomCharsAck is single-dispatch
                    // (FUN_3418f8f0 -> FUN_3418f2c0 per entry), puts the connection block right after the 3 name
                    // strings (the layout the host's block dumped correctly from: 0100007F:706F), and its tail
                    // FUN_3418e680(0) loops the roster and connects EVERY peer incl the bot (127.0.0.1:40709)
                    // via FUN_3415e120. Real players survive this same 0x1605 on join, so an existing client does too.
                    // NATIVE 0x1675 AI-slot add (parser-confirmed: FUN_342413c0 -> FUN_3418e4e0). Fires the
                    // client's AI path: names the AI from its string table by nameIdx (rec+0x70) and runs the AI
                    // widget updates. Real players keep using 0x1605 on join - untouched.
                    // REVERT if a bot fails to seat: RoomCharsAck ca = new RoomCharsAck(); aroom.write(ca);
                    // difficulty 1 = EASY (UI is auth-locked to easy). botNumber = botCount+1 so names are "AI EASY 1", "AI EASY 2", ...
                    // FLAG-HYBRID (Atlas SLOT_TRACE): scoreboard is sessionId-keyed, bot sessionId reaches the
                    // client as 0 (0x1675 has no id field) -> 2 unmerged rows. Broadcast the FULL roster FIRST
                    // so the bot enters the sessionId-keyed roster with its real distinct id (getSessionId,
                    // 0x8E0+seed) -> rows merge to ONE. Then fire 0x1675 LAST to stamp the AI-type (rec+0x70) so
                    // the render stays local-AI. Toggle: GameServer.BOT_SEAT_MODE.
                    // ROSTER (0x1605): identity object. Sent in modes 1 (AI_PLUS_ROSTER) and 2 (ROSTER_ONLY).
                    if (BOT_SEAT_MODE == 1 || BOT_SEAT_MODE == 2) {
                        RoomCharsAck botIdentityRoster = new RoomCharsAck();
                        aroom.write(botIdentityRoster);   // 0x1605 full roster -> bot seated as an identity player
                        System.out.println("[AI] seat: roster (0x1605) for bot '" + bot.getLoginName()
                                + "' sessionId 0x" + Integer.toHexString(bot.getSessionId() & 0xffff)
                                + " slot " + bot.getRoomSlot() + " team " + bot.getRoomTeam());
                    }
                    // AI-SLOT (0x1675): the AI/widget object. Sent in modes 0 (AI_ONLY) and 1 (AI_PLUS_ROSTER).
                    // Mode 2 (ROSTER_ONLY) drops it -> only ONE object -> no duplicate (server-puppet foundation).
                    if (BOT_SEAT_MODE == 0 || BOT_SEAT_MODE == 1) {
                        // Byte 0 of 0x1674 is the client's selected AI type/name index.  Returning
                        // a hard-coded 1 here turned every selection into AI EASY and discarded the
                        // chosen human/wolf and difficulty variant.
                        AddAISlotAck aiAck = new AddAISlotAck((byte) bot.getRoomSlot(), (byte) aiWireTeam,
                                (byte) testNameIdx, (byte) (botCount + 1));
                        aroom.write(aiAck);
                        System.out.println("[AI] native 0x1675 AI-slot add for bot '" + bot.getLoginName()
                                + "' @ slot " + bot.getRoomSlot() + " nameIdx=" + testNameIdx
                                + " (base=" + nameIdx + " botIdx=" + botCount + ") team=" + aiWireTeam
                                + " [serverTeam=" + serverTeam + ", counts=" + teamOneCount + "/" + teamTwoCount + "]");
                    }
                    System.out.println("[AI] seat mode=" + BOT_SEAT_MODE
                            + (BOT_SEAT_MODE == 2 ? " (ROSTER_ONLY / server-puppet foundation - one object)"
                             : BOT_SEAT_MODE == 1 ? " (AI_PLUS_ROSTER - two objects, expect duplicate)"
                             : " (AI_ONLY - original)"));
                    // History (Sec 294/295): firing additive 0x1607 double-dispatched AND flipped to player
                    // render. We use single-dispatch 0x1605 instead, and ROSTER_ONLY drops 0x1675 entirely so
                    // there is only one object to begin with. Do NOT use 0x1607 for bots.
                }
            }
        }else if (msgId == ClientMsg.CS_FD_CHANGERULE_REQ) {
            short n = client.getRoomNumber();
            Room room = getRoomWithNumber(n);
            if (room != null) {
                String rulesMsg = GameRules.enforce(buffer);   // v1.6.27: panel's active modes/maps
                ChangeRuleAck changeRuleAck = new ChangeRuleAck(buffer);
                room.write(changeRuleAck);
                if (rulesMsg != null) room.write(new ChannelChatAck("SERVIDOR", rulesMsg, true));
                room.title = changeRuleAck.getRoomTitle();
                room.password = changeRuleAck.getRoomPassword();
                room.map = changeRuleAck.getMap();
                room.time = changeRuleAck.getTime();
                room.wins = changeRuleAck.getWins();
                room.points = changeRuleAck.getPoints();
                room.mode = changeRuleAck.getMode();   // v1.6.40: full u32 (sniper/pistol/knife/grenade sub-modes)   // ATLAS: preserve upper bytes (AI-DM flag 0x040000) - was masking to 0xFF and stripping it
                System.out.println("[MODE] ChangeRule -> room mode now 0x" + Integer.toHexString(room.mode)
                        + " lowByte=0x" + Integer.toHexString(room.mode & 0xFF) + " (0x80=WolfHunt) Wolfhunt="
                        + room.isWolfhunt() + " AiDeathMatch=" + room.isAiDeathMatch());
                room.roomCapacity = changeRuleAck.getCapacity();
            }
        }else if (msgId == ClientMsg.CS_FD_STARTGAME_REQ) {
            System.out.println("Start Game");
            StartGameAck startGameAck = new StartGameAck();
            //client.write(startGameAck.getData(client.getSeqNum()), startGameAck.getSize());
            short n = client.getRoomNumber();
            Room room = getRoomWithNumber(n);
            if(room != null)
            {
            client.setRoomSlotStatus((byte)1);
                if (room.gameStarted) {
                    // v1.6.36: a player who ENTERED a room whose match is running (room.late_join=1) presses
                    // START: only HE loads the map (the others are already playing; broadcasting this made
                    // every client restart its loading). Then UDPREADY -> EnterGameAck and STARTROUND_REQ
                    // (which no longer restarts the round clock) put him in the running round.
                    startGameAck.setRoomData(room.map, (byte) room.mode);
                    client.write(startGameAck.getData(client.getSeqNum()), startGameAck.getSize());
                    System.out.println("[LATEJOIN] " + client.getLoginName() + " entra a la partida en curso de la sala " + n);
                    client.lateJoin = true;
                    return;
                }
                boolean hasBothTeams = room.getTeamCount((byte)1) > 0 && room.getTeamCount((byte)2) > 0;
                // v1.6.28: no match without an opponent (before, a lone player could start and play alone)
                // v1.6.48: only a GM may start without an opponent (to show the maps); everybody else needs a rival
                if (!hasBothTeams && !wtserver.server.PowerItemResolver.isGm(client.getUserId()) && !new java.io.File("test_autowin_" + client.getLoginName()).exists()) {
                    startGameAck.setErrorCode(StartGameAck.ATLEAST_2_READY);
                    client.write(startGameAck.getData(client.getSeqNum()), startGameAck.getSize());
                    client.setRoomSlotStatus((byte)0);
                    System.out.println("[START] rechazado: falta un rival en la sala " + n);
                } else if (hasBothTeams && (room.getTeamReadyCount((byte)1) < 1 || room.getTeamReadyCount((byte)2) < 1)) {
                    startGameAck.setErrorCode(StartGameAck.ATLEAST_2_READY);
                    client.write(startGameAck.getData(client.getSeqNum()), startGameAck.getSize());
                    client.setRoomSlotStatus((byte)0);
                } else {
                    room.startGame();
                    startGameAck.setRoomData(room.map, (byte) room.mode);
                    room.write(startGameAck);
                }

            }else System.out.println("CS_FD_STARTGAME_REQ Room is Null " + n);
        }else if (msgId == ClientMsg.CS_FD_STARTROUND_REQ) {
            System.out.println("Start Round");
            short n = client.getRoomNumber();
            Room room = getRoomWithNumber(n);
            if(room != null)
            {
                // v1.6.36: every player sends STARTROUND_REQ when HIS loading ends; each one used to restart the
                // server round clock, so a player loading 1 minute late made the round end 1 minute after the
                // clients' timer reached 0 (Conquest "pasa como un minuto"). Only the first one starts it.
                // v1.6.38: Ice Hold / Destruction have no respawn. A player who joins a round that is already running
                // waits (frozen, counted as dead) until the next round: no STARTROUND_ACK/SpawnAck for him now;
                // RESTARTROUND brings him in with everybody else. Before, he spawned alive in his base.
                if (client.lateJoin && room.roundStarted && (room.isIceHold() || room.isDestruction())
                        && System.currentTimeMillis() - room.roundTime > 5000L && ServerConfig.LATE_WAIT) {
                    client.lateJoin = false;
                    client.inMatch = false;
                    client.setRoomSlotStatus((byte) 4);
                    room.write(new ChangeSlotStatus(room.getUserSlot(client), (byte) 4));
                    if (!room.deadList.contains(client)) room.deadList.add(client);
                    System.out.println("[LATEJOIN] " + client.getLoginName() + " espera congelado a la proxima ronda (sala " + n + ")");
                    return;
                }
                // v1.6.49: Ice Hold / Destruction: the late joiner spawns like everybody (the client needs it) and
                // 3 s later the server declares him dead -> he watches until the next round.
                final boolean lateDead = client.lateJoin && room.roundStarted && (room.isIceHold() || room.isDestruction())
                        && System.currentTimeMillis() - room.roundTime > 5000L;
                client.lateJoin = false;
                // v1.6.50: only players who play this round count for Ice Hold / Destruction (alive / all frozen)
                client.inMatch = !lateDead;
                if (lateDead) {
                    final Room lr = room; final Client lc = client;
                    new java.util.Timer(true).schedule(new java.util.TimerTask() { public void run() {
                        try { if (lr.roundStarted && lc.getRoomNumber() == lr.roomNumber) lr.forceDead(lc); } catch (Exception e) { System.out.println("[LATEJOIN] " + e); }
                    }}, 3000);
                }
                if (!room.roundStarted) room.startRound();
                StartRoundAck startRoundAck = new StartRoundAck(room.getRoundNumber(), room.getCurrentTime());
                ChangeSlotStatus changeSlotStatus = new ChangeSlotStatus(room.getUserSlot(client), (byte)4);
                client.setRoomSlotStatus((byte)4);
                room.write(changeSlotStatus);
                client.write(startRoundAck.getData(client.getSeqNum()), startRoundAck.getSize());
                // Spawn the requesting player with a VALID character so it gets a model + HP (fixes the
                // in-field 0-HP / can't-move bug). The client's spawn handler (Ghidra FUN_3423a4c0) reads
                // the char id at payload[0x12]; char id 0 -> disabled char (validity -1) -> 0 HP. Broadcast
                // this player's spawn to the whole room; each client's own STARTROUND_REQ covers itself, so
                // everyone ends up spawned for everyone (no N^2 fan-out).
                // v1: team-default char (guaranteed valid, matches the roster block). TODO: swap to
                // getCharSlots(client.getUserId()) for the player's real saved per-slot character once the
                // spawn message + msgId (0x1443 family) is confirmed live.
                // TEAM MAPPING FIX (monke observed live): the char sent to team 1 showed up on the BLUE
                // side and team 2 on RED -> so team 1 = BLUE, team 2 = RED (my earlier red/blue labels were
                // inverted). Chars are faction-locked, so the inverted mapping handed RED a blue-only char
                // (30005) -> faction reject -> no char -> 0 HP. Correct mapping: team1->30005 (Blue Basic),
                // team2->30006 (Red Basic).
                // Roster and SpawnAck must resolve the same persisted selection.
                // Picking the first faction match here made arbitrary characters
                // appear hardcoded whenever the inventory contained several skins.
                short spawnCharId = CharacterResolver.resolve(client.getUserId(), client.getRoomTeam());
                // v1.6.38 (checked in game): the local player always spawns in his own client whatever the server sends
                // (SpawnAck only shows him to the others, PLAYERDEAD_ACK only updates the score), so a player joining a
                // running Ice Hold round cannot be put frozen in his base from the server. He spawns alive as before.
                SpawnAck spawnAck = new SpawnAck((byte) room.getRoomMaster(), (byte) client.getRoomSlot(), spawnCharId);
                room.write(spawnAck);
                System.out.println("[SPAWN] user=" + client.getUserId() + " slot=" + client.getRoomSlot()
                                   + " team=" + client.getRoomTeam() + " (1=blue,2=red)"
                                   + " -> selected char=" + spawnCharId + " msgId=0x"
                                   + Integer.toHexString(SpawnAck.SPAWN_MSGID & 0xffff));
                // Spawn the AI bots (once per round) - they can't send their own STARTROUND_REQ. Safe now
                // that SpawnAck's +8 result byte is 0 (Sec 283); previously the bot's slot landed on +8 -> 4001.
                room.spawnBots();
            }else System.out.println("CS_FD_STARTROUND_REQ Room is Null " + n);
        }else if (msgId == ClientMsg.CS_FD_UDPREADY_REQ) {
            System.out.println("Getting Ready");
            short n = client.getRoomNumber();
            Room room = getRoomWithNumber(n);
            if(room != null)
            {
                UdpReadyAck udpReadyAck = new UdpReadyAck(room.getUserSlot(client), buffer);
                room.write(udpReadyAck);
                client.setRoomSlotStatus(udpReadyAck.userReady());
                if (room.gameStarted) {
                    EnterGameAck enterGameAck = new EnterGameAck((byte) client.getRoomSlot(), client.getRoomTeam(), client.getRoomTeamSlot());
                    room.write(enterGameAck);
                    client.setRoomSlotStatus((byte) 3);
                }
            }else System.out.println("CS_FD_UDPREADY_REQ Room is Null " + n);
        }else if (msgId == ClientMsg.CS_FD_ENTERGAME_REQ) {
            System.out.println("Enter Game");
            short n = client.getRoomNumber();
            Room room = getRoomWithNumber(n);
            if(room != null)
            {
                EnterGameAck enterGameAck = new EnterGameAck((byte)client.getRoomSlot(), client.getRoomTeam(), client.getRoomTeamSlot());
                room.write(enterGameAck);
                client.setRoomSlotStatus((byte)3);
            }else System.out.println("CS_FD_ENTERGAME_REQ Room is Null " + n);
        }else if (msgId == ClientMsg.CS_FD_CHANGETEAM_REQ) {
            short n = client.getRoomNumber();
            Room room = getRoomWithNumber(n);
            if(room != null)
            {
                room.changeTeam(client);
                ChangeTeamAck changeTeamAck = new ChangeTeamAck((byte)client.getRoomSlot(), client.getRoomTeam(), client.getRoomTeamSlot());
                //client.write(changeTeamAck.getData(client.getSeqNum()), changeTeamAck.getSize());
                room.write(changeTeamAck);
                // v1.6.28: refresh the roster (same message a join sends) so the ability slots - bag model
                // and bag light colour - follow the NEW team (they were computed for the old one).
                room.write(new RoomCharsAck());
            }
        }else if (msgId == ClientMsg.CS_IN_BUYNOW_ITEMLIST_REQ) {
            BuyNowItemListAck buyNowItemListAck = new BuyNowItemListAck();
            client.write(buyNowItemListAck.getData(client.getSeqNum()), buyNowItemListAck.getSize());
            BoxHandler.flushUsed(client);                // v1.6.33: back in the lobby -> drop used boxes from the list
        }else if (msgId == ClientMsg.CS_CH_SNSACCOUNT_REQ) {
            SnsAccountAck snsAccountAck = new SnsAccountAck();
            client.write(snsAccountAck.getData(client.getSeqNum()), snsAccountAck.getSize());
        }else if (msgId == ClientMsg.CS_CH_EVENTSHOPINFO_REQ) {
            EventShopInfoAck eventShopInfoAck = new EventShopInfoAck();
            client.write(eventShopInfoAck.getData(client.getSeqNum()), eventShopInfoAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_ITEM_LIMITED_REQ) {
            ItemLimitedAck itemLimitedAck = new ItemLimitedAck();
            client.write(itemLimitedAck.getData(client.getSeqNum()), itemLimitedAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_PACKAGE_ITEM_LIST_REQ) {
            PackageItemListAck packageItemListAck = new PackageItemListAck();
            client.write(packageItemListAck.getData(client.getSeqNum()), packageItemListAck.getSize());
        }else if (msgId == ClientMsg.CS_CH_GETMACROMESSAGE_REQ) {
            GetMacroMessageAck getMacroMessageAck = new GetMacroMessageAck();
            client.write(getMacroMessageAck.getData(client.getSeqNum()), getMacroMessageAck.getSize());
        }else if (msgId == ClientMsg.CS_CH_GETEVENTGOLDINFO_REQ) {
            GetEventGoldInfoAck getEventGoldInfoAck = new GetEventGoldInfoAck();
            client.write(getEventGoldInfoAck.getData(client.getSeqNum()), getEventGoldInfoAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_ITEMPRICE_VERSION_REQ) {
            java.util.List<Integer> hiddenNow;
            try { hiddenNow = new Users().getHiddenShopCodes(); }
            catch (Exception e) { hiddenNow = new java.util.ArrayList<Integer>(); }
            // shop.price_version (server.properties):
            //   legacy  (DEFAULT) = v1.6.6/v1.6.9 bytes 01 00 54 57: lobby works (proven), the client
            //                       may show a dismissable "S01" box.
            //   noreply           = do not answer 0x1440 at all (test: no S01 box).
            //   original          = RESULT 0 + version: the client then requests 0x143E and the lobby
            //                       froze on this setup (v1.6.8-v1.6.13). Not recommended.
            if ("noreply".equals(wtserver.ServerConfig.SHOP_PRICE_MODE)) {
                System.out.println("[SHOP] 0x1440 from " + client.getLoginName() + " -> no reply (noreply mode)");
            } else {
                ItemPriceVersionAck itemPriceVersionAck = new ItemPriceVersionAck(ItemPriceVersionAck.versionFor(hiddenNow));
                client.write(itemPriceVersionAck.getData(client.getSeqNum()), itemPriceVersionAck.getSize());
            }
        }else if (msgId == ClientMsg.CS_PR_BATTLERESULT_REQ) {
            PrideBattleResultAck prideBattleResultAck = new PrideBattleResultAck(PrideHandler.myPride(client));
            client.write(prideBattleResultAck.getData(client.getSeqNum()), prideBattleResultAck.getSize());
        }else if (msgId == 0x1608) {   // v1.6.49: CS_FD_QUICKENTER_REQ (boton entrada rapida): primera sala abierta, sin clave y sin empezar
            Room best = null;
            for (Room r : new ArrayList<Room>(rooms))
                if (r != null && r.isOpen && !r.isFull() && !r.gameStarted && !r.roundStarted
                        && (r.password == null || r.password.isEmpty())
                        && (best == null || r.getUsers().size() > best.getUsers().size())) best = r;
            System.out.println("[QUICKENTER] " + client.getLoginName() + " -> " + (best == null ? "sin salas libres" : "sala " + best.roomNumber));
            if (best == null) {
                EnterAck none = new EnterAck(new byte[]{(byte) 0xff, (byte) 0xff});
                client.write(none.getData(client.getSeqNum(), client, EnterAck.DOES_NOT_EXIST), none.getSize());
            } else {
                processMsg(client, ClientMsg.CS_FD_ENTER_REQ, new byte[]{(byte) best.roomNumber, (byte) (best.roomNumber >> 8), 0, 0});
            }
        }else if (msgId == 0x1522) {   // v1.6.49: CS_CN_INVITEUSERLIST_REQ -> 0x1523 [u8 n] n x {u8 level, u32 id, wstr nick} (CShell 0x342212e0)
            java.util.List<Client> free = new java.util.ArrayList<>();
            for (Client x : new ArrayList<Client>(getClientList()))
                if (x != null && x != client && !x.isBot() && x.getRoomNumber() == -1 && x.getCallsign() != null) free.add(x);
            if (free.size() > 40) free = free.subList(0, 40);
            wtserver.server.PrideHandler.Pkt p = new wtserver.server.PrideHandler.Pkt(0x1523, 0).b(free.size());
            for (Client x : free) {
                String nk = x.getCallsign(); if (nk.length() > 11) nk = nk.substring(0, 11);
                p.b(x.getUserLevel()).i(x.getUserId()).w(nk);
            }
            p.send(client);
        }else if (msgId == 0x1524) {   // v1.6.49: CS_CN_INVITESELECT_REQ: aviso al invitado (el juego no trae ventana de invitacion propia)
            int uid = buffer != null && buffer.length >= 4 ? (buffer[0] & 0xff) | (buffer[1] & 0xff) << 8 | (buffer[2] & 0xff) << 16 | (buffer[3] & 0xff) << 24 : 0;
            StringBuilder hx = new StringBuilder();
            for (int k = 0; buffer != null && k < buffer.length && k < 24; k++) hx.append(String.format("%02x ", buffer[k]));
            System.out.println("[INVITE] " + client.getLoginName() + " payload " + hx);
            Client target = null;
            for (Client x : new ArrayList<Client>(getClientList())) if (x != null && x.getUserId() == uid) target = x;
            if (target != null && client.getRoomNumber() != -1) {
                wtserver.server.PrideHandler.notice(target, client.getCallsign() + " te invita a su sala N." + (client.getRoomNumber() + 1) + ".");
                wtserver.server.PrideHandler.notice(client, "Invitacion enviada a " + target.getCallsign() + ".");
            }
            new wtserver.server.PrideHandler.Pkt(0x1525, target != null ? 0 : 1).send(client);
        }else if (msgId == 0x1650) {   // v1.6.49: CS_FD_KICK_REQ [u8 slot]: the room master kicks a player (was unanswered)
            Room room = getRoomWithNumber(client.getRoomNumber());
            int slot = buffer != null && buffer.length > 0 ? buffer[0] : -1;
            boolean gm = wtserver.server.PowerItemResolver.isGm(client.getUserId());
            Client target = room != null && slot >= 0 && slot < room.users.length ? room.users[slot] : null;
            if (room == null || target == null || target == client || (room.roomMaster != room.getUserSlot(client) && !gm)
                    || (room.gameStarted && target.getRoomSlotStatus() >= 3)) {
                new wtserver.server.PrideHandler.Pkt(0x1651, 1).send(client);
                if (room != null && room.gameStarted) wtserver.server.PrideHandler.notice(client, "No se puede expulsar durante la partida.");
            } else {
                System.out.println("[KICK] " + client.getLoginName() + " expulsa a " + target.getLoginName() + " (slot " + slot + ")");
                room.write(new ExitAck((byte) slot));
                room.removeUser(target);
                if (!target.isBot()) {
                    ChannelCharsAck cc = new ChannelCharsAck();
                    target.write(cc.getData(target.getSeqNum(), getChannelUsers()), cc.getSize());
                    wtserver.server.PrideHandler.notice(target, "Fuiste expulsado de la sala.");
                }
                new wtserver.server.PrideHandler.Pkt(0x1651, 0).send(client);
            }
        }else if (msgId == ClientMsg.CS_FD_EXIT_REQ) {
            short n = client.getRoomNumber();
            Room room = getRoomWithNumber(n);
                if (room != null) {
                    if(room.getUserSlot(client) != -1)
                    {
                        ExitAck exitAck = new ExitAck(room.getUserSlot(client));
                        room.write(exitAck);
                        room.removeUser(client);
            ChannelCharsAck channelCharsAck = new ChannelCharsAck();
            client.write(channelCharsAck.getData(client.getSeqNum(), getChannelUsers()), channelCharsAck.getSize());
                    } else {
                        // v1.6.39: the player is not seated in that room (stale room number: his room was closed and
                        // another one took the number). Before nothing was answered and the client stayed stuck in
                        // the room screen ("no pueden salir de la sala").
                        System.out.println("[EXIT] " + client.getLoginName() + " no estaba sentado en la sala " + n + ": salida forzada");
                        client.setRoomNumber((short) -1);
                        ExitAck exitAck = new ExitAck((byte) 0);
                        client.write(exitAck.getData(client.getSeqNum()), exitAck.getSize());
                        ChannelCharsAck channelCharsAck = new ChannelCharsAck();
                        client.write(channelCharsAck.getData(client.getSeqNum(), getChannelUsers()), channelCharsAck.getSize());
                    }

                } else {
                    client.setRoomNumber((short) -1);
                    ExitAck exitAck = new ExitAck((byte)0);
                    client.write(exitAck.getData(client.getSeqNum()), exitAck.getSize());
                }

        }else if (msgId == ClientMsg.CS_CH_DISCONNECT_REQ) {
            DisconnectAck disconnectAck = new DisconnectAck();
            client.write(disconnectAck.getData(client.getSeqNum()), disconnectAck.getSize());
        }else if (msgId == ClientMsg.CS_CH_LOGOUT_REQ) {
            LogoutAck logoutAck = new LogoutAck();
            client.write(logoutAck.getData(client.getSeqNum()), logoutAck.getSize());
        }else if (msgId == ClientMsg.CS_GI_ITEM_COUNT_REQ) {
            GiftItemCountAck giftItemCountAck = new GiftItemCountAck();
            client.write(giftItemCountAck.getData(client.getSeqNum()), giftItemCountAck.getSize());
        }else if (msgId == ClientMsg.CS_FD_ENTER_REQ) {
            EnterAck enterAck = new EnterAck(buffer);
            System.out.println("Entering Room " + enterAck.getRoomNumber());
            short n = enterAck.getRoomNumber();
             Room room = getRoomWithNumber(n);
            if(room != null)
            {
                if(room.isFull())
                {
                    client.write(enterAck.getData(client.getSeqNum(), client, EnterAck.ROOM_FULL), enterAck.getSize());
                }else if(!room.isOpen)
                {
                    client.write(enterAck.getData(client.getSeqNum(), client, EnterAck.ALMOST_OVER), enterAck.getSize());
                }else if((room.gameStarted || room.roundStarted) && !wtserver.ServerConfig.LATE_JOIN)
                {
                    // v1.6.26: a player entering a room whose match has already started (seen 2026-10-09:
                    // joined in the same second the host pressed START with bots) was put in the room but
                    // never into the match -> could not READY and dropped with C114. Until joining a match
                    // in progress is supported, answer "almost over": the player stays in the lobby.
                    System.out.println("[ENTER] " + client.getLoginName() + " -> room " + n
                            + " already playing: rejected (ALMOST_OVER)");
                    client.write(enterAck.getData(client.getSeqNum(), client, EnterAck.ALMOST_OVER), enterAck.getSize());
                }else {
                    RoomCharsAck charsAck = new RoomCharsAck();
                    room.addUser(client);
                    room.write(enterAck, client);
                    // Broadcast the roster to EVERYONE in the room (not just the joiner) so players
                    // already in the room see the new player appear in a slot. (Was: charsAck sent
                    // only to the joiner -> a joined player was invisible to existing players.)
                    room.write(charsAck);
                }
            }else client.write(enterAck.getData(client.getSeqNum(), client, EnterAck.DOES_NOT_EXIST), enterAck.getSize());
            
        }else if (msgId == 0x1328) {   // v1.6.36: Power User page -> save colour / adorned nick
            CharStdInfoHandler.setPowerUser(client, buffer);
        }else if (msgId == 0x1324) {
            CharStdInfoHandler.handle(client, buffer);       // v1.6.36: INFO de un jugador (antes sin respuesta)
        }else if (msgId == 0x1672) {
            CharStdInfoHandler.weaponKills(client, buffer);  // v1.6.36: kills por arma al final de la partida
        }else if (msgId == ClientMsg.CS_FD_PLAYERDEAD_REQ)
        {
            PlayerDeadAck playerDeadAck = new PlayerDeadAck(buffer);
            Room room = getRoomWithNumber(client.getRoomNumber());
            if(room != null)
            {
                room.playerDead(client, playerDeadAck);
            }
        }else if (msgId == ClientMsg.CS_FD_REVIVALUSER_REQ)
        {
            RevivalAck revivalAck = new RevivalAck(buffer, client.getRoomTeam());
            Room room = getRoomWithNumber(client.getRoomNumber());
            if(room != null)
            {
                // v1.6.44: payload [team][slot of the FROZEN player]; the sender is the teammate who revives. The
                // reviver used to be taken off the frozen list, so the revived player stayed "dead" for the server
                // (rounds ended while he was alive, and the time-up count of players alive was wrong).
                byte tSlot = buffer != null && buffer.length > 1 ? buffer[1] : -1;
                Client revived = room.findRevived(tSlot, client.getRoomTeam());
                if (revived != null) room.userRevived(revived);
                System.out.println("[ICEHOLD] " + client.getLoginName() + " revive al slot " + tSlot + " -> "
                        + (revived == null ? "no encontrado" : revived.getLoginName()));
                room.write(revivalAck);
                //client.write(revivalAck.getData(client.getSeqNum()), revivalAck.getSize());
            }
        }else if (msgId == ClientMsg.CS_FD_PLANTBOMB_REQ)
        {
            PlantBombAck plantBombAck = new PlantBombAck();
            Room room = getRoomWithNumber(client.getRoomNumber());
            if(room != null)
            {
                room.write(plantBombAck);
                room.plantBomb();
            }
        }else if (msgId == ClientMsg.CS_FD_REMOVEBOMB_REQ)
        {
            RemoveBombAck removeBombAck = new RemoveBombAck();
            Room room = getRoomWithNumber(client.getRoomNumber());
            if(room != null)
            {
                room.write(removeBombAck);
                room.removeBomb();
            }
        }else if (msgId == ClientMsg.CS_FD_CHANGEFLAG_REQ)
        {
            ChangeFlagAck changeFlagAck = new ChangeFlagAck(buffer);
            Room room = getRoomWithNumber(client.getRoomNumber());
            if(room != null)
            {
                room.write(changeFlagAck);
                room.changeFlag(changeFlagAck.getFlag(), changeFlagAck.getTeam());
            }
        }else if (msgId == ClientMsg.CS_FD_GAMEPOINTS_REQ)
        {
            Room room = getRoomWithNumber(client.getRoomNumber());
            if(room != null)
            {
                GamePointsAck gamePointsAck = new GamePointsAck();
                //room.write(gamePointsAck);
                client.write(gamePointsAck.getData(client.getSeqNum(), client), gamePointsAck.getSize());
                System.out.println("gamePointsAck");
                //client.write(endGameAck.getData(client.getSeqNum()), endGameAck.getSize());
            }
        }else if (msgId == ClientMsg.CS_IN_GETGOLDCASH_REQ)
        {
            // Read the player's REAL currency from the DB instead of the login-time cache, so the shop
            // shows the same gold/wc/cash as everywhere else (kills the "free money" flicker on shop entry).
            Users goldUsers = new Users();
            UserInfo goldInfo = goldUsers.getUserInfo(client.getUserId());
            int dbGold = (goldInfo != null) ? goldInfo.gold : 0;
            int dbWc   = (goldInfo != null) ? goldInfo.wc   : 0;
            int dbCash = (goldInfo != null) ? goldInfo.cash : 0;
            int dbGp = (goldInfo != null) ? goldInfo.gp : 0;
            int dbLevel = (goldInfo != null) ? goldInfo.level : client.getUserLevel();
            GetGoldCashAck getGoldCashAck = new GetGoldCashAck(dbGold, dbWc, dbCash, dbGp, dbLevel);
            client.write(getGoldCashAck.getData(client.getSeqNum()), getGoldCashAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_BUYITEM_REQ)
        {
            BuyItemAck buyItemAck = new BuyItemAck(buffer, client.getUserId());
            byte errorcode = buyItemAck.getErrorCode();   // v1.6.16: 1 = "S01" + cierra el juego
            client.write(buyItemAck.getData(client.getSeqNum(), errorcode), buyItemAck.getSize());
            // v1.6.20: an opened package answers one 0x1405 per item (shop.package_acks=items).
            int acks = wtserver.ServerConfig.PACKAGE_ACK_PER_ITEM ? buyItemAck.ackCount() : 1;
            for (int ai = 1; ai < acks; ai++) {
                buyItemAck.selectItem(ai);
                client.write(buyItemAck.getData(client.getSeqNum(), errorcode), buyItemAck.getSize());
            }
        }else if (msgId == ClientMsg.CS_IN_CHANGE_ITEM_IN_INVEN_REQ)
        {
            ChangeItemInInvenAck changeItemInInvenAck = new ChangeItemInInvenAck(buffer);
            client.write(changeItemInInvenAck.getData(client.getSeqNum()), changeItemInInvenAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_INSTALL_ITEM_REQ) {
            // 0x140C is emitted once per weapon preset before the 0x1414
            // equipment snapshot. Ignoring it left the client with a pending
            // install transaction and caused newly equipped secondary weapons
            // to disappear on the next refresh.
            // v1.6.20: 0x140C is CS_IN_UPGRADEITEM_REQ (CShell 0x3421a470, only sent by the OK button
            // of the weapon upgrade dialog, event 0x3000015): [u32 unique][u8 upgrade slot][u16 x].
            // The old all-zero ack made the client show Gold/AP 0 and never install the part.
            int uniqueId = readLittleEndianInt(buffer, 0);
            int slot = (buffer != null && buffer.length > 4) ? (buffer[4] & 0xff) : -1;
            int extra = (buffer != null && buffer.length > 6) ? ((buffer[5] & 0xff) | ((buffer[6] & 0xff) << 8)) : -1;
            int code = uniqueId >= 2000000000 ? uniqueId - 2000000000 : uniqueId;
            Users upUsers = new Users();
            UserInfo upInfo = upUsers.getUserInfo(client.getUserId());
            int upGold = upInfo != null ? upInfo.gold : 0;
            int upCash = upInfo != null ? upInfo.cash : 0;
            int price = wtserver.ServerConfig.UPGRADE_PRICE_GOLD;
            System.out.println("[UPGRADE] user=" + client.getUserId() + " arma=" + code + " slot=" + slot
                    + " pieza=" + WeaponPartsTable.part(code, slot) + " x=" + extra + " precio=" + price);
            if (slot >= 0 && slot <= 3 && (price <= 0 || upGold >= price)) {
                if (price > 0) {
                    upUsers.addPoints(client.getUserId(), -price, 0);
                    upGold -= price;
                }
                UpgradeStore.set(client.getUserId(), code, slot, true);
            }
            UpgradeItemAck upAck = UpgradeItemAck.upgrade(upGold, upCash, uniqueId, slot < 0 ? 0 : slot);
            client.write(upAck.getData(client.getSeqNum()), upAck.getSize());
        }else if (msgId == 0x1420) {
            // v1.6.46: CS_IN_USEFULLUPITEM_REQ (CShell 0x342b0f60, "USING FULL UP KIT" of a weapon):
            // [u32 weapon unique][4 x u16 parts][u32 kit unique][u16 kit code]. It had no answer, so the
            // dialog closed and nothing happened. Installs the 4 upgrades and spends one kit.
            int wUnique = readLittleEndianInt(buffer, 0);
            int kUnique = buffer != null && buffer.length >= 16 ? readLittleEndianInt(buffer, 12) : 0;
            int wCode = wUnique >= 2000000000 ? wUnique - 2000000000 : wUnique;
            int kCode = kUnique >= 2000000000 ? kUnique - 2000000000 : kUnique;
            Users fu = new Users();
            // the game tells the player the weapon gets 7 more days: users.php adds them
            String[] cr = fu.consumeAndExtend(client.getUserId(), kCode, wCode, 7);
            int left = cr == null ? -1 : Integer.parseInt(cr[0]);
            System.out.println("[FULLUP] user=" + client.getUserId() + " arma=" + wCode + " kit=" + kCode + " quedan=" + left
                    + (cr != null ? " vence=" + cr[1] : ""));
            if (left >= 0) {
                for (int u = 0; u < 4; u++) UpgradeStore.set(client.getUserId(), wCode, u, true);
                String exp = cr[1];
                if (exp.isEmpty()) {
                    exp = "20991231235959";
                    for (Users.Item it : fu.getItems(client.getUserId()))
                        if (it.id == wCode) { exp = it.expiry; break; }
                }
                exp = ItemListAck.expiry14(exp);
                int field = ItemListAck.wireField(wCode, exp, 1);
                UpgradeItemAck fa = UpgradeItemAck.fullUp(wUnique, exp, field, kUnique, left);
                client.write(fa.getData(client.getSeqNum()), fa.getSize());
            }
        }else if (msgId == 0x140E) {
            // v1.6.20: CS_IN_DOWNGRADEITEM_REQ (CShell 0x342164c0): [u32 unique][u8 upgrade slot].
            int uniqueId = readLittleEndianInt(buffer, 0);
            int slot = (buffer != null && buffer.length > 4) ? (buffer[4] & 0xff) : 0;
            int code = uniqueId >= 2000000000 ? uniqueId - 2000000000 : uniqueId;
            System.out.println("[UPGRADE] user=" + client.getUserId() + " quita mejora arma=" + code + " slot=" + slot);
            if (slot <= 3)
                UpgradeStore.set(client.getUserId(), code, slot, false);
            UpgradeItemAck downAck = UpgradeItemAck.downgrade(uniqueId, slot);
            client.write(downAck.getData(client.getSeqNum()), downAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_USE_ITEM_REQ && BoxHandler.table().containsKey(boxCode(buffer))) {
            BoxHandler.open(client, buffer);             // v1.6.32: 0x1422 USEBIGHITBOX (cajas)
        }else if (msgId == 0x1424) {
            BoxHandler.take(client, buffer);             // v1.6.32: GETBIGHITBOX
        }else if (msgId == ClientMsg.CS_IN_USE_ITEM_REQ) {
            // EX inventory use request (e.g. Lucky Box / Power Slot ticket).
            // Acknowledge the state transition so the client no longer waits
            // indefinitely or falls back to the desktop. Reward/consumption is
            // intentionally separate and will be committed only with a proven
            // item-result packet.
            int uniqueId = readLittleEndianInt(buffer, 0);
            int itemId = uniqueId >= 2000000000 ? uniqueId - 2000000000 : -1;
            System.out.println("[INVEN-USE] user=" + client.getUserId()
                    + " unique=" + uniqueId + " item=" + itemId);
            InventoryActionAck useAck = new InventoryActionAck(ServerMsg.CS_IN_USE_ITEM_ACK);
            client.write(useAck.getData(client.getSeqNum()), useAck.getSize());
        }else if (msgId == ClientMsg.CS_IN_EQUIP_REQ)
        {
            EquipAck equipAck = new EquipAck(buffer, client.getUserId());
            client.write(equipAck.getData(client.getSeqNum()), equipAck.getSize());
            }else if (msgId == 0x1438) {
            // CS_IN_CHARSAVE_REQ (0x1438) - the client saves its character slots (all slots, every
            // save; fires on inventory exit). Payload: [count:1] then per entry (69 bytes):
            //   [slotIdx:1][curCharUnique:4 LE][newCharUnique:4 LE][16 x weaponUnique:64]
            // We persist slotIdx -> character per user, so on load every slot repopulates.
            // When newUnique is non-zero AND >= 2000000000, the client explicitly changed this
            // slot (drag & drop) -> save it. When newUnique is 0, the user didn't touch this
            // slot -> skip (don't overwrite DB with client's cached snapshot).
            if (buffer == null || buffer.length < 1) {
                System.out.println("CharSave ignored: empty payload");
            } else {
                // Slot 9 is an aggregate installed-character list. Slots 8
                // and 10 are the explicit blue/red default selectors echoed
                // by 0x143A; they must be retained so those keys resolve to
                // the selected item ID instead of a global inventory index.
                final int CHAR_SLOT_COUNT = 10;
                final int CHAR_ENTRY_SIZE = 69;
                int chCount = buffer[0] & 0xff;
                int completeEntries = (buffer.length - 1) / CHAR_ENTRY_SIZE;
                if (chCount > completeEntries) {
                    System.out.println("CharSave truncated: declared=" + chCount + " complete=" + completeEntries
                                       + " payload=" + buffer.length + "B");
                    chCount = completeEntries;
                }

                Users chUsers = new Users();
                java.util.HashSet<Integer> explicitSlots = new java.util.HashSet<Integer>();
                int aggRed = 0, aggBlue = 0, pickRed = 0, pickBlue = 0;

                // Record 9 is not an inventory slot.  In every captured 0x1438
                // packet it contains the *two active faction characters*:
                //
                //   [09][red character unique][blue character unique] ...
                //
                // e.g. logs19: 09 77 09 36 77 60 09 36 77 => 30071 / 30048.
                // Treating the two fields as old/new values, then letting the
                // ambiguous 0x143A list indices overwrite them, is what made
                // the preview, room roster and spawned model disagree.  This
                // aggregate is the only packet field that carries both selected
                // item IDs rather than transient UI positions.
                for (int ci = 0; ci < chCount; ci++) {
                    int chp = 1 + (ci * CHAR_ENTRY_SIZE);
                    if ((buffer[chp] & 0xff) != 9) continue;
                    int firstUnique = (buffer[chp + 1] & 0xff)
                            | ((buffer[chp + 2] & 0xff) << 8)
                            | ((buffer[chp + 3] & 0xff) << 16)
                            | ((buffer[chp + 4] & 0xff) << 24);
                    int secondUnique = (buffer[chp + 5] & 0xff)
                            | ((buffer[chp + 6] & 0xff) << 8)
                            | ((buffer[chp + 7] & 0xff) << 16)
                            | ((buffer[chp + 8] & 0xff) << 24);
                    int first = firstUnique >= 2000000000 ? firstUnique - 2000000000 : 0;
                    int second = secondUnique >= 2000000000 ? secondUnique - 2000000000 : 0;
                    aggRed = CharacterFaction.isRedFaction(first) ? first
                            : (CharacterFaction.isRedFaction(second) ? second : 0);
                    aggBlue = CharacterFaction.isBlueFaction(first) ? first
                            : (CharacterFaction.isBlueFaction(second) ? second : 0);
                    System.out.println("[CHARLOAD] 0x1438 aggregate user=" + client.getUserId()
                            + " first=" + first + " second=" + second + " -> red=" + aggRed + " blue=" + aggBlue);
                    break;
                }

                // The packet contains explicit loadout choices (newUnique) and a cached inventory
                // snapshot (curUnique). They may reuse a numeric slot in the SAME packet. Applying
                // both in a single pass overwrote the explicit choice with the stale snapshot.
                for (int ci = 0; ci < chCount; ci++) {
                    int chp = 1 + (ci * CHAR_ENTRY_SIZE);
                    int slot = buffer[chp] & 0xff;
                    if (slot < 1 || slot > CHAR_SLOT_COUNT || slot == 9) {
                        System.out.println("CharSave non-character slot " + slot + ", skipping entry");
                        continue;
                    }
                    int newUnique = (buffer[chp + 5] & 0xff)
                                  | ((buffer[chp + 6] & 0xff) << 8)
                                  | ((buffer[chp + 7] & 0xff) << 16)
                                  | ((buffer[chp + 8] & 0xff) << 24);
                    if (newUnique >= 2000000000 && !explicitSlots.contains(slot)) {
                        int charId = newUnique - 2000000000;
                        chUsers.setCharSlot(client.getUserId(), slot, charId);
                        explicitSlots.add(slot);
                        if (CharacterFaction.isRedFaction(charId)) pickRed = charId;
                        if (CharacterFaction.isBlueFaction(charId)) pickBlue = charId;
                        System.out.println("CharSave slot " + slot + " -> char " + charId
                                           + " (explicit newUnique=" + newUnique + ")");
                    } else if (newUnique >= 2000000000) {
                        System.out.println("CharSave duplicate explicit slot " + slot + ", keeping first choice");
                    }
                }

                // curUnique is the cached slot mapping used by 0x143A keys
                // such as red=4/blue=2. Persist that mapping for resolution,
                // but do not use char_slots to build CharInfo's installed list.
                // CharInfo derives its two installed cards only from the active
                // red/blue loadout, so this cannot mark every card Installing.
                for (int ci = 0; ci < chCount; ci++) {
                    int chp = 1 + (ci * CHAR_ENTRY_SIZE);
                    int slot = buffer[chp] & 0xff;
                    if (slot < 1 || slot > CHAR_SLOT_COUNT || slot == 9 || explicitSlots.contains(slot))
                        continue;
                    int curUnique = (buffer[chp + 1] & 0xff)
                                  | ((buffer[chp + 2] & 0xff) << 8)
                                  | ((buffer[chp + 3] & 0xff) << 16)
                                  | ((buffer[chp + 4] & 0xff) << 24);
                    if (curUnique >= 2000000000) {
                        chUsers.setCharSlot(client.getUserId(), slot, curUnique - 2000000000);
                    }
                }
                // v1.6.24: save each faction on its own. Before, the aggregate was applied only when
                // BOTH sides were valid; otherwise the change was dropped and 0x143A kept the old
                // loadout, so a character equipped in the inventory was gone on the next visit.
                // Priority: the explicit choice made now (newUnique), then aggregate record 9, then current.
                Users.CharacterLoadout cur = chUsers.getCharacterLoadout(client.getUserId());
                int newRed = pickRed > 0 ? pickRed : (aggRed > 0 ? aggRed : cur.redCharId);
                int newBlue = pickBlue > 0 ? pickBlue : (aggBlue > 0 ? aggBlue : cur.blueCharId);
                if (!CharacterFaction.isRedFaction(newRed)) newRed = CharacterFaction.defaultCharForTeam((byte) 2);
                if (!CharacterFaction.isBlueFaction(newBlue)) newBlue = CharacterFaction.defaultCharForTeam((byte) 1);
                if (newRed != cur.redCharId || newBlue != cur.blueCharId) {
                    chUsers.setCharacterLoadout(client.getUserId(), newRed, newBlue);
                    System.out.println("[CHARLOAD] user=" + client.getUserId() + " guardado red=" + newRed
                            + " blue=" + newBlue + " (antes " + cur.redCharId + "/" + cur.blueCharId + ")");
                }
            }
            // 0x1439 ack: status-ok, no body (the client's handler ignores the payload).
            ChangeCharAck changeCharAck = new ChangeCharAck();
            client.write(changeCharAck.getData(client.getSeqNum()), changeCharAck.getSize());
            // Do NOT push an unsolicited 0x1435 here.  The client treats that
            // character-info response as a fresh inventory-state transition and
            // immediately emits another 0x1438 save.  Repeating the pair created
            // a save/info feedback loop and ended with the client closing its
            // channel as "Access authority denied".  It explicitly requests
            // 0x1435 when it needs a refresh, so 0x1439 is the complete ACK.
        }else if (msgId == 0x143a) {
            // CS_IN_DEFAULTCHAR_REQ (0x143a) - the client sends this right after a CHARACTER change
            // and BLOCKS waiting for the 0x143b ack before it will leave the inventory. Without it the
            // client hangs (can't exit) - but only after a char change, since a weapon-only change
            // never sends 0x143a. Same pending-ack pattern as CHARSAVE 0x1439; a minimal status-OK
            // ack unblocks it.
            if (buffer != null && buffer.length >= 2) {
                int redSlot = buffer[0] & 0xff;
                int blueSlot = buffer[1] & 0xff;
                Users users = new Users();
                Users.CharacterLoadout current = users.getCharacterLoadout(client.getUserId());

                // A valid aggregate loadout was saved by the preceding 0x1438.
                // The two 0x143A bytes are UI/list positions (not stable item
                // IDs), so never let them replace a valid item-ID loadout.
                if (CharacterFaction.isRedFaction(current.redCharId)
                        && CharacterFaction.isBlueFaction(current.blueCharId)) {
                    System.out.println("[CHARSELECT] 0x143A ACK only; retaining aggregate loadout red="
                            + current.redCharId + " blue=" + current.blueCharId
                            + " keys=" + redSlot + "/" + blueSlot);
                } else {
                    int redListId = users.getCharacterIdForListIndex(client.getUserId(), redSlot);
                    int redEquipId = users.getCharacterIdForSelectionSlot(client.getUserId(), redSlot);
                    int blueListId = users.getCharacterIdForListIndex(client.getUserId(), blueSlot);
                    int blueEquipId = users.getCharacterIdForSelectionSlot(client.getUserId(), blueSlot);

                // Different client states observed in logs8/logs18 encode these
                // two bytes against either CharItemListAck or CHARSAVE slots.
                // Explicit 0x1438 selector slots are more authoritative than
                // CharItemList ordering. The old list-first rule selected a
                // different same-faction character when both happened valid.
                    int redCharId = CharacterFaction.isRedFaction(redEquipId)
                            ? redEquipId
                            : (CharacterFaction.isRedFaction(redListId) ? redListId : 0);
                    int blueCharId = CharacterFaction.isBlueFaction(blueEquipId)
                            ? blueEquipId
                            : (CharacterFaction.isBlueFaction(blueListId) ? blueListId : 0);
                    if (redCharId > 0 && blueCharId > 0) {
                        users.setCharacterLoadout(client.getUserId(), redCharId, blueCharId);
                        System.out.println("[CHARSELECT] fallback user=" + client.getUserId()
                                + " redKey=" + redSlot + " list/equip=" + redListId + "/" + redEquipId
                                + " -> " + redCharId
                                + " blueKey=" + blueSlot + " list/equip=" + blueListId + "/" + blueEquipId
                                + " -> " + blueCharId);
                    } else {
                        System.out.println("[CHARSELECT] ignored unresolved 0x143A fallback red="
                                + redSlot + "->" + redCharId + " blue=" + blueSlot + "->" + blueCharId);
                    }
                }
            } else {
                System.out.println("[CHARSELECT] ignored truncated 0x143A payload");
            }
            DefaultCharAck defaultCharAck = new DefaultCharAck();
            client.write(defaultCharAck.getData(client.getSeqNum()), defaultCharAck.getSize());
        }else if (msgId == 0x1202) {
            // Keepalive / heartbeat (0x1202) - the client pings this periodically ON ITS CHANNEL CONNECTION
            // (the same wire that carried 0x1301 login and owns the 0x130D->0x1200->0x1201 dispatcher, per
            // Ghidra). We piggy-back the UDP-address bootstrap here: reply 0x130D on THIS connection (once).
            // The client's 0x130D case is unconditional -> it fires 0x1200 UDPSUCCESS_REQ back on this same
            // wire, which we answer with 0x1201 carrying 127.0.0.1:40708 -> the match destination is set.
            // (Sending 0x130D at UDPSTART failed because that arrives on the GAME connection, wrong dispatcher.)
            if (!client.isUdpKicked()) {
                client.setUdpKicked(true);
                UdpAddrAck kick = new UdpAddrAck();
                client.write(kick.getData(client.getSeqNum()), kick.getSize());
                System.out.println("[UDPBOOT] 0x1202 on channel conn from " + client.getLoginName()
                        + " -> sent 0x130D (triggers 0x1200 -> 0x1201)");
            }
        }else if (msgId == 4622) {
            // msgId 0x120E - recurring update packet, absorb silently
        }else if (msgId == 5208) {
            // msgId 0x1458 - unknown, absorb silently
        }else if (msgId == ClientMsg.CS_IN_ITEMPRICE_INFO_REQ && !"tabla".equals(wtserver.ServerConfig.SHOP_PRICE_MODE)) {
            // v1.6.15: like v1.1-v1.6.5 (the versions they played with), the client's uploaded item
            // table is absorbed without reply. Only shop.price_version=tabla answers with 0x143F.
            System.out.println("[SHOP] 0x143E de " + client.getLoginName() + " absorbido (como v1.6.5)");
        }else if (msgId == ClientMsg.CS_IN_ITEMPRICE_INFO_REQ) {
            // 0x143E: price-table request. CShell's 0x143F handler (0x341b2840) parses
            // [u32 version][u8 n] + n*[u16 code][u8 onSale(+prices if !=0)], writes IP_KSG.dat and only
            // THEN finishes loading the shop/lobby -> without this reply the lobby hangs forever.
            // Items disabled in the admin panel go out with onSale=0 (hidden, prices untouched).
            java.util.List<Integer> hidden;
            try { hidden = new Users().getHiddenShopCodes(); }
            catch (Exception e) { hidden = new java.util.ArrayList<Integer>(); }
            int sent = 0;
            do {
                int end = Math.min(hidden.size(), sent + ItemPriceInfoAck.MAX_ENTRIES);
                ItemPriceInfoAck ack = new ItemPriceInfoAck(ItemPriceVersionAck.versionFor(hidden),
                        hidden.subList(sent, end));
                client.write(ack.getData(client.getSeqNum()), ack.getSize());
                sent = end;
            } while (sent < hidden.size());
            System.out.println("[SHOP] " + client.getLoginName() + ": 0x143F sent, " + hidden.size() + " item(s) hidden");
        }else if (msgId == 5936) {
            // msgId 0x1730 - room list / enter lobby. NOTE: collaborator's build sends a RoomListAck
            // here, but that class isn't in this tree yet (not provided). Absorbing + logging for now
            // (matches current server behavior); wire the real ack once RoomListAck is Ghidra-verified.
            StringBuilder rlLog = new StringBuilder();
            for(int i = 0; i < Math.min(buffer.length, 64); i++)
                rlLog.append(String.format("%02x ", buffer[i] & 0xff));
            System.out.println("[TODO RoomList] 0x1730 payload(" + buffer.length + "): " + rlLog.toString().trim());
        }else if (msgId == 5744) {
            // msgId 0x1670 - hackshield module report
            StringBuilder hsLog = new StringBuilder();
            for(int i = 0; i < Math.min(buffer.length, 64); i++)
                hsLog.append(String.format("%02x ", buffer[i] & 0xff));
            System.out.println("[TODO Hackshield] 0x1670 payload(" + buffer.length + "): " + hsLog.toString().trim());
            // NOTE: collaborator's build replies with a HackshieldAck, but that class isn't in this
            // tree yet (not provided). Absorbing + logging for now; wire the real ack once verified.
        }else if (msgId == 0x1678) {
            // CS_FD_TUNNELING_REQ (0x1678, from the community cshell packet list) - match-start UDP tunnel
            // setup. The client BLOCKS waiting for CS_FD_TUNNELING_ACK (0x1679); no reply = the generic
            // "Network Error" (3011/3114) disconnect. Reply with TunnelingAck (echoes the request payload).
            StringBuilder tnl = new StringBuilder();
            for(int i = 0; i < Math.min(buffer.length, 48); i++)
                tnl.append(String.format("%02x ", buffer[i] & 0xff));
            System.out.println("[TUNNELING] 0x1678 REQ payload(" + buffer.length + "): " + tnl.toString().trim());
            TunnelingAck tunnelingAck = new TunnelingAck();
            client.write(tunnelingAck.getData(client.getSeqNum()), tunnelingAck.getSize());
            System.out.println("[TUNNELING] replied 0x1679 TUNNELING_ACK (" + tunnelingAck.getSize() + "B)");
        }else if (msgId == 5144) {
            // msgId 0x1418 - unknown, absorb silently
            StringBuilder unkLog = new StringBuilder();
            for(int i = 0; i < Math.min(buffer.length, 64); i++)
                unkLog.append(String.format("%02x ", buffer[i] & 0xff));
            System.out.println("Unknown 0x1418 payload(" + buffer.length + "): " + unkLog.toString().trim());
        }else if (msgId == 6668) {
            // msgId 0x1A0C - unknown, absorb silently
            StringBuilder unkLog = new StringBuilder();
            for(int i = 0; i < Math.min(buffer.length, 64); i++)
                unkLog.append(String.format("%02x ", buffer[i] & 0xff));
            System.out.println("Unknown 0x1A0C payload(" + buffer.length + "): " + unkLog.toString().trim());

        }else if (msgId == 4920) {
            // msgId 0x1338 - unknown, absorb silently
            StringBuilder unkLog = new StringBuilder();
            for(int i = 0; i < Math.min(buffer.length, 64); i++)
                unkLog.append(String.format("%02x ", buffer[i] & 0xff));
            System.out.println("Unknown 0x1338 payload(" + buffer.length + "): " + unkLog.toString().trim());
        }else if (msgId == 4618) {
            // msgId 0x120A - periodic update/keepalive, absorb silently
        }else if (msgId == 4638) {
            // msgId 0x121E - periodic status/keepalive (most frequent undefined msg), absorb silently
        }else if (msgId == 5164) {
            // msgId 0x142C - unknown periodic, absorb silently
        }else if (msgId == 5746) {
            // msgId 0x1672 - in-game periodic update, absorb silently
        }else if (msgId == 0x1A02) {
            // 0x1A02 (gift box page) / 0x1700 (name lookup) - the client waits for the ack and
            // leaves the UI busy without it. Reply "ok, empty".
            StringBuilder unkLog = new StringBuilder();
            for(int i = 0; i < Math.min(buffer == null ? 0 : buffer.length, 32); i++)
                unkLog.append(String.format("%02x ", buffer[i] & 0xff));
            System.out.println("[UNANSWERED] 0x" + Integer.toHexString(msgId) + " payload: " + unkLog.toString().trim());
            // logged only: replying with a guessed layout froze the client (v1.6.7)
        }else {
            System.out.println("Undefined Msg Recieved " + msgId);
        }
        
        
    }

    private static int boxCode(byte[] b) {
        int u = readLittleEndianInt(b, 0);
        return u >= 2000000000 ? u - 2000000000 : u;
    }

    private static int readLittleEndianInt(byte[] buffer, int offset)
    {
        if (buffer == null || offset < 0 || offset + 4 > buffer.length)
            return 0;
        return (buffer[offset] & 0xff)
             | ((buffer[offset + 1] & 0xff) << 8)
             | ((buffer[offset + 2] & 0xff) << 16)
             | ((buffer[offset + 3] & 0xff) << 24);
    }
    
    private DatagramSocket udpSocket;
    private DatagramSocket udpSocket2;   // bot-peer endpoint (port+1)
    private DatagramSocket relaySocket;  // ATLAS: transparent p2p relay endpoint
    public static final int RELAY_PORT = 40710;   // dedicated relay port (distinct from 40708 relay + 40709 bot)
    public static int RELAY_IP = 0x0100007F;      // server's reachable IP (network-order-as-int); auto-detected

    /** Find the server's reachable public IP (or Hamachi 25.x.x.x interface if running locally).
     *  Advertised to clients as the peer relay endpoint. */
    private static int detectRelayIp() {
        if (wtserver.ServerConfig.PUBLIC_IP != 0x0100007F && wtserver.ServerConfig.PUBLIC_IP != 0) {
            return wtserver.ServerConfig.PUBLIC_IP;
        }
        try {
            java.util.Enumeration<java.net.NetworkInterface> ifs = java.net.NetworkInterface.getNetworkInterfaces();
            while (ifs.hasMoreElements()) {
                for (java.net.InterfaceAddress ia : ifs.nextElement().getInterfaceAddresses()) {
                    byte[] a = ia.getAddress().getAddress();
                    if (a.length == 4 && (a[0] & 0xff) == 25)   // Hamachi range 25.0.0.0/8
                        return (a[0]&0xff) | ((a[1]&0xff)<<8) | ((a[2]&0xff)<<16) | ((a[3]&0xff)<<24);
                }
            }
        } catch (Exception e) { }
        return wtserver.ServerConfig.PUBLIC_IP;
    }

    // ===== Per-player UDP relay: one dedicated port per human so every peer presents a DISTINCT
    // source endpoint to each client. A shared relay port collapses all peers into one connMgr entry
    // (connected-UDP demuxes by endpoint) => only one peer renders at N>=3. Wire format is unchanged;
    // only the conn-block PORT value varies per peer, so the working 2-player/bot paths cannot regress. =====
    public static GameServer INSTANCE;                     // single match server (set in ctor)
    // PEER_ENDPOINT_MODE — how the TWO conn-block address pairs are filled for a real peer. The client
    // engine tries BOTH pairs (WON/LithTech external+internal scheme): global pair (+0x6c/+0x9a) and
    // local pair (+0x94/+0x34). All three modes give each peer a DISTINCT identity => no N>=3 collision.
    //   0 RELAY_BOTH  : both pairs = per-player relay port. Works behind NAT; +1 server hop of latency.
    //   1 DIRECT_BOTH : both pairs = peer's own observed endpoint. Lowest latency, simplest; needs mutual
    //                   reachability (Hamachi/LAN). Safest unblock.
    //   2 HYBRID      : global = relay (always-reachable fallback), local = peer's direct endpoint (fast
    //                   path). Uses BOTH mechanisms at once -- the most faithful to the original scheme.
    public static int PEER_ENDPOINT_MODE = 0;   // RELAY_BOTH (server relays peer UDP; required for internet NAT players)

    // BOT_SEAT_MODE — how AI bots are seated. LIVE FINDING (monke): the AI body RENDERS off the 0x1675
    // (AddAISlotAck) path, NOT the roster. Roster-seating makes the client treat the bot as a remote PLAYER
    // (waits for a p2p peer it never fully gets) -> invisible shell. So 0x1675 is LOAD-BEARING for render and
    // cannot be dropped. The duplicate is two objects (0x1675 AI object + the spawnBots field body) that both
    // must exist for render, so the merge has to happen client-side (capture pending) OR by removing the
    // redundant second object on the spawn side (see BOT_SPAWN_MODE).
    //   0 AI_ONLY       : 0x1675 + spawnBots. RENDERS the AI. Has the 2-row duplicate. <-- DEFAULT (visible).
    //   1 AI_PLUS_ROSTER: roster (0x1605) + 0x1675. Two/three objects -> duplicate (tested).
    //   2 ROSTER_ONLY   : roster only, no 0x1675. INVISIBLE / renders as a player shell (tested, WRONG). Kept
    //                     only for reference - do not use for a normal AI bot.
    // Does NOT touch real players / multiplayer - only the bot-add path.
    public static int BOT_SEAT_MODE = 0;   // AI_ONLY: 0x1675 per bot, NO roster re-broadcast (the flow the
                                           // multi-bot spawn fix was built for). Was 1 (roster) - added during
                                           // the color hunt, which turned out to be the WolfHunt mode issue,
                                           // so the roster is likely both unnecessary now AND the thing that
                                           // re-collapsed multi-bot bodies. Flip back to 1 only if color breaks.
    // BOT_SPAWN_MODE — how a bot is spawned at round start (replaces the old SUPPRESS_SPAWNACK / SKIP_SPAWNBOTS
    // flags). Live findings (monke): 0x1675 handles the in-field body + puts the bot on screen with 1 join
    // message but NO scoreboard row; the scoreboard row comes from the ChangeSlotStatus promotions; SpawnAck is
    // a no-op for bots. We send TWO ChangeSlotStatus (status 4 then 3) -> TWO scoreboard rows = the duplicate.
    //   0 FULL      : status 4 -> SpawnAck -> status 3 (mirrors a real player). Two status msgs -> 2 rows (the bug).
    //   1 LIVE_ONLY : ONE status-3 promotion only (no status-4, no SpawnAck). Testing: one status -> ONE row.
    //                 <-- DEFAULT (the fix candidate). If the bot doesn't render/appear on TAB, fall back to 0.
    //   2 NONE      : skip all spawn treatment. 0x1675-only: in-field body but NO scoreboard row (monke saw this).
    public static int BOT_SPAWN_MODE = 1;
    // BOT_SEND_ENTERGAME — send EnterGameAck (0x161d) for the bot at spawn. That message carries the team
    // byte into FUN_3428bb20 (the red/blue color setter); we had dropped it, so the bot got no team -> the
    // client defaulted it to red and derived an odd (red) slot. Instance 3 proved dropping it did NOT affect
    // the duplicate, so adding it back should fix team+color+slot WITHOUT re-doubling. If the double returns,
    // set this false. Carries the server's roomTeam (1=blue/2=red), exactly like a real player's EnterGameAck.
    public static boolean BOT_SEND_ENTERGAME = true;
    // BOT_FORCE_CHAR — test lever for the "team/form comes from the CHARACTER" hypothesis (monke + Instance 3).
    // -1 = off (spawn char = teamBasic 30005 blue / 30006 red by roomTeam). >=0 = force ALL bots to spawn this
    // char id, AND send the SpawnAck that carries it even in LIVE_ONLY. Chars are faction-locked (+8) and
    // form-locked (+6), so if this controls the bot, color/form follow the id:
    //   30005 -> should render BLUE (blue basic)      30006 -> RED (red basic)
    //   30001/30002 -> blue wolf-capable              30003/30004 -> red wolf-capable
    // If forcing 30005 turns a bot BLUE, the character is the team/form channel and that's the real fix.
    public static int BOT_FORCE_CHAR = -1;
    // BOT_FORCE_SLOT — test lever for "does the client honor the server's slot, or auto-fill autonomously?"
    // -1 = off (normal parity seating). >=0 = seat the next bot at this absolute slot. Force an EVEN slot
    // (e.g. 4): appears there + BLUE => server controls slot, parity=color, fix = seat parity per team.
    // Appears elsewhere / still red => client ignores our slot and fills its own => we mirror its fill order.
    public static int BOT_FORCE_SLOT = -1;
    // BOT_COMPENSATE_PLUS1 — the client's 0x1675 AI-slot handler places the AI at wire_slot + 1 (confirmed
    // live: server slot 2 -> client 3; forced 4 -> client 5; both +1). Color = client-slot parity, so our
    // even/blue server slots land on odd/red after the +1 -> bots always render red. true = flip the seating
    // parity so the +1 lands the intended color (blue -> odd server slot -> client even -> BLUE). Real players
    // are unaffected (no +1 on their path). Set false to disable if the client offset changes.
    // Team is carried explicitly by 0x1675/+4 and the normal room packets.
    // Do not derive it from slot parity; that created sparse/overlapping UI
    // slots and destabilised the client after several bots were added.
    // The AI widget renders its seat at serverSlot+1. Keep the physical
    // roster parity aligned with the selected panel: team1/blue uses odd
    // server slots -> even client seats; team2/red uses even -> odd.
    public static boolean BOT_COMPENSATE_PLUS1 = true;
    // BOT_FORCE_TEAM — the request never carries a team (buffer[2] is a constant 1, Wolf), so serverTeam is
    // always 1 -> every bot same team -> same color. This lets us MAKE the team vary so we can map team->color
    // directly. -1 = off (normal). >=0 = force the next bot's serverTeam to this raw value. Sweep it:
    //   try 0, 1, 2 and note the color of each. Whichever value renders BLUE is the client's blue convention;
    //   the fix is then to ASSIGN the team server-side (request can't) and emit that value for blue.
    // (Char and slot are already eliminated as color levers, so any color change here is the TEAM byte.)
    public static int BOT_FORCE_TEAM = -1;
    // BOT_FORCE_AIDM_MODE — when an AI bot is added, force the room's mode to AI-Deathmatch (base DM 0x02 +
    // AI flag 0x040000). Guards against the room being (or being changed to) WolfHunt 0x80, which has no
    // teams, needs 4 players, and hardcodes AI to the enemy side. true = force it. Set false to observe the
    // raw client-sent mode via the [MODE] logs.
    public static boolean BOT_FORCE_AIDM_MODE = true;
    // BOT_FILL_CONTIGUOUS — seat bots at the lowest free slot up to capacity (contiguous), instead of the
    // old one-parity fill. Fixes the parity-gap "skip" and the past-capacity crash now that the room is real
    // AI-Deathmatch (teams fill by AI-DM rules, not a slot-parity trick). false = legacy parity seating.
    // Real room slots must remain contiguous and unique.  Team selection is
    // represented by the explicit team field, not a slot-parity convention.
    public static boolean BOT_FILL_CONTIGUOUS = false;
    // Character faction lookup: chars are faction-locked at spawn (blue = team 1, red = team 2).
    // Centralized in CharacterFaction.java so RoomCharsAck and GameServer share one truth.
    private static final java.util.Set<Integer> RED_CHARS  = wtserver.server.CharacterFaction.RED_CHARS;
    private static final java.util.Set<Integer> BLUE_CHARS = wtserver.server.CharacterFaction.BLUE_CHARS;
    // ===== v16 PER-PLAYER P2P RELAY (TURN-style, the standard private-server approach) =====
    // Every human in a room gets its OWN relay port on the VPS (PEER_RELAY_BASE..PEER_RELAY_MAX). The roster
    // advertises player X as RELAY_IP:relayPort(X), so each peer has a DISTINCT endpoint that is also distinct
    // from the server's own match endpoint (0x1201 -> RELAY_PORT 40710). The client therefore never dedups the
    // peer against the server and really CONNECTs to it.
    //   - A datagram arriving on relayPort(O) comes from some peer S and is meant for O.
    //   - We forward it to O FROM relayPort(S), so O sees it arrive from the endpoint it knows for S.
    //   - The server NEVER answers on these ports (no fake ACCEPT/PONG): the two LithTech clients run their
    //     own handshake/Blowfish end-to-end; we are a dumb pipe. One packet in -> exactly one packet out.
    //   - NAT: we remember the endpoint each client uses toward each relay port (symmetric-NAT safe) and fall
    //     back to its registered match-UDP endpoint (type-2 on 40707) until we have seen it.
    public static final int PEER_RELAY_BASE = 40711;
    public static final int PEER_RELAY_MAX  = 40799;
    private final Object relayLock = new Object();
    private final java.util.concurrent.ConcurrentHashMap<Integer, DatagramSocket> peerRelaySockets = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<Integer, Client> peerRelayOwner = new java.util.concurrent.ConcurrentHashMap<>();
    // peerSeen[relayPort][client] = that client's NAT endpoint as observed on that relay port
    private final java.util.concurrent.ConcurrentHashMap<Integer, java.util.concurrent.ConcurrentHashMap<Client, java.net.InetSocketAddress>> peerSeen = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.atomic.AtomicLong relayFwd = new java.util.concurrent.atomic.AtomicLong();
    private final java.util.concurrent.atomic.AtomicLong relayDrop = new java.util.concurrent.atomic.AtomicLong();
    // Diagnostics: per-pair log budget (reset when the port is released) + per-port counters dumped every 5s.
    // The old global counters went silent after the first 40 forwards of the server's lifetime, so a second
    // test session showed NO relay lines even when traffic was flowing.
    private final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicLong> relayPairLog = new java.util.concurrent.ConcurrentHashMap<>();
    // relayStat[port] = {rx, fwd, drop}
    private final java.util.concurrent.ConcurrentHashMap<Integer, long[]> relayStat = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<Integer, java.util.Set<String>> relaySrcs = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile boolean relayStatThreadUp = false;

    private boolean pairLogOk(String key) {
        long n = relayPairLog.computeIfAbsent(key, k -> new java.util.concurrent.atomic.AtomicLong()).incrementAndGet();
        return n <= 15 || n % 200 == 0;
    }

    private void statInc(int port, int idx) {
        long[] s = relayStat.computeIfAbsent(port, k -> new long[3]);
        synchronized (s) { s[idx]++; }
    }

    private void startRelayStatThread() {
        if (relayStatThreadUp) return;
        relayStatThreadUp = true;
        Thread t = new Thread(() -> {
            java.util.Map<Integer, long[]> last = new java.util.HashMap<>();
            while (true) {
                try { Thread.sleep(5000); } catch (InterruptedException e) { return; }
                for (Integer port : new java.util.TreeSet<>(peerRelaySockets.keySet())) {
                    long[] s = relayStat.get(port);
                    long[] cur = new long[3];
                    if (s != null) synchronized (s) { System.arraycopy(s, 0, cur, 0, 3); }
                    long[] prev = last.getOrDefault(port, new long[3]);
                    if (cur[0] < prev[0]) prev = new long[3];   // port was released and handed out again
                    Client owner = peerRelayOwner.get(port);
                    java.util.Set<String> srcs = relaySrcs.get(port);
                    Log.match("[RELAY-STAT] :" + port + " (" + (owner != null ? owner.getLoginName() : "?")
                            + ") recibidos=" + cur[0] + " (+" + (cur[0]-prev[0]) + ") reenviados=" + cur[1]
                            + " (+" + (cur[1]-prev[1]) + ") descartados=" + cur[2] + " (+" + (cur[2]-prev[2]) + ")"
                            + " origenes=" + (srcs != null ? srcs : "[]"));
                    last.put(port, cur);
                }
            }
        }, "relay-stat");
        t.setDaemon(true);
        t.start();
    }

    private static int ipToInt(java.net.InetAddress a) {
        byte[] b = a.getAddress();
        if (b.length != 4) return 0;
        return (b[0]&0xff) | ((b[1]&0xff)<<8) | ((b[2]&0xff)<<16) | ((b[3]&0xff)<<24);
    }

    private static java.net.InetSocketAddress intToAddr(int ip, int port) {
        try {
            return new java.net.InetSocketAddress(java.net.InetAddress.getByAddress(new byte[]{
                (byte)(ip&0xff), (byte)((ip>>8)&0xff), (byte)((ip>>16)&0xff), (byte)((ip>>24)&0xff)}), port);
        } catch (Exception e) { return null; }
    }

    /** Returns (allocating on first use) the dedicated relay port advertised as this player's p2p endpoint. */
    public int relayPortFor(Client c) {
        if (c == null || c.isBot()) return RELAY_PORT;
        synchronized (relayLock) {
            int p = c.getRelayPort();
            if (p != 0 && peerRelayOwner.get(p) == c) return p;
            for (int port = PEER_RELAY_BASE; port <= PEER_RELAY_MAX; port++) {
                if (peerRelaySockets.containsKey(port)) continue;
                try {
                    final DatagramSocket s = new DatagramSocket(port);
                    final int fp = port;
                    peerRelaySockets.put(port, s);
                    peerRelayOwner.put(port, c);
                    peerSeen.put(port, new java.util.concurrent.ConcurrentHashMap<>());
                    relayStat.put(port, new long[3]);
                    relaySrcs.put(port, java.util.concurrent.ConcurrentHashMap.newKeySet());
                    relayPairLog.clear();   // fresh log budget for the new room membership
                    startRelayStatThread();
                    c.setRelayPort(port);
                    Thread t = new Thread(() -> perPlayerRelayLoop(s, fp), "udp-peer-relay-" + port);
                    t.setDaemon(true);
                    t.start();
                    Log.match("[PEER-RELAY] " + c.getLoginName() + " -> dedicated relay port " + port);
                    return port;
                } catch (Exception e) { /* port busy - try next */ }
            }
        }
        Log.match("[PEER-RELAY] NO free relay port for " + c.getLoginName() + " (range "
                + PEER_RELAY_BASE + "-" + PEER_RELAY_MAX + ") - falling back to " + RELAY_PORT);
        return RELAY_PORT;
    }

    /** Fill the two conn-block address pairs for a real peer per PEER_ENDPOINT_MODE.
     *  Returns {globalIp, globalPort, localIp, localPort}; ports are unsigned shorts widened to int.
     *  Callers write: addInteger(r[0]); addShort(htons(r[1])); addInteger(r[2]); addShort(htons(r[3])). */
    public int[] peerConnBlock(Client c) {
        int dIp = c.getUdpIp(), dPort = c.getUdpPort() & 0xffff;   // peer's observed (direct) endpoint
        int relayIp = relayIpFor(RECIPIENT.get());
        switch (PEER_ENDPOINT_MODE) {
            case 1:   // DIRECT_BOTH
                return new int[]{ dIp, dPort, dIp, dPort };
            case 2: { // HYBRID: global=relay, local=direct
                return new int[]{ relayIp, relayPortFor(c), dIp, dPort };
            }
            default: { // 0 RELAY_BOTH - this player's own relay port on the VPS
                int rp = relayPortFor(c);
                return new int[]{ relayIp, rp, relayIp, rp };
            }
        }
    }

    /** Client the roster/enter packet currently being built is addressed to (set by Room.write loops).
     *  The relay IP advertised must be the address the recipient will SEE relayed packets come from:
     *  a client running on the VPS itself receives them from 127.0.0.1, not from the public IP, and the
     *  LithTech peer layer drops datagrams whose source differs from the advertised peer endpoint. */
    public static final ThreadLocal<Client> RECIPIENT = new ThreadLocal<>();
    private static final int LOOPBACK_IP = 0x0100007F;   // 127.0.0.1 in the LE int layout used here

    private int relayIpFor(Client recipient) {
        if (recipient != null && recipient.getIp() == LOOPBACK_IP) return LOOPBACK_IP;
        return RELAY_IP;
    }

    /** Close this player's relay port (room exit / disconnect). */
    public void releaseRelayPort(Client c) {
        if (c == null || c.isBot()) return;
        synchronized (relayLock) {
            int p = c.getRelayPort();
            c.setRelayPort(0);
            for (java.util.concurrent.ConcurrentHashMap<Client, java.net.InetSocketAddress> m : peerSeen.values()) m.remove(c);
            if (p == 0 || peerRelayOwner.get(p) != c) return;
            peerRelayOwner.remove(p);
            peerSeen.remove(p);
            DatagramSocket s = peerRelaySockets.remove(p);
            if (s != null) s.close();
            Log.match("[PEER-RELAY] released port " + p + " (" + c.getLoginName() + ")");
        }
    }

    private void perPlayerRelayLoop(DatagramSocket sock, int myPort) {
        byte[] buf = new byte[2048];
        while (!sock.isClosed()) {
            DatagramPacket p = new DatagramPacket(buf, buf.length);
            try { sock.receive(p); }
            catch (Exception e) { if (sock.isClosed()) return; continue; }
            try { relayToOwner(myPort, p); }
            catch (Exception e) { Log.match("[PEER-RELAY] err on " + myPort + ": " + e); }
        }
    }

    private boolean knownEndpoint(Client u, int ip, int port, java.net.InetSocketAddress src) {
        if (u.getUdpIp() == ip && (u.getUdpPort() & 0xffff) == port) return true;
        for (java.util.concurrent.ConcurrentHashMap<Client, java.net.InetSocketAddress> m : peerSeen.values()) {
            java.net.InetSocketAddress a = m.get(u);
            if (a != null && a.equals(src)) return true;
        }
        return false;
    }

    /** A datagram arrived on ownerPort (the relay endpoint of player O): forward it to O, from the sender's port. */
    private void relayToOwner(int ownerPort, DatagramPacket p) {
        Client owner = peerRelayOwner.get(ownerPort);
        if (owner == null) return;
        Room room = getRoomWithNumber(owner.getRoomNumber());
        if (room == null) return;

        java.net.InetSocketAddress src = new java.net.InetSocketAddress(p.getAddress(), p.getPort());
        int srcIp = ipToInt(p.getAddress());
        int srcPort = p.getPort() & 0xffff;
        statInc(ownerPort, 0);
        java.util.Set<String> srcSet = relaySrcs.get(ownerPort);
        if (srcSet != null && srcSet.size() < 8) srcSet.add(src.getAddress().getHostAddress() + ":" + src.getPort());

        // the owner talking to its own relay port is never peer traffic (and must not be mistaken for a
        // same-IP peer, e.g. two players in the same house / on the same PC)
        if (owner.getUdpIp() == srcIp && (owner.getUdpPort() & 0xffff) == srcPort) {
            statInc(ownerPort, 2);
            if (pairLogOk("self:" + ownerPort))
                Log.match("[PEER-RELAY SELF] " + owner.getLoginName() + " " + src + " escribio a su PROPIO puerto :" + ownerPort + " (ignorado)");
            return;
        }

        java.util.List<Client> cands = new java.util.ArrayList<>();
        for (Client u : room.getUsers()) if (u != null && u != owner && !u.isBot()) cands.add(u);

        // 1) exact endpoint we already know  2) unique public-IP match among the other room members
        Client sender = null;
        for (Client u : cands) if (knownEndpoint(u, srcIp, srcPort, src)) { sender = u; break; }
        if (sender == null) {
            // v1.6.54: datagrams from a connected player who is NOT in this room (he just left it and his game
            // still sends for a few seconds) were attributed to a room member by the guesses below (seen 11-07
            // 21:32: bombert's packets relayed "as" admin/aoeleon), which poisoned peerSeen and sent the room's
            // traffic to the player who had left. Drop them.
            java.util.List<Client> all;
            synchronized (this) { all = new java.util.ArrayList<>(getClientList()); }
            for (Client x : all) {
                if (x == null || x.isBot() || x == owner || cands.contains(x)) continue;
                if (x.getUdpIp() == srcIp && (x.getUdpPort() & 0xffff) == srcPort) {
                    relayDrop.incrementAndGet();
                    statInc(ownerPort, 2);
                    if (pairLogOk("gone:" + ownerPort + ":" + src))
                        Log.match("[PEER-RELAY DROP] " + src + " -> port " + ownerPort + " (" + owner.getLoginName()
                                + "): es de " + x.getLoginName() + ", que no esta en la sala");
                    return;
                }
            }
            int hits = 0;
            for (Client u : cands) if (u.getIp() == srcIp || u.getUdpIp() == srcIp) { sender = u; hits++; }
            if (hits != 1) sender = null;
        }
        // 3) v1.6.26: the player's game UDP leaves from a different public IP than its TCP login
        //    (VPN split tunnel / carrier NAT pool; seen 2026-10-09: TCP 190.89.30.113, UDP 138.121.203.146):
        //    3a) unique member whose registered game UDP port matches the source port,
        //    3b) the only other human in the room, unless the datagram carries the owner's own UDP port.
        //    Before, every datagram was dropped -> READY never lit up and the client ended in C114.
        if (sender == null) {
            int hits = 0;
            Client byPort = null;
            for (Client u : cands) if ((u.getUdpPort() & 0xffff) == srcPort && srcPort != 0) { byPort = u; hits++; }
            if (hits == 1) sender = byPort;
            else if (cands.size() == 1
                    && ((owner.getUdpPort() & 0xffff) != srcPort || (cands.get(0).getUdpPort() & 0xffff) == srcPort))
                sender = cands.get(0);
            if (sender != null && pairLogOk("ipmismatch:" + ownerPort + ":" + src))
                Log.match("[PEER-RELAY] " + src + " -> port " + ownerPort + " identificado como "
                        + sender.getLoginName() + " (IP distinta a la del login: VPN o NAT del proveedor)");
        }
        if (sender == null) {
            relayDrop.incrementAndGet();
            statInc(ownerPort, 2);
            if (pairLogOk("drop:" + ownerPort + ":" + src))
                Log.match("[PEER-RELAY DROP] " + src + " -> port " + ownerPort + " (" + owner.getLoginName()
                        + "): sender not identified among " + cands.size() + " peer(s)");
            return;
        }

        // learn the sender's NAT endpoint toward THIS relay port (used when O's traffic goes back to S from here)
        peerSeen.computeIfAbsent(ownerPort, k -> new java.util.concurrent.ConcurrentHashMap<>()).put(sender, src);

        int senderPort = relayPortFor(sender);
        DatagramSocket out = peerRelaySockets.get(senderPort);
        if (out == null) return;

        java.net.InetSocketAddress dest = null;
        java.util.concurrent.ConcurrentHashMap<Client, java.net.InetSocketAddress> seenOnSender = peerSeen.get(senderPort);
        if (seenOnSender != null) dest = seenOnSender.get(owner);           // owner's mapping toward senderPort
        if (dest == null && owner.getUdpIp() != 0 && (owner.getUdpPort() & 0xffff) != 0)
            dest = intToAddr(owner.getUdpIp(), owner.getUdpPort() & 0xffff); // registered match-UDP endpoint
        if (dest == null) {
            relayDrop.incrementAndGet();
            statInc(ownerPort, 2);
            if (pairLogOk("wait:" + sender.getLoginName() + ">" + owner.getLoginName()))
                Log.match("[PEER-RELAY WAIT] " + sender.getLoginName() + " -> " + owner.getLoginName()
                        + ": destination UDP endpoint not known yet");
            return;
        }

        byte[] data = java.util.Arrays.copyOf(p.getData(), p.getLength());
        try {
            out.send(new DatagramPacket(data, data.length, dest));
            long f = relayFwd.incrementAndGet();
            statInc(ownerPort, 1);
            if (pairLogOk("fwd:" + sender.getLoginName() + ">" + owner.getLoginName())) {
                StringBuilder hx = new StringBuilder();
                for (int i = 0; i < Math.min(data.length, 24); i++) hx.append(String.format("%02x ", data[i] & 0xff));
                Log.match("[PEER-RELAY] " + sender.getLoginName() + " " + src + " -> :" + ownerPort
                        + " => from :" + senderPort + " to " + owner.getLoginName() + " " + dest
                        + " (" + data.length + "B, #" + f + ") = " + hx.toString().trim());
            }
        } catch (Exception e) { Log.match("[PEER-RELAY] send err: " + e); }
    }

    /** Server-tunnel mode (-Dwt.tunnel=false to disable). Real clients in a room send their peer traffic to the
     *  server's UDP port wrapped in a header we cannot decrypt (it is not the bf_schedule key). Instead of
     *  answering with a fake ACCEPT/PONG, forward the datagram unchanged to the other humans in the sender's
     *  room, from the same server port, to the endpoint each of them already uses with that port (NAT-safe). */
    public static final boolean TUNNEL_FORWARD = !"false".equalsIgnoreCase(System.getProperty("wt.tunnel"));
    private final java.util.concurrent.atomic.AtomicLong tunnelFwd = new java.util.concurrent.atomic.AtomicLong();

    private boolean tunnelForward(DatagramPacket packet, DatagramSocket sock) {
        int srcIp = ipToInt(packet.getAddress());
        int srcPort = packet.getPort() & 0xffff;
        Client sender = null;
        java.util.List<Client> all;
        synchronized (this) { all = new java.util.ArrayList<>(getClientList()); }
        for (Client c : all)
            if (c != null && !c.isBot() && c.getUdpIp() == srcIp && (c.getUdpPort() & 0xffff) == srcPort) { sender = c; break; }
        if (sender == null) {
            int hits = 0;
            for (Client c : all) if (c != null && !c.isBot() && c.getIp() == srcIp) { sender = c; hits++; }
            if (hits != 1) sender = null;
        }
        if (sender == null) return false;
        Room room = getRoomWithNumber(sender.getRoomNumber());
        if (room == null) return false;
        byte[] data = java.util.Arrays.copyOf(packet.getData(), packet.getLength());
        int sent = 0;
        for (Client u : room.getUsers()) {
            if (u == null || u == sender || u.isBot() || u.getUdpIp() == 0 || (u.getUdpPort() & 0xffff) == 0) continue;
            java.net.InetSocketAddress dest = intToAddr(u.getUdpIp(), u.getUdpPort() & 0xffff);
            if (dest == null) continue;
            try {
                sock.send(new DatagramPacket(data, data.length, dest));
                sent++;
                if (pairLogOk("tun:" + sender.getLoginName() + ">" + u.getLoginName())) {
                    StringBuilder hx = new StringBuilder();
                    for (int i = 0; i < Math.min(data.length, 24); i++) hx.append(String.format("%02x ", data[i] & 0xff));
                    Log.match("[TUNNEL] " + sender.getLoginName() + " -> :" + sock.getLocalPort() + " => " + u.getLoginName()
                            + " " + dest + " (" + data.length + "B, #" + tunnelFwd.incrementAndGet() + ") = " + hx.toString().trim());
                }
            } catch (Exception e) { Log.match("[TUNNEL] send err: " + e); }
        }
        return sent > 0;
    }

    /** Server match endpoint (RELAY_PORT 40710, handed out in 0x1201): the server answers the LithTech
     *  handshake / ms probe here. It never forwards - player-to-player traffic uses the per-player ports. */
    private void relayLoop() {
        while (true) {
            byte[] buf = new byte[2048];
            DatagramPacket p = new DatagramPacket(buf, buf.length);
            try {
                relaySocket.receive(p);
                byte[] raw = java.util.Arrays.copyOf(p.getData(), p.getLength());
                processUdp(new DatagramPacket(raw, raw.length, p.getAddress(), p.getPort()), relaySocket);
            }
            catch (Exception e) { }
        }
    }

    private long matchPktCount = 0;   // rate-limit the CONNECTED match-packet log
    private LTMatchCrypto matchCrypto;   // LithTech connected-UDP Blowfish (loaded from bf_schedule.bin)
    private int ourConnectSent = 0;   // reverse-direction (peer-initiated) CONNECTs sent
    private boolean reverseUp = false;   // client ACCEPTed our reverse CONNECT

    /** Process a UDP datagram. Returns true if the packet was handled as a server-directed
     *  control/handshake packet (LTNet, Blowfish match-UDP, type-2 register) and should NOT
     *  be forwarded to peers. Returns false if the packet is unknown/unhandled relay traffic. */
    private boolean processUdp(DatagramPacket packet, DatagramSocket replySock)
    {
        byte msg[] = packet.getData();
        // ---- UDP DIAGNOSTIC LOGGING ----
        // Dump the raw datagram + the session key the client sent, and compare it against every
        // stored TCP client's session key, so we can see EXACTLY why getClient() misses.
        StringBuilder raw = new StringBuilder();
        for (int i = 0; i < msg.length; i++) raw.append(String.format("%02x ", msg[i] & 0xff));
        String _src = packet.getAddress().getHostAddress() + ":" + packet.getPort();
        Log.udp("[UDP] raw(" + msg.length + ") from " + _src + " -> :" + replySock.getLocalPort() + " = " + raw.toString().trim()
                + "  (msg[0]=" + (msg.length > 0 ? (msg[0] & 0xff) : -1) + ")");

        // ---- LithTech Titan UNCONNECTED handshake (the real match-UDP gate) ----
        // The engine's match UDP is the LithTech connectionless handshake: [uint32 TOKEN][3-bit sub][payload],
        // a bitstream packed LSB-first (see LTNet, ported from ltjs udpdriver.cpp). The client's CC FF 00 00...
        // packet is TOKEN=0x0000FFCC + sub=0 (QUERY). A verbatim echo keeps sub=0 (a *request*), so the client
        // never sees a *_RESPONSE and never advances its connection state machine -> C114 timeout. Reply with
        // the matching *_RESPONSE. CONNECT_RESPONSE(accept) is the state gate that flips it to "connected".
        if (LTNet.isUnconnected(msg))
        {
            int sub = LTNet.MSG_QUERY;
            int qNum = 0;
            LTNet.Reader r = null;
            if (msg.length >= 4) {
                try {
                    r = new LTNet.Reader(msg);
                    r.seekTo(32);                                  // skip the 32-bit token
                    sub = (int) r.readBits(LTNet.MSG_BITS);
                    if (sub == LTNet.MSG_QUERY) {
                        try { qNum = (int) r.readBits(8); } catch (Exception ignored) {}
                    }
                } catch (Exception ignored) {}
            }
            byte[] resp = null;
            switch (sub) {
                case LTNet.MSG_QUERY:
                    resp = LTNet.queryResponse("WolfTeam", qNum, false, 0);
                    Log.ltnet("[LTNET] QUERY (sub=0, qNum=" + qNum + ") from " + _src + " -> QUERY_RESPONSE");
                    // CRITICAL C114 FIX: The client sends MSG_QUERY but never transitions to MSG_CONNECT
                    // on its own. Immediately send CONNECT_RESPONSE (accept=true), reverse CONNECT, and
                    // Blowfish ACCEPT+PONG so the client flips to CONNECTED state, calculates latency,
                    // and activates READY/START.
                    try {
                        if (msg.length == 2) {
                            replySock.send(new DatagramPacket(msg, msg.length, packet.getAddress(), packet.getPort()));
                        }
                        byte[] cResp = LTNet.connectResponse(true, false);
                        replySock.send(new DatagramPacket(cResp, cResp.length, packet.getAddress(), packet.getPort()));
                        Log.ltnet("[LTNET] auto-sent CONNECT_RESPONSE (accept) -> " + _src);

                        LTNet.Writer w = new LTNet.Writer();
                        w.writeUInt32(LTNet.TOKEN);
                        w.writeBits(LTNet.MSG_CONNECT, LTNet.MSG_BITS);
                        w.writeBool(true);
                        byte[] ourConn = w.toBytes();
                        replySock.send(new DatagramPacket(ourConn, ourConn.length, packet.getAddress(), packet.getPort()));
                        Log.ltnet("[LTNET] auto-sent reverse CONNECT -> " + _src);

                        if (matchCrypto != null && msg.length >= 16) {
                            byte[] accept = matchCrypto.buildAcceptFromConnect(msg);
                            replySock.send(new DatagramPacket(accept, accept.length, packet.getAddress(), packet.getPort()));
                            byte[] pong = matchCrypto.buildPongFromPing(msg, LTMatchCrypto.SUB_PONG);
                            replySock.send(new DatagramPacket(pong, pong.length, packet.getAddress(), packet.getPort()));
                            Log.match("[LTNET->MATCH] auto-sent Blowfish ACCEPT + PONG -> " + _src);
                        }
                    } catch (Exception e) { Log.ltnet("[LTNET] auto-connect err: " + e); }
                    break;
                case LTNet.MSG_CONNECT:
                    resp = LTNet.connectResponse(true, false);
                    Log.ltnet("[LTNET] CONNECT (sub=2) from " + _src + " -> CONNECT_RESPONSE (accept)");
                    try {
                        LTNet.Writer w = new LTNet.Writer();
                        w.writeUInt32(LTNet.TOKEN);
                        w.writeBits(LTNet.MSG_CONNECT, LTNet.MSG_BITS);
                        w.writeBool(true);
                        byte[] ourConn = w.toBytes();
                        replySock.send(new DatagramPacket(ourConn, ourConn.length, packet.getAddress(), packet.getPort()));
                        if (matchCrypto != null && msg.length >= 16) {
                            byte[] accept = matchCrypto.buildAcceptFromConnect(msg);
                            replySock.send(new DatagramPacket(accept, accept.length, packet.getAddress(), packet.getPort()));
                            byte[] pong = matchCrypto.buildPongFromPing(msg, LTMatchCrypto.SUB_PONG);
                            replySock.send(new DatagramPacket(pong, pong.length, packet.getAddress(), packet.getPort()));
                        }
                    } catch (Exception e) {}
                    break;
                case LTNet.MSG_PING:
                    long ping = (r != null) ? r.readBits(LTNet.PING_BITS) : 0;
                    resp = LTNet.pingResponse(ping);
                    Log.ltnet("[LTNET] PING (sub=4) from " + _src + " -> PING_RESPONSE");
                    break;
                default:
                    Log.ltnet("[LTNET] unconnected sub=" + sub + " from " + _src + " (no handler)");
            }
            if (resp != null) {
                try {
                    replySock.send(new DatagramPacket(resp, resp.length, packet.getAddress(), packet.getPort()));
                    StringBuilder rb = new StringBuilder();
                    for (byte b : resp) rb.append(String.format("%02x ", b & 0xff));
                    Log.ltnet("[LTNET] reply(" + resp.length + ")=" + rb.toString().trim() + " -> " + _src);
                } catch (Exception e) { Log.ltnet("[LTNET] reply err: " + e); }
            }
            return true;  // LTNet handshake - consumed, do not relay
        }

        if(msg[0] != 2)  // handle ALL connected-UDP (Blowfish can start with any byte incl. 0xCC)
        {
            // LithTech CONNECTED-UDP: packet = [Blowfish(8B header)][plaintext 8B payload]. Decrypt the header;
            // if it's a CONNECT (type field header[4]&0x3F == 0), reply with the CONNECT-ACCEPT (type=1) the
            // driver waits for (Ghidra validate @0x1A87AEE8). That completes the match-UDP session -> the client
            // can measure ms and load in.
            matchPktCount++;
            if (msg.length == 16) {
                if (matchCrypto != null) {
                    byte[] hdr = matchCrypto.decryptHeader(msg);
                    if (LTMatchCrypto.fingerprintOk(hdr)) {
                        int type = hdr[4] & 0x3F, sub = hdr[6] & 0xff, sess = LTMatchCrypto.session(hdr);
                        if (LTMatchCrypto.isConnect(hdr)) {                     // client CONNECT -> ACCEPT (+ reverse CONNECT)
                            try {
                                byte[] accept = matchCrypto.buildAcceptFromConnect(msg);
                                replySock.send(new DatagramPacket(accept, accept.length, packet.getAddress(), packet.getPort()));
                                if (matchPktCount <= 6 || matchPktCount % 200 == 0)
                                    Log.match("[MATCH] CONNECT session=0x" + Integer.toHexString(sess)
                                            + " from " + _src + " -> sent ACCEPT");
                            } catch (Exception e) { Log.match("[MATCH] accept/connect err: " + e); }
                        } else if (type == LTMatchCrypto.TYPE_ACCEPT && sub == 0x08) {   // client's ACCEPT to OUR connect
                            if (!reverseUp) {
                                reverseUp = true;
                                Log.match("[MATCH] <- client ACCEPT to our CONNECT (session=0x" + Integer.toHexString(sess)
                                        + ") - REVERSE DIRECTION UP (bidirectional established)");
                            }
                        } else {                                                // type=1 sub=0x0c -> PING (ms probe)
                            try {
                                byte[] pong = matchCrypto.buildPongFromPing(msg, LTMatchCrypto.SUB_PONG);
                                replySock.send(new DatagramPacket(pong, pong.length, packet.getAddress(), packet.getPort()));
                            } catch (Exception e) { Log.match("[MATCH] pong err: " + e); }
                            if (matchPktCount <= 40 || matchPktCount % 100 == 0) {
                                StringBuilder hx = new StringBuilder();
                                for (byte b : hdr) hx.append(String.format("%02x ", b & 0xff));
                                Log.match("[MATCH] PING sub[6]=0x" + Integer.toHexString(sub) + " session=0x" + Integer.toHexString(sess)
                                        + " hdr=" + hx.toString().trim() + " from " + _src + " -> PONG (sub=0x" + Integer.toHexString(LTMatchCrypto.SUB_PONG) + ", ts echoed)");
                            }
                        }
                        return true;  // Blowfish 16B match-UDP packet handled - do not relay
                    } else {
                        // Not encrypted with the server schedule -> peer traffic the client routes through the
                        // server (the joiner's 16B = 8B header + the same 8B it sends to the peer directly).
                        if (TUNNEL_FORWARD && tunnelForward(packet, replySock)) return true;
                        // Fingerprint did not match the server schedule. This port is a SERVER endpoint
                        // (40707/40708/40710): player-to-player traffic now goes through the per-player relay
                        // ports (40711+), so here we only answer as the server (solo/bot behaviour).
                        try {
                            byte[] accept = matchCrypto.buildAcceptFromConnect(msg);
                            replySock.send(new DatagramPacket(accept, accept.length, packet.getAddress(), packet.getPort()));
                            byte[] pong = matchCrypto.buildPongFromPing(msg, LTMatchCrypto.SUB_PONG);
                            replySock.send(new DatagramPacket(pong, pong.length, packet.getAddress(), packet.getPort()));
                            byte[] ltAccept = LTNet.connectResponse(true, false);
                            replySock.send(new DatagramPacket(ltAccept, ltAccept.length, packet.getAddress(), packet.getPort()));
                            if (matchPktCount <= 10 || matchPktCount % 50 == 0)
                                Log.match("[MATCH-FALLBACK] 16B from " + _src + " -> ACCEPT+PONG (#" + matchPktCount + ")");
                        } catch (Exception e) { Log.match("[MATCH-FALLBACK] err: " + e); }
                        return true;  // handled
                    }
                } else {
                    // No crypto loaded: answer with LTNet connect response
                    try {
                        byte[] ltAccept = LTNet.connectResponse(true, false);
                        replySock.send(new DatagramPacket(ltAccept, ltAccept.length, packet.getAddress(), packet.getPort()));
                        if (matchPktCount <= 10 || matchPktCount % 50 == 0) {
                            Log.match("[MATCH-LTNET] 16B packet from " + _src + " -> sent LTNet CONNECT_RESPONSE (#" + matchPktCount + ")");
                        }
                    } catch (Exception e) { Log.match("[MATCH-LTNET] err: " + e); }
                    return true;  // no-crypto reply - do not relay
                }
            }
            // For packets with length != 16 (e.g. 8B token, 12B p2p coordinates), DO NOT REFLECT back to sender.
            if (TUNNEL_FORWARD && tunnelForward(packet, replySock)) return true;
            return false;  // not a 16B Blowfish packet - treat as relay data
        }

        // NOTE: 0xCC echo block REMOVED. Blowfish CONNECT packets start with encrypted bytes that can
        // be 0xCC; echoing them verbatim gave the client back its own CONNECT instead of a CONNECT_ACCEPT,
        // so the LithTech connected-UDP state machine never advanced -> ms probe never ran -> C114.

        if(msg[0] == 2 && msg.length == 16)
        {
            // ---- TYPE-2 UDP REGISTER: reply on UDP to the SOURCE (this is the WSAEWOULDBLOCK fix) ----
            // The engine's recvfrom() blocks on the socket that sent this (e.g. 127.0.0.1:53521). We store
            // the endpoint + TCP-ack it via UdpAddr() below, but the engine ALSO needs a UDP datagram back
            // to complete its match-UDP handshake - that reply was never sent (only the TCP 0x130d went out),
            // so recvfrom stayed WSAEWOULDBLOCK and the client retransmitted type-2 + looped 0x1618. Mirror
            // the proven 0xCC echo: reflect the 16 bytes verbatim to packet source. Sent FIRST (before the
            // parse/match) so the client unblocks even if matching hiccups. If Ghidra's recvfrom capture shows
            // the parser wants a transformed reply (changed type byte / server endpoint / status), refine here.
            try {
                byte[] regAck = java.util.Arrays.copyOf(msg, msg.length);
                DatagramPacket reg = new DatagramPacket(regAck, regAck.length, packet.getAddress(), packet.getPort());
                replySock.send(reg);
                Log.udp("[UDP] type-2 ACK (echo " + regAck.length + "B) -> " + _src);
            } catch (Exception e) { Log.udp("[UDP] type-2 reply err: " + e); }

            byte session_key[] = new byte [6];
            for(int i = 0; i < 6; i++)
            {
                session_key[i] = msg[i + 4];
            }
            // Sec 293 ROOT FIX: the client's SELF-REPORTED udpIp (msg[10:14]) is garbage for a real engine
            // client - it's a slice of the session token, decoding to e.g. 0x392B2A19 = 57.43.42.25, an IP
            // that isn't the host at all. Handing that to the joiner as the peer endpoint made its P2P
            // packets fly into the void -> no reply -> +0x50 never promotes -> peer (and bots) invisible.
            // Use the OBSERVED SOURCE of this UDP packet = the client's REAL reachable endpoint instead.
            int reportedIp   = (msg[10] & 0xff) + (msg[11] & 0xff)*0x100 + (msg[12] & 0xff)*0x10000 + (msg[13] & 0xff)*0x1000000;
            short reportedPort = (short) ((msg[14] & 0xff) + (msg[15] & 0xff)*0x100);
            byte[] _srcB = packet.getAddress().getAddress();
            int udpIp = (_srcB[0] & 0xff) + (_srcB[1] & 0xff)*0x100 + (_srcB[2] & 0xff)*0x10000 + (_srcB[3] & 0xff)*0x1000000;
            short udpPort = (short) packet.getPort();
            Log.udp("[UDP] type-2 self-reported ip=" + Integer.toHexString(reportedIp) + ":" + (reportedPort & 0xffff)
                    + "  |  OBSERVED src=" + packet.getAddress().getHostAddress() + ":" + packet.getPort() + " (using observed)");

            // Show the session key from the UDP packet + every stored client's key for comparison.
            StringBuilder uk = new StringBuilder();
            for (byte x : session_key) uk.append(String.format("%02x ", x & 0xff));
            Log.udp("[UDP] packet session_key(6)=" + uk.toString().trim());

            // The LAST 4 bytes of the UDP session key (msg[6..9]) = the u32 we put at 0x1301 payload
            // [3:7], which we set to the user_id. (The FIRST 2 bytes are computed client-side from
            // something other than the ack, so we match on the 4 bytes we control.)
            int udpUserId = (msg[6] & 0xff) + (msg[7] & 0xff)*0x100 + (msg[8] & 0xff)*0x10000 + (msg[9] & 0xff)*0x1000000;
            Log.udp("[UDP] last4 as user_id=" + udpUserId);

            java.util.ArrayList<Client> all = getClientList();
            Log.udp("[UDP] comparing against " + all.size() + " connected client(s):");
            Client c = null;
            for (Client cc : all) {
                byte[] sk = cc.getSessionKey();
                StringBuilder sks = new StringBuilder();
                if (sk != null) for (byte x : sk) sks.append(String.format("%02x ", x & 0xff));
                System.out.println("        client '" + cc.getLoginName() + "' userId=" + cc.getUserId()
                        + " stored key=" + sks.toString().trim());
                if (cc.getUserId() == udpUserId) c = cc;   // match on the controlled 4 bytes (user_id)
            }

            if(c != null)
            {
                Log.udp("Client found " + c.getLoginName());
                short oldPort = c.getUdpPort();
                int   oldIp   = c.getUdpIp();
                c.UdpAddr(udpIp, udpPort);  // registers the client's observed UDP source endpoint
                // ATLAS (capture-first fix): the join-time roster is broadcast BEFORE this client's
                // match-UDP endpoint is observed, so existing members (esp. the HOST) hold a stale/
                // invalid endpoint for the joiner and never arm p2p. Confirmed live: as a JOINER the
                // client sends p2p (endpoint known), but as a HOST it sends nothing (joiner endpoint
                // stale). Re-broadcast the roster now that the real endpoint is captured so every
                // member gets it and the host's connect (FUN_3418e680) fires for the joiner.
                if (oldPort != (short) udpPort || oldIp != udpIp) {
                    Room r = getRoomWithNumber(c.getRoomNumber());
                    if (r != null) {
                        RoomCharsAck reAck = new RoomCharsAck();
                        r.write(reAck);
                        Log.udp("[UDP] roster re-broadcast after " + c.getLoginName()
                                + " UDP endpoint captured -> peers can now p2p to it");
                    }
                }
            }else {
                System.out.println("Client not found");
            }
        }
        return true;  // type-2 registration - consumed, do not relay
    }
    
    public synchronized void writeToChannel(ServerMsg msg)
    {
        ArrayList<Client> clientList = getClientList();
        for (int i = 0; i < clientList.size(); i++) {
            try {
                Client c = clientList.get(i);
                if (c != null) {
                    if(c.getRoomNumber() == -1)
                        c.write(msg.getData(c.getSeqNum()), msg.getSize());
                }
            } catch (Exception ex) {

            }
        }
    }
    
    public synchronized Room createRoom(CreateAck c)
    {
        short n = 0;
        for(int i = n; i < 1000; i++)
        {
            boolean exists = false;
            for(int j = 0; j < rooms.size(); j++)
            {
                Room r = rooms.get(j);
                if(r.getRoomNumber() == i)
                {
                    exists = true;
                    break;
                }
            }
            if(!exists)
            {
                n = (short) i;
                break;
            }
        }
        //n = (short) (n + 1);
        System.out.println("Creating Room " + n + " Mode " + c.getMode() + " (0x" + Integer.toHexString(c.getMode())
                + ") Wins " + c.getWins() + " Time " + c.getTime());
        Room newRoom = new Room(c.getRoomTitle(), c.getRoomPassword(), n, c.getCapacity(), c.getMap(), c.getMode(), c.getWins(), c.getPoints(), c.getTime());
        rooms.add(newRoom);
        System.out.println("[MODE] room " + n + " -> DeathMatch=" + newRoom.isDeathMatch()
                + " AiDeathMatch=" + newRoom.isAiDeathMatch() + " Wolfhunt=" + newRoom.isWolfhunt()
                + " | lowByte=0x" + Integer.toHexString(newRoom.getMode() & 0xFF)
                + " (0x02=DM 0x80=WolfHunt) AIflag=" + ((newRoom.getMode() & 0x040000) != 0));
        if (newRoom.isAiDeathMatch())
            System.out.println("[AI] AI-Deathmatch room created (mode=0x" + Integer.toHexString(newRoom.getMode())
                    + ") - expecting client ADD_AISLOT fill");
        return newRoom;
    }
    
    public synchronized Room getRoomWithNumber(short n)
    {
        for(int i = 0; i < rooms.size(); i++)
        {
            if(rooms.get(i).getRoomNumber() == n)
                return rooms.get(i);
        }
        return null;
    }
    
    public class Room 
    {
        String title;
        String password;
        short roomNumber;
        byte roomCapacity;
        byte nUsers;
        boolean isOpen;
        boolean gameStarted;
        boolean roundStarted;
        Client users[];
        byte roomMaster;
        byte map, wins, points;
        int mode;   // full 4-byte mode (AI-DM = 0x00040202); low byte = base mode
        short time;
        short redScore, blueScore;
        long roundTime, plantTime;
        volatile boolean overtime = false;   // v1.6.38: Conquest tie at time up
        long overtimeStart;
        static final long OVERTIME_MS = 600000L;   // v1.6.42: overtime lasts until a team leads (10 min safety cap)
        ArrayList<Client> deadList;
        java.util.HashSet<Integer> aiSlots = new java.util.HashSet<Integer>();   // absolute slots held by AI
        /**
         * Pick the next EMPTY absolute slot for an AI bot.
         *
         * Binary/Ghidra (CONFIRMED): 0x1675 payload[0] is the ABSOLUTE slot index (0-17), NOT a status byte
         * (stored -> conn+0x1B6, read as getPlayerByIndex). Placement is occupancy-gated client-side: an
         * already-held slot is rejected as "access denied". So we must hand back a slot the CLIENT currently
         * sees as empty - and the client's occupancy is exactly what we told it in the roster (RoomCharsAck):
         * that ack sends each real player's slot as its index in getUsers() (0..N-1, compacted list), NOT
         * getRoomSlot() and NOT any team parity. Team is a SEPARATE field ([+3] of the record) and does not
         * drive slot selection - there is no team->slot mapping (the old 2*teamSlot+parity guess mislabelled
         * the occupied slot and dropped the bot onto a real player). clientTeam is kept only for signature
         * parity; the caller passes team straight into the ack's team field.
         */
        public synchronized byte nextFreeSlot(int clientTeam) {
            int n = Math.max(18, roomCapacity);
            boolean[] used = new boolean[n];
            // Real players occupy the SAME absolute slots the roster (RoomCharsAck) sent the client:
            // their index in getUsers() (0..size-1, compacted). Mark those so a bot never lands on one.
            ArrayList<Client> roster = getUsers();
            for (int i = 0; i < roster.size() && i < n; i++) used[i] = true;
            // AI bots already placed this session (no server-side Client object exists for them):
            for (int s : aiSlots) if (s >= 0 && s < n) used[s] = true;
            // Lowest empty absolute slot - the client fills AI slots in ascending order:
            for (int s = 0; s < n; s++) {
                if (!used[s]) { aiSlots.add(s); return (byte) s; }
            }
            return (byte) 0;
        }
        byte flags[] = new byte [5];
        byte roundNumber;
        
        public Room (String title, String password, short roomNumber, byte roomCapacity, byte map, int mode, byte wins, byte points, short time)
        {
            gameStarted = false;
            this.title = title;
            this.password = password;
            this.roomNumber = roomNumber;
            this.roomCapacity = roomCapacity;
            this.map = map;
            this.mode = mode;
            this.wins = wins;
            this.points = points;
            this.time = time;
            //users = new ArrayList<Client>();
            users = new Client[17];
            for(int i = 0; i < 17; i++)
                users[i] = null;
            roomMaster = 0;
            nUsers = 0;
            deadList = new ArrayList<Client>();
            deadList.clear();
            isOpen = true;
            roundStarted = false;
            
        }
        
        public void process()
        {
            //Process Timeout
            // v1.6.38: milliseconds (was whole seconds compared with '>', so the round ended ~1-2 s after the
            // clients' clock reached 00:00)
            long elapsedMs = System.currentTimeMillis() - roundTime;
            if (overtime && roundStarted && gameStarted && System.currentTimeMillis() - overtimeStart >= OVERTIME_MS) {
                // Conquest overtime without a tie-break: draw
                overtime = false;
                System.out.println("[ROUND] tiempo extra agotado: empate (red " + redScore + " / blue " + blueScore + ")");
                endRound((byte) 0, redScore >= wins || blueScore >= wins);
            }
            if(elapsedMs >= time * 1000L && roundStarted && gameStarted && !overtime)
            {
                if (isDeathMatch()) {
                    if (redScore >= blueScore) {
                        endRound((byte) 1, true);
                    }else endRound((byte) 2, true);
                }
                
                // v1.6.5: ONE point per timed-out round, and the round always ends here. Before, endRound
                // was only reached once someone hit `wins`, so this branch re-ran every second and handed
                // the tie-winner +1 per second until the whole match ended ("won without explanation").
                if (isIceHold()) {
                    // v1.6.38: the team with MORE players alive (not frozen) wins; the same number = draw. Before it
                    // compared deaths with '<=' so red won every round nobody died in ("siempre gana el rojo").
                    // v1.6.50: only players of this round (a late joiner / someone still in the room screen is not alive)
                    int r = getAliveCount((byte) 1);
                    int b = getAliveCount((byte) 2);
                    byte winTeam = r > b ? (byte) 1 : (r < b ? (byte) 2 : (byte) 0);
                    if (winTeam == 1) redScore++; else if (winTeam == 2) blueScore++;
                    System.out.println("[ROUND] time up: aliveRed=" + r + " aliveBlue=" + b + " -> team " + winTeam
                            + " (red " + redScore + " / blue " + blueScore + ")");
                    endRound(winTeam, redScore >= wins || blueScore >= wins);
                }
                if (isDestruction()) {
                    // v1.6.38: red plants, blue defends: time up without a bomb ticking = blue wins (planting adds
                    // 60 s to the round, so the bomb always explodes or is defused before this).
                    blueScore++;
                    System.out.println("[ROUND] time up sin bomba -> gana azul (red " + redScore + " / blue " + blueScore + ")");
                    endRound((byte) 2, blueScore >= wins);
                }
                if(isConquest() || isExconquest())
                {
                    // v1.6.36: the team holding MORE bases wins the round; the same number = draw (team 0).
                    int r = getFlagCount((byte) 1);
                    int b = getFlagCount((byte)2);
                    if (r == b) {
                        // v1.6.38: a tie goes to OVERTIME (the clients show 00:00 in red): the first base that breaks
                        // the tie ends the round at once (changeFlag); no tie-break in OVERTIME_MS = draw.
                        overtime = true;
                        overtimeStart = System.currentTimeMillis();
                        System.out.println("[ROUND] time up: bases " + r + "-" + b + " -> TIEMPO EXTRA");
                        return;
                    }
                    byte winTeam = r > b ? (byte) 1 : (byte) 2;
                    if (winTeam == 1) redScore++;
                    if (winTeam == 2) blueScore++;
                    System.out.println("[ROUND] time up: flagsRed=" + r + " flagsBlue=" + b + " -> team " + winTeam
                            + " (red " + redScore + " / blue " + blueScore + ")");
                    endRound(winTeam, redScore >= wins || blueScore >= wins);
                }
                //endRound((byte)1, true);
            }
            // v1.6.38: the clients' bomb timer is the 40 s sent in PLANTBOMB_ACK; '> 40' in whole seconds on a 1 s
            // tick ended the round up to 2 s after the explosion.
            if(plantTime != 0 && System.currentTimeMillis() - plantTime >= 40000L && roundStarted)
            {
                plantTime = 0;
                System.out.println("[ROUND] la bomba exploto -> gana rojo");
                redScore++;
                boolean bEndGame = false;
                if(redScore >= wins)
                    bEndGame = true;
                endRound((byte)1, bEndGame);
            }
        }
        
        public synchronized void write(byte buffer [], short size, Client c)
        {
            c.write(buffer, size);
        }
        
        public void write(EnterAck enterAck, Client client)
        {
            for(int i = 0; i < users.length; i++)
            {
                Client c = users[i];
                if(c != null)
                {
                    System.out.println("Sending EnterAck to " + c.getLoginName());
                    RECIPIENT.set(c);
                    try { write(enterAck.getData(c.getSeqNum(), client, EnterAck.ROOM_OK), enterAck.getSize(), c); }
                    finally { RECIPIENT.remove(); }
                }
            }
        }
        
        public void write(RoomCharsAck charsAck)
        {
            for(int i = 0; i < users.length; i++)
            {
                Client c = users[i];
                if(c != null)
                {
                    System.out.println("Sending RoomCharsAck to " + c.getLoginName());
                    RECIPIENT.set(c);
                    try { write(charsAck.getData(c.getSeqNum(), this), charsAck.getSize(), c); }
                    finally { RECIPIENT.remove(); }
                }
            }
        }
        
        public void write(AddAISlotAck aiAck)
        {
            for(int i = 0; i < users.length; i++)
            {
                Client c = users[i];
                if(c != null)
                    write(aiAck.getData(c.getSeqNum()), aiAck.getSize(), c);
            }
        }

        public void write(ExitAck exitAck)
        {
            for(int i = 0; i < users.length; i++)
            {
                Client c = users[i];
                if(c != null)
                {
                    write(exitAck.getData(c.getSeqNum()), exitAck.getSize(), c);
                }
            }
        }
        
        public void write(ChangeBossAck changeBossAck)
        {
            for(int i = 0; i < users.length; i++)
            {
                Client c = users[i];
                if(c != null)
                {
                    write(changeBossAck.getData(c.getSeqNum()), changeBossAck.getSize(), c);
                }
            }
        }
        
        public void write(ServerMsg msg)
        {
            for(int i = 0; i < users.length; i++)
            {
                Client c = users[i];
                if(c != null)
                {
                    write(msg.getData(c.getSeqNum()), msg.getSize(), c);
                }
            }
        }
        
        public synchronized void addUser(Client user)
        {
            short slot = -1;
            for(int i = 0; i < users.length; i++)
                if(users[i] == null)
                {
                    users[i] = user;
                    slot = (short)i;
                    break;
                }
            nUsers++;
            user.setRoomNumber(this.roomNumber);
            user.inMatch = false;   // v1.6.50: plays from his STARTROUND / the next round
            user.setRoomSlot(slot);
            byte userTeam = 1;
            if(getTeamCount((byte)2) < getTeamCount((byte)1))
                userTeam = 2;
            user.setRoomTeam((byte) userTeam);
            int team_slot = -1;
            for(int j = 0; j < roomCapacity; j++)
            {
                boolean bFound = false;
                for(int i = 0; i < users.length; i++)
                {
                    if(users[i] != null && users[i] != user)
                        if(users[i].getRoomTeam() == user.getRoomTeam())
                            if(users[i].getRoomTeamSlot() == j)
                            {
                                System.out.println("Joining Found Same " + users[i].getLoginName() + " " + users[i].getRoomTeam() + " " + users[i].getRoomTeamSlot());
                                bFound = true;
                            }
                }
                if(bFound == false)
                {
                    user.setRoomTeamSlot((byte) j);
                    user.setRoomSlotStatus((byte)0);
                    break;
                }
            }
        }
        
        /**
         * Seat an AI bot as a real roster member (Sec 278). The bot has no server-side connection until now,
         * so the client had no roster entry to seat and self-placed every bot at one slot -> collision.
         * This puts a socket-less bot Client in users[] at the lowest free ABSOLUTE slot; RoomCharsAck then
         * emits it with [+0] = its array index (distinct) and a distinct sessionId, so the client seats it
         * cleanly. serverTeam: 1=blue, 2=red. Returns the absolute slot, or -1 if the room is full.
         */
        public synchronized Client addBot(byte serverTeam, int nameIdx)
        {
            if (serverTeam != 1 && serverTeam != 2) {
                System.out.println("[AI] addBot REJECTED - invalid team " + serverTeam);
                return null;
            }
            // 8v8 is a 16-seat room.  A human host occupies one of those
            // seats, therefore allow at most fifteen bots globally and never
            // overfill either side beyond eight players.
            if (getTeamCount(serverTeam) >= 8 || nUsers >= 16) {
                System.out.println("[AI] addBot REJECTED - capacity team=" + serverTeam
                        + " teamCount=" + getTeamCount(serverTeam) + " users=" + nUsers);
                return null;
            }
            // SLOTTING (AI-DM, post-WolfHunt-fix): fill the LOWEST free slot (contiguous) up to the room
            // capacity, minus headroom for the client's +1 render offset. This fixes both slot bugs at once:
            // the parity-only fill left gaps (the "skip"), and the +1 pushed slots past the cap (the crash).
            // Teams now fill by AI-DM's own rules instead of a slot-parity trick. Parity path kept as a
            // fallback toggle (BOT_FILL_CONTIGUOUS=false).
            int cap = (roomCapacity > 0 && roomCapacity <= users.length) ? roomCapacity : users.length;
            // With direct slot mapping every declared room seat is usable.
            // Reserve one extra position only if a future compatibility mode
            // explicitly restores the old client-side +1 slot offset.
            int maxServerSlot = Math.min(users.length - 1,
                    cap - (BOT_COMPENSATE_PLUS1 ? 2 : 1));
            if (maxServerSlot < 0) maxServerSlot = users.length - 1;
            int slot = -1;
            if (BOT_FORCE_SLOT >= 0 && BOT_FORCE_SLOT < users.length && users[BOT_FORCE_SLOT] == null) {
                slot = BOT_FORCE_SLOT;
                System.out.println("[AI] BOT_FORCE_SLOT: forcing bot to abs slot " + slot);
            } else if (BOT_FILL_CONTIGUOUS) {
                for (int i = 0; i <= maxServerSlot; i++)
                    if (users[i] == null) { slot = i; break; }
            } else {
                int parity = (serverTeam == 1) ? 0 : 1;   // legacy: team1->even, team2->odd
                if (BOT_COMPENSATE_PLUS1) parity = 1 - parity;
                for (int i = parity; i <= maxServerSlot; i += 2)
                    if (users[i] == null) { slot = i; break; }
            }
            if(slot < 0) {
                System.out.println("[AI] addBot REJECTED - no free slot <= maxServerSlot=" + maxServerSlot
                        + " (roomCapacity=" + roomCapacity + " cap=" + cap + " nUsers=" + nUsers + " users.length="
                        + users.length + "). If only 1 bot ever seats, this cap is the culprit.");
                return null;   // no free slot within capacity (no crash-past-cap)
            }

            int seed = 0;
            for(Client u : users) if(u != null && u.isBot()) seed++;   // distinct sessionId seed per bot
            // Display name shown on the roster/scoreboard in ROSTER_ONLY mode (mode 2), where we no longer
            // send the 0x1675 string-table name ("AI EASY N"). Keep the same look via the loginName.
            Client bot = new Client("AI EASY " + (seed + 1), seed);
            users[slot] = bot;
            nUsers++;
            bot.setRoomNumber(this.roomNumber);
            bot.setRoomSlot((short) slot);
            bot.setRoomTeam(serverTeam);
            // per-team slot = lowest free index within this team (same logic as addUser)
            for(int j = 0; j < roomCapacity; j++)
            {
                boolean bFound = false;
                for(int i = 0; i < users.length; i++)
                    if(users[i] != null && users[i] != bot
                       && users[i].getRoomTeam() == serverTeam
                       && users[i].getRoomTeamSlot() == j)
                        bFound = true;
                if(!bFound) { bot.setRoomTeamSlot((byte) j); break; }
            }
            bot.setRoomSlotStatus((byte) 0);   // ATLAS: was (byte)1; visible real players have slotStatus 0 -> role/+0x1b6/+0x1b7=0. Bot had 1 -> invisible. spawnBots sets 4 at round start (same as humans).
            System.out.println("[AI] seated bot '" + bot.getLoginName() + "' -> abs slot " + slot
                    + " team " + serverTeam + " teamSlot " + bot.getRoomTeamSlot()
                    + " sessionId 0x" + Integer.toHexString(bot.getSessionId() & 0xffff)
                    + " | client should render at slot " + (slot + 1) + " = "
                    + (((slot + 1) % 2 == 0) ? "BLUE(even)" : "RED(odd)")
                    + (BOT_COMPENSATE_PLUS1 ? " [+1 compensation ON]" : " [+1 compensation OFF]"));
            return bot;
        }

        private int lastBotSpawnRound = -1;
        /**
         * Proactively spawn every AI bot in the room (Sec 282). Bots have no connection so they can't send
         * their own STARTROUND_REQ; the server must send each bot's SpawnAck (0x1443) with payload[1] = the
         * bot's roster [+0] slot. Binary confirmed FUN_3423a4c0 spawns straight off the message (slot/char),
         * not gated on UDP - so this alone fixes "invisible in-field" and "wrong slot". Runs once per round.
         */
        public synchronized void spawnBots()
        {
            // See BOT_SPAWN_MODE for what each mode sends. Live findings: 0x1675 handles the in-field body;
            // the scoreboard row comes from the status-3 promotion; two status promotions => two rows.
            if (BOT_SPAWN_MODE == 2) {   // NONE: 0x1675-only, no scoreboard row (in-field body only)
                System.out.println("[AI] BOT_SPAWN_MODE=2 (NONE): skip all player-spawn treatment (0x1675-only)");
                return;
            }
            int rn = getRoundNumber();
            if(rn == lastBotSpawnRound) return;   // already spawned this round (each human's STARTROUND calls us)
            lastBotSpawnRound = rn;
            int _botCount = 0;
            for (Client u : users) if (u != null && u.isBot()) _botCount++;
            System.out.println("[AI] spawnBots: " + _botCount + " bot(s) in the room to spawn this round"
                    + " -> if this is 1 but you added more, the regression is in SEATING (addBot cap/reject);"
                    + " if it's >1 but only one renders, it's in the client body build.");
            for(Client u : users)
            {
                if(u == null || !u.isBot()) continue;
                short teamBasic = CharacterFaction.defaultCharForTeam(u.getRoomTeam());   // room.team1 decides
                // Sec 289: a real player, at STARTROUND, gets ChangeSlotStatus(slot,4) broadcast + status=4
                // ("loaded / in-game") BEFORE its SpawnAck (GameServer STARTROUND handler). Bots never send
                // STARTROUND so they never reached status 4 -> the client won't render a body for a slot not
                // marked in-game. Mirror it: status->4, then EnterGame (entity), then Spawn (body).
                // FULL only: the status-4 "loaded" precursor. LIVE_ONLY skips it and sends just the single
                // status-3 below, to test whether ONE status promotion = ONE scoreboard row.
                if (BOT_SPAWN_MODE == 0) {
                    ChangeSlotStatus botReady = new ChangeSlotStatus((byte) u.getRoomSlot(), (byte) 4);
                    write(botReady);
                    u.setRoomSlotStatus((byte) 4);
                }
                // DOUBLE-ROW TEST: the bot is seated by BOTH 0x1675 (AI slot) AND this EnterGameAck (field
                // player) at the SAME absolute slot -> the client draws TWO scoreboard rows (live-confirmed:
                // both rows at slot 3, they moved together when the slot changed, so it's not slot-number tied).
                // Sec 292: the BODY is painted by status=3 (the ChangeSlotStatus below), NOT by EnterGame - so
                // this 0x161d is likely just a redundant roster entry. Dropped to test: body should still render
                // via SpawnAck + status3, and the phantom 2nd row should disappear. If the body vanishes, the
                // EnterGame IS load-bearing and we reconcile instead of dropping.
                // EnterGameAck botEnter = new EnterGameAck((byte) u.getRoomSlot(), u.getRoomTeam(), u.getRoomTeamSlot());
                // write(botEnter);
                // SpawnAck (0x1443): confirmed a no-op for bots (on/off = no change). Only sent in FULL.
                // Char delivery. teamBasic = 30005 (blue) / 30006 (red) by roomTeam. BOT_FORCE_CHAR (>=0)
                // overrides it to a fixed id and forces the SpawnAck to send even in LIVE_ONLY, so we can test
                // whether the bot's TEAM/COLOR (and form) come from its CHARACTER (faction/form-locked) rather
                // than a team byte the AI path can't carry. Force 30005 -> should turn the bot BLUE if so.
                short charToSpawn = (BOT_FORCE_CHAR >= 0) ? (short) BOT_FORCE_CHAR : teamBasic;
                if (BOT_SPAWN_MODE == 0 || BOT_FORCE_CHAR >= 0) {
                    SpawnAck botSpawn = new SpawnAck((byte) getRoomMaster(), (byte) u.getRoomSlot(), charToSpawn);
                    write(botSpawn);
                    System.out.println("[AI] SpawnAck char=" + charToSpawn + " for '" + u.getLoginName() + "'"
                            + (BOT_FORCE_CHAR >= 0 ? " (FORCED via BOT_FORCE_CHAR)" : " (teamBasic by roomTeam)"));
                }
                // Sec 292 BREAKTHROUGH (Binary +0x50 watchpoint): the "player is LIVE" promotion is a plain
                // TCP message - CS_FD_CHANGESLOTSTATUS_ACK 0x1603 with status=3. The server sends it for admin
                // at match-start (status 1->3, writer FUN_34187940) and that's what makes a body render. Bots
                // only got status 4 -> never promoted to live -> body built but never painted. Send 0x1603
                // (slot, 3) for the bot after its spawn, exactly as a real player gets it.
                // Team/color: EnterGameAck (0x161d) carries roomTeam into the red/blue color setter. Sent
                // before the LIVE promotion so the side is set before the body paints. This is the message
                // whose removal made bots default to red / odd slot.
                if (BOT_SEND_ENTERGAME) {
                    EnterGameAck botEnter = new EnterGameAck((byte) u.getRoomSlot(), u.getRoomTeam(), u.getRoomTeamSlot());
                    write(botEnter);
                    System.out.println("[AI] EnterGameAck (team/color) bot '" + u.getLoginName() + "' slot="
                            + u.getRoomSlot() + " team=" + u.getRoomTeam() + " teamSlot=" + u.getRoomTeamSlot());
                }
                // status-3 LIVE promotion: sent in BOTH FULL and LIVE_ONLY. Paints the body and (per the live
                // findings) adds the scoreboard row. LIVE_ONLY sends ONLY this -> testing one status = one row.
                ChangeSlotStatus botLive = new ChangeSlotStatus((byte) u.getRoomSlot(), (byte) 3);
                write(botLive);
                u.setRoomSlotStatus((byte) 3);
                System.out.println("[AI] spawn mode=" + BOT_SPAWN_MODE + " -> LIVE bot '" + u.getLoginName()
                        + "' slot=" + u.getRoomSlot() + " team=" + u.getRoomTeam()
                        + (BOT_SPAWN_MODE == 1 ? " (LIVE_ONLY: single status-3, testing ONE row)"
                                              : " (FULL: status4 + SpawnAck + status3)"));
            }
        }

        public synchronized void changeTeam(Client user)
        {
            byte newTeam = 1;
            if (user.getRoomTeam() == 1) {
                newTeam = 2;
            }
            user.setRoomTeam(newTeam);
            for(int j = 0; j < roomCapacity; j++)
            {
                boolean bFound = false;
                for(int i = 0; i < users.length; i++)
                {
                    if(users[i] != null && users[i] != user)
                        if(users[i].getRoomTeam() == user.getRoomTeam())
                            if(users[i].getRoomTeamSlot() == j)
                            {
                                System.out.println("Found Same " + users[i].getLoginName() + " " + users[i].getRoomTeam() + " " + users[i].getRoomTeamSlot());
                                bFound = true;
                            }
                }
                if(bFound == false)
                {
                    user.setRoomTeamSlot((byte) j);
                    break;
                }
            }
        }
        
        public synchronized void removeUser(Client user)
        {
            byte team = user.getRoomTeam();
            releaseRelayPort(user);   // v16: close this player's dedicated p2p relay port
            deadList.remove(user);
            for(int i = 0; i < users.length; i++)
                if(users[i] == user)
                {
                    users[i] = null;
                    if(i == roomMaster)
                        roomMaster = makeNewMaster();
                    break;
                }  
            nUsers--;
            user.setRoomNumber((short)-1);
            user.setRoomSlot((short)-1);
            // v1.6.44: Ice Hold - if the one who left was the last player alive of his team, that team is all frozen
            if (isIceHold() && roundStarted && gameStarted && (team == 1 || team == 2) && isTeamDead(team)) {
                byte w = team == 1 ? (byte) 2 : (byte) 1;
                if (w == 1) redScore++; else blueScore++;
                System.out.println("[ICEHOLD] se fue el ultimo vivo del equipo " + team + " -> gana " + w);
                endRound(w, redScore >= wins || blueScore >= wins);
            }
            user.setRoomTeam((byte)-1);
            user.setRoomTeamSlot((byte)-1);
            user.setRoomSlotStatus((byte)0);
            // Teardown (Sec 280): AI bots are real users[] members, so nUsers never reaches 0 on its own -
            // a room emptied of HUMANS would otherwise stay open with only bots (and a bot as master). Count
            // humans; if none remain, drop the bots and close the room.
            int humans = 0;
            for(Client u : users) if(u != null && !u.isBot()) humans++;
            if(humans == 0)
            {
                for(int i = 0; i < users.length; i++) users[i] = null;   // drop the bot stand-ins
                nUsers = 0;
                rooms.remove(this);
                System.out.println("[AI] room " + roomNumber + " has no humans left -> closed (bots dropped)");
                return;
            }
            if(nUsers == 0) {
                rooms.remove(this);
            }
            if(getTeamCount(team) == 0)
            {
                if(team == 2){
                    redScore++;
                    endRound((byte)1, true);
                }else if(team == 1)
                {
                    blueScore++;
                    endRound((byte)2, true);
                }
                
            }
        }
        
        public byte makeNewMaster()
        {
            byte newMaster = -1;
            for(int i = 0; i < users.length; i++)
            {
                if(users[i] != null && !users[i].isBot())   // never promote an AI bot to room master
                {
                    newMaster = (byte)i;
                    break;
                }
            }
            if(newMaster < 0)                 // only bots left; room is about to be torn down (removeUser)
                return roomMaster;
            ChangeBossAck changeBossAck = new ChangeBossAck(newMaster);
            write(changeBossAck);
            return newMaster;
        }
        
        public void startGame()
        {
            if(gameStarted == false)
            {
                gameStarted = true;
                overtime = false;
                for (int i = 0; i < 5; i++) flags[i] = 0;   // v1.6.40
                redScore = 0;
                blueScore = 0;
                roundNumber = 1;
                for (Client u : users) if (u != null) { u.matchKills = 0; u.matchDeaths = 0; }   // v1.6.27
                for(int i = 0; i < users.length; i++)
                    if(users[i] != null)
                        if(users[i].getRoomSlotStatus() == 1)
                        {
                            Client client = users[i];
                            client.setRoomSlotStatus((byte)3);
                            ChangeSlotStatus changeSlotStatus = new ChangeSlotStatus(this.getUserSlot(client), (byte)3);
                            write(changeSlotStatus);
                        }
                
            }

        }
        
        public void startRound()
        {
            roundTime = System.currentTimeMillis();
            roundStarted = true;
            overtime = false;
            // v1.6.40: bases are reset when a round ENDS (endRound), not here: the initial bases the host sends
            // could arrive before this and were wiped.
        }
        
        /** v1.6.27: GP and gold for every real player at the end of a match (bots and AI get nothing).
         *  GP: 20 for playing + 10 per kill + 50 if the team won. Gold: 100 + 30 per kill + 150 if won.
         *  The rank (emblem) follows the new GP total; the player sees it on the next login. */
        void giveMatchRewards(byte winTeam)
        {
            final Client[] list = users.clone();
            {   // v1.6.33: synchronous (localhost web calls, ~ms) so the result screen already has the reward
                Users db = new Users();
                for (Client u : list) {
                    if (u == null || u.isBot() || u.getUserId() <= 0) continue;
                    try {
                        boolean won = u.getRoomTeam() == winTeam;
                        int kills = Math.min(u.matchKills, 100);
                        int gp = 20 + 10 * kills + (won ? 50 : 0);
                        int gold = 100 + 30 * kills + (won ? 150 : 0);
                        if (u.clanChannel) {   // v1.6.31: batallas de clan -> SOLO WC (sin oro ni GP)
                            int wc = wtserver.ServerConfig.CLAN_WC_BASE + wtserver.ServerConfig.CLAN_WC_KILL * kills
                                    + (won ? wtserver.ServerConfig.CLAN_WC_WIN : 0);
                            db.addWc(u.getUserId(), wc, won ? 1 : 0);
                            u.lastGp = 0; u.lastGold = 0; u.lastBonusGp = 0; u.lastBonusGold = 0; u.lastBonusIcons = 8;   // PB icon
                            System.out.println("[REWARD] clan " + u.getLoginName() + " kills=" + kills + " won=" + won + " -> +" + wc + " WC");
                            continue;
                        }
                        // v1.6.32: EX bonus items still in time (ExitemText.dat): GP Plus 10001 +30% GP, Gold Plus
                        // 10002 +30% oro, Plus Combo 10003 +30% ambos, GP Plus x2 10015 +60% GP (no se suman entre si);
                        // se suman encima: Plus Combo Ultimate 10025 +100%, Power Plus Combo 10029 +50%, Power User 10027 +50%.
                        int[] bonus = bonusPercent(db, u.getUserId());
                        int gp0 = gp, gold0 = gold;
                        gp = gp * (100 + bonus[0]) / 100;
                        gold = gold * (100 + bonus[1]) / 100;
                        u.lastGp = gp0; u.lastGold = gold0; u.lastBonusGp = gp - gp0; u.lastBonusGold = gold - gold0; u.lastBonusIcons = bonus[2];
                        UserInfo info = db.getUserInfo(u.getUserId());
                        int total = (info != null ? info.gp : 0) + gp;
                        db.addMatchReward(u.getUserId(), gold, gp, total, won ? 1 : 0);
                        System.out.println("[REWARD] " + u.getLoginName() + " kills=" + kills + " won=" + won
                                + " bono GP+" + bonus[0] + "% oro+" + bonus[1] + "%"
                                + " -> +" + gp + " GP, +" + gold + " oro (GP total " + total + ")");
                    } catch (Exception e) {
                        System.out.println("[REWARD] error " + e);
                    }
                }
            }
        }

        boolean isPowerUser(Client c) {
            String now = new java.text.SimpleDateFormat("yyyyMMddHHmmss").format(new java.util.Date());
            for (Users.Item it : new Users().getItems(c.getUserId())) {
                if (it.id != 10027 || it.expiry == null) continue;
                String ex = it.expiry.trim();
                if (ex.equals("permanent") || (ex.length() == 14 && ex.compareTo(now) > 0)) return true;
            }
            return false;
        }

        int[] bonusPercent(Users db, int userId) {
            java.util.Set<Integer> active = new java.util.HashSet<>();
            String now = new java.text.SimpleDateFormat("yyyyMMddHHmmss").format(new java.util.Date());
            for (Users.Item it : db.getItems(userId)) {
                String ex = it.expiry == null ? "" : it.expiry.trim();
                if (ex.equals("permanent") || (ex.length() == 14 && ex.compareTo(now) > 0)) active.add(it.id);
            }
            int g = 0, o = 0;
            if (active.contains(10001)) g = Math.max(g, 30);
            if (active.contains(10015)) g = Math.max(g, 60);
            if (active.contains(10002)) o = Math.max(o, 30);
            if (active.contains(10003)) { g = Math.max(g, 30); o = Math.max(o, 30); }
            if (active.contains(10025)) { g += 100; o += 100; }
            if (active.contains(10029)) { g += 50; o += 50; }
            if (active.contains(10027)) { g += 50; o += 50; }
            // v1.6.37: icons of the BONUS column on the result screen (per-player int +0x19c, was a fixed 6 = G+GP
            // for everybody; checked in game): 2 Gold Plus, 4 GP Plus, 8 Pride Battle, 0x10 Pride Chain, 0x20 Burning, 0x100 Power User
            int icons = 0;
            if (o > 0 && !(active.contains(10027) && o == 50)) icons |= 2;
            if (g > 0 && !(active.contains(10027) && g == 50)) icons |= 4;
            if (active.contains(10027)) icons |= 0x100;
            return new int[]{g, o, icons};
        }

        public void endGame()
        {
            gameStarted = false;
        }
        
        public void endRound(byte winTeam, boolean bEndGame)
        {
            if(!roundStarted)
                return;
            roundNumber++;
            overtime = false;
            for (int i = 0; i < 5; i++) flags[i] = 0;   // v1.6.40: fresh bases for the next round
            Room room = this;
            EndRoundAck endRoundAck = new EndRoundAck(roundNumber, winTeam, (byte) redScore, (byte) blueScore);
            room.write(endRoundAck);
            EndGameAck endGameAck = new EndGameAck();
            boolean isEndGame = bEndGame;
            deadList.clear();
            if (isEndGame) {
                endGame();
                giveMatchRewards(winTeam);
            }
            roundStarted = false;
            new Timer().schedule(new TimerTask() {
                @Override
                public void run() {
                    if (!isEndGame) {
                        // v1.6.5: new round = new clock (was reusing round 1's start time, so later
                        // rounds "timed out" at once and the server picked a winner by itself).
                        plantTime = 0;
                        for (Client u : users) if (u != null) u.inMatch = u.isBot() || u.getRoomSlotStatus() == 4;
                        startRound();
                        // v1.6.44: everybody keeps his current team (see RestartRoundAck)
                        java.util.List<int[]> tl = new java.util.ArrayList<>();
                        for (Client u : getUsers()) tl.add(new int[]{ getUserSlot(u), u.getRoomTeam() });
                        room.write(new RestartRoundAck(getRoundNumber(), time, tl.toArray(new int[0][])));
                        System.out.println("[ROUND] reinicio ronda " + getRoundNumber() + " (" + time + " s, "
                                + tl.size() + " jugadores mantienen equipo)");
                    } else {
                        java.util.List<int[]> entries = new java.util.ArrayList<>();
                        for (Client u : users) {
                            if (u == null || u.isBot()) continue;
                            entries.add(new int[]{ getUserSlot(u), u.lastGold, u.lastGp, u.lastBonusGold, u.lastBonusGp, u.lastBonusIcons });
                        }
                        for (Client u : users) {   // v1.6.33: each player gets his own gold
                            if (u == null || u.isBot()) continue;
                            byte[] rec = wtserver.server.channel.UserInfoAck.record(u);
                            // v1.6.37: gold/GP of BEFORE the reward: GAMEPOINT_ACK sends the new totals and the
                            // result screen shows (new - old - bonus) as the earned amount; with the new totals
                            // here it always read "0(+bonus)".
                            addLe(rec, 6, -(u.lastGold + u.lastBonusGold));
                            addLe(rec, 22, -(u.lastGp + u.lastBonusGp));
                            EndGameAck eg = new EndGameAck(rec, entries);
                            u.write(eg.getData(u.getSeqNum()), eg.getSize());
                        }
                        for (int i = 0; i < users.length; i++) {
                            if (users[i] != null) {
                                users[i].setRoomSlotStatus((byte)0);
                            }
                        }
                    }
                }
            }, 10000);
        }
        
        private void addLe(byte[] b, int at, int delta) {
            int v = (b[at] & 0xff) | (b[at + 1] & 0xff) << 8 | (b[at + 2] & 0xff) << 16 | (b[at + 3] & 0xff) << 24;
            v = Math.max(0, v + delta);
            for (int k = 0; k < 4; k++) b[at + k] = (byte) (v >>> (8 * k));
        }

        /** v1.6.49: a player who joined an Ice Hold / Destruction round already running is shown dead (spectator)
         *  until the next round: the server sends everybody his death (killer = himself, no stats, no score). */
        public void forceDead(Client c) {
            if (c == null || getUserSlot(c) < 0) return;
            byte slot = (byte) getUserSlot(c);
            PlayerDeadAck ack = new PlayerDeadAck(new byte[]{slot, slot, 0, 0, 0, 0, 0, 0});
            ack.setScore(getRedScore(), getBlueScore());
            ack.setSlot(slot);
            if (!deadList.contains(c)) deadList.add(c);
            write(ack);
            System.out.println("[LATEJOIN] " + c.getLoginName() + " entra muerto (slot " + slot + ") hasta la proxima ronda");
        }

        public void playerDead(Client c, PlayerDeadAck playerDeadAck)
        {
            Room room = this;
            boolean bEndGame = false;
            if(c != null)
            {
                if(c.roomTeam == 2)
                {
                    if (isDeathMatch()) {
                        redScore++;
                        if (redScore >= points) {
                            endRound((byte)1, true);
                        }
                    }

                    if (isIceHold() || isDestruction()) {
                        if (!deadList.contains(c)) deadList.add(c);   // v1.6.44: no duplicates
                        if(isTeamDead(c.roomTeam))
                        {
                        redScore++;
                        if (redScore >= wins)
                            bEndGame = true;
                        endRound((byte)1, bEndGame);
                        }
                    }

                }
                    
                if (c.roomTeam == 1) {
                    if (isDeathMatch()) {
                        blueScore++;
                        if (blueScore >= points) {
                            endRound((byte)2, true);
                        }
                    }

                    if (isIceHold() || isDestruction()) {
                        if (!deadList.contains(c)) deadList.add(c);   // v1.6.44: no duplicates
                        if(isTeamDead(c.roomTeam))
                        {
                        blueScore++;
                        if (blueScore >= wins)
                            bEndGame = true;
                        endRound((byte)2, bEndGame);
                        }
                    }
                }
            }
            if (c == null) {
                System.out.println("[DEATH] ignored: victim slot did not resolve");
                return;
            }
            playerDeadAck.setScore(room.getRedScore(), room.getBlueScore());
            playerDeadAck.setSlot((byte)c.getRoomSlot());
            room.write(playerDeadAck);
            int killerSlot = playerDeadAck.getKillerSlot() & 0xff;
            if (killerSlot >= users.length || users[killerSlot] == null) {
                System.out.println("[DEATH] ignored DB stats: invalid killer slot=" + killerSlot);
                return;
            }
            if (users[killerSlot] != c) users[killerSlot].matchKills++;   // v1.6.27 reward counters
            c.matchDeaths++;
            int killer_id = users[killerSlot].getUserId();
            int dead_id = c.getUserId();
            if (users[killerSlot] == c) {   // v1.6.31: suicide / fall: only a death, never a kill
                if (dead_id > 0 && !isPowerUser(c)) new Users().registerDeath(dead_id);
                return;
            }
            // Synthetic AI clients have user_id=0. Never feed those IDs to
            // foreign-keyed kill_log/users updates.
            if (killer_id > 0 && dead_id > 0) {
                Users userDb = new Users();
                if (playerDeadAck.isHeadshot()) userDb.addStatKills(killer_id, 1, 0, 0);   // v1.6.36
                if (isPowerUser(c)) {   // v1.6.33: Power User = "No Death Count": only the killer's kill counts
                    userDb.registerKillOnly(killer_id);
                    return;
                }
                userDb.registerKill(killer_id, dead_id);
            } else {
                System.out.println("[DEATH] AI event: killerId=" + killer_id + " victimId=" + dead_id
                        + " (score broadcast only, no account DB update)");
            }
        }
        
        public void plantBomb()
        {
            plantTime = System.currentTimeMillis();
            roundTime = roundTime + 60000;
        }
        
        public void removeBomb()
        {
            plantTime = 0;
            blueScore++;
            boolean bEndGame = false;
            if (blueScore >= wins) {
                bEndGame = true;
            }
            endRound((byte)2, bEndGame);
        }
        
        public void changeFlag(byte flag, byte team)
        {
            // v1.6.36: the client also sends this message in Deathmatch (flags 0-4): only base modes use it.
            // Payload [base 0-4][0 = neutral, 1, 2]. All 5 bases start neutral, so "all bases equal" ended the
            // round as a DRAW as soon as a base went back to neutral (~20 s after the start). A round is won
            // only when ONE TEAM holds all 5 bases.
            // v1.6.40: the base state is stored whenever the match runs (the host also sends the bases each team owns
            // when a round starts - they were dropped if they arrived a moment before STARTROUND, so the server
            // counted 2-2 while the players saw 2-3). Results are only decided while the round runs.
            if (!(isConquest() || isExconquest()) || !gameStarted || team < 0 || team > 2)
                return;
            if(flag >= 0 && flag < 5)
            {
                flags[flag] = team;
            }
            if (!roundStarted)
                return;
            if (overtime) {
                // v1.6.42: tester rules - overtime ends as soon as one team has MORE bases, either because it
                // conquered one or because it took one away from the other team (that base turns neutral).
                int r = getFlagCount((byte) 1), b = getFlagCount((byte) 2);
                if (r != b) {
                    overtime = false;
                    byte w = r > b ? (byte) 1 : (byte) 2;
                    if (w == 1) redScore++; else blueScore++;
                    System.out.println("[ROUND] tiempo extra: bases " + r + "-" + b + " -> gana team " + w
                            + " (red " + redScore + " / blue " + blueScore + ")");
                    endRound(w, redScore >= wins || blueScore >= wins);
                    for (int i = 0; i < 5; i++) flags[i] = 0;
                    return;
                }
            }
            if (team == 0)
                return;
            boolean same = true;
            for(int i = 0; i < 5; i++)
            {
                if(flags[i] != flags[0])
                {
                    same = false;
                    break;
                }
            }
            if(same)
            {
                boolean bEndGame = false;
                if(team == 1)
                    redScore++;
                else if(team == 2)
                    blueScore++;
                if (redScore >= wins || blueScore >= wins)
                    bEndGame = true;
                endRound(team, bEndGame);
                
                for(int i = 0; i < 5; i++)
                    flags[i] = 0;
            }
        }
        
        public int getFlagCount(byte team)
        {
            int count = 0;
            for(int i = 0; i < 5; i++)
                if(flags[i] == team)
                    count++;
            return count;
        }
        
        public ArrayList<Client> getUsers()
        {
            ArrayList<Client> clients = new ArrayList<Client>();
            for(int i = 0; i < users.length; i++)
                if(users[i] != null)
                {
                    clients.add(users[i]);
                }
            return clients;
        }
        
        public byte getUserSlot(Client c)
        {
            for(int i = 0; i < users.length; i++)
            {
                if(users[i] == c)
                    return (byte)i;
            }
            return -1;
        }
        
        public short getRoomNumber()
        {
            return roomNumber;
        }

        public String getRoomTitle()
        {
            return title;
        }
 
        public String getRoomPassword()
        {
            return password;
        }
        
        public byte getNumberOfUsers()
        {
            return nUsers;
        }
        
        public byte getMap() {
            return map;
        }

        public int getMode() {
            return mode;
        }

        public byte getWins() {
            return wins;
        }

        public byte getPoints() {
            return points;
        }

        public byte getCapacity() {
            return roomCapacity;
        }

        public short getTime() {
            return time;
        }
      
        public short getRedScore() {
            return redScore;
        }
        
        public short getBlueScore() {
            return blueScore;
        }
        
        public short getCurrentTime()
        {
            long currentTime = (short) ((System.currentTimeMillis() - roundTime) / 1000);
            System.out.println("Current Time " + currentTime + " " + (short) (time - currentTime));
            return (short) (time - currentTime);
        }
        
        public byte getRoundNumber()
        {
            return roundNumber;
        }
        
        public boolean isDeathMatch()
        {
            int m = mode & 0xFF;
            if(m == 2 || m == 18 || m == 10)
                return true;
            return false;
        }
        public boolean isAiDeathMatch()
        {
            // AI Deathmatch = base DM (0x02) tagged with the AI flag in the upper bytes (0x040000).
            return (mode & 0x040000) != 0;
        }
        public boolean isConquest() {
            int m = mode & 0xFF;
            if (m == 1 || m == 17 || m == 9 || m == 129) {
                return true;
            }
            return false;
        }
        public boolean isIceHold()
        {
            int m = mode & 0xFF;
            if(m == 32 || m == 48)
                return true;
            return false;
        }
        public boolean isDestruction() {
            int m = mode & 0xFF;
            if (m == 4 || m == 20 || m == 132) {
                return true;
            }
            return false;
        }
        public boolean isExconquest() {
            int m = mode & 0xFF;
            if (m == 65) {
                return true;
            }
            return false;
        }
        public boolean isWolfhunt() {
            int m = mode & 0xFF;
            if (m == 128) {
                return true;
            }
            return false;
        }
        public boolean isFull()
        {
            return roomCapacity == nUsers;
        }
        public int getTeamCount(byte team)
        {
            int count = 0;
            for(int i = 0; i < 17; i++)
            {
                Client c = users[i];
                if(c != null)
                {
                    if(c.getRoomTeam() == team)
                        count++;
                }
            }
            return count;
        }
        public int getTeamReadyCount(byte team)
        {
            int count = 0;
            for(int i = 0; i < 17; i++)
            {
                Client c = users[i];
                if(c != null)
                {
                    if(c.getRoomTeam() == team && (c.getRoomSlotStatus() > 0 || c.isBot()))
                        count++;   // bots are AI: always "ready" so an AI-filled team satisfies the start gate
                }
            }
            return count;
        }
        public boolean isTeamDead(byte team)
        {
            if(isDestruction() && (plantTime != 0 && team == 2) )
                return false;
            // v1.6.44: count only frozen players still in the room, and never "all frozen" for an empty team
            // v1.6.50: a team is all frozen when none of ITS PLAYERS OF THIS ROUND is alive. Before, a player who had
            // just entered the room (still in the room screen or loading) counted as alive: the round did not end
            // after killing the last enemy, and at time up his team won with "more players alive".
            int total = 0;
            for (Client c : users) if (c != null && c.getRoomTeam() == team && (c.inMatch || c.isBot())) total++;
            return total > 0 && getAliveCount(team) == 0;
        }
        public int getAliveCount(byte team)
        {
            int n = 0;
            for (Client c : users)
                if (c != null && c.getRoomTeam() == team && (c.inMatch || c.isBot()) && !deadList.contains(c)) n++;
            return n;
        }
        public int getTeamDeadCount(byte team)
        {
            java.util.HashSet<Client> seen = new java.util.HashSet<Client>();
            for (Client c : deadList)
                if (c != null && c.getRoomTeam() == team && getUserSlot(c) >= 0) seen.add(c);
            return seen.size();
        }
        public int getRoomMaster()
        {
            return roomMaster;
        }
        public void userRevived(Client c) {
            while (deadList.remove(c)) { }
        }
        /** v1.6.44: the frozen teammate in that slot (room slot, the one PlayerDeadAck sends), else by index. */
        public Client findRevived(int slot, byte team) {
            for (Client u : users)
                if (u != null && u.getRoomSlot() == slot && deadList.contains(u)) return u;
            if (slot >= 0 && slot < users.length && users[slot] != null && deadList.contains(users[slot]))
                return users[slot];
            return null;
        }
    }
    @Override
    public synchronized void removeClient(Client c)
    {
        int n = c.getRoomNumber();
        if(n >= 0)
        {
            Room room = getRoomWithNumber((short) n);
            if(room != null)
            {
                ExitAck exitAck = new ExitAck(room.getUserSlot(c));
                room.write(exitAck);
                room.removeUser(c);
            }
        }
        releaseRelayPort(c);
        super.removeClient(c);
    }
}
