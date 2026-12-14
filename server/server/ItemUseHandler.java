package wtserver.server;

import java.net.URLDecoder;
import java.net.URLEncoder;
import wtserver.Client;
import wtserver.database.DatabaseConnection;
import wtserver.database.Users;
import wtserver.database.Users.UserInfo;

/**
 * v1.6.31: EX items used from the inventory, CS_IN_USEITEM_REQ 0x141A (CShell 0x342165d0):
 *   [int unique id = 2e9 + code][short code][int][byte len + UTF-16 text]   (text = new call sign / pride name)
 * Answer CS_IN_USEITEM_ACK 0x141B (parser 0x34216f70): result byte, then int gold (+0x258), int cash (+0x794),
 *   int GP (+0x70), int (+0x82c), int next-rank GP (+0x38), byte rank (+0x838), int unique id, short, short,
 *   byte len + UTF-16 text, int.
 * Effects in users.php req=useitem: 10011/10019 change call sign, 10012 reset kill/death,
 * 10013/10026 reset win/lose, 10014 change pride name (leader only). The item is consumed.
 */
public final class ItemUseHandler {
    private ItemUseHandler() { }

    public static void handle(Client c, byte[] buf) {
        int unique = buf != null && buf.length >= 4 ? (buf[0] & 0xff) | (buf[1] & 0xff) << 8 | (buf[2] & 0xff) << 16 | (buf[3] & 0xff) << 24 : 0;
        int code = buf != null && buf.length >= 6 ? (buf[4] & 0xff) | (buf[5] & 0xff) << 8 : 0;
        if (code == 0 && unique >= 2000000000) code = unique - 2000000000;
        int[] at = {10};
        String text = PrideHandler.wstr(buf, at).trim();
        String r = new DatabaseConnection().getResponse(wtserver.database.DatabaseConnection.webserverUrl() + "users.php?req=useitem&id="
                + c.getUserId() + "&item=" + code + "&text=" + enc(text));
        if (r == null) r = "";
        System.out.println("[ITEM-USE] " + c.getLoginName() + " item=" + code + " text='" + text + "' -> " + r);
        boolean ok = r.startsWith("ok|");
        boolean coupon = code >= 15001 && code <= 15099;   // v1.6.41: gold / WC / GP coupons
        String out = ok ? r.substring(3) : "";
        int left = 0;   // v1.6.42: units left (users.php answers ok|text|left)
        int bar = out.lastIndexOf('|');
        if (bar >= 0) {
            try { left = Integer.parseInt(out.substring(bar + 1).trim()); } catch (NumberFormatException e) { left = 0; }
            out = out.substring(0, bar);
        }
        if (ok && (code == 10011 || code == 10019) && !out.isEmpty())
            c.setCallsign(out);
        UserInfo ui = new Users().getUserInfo(c.getUserId());
        PrideHandler.Pkt p = new PrideHandler.Pkt(0x141B, ok ? 0 : 1);
        p.i(ui != null ? ui.gold : 0).i(ui != null ? ui.cash : 0).i(ui != null ? ui.gp : 0).i(0)
         .i(ui != null ? wtserver.database.Ranks.nextGp(ui.gp) : 0).b(ui != null ? (ui.level == wtserver.database.Ranks.GM ? 0 : ui.level) : 0)
         .i(unique).s(ok ? left : 1).s(code).i(0).w(coupon ? "" : out).i(ui != null ? ui.wc : 0);
        // v1.6.42: parser 0x34216f70 reads [unique][short left][short code][4 bytes][text][int WC +0xa98]. The 4 bytes
        // were missing, so the WC shown in the lobby became 0 after a coupon, and with left/code = 0 the used item
        // stayed in the list (using it again = disconnect). left 0 = the game removes the item by itself.
        p.send(c);
        if (!ok) {
            PrideHandler.notice(c, motivo(r));
            return;
        }
        String done;
        switch (code) {
            case 10011: case 10019: done = "Tu nuevo nombre es " + out + ". Vuelve a entrar para verlo en todas partes."; break;
            case 10012: done = "Tus bajas y muertes quedaron en 0."; break;
            case 10013: case 10026: done = "Tus victorias y derrotas quedaron en 0."; break;
            case 10014: done = "El clan ahora se llama " + out + "."; break;
            default: done = coupon ? "Cupon canjeado: +" + out.replace("GOLD", "de oro") + "." : "Item usado.";
        }
        PrideHandler.notice(c, done);
        // record / profile refreshed with the new values
        wtserver.server.channel.UserInfoAck info = new wtserver.server.channel.UserInfoAck(c.getCallsign());
        c.write(info.getData(c.getSeqNum(), c), info.getSize());
    }

    /** v1.6.31: CS_IN_THROWITEM_REQ 0x141E [int unique id] -> delete it; ACK 0x141F (result only, the client
     *  reloads its inventory, CShell 0x342b07a0). */
    public static void throwItem(Client c, byte[] buf) {
        int unique = buf != null && buf.length >= 4 ? (buf[0] & 0xff) | (buf[1] & 0xff) << 8 | (buf[2] & 0xff) << 16 | (buf[3] & 0xff) << 24 : 0;
        int code = unique >= 2000000000 ? unique - 2000000000 : unique;
        String r = new DatabaseConnection().getResponse(wtserver.database.DatabaseConnection.webserverUrl()
                + "users.php?req=deleteitem&id=" + c.getUserId() + "&item=" + code);
        if (r == null) r = "";
        System.out.println("[ITEM-THROW] " + c.getLoginName() + " item=" + code + " -> " + r);
        new PrideHandler.Pkt(0x141F, r.startsWith("ok") ? 0 : 1).send(c);
        if (r.startsWith("ok")) {
            ItemListAck list = new ItemListAck(c.getUserId());
            c.write(list.getData(c.getSeqNum()), list.getSize());
        } else {
            PrideHandler.notice(c, "No se pudo borrar ese item.");
        }
    }

    static String motivo(String r) {
        if (r.contains("existe")) return "Ese nombre ya esta en uso.";
        if (r.contains("nombre")) return "Nombre no valido (2 a 12 letras o numeros, sin espacios).";
        if (r.contains("noitem")) return "Ya no tienes ese item.";
        if (r.contains("lider")) return "Solo el lider del clan puede cambiar su nombre.";
        if (r.contains("nousable")) return "Este item se activa solo (no hace falta usarlo).";
        return "No se pudo usar el item.";
    }

    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return ""; }
    }
}
