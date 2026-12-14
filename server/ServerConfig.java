package wtserver;

import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;

/**
 * Central server configuration.
 * Reads server.properties if present, otherwise defaults safely to 127.0.0.1.
 * Eliminates Hamachi/VPN dependencies for VPS and local development.
 */
public class ServerConfig {

    public static final String DEFAULT_PUBLIC_IP = "181.215.254.225";
    public static int ADVERTISED_IP = 0xE1FED7B5;   // 181.215.254.225 default
    public static int PUBLIC_IP     = 0xE1FED7B5;   // 181.215.254.225 default
    public static String PUBLIC_IP_STR = DEFAULT_PUBLIC_IP;
    /** shop.price_version in server.properties: "original" (default, no S01) or "legacy" (v1.6.6/1.6.9 bytes). */
    public static String SHOP_PRICE_MODE = "original";
    /**
     * visual.default_backpack: backpack shown on every player/wolf that has no backpack item.
     * The client reads it from ability slot 1 (CShell 0x340efaa0) and looks it up in
     * Renewal/AbilityBackpack.dat by item code. Only 13001-14000 survive the client filter
     * (0x3413df10); the client patch "Mochila_Clasica" makes 13008 draw the classic Bag_00.
     * 0 = no bag (behaviour up to v1.6.16). Declared before the static block so loadConfig can set it.
     */
    public static int DEFAULT_BACKPACK = 13008;
    /**
     * shop.blocked_items: items shown in the client shop (showcase, price 99999999) that can never be
     * bought, only gifted from the admin panel. Default: the beta skins (3046 SZ-552 AW, 5008 TOMMY-45,
     * 1012 KARAKAL UAE) and 3002 AKEI-47 CLASSIC (gold skin).
     */
    public static java.util.Set<Integer> SHOP_BLOCKED = parseCodes("3002,3046,5008,1012");
    /**
     * visual.send_power_items (v1.6.20 default 1): send the ten installed power
     * items by category in the room packets (tattoo, wolf type, claws, dash; see PowerItemResolver). 0 = only the
     * backpack, exactly like v1.6.18.
     */
    public static boolean SEND_POWER_ITEMS = true;
    /**
     * shop.package_acks (v1.6.20): "items" (default) = an opened package is answered with one
     * buy ack per item, so the shop shows the real items at once; "single" = one ack (v1.6.19).
     */
    public static boolean PACKAGE_ACK_PER_ITEM = true;
    /** upgrade.price_gold (v1.6.20): gold charged per weapon upgrade; 0 = free (default). */
    public static int UPGRADE_PRICE_GOLD = 0;
    /**
     * visual.default_trails (v1.6.21): trails given to every wolf that has none of its own:
     * 16999 = fog from the legs, 19799 = light streaks from the bag (client patch Niebla_Lobo).
     * Empty = none.
     */
    public static int[] DEFAULT_TRAILS = {16999, 19799};
    /**
     * visual.dynamic_bags (v1.6.22, needs the client patch Mochilas_Por_Jugador): the wolf shows the
     * backpack the player owns, attached by the client's wolf-part system. 0 = off, 1 = only players
     * who own a backpack (default), 2 = every wolf (the default bag for the rest).
     */
    public static int DYNAMIC_BAGS = 2;
    /** v1.6.31: canal de clanes (2o puerto TCP del servidor de juego; 0 = desactivado) y premio en WC. */
    public static int CLAN_CHANNEL_PORT = 40709;
    public static int CLAN_WC_BASE = 20, CLAN_WC_KILL = 5, CLAN_WC_WIN = 50;
    /** visual.bag_source (v1.6.23): "equipped" (default) = the bag installed in a power slot; "owned" = a bought one. */
    public static String BAG_SOURCE = "equipped";
    /**
     * room.team1 (v1.6.25): faction of room team 1: "red" (default; the room screen lists team 1 under
     * RED TEAM) or "blue" (behaviour up to v1.6.24).
     * In game 2026-10-09 the first player of a room (team 1) was listed under RED TEAM in the room and
     * the scoreboard, but spawned with the blue loadout (basic 30005), so the chosen red character
     * never appeared. Used by the character resolver, the team basics and the per-team backpacks.
     */
    public static boolean TEAM1_RED = true;
    /** room.late_wait (v1.6.38): 1 = in Ice Hold / Destruction a late joiner waits frozen for the next round. */
    public static boolean LATE_WAIT = false;
    /** room.late_join (v1.6.26): 1 = allow entering a room whose match already started (C114). Default 0. */
    public static boolean LATE_JOIN = false;
    /** room.require_opponent (v1.6.28): 1 = a match only starts with at least one player in each team. */
    public static boolean REQUIRE_OPPONENT = true;
    /** room.ai_bots (v1.6.28): 0 = AI rooms / bots disabled (the server ignores "add AI"). */
    public static boolean AI_BOTS = false;
    /** room.roster_mode (test): 0 = team1/team2 lists, 1 = own char in both lists, 2 = swapped. */
    public static int ROSTER_MODE = 0;

