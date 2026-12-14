package wtserver.server;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import wtserver.Client;
import wtserver.database.DatabaseConnection;

/**
 * v1.6.32: Jackpot / Lucky boxes (17001-17019). Reward table = the client's wt_attributes/bighitboxitem.dat,
 * exported to cajas.tsv (box, item, from, to, days; roll 0-9999).
 *   CS_IN_USEBIGHITBOX_REQ 0x1422 [int box unique id = 2e9 + box] -> roll; 0x1423 (parser CShell 0x342b33b0):
 *     int box unique, short item, short days, short, short, short, byte, int chance x100
 *   CS_IN_GETBIGHITBOX_REQ 0x1424 (the player takes the prize) -> give it; 0x1425 (0x342b3650):
 *     int new item unique id, short item, short days, short, short (+4)
 * The prize is given already on the 0x1422 roll (closing the window must not lose it); 0x1424 only answers.
 */
public final class BoxHandler {
    private BoxHandler() { }

    public static final class Prize { int item, from, to, days; }
    static Map<Integer, List<Prize>> table;
    static final ConcurrentHashMap<Client, int[]> pending = new ConcurrentHashMap<>();
    static final Random RNG = new Random();

    public static synchronized Map<Integer, List<Prize>> table() {
        if (table != null) return table;
        Map<Integer, List<Prize>> t = new HashMap<>();
        try {
            for (String line : Files.readAllLines(Paths.get("cajas.tsv"))) {
                if (line.startsWith("#") || line.trim().isEmpty()) continue;
                String[] f = line.split("\t");
                Prize p = new Prize();
                int box = Integer.parseInt(f[0]);
                p.item = Integer.parseInt(f[1]);
                p.from = Integer.parseInt(f[2]);
                p.to = Integer.parseInt(f[3]);
                p.days = Integer.parseInt(f[4]);
                t.computeIfAbsent(box, k -> new ArrayList<>()).add(p);
            }
        } catch (Exception e) {
            System.out.println("[BOX] cajas.tsv: " + e);
        }
        table = t;
        System.out.println("[BOX] tabla de cajas: " + t.size() + " cajas");
        return t;
    }

    public static void open(Client c, byte[] buf) {
        int unique = buf != null && buf.length >= 4 ? (buf[0] & 0xff) | (buf[1] & 0xff) << 8 | (buf[2] & 0xff) << 16 | (buf[3] & 0xff) << 24 : 0;
        int box = unique >= 2000000000 ? unique - 2000000000 : unique;
        List<Prize> list = table().get(box);
        if (list == null || list.isEmpty()) {
            PrideHandler.notice(c, "Esta caja todavia no tiene premios configurados.");
            new PrideHandler.Pkt(0x1423, 1).i(unique).s(0).s(0).s(0).s(0).s(0).b(0).i(0).send(c);
            return;
        }
        int roll = RNG.nextInt(10000);
        Prize won = list.get(list.size() - 1);
        for (Prize p : list) if (roll >= p.from && roll < p.to) { won = p; break; }
        String r = new DatabaseConnection().getResponse(DatabaseConnection.webserverUrl() + "users.php?req=openbox&id="
                + c.getUserId() + "&box=" + box + "&item=" + won.item + "&days=" + won.days + "&gift=1");   // v1.6.48: prize -> gift box
        if (r == null) r = "";
        System.out.println("[BOX] " + c.getLoginName() + " abre " + box + " tirada " + roll + " -> item " + won.item
                + " " + won.days + " dias: " + r);
        if (!r.startsWith("ok|")) {
            PrideHandler.notice(c, "No se pudo abrir la caja.");
            new PrideHandler.Pkt(0x1423, 1).i(unique).s(0).s(0).s(0).s(0).s(0).b(0).i(0).send(c);
            return;
        }
        String[] rf = r.split("\\|");
        int left = rf.length > 3 ? Integer.parseInt(rf[3].trim()) : 1;
        pending.put(c, new int[]{won.item, won.days, left, unique});
        // v1.6.33: refresh the inventory now (a 1-unit box stayed in the list; using it again = "item does not exist")
        ItemListAck inv = new ItemListAck(c.getUserId());
        c.write(inv.getData(c.getSeqNum()), inv.getSize());
        // v1.6.33: the box count is fixed when the player is back in the lobby (see flushUsed)
        used.computeIfAbsent(c, k -> new java.util.concurrent.ConcurrentHashMap<>()).put(unique, left);
        new PrideHandler.Pkt(0x1423, 0).i(unique).s(won.item).s(won.days).s(won.days).s(0).s(0).b(0)
                .i((won.to - won.from)).send(c);
        PrideHandler.notice(c, "Premio de la caja: item " + won.item + (won.days > 0 ? " (" + won.days + " dias)" : " (permanente)") + ".");
    }

    static final ConcurrentHashMap<Client, Map<Integer, Integer>> used = new ConcurrentHashMap<>();

    /** v1.6.33: the item list alone does not update the box count in the client (a 1-unit box stayed; using it
     *  again = "item does not exist"). CS_IN_USEITEM_ACK 0x141B (parser 0x34216f70) does: [unique][short code]
     *  [short left] -> left > 0 sets the quantity, 0 removes the item. Sent only once the player left the
     *  inventory (0x1456 lobby request): removing the selected item while its windows are open crashes the client. */
    public static void flushUsed(Client c) {
        Map<Integer, Integer> m = used.remove(c);
        if (m == null || m.isEmpty()) return;
        wtserver.database.Users.UserInfo ui = new wtserver.database.Users().getUserInfo(c.getUserId());
        for (Map.Entry<Integer, Integer> e : m.entrySet()) {
            int unique = e.getKey(), box = unique >= 2000000000 ? unique - 2000000000 : unique;
            // v1.6.42: [unique][short LEFT][short CODE][4 bytes][text][int WC] - left and code were swapped (the box
            // got quantity = its code and never left the list) and the WC shown became 0.
            new PrideHandler.Pkt(0x141B, 0).i(ui != null ? ui.gold : 0).i(ui != null ? ui.cash : 0).i(ui != null ? ui.gp : 0).i(0)
                .i(ui != null ? wtserver.database.Ranks.nextGp(ui.gp) : 0).b(ui != null ? (ui.level == wtserver.database.Ranks.GM ? 0 : ui.level) : 0)
                .i(unique).s(e.getValue()).s(box).i(0).w("").i(ui != null ? ui.wc : 0).send(c);
        }
    }

    public static void take(Client c, byte[] buf) {
        int[] p = pending.remove(c);
        int item = p != null ? p[0] : 0, days = p != null ? p[1] : 0;
        new PrideHandler.Pkt(0x1425, 0).i(item > 0 ? 2000000000 + item : 0).s(item).s(days).s(days).s(0).i(0).send(c);
        ItemListAck list = new ItemListAck(c.getUserId());
        c.write(list.getData(c.getSeqNum()), list.getSize());
        GiftHandler.count(c);   // v1.6.48: the prize is in the gift box -> light its icon
        flushUsed(c);   // v1.6.42: the prize window is closed - the used box leaves the list now (not only in the lobby)
    }
}
