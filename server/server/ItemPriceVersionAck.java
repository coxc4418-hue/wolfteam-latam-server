/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */

package wtserver.server;

import java.nio.ByteBuffer;
import java.util.Random;
import wtserver.client.ServerMsg;

/**
 *
 * @author MSI
 */
public class ItemPriceVersionAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_IN_ITEMPRICE_VERSION_ACK;
    public static final int VERSION_ANNOUNCED = 0x57540001;
    public static final int VERSION_CACHED = 0x57540002;

    /**
     * v1.6.13: shop table version derived from the hidden-item list. The client keeps the
     * version of the last 0x143F it received in IP_KSG.dat; when 0x1441 announces the SAME
     * version it loads the shop from that cache and never sends 0x143E (the original game's
     * normal login path). Empty list -> 0x57540002 (what clients already cached).
     * A different hidden list -> a different version -> the client asks once for the new table.
     */
    public static int versionFor(java.util.List<Integer> hidden)
    {
        if (hidden == null || hidden.isEmpty()) return VERSION_CACHED;
        int h = 17;
        for (Integer c : hidden) h = h * 31 + c;
        int low = (h ^ (h >>> 16)) & 0xFFFF;
        if (low == 0x0002) low = 0x0003;
        return 0x57540000 | low;
    }

    private int version = VERSION_CACHED;
    public ItemPriceVersionAck(int version)
    {
        this();
        this.version = version;
    }
    
    public ItemPriceVersionAck()
    {
        size = 24;
        buffer = ByteBuffer.allocate(size);
    }
    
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
        // payload[0..3] = shop price-table version (CShell 0x341b50e0 reads a u32 here and compares it
        // with the one cached in IP_KSG.dat). We always announce VERSION_ANNOUNCED but store
        // VERSION_CACHED through 0x143F, so they never match: the client asks for the table (0x143E)
        // on every login and picks up shop changes made in the admin panel.
        // v1.6.7: payload[0] is the generic RESULT byte (must be 0). v1.6.6 wrote the version
        // here, so the client read result=0x01 and showed "Access authority denied ... S01".
        // The original server also sent 00 + u32 version.
        // v1.6.9: back to the v1.6.6 bytes (01 00 54 57). With a leading 0 the client uploads its
        // item table (0x143E) and froze in the lobby (v1.6.7/v1.6.8); with these bytes it never
        // does and the lobby/rooms/matches worked in every v1.6.6 session.
        if ("legacy".equals(wtserver.ServerConfig.SHOP_PRICE_MODE)) {
            // v1.6.6 bytes: first byte 01 = RESULT error -> client shows "S01" (dismissable).
            addInteger(VERSION_ANNOUNCED);
        } else if ("original".equals(wtserver.ServerConfig.SHOP_PRICE_MODE)) {
            // v1.6.15: exact v1.1-v1.6.5 bytes (the versions they played with): RESULT 0, no S01.
            // The client then uploads 0x143E, which is left unanswered exactly like v1.6.5.
            byte[] orig = { 0x00, (byte) 0x81, 0x02, 0x00, 0x00, (byte) 0xDF, (byte) 0xB4, (byte) 0xD6, 0x00 };
            for (byte b : orig) addByte(b);
        } else {
            // RESULT 0 + u32 version (CShell 0x341b50e0 compares it with IP_KSG.dat).
            addByte((byte) 0);
            addInteger(version);
        }
        for(int i = buffer.position(); i < buffer.capacity(); i++)
        {
            addByte((byte) 0);
        }
        return buffer.array();
    }
}