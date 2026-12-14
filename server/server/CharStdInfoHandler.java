package wtserver.server;

import wtserver.Client;
import wtserver.database.Users;

/**
 * v1.6.36: CS_CH_GETCHARSTDINFO_REQ 0x1324 (lobby / room: right click on a player -> INFO).
 * Request: [astr login name][wstr call sign]. The server never answered, so the window stayed empty.
 * Answer CS_CH_GETCHARSTDINFO_ACK 0x1325 (CShell parser 0x34204c18) = the USERINFO record of that player
 * without WC and without the fields after +0x2b8:
 *   [wstr call sign][byte rank +0x4c][byte +0x3c][int +0x48][int gold][int cash][int +0x82c][int GP][int next GP]
 *   [byte +0x36][byte rank +0x838][int +0x74][int +4][int +8][int win][int lose][int +0x250][int kill][int death]
 *   [int headshot kills +0x44][int special weapon kills +0x68][int wolf kills +0x2b8][int clan id]
 *   + the same clan block as USERINFO when the clan id != 0.
 */
public final class CharStdInfoHandler {
    private CharStdInfoHandler() { }

    public static void handle(Client c, byte[] buf) {
        int[] at = {0};
        String login = astr(buf, at);
        String callsign = PrideHandler.wstr(buf, at).trim();
        Users users = new Users();
        int uid = users.idByName(login);
        if (uid <= 0 && !callsign.isEmpty()) uid = users.idByName(callsign);
        Users.UserInfo info = uid > 0 ? users.getUserInfo(uid) : null;
        if (info == null) {
            System.out.println("[INFO] " + c.getLoginName() + " pide info de '" + login + "/" + callsign + "': no existe");
            return;
        }
        byte[] rec = wtserver.server.channel.UserInfoAck.record(uid, (byte) info.level);
        PrideHandler.Pkt p = new PrideHandler.Pkt(0x1325, 0);
        p.w(info.callsign);
        for (int i = 0; i < 10; i++) p.b(rec[i]);       // rank, +0x3c, +0x48, gold
        for (int i = 14; i < 76; i++) p.b(rec[i]);      // cash ... wolf kills (WC [10..13] is not in this message)
        String[] pr = PrideHandler.loginBlock(uid);
        p.i(pr == null ? 0 : Integer.parseInt(pr[0]));
        if (pr != null) {
            p.w(PrideHandler.dec(pr[1]));
            p.w(PrideHandler.dec(pr[3]));
            p.i(Integer.parseInt(pr[6]));
            p.b(PrideHandler.clientRank(Integer.parseInt(pr[11])));
            p.w(PrideHandler.dec(pr[3]));
            p.s(Integer.parseInt(pr[4]));
            for (int k = 0; k < 8; k++) p.b(0);
        }
        p.send(c);
        System.out.println("[INFO] " + c.getLoginName() + " ve la info de " + info.callsign + " (id " + uid + ")");
    }

    /**
     * v1.6.36: CS_CH_SETPOWERUSERINFO_REQ 0x1328 (Power User page, "apply"): [int chat colour][wstr adorned call sign].
     * Saved in users.pu_color / pu_nick; answer 0x1329 = result only (0 ok, 1 not a Power User).
     */
    public static void setPowerUser(Client c, byte[] buf) {
        wtserver.server.channel.GetPowerUserInfoAck now = new wtserver.server.channel.GetPowerUserInfoAck(c.getUserId());
        if (!now.isPowerUser() || buf == null || buf.length < 4) {
            new PrideHandler.Pkt(0x1329, 1).send(c);
            return;
        }
        int color = (buf[0] & 0xff) | (buf[1] & 0xff) << 8 | (buf[2] & 0xff) << 16 | (buf[3] & 0xff) << 24;
        int[] at = {4};
        String nick = PrideHandler.wstr(buf, at).replace(";", "").trim();
        if (nick.length() > 24) nick = nick.substring(0, 24);
        new Users().setPowerUserSettings(c.getUserId(), color, nick);
        c.chatColor = color;
        c.chatAdorn = nick;
        new PrideHandler.Pkt(0x1329, 0).send(c);
        System.out.println("[POWERUSER] " + c.getLoginName() + " guarda color " + Integer.toHexString(color) + " nick '" + nick + "'");
    }

    static String astr(byte[] b, int[] at) {
        if (b == null || at[0] >= b.length) return "";
        int n = b[at[0]] & 0xff;
        int s = at[0] + 1;
        int e = Math.min(b.length, s + n);
        at[0] = e;
        return new String(b, s, Math.max(0, e - s), java.nio.charset.StandardCharsets.ISO_8859_1).trim();
    }

    /**
     * v1.6.36: CS_FD_WEAPONKILL_REQ 0x1672, sent by every player at the end of a match:
     * [byte map][int mode][byte n] + n x [u32 weapon code][u8 kills]. Wolf attacks are codes 1-999,
     * machine guns / grenades (special weapons) 8000-9999. Not answered (the client does not wait for it).
     */
    public static void weaponKills(Client c, byte[] b) {
        if (b == null || b.length < 6 || c.getUserId() <= 0 || c.isBot()) return;
        int n = b[5] & 0xff;
        int sw = 0, wolf = 0;
        for (int k = 0; k < n; k++) {
            int o = 6 + 5 * k;
            if (o + 5 > b.length) break;
            int code = (b[o] & 0xff) | (b[o + 1] & 0xff) << 8 | (b[o + 2] & 0xff) << 16 | (b[o + 3] & 0xff) << 24;
            int kills = b[o + 4] & 0xff;
            if (code > 0 && code < 1000) wolf += kills;
            else if (code >= 8000 && code < 10000) sw += kills;
        }
        System.out.println("[WEAPONKILL] " + c.getLoginName() + " lobo=" + wolf + " especial=" + sw + " (" + n + " armas)");
        new Users().addStatKills(c.getUserId(), 0, sw, wolf);
    }
}
