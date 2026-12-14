package wtserver.database;

/**
 * v1.6.27: player rank. The client draws the class emblem straight from the "level" field, which is
 * the SerialNumber of wt_interface/attributes/class/class.txt: 61 = Recruit ... 5 = Colonel 4,
 * 4..0 = generals, 62 = GM. (Before, every account had level 1 = General.)
 * The rank follows the account's GP with this table; 62 (GM) is kept as set by the admin.
 */
public final class Ranks {
    public static final int GM = 62;
    public static final int RECRUIT = 61;

    /** GP needed for serial 60, 59, ... 0 (index 0 = serial 60). */
    private static final int[] GP_FOR = {
        1000, 2000, 3000, 4500,                     // Private 1-4
        6000, 8000, 10000, 12500,                   // Private 1st Class
        15000, 18000, 21000, 25000,                 // Corporal
        30000, 35000, 40000, 46000,                 // Sergeant
        52000, 60000, 68000, 76000,                 // Staff Sergeant
        85000, 95000, 105000, 115000,               // Sergeant 1st Class
        130000, 145000, 160000, 175000,             // Master Sergeant
        195000, 215000, 235000, 255000,             // Sergeant Major
        280000, 305000, 330000, 360000,             // 2nd Lieutenant
        390000, 420000, 455000, 490000,             // 1st Lieutenant
        530000, 570000, 610000, 650000,             // Captain
        700000, 750000, 800000, 850000,             // Major
        910000, 970000, 1030000, 1100000,           // Lieutenant Colonel
        1200000, 1300000, 1400000, 1500000,         // Colonel
        1700000, 2000000, 2400000, 2800000, 3500000 // Brigadier G, Major G, Lieutenant G, General, G of the Army
    };

    private Ranks() { }

    public static int levelForGp(int gp) {
        int level = RECRUIT;
        for (int i = 0; i < GP_FOR.length; i++)
            if (gp >= GP_FOR[i]) level = 60 - i;
        return level;
    }

    /** GP the next rank needs (the record window shows "gp / next" and a progress bar). */
    public static int nextGp(int gp) {
        for (int need : GP_FOR)
            if (gp < need) return need;
        return GP_FOR[GP_FOR.length - 1];
    }

    /** Level to show for an account: GM stays GM, everybody else follows the GP. */
    public static int effectiveLevel(int storedLevel, int gp) {
        return storedLevel == GM ? GM : levelForGp(gp);
    }
}
