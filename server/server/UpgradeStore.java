package wtserver.server;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.Map;
import java.util.TreeMap;

/**
 * v1.6.20: weapon upgrades (CS_IN_UPGRADEITEM 0x140C / CS_IN_DOWNGRADEITEM 0x140E) kept by the Java
 * server in "upgrades.dat" next to server.properties: one line "userId itemCode mask" where bit N
 * means upgrade slot N (0..3) is installed. users.php is not involved, so nothing changes on the
 * PHP side.
 */
public final class UpgradeStore {
    private static final File FILE = new File("upgrades.dat");
    private static final Map<String, Integer> MASKS = new TreeMap<String, Integer>();
    private static boolean loaded;

    private UpgradeStore() { }

    private static String key(int userId, int code) {
        return userId + " " + code;
    }

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        if (!FILE.exists()) return;
        try (BufferedReader r = new BufferedReader(new FileReader(FILE))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.trim().split("\\s+");
                if (p.length == 3)
                    MASKS.put(p[0] + " " + p[1], Integer.parseInt(p[2]));
            }
            System.out.println("[UPGRADE] cargadas " + MASKS.size() + " armas con mejoras de " + FILE.getAbsolutePath());
        } catch (Exception e) {
            System.out.println("[UPGRADE] no se pudo leer " + FILE + ": " + e);
        }
    }

    private static void save() {
        File tmp = new File(FILE.getPath() + ".tmp");
        try (PrintWriter w = new PrintWriter(new FileWriter(tmp))) {
            for (Map.Entry<String, Integer> e : MASKS.entrySet())
                if (e.getValue() != 0)
                    w.println(e.getKey() + " " + e.getValue());
        } catch (Exception e) {
            System.out.println("[UPGRADE] no se pudo guardar: " + e);
            return;
        }
        FILE.delete();
        if (!tmp.renameTo(FILE))
            System.out.println("[UPGRADE] no se pudo renombrar " + tmp);
    }

    public static synchronized int mask(int userId, int code) {
        load();
        Integer m = MASKS.get(key(userId, code));
        return m == null ? 0 : m;
    }

    public static synchronized void set(int userId, int code, int idx, boolean on) {
        load();
        int m = mask(userId, code);
        m = on ? (m | (1 << idx)) : (m & ~(1 << idx));
        MASKS.put(key(userId, code), m);
        save();
    }

    /** v1.6.42: forget the upgrades of an item the player no longer owns. */
    public static synchronized void clear(int userId, int code) {
        load();
        if (MASKS.remove(key(userId, code)) != null) save();
    }
}
