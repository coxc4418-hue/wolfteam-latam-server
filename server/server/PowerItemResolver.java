package wtserver.server;

import java.util.concurrent.ConcurrentHashMap;
import wtserver.ServerConfig;
import wtserver.database.Users;

/**
 * Ability slots of the room stat region (0x1605 RoomCharsAck / 0x1607 EnterAck, region 0, 15 x u16).
 *
 * v1.6.20, from CShell (live dump): the per-player getter 0x340d0230(index) returns slot[index]
 * directly for index 0..2 and, for index >= 3, searches slots 3..14 for the first item whose
 * category (0x340596c0) equals index. Categories by item code:
 *   12001-12999 -> 0  tattoo           (fixed slot 0)
 *   13001-14000 -> 1  backpack         (fixed slot 1, BackpackResolver)
 *   11001-11100 -> 2  wolf type (Power/Guardian/...)  (fixed slot 2)
 *   16001-17000 -> 3, 18001-19000 -> 4, 19001-19100 -> 5, 19501-19600 -> 6,
 *   19701-19800 -> 7 (wolf claws), 20001-20999 -> 8, 21001-21999 -> 9,
 *   19101-20000 otherwise -> 10 (wolf dash 19601/19606-19610), anything else -> 12.
 * The items come from the ten installed power slots (equiplist 24..33, 2,000,000,000 + code).
 * visual.send_power_items=0 sends only the backpack, byte-identical to v1.6.18.
 */
public final class PowerItemResolver {
    private static final long CACHE_MS = 30_000;
    private static final ConcurrentHashMap<Integer, Object[]> CACHE = new ConcurrentHashMap<>();

    private PowerItemResolver() { }

    /** Item category exactly as the client computes it (CShell 0x340596c0). */
    public static int category(int code) {
        if (code - 12001 >= 0 && code - 12001 <= 999) return 0;
        if (code - 20001 >= 0 && code - 20001 <= 999) return 8;
        if (code - 21001 >= 0 && code - 21001 <= 999) return 9;
        if (code - 13001 >= 0 && code - 13001 <= 999) return 1;
        if (code - 11001 >= 0 && code - 11001 <= 99) return 2;
        if (code - 16001 >= 0 && code - 16001 <= 999) return 3;
        if (code - 18001 >= 0 && code - 18001 <= 999) return 4;
        if (code - 19001 >= 0 && code - 19001 <= 99) return 5;
        if (code - 19501 >= 0 && code - 19501 <= 99) return 6;
        if (code - 19701 >= 0 && code - 19701 <= 99) return 7;
        long rel = (code - 19001) & 0xFFFFFFFFL;   // unsigned compare, like the client
        return rel > 999 ? 12 : 10;
    }

    /** 15 ability slots for the stat region of one player (no team: no per-player backpack). */
    public static short[] slots(int userId, boolean bot) {
        return slots(userId, bot, 0);
    }

    /**
     * v1.6.22: with visual.dynamic_bags the player's backpack is also sent as a virtual wolf-part code
     * (client patch Mochilas_Por_Jugador: wolfparts.dat attaches that bag model to the 'Backpack'
     * socket, CShell 0x34193030 / 0x340d9ad0 for every ability code 19701-19800):
     *   red team (2) = 19760 + n, blue team (1) = 19770 + n, n = backpack item - 13000.
     * dynamic_bags 1 = only players who own a backpack, 2 = everybody (default bag for the rest).
     */
    /**
     * v1.6.23: the backpack the player has EQUIPPED (installed in a power slot, equiplist 24..33);
     * 0 = none, so the fixed/classic one is shown. visual.bag_source=owned uses the bought one instead.
     */
    public static int equippedBag(int userId) {
        if ("owned".equals(ServerConfig.BAG_SOURCE))
            return BackpackResolver.owned(userId);
        // v1.6.27: with several bags installed, the one in the LAST power slot wins (the player just put it
        // there); before, an older bag in slot 1 hid a newly installed one (e.g. Halloween in slot 2).
        int bag = 0;
        for (int code : power(userId))
            if (code >= 13001 && code <= 13010) bag = code;
        return bag;
    }

    public static int dynamicBagCode(int userId, boolean bot, int team) {
        int mode = ServerConfig.DYNAMIC_BAGS;
        if (mode == 0 || (team != 1 && team != 2)) return 0;
        int bag = bot ? 0 : equippedBag(userId);
        if (bag == 0 && mode >= 2) bag = ServerConfig.DEFAULT_BACKPACK;
        if (bag == 13010) return wtserver.ServerConfig.isRedTeam(team) ? 19780 : 19781;   // Alas de Demonio
        if (bag < 13001 || bag > 13009) return 0;
        return (wtserver.ServerConfig.isRedTeam(team) ? 19760 : 19770) + (bag - 13000);
    }

