package wtserver.database;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * v1.6.27: which items are sold in the WC Shop (wcshop.php: the client's original WC Shop plus the
 * items the admin panel moved there). The client sends payment code 4 for BOTH the Item Shop (gold)
 * and the WC Shop, so before this every WC Shop purchase was charged in gold.
 */
public class ShopStores extends DatabaseConnection {

    private static final long CACHE_MS = 30000;
    private static Set<Integer> wc = new HashSet<Integer>();
    private static long loadedAt;
    private static boolean loaded;

    public static synchronized boolean isWcShop(int itemCode) {
        long now = System.currentTimeMillis();
        if (!loaded || now - loadedAt > CACHE_MS) {
            String resp = new ShopStores().getResponse(webserver + "wcshop.php");
            if (resp != null && resp.endsWith("fin")) {
                Set<Integer> s = new HashSet<Integer>();
                for (String t : resp.split(";"))
                    if (t.matches("\\d{1,5}")) s.add(Integer.parseInt(t));
                wc = s;
                loaded = true;
            } else if (!loaded) {
                System.out.println("[SHOP] lista de la WC Shop no disponible");
            }
            loadedAt = now;
        }
        return wc.contains(itemCode);
    }

    private static Map<Integer, Integer> currency = new HashMap<Integer, Integer>();
    private static long curAt;
    private static boolean curLoaded;

    /**
     * v1.6.28: payment code the item is really sold for (1 = cash, 2 = WC, 4 = gold), or 0 if unknown.
     * From wcshop.php?modo=moneda (client data + panel changes). The client's own payment byte is not
     * reliable: after a CASH purchase it sent 1 (cash) for a gold item (DE-50, 2026-10-11).
     */
    public static synchronized int currencyOf(int itemCode) {
        long now = System.currentTimeMillis();
        if (!curLoaded || now - curAt > CACHE_MS) {
            String resp = new ShopStores().getResponse(webserver + "wcshop.php?modo=moneda");
            if (resp != null && resp.endsWith("fin")) {
                Map<Integer, Integer> m = new HashMap<Integer, Integer>();
                for (String t : resp.split(";")) {
                    if (!t.matches("\\d{1,5}:[gcw]")) continue;
                    char c = t.charAt(t.length() - 1);
                    m.put(Integer.parseInt(t.substring(0, t.indexOf(':'))), c == 'g' ? 4 : (c == 'c' ? 1 : 2));
                }
                currency = m;
                curLoaded = true;
            } else if (!curLoaded) {
                System.out.println("[SHOP] lista de monedas no disponible");
            }
            curAt = now;
        }
        Integer c = currency.get(itemCode);
        return c == null ? 0 : c;
    }
}
