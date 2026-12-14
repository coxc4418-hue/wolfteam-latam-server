package wtserver.server;

import wtserver.Client;
import wtserver.database.DatabaseConnection;

/**
 * v1.6.48: gift box (REGALOS). Formats from CShell (2026-11-07); every ACK starts with the result byte.
 *  0x1A0E ITEM_COUNT_REQ -> 0x1A0F: s16 capacity, s16 gifts (parser 0x342062b0; >0 lights the icon)
 *  0x1A02 LIST_REQ [u8 tab][u8 per page (13)][u8 page] -> 0x1A03 (parser 0x34220960):
 *         u8 tab (must match the open tab), u8 page, u8 pages, u16 "left", u8 n,
 *         n x {u32 gift id, u16 item, u16 days, u8 len + UTF-16 sender, u8 state, u8 len + ASCII date}
 *  0x1A04 DETAILLIST_REQ [u32 gift id][u8 tab] -> 0x1A05 (parser 0x34227810): u8 sent-tab, u32 gift id,
 *         u16 item, u16 days, u8 state, wstr sender, astr date, wstr message, u8, u32 refund cash, u32 refund gold
 *  0x1A06 USEGIFT_REQ [u32 gift id] -> 0x1A07 (parser 0x34204730): u32 gold, u32 AP,
 *         u32 unique, u16 code, u8 len + 14 ASCII expiry, u16 days/units, u8, u8 package(1), u8
 * Gifts live in MySQL (users.php giftlist / giftuse / giftcount).
 */
public final class GiftHandler {
    private GiftHandler() { }

    public static final int CAPACITY = 100;

    static String call(String q) {
        String r = new DatabaseConnection().getResponse(DatabaseConnection.webserverUrl() + "users.php?" + q);
        return r == null ? "" : r.trim();
    }

    public static boolean handle(Client c, int msgId, byte[] buf) {
        try {
            switch (msgId) {
                case 0x1A0E: count(c); return true;
                case 0x1A02: list(c, buf); return true;
                case 0x1A04: detail(c, buf); return true;
                case 0x1A06: use(c, buf); return true;
                // Pride Chain button (CShell parsers 0x342c1ff0 / 0x342471b0): no chains in this server,
                // answer an empty list so the window opens instead of "Undefined Msg"
                case 0x1748: new PrideHandler.Pkt(0x1749, 0).b(0).send(c); return true;
                case 0x1746: new PrideHandler.Pkt(0x1747, 0).b(0).b(0).b(0).send(c); return true;
                default: return false;
            }
        } catch (Exception e) {
            System.out.println("[GIFT] error 0x" + Integer.toHexString(msgId) + ": " + e);
            return true;
        }
    }

    public static void count(Client c) {
        int n = 0;
        try { n = Integer.parseInt(call("req=giftcount&id=" + c.getUserId())); } catch (Exception ignored) { }
        // gifts > 0 makes the client pop a Korean-only "new gift" box (no English text in this client):
        // the count goes as 0 (the list shows the real gifts); > 90% full still warns.
        new PrideHandler.Pkt(0x1A0F, 0).s(CAPACITY).s(n * 10 > CAPACITY * 9 ? n : 0).send(c);
    }

    static void list(Client c, byte[] buf) {
        int tab = buf != null && buf.length > 0 ? buf[0] & 0xff : 0;
        int per = buf != null && buf.length > 1 && (buf[1] & 0xff) > 0 ? buf[1] & 0xff : 13;
        int page = buf != null && buf.length > 2 ? buf[2] & 0xff : 0;
        String[] recs = new String[]{"0"};
        if (tab == 0) {          // RECEIVED; the SENT tab stays empty (gifts between players are not sold here)
            String r = call("req=giftlist&id=" + c.getUserId() + "&page=" + page + "&per=" + per);
            if (!r.isEmpty()) recs = r.split(";");
        }
        int total = 0;
        try { total = Integer.parseInt(recs[0].trim()); } catch (Exception ignored) { }
        int pages = (total + per - 1) / per;
        PrideHandler.Pkt p = new PrideHandler.Pkt(0x1A03, 0);
        p.b(tab).b(page).b(pages).s(Math.max(0, CAPACITY - total)).b(recs.length - 1);
        for (int k = 1; k < recs.length; k++) {
            String[] f = recs[k].split("\\|", -1);
            int item = Integer.parseInt(f[1]), days = Integer.parseInt(f[2]), qty = Integer.parseInt(f[3]);
            p.i(Integer.parseInt(f[0])).s(item).s(days > 0 ? days : qty > 1 ? qty : 0);
            p.w(f[4].length() > 15 ? f[4].substring(0, 15) : f[4]).b(0).a(f[5], 14);   // sender buffer = 64 bytes
        }
        p.send(c);
        System.out.println("[GIFT] " + c.getLoginName() + " lista tab=" + tab + " pag=" + page + " -> " + (recs.length - 1) + "/" + total);
    }

