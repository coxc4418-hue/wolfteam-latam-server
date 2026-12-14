/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */

package wtserver;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;
import wtserver.client.ClientMsg;
import wtserver.client.ServerMsg;

/**
 * Broker per-connection reader/writer - CRYPTO transport version.
 *
 * The real client ENCRYPTS the broker connection:
 *   header(8B): whiten + modified-Blowfish-ECB (key "WolfTeam")
 *   payload:    AES-128-ECB, [6]*16 bytes
 * So we DECODE on read (header -> real msgId/seq/blockCount, then decrypt payload) and ENCODE
 * on write (ServerMsg builds a plaintext frame; we whiten+BF the header and AES the payload).
 * BrokerCrypto provides decodeHeader/msgId/seq/payloadBlocks/checksumOk/decodePayload/encodeFrame.
 *
 * Also: survives bad/oversized frames (logs + resyncs instead of crashing) and logs every
 * RX/TX so the broker traffic is visible.
 *
 * @author MSI
 */
public class Client {
    private Server server;
    private Socket socket;
    private byte recv_buffer[] = new byte [8192];
    private byte send_buffer[] = new byte [8192];
    private byte session_key[] = new byte [6];//{0x31, 0x08, 0x07, (byte)0xF0, 0x18, 0x04};//new byte [6];
    DataInputStream in = null;
    DataOutputStream out = null;
    short seqNum = 0;
    int udpIp = 0;
    short udpPort = 0;
    int relayPort = 0;   // per-player relay port (fixes N>=3 conn-block endpoint collision); 0 = unassigned
    int Ip = 0;
    short Port = 0;
    int advertisedIp = wtserver.ServerConfig.ADVERTISED_IP;   // the LOCAL interface this client connected on -> what we hand back so it can reach us (127.0.0.1 for local, Hamachi IP for remote). Falls back to the config constant (bots / wildcard).
    short roomNumber = -1, roomSlot = -1;
    byte roomTeam = -1, roomTeamSlot = -1, roomSlotStatus = 0;
    byte userLevel = 0;
    public int matchKills = 0, matchDeaths = 0;
    /** v1.6.33: last match reward, shown on the result screen (GamePointsAck). */
    public volatile boolean inMatch = false;    // v1.6.50: plays the current round (Ice Hold / Destruction counts)
    public volatile boolean lateJoin = false;   // v1.6.38: entered a match already running
    public volatile int lastBonusIcons = 0;   // v1.6.37: BONUS icons on the result screen
    public volatile int lastGold = 0, lastGp = 0, lastBonusGold = 0, lastBonusGp = 0;   // v1.6.27: for the end-of-match GP/gold reward
    int user_id = 0;
    private boolean udpKicked = false;   // one-shot: have we sent the 0x130D UDP-bootstrap kick on this conn?
    private boolean isBot = false;        // AI-bot roster stand-in (no socket, no networking)

    private String loginName, callSign;

    /** v1.6.31: entro por el puerto del canal de clanes (clan.channel_port): solo jugadores con clan,
     *  y sus partidas pagan solo WC. */
    public boolean clanChannel = false;

