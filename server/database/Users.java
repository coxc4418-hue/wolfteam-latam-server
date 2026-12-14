/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */

package wtserver.database;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.StringTokenizer;

/**
 *
 * @author MSI
 */
public class Users extends DatabaseConnection {
    
    private String weburl;
    
    public Users()
    {
        weburl = webserver + "users.php";
    }
    
    public int getLogin(String user, String password)
    {
        // NOTE: Password is intentionally NOT sent — the WolfTeam client sends an
        // encrypted blob, not plaintext. users.php does username-only lookup for the
        // game server; launcher auth is handled by api/login.php separately.
        String web = weburl + "?req=login&name=" + user;
        
        String response = getResponse(web);
        
        // Defensive: a null/blank/non-numeric response means the login couldn't be resolved.
        // Return -1 (treated as a failed login by the caller) instead of throwing
        // NumberFormatException, which would crash the message handler.
        if (response == null) {
            return -1;
        }
        try {
            return Integer.parseInt(response.trim());
        } catch (NumberFormatException e) {
            System.out.println("[Users.getLogin] non-numeric response for " + user + ": '" + response + "'");
            return -1;
        }
    }
    
    public class UserInfo {

        public String callsign;
        public int level, gp, gold, wc, cash, kill, death;
        public int win, lose;   // v1.6.27
        public int hsKill, swKill, wolfKill;   // v1.6.36: kills by headshot / special weapon / wolf

        public UserInfo(String callsign, int level, int gp, int gold, int wc, int cash, int kill, int death) {
            this.callsign = callsign;
            this.level = level;
            this.gp = gp;
            this.gold = gold;
            this.wc = wc;
            this.cash = cash;
            this.kill = kill;
            this.death = death;
        }
    }
    
