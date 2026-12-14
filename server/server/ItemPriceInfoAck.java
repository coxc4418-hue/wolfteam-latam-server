package wtserver.server;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Random;
import wtserver.client.ServerMsg;

/**
 * CS_IN_ITEMPRICE_INFO_ACK (0x143F) - the server's shop override table.
 *
 * Reversed from CShell.dll (handler 0x341b2840, applied per item by 0x341bc350):
 *   payload = [u32 version][u8 count] + count * entry
 *   entry   = [u16 itemCode][u8 onSale]  (+ price block only when onSale != 0)
 * onSale == 0 makes the client clear the item's "on sale" flag (+0x1c) and leaves every price
 * untouched, so the item simply disappears from the in-game shop. Owned items are not affected.
 * The client caches the table in IP_KSG.dat together with `version`.
 * At most 255 entries per packet (u8 count); larger lists are sent as several packets, which the
 * client merges (each packet re-reads IP_KSG.dat, adds its entries and rewrites it).
 */
public class ItemPriceInfoAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_IN_ITEMPRICE_INFO_ACK;
    public static final int MAX_ENTRIES = 255;
    private final int version;
    private final List<Integer> hiddenCodes;

    public ItemPriceInfoAck(int version, List<Integer> hiddenCodes)
    {
        this.version = version;
        this.hiddenCodes = hiddenCodes;
        buffer = ByteBuffer.allocate(8 + 6 + MAX_ENTRIES * 3 + 32);   // + room for 16-byte padding
    }

    public byte [] getData(short seqNum)
    {
        buffer.position(0);
        byte random = (byte) new Random().nextInt();
        addByte(random);
        addShort(msgId);
        addShort(seqNum);
        addShort((short) 0);
        byte checksum = 0;
        addByte(checksum);

        int n = Math.min(MAX_ENTRIES, hiddenCodes.size());
        addByte((byte) 0);              // RESULT byte (0 = ok), see ItemPriceVersionAck
        addInteger(version);
        addByte((byte) n);
        for (int i = 0; i < n; i++) {
            addShort((short) (int) hiddenCodes.get(i));
            addByte((byte) 0);
        }

        size = (short) buffer.position();
        if ((size - 8) % 16 > 0)
        {
            size -= (size - 8) % 16;
            size += 16;
        }
        short pSize = (short) ((size - 8) / 16);
        buffer.position(5);
        addShort(pSize);
        for (int i = 0; i < 7; i++)
        {
            checksum += buffer.get(i);
        }
        addByte(checksum);
        return buffer.array();
    }
}
