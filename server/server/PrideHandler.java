package wtserver.server;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.util.Random;
import wtserver.Client;
import wtserver.client.ServerMsg;
import wtserver.database.DatabaseConnection;

/**
 * Clanes (Pride). IDs y formatos sacados del CShell (2026-10-12): ACK = REQ + 1, el cliente lee un byte de
 * resultado y luego los campos; textos = byte con largo en BYTES + UTF-16LE sin nulo, "astr" = byte + ASCII.
 *  0x1700 CREATEPRIDE (wstr nombre, wstr intro) -> 0x1701: int id, wstr nombre, wstr intro, byte marca(<10),
 *         wstr lider, byte rango, int oro
 *  0x1742 MYPRIDEINFO -> 0x1743: int miPride          0x1706 PRIDEINFO (int id) -> 0x1707 (ver writeInfo)
 *  0x1704 PRIDELIST (wstr, byte, wstr, byte, byte, short) -> 0x1705: short pag, short pags, byte n, n x
 *         {int id, wstr nombre, wstr lider, wstr intro}
 *  0x171E PRIDEMEMBER -> 0x171F: byte n, n x {astr id, wstr apodo, byte rango, int x4, byte, astr fecha}
 *  0x170A ASKPRIDE (int id) -> 0x170B: int id, wstr nombre (aqui se acepta al instante)
 *  0x170C LEAVEPRIDE -> 0x170D (resultado)
 * Datos en MySQL (clans / clan_members) via prides.php.
 */
public class PrideHandler {

    /** ultimo clan que cada jugador abrio (PRIDEINFO); ASKPRIDE llega con id 0 desde la ventana del clan */
    static final java.util.concurrent.ConcurrentHashMap<Integer, Integer> lastViewed = new java.util.concurrent.ConcurrentHashMap<>();

    /** rango que ve el cliente: lider / miembro (server.properties pride.rank_master / pride.rank_member) */
    static int RANK_MASTER = 1, RANK_MEMBER = 3;
    static {
        try (java.io.FileInputStream in = new java.io.FileInputStream("server.properties")) {
            java.util.Properties pr = new java.util.Properties();
            pr.load(in);
            RANK_MASTER = Integer.parseInt(pr.getProperty("pride.rank_master", "1").trim());
            RANK_MEMBER = Integer.parseInt(pr.getProperty("pride.rank_member", "3").trim());
        } catch (Exception e) { }
    }

    public static int clientRank(int dbRank) {
        return dbRank == 1 ? RANK_MASTER : RANK_MEMBER;
    }