    /**
     * v1.6.15: the client freezes in the lobby with callsigns like "[GM]†Anderson™"
     * (every frozen session from v1.6.7 on had it; every working one had a plain name such as
     * "mid" or "AdminWolf"). Only plain letters/digits/underscore, max 12, reach the client.
     */
    public static String safeCallsign(String raw, int user_id)
    {
        StringBuilder sb = new StringBuilder();
        if (raw != null) {
            for (char ch : raw.toCharArray()) {
                if ((ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9') || ch == '_')
                    sb.append(ch);
                if (sb.length() == 12) break;
            }
        }
        if (sb.length() < 2) sb = new StringBuilder("Player" + user_id);
        String clean = sb.toString();
        if (raw != null && !clean.equals(raw))
            System.out.println("[CALLSIGN] user " + user_id + ": '" + raw + "' -> '" + clean + "' (caracteres no permitidos o muy largo)");
        return clean;
    }

    public UserInfo getUserInfo(int user_id)
    {
        String web = weburl + "?req=get&id=" + user_id;
        
        String response = getResponse(web);
        StringTokenizer st = new StringTokenizer(response, ";");
        
        while(st.hasMoreTokens())
        {
            String callsign = safeCallsign(st.nextToken(), user_id);
            int level = Integer.parseInt(st.nextToken());
            int gp = Integer.parseInt(st.nextToken());
            int gold = Integer.parseInt(st.nextToken());
            int wc = Integer.parseInt(st.nextToken());
            int cash = Integer.parseInt(st.nextToken());
            int kill = Integer.parseInt(st.nextToken());
            int death = Integer.parseInt(st.nextToken());
            
            level = Ranks.effectiveLevel(level, gp);   // v1.6.27: emblem follows GP (61 Recruit ... 0 General)
            UserInfo userInfo = new UserInfo(callsign, level, gp, gold, wc, cash, kill, death);
            try {   // v1.6.27: wins/loses (older users.php does not send them)
                if (st.hasMoreTokens()) userInfo.win = Integer.parseInt(st.nextToken().trim());
                if (st.hasMoreTokens()) userInfo.lose = Integer.parseInt(st.nextToken().trim());
                if (st.hasMoreTokens()) userInfo.hsKill = Integer.parseInt(st.nextToken().trim());
                if (st.hasMoreTokens()) userInfo.swKill = Integer.parseInt(st.nextToken().trim());
                if (st.hasMoreTokens()) userInfo.wolfKill = Integer.parseInt(st.nextToken().trim());
            } catch (NumberFormatException ignored) { }
            
            return userInfo;
        }
        
        return null;
    }  
    
        public class Item {
        public int id;
        public int type;
        public int upgrade;
        public String expiry;
        public int quantity = 1;   // v1.6.48: units of a count item (boxes, kits...)

        public Item(int id, int type, int upgrade, String expiry) {
            this.id = id;
            this.type = type;
            this.upgrade = upgrade;
            this.expiry = expiry;
        }
    }
    public ArrayList<Item> getItems(int user_id)
    {
        // The database entitlement tables are authoritative, but this client
        // also rebuilds its lock widgets from the EX-item inventory on login.
        // Removing 10050..10064 here made a newly bought slot look open until
        // reconnect and then lock again.  Keep one deterministic, permanent
        // client-visible mirror row per entitlement; never let duplicates
        // accumulate.
        syncSlotVoucherRows(user_id);
        String web = weburl + "?req=getitem&q=1&id=" + user_id;
        
        String response = getResponse(web);
        ArrayList<Item> items = new ArrayList<Item>();
        if(response == null)
            return items;
        StringTokenizer st = new StringTokenizer(response, ";");
        while(st.hasMoreTokens())
        {
            int id = Integer.parseInt(st.nextToken());
            int type = Integer.parseInt(st.nextToken());
            int upgrade = Integer.parseInt(st.nextToken());
            String expiry = st.nextToken();
            int qty = 1;
            try { qty = Math.max(1, Integer.parseInt(st.nextToken())); } catch (Exception ignored) { }
            Item it = new Item(id, type, upgrade, expiry);
            it.quantity = qty;
            items.add(it);
        }

        return items;
    } 
    
    /** v1.6.46: spends one unit of an item (users.php req=consume). Returns units left, -1 if not owned. */
    public int consumeItem(int user_id, int item_id)
    {
        String[] r = consumeAndExtend(user_id, item_id, 0, 0);
        return r == null ? -1 : Integer.parseInt(r[0]);
    }

    /** v1.6.46: spends one item and gives 'days' more to item 'extend'. Returns {left, new expiry or ""}, null if not owned. */
    public String[] consumeAndExtend(int user_id, int item_id, int extend, int days)
    {
        String r = getResponse(weburl + "?req=consume&id=" + user_id + "&item=" + item_id + "&extend=" + extend + "&days=" + days);
        if (r == null || !r.trim().startsWith("ok|")) return null;
        String[] p = r.trim().split("[|]", -1);
        String left = p.length > 1 ? p[1].trim() : "0";
        try { Integer.parseInt(left); } catch (Exception e) { left = "0"; }
        return new String[] { left, p.length > 2 ? p[2].trim() : "" };
    }

    public void addItems(int user_id, int item_id, int itemType)
    {
        String web = weburl + "?req=additem&id=" + user_id + "&item_id=" + item_id + "&type=" + itemType;
        
        String response = getResponse(web);
    }  

    public class PurchaseResult {
        public boolean success;
        public String expiry;
        public int gold, wc, cash;
        public String error;
        /** v1.6.20: items really given, one {code, days} + expiry each (a package gives several). */
        public final java.util.ArrayList<int[]> items = new java.util.ArrayList<int[]>();
        public final java.util.ArrayList<String> itemExpiry = new java.util.ArrayList<String>();

        public PurchaseResult(boolean success, String expiry, int gold, int wc, int cash, String error) {
            this.success = success;
            this.expiry = expiry;
            this.gold = gold;
            this.wc = wc;
            this.cash = cash;
            this.error = error;
        }
    }

    /**
     * Commit a shop purchase in one database transaction. currency is the
     * verified request code: 1=AP(cash), 2=WC, 4=Gold.
     */
    /** v1.6.48: purchases of this instance go to the gift box (packages, boxes) instead of the inventory */
    public boolean toGift = false;

    public PurchaseResult purchase(int user_id, int item_id, int itemType,
                                   int days, int currency, long price)
    {
        // Showcase items (shop.blocked_items): visible in the shop at 99999999 but never sold;
        // they are only given away from the admin panel.
        if (wtserver.ServerConfig.SHOP_BLOCKED.contains(item_id)) {
            System.out.println("[SHOP] user=" + user_id + " intento comprar item bloqueado " + item_id);
            return new PurchaseResult(false, "", 0, 0, 0, "insufficient-funds");  // shows "Insufficient Gold/AP" (no kick)
        }
        String web = weburl + "?req=purchase&id=" + user_id
                + "&item_id=" + item_id + "&type=" + itemType
                + "&days=" + days + "&currency=" + currency + "&price=" + price
                + (toGift ? "&gift=1" : "");   // v1.6.48: to the gift box
        String response = getResponse(web);
        if (response == null)
            return new PurchaseResult(false, "", 0, 0, 0, "no-response");
        String[] fields = response.trim().split(";", -1);
        if (fields.length >= 5 && "1".equals(fields[0])) {
            try {
                return new PurchaseResult(true, fields[1], Integer.parseInt(fields[2]),
                        Integer.parseInt(fields[3]), Integer.parseInt(fields[4]), "");
            } catch (NumberFormatException ignored) {
                return new PurchaseResult(false, "", 0, 0, 0, "malformed-success");
            }
        }
        String error = fields.length > 1 ? fields[1] : response.trim();
        return new PurchaseResult(false, "", 0, 0, 0, error);
    }
    
    /** inventory.type for an item code: 1 = character (30000-30999), 0 = anything else. */
    public static int inventoryType(int itemCode)
    {
        return (itemCode >= 30000 && itemCode <= 30999) ? 1 : 0;
    }

    /**
     * v1.6.19: buy a shop package (14xxx). The package price is charged once, on the first item
     * that can be sold; every other item of the package is added at price 0. The package code
     * itself is never stored, so the inventory shows the real items (after re-entering the
     * inventory list / reconnecting). Showcase items (shop.blocked_items) are never handed out.
     * Each item keeps its own duration from setitemdata.dat; a package bought as permanent
     * (days == 0) gives permanent items.
     */
    public PurchaseResult purchasePackage(int user_id, int package_id, int[][] contents,
                                          int days, int currency, long price)
    {
        if (wtserver.ServerConfig.SHOP_BLOCKED.contains(package_id)) {
            System.out.println("[SHOP] user=" + user_id + " intento comprar paquete bloqueado " + package_id);
            return new PurchaseResult(false, "", 0, 0, 0, "insufficient-funds");
        }
        PurchaseResult first = null;
        PurchaseResult last = null;
        int given = 0;
        java.util.ArrayList<int[]> gotItems = new java.util.ArrayList<int[]>();
        java.util.ArrayList<String> gotExpiry = new java.util.ArrayList<String>();
        for (int[] it : contents) {
            int code = it[0];
            int itemDays = days == 0 ? 0 : it[1];
            if (wtserver.ServerConfig.SHOP_BLOCKED.contains(code)) {
                System.out.println("[PACK] user=" + user_id + " paquete " + package_id + ": item vitrina " + code + " omitido");
                continue;
            }
            PurchaseResult r = purchase(user_id, code, inventoryType(code), itemDays, currency, first == null ? price : 0);
            if (first == null) {
                if (!r.success) {
                    if ("item-disabled".equals(r.error) || "already-owned".equals(r.error))
                        continue;      // try to charge the package on the next item
                    return r;          // e.g. insufficient-funds: nothing was given
                }
                first = r;
            }
            if (r.success) {
                last = r;
                given++;
                gotItems.add(new int[]{code, itemDays});
                gotExpiry.add(r.expiry);
            } else {
                System.out.println("[PACK] user=" + user_id + " paquete " + package_id + ": item " + code + " fallo " + r.error);
            }
        }
        if (first == null)
            return new PurchaseResult(false, "", 0, 0, 0, "item-disabled");
        System.out.println("[PACK] user=" + user_id + " abrio paquete " + package_id + ": " + given + "/" + contents.length + " items");
        PurchaseResult done = new PurchaseResult(true, first.expiry, last.gold, last.wc, last.cash, "");
        done.items.addAll(gotItems);
        done.itemExpiry.addAll(gotExpiry);
        return done;
    }

    /** Item codes the admin panel has taken off the in-game shop (users.php req=shophidden). */
    public ArrayList<Integer> getHiddenShopCodes()
    {
        ArrayList<Integer> codes = new ArrayList<Integer>();
        String response = getResponse(weburl + "?req=shophidden");
        if (response == null)
            return codes;
        StringTokenizer st = new StringTokenizer(response, ";");
        while (st.hasMoreTokens()) {
            try {
                int c = Integer.parseInt(st.nextToken().trim());
                if (c > 0 && c <= 65535) codes.add(c);
            } catch (NumberFormatException ignored) {
            }
        }
        return codes;
    }

    public void setEquip(String field, int value, int user_id)
    {
        String web = weburl + "?req=equip&id=" + user_id + "&field=" + field + "&value=" + value;
        
        String response = getResponse(web);
    }

    /**
     * Synchronize the client-visible slot vouchers from durable entitlement
     * tables.  This is intentionally a projection, not the ownership source:
     * it fixes reconnect lock state while also removing historical duplicates.
     */
    public void syncSlotVoucherRows(int user_id)
    {
        getResponse(weburl + "?req=syncslotvouchers&id=" + user_id);
    }

    /** @deprecated compatibility alias for older callers. */
    @Deprecated
    public void removeSlotVoucherRows(int user_id)
    {
        syncSlotVoucherRows(user_id);
    }

    /** Persist an activated Power Slot (1..10). These are account upgrades,
     * not regular items, so they must survive a reconnect without appearing as
     * duplicate EX inventory entries. */
    public void unlockPowerSlot(int user_id, int slot)
    {
        if (slot < 1 || slot > 10) {
            System.out.println("[Users.unlockPowerSlot] invalid slot " + slot);
            return;
        }
        getResponse(weburl + "?req=unlockpowerslot&id=" + user_id + "&slot=" + slot);
    }

    /** Return the ten persisted entitlement flags, indexed 0..9. */
    public boolean[] getPowerSlots(int user_id)
    {
        boolean[] slots = new boolean[10];
        String response = getResponse(weburl + "?req=getpowerslots&id=" + user_id);
        if (response == null || response.trim().length() == 0)
            return slots;
        StringTokenizer tokens = new StringTokenizer(response, ";");
        while (tokens.hasMoreTokens()) {
            try {
                int slot = Integer.parseInt(tokens.nextToken().trim());
                if (slot >= 1 && slot <= 10) slots[slot - 1] = true;
            } catch (NumberFormatException ignored) {
                System.out.println("[Users.getPowerSlots] malformed response: " + response);
                break;
            }
        }
        return slots;
    }

    /** Persist a main-weapon expansion for one of the four equipment sets. */
    public void unlockWeaponSlotExtension(int user_id, int set)
    {
        if (set < 0 || set > 3) {
            System.out.println("[Users.unlockWeaponSlotExtension] invalid set " + set);
            return;
        }
        getResponse(weburl + "?req=unlockweaponslot&id=" + user_id + "&set=" + set);
    }

    /** Return the four main-weapon expansion flags, indexed by set 0..3. */
    public boolean[] getWeaponSlotExtensions(int user_id)
    {
        boolean[] sets = new boolean[4];
        String response = getResponse(weburl + "?req=getweaponslots&id=" + user_id);
        if (response == null || response.trim().length() == 0)
            return sets;
        StringTokenizer tokens = new StringTokenizer(response, ";");
        while (tokens.hasMoreTokens()) {
            try {
                int set = Integer.parseInt(tokens.nextToken().trim());
                if (set >= 0 && set < 4) sets[set] = true;
            } catch (NumberFormatException ignored) {
                System.out.println("[Users.getWeaponSlotExtensions] malformed response: " + response);
                break;
            }
        }
        return sets;
    }
    
    public int [] getEquipList(int user_id)
    {
        int equips [] = new int [34];
        
        String web = weburl + "?req=equiplist&id=" + user_id;
        
        String response = getResponse(web);

        if(response == null)
            return null;
        StringTokenizer st = new StringTokenizer(response, ";");
        int i = 0;
        while(st.hasMoreTokens() && i < equips.length)
        {
            equips[i] = Integer.parseInt(st.nextToken());
            i++;
        }
        
        return equips;
    }
    
    /** v1.6.31: clan battle reward (WC only) + win/lose count. */
    public void addWc(int user_id, int wc, int won) {
        getResponse(weburl + "?req=addwc&id=" + user_id + "&wc=" + wc + "&won=" + won);
    }

    /** v1.6.36: id of an account by login name or call sign (-1 = none). */
    public int idByName(String who) {
        try {
            String r = getResponse(weburl + "?req=idbyname&who=" + java.net.URLEncoder.encode(who, "UTF-8"));
            return Integer.parseInt(r.trim());
        } catch (Exception e) {
            return -1;
        }
    }

    /** v1.6.36: Power User settings {colour, adorned call sign}; colour -1 = never set (client default). */
    public Object[] getPowerUserSettings(int user_id) {
        try {
            String r = getResponse(weburl + "?req=puget&id=" + user_id);
            int k = r.indexOf(';');
            return new Object[] { Integer.parseInt(r.substring(0, k).trim()), r.substring(k + 1).trim() };
        } catch (Exception e) {
            return new Object[] { -1, "" };
        }
    }

    public void setPowerUserSettings(int user_id, int color, String nick) {
        try {
            getResponse(weburl + "?req=puset&id=" + user_id + "&color=" + color + "&nick=" + java.net.URLEncoder.encode(nick, "UTF-8"));
        } catch (Exception ignored) { }
    }

    /** v1.6.36: add kills by headshot / special weapon / wolf (info window percentages). */
    public void addStatKills(int user_id, int hs, int sw, int wolf) {
        if (user_id <= 0 || (hs <= 0 && sw <= 0 && wolf <= 0)) return;
        getResponse(weburl + "?req=statkill&id=" + user_id + "&hs=" + hs + "&sw=" + sw + "&wolf=" + wolf);
    }

    /** v1.6.31: death without a kill (suicide / fall). */
    public void registerDeath(int dead_id) {
        getResponse(weburl + "?req=death&id=" + dead_id);
    }

    /** v1.6.33: kill for the killer only (victim is a Power User: no death count). */
    public void registerKillOnly(int killer_id) {
        getResponse(weburl + "?req=killonly&id=" + killer_id);
    }

    public void registerKill(int killer_id, int dead_id) {
        String web = weburl + "?req=kill&id=" + dead_id + "&value=" + killer_id;

        String response = getResponse(web);
    }
    
    public void addPoints(int user_id, int gold, int gp)
    {
        String web = weburl + "?req=addpoints&id=" + user_id + "&gold=" + gold + "&gp=" + gp;

        String response = getResponse(web);
    }

    /** v1.6.27: match reward; the PHP also stores the rank the new GP reaches (rank= level for that GP). */
    public void addMatchReward(int user_id, int gold, int gp, int newGpTotal)
    {
        addMatchReward(user_id, gold, gp, newGpTotal, -1);
    }

    /** won: 1 = win, 0 = lose, -1 = do not count. */
    public void addMatchReward(int user_id, int gold, int gp, int newGpTotal, int won)
    {
        String web = weburl + "?req=addpoints&id=" + user_id + "&gold=" + gold + "&gp=" + gp
                + "&level=" + Ranks.levelForGp(newGpTotal) + (won >= 0 ? "&won=" + won : "");

        String response = getResponse(web);
    }

    // ----------------------------------------------------------------------------
    // Character-slot persistence (the CHARSAVE / 0x1438 state). Per-user: each player
    // has their own slot->char assignments, stored in the char_slots table.
    // ----------------------------------------------------------------------------

    /** Save one character slot for a user. slot = 1-based index, charId = char item code (0 = empty). */
    public void setCharSlot(int user_id, int slot, int charId)
    {
        String web = weburl + "?req=setcharslot&id=" + user_id + "&slot=" + slot + "&char=" + charId;
        getResponse(web);
    }

    /** Remove a character slot (when client clears it). */
    public void removeCharSlot(int user_id, int slot)
    {
        String web = weburl + "?req=removecharslot&id=" + user_id + "&slot=" + slot;
        getResponse(web);
    }

    /** Get all saved character slots for a user as a map of slot -> charId. Empty map if none. */
    public HashMap<Integer, Integer> getCharSlots(int user_id)
    {
        HashMap<Integer, Integer> slots = new HashMap<Integer, Integer>();
        String web = weburl + "?req=getcharslots&id=" + user_id;
        String response = getResponse(web);
        if (response == null || response.length() == 0)
            return slots;
        // response = "slot;char|slot;char|..."  (pipe-separated rows, each 'slot;charId')
        StringTokenizer rows = new StringTokenizer(response, "|");
        while (rows.hasMoreTokens())
        {
            String row = rows.nextToken();
            StringTokenizer f = new StringTokenizer(row, ";");
            if (!f.hasMoreTokens()) continue;
            int slot = Integer.parseInt(f.nextToken().trim());
            int charId = f.hasMoreTokens() ? Integer.parseInt(f.nextToken().trim()) : 0;
            slots.put(slot, charId);
        }
        return slots;
    }

    /** Character IDs advertised by CharItemListAck, used for ownership checks. */
    public ArrayList<Integer> getCharacterListIds(int user_id)
    {
        ArrayList<Integer> ids = new ArrayList<Integer>();
        ArrayList<Item> items = getItems(user_id);
        for (int i = 0; i < items.size(); i++) {
            // v1.6.24: by code, like CharItemListAck (a character stored with type 0 was listed
            // but never counted as owned, so it could not stay installed).
            if (inventoryType(items.get(i).id) == 1 && !ids.contains(items.get(i).id))
                ids.add(items.get(i).id);
        }
        return ids;
    }

    /**
     * Resolve a one-based 0x143A selection slot through the CHARSAVE/CharInfo
     * table. logs8/logs18 prove that 0x143A=04,07 means char_slots 4 and 7;
     * treating those bytes as global inventory-list positions crossed the
     * factions and produced 0-HP characters.
     */
    public int getCharacterIdForSelectionSlot(int user_id, int selectionSlot)
    {
        if (selectionSlot < 1 || selectionSlot > 10)
            return 0;
        Integer charId = getCharSlots(user_id).get(selectionSlot);
        return charId == null ? 0 : charId;
    }

    /** Resolve the same byte as a one-based CharItemListAck inventory index. */
    public int getCharacterIdForListIndex(int user_id, int listIndex)
    {
        ArrayList<Integer> ids = getCharacterListIds(user_id);
        if (listIndex < 1 || listIndex > ids.size())
            return 0;
        return ids.get(listIndex - 1);
    }

    /** Active red/blue character item IDs selected by CS_IN_DEFAULTCHAR_REQ (0x143a). */
    public class CharacterLoadout {
        public final int redCharId;
        public final int blueCharId;

        public CharacterLoadout(int redCharId, int blueCharId) {
            this.redCharId = redCharId;
            this.blueCharId = blueCharId;
        }
    }

    /** Persist the two resolved character item IDs (red first, blue second). */
    public void setCharacterLoadout(int user_id, int redCharId, int blueCharId)
    {
        String web = weburl + "?req=setcharloadout&id=" + user_id
                   + "&red_char_id=" + redCharId + "&blue_char_id=" + blueCharId;
        getResponse(web);
    }

    /** Return selected red/blue character IDs, or 0/0 before a player makes a choice. */
    public CharacterLoadout getCharacterLoadout(int user_id)
    {
        String response = getResponse(weburl + "?req=getcharloadout&id=" + user_id);
        if (response == null || response.trim().length() == 0)
            return new CharacterLoadout(0, 0);
        try {
            StringTokenizer fields = new StringTokenizer(response, ";");
            int redCharId = fields.hasMoreTokens() ? Integer.parseInt(fields.nextToken().trim()) : 0;
            int blueCharId = fields.hasMoreTokens() ? Integer.parseInt(fields.nextToken().trim()) : 0;
            return new CharacterLoadout(redCharId, blueCharId);
        } catch (NumberFormatException e) {
            System.out.println("[Users.getCharacterLoadout] malformed response for user " + user_id + ": " + response);
            return new CharacterLoadout(0, 0);
        }
    }
}
