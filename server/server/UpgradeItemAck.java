package wtserver.server;

import java.nio.ByteBuffer;
import java.util.Random;
import wtserver.client.ServerMsg;

/**
 * v1.6.20: answers to the weapon upgrade dialog.
 *  0x140D CS_IN_UPGRADEITEM_ACK   (CShell 0x3415f8ad): [status][u32 gold][u32 AP][u32 unique][u8 slot]
 *  0x140F CS_IN_DOWNGRADEITEM_ACK (CShell 0x342167ae): [status][u32 unique][u8 slot]
 * Before, 0x140C got an all-zero ack: the client set Gold and AP to 0 on screen and found no item.
 */
public class UpgradeItemAck extends ServerMsg {
    private final short msgId;
    private final byte[] body;

    private UpgradeItemAck(short msgId, byte[] body) {
        this.msgId = msgId;
        this.body = body;
        size = 8;
        buffer = ByteBuffer.allocate(64);
    }

    public static UpgradeItemAck upgrade(int gold, int ap, int unique, int slot) {
        ByteBuffer b = ByteBuffer.allocate(13).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.putInt(gold).putInt(ap).putInt(unique).put((byte) slot);
        return new UpgradeItemAck((short) 0x140D, b.array());
    }

    public static UpgradeItemAck downgrade(int unique, int slot) {
        ByteBuffer b = ByteBuffer.allocate(5).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.putInt(unique).put((byte) slot);
        return new UpgradeItemAck((short) 0x140F, b.array());
    }

    /** v1.6.46: 0x1421 CS_IN_USEFULLUPITEM_ACK (CShell 0x342b10b0): [status][u32 weapon unique][u8 n][n ascii
     *  expiry][u16 weapon days/0xFFFF][u32 kit unique][u16 kits left]. The client then installs the 4 parts of
     *  the weapon (its table +0x486) and removes the kit when 0 are left. */
    public static UpgradeItemAck fullUp(int weaponUnique, String expiry, int weaponField, int kitUnique, int kitsLeft) {
        byte[] e = expiry.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        ByteBuffer b = ByteBuffer.allocate(4 + 1 + e.length + 2 + 4 + 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.putInt(weaponUnique).put((byte) e.length).put(e).putShort((short) weaponField).putInt(kitUnique).putShort((short) kitsLeft);
        return new UpgradeItemAck((short) 0x1421, b.array());
    }

    public byte[] getData(short seqNum) {
        buffer.position(0);
        addByte((byte) new Random().nextInt());
        addShort(msgId);
        addShort(seqNum);
        addShort((short) 0);
        addByte((byte) 0);
        addByte((byte) 0);                       // status OK
        for (byte x : body) addByte(x);
        size = (short) buffer.position();
        if ((size - 8) % 16 > 0) {
            size -= (size - 8) % 16;
            size += 16;
        }
        buffer.position(5);
        addShort((short) ((size - 8) / 16));
        byte checksum = 0;
        for (int i = 0; i < 7; i++) checksum += buffer.get(i);
        addByte(checksum);
        return buffer.array();
    }
}
