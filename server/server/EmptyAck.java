package wtserver.server;

import java.nio.ByteBuffer;
import java.util.Random;
import wtserver.client.ServerMsg;

/**
 * Generic "OK, nothing to report" reply: header + 16 zero bytes (RESULT=0, every count/length=0).
 * Used for client requests whose real ack layout is unknown but that the client waits on
 * (gift box 0x1A02/0x1A0C, 0x1700 name lookup). Zero counts parse as empty lists.
 */
public class EmptyAck extends ServerMsg {
    private final short msgId;

    public EmptyAck(int msgId) {
        this.msgId = (short) msgId;
        size = 24;
        buffer = ByteBuffer.allocate(size);
    }

    public byte [] getData(short seqNum) {
        buffer.position(0);
        addByte((byte) new Random().nextInt());
        addShort(msgId);
        addShort(seqNum);
        addShort((short) ((size - 8) / 16));
        byte checksum = 0;
        for (int i = 0; i < 7; i++) checksum += buffer.get(i);
        addByte(checksum);
        while (buffer.position() < buffer.capacity()) addByte((byte) 0);
        return buffer.array();
    }
}