    public Client(Server server, Socket socket)
    {
        Random ranGen = new SecureRandom();
        ranGen.nextBytes(session_key);
        session_key[1] = 0x08;
        session_key[2] = 0x07;
        session_key[3] = (byte)0xF0;
        session_key[4] = 0x18;
        session_key[5] = 0x04;

        byte ip [] = socket.getInetAddress().getAddress();
        Ip = (ip[0] & 0xff) + (ip[1] & 0xff)*0x100 + (ip[2] & 0xff)*0x10000 + (ip[3] & 0xff)*0x1000000;
        Port = (short) socket.getPort();
        // The interface THIS client reached us on = what we advertise back. Local clients get 127.0.0.1;
        // remote clients get the reachable interface. BUT: a remote player reaching us through a netsh
        // portproxy makes socket.getLocalAddress() resolve to 127.0.0.1 - advertising that back tells their
        // client "you're at 127.0.0.1" -> it dials its OWN loopback -> disconnects at the channel list. So:
        // if the REMOTE address is non-loopback (a real remote client) but the LOCAL interface came back
        // loopback, advertise the configured PUBLIC_IP (Hamachi) instead. Genuinely-local clients (remote
        // addr also loopback) keep 127.0.0.1.
        try {
            byte lip [] = socket.getLocalAddress().getAddress();
            byte rip [] = socket.getInetAddress().getAddress();
            boolean remoteIsLoopback = (rip.length == 4 && (rip[0] & 0xff) == 127);
            if (lip.length == 4) {
                int v = (lip[0] & 0xff) + (lip[1] & 0xff)*0x100 + (lip[2] & 0xff)*0x10000 + (lip[3] & 0xff)*0x1000000;
                boolean localIsLoopback = ((lip[0] & 0xff) == 127);
                if (!remoteIsLoopback) {
                    if (wtserver.ServerConfig.PUBLIC_IP != 0x0100007F && wtserver.ServerConfig.PUBLIC_IP != 0) {
                        advertisedIp = wtserver.ServerConfig.PUBLIC_IP;
                    } else if (v != 0 && !localIsLoopback) {
                        advertisedIp = v;
                    }
                    System.out.println("[ADV] remote client " + socket.getInetAddress().getHostAddress()
                            + " -> advertising PUBLIC_IP " + wtserver.ServerConfig.publicIpStr());
                } else if (v != 0) {
                    advertisedIp = v;                                   // genuinely local (both loopback) -> 127.0.0.1 is correct
                }
            }
        } catch (Exception _e) { /* keep config fallback */ }
        this.server = server;
        this.socket = socket;
        // v1.6.36: a PC that switches off never closes its TCP connection, so the player stayed online
        // ("mi usuario sigue conectado"). The client talks at least every ~20 s (lobby) / 5 s (match):
        // 3 minutes without any data = dead connection -> read() times out and exit() removes the player.
        if (server instanceof GameServer) {   // game connections only (the broker one is short-lived)
            try { socket.setSoTimeout(180000); socket.setKeepAlive(true); } catch (Exception ignored) { }
        }
        System.out.println(tag() + " Client Connected: " + this.socket.getInetAddress().toString()
                + ":" + (this.socket.getPort() & 0xffff));
        Thread thread = new Thread() {
            public void run() {
                try {
                    startRecieving();
                } catch (IOException ex) {
                    System.out.println(ex);
                }
                exit();
            }
        };
        thread.start();
    }

    /**
     * AI-bot roster stand-in (Sec 278): a socket-less Client that occupies a room slot so the existing
     * RoomCharsAck builder seats it exactly like a real player - the client seats each roster entry by its
     * [+0] slot byte (= the user's index in the room array). No networking: write() no-ops because out is
     * null. Distinct session_key -> distinct getSessionId(), which the client uses as the per-user roster
     * identity (duplicate ids/slots make the client abort the whole roster parse).
     */
    public Client(String botName, int botSeed)
    {
        this.isBot = true;
        this.loginName = botName;
        this.callSign = botName;
        // Unique sessionId per bot: key[0] in a reserved high range, key[1]=0x08 like real users, so
        // getSessionId() = (key[0]&0xff) + 0x800 is unique per bot and clear of the real-user range.
        session_key[0] = (byte) (0xE0 + (botSeed & 0x1f));
        session_key[1] = 0x08;
        session_key[2] = 0x07;
        session_key[3] = (byte) 0xF0;
        session_key[4] = 0x18;
        session_key[5] = 0x04;
        // Sec 290: remote-body RENDER is peer-gated (client sets player+0x50=3 only after the connected-UDP
        // CONNECT/ACCEPT+ms handshake completes for that party - Binary). The body is already built; it just
        // doesn't PAINT without the peer link. The client sends its Titan connection-request to the bot's
        // advertised endpoint, so the bot's roster ip/udpPort MUST point at our match relay (127.0.0.1:40708);
        // the existing processUdp then answers the CONNECT+ms AS the bot (routed by session token). ip/udpIp =
        // 127.0.0.1 (0x0100007F -> wire 7f 00 00 01), udpPort = 40708 (the relay the client tunnels to).
        this.Ip = 0x0100007F;
        // Sec 294 (final answer): peer-connect gate = FUN_3418e680 -> FUN_3415e120, which formats a 12-byte
        // block IP1(+0x6c)·port1(+0x9a)·IP2(+0x94)·port2(+0x34) = getIp·getUdpPort·getUdpIp·getUdpPort and
        // hands it to the engine -> peerRecord+0x18. A ZERO block -> null endpoint -> no connect (that was the
        // bot's real problem). Loopback is FINE (the probe connected at 127.0.0.1 - the loopback-skip theory
        // was disproven). So the bot's block must be a REACHABLE endpoint the server answers as the bot:
        // 127.0.0.1:40709 (the bot-peer listener). Also requires entry+0x1b6 != 0xFF (slot occupied) and the
        // same block mirrored in the 0x1b08 START payload (FUN_3420bff0 validates it before confirming).
        this.udpIp   = 0x0100007F;      // 127.0.0.1 (IP2 / local) - reachable, the bot-peer listener
        this.udpPort = (short) 40709;   // port1 & port2 - the 40709 listener the server answers on
        // No socket, no in/out, no receive thread - this Client never touches the network.
    }