    static void detail(Client c, byte[] buf) {
        int gid = buf != null && buf.length >= 4 ? (buf[0] & 0xff) | (buf[1] & 0xff) << 8 | (buf[2] & 0xff) << 16 | (buf[3] & 0xff) << 24 : 0;
        String r = call("req=giftget&id=" + c.getUserId() + "&gift=" + gid);
        String[] f = r.split("[|]", -1);
        if (f.length < 6) {
            PrideHandler.notice(c, "Ese regalo ya no esta en el almacen.");
            new PrideHandler.Pkt(0x1A05, 1).send(c);
            return;
        }
        int item = Integer.parseInt(f[1]), days = Integer.parseInt(f[2]), qty = Integer.parseInt(f[3]);
        String sender = f[4].length() > 15 ? f[4].substring(0, 15) : f[4];
        String msg = "CAJA".equals(f[4]) ? "Premio de una caja." : "TIENDA".equals(f[4]) ? "Compra de la tienda." : "Regalo.";
        if (qty > 1) msg += " Cantidad: " + qty + ".";
        new PrideHandler.Pkt(0x1A05, 0).b(0).i(gid).s(item).s(days > 0 ? days : qty > 1 ? qty : 0).b(0)
                .w(sender).a(f[5], 10).w(msg).b(0).i(0).i(0).send(c);
        System.out.println("[GIFT] " + c.getLoginName() + " detalle regalo " + gid + " item " + item);
    }

    static void use(Client c, byte[] buf) {
        int gid = buf != null && buf.length >= 4 ? (buf[0] & 0xff) | (buf[1] & 0xff) << 8 | (buf[2] & 0xff) << 16 | (buf[3] & 0xff) << 24 : 0;
        String r = call("req=giftuse&id=" + c.getUserId() + "&gift=" + gid);
        System.out.println("[GIFT] " + c.getLoginName() + " usa regalo " + gid + ": " + r);
        if (!r.startsWith("ok|")) {
            PrideHandler.notice(c, "Ese regalo ya no esta en el almacen.");
            new PrideHandler.Pkt(0x1A07, 1).send(c);
            return;
        }
        String[] f = r.split("\\|");
        int item = Integer.parseInt(f[1]), days = Integer.parseInt(f[2]), qty = Integer.parseInt(f[3]);
        String expiry = f[4];
        int gold = Integer.parseInt(f[5]), cash = Integer.parseInt(f[6]);
        new PrideHandler.Pkt(0x1A07, 0).i(gold).i(cash)
                .i(2000000000 + item).s(item).a(expiry, 14).s(days > 0 ? days : qty).b(0).b(0).b(0).send(c);
        // the inventory list is the truth (units of boxes, extended days): send it fresh
        ItemListAck inv = new ItemListAck(c.getUserId());
        c.write(inv.getData(c.getSeqNum()), inv.getSize());
        count(c);
    }

    /** a prize / package item straight to the gift box */
    public static void add(int userId, int item, int days, int qty, String sender) {
        String r = call("req=giftadd&id=" + userId + "&item=" + item + "&days=" + days + "&qty=" + qty
                + "&sender=" + java.net.URLEncoder.encode(sender == null ? "" : sender));
        System.out.println("[GIFT] +regalo user=" + userId + " item=" + item + " dias=" + days + " x" + qty + ": " + r);
    }
}
