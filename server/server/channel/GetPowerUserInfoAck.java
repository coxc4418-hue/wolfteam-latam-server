/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */

package wtserver.server.channel;

import java.nio.ByteBuffer;
import java.util.Random;
import wtserver.client.ServerMsg;

/**
 *
 * @author MSI
 */
public class GetPowerUserInfoAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_CH_GETPOWERUSERINFO_ACK;
    
    private int days = 0;   // v1.6.32: days left of an active Power User Ticket (10027); 0 = not a power user
    // v1.6.36: saved settings of the Power User page + the feature flags (+0x890: the client checks bits 2, 8, 0x10
    // one by one and "== 0x1f" for the full set: chat colour, adorned call sign, auto bag search, discounts...)
    private int color = -1;
    private String nick = "";
    public static final int DEFAULT_COLOR = 0xffd9c5b8;
    public static final int FLAGS = 0x1f;

    public GetPowerUserInfoAck(int userId)
    {
        size = 24;
        buffer = ByteBuffer.allocate(size);
        try {
            String now = new java.text.SimpleDateFormat("yyyyMMddHHmmss").format(new java.util.Date());
            for (wtserver.database.Users.Item it : new wtserver.database.Users().getItems(userId)) {
                if (it.id != 10027 || it.expiry == null) continue;
                String ex = it.expiry.trim();
                if (ex.equals("permanent")) { days = 999; break; }
                if (ex.length() == 14 && ex.compareTo(now) > 0) {
                    long ms = new java.text.SimpleDateFormat("yyyyMMddHHmmss").parse(ex).getTime() - System.currentTimeMillis();
                    days = (int) Math.max(1, (ms + 86399999L) / 86400000L);
                }
            }
        } catch (Exception e) { days = 0; }
        if (days > 0) {
            Object[] pu = new wtserver.database.Users().getPowerUserSettings(userId);
            color = (Integer) pu[0];
            nick = (String) pu[1];
            if (nick.length() > 24) nick = nick.substring(0, 24);
        }
    }

    public boolean isPowerUser() { return days > 0; }

    public String chatAdorn() { return days > 0 ? nick : ""; }

    /** colour for this player's chat lines */
    public int chatColor() { return days > 0 && color != -1 ? color : DEFAULT_COLOR; }
    
    public byte [] getData(short seqNum)
    {
        buffer.position(0);
        byte random = (byte) new Random().nextInt();
        addByte(random);
        addShort(msgId);
        addShort(seqNum);
        short pSize = (short) ((size - 8) / 16);
        addShort(pSize);
        byte checksum = 0;
        for(int i = 0; i < 7; i++)
        {
            checksum += buffer.get(i);
        }
        addByte(checksum);
        // All working server snapshots and successful captures use a reserved,
        // zero-filled 0x1327 body.  Treating the first ten bytes as entitlement
        // flags was an unverified layout guess; the client rejected that body
        // and closed the channel with S01. Slot ownership stays in the
        // power_slots table until the actual account-state field is verified.
        // v1.6.32: layout from the CShell parser 0x3408ae40: [result][int power user (bool) -> +0xa64]
        // [int days -> +0xa58][int -> +0x284][byte len + UTF-16 text -> +0xa6c][int -> +0x890] = 1+4+4+4+1+4 = 18 B
        // -> 2 blocks. A non power user keeps the old all-zero body (1 block).
        if (days > 0) {
            int body = 1 + 4 + 4 + 4 + 1 + nick.length() * 2 + 4;
            size = (short) (8 + ((body + 15) / 16) * 16);
            buffer = ByteBuffer.allocate(size);
            buffer.position(0);
            addByte(random);
            addShort(msgId);
            addShort(seqNum);
            addShort((short) ((size - 8) / 16));
            byte ck = 0;
            for (int i = 0; i < 7; i++) ck += buffer.get(i);
            addByte(ck);
            addByte((byte) 0);        // result
            addInteger(1);            // power user
            addInteger(days);
            addInteger(chatColor());  // -> +0x284 (colour shown on the Power User page and used for chat)
            addByte((byte) (nick.length() * 2));
            addUnicodeString(nick);   // -> +0xa6c adorned call sign
            addInteger(FLAGS);        // -> +0x890
            while (buffer.position() < buffer.capacity()) addByte((byte) 0);
            System.out.println("[POWERUSER] activo, " + days + " dias, color " + Integer.toHexString(chatColor()) + " nick '" + nick + "'");
            return buffer.array();
        }
        while (buffer.position() < buffer.capacity()) addByte((byte) 0);
        return buffer.array();
    }
}