    public boolean isBot() { return isBot; }

    // v1.6.49: the 3-minute read timeout dropped players in the middle of a match: during a round the client
    // can stay > 3 min without any TCP packet (the match itself goes through the UDP relay) -> "me saca del
    // juego cada tanto". A timeout no longer closes: the read goes on where it was (no lost bytes); only a
    // player OUTSIDE a room with 15 min of total silence (PC switched off) is removed.
    private boolean readN(byte[] dst, int n) {
        int off = 0;
        long silentSince = System.currentTimeMillis();
        while (off < n) {
            try {
                int r = in.read(dst, off, n - off);
                if (r < 0) return false;
                off += r;
                silentSince = System.currentTimeMillis();
            } catch (java.net.SocketTimeoutException te) {
                long quiet = System.currentTimeMillis() - silentSince;
                if (getRoomNumber() == -1 && quiet >= 15 * 60000L) {
                    System.out.println(tag() + " RX sin datos " + (quiet / 60000) + " min fuera de sala -> conexion muerta");
                    return false;
                }
            } catch (Exception e) {
                System.out.println(tag() + " RX error: " + e);
                return false;
            }
        }
        return true;
    }

    public void startRecieving() throws IOException
    {
        in = new DataInputStream(socket.getInputStream());
        out = new DataOutputStream(socket.getOutputStream());

        byte[] hdrWire = new byte[8];
        while (true)
        {
            if (!readN(hdrWire, 8)) { System.out.println(tag() + " RX closed / end of stream"); break; }

            // decrypt the 8-byte header -> real fields
            byte[] hdr;
            try {
                hdr = BrokerCrypto.decodeHeader(hdrWire);
            } catch (Exception e) {
                System.out.println(tag() + " RX header decode err: " + e + " -> stopping");
                break;
            }
            int msgId   = BrokerCrypto.msgId(hdr);
            int seq     = BrokerCrypto.seq(hdr);
            int blocks  = BrokerCrypto.payloadBlocks(hdr);
            boolean cks = BrokerCrypto.checksumOk(hdr);

            StringBuilder hs = new StringBuilder();
            for (byte b : hdr) hs.append(String.format("%02x ", b & 0xff));
            Log.wire(tag() + " RX msgId=" + msgId + " (0x" + Integer.toHexString(msgId) + ")"
                    + " seq=" + seq + " payBlocks=" + blocks + " cks=" + (cks ? "OK" : "BAD")
                    + "  hdr=" + hs.toString().trim());

            if (!cks) {
                // bad checksum = we mis-decoded (or stream desync). Don't die - resync on next 8 bytes.
                System.out.println(tag() + " RX bad checksum -> resyncing (skipping this header)");
                continue;
            }

            byte[] payload = new byte[0];
            if (blocks > 0) {
                int n = blocks * 16;
                if (n > recv_buffer.length) {
                    Log.wire(tag() + " RX payload too big (" + n + " > " + recv_buffer.length
                            + ") -> draining, staying connected");
                    int remaining = n;
                    byte[] sink = new byte[4096];
                    while (remaining > 0) {
                        int got;
                        try { got = in.read(sink, 0, Math.min(sink.length, remaining)); }
                        catch (Exception e) { System.out.println(tag() + " RX drain err: " + e); break; }
                        if (got < 0) break;
                        remaining -= got;
                    }
                    continue;
                }
                if (!readN(recv_buffer, n)) { System.out.println(tag() + " RX short payload"); break; }
                try {
                    // Per-frame payload key = whiten(hdr)||hdr, from this frame's decoded header.
                    payload = BrokerCrypto.decodePayload(Arrays.copyOfRange(recv_buffer, 0, n), hdr);
                    StringBuilder bs = new StringBuilder();
                    for (int i = 0; i < payload.length; i++) bs.append(String.format("%02x ", payload[i] & 0xff));
                    Log.wire(tag() + " RX payload(" + payload.length + ")=" + bs.toString().trim());
                } catch (Exception e) {
                    Log.wire(tag() + " RX payload decode err: " + e + " -> continuing");
                    continue;
                }
            }

            try {
                // Dispatch exactly this frame's decoded payload. Reusing recv_buffer leaked
                // trailing bytes from older frames into parsers and diagnostics.
                server.processMsg(this, msgId, payload);
            } catch (Exception e) {
                System.out.println(tag() + " RX processMsg err (ignored): " + e);
            }
        }
    }