    static final java.util.Set<Client> sentUserInfo =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<Client, Boolean>());

    static final String WEB = "http://localhost/wolfteam/prides.php";

    public static class Pkt extends ServerMsg {
        private final short id;
        public Pkt(int id, int result) {
            this.id = (short) id;
            buffer = ByteBuffer.allocate(8192);
            buffer.position(8);
            addByte((byte) result);
        }
        public Pkt b(int v) { addByte((byte) v); return this; }
        public Pkt s(int v) { addShort((short) v); return this; }
        public Pkt i(int v) { addInteger(v); return this; }
        public Pkt w(String t) {
            if (t == null) t = "";
            if (t.length() > 60) t = t.substring(0, 60);
            addByte((byte) (t.length() * 2));
            addUnicodeString(t);
            return this;
        }
        public Pkt a(String t, int max) {
            if (t == null) t = "";
            if (t.length() > max) t = t.substring(0, max);
            addByte((byte) t.length());
            addAsciiString(t);
            return this;
        }
        @Override
        public byte[] getData(short seq) {
            int end = buffer.position();
            int sz = end;
            if ((sz - 8) % 16 > 0) sz += 16 - (sz - 8) % 16;
            size = (short) sz;
            buffer.position(0);
            addByte((byte) new Random().nextInt());
            addShort(id);
            addShort(seq);
            addShort((short) ((sz - 8) / 16));
            byte ck = 0;
            for (int k = 0; k < 7; k++) ck += buffer.get(k);
            addByte(ck);
            byte[] out = new byte[sz];
            System.arraycopy(buffer.array(), 0, out, 0, sz);
            return out;
        }
        public void send(Client c) {
            byte[] d = getData(c.getSeqNum());
            c.write(d, size);
        }
    }

    static String call(String q) {
        String r = new DatabaseConnection().getResponse(WEB + "?" + q);
        return r == null ? "" : r;
    }

    public static String dec(String s) {
        try { return URLDecoder.decode(s, "UTF-8"); } catch (Exception e) { return s; }
    }

    /** clan del jugador para USERINFO: linea de clans + rango al final (indice 11), o null */
    public static String[] loginBlock(Client c) {
        return loginBlock(c.getUserId());
    }

    /** v1.6.36: clan block of any account (player info window). */
    public static String[] loginBlock(int userId) {
        try {
            String[] m = call("req=my&uid=" + userId).split("[|]");
            int id = Integer.parseInt(m[0].trim());
            String[] f = clan(id);
            if (f == null) return null;
            String[] out = java.util.Arrays.copyOf(f, 12);
            out[11] = m[1].trim();
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return ""; }
    }

    /** lee wstr del pedido: byte largo (bytes) + UTF-16LE */
    static String wstr(byte[] b, int[] at) {
        if (b == null || at[0] >= b.length) return "";
        int n = b[at[0]++] & 0xff;
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k + 1 < n && at[0] + k + 1 < b.length; k += 2) {
            char ch = (char) ((b[at[0] + k] & 0xff) | ((b[at[0] + k + 1] & 0xff) << 8));
            if (ch != 0) sb.append(ch);
        }
        at[0] += n;
        return sb.toString();
    }

    public static int myPrideById(int uid) {
        String[] f = call("req=my&uid=" + uid).split("[|]");
        try { return Integer.parseInt(f[0].trim()); } catch (Exception e) { return 0; }
    }

    public static int myPride(Client c) {
        String[] f = call("req=my&uid=" + c.getUserId()).split("\\|");
        try { return Integer.parseInt(f[0].trim()); } catch (Exception e) { return 0; }
    }

    static int myRank(Client c) {
        String[] f = call("req=my&uid=" + c.getUserId()).split("\\|");
        try { return Integer.parseInt(f[1].trim()); } catch (Exception e) { return 0; }
    }

    /** linea de clan de prides.php: id|nombre|intro|lider|n|nivel|exp|win|lose|fecha|liderId */
    static String[] clan(int id) {
        if (id <= 0) return null;
        String[] f = call("req=info&id=" + id).split("\\|");
        return f.length >= 11 ? f : null;
    }

    static void writeInfo(Pkt p, String[] f) {
        if (f == null) { p.i(0); return; }
        p.i(Integer.parseInt(f[0]));            // id
        p.w(dec(f[1]));                          // nombre
        p.w(dec(f[3]));                          // lider
        p.i(Integer.parseInt(f[6]));             // puntos del clan (exp)
        p.b(Integer.parseInt(f[5]));             // nivel
        p.a(f[9], 15);                           // fecha de creacion
        p.s(Integer.parseInt(f[4]));             // miembros (short)
        p.w(dec(f[3]));                          // lider
        p.w(dec(f[2]));                          // intro / aviso
        p.b(0);                                  // marca (<10 = sin emblema)
    }

    /** true si el mensaje era de clanes */
    public static boolean handle(Client c, int msgId, byte[] buf) {
        try {
            switch (msgId) {
                case 0x1700: create(c, buf); return true;
                case 0x1742: {
                    int mine = myPride(c);
                    new Pkt(0x1743, 0).i(mine).send(c);
                    // v1.6.32: SOLO una vez por conexion y SOLO en el lobby. El cliente tambien pide 0x1742 al
                    // entrar a una sala; un USERINFO ahi lo sacaba de la sala a los 2 s (jugadores con clan no
                    // podian unirse a partidas).
                    // v1.6.33: every time the player is back in the LOBBY (never inside a room): after a match the
                    // header emblem showed a wrong rank (stars) until the game was restarted.
                    if (c.getRoomNumber() == -1) {
                        wtserver.server.channel.UserInfoAck ui = new wtserver.server.channel.UserInfoAck(c.getCallsign());
                        c.write(ui.getData(c.getSeqNum(), c), ui.getSize());
                    }
                    return true;
                }
                case 0x1706: {
                    int id = buf != null && buf.length >= 4 ? (buf[0] & 0xff) | (buf[1] & 0xff) << 8 | (buf[2] & 0xff) << 16 | (buf[3] & 0xff) << 24 : 0;
                    if (id > 0) lastViewed.put(c.getUserId(), id);
                    Pkt p = new Pkt(0x1707, 0);
                    writeInfo(p, clan(id == 0 ? myPride(c) : id));
                    p.send(c);
                    return true;
                }
                case 0x1704: list(c, buf); return true;
                case 0x171E: members(c); return true;
                // v1.6.49: MEMO del clan (antes sin respuesta) + miembros conectados + ranking reciente
                case 0x1714: new Pkt(0x1715, 0).send(c); memoList(c); return true;
                case 0x1716: memoAdd(c, buf); return true;
                case 0x171A: {
                    int mid = buf != null && buf.length >= 8 ? (buf[4] & 0xff) | (buf[5] & 0xff) << 8 | (buf[6] & 0xff) << 16 | (buf[7] & 0xff) << 24 : 0;   // [u32 page][u32 memo id]
                    String r = call("req=memodel&uid=" + c.getUserId() + "&memo=" + mid);
                    if (!r.startsWith("ok")) notice(c, "Solo el autor o el lider pueden borrar ese mensaje.");
                    new Pkt(0x171B, r.startsWith("ok") ? 0 : 1).send(c);
                    memoList(c);
                    return true;
                }
                case 0x1740: membersOnline(c); return true;
                case 0x174A: { Pkt p = new Pkt(0x174B, 0); for (int k = 0; k < 16; k++) p.i(0); p.send(c); return true; }
                case 0x170A: join(c, buf); return true;
                case 0x1710: waiting(c); return true;
                case 0x1722: kick(c, buf); return true;
                case 0x170E: decide(c, buf); return true;
                case 0x170C: {
                    String r = call("req=leave&uid=" + c.getUserId());
                    System.out.println("[PRIDE] " + c.getLoginName() + " sale del clan: " + r);
                    // 0x170D: astr id, wstr apodo (si es el propio, el cliente borra su clan), byte, int, byte, astr
                    new Pkt(0x170D, r.startsWith("ok") ? 0 : 1).a(c.getLoginName(), 12).w(c.getCallsign()).b(0).i(0).b(0).a("", 1).send(c);
                    return true;
                }
                case 0x1702: {
                    String r = call("req=close&uid=" + c.getUserId());
                    System.out.println("[PRIDE] " + c.getLoginName() + " cierra su clan: " + r);
                    if (!r.startsWith("ok|")) {
                        // un miembro (no lider) que pulsa PRIDE CLOSE: sale del clan
                        int id = myPride(c);
                        String[] f = clan(id);
                        String l = call("req=leave&uid=" + c.getUserId());
                        System.out.println("[PRIDE] " + c.getLoginName() + " sale del clan (CLOSE): " + l);
                        new Pkt(0x1703, 0).b(0).a("", 1).send(c);
                        new Pkt(0x173B, 0).a(f == null ? "" : dec(f[1]), 14).i(id).b(0).send(c);
                        notice(c, "Saliste del clan.");
                        return true;
                    }
                    String[] f = r.split("[|]");
                    new Pkt(0x1703, 0).b(0).a("", 1).send(c);
                    // 0x173B COMPLETECLOSEPRIDE: astr nombre, int id, byte -> el cliente borra los datos del clan
                    new Pkt(0x173B, 0).a(dec(f[2]), 14).i(Integer.parseInt(f[1])).b(0).send(c);
                    return true;
                }
                default: return false;
            }
        } catch (Exception e) {
            System.out.println("[PRIDE] error 0x" + Integer.toHexString(msgId) + ": " + e);
            return true;
        }
    }

    static void create(Client c, byte[] buf) {
        int[] at = {0};
        String name = wstr(buf, at).trim();
        String intro = wstr(buf, at).trim();
        String r = call("req=create&uid=" + c.getUserId() + "&name=" + enc(name) + "&intro=" + enc(intro));
        System.out.println("[PRIDE] " + c.getLoginName() + " crea '" + name + "': " + r);
        if (!r.startsWith("ok|")) {
            notice(c, motivo(r));
            new Pkt(0x1701, 1).send(c);
            return;
        }
        String[] f = r.substring(3).split("\\|");
        sendMine(c, f, 0x1701);
    }

    /** CREATEPRIDE_ACK con los datos del clan del jugador (tambien se usa al unirse) */
    static void sendMine(Client c, String[] f, int ack) {
        int id = Integer.parseInt(f[0]);
        Pkt p = new Pkt(ack, 0);
        p.i(id).w(dec(f[1])).w(dec(f[3])).b(0).w(dec(f[3]));   // 2o texto (+0x53a) = LIDER: el cliente compara tu apodo con el para mostrar los botones de lider
        p.b(Integer.parseInt(f[10]) == c.getUserId() ? RANK_MASTER : RANK_MEMBER);
        wtserver.database.Users.UserInfo ui = new wtserver.database.Users().getUserInfo(c.getUserId());
        p.i(ui != null ? ui.gold : 0);           // +0x258 del jugador = ORO (no el clan)
        p.send(c);
    }

    static String motivo(String r) {
        if (r.contains("existe")) return "Ya existe un clan con ese nombre.";
        if (r.contains("yatiene")) return "Ya perteneces a un clan.";
        if (r.contains("nombre")) return "Nombre de clan no valido (1-16 caracteres).";
        if (r.contains("oro")) return "Necesitas 30.000 de oro para crear un clan.";
        if (r.contains("nopostulo")) return "Ese jugador ya no esta en la lista de postulantes.";
        if (r.contains("permiso")) return "Solo el lider del clan puede hacer eso.";
        if (r.contains("noexiste")) return "Ese clan ya no existe.";
        return "No se pudo completar la accion del clan.";
    }

    static void list(Client c, byte[] buf) {
        int[] at = {0};
        String q = wstr(buf, at).trim();
        String r = call("req=list&q=" + enc(q));
        String[] recs = r.split(";");
        String[] hdr = recs[0].split("\\|");
        Pkt p = new Pkt(0x1705, 0);
        p.s(parse(hdr, 0, 1) - 1).s(parse(hdr, 1, 1) - 1);   // el cliente muestra +1
        p.b(recs.length - 1);
        for (int k = 1; k < recs.length; k++) {
            String[] f = recs[k].split("\\|", -1);
            p.i(Integer.parseInt(f[0])).w(dec(f[1])).w(dec(f[2])).w(dec(f[3]));
        }
        p.send(c);
    }

    static void members(Client c) {
        int id = myPride(c);
        String r = id > 0 ? call("req=members&id=" + id) : "";
        String[] recs = r.isEmpty() ? new String[0] : r.split(";");
        Pkt p = new Pkt(0x171F, 0);
        p.b(recs.length);
        for (String rec : recs) {
            String[] f = rec.split("\\|", -1);
            // v1.6.49 (CShell 0x342496a0): the byte is the INSIGNIA (class serial of the player, it showed the
            // general's stars = clan rank 1), the ints feed WINNING RATE (win, lose), the date is the last access
            // as yyyyMMddHHmm (the join date "2026-10-12" read as "2026.-01.00").
            int lvl = Integer.parseInt(f[4]), gp = Integer.parseInt(f[7]);
            int win = f.length > 9 ? Integer.parseInt(f[9]) : 0, lose = f.length > 10 ? Integer.parseInt(f[10]) : 0;
            String last = f.length > 11 ? f[11] : f[8].replace("-", "") + "0000";
            p.a(dec(f[1]), 16).w(dec(f[2])).b(wtserver.database.Ranks.effectiveLevel(lvl, gp));
            // client rate = int3 / (int2 + int3 + int4) (verified: 66/14 showed 96%, 1/3 showed 98% with kills in int3)
            p.i(Integer.parseInt(f[5])).i(0).i(win).i(lose);
            p.b(0).a(last, 14);
        }
        p.send(c);
    }

    /** v1.6.31: postular = solicitud pendiente; el lider la ve en MANAGE > APPLICANT y la acepta o rechaza. */
    static void join(Client c, byte[] buf) {
        int id = buf != null && buf.length >= 4 ? (buf[0] & 0xff) | (buf[1] & 0xff) << 8 | (buf[2] & 0xff) << 16 | (buf[3] & 0xff) << 24 : 0;
        if (id <= 0) id = lastViewed.getOrDefault(c.getUserId(), 0);
        String r = call("req=ask&uid=" + c.getUserId() + "&id=" + id);
        System.out.println("[PRIDE] " + c.getLoginName() + " postula al clan " + id + ": " + r);
        if (!r.startsWith("ok|")) {
            notice(c, motivo(r));
            new Pkt(0x170B, 1).send(c);
            return;
        }
        String[] f = r.substring(3).split("[|]");
        new Pkt(0x170B, 0).i(id).w(dec(f[1])).send(c);       // "solicitud enviada, espera la aprobacion"
        Client master = online(Integer.parseInt(f[10]));
        if (master != null) notice(master, c.getCallsign() + " quiere unirse a tu clan (MANAGE > APPLICANT).");
    }

    /** 0x1710 -> 0x1711: byte n, n x {astr id, wstr apodo, byte nivel, int x4, astr fecha, astr ''} */
    static void waiting(Client c) {
        String r = call("req=waiting&uid=" + c.getUserId());
        String[] recs = r.isEmpty() ? new String[0] : r.split(";");
        Pkt p = new Pkt(0x1711, 0);
        p.b(recs.length);
        for (String rec : recs) {
            String[] f = rec.split("[|]", -1);
            p.a(dec(f[1]), 15).w(dec(f[2])).b(Integer.parseInt(f[3]));
            p.i(Integer.parseInt(f[4])).i(Integer.parseInt(f[5])).i(Integer.parseInt(f[6])).i(0);
            p.a(f[7], 14).a("", 14);
        }
        p.send(c);
    }

    /** 0x170E (astr id, wstr apodo, byte aceptar, byte, int) -> 0x170F al lider y al postulante:
     *  astr id, wstr apodo, byte resultado(1 = entra), byte rango, int clan, byte, wstr nombre del clan */
    static void decide(Client c, byte[] buf) {
        int[] at = {0};
        String who = astr(buf, at);
        String nick = wstr(buf, at);
        int ok = at[0] < buf.length ? buf[at[0]] & 0xff : 0;
        String r = call("req=decide&uid=" + c.getUserId() + "&who=" + enc(who.isEmpty() ? nick : who) + "&ok=" + (ok == 1 ? 1 : 0));
        System.out.println("[PRIDE] " + c.getLoginName() + " decide " + who + "/" + nick + " ok=" + ok + ": " + r);
        if (!r.startsWith("ok|") && !r.startsWith("no|")) {
            notice(c, motivo(r));
            new Pkt(0x170F, 1).a(who, 15).w(nick).b(0).b(0).i(0).b(0).w("").send(c);
            return;
        }
        String[] f = r.split("[|]");
        int tid = Integer.parseInt(f[1]);
        int clanId = Integer.parseInt(f[2]);
        String clanName = dec(f[3]);
        int res = r.startsWith("ok|") ? 1 : 0;
        Pkt p = new Pkt(0x170F, 0).a(who, 15).w(nick).b(res).b(3).i(clanId).b(0).w(clanName);
        p.send(c);
        waiting(c);      // la fila del postulante desaparece de APPLICANT
        members(c);      // y si entro, aparece en MEMBER
        Client t = online(tid);
        if (t != null) {
            new Pkt(0x170F, 0).a(who, 15).w(t.getCallsign()).b(res).b(3).i(clanId).b(0).w(clanName).send(t);
            if (res == 1) {   // su clan en el cliente (+0x50c ...) sin reloguear
                wtserver.server.channel.UserInfoAck ui = new wtserver.server.channel.UserInfoAck(t.getCallsign());
                t.write(ui.getData(t.getSeqNum(), t), ui.getSize());
                notice(t, "Fuiste aceptado en el clan " + clanName + ".");
            } else {
                notice(t, "Tu solicitud al clan " + clanName + " fue rechazada.");
            }
        }
    }

    /** v1.6.33: 0x1722 KICKMEMBER (astr usuario) -> 0x1723 (como LEAVEPRIDE_ACK: astr id, wstr apodo, byte, int,
     *  byte, astr). Al expulsado (si esta conectado) le llega lo mismo con su apodo: su cliente borra el clan. */
    static void kick(Client c, byte[] buf) {
        int[] at = {0};
        String who = astr(buf, at);
        String r = call("req=kickname&uid=" + c.getUserId() + "&who=" + enc(who));
        System.out.println("[PRIDE] " + c.getLoginName() + " expulsa a " + who + ": " + r);
        if (!r.startsWith("ok|")) {
            notice(c, motivo(r));
            new Pkt(0x1723, 1).a(who, 15).w("").b(0).i(0).b(0).a("", 1).send(c);
            return;
        }
        String[] f = r.split("[|]");
        String nick = dec(f[2]);
        new Pkt(0x1723, 0).a(who, 15).w(nick).b(0).i(0).b(0).a("", 1).send(c);
        members(c);
        Client t = online(Integer.parseInt(f[1]));
        if (t != null) {
            new Pkt(0x1723, 0).a(who, 15).w(nick).b(0).i(0).b(0).a("", 1).send(t);
            notice(t, "Fuiste expulsado del clan.");
        }
    }

    static Client online(int userId) {
        try {
            for (Client x : new java.util.ArrayList<>(wtserver.GameServer.INSTANCE.getClientList()))
                if (x != null && x.getUserId() == userId) return x;
        } catch (Exception e) { }
        return null;
    }

    static String astr(byte[] b, int[] at) {
        if (b == null || at[0] >= b.length) return "";
        int n = b[at[0]++] & 0xff;
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < n && at[0] + k < b.length; k++) if (b[at[0] + k] != 0) sb.append((char) (b[at[0] + k] & 0xff));
        at[0] += n;
        return sb.toString();
    }

    public static void notice(Client c, String t) {
        ChannelChatAck n = new ChannelChatAck("SERVIDOR", t, true);
        c.write(n.getData(c.getSeqNum()), n.getSize());
    }

    static int parse(String[] f, int k, int def) {
        try { return Integer.parseInt(f[k].trim()); } catch (Exception e) { return def; }
    }

    /** v1.6.49: 0x1717 [u32 page][u8 n] n x {u32 id, wstr nick, wstr text, astr date} (CShell 0x34247700 / 0x34247540) */
    static void memoList(Client c) {
        String r = call("req=memolist&uid=" + c.getUserId());
        String[] recs = r.isEmpty() ? new String[0] : r.split(";");
        Pkt p = new Pkt(0x1717, 0);
        p.i(1).b(recs.length);
        for (String rec : recs) {
            String[] f = rec.split("[|]", -1);
            String nick = dec(f[1]); if (nick.length() > 10) nick = nick.substring(0, 10);
            String text = dec(f[2]); if (text.length() > 120) text = text.substring(0, 120);
            p.i(Integer.parseInt(f[0])).w(nick).w(text).a(f[3], 12);   // yyyyMMddHHmm; client buffer: 15 chars max (stack cookie right after)
        }
        p.send(c);
    }

    static void memoAdd(Client c, byte[] buf) {
        StringBuilder hex = new StringBuilder();
        for (int k = 0; buf != null && k < buf.length && k < 48; k++) hex.append(String.format("%02x ", buf[k]));
        System.out.println("[PRIDE] memo de " + c.getLoginName() + ": " + hex);
        String text = "";
        try { int[] at = {0}; text = wstr(buf, at).trim(); } catch (Exception ignored) { }
        if (text.isEmpty()) try { int[] at = {4}; text = wstr(buf, at).trim(); } catch (Exception ignored) { }
        String r = text.isEmpty() ? "err" : call("req=memoadd&uid=" + c.getUserId() + "&text=" + enc(text));
        new Pkt(0x1717, r.startsWith("ok") ? 0 : 1).i(1).b(0).send(c);
        memoList(c);
    }

    /** v1.6.49: 0x1741 [u8 n] n x astr = cuentas del clan conectadas (CShell 0x34180180) */
    static void membersOnline(Client c) {
        int id = myPride(c);
        String r = id > 0 ? call("req=members&id=" + id) : "";
        java.util.List<String> on = new java.util.ArrayList<>();
        for (String rec : r.isEmpty() ? new String[0] : r.split(";")) {
            String[] f = rec.split("[|]", -1);
            try { if (online(Integer.parseInt(f[0])) != null) on.add(dec(f[1])); } catch (Exception ignored) { }
        }
        Pkt p = new Pkt(0x1741, 0).b(on.size());
        for (String u : on) p.a(u, 16);
        p.send(c);
    }
}