    /** true if this room team number is the red faction. */
    public static boolean isRedTeam(int team) {
        return TEAM1_RED ? team == 1 : team == 2;
    }
    /**
     * inventory.broken_items (v1.6.24): codes the client shop lists but the client has no data for
     * (no entry in exitemtext.dat). With one of them in the item list the client hangs after the
     * equip list and never reaches the lobby. They are never listed and cannot be bought.
     */
    public static java.util.Set<Integer> BROKEN_ITEMS =
            parseCodes("12205,12206,12207,12211,12213,19610,20065,20066,20067,20071,20073,21081,21082,21083,21087,21089");

    static java.util.Set<Integer> parseCodes(String s) {
        java.util.Set<Integer> out = new java.util.HashSet<>();
        for (String t : s.split("[,; ]+")) {
            try {
                if (!t.trim().isEmpty()) out.add(Integer.parseInt(t.trim()));
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    static {
        loadConfig();
    }

    public static void loadConfig() {
        try {
            File propFile = new File("server.properties");
            if (!propFile.exists()) {
                propFile = new File("02_SERVER/WTServer/server.properties");
            }
            if (!propFile.exists()) {
                propFile = new File("C:/WolfTeam/02_SERVER/WTServer/server.properties");
            }
            if (propFile.exists()) {
                Properties props = new Properties();
                try (FileInputStream fis = new FileInputStream(propFile)) {
                    props.load(fis);
                }
                SHOP_PRICE_MODE = props.getProperty("shop.price_version", "original").trim().toLowerCase();
                System.out.println("[ServerConfig] shop.price_version=" + SHOP_PRICE_MODE);
                try {
                    DEFAULT_BACKPACK = Integer.parseInt(props.getProperty("visual.default_backpack", "13008").trim());
                } catch (NumberFormatException e) {
                    DEFAULT_BACKPACK = 13008;
                }
                if (DEFAULT_BACKPACK != 0 && (DEFAULT_BACKPACK < 13001 || DEFAULT_BACKPACK > 14000)) {
                    System.out.println("[ServerConfig] visual.default_backpack fuera de 13001-14000 (el cliente lo ignora) -> 0");
                    DEFAULT_BACKPACK = 0;
                }
                System.out.println("[ServerConfig] visual.default_backpack=" + DEFAULT_BACKPACK);
                SHOP_BLOCKED = parseCodes(props.getProperty("shop.blocked_items", "3002,3046,5008,1012"));
                System.out.println("[ServerConfig] shop.blocked_items=" + SHOP_BLOCKED);
                SEND_POWER_ITEMS = "1".equals(props.getProperty("visual.send_power_items", "1").trim());
                System.out.println("[ServerConfig] visual.send_power_items=" + (SEND_POWER_ITEMS ? 1 : 0));
                PACKAGE_ACK_PER_ITEM = !"single".equalsIgnoreCase(props.getProperty("shop.package_acks", "items").trim());
                try {
                    UPGRADE_PRICE_GOLD = Math.max(0, Integer.parseInt(props.getProperty("upgrade.price_gold", "0").trim()));
                } catch (NumberFormatException e) {
                    UPGRADE_PRICE_GOLD = 0;
                }
                System.out.println("[ServerConfig] upgrade.price_gold=" + UPGRADE_PRICE_GOLD);
                java.util.List<Integer> trails = new java.util.ArrayList<>();
                for (String t : props.getProperty("visual.default_trails", "16999,19799").split("[,; ]+")) {
                    try {
                        if (!t.trim().isEmpty()) trails.add(Integer.parseInt(t.trim()));
                    } catch (NumberFormatException ignored) { }
                }
                DEFAULT_TRAILS = new int[trails.size()];
                for (int i = 0; i < DEFAULT_TRAILS.length; i++) DEFAULT_TRAILS[i] = trails.get(i);
                System.out.println("[ServerConfig] visual.default_trails=" + trails);
                try {
                    DYNAMIC_BAGS = Integer.parseInt(props.getProperty("visual.dynamic_bags", "2").trim());
                    CLAN_CHANNEL_PORT = Integer.parseInt(props.getProperty("clan.channel_port", "40709").trim());
                    CLAN_WC_BASE = Integer.parseInt(props.getProperty("clan.wc_base", "20").trim());
                    CLAN_WC_KILL = Integer.parseInt(props.getProperty("clan.wc_per_kill", "5").trim());
                    CLAN_WC_WIN = Integer.parseInt(props.getProperty("clan.wc_win", "50").trim());
                } catch (NumberFormatException e) {
                    DYNAMIC_BAGS = 2;
                }
                System.out.println("[ServerConfig] visual.dynamic_bags=" + DYNAMIC_BAGS);
                BAG_SOURCE = props.getProperty("visual.bag_source", "equipped").trim().toLowerCase();
                TEAM1_RED = "red".equalsIgnoreCase(props.getProperty("room.team1", "red").trim());
                LATE_WAIT = "1".equals(props.getProperty("room.late_wait", "0").trim());   // v1.6.39: off unless tested
                System.out.println("[ServerConfig] room.team1=" + (TEAM1_RED ? "red" : "blue"));
                LATE_JOIN = "1".equals(props.getProperty("room.late_join", "0").trim());
                REQUIRE_OPPONENT = !"0".equals(props.getProperty("room.require_opponent", "1").trim());
                AI_BOTS = "1".equals(props.getProperty("room.ai_bots", "0").trim());
                System.out.println("[ServerConfig] room.require_opponent=" + (REQUIRE_OPPONENT ? 1 : 0) + " room.ai_bots=" + (AI_BOTS ? 1 : 0));
                System.out.println("[ServerConfig] room.late_join=" + (LATE_JOIN ? 1 : 0));
                try { ROSTER_MODE = Integer.parseInt(props.getProperty("room.roster_mode", "0").trim()); } catch (NumberFormatException e) { ROSTER_MODE = 0; }
                System.out.println("[ServerConfig] room.roster_mode=" + ROSTER_MODE);
                System.out.println("[ServerConfig] visual.bag_source=" + BAG_SOURCE);
                String broken = props.getProperty("inventory.broken_items", "").trim();
                if (!broken.isEmpty()) BROKEN_ITEMS = parseCodes(broken);
                System.out.println("[ServerConfig] shop.package_acks=" + (PACKAGE_ACK_PER_ITEM ? "items" : "single"));
                String ipStr = props.getProperty("server.public_ip", "").trim();
                if (ipStr.isEmpty()) {
                    ipStr = props.getProperty("server.ip", "").trim();
                }
                if (!ipStr.isEmpty() && !ipStr.equals("127.0.0.1")) {
                    setPublicIp(ipStr);
                    return;
                }
            }

            // Fallback to environment variable if present
            String envIp = System.getenv("WT_PUBLIC_IP");
            if (envIp != null && !envIp.trim().isEmpty() && !envIp.trim().equals("127.0.0.1")) {
                setPublicIp(envIp.trim());
                return;
            }

            setPublicIp(DEFAULT_PUBLIC_IP);
        } catch (Exception e) {
            System.err.println("[ServerConfig] Notice: Using default IP " + DEFAULT_PUBLIC_IP + " (" + e.getMessage() + ")");
            setPublicIp(DEFAULT_PUBLIC_IP);
        }
    }

    public static void setPublicIp(String ipStr) {
        try {
            String[] parts = ipStr.split("\\.");
            if (parts.length == 4) {
                int b0 = Integer.parseInt(parts[0]) & 0xFF;
                int b1 = Integer.parseInt(parts[1]) & 0xFF;
                int b2 = Integer.parseInt(parts[2]) & 0xFF;
                int b3 = Integer.parseInt(parts[3]) & 0xFF;
                PUBLIC_IP = b0 | (b1 << 8) | (b2 << 16) | (b3 << 24);
                PUBLIC_IP_STR = ipStr;
                ADVERTISED_IP = PUBLIC_IP;
                System.out.println("[ServerConfig] PUBLIC_IP configured: " + ipStr + " (0x" + Integer.toHexString(PUBLIC_IP) + ")");
                return;
            }
        } catch (Exception ignored) {}

        PUBLIC_IP = 0x0100007F;
        PUBLIC_IP_STR = "127.0.0.1";
        ADVERTISED_IP = 0x0100007F;
    }

    /** Wire bytes (LE of PUBLIC_IP) for byte-array payloads: {octet0, octet1, octet2, octet3}. */
    public static String publicIpStr() {
        return PUBLIC_IP_STR;
    }

    public static byte[] advertisedIpBytes() {
        return new byte[] {
            (byte) (PUBLIC_IP & 0xff),
            (byte) ((PUBLIC_IP >> 8) & 0xff),
            (byte) ((PUBLIC_IP >> 16) & 0xff),
            (byte) ((PUBLIC_IP >> 24) & 0xff)
        };
    }
}