    // ServerMsg.getData() returns a PLAINTEXT frame (8-byte header + payload).
    // We encode the header (whiten+Blowfish) and payload (AES) before sending.
    public synchronized void write(byte buffer [], short size)
    {
        if (out == null) return;   // bot stand-in has no socket - nothing to send
        try {
            byte[] plain = Arrays.copyOfRange(buffer, 0, size);
            int txMsgId = (plain.length >= 3) ? ((plain[1] & 0xff) | ((plain[2] & 0xff) << 8)) : -1;
            byte[] wire = BrokerCrypto.encodeFrame(plain);
            Log.wire(tag() + " TX msgId=" + txMsgId + " (0x" + Integer.toHexString(txMsgId) + ")"
                    + " plain=" + size + "B -> wire=" + wire.length + "B");
            // Dump the PLAINTEXT payload bytes we're sending (everything after the 8-byte header),
            // so we can see exactly what each ack carries (e.g. the 0x1301 LoginAck contents).
            if (plain.length > 8) {
                StringBuilder ts = new StringBuilder();
                for (int i = 8; i < plain.length; i++) ts.append(String.format("%02x ", plain[i] & 0xff));
                Log.wire(tag() + " TX payload(" + (plain.length - 8) + ")=" + ts.toString().trim());
            }
            enqueue(wire);
        } catch (Exception ex) {
            System.out.println(ex);
        }
    }

    // v1.6.46: frames go out through a per-player queue and writer thread. Before, write() wrote to the
    // socket on the CALLER's thread: a player with a bad connection (full TCP buffer) blocked the thread of
    // whoever was sending to him (room host, chat, round end...), those players stopped getting answers and
    // the client dropped them too ("el server bota de un momento a otro", several players at once).
    private final java.util.concurrent.LinkedBlockingQueue<byte[]> txQueue = new java.util.concurrent.LinkedBlockingQueue<byte[]>();
    private volatile Thread txThread;
    private volatile long txBusySince = 0;
    private static final int TX_MAX_FRAMES = 4000;
    private static final long TX_STALL_MS = 45000;

    private void enqueue(byte[] wire) {
        long busy = txBusySince;
        if (txQueue.size() > TX_MAX_FRAMES || (busy != 0 && System.currentTimeMillis() - busy > TX_STALL_MS)) {
            System.out.println(tag() + " TX atascado (" + txQueue.size() + " pendientes) -> se cierra solo esta conexion");
            txQueue.clear();
            kick();
            return;
        }
        txQueue.offer(wire);
        if (txThread == null) startTxThread();
    }

    private synchronized void startTxThread() {
        if (txThread != null) return;
        Thread t = new Thread(() -> {
            try {
                while (true) {
                    byte[] w = txQueue.take();
                    txBusySince = System.currentTimeMillis();
                    out.write(w, 0, w.length);
                    if (txQueue.isEmpty()) out.flush();
                    txBusySince = 0;
                }
            } catch (Exception ex) {
                txBusySince = 0;
                txQueue.clear();
                System.out.println(tag() + " TX " + ex);
            }
        }, "tx" + tag());
        t.setDaemon(true);
        txThread = t;
        t.start();
    }

    /** Per-connection log tag derived from the server port: 40706=BRK, 40707+=GAME, else the port. */
    private String tag()
    {
        int p = (server != null) ? server.port : -1;
        String base;
        if (p == 40706) base = "[BRK";
        else if (p >= 40707 && p <= 40709) base = "[GAME:" + p;
        else if (p == 8444)  base = "[LOGIN";
        else base = "[" + p;
        // append the client's remote (ephemeral) port so each distinct SOCKET is identifiable in the log.
        // Two connections from the same player show different /c<port> tags -> we can see channel vs game wire.
        return base + "/c" + (Port & 0xffff) + "]";
    }

    public synchronized short getSeqNum()
    {
        short temp = seqNum;
        seqNum++;
        return temp;
    }

    public byte [] getSessionKey()
    {
        return session_key;
    }

    public void setLoginName(String loginName)
    {
        this.loginName = loginName;
    }

    public String getLoginName()
    {
        return loginName;
    }

    public boolean isUdpKicked() { return udpKicked; }
    public void setUdpKicked(boolean v) { this.udpKicked = v; }

    public String getCallsign()
    {
        return callSign;
    }