    public static short[] slots(int userId, boolean bot, int team) {
        short[] s = new short[15];
        int eqBag = bot ? 0 : equippedBag(userId);
        s[1] = (short) (eqBag != 0 ? eqBag : ServerConfig.DEFAULT_BACKPACK);
        if (!ServerConfig.SEND_POWER_ITEMS)
            return s;
        int next = 3;
        boolean[] haveCat = new boolean[16];
        if (!bot) {
            for (int code : power(userId)) {
                if (code == 0) continue;
                int cat = category(code);
                if (cat == 1) continue;                      // the backpack slot is BackpackResolver's
                if (cat == 0 && s[0] == 0) { s[0] = (short) code; continue; }
                if (cat == 2 && s[2] == 0) { s[2] = (short) code; continue; }
                if (cat == 0 || cat == 2) continue;          // a second tattoo / wolf type has no slot
                if (next < s.length) {
                    s[next++] = (short) code;
                    haveCat[cat] = true;
                }
            }
        }
        int dyn = dynamicBagCode(userId, bot, team);
        if (dyn != 0 && next < s.length && !haveCat[7]) {
            s[next++] = (short) dyn;          // its trail record = the bag light, so 19799 is not needed
            haveCat[7] = true;
        } else if (dyn != 0 && next < s.length) {
            s[next++] = (short) dyn;          // claws keep the swipe trail, the bag is still attached
        }
        // v1.6.21: visual.default_trails - every wolf (bots too) without its own trail of that
        // category gets the server's default ones: 16999 = fog from the legs (category 3, the
        // "Scratch" slot), 19799 = light streaks out of the bag (category 7, the claw-trail slot).
        // The client draws a trail for getter(3) and getter(7) (CShell 0x340dcd2c) and skips codes
        // it has no AbilitySwingTrail record for (0x340668a0 -> null), so old clients are safe.
        boolean red = wtserver.ServerConfig.isRedTeam(team);
        boolean gm = !bot && isGm(userId);
        // v1.6.32: GM theme = gold claw swipes (16997, Estelas_Manos client patch moved it to the hands). The bag
        // slot (category 7) is taken by the dynamic bag, so the old gold bag light 19797 never showed.
        if (gm && !haveCat[3] && next < s.length) {
            s[next++] = (short) 16997;
            haveCat[3] = true;
        }
        for (int code0 : ServerConfig.DEFAULT_TRAILS) {
            // v1.6.28: team colours. 16999 = blue lightning from the legs, 16998 = red, 16997 = gold (GM);
            // 19799/19798/19797 = blue/red/gold light out of the bag area (Rayos_Lobo client patch).
            int code = code0;
            if (code0 == 16999) code = gm ? 16997 : (red ? 16998 : 16999);
            if (code0 == 19799) code = gm ? 19797 : (red ? 19798 : 19799);
            int cat = category(code);
            if (cat <= 2 || haveCat[cat] || next >= s.length) continue;
            s[next++] = (short) code;
            haveCat[cat] = true;
        }
        return s;
    }

    private static final ConcurrentHashMap<Integer, Object[]> GM_CACHE = new ConcurrentHashMap<>();

    /** v1.6.28: GM accounts (rank 62) get the gold trails. Cached like the power items. */
    public static boolean isGm(int userId) {
        if (userId <= 0) return false;
        long now = System.currentTimeMillis();
        Object[] hit = GM_CACHE.get(userId);
        if (hit != null && now - (Long) hit[1] < CACHE_MS) return (Boolean) hit[0];
        boolean gm = false;
        try {
            wtserver.database.Users.UserInfo u = new wtserver.database.Users().getUserInfo(userId);
            gm = u != null && u.level == wtserver.database.Ranks.GM;
        } catch (Exception ignored) { }
        GM_CACHE.put(userId, new Object[]{gm, now});
        return gm;
    }

    private static int[] power(int userId) {
        long now = System.currentTimeMillis();
        Object[] hit = CACHE.get(userId);
        if (hit != null && now - (Long) hit[1] < CACHE_MS)
            return (int[]) hit[0];
        int[] p = new int[10];
        try {
            int[] eq = new Users().getEquipList(userId);
            if (eq != null) {
                for (int i = 0; i < 10 && 24 + i < eq.length; i++) {
                    int v = eq[24 + i];
                    int code = v >= 2000000000 ? v - 2000000000 : v;
                    if (code > 0 && code <= 0xFFFF)
                        p[i] = code;
                }
            }
        } catch (Exception e) {
            System.out.println("[POWER] user=" + userId + " equip lookup failed: " + e);
        }
        CACHE.put(userId, new Object[]{p, now});
        return p;
    }

    /** Drop the cached items (after the player changes the installed power items). */
    public static void invalidate(int userId) {
        CACHE.remove(userId);
    }
}
