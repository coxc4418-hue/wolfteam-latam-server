package wtserver.server;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ConcurrentHashMap;
import wtserver.ServerConfig;
import wtserver.database.Users;

/**
 * Backpack shown on a player's soldier and wolf (the bag on the wolf's lower back).
 *
 * The client keeps ten ability slots per player (CShell 0x341d7480 reads them from the first
 * stat region of 0x1605 / 0x1607) and draws the bag of slot 1 using Renewal/AbilityBackpack.dat,
 * keyed by backpack item code (13001-13009; values outside 13001-14000 are dropped by 0x3413df10).
 * With the client patch "Mochila_Clasica", 13008 draws the classic Bag_00 of the old versions.
 * Up to v1.6.16 the server sent 0 there, so no bag was ever drawn.
 */
public final class BackpackResolver {
    private static final long CACHE_MS = 30_000;
    private static final ConcurrentHashMap<Integer, long[]> CACHE = new ConcurrentHashMap<>();

    private BackpackResolver() { }

    /** Owned, non-expired backpack item (highest code wins), otherwise visual.default_backpack. */
    public static short resolve(int userId) {
        long now = System.currentTimeMillis();
        long[] hit = CACHE.get(userId);
        if (hit != null && now - hit[1] < CACHE_MS)
            return (short) hit[0];
        int owned = 0;
        try {
            String today = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date(now));
            for (Users.Item it : new Users().getItems(userId)) {
                if (it.id >= 13001 && it.id <= 13010 && !expired(it.expiry, today))
                    owned = Math.max(owned, it.id);
            }
        } catch (Exception e) {
            System.out.println("[BACKPACK] user=" + userId + " item lookup failed: " + e);
        }
        int code = owned > 0 ? owned : ServerConfig.DEFAULT_BACKPACK;
        CACHE.put(userId, new long[]{code, now, owned});
        return (short) code;
    }

    /** v1.6.22: the backpack the player really owns (13001-13009, not expired), or 0. */
    public static int owned(int userId) {
        resolve(userId);
        long[] hit = CACHE.get(userId);
        return (hit != null && hit.length > 2) ? (int) hit[2] : 0;
    }

    /** Drop the cached value (call after a purchase/gift so the new bag shows on the next room). */
    public static void invalidate(int userId) {
        CACHE.remove(userId);
    }

    private static boolean expired(String expiry, String today) {
        if (expiry == null)
            return false;
        String digits = expiry.replaceAll("[^0-9]", "");
        if (digits.length() < 8)
            return false;  // permanent / unknown format
        digits = (digits + "000000").substring(0, 14);
        return digits.compareTo(today) < 0;
    }
}
