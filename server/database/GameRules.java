package wtserver.database;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v1.6.27: modes and maps the admin panel has switched on ("Modos y mapas").
 * Read from gamerules.php (one line, see that file) and cached for a few seconds.
 *
 * When a room is created or its rules change, enforce() checks the map byte and the u32 mode of the
 * client's request (same layout for CREATE and CHANGERULE: [len][title][len][password][map][mode u32]...)
 * and, if the panel disabled either, rewrites them IN PLACE to an active mode and an active map that
 * supports it (maps rotate round-robin). "Random map" (254) is also resolved to the rotation whenever
 * some map of that mode is switched off, so the client can never land on a disabled map.
 * Unknown modes (ladder, tutorial...) and an empty/missing configuration leave the request untouched.
 */
public class GameRules extends DatabaseConnection {

    public static final int RANDOM_MAP = 254;
    private static final long CACHE_MS = 10000;

    static class ModeRule {
        long code;
        boolean enabled;
        List<Integer> maps = new ArrayList<Integer>();
        String name;
        String group() {            // family of modelist.dat: AI, hero, wolfhunt, ex-conquest, ice hold, ...
            int low = (int) (code & 0xFF);
            if ((code & 0x40000L) != 0) return "ai";
            if ((code & 0x10000L) != 0) return "hero";
            if (low == 0x80) return "wolfhunt";
            if ((low & 0x40) != 0) return "exconquest";
            if ((low & 0x20) != 0) return "icehold";
            if ((low & 0x04) != 0) return "destruction";
            if ((low & 0x02) != 0) return "deathmatch";
            return "conquest";
        }
    }

    static class Rules {
        LinkedHashMap<Long, ModeRule> modes = new LinkedHashMap<Long, ModeRule>();
        HashMap<Integer, Boolean> maps = new HashMap<Integer, Boolean>();
        HashMap<Integer, String> mapNames = new HashMap<Integer, String>();
        boolean mapOn(int id) { Boolean b = maps.get(id); return b == null || b; }
    }

    private static Rules cached;
    private static long cachedAt;
    private static int rotation;

    private static synchronized Rules rules() {
        long now = System.currentTimeMillis();
        if (cached != null && now - cachedAt < CACHE_MS) return cached;
        Rules r = new Rules();
        try {
            String resp = new GameRules().getResponse(webserver + "gamerules.php");
            if (resp != null && resp.contains("fin")) {
                for (String rec : resp.split(";")) {
                    String[] f = rec.split(",", 5);
                    if (f[0].equals("M") && f.length >= 5) {
                        ModeRule m = new ModeRule();
                        m.code = Long.parseLong(f[1].trim());
                        m.enabled = f[2].trim().equals("1");
                        for (String id : f[3].split("\\|"))
                            if (!id.trim().isEmpty()) m.maps.add(Integer.parseInt(id.trim()));
                        m.name = f[4].trim();
                        r.modes.put(m.code, m);
                    } else if (f[0].equals("P") && f.length >= 4) {
                        int id = Integer.parseInt(f[1].trim());
                        r.maps.put(id, f[2].trim().equals("1"));
                        r.mapNames.put(id, f[3].trim());
                    }
                }
            }
        } catch (Exception e) {
            System.out.println("[RULES] lectura fallida: " + e);
        }
        cached = r;
        cachedAt = now;
        return r;
    }

    private static List<Integer> activeMaps(Rules r, ModeRule m) {
        List<Integer> out = new ArrayList<Integer>();
        for (int id : m.maps)
            if (id != RANDOM_MAP && r.mapOn(id)) out.add(id);
        return out;
    }

    private static boolean allMapsOn(Rules r, ModeRule m) {
        for (int id : m.maps)
            if (!r.mapOn(id)) return false;
        return true;
    }

    /**
     * Checks and fixes the map/mode of a CREATE or CHANGERULE request payload in place.
     * @return a message for the players when something was changed, otherwise null.
     */
    public static String enforce(byte[] buf) {
        try {
            if (buf == null || buf.length < 4) return null;
            int b = buf[0] & 0xff;
            if (1 + b >= buf.length) return null;
            int b1 = buf[1 + b] & 0xff;
            int idx = b1 + b + 2;
            if (idx + 4 >= buf.length) return null;
            int map = buf[idx] & 0xff;
            long mode = ((buf[idx + 1] & 0xffL)) | ((buf[idx + 2] & 0xffL) << 8)
                      | ((buf[idx + 3] & 0xffL) << 16) | ((buf[idx + 4] & 0xffL) << 24);

            Rules r = rules();
            if (r.modes.isEmpty()) return null;
            ModeRule cur = r.modes.get(mode);
            if (cur == null) return null;                       // ladder/tutorial/unknown: untouched

            ModeRule use = cur;
            if (!cur.enabled || activeMaps(r, cur).isEmpty()) {
                use = null;
                for (ModeRule m : r.modes.values())             // same family first, then anything active
                    if (m.enabled && m.group().equals(cur.group()) && !activeMaps(r, m).isEmpty()) { use = m; break; }
                if (use == null)
                    for (ModeRule m : r.modes.values())
                        if (m.enabled && !activeMaps(r, m).isEmpty()) { use = m; break; }
                if (use == null) {
                    System.out.println("[RULES] no hay ningun modo activo con mapas activos: sala sin cambios");
                    return null;
                }
            }
            List<Integer> pool = activeMaps(r, use);
            int newMap = map;
            boolean mapOk = map == RANDOM_MAP ? allMapsOn(r, use) : (use.maps.contains(map) && r.mapOn(map));
            if (!mapOk) {
                synchronized (GameRules.class) {
                    newMap = pool.get(Math.floorMod(rotation++, pool.size()));
                }
            }
            if (newMap == map && use == cur) return null;

            buf[idx] = (byte) newMap;
            buf[idx + 1] = (byte) use.code;
            buf[idx + 2] = (byte) (use.code >> 8);
            buf[idx + 3] = (byte) (use.code >> 16);
            buf[idx + 4] = (byte) (use.code >> 24);
            String mapName = r.mapNames.containsKey(newMap) ? r.mapNames.get(newMap) : ("mapa " + newMap);
            System.out.println("[RULES] sala ajustada: modo 0x" + Long.toHexString(mode) + " mapa " + map
                    + " -> modo 0x" + Long.toHexString(use.code) + " mapa " + newMap);
            if (use != cur)
                return "Ese modo no esta disponible ahora. Sala cambiada a " + use.name + " - " + mapName;
            if (map == RANDOM_MAP)
                return "Mapa aleatorio de la rotacion: " + mapName;
            return "Ese mapa no esta disponible ahora. Sala cambiada a " + mapName;
        } catch (Exception e) {
            System.out.println("[RULES] error: " + e);
            return null;
        }
    }
}