    /** v1.6.36: name shown to other players (chat, room roster): the call sign, the login name only if empty. */
    /** v1.6.37: clan (pride) name, drawn by the client ABOVE the call sign over the player in a match (and
     *  shown in the room list). Cached 60 s: it is asked for every roster / enter packet. */
    private volatile String prideName = null;
    private volatile long prideNameAt = 0;
    public String getPrideName()
    {
        long now = System.currentTimeMillis();
        if (prideName == null || now - prideNameAt > 60000) {
            String n = "";
            try {
                String[] pr = wtserver.server.PrideHandler.loginBlock(getUserId());
                if (pr != null) n = wtserver.server.PrideHandler.dec(pr[1]);
            } catch (Exception ignored) { }
            prideName = n.length() > 16 ? n.substring(0, 16) : n;
            prideNameAt = now;
        }
        return prideName;
    }

    /** v1.6.36: chat colour sent with this player's chat lines (Power User colour, else the client's default). */
    public volatile int chatColor = 0xffd9c5b8;
    public volatile String chatAdorn = "";   // v1.6.36: Power User 'adorn a call sign' phrase (chat only)

    public String getDisplayName()
    {
        return (callSign != null && !callSign.trim().isEmpty()) ? callSign : getLoginName();
    }

    public byte getUserLevel()
    {
        return userLevel;
    }
    public void setUserLevel(byte level)
    {
        userLevel = level;
    }
    public void UdpAddr(int udpIp, short udpPort)
    {
        this.udpIp = udpIp;
        this.udpPort = udpPort;
        server.processMsg(this, ClientMsg.CS_CH_UDPADDR_REQ, null);
    }

    public int getIp() {
        return Ip;
    }

    /** The interface this client connected on, as an addInteger()-order int (127.0.0.1 local / Hamachi remote). */
    public int getAdvertisedIp() { return advertisedIp; }
    /** Same, as wire bytes for byte-array payloads: {octet0, octet1, octet2, octet3}. */
    public byte[] getAdvertisedIpBytes() {
        return new byte[]{ (byte)(advertisedIp & 0xff), (byte)((advertisedIp>>8)&0xff),
                           (byte)((advertisedIp>>16)&0xff), (byte)((advertisedIp>>24)&0xff) };
    }
    /** Advertised IP as dotted-decimal string for logging. */
    public String getAdvertisedIpStr() {
        return (advertisedIp & 0xff) + "." + ((advertisedIp>>8) & 0xff) + "."
             + ((advertisedIp>>16) & 0xff) + "." + ((advertisedIp>>24) & 0xff);
    }

    public short getPort() {
        return Port;
    }

    public int getUdpIp() {
        return udpIp;
    }

    public short getUdpPort() {
        return udpPort;
    }
    public void setUdpIp(int ip)    { this.udpIp = ip; }
    public void setUdpPort(short p) { this.udpPort = p; }

    public int  getRelayPort()      { return relayPort; }
    public void setRelayPort(int p) { this.relayPort = p; }

    private int peerPort = 0;
    public int  getPeerPort()       { return peerPort; }
    public void setPeerPort(int p)  { this.peerPort = p; }
    public Socket getSocket()       { return socket; }

    public void setRoomNumber(short roomNumber) {
        this.roomNumber = roomNumber;
    }
    public void setRoomSlot(short roomSlot) {
        this.roomSlot = roomSlot;
    }
    public void setRoomTeam(byte roomTeam) {
        this.roomTeam = roomTeam;
    }
    public void setRoomTeamSlot(byte roomTeamSlot) {
        this.roomTeamSlot = roomTeamSlot;
    }
    public void setRoomSlotStatus(byte roomSlotStatus)
    {
        this.roomSlotStatus = roomSlotStatus;
    }
    public void setUserId(int user_id)
    {
        this.user_id = user_id;
    }
    /** v1.6.31: GM /kick - closes the TCP connection (the client shows its disconnect message). */
    public void kick() {
        try { if (socket != null) socket.close(); } catch (Exception ignored) { }
    }

    public void setCallsign(String callSign)
    {
        this.callSign = callSign;
    }
    public int getUserId()
    {
        return user_id;
    }
    public short getRoomNumber() {
        return roomNumber;
    }
    public short getRoomSlot() {
        return roomSlot;
    }
    public byte getRoomTeam() {
        return roomTeam;
    }
    public byte getRoomTeamSlot() {
        return roomTeamSlot;
    }
    public byte getRoomSlotStatus()
    {
        return roomSlotStatus;
    }
    public short getSessionId()
    {
        return (short) ((session_key[0] & 0xff) + (session_key[1]*0x100));
    }

    public void exit()
    {
        Thread t = txThread;
        if (t != null) t.interrupt();       // v1.6.46: the writer thread ends with the connection
        server.removeClient(this);
    }
}
