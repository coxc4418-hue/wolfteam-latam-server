/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */

package wtserver.server;

import java.nio.ByteBuffer;
import java.util.Random;
import wtserver.client.ServerMsg;
import wtserver.database.Users;
import wtserver.database.Users.PurchaseResult;

/**
 *
 * @author MSI
 */
public class BuyItemAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_IN_BUYITEM_ACK;
    short itemId;
    int itemCode;
    byte days, purchaseCurrency;
    long price;
    String expiry = "20991231235959";
    boolean success = false;
    String error = "truncated";
    int balGold, balWc, balCash;
    PurchaseResult result;
    boolean giftBox = false;   // v1.6.48

    public BuyItemAck(byte recv_buffer [], int user_id)
    {
        size = 8;
        buffer = ByteBuffer.allocate(128);
        // The protocol transports a uint16 item code.  Keep its unsigned form
        // for persistence: casting first made every code >= 32768 (notably
        // characters) negative in MySQL.
        if (recv_buffer == null || recv_buffer.length < 10) {
            System.out.println("[BUY] rejected truncated request");
            return;
        }
        itemCode = (recv_buffer[0] & 0xff) + ((recv_buffer[1] & 0xff) * 0x100);
        itemId = (short) itemCode;
        days = (byte) (recv_buffer[2] & 0xff);
        // Logs prove this is the payment selector, not quantity:
        // AP products use 1, Gold products use 4. 2 is the protocol's WC bit.
        purchaseCurrency = (byte) (recv_buffer[5] & 0xff);
        // v1.6.27: the client also sends 4 from the WC Shop (verified 2026-10-10 buying EM-500 C there:
        // it was charged in gold). Items sold in the WC Shop (original + moved by the panel) pay in WC.
        if ((purchaseCurrency & 0xff) == 4 && wtserver.database.ShopStores.isWcShop(itemCode))
            purchaseCurrency = 2;
        // v1.6.28: the server decides the currency from the shop data (gold / cash / WC per item, with the
        // panel's changes). Verified 2026-10-11: after buying a CASH item the client sent 1 (cash) for the
        // gold DE-50 and the player paid 1200 CASH instead of 1200 gold.
        int realCurrency = wtserver.database.ShopStores.currencyOf(itemCode);
        if (realCurrency != 0 && realCurrency != (purchaseCurrency & 0xff)) {
            System.out.println("[BUY] item=" + itemCode + " moneda del cliente " + (purchaseCurrency & 0xff)
                    + " -> " + realCurrency + " (la de la tienda)");
            purchaseCurrency = (byte) realCurrency;
        }
        // Price is u32 LE. The old signed short turned 49,000/500,000 into
        // negative values and made any reliable debit impossible.
        price = ((long) recv_buffer[6] & 0xffL)
                | (((long) recv_buffer[7] & 0xffL) << 8)
                | (((long) recv_buffer[8] & 0xffL) << 16)
                | (((long) recv_buffer[9] & 0xffL) << 24);
        // v1.6.19: only 30000-30999 are characters (type=1). Character parts 31xxx-33xxx are
        // EX items and belong to the item list (before, they landed in the character list).
        int itemType = Users.inventoryType(itemCode);
        Users users = new Users();
        // v1.6.19: a shop package (setitemdata.dat) is opened here: one charge, every item inside
        // goes to the inventory. Before, the closed package stayed in the inventory as one item.
        // v1.6.23: nothing is sold for free from the game shop (an item shown without a price, or a
        // modified client, would otherwise get it at 0). Gifts and package contents do not pass here.
        if (wtserver.ServerConfig.BROKEN_ITEMS.contains(itemCode)) {
            System.out.println("[BUY] rejected item=" + itemCode + " (el cliente no tiene sus datos)");
            result = users.new PurchaseResult(false, "", 0, 0, 0, "not-found");
        } else if (price <= 0) {
            System.out.println("[BUY] rejected item=" + itemCode + " price=0 (no se vende gratis)");
            result = users.new PurchaseResult(false, "", 0, 0, 0, "insufficient-funds");
        } else {
        // v1.6.42: a weapon bought again after the old one expired came back with the old upgrades ("compre armas
        // por 1 dia y todas me salieron mejoradas"): the upgrades of an item the player no longer has are cleared.
        boolean owned = false;
        try { for (Users.Item it : users.getItems(user_id)) if (it.id == itemCode) { owned = true; break; } }
        catch (Exception ignored) { owned = true; }
        if (!owned && UpgradeStore.mask(user_id, itemCode) != 0) UpgradeStore.clear(user_id, itemCode);
        // v1.6.48: packages and boxes go to the gift box (REGALOS): the buy ack carries "package" = 1 so the
        // client shows its "sent to the gift box" message and does not add anything to the inventory list.
        giftBox = SetItemTable.isPackage(itemCode) || (itemCode >= 17001 && itemCode <= 17019);
        users.toGift = giftBox;
        result = SetItemTable.isPackage(itemCode)
                ? users.purchasePackage(user_id, itemCode, SetItemTable.contents(itemCode),
                        days & 0xff, purchaseCurrency & 0xff, price)
                : users.purchase(user_id, itemCode, itemType,
                        days & 0xff, purchaseCurrency & 0xff, price);
        }
        success = result.success;
        error = result.error;
        if (success) {
            balGold = result.gold;
            balWc = result.wc;
            balCash = result.cash;
        } else {
            try {
                Users.UserInfo ui = users.getUserInfo(user_id);
                if (ui != null) {
                    balGold = ui.gold;
                    balWc = ui.wc;
                    balCash = ui.cash;
                }
            } catch (Exception ignored) {
            }
        }
        if (success) {
            expiry = result.expiry;
            if (giftBox)
                result.items.clear();   // one ack for the package itself
            else if (!result.items.isEmpty())
                selectItem(0);          // package: one ack per item given, starting with the first
            if (isPowerSlotVoucher(itemCode) || isWeaponSlotVoucher(itemCode))
                users.syncSlotVoucherRows(user_id);
            System.out.println("[BUY] committed item=" + itemCode + " days=" + (days & 0xff)
                    + " currency=" + currencyName(purchaseCurrency & 0xff)
                    + " price=" + price + " balances=" + result.gold + "/" + result.wc + "/" + result.cash);
        } else {
            System.out.println("[BUY] rejected item=" + itemCode + " currency="
                    + (purchaseCurrency & 0xff) + " price=" + price + " reason=" + result.error);
        }
    }

    /** Number of acks to send: 1, or one per item for an opened package (v1.6.20). */
    public int ackCount()
    {
        return (success && result != null && !result.items.isEmpty()) ? result.items.size() : 1;
    }

    /**
     * v1.6.20: point the ack at item i of an opened package. The client's buy-ack parser
     * (CShell 0x3418ebd0) adds exactly one item per 0x1405, so a package is answered with one
     * 0x1405 per item: the shop then lists the real items instead of the closed package.
     */
    public void selectItem(int i)
    {
        int[] it = result.items.get(i);
        itemCode = it[0];
        itemId = (short) itemCode;
        days = (byte) it[1];
        expiry = result.itemExpiry.get(i);
    }

    public byte [] getData(short seqNum, byte status)
    {
        buffer.position(0);
        byte random = (byte) new Random().nextInt();
        addByte(random);
        addShort(msgId);
        addShort(seqNum);
        addShort((short)0);
        byte checksum = 0;
        addByte(checksum);
        
        addByte((byte) status);
        addByte((byte) 0xFA);
        addByte((byte) 0);
        // v1.6.20: the client (CShell 0x3418ebd0) copies these three u32 into the player's
        // balances right away: WC -> +0xa98, Gold -> +0x258, AP -> +0x794 (same fields as
        // GETGOLDCASH). They were fixed filler bytes, so after every purchase the shop showed
        // WC 170 / Gold 46865 / AP 0 until reconnecting ("compra con bug visual").
        addInteger(balWc);
        addInteger(balGold);
        addInteger(balCash);

        addInteger(2000000000 + itemCode);           // unique ID
        addShort(itemId);                             // item code
        addByte((byte) 0x0E);
        addAsciiString(sanitizeExpiry(expiry));       // actual expiry from committed DB row
        addByte(days);                                // days
        addByte((byte) 0);
        addByte((byte) 0);
        addByte((byte) (giftBox ? 1 : 2));            // v1.6.48: 1 = delivered to the gift box (CShell 0x3418eda1)
        addByte(purchaseCurrency);                    // purchase/payment selector echoed by client
        addByte((byte) 0);
        addByte((byte) 0);
        addByte((byte) 0);
        addByte((byte) 0);
        addByte((byte) 0);
        
        size = (short) buffer.position();
        if((size - 8) % 16 > 0)
        {
            size -= (size - 8) % 16;
            size += 16;
        }
        short pSize = (short) ((size - 8) / 16);
        buffer.position(5);
        addShort(pSize);
        for(int i = 0; i < 7; i++)
        {
            checksum += buffer.get(i);
        }
        addByte(checksum);
        return buffer.array();
    }
    
    /**
     * v1.6.16: RESULT byte for 0x1405. CShell's error switch (0x340f86c0) shows string 4000+code;
     * codes 1-5/21/23/28/34 show the message AND close the game ("Access authority denied ... S01"),
     * the shop codes 51-56/76 only show an OK box. Sending 1 on a failed purchase kicked the player.
     */
    public byte getErrorCode()
    {
        if (success) return 0;
        String e = error == null ? "" : error;
        if (e.equals("insufficient-funds"))
            return (byte) (((purchaseCurrency & 0xff) == 1) ? 53 : ((purchaseCurrency & 0xff) == 2 ? 54 : 52));   // 4053 AP / 4054 WC / 4052 Gold
        if (e.equals("already-owned"))
            return (byte) 76;                                             // 4076 already own the permanent item
        return (byte) 51;                                                 // 4051 Item does not exist
    }

    public long getPrice()
    {
        return price;
    }

    public boolean isSuccess()
    {
        return success;
    }

    private static String sanitizeExpiry(String value)
    {
        if (value != null && value.matches("[0-9]{14}")) return value;
        return "20991231235959";
    }

    private static String currencyName(int code)
    {
        if (code == 1) return "AP";
        if (code == 2) return "WC";
        if (code == 4) return "GOLD";
        return "UNKNOWN(" + code + ")";
    }

    private static boolean isPowerSlotVoucher(int code)
    {
        return code >= 10050 && code <= 10059;
    }

    private static boolean isWeaponSlotVoucher(int code)
    {
        return code >= 10061 && code <= 10064;
    }
}
