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
public class ChannelChatAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_CH_CHAT_ACK;
    String callsign, text;
    byte type = 0, extra = 0;   // v1.6.36: [0] chat type (0 all, 1 team...), [5]
    int color = 0xffd9c5b8;     // v1.6.36: sender's chat colour (Power User page; client default otherwise)
    
    String adorn = "";          // v1.6.36: Power User phrase shown with the call sign (second wstr)

    public ChannelChatAck(byte recv_buffer [], String callsign, int color, String adorn)
    {
        this(recv_buffer, callsign);
        this.color = color;
        this.adorn = adorn == null ? "" : adorn;
    }

    public ChannelChatAck(byte recv_buffer [], String callsign)
    {
        size = 512;
        buffer = ByteBuffer.allocate(size);
        this.callsign = callsign;
        this.text = "";
        if (recv_buffer.length > 6) {
            type = recv_buffer[0];
            extra = recv_buffer[5];
        }
        // UTF-16LE text: length byte at [6], chars from [7]. Read BOTH bytes of each char so
        // accents/ñ survive (was low byte only, sign-extended -> garbage).
        int b = recv_buffer.length > 6 ? (recv_buffer[6] & 0xff) : 0;
        StringBuilder sb = new StringBuilder();
        for(int i = 7; i + 1 < recv_buffer.length && i < 7 + b; i += 2)
        {
            sb.append((char) ((recv_buffer[i] & 0xff) | ((recv_buffer[i + 1] & 0xff) << 8)));
        }
        text = sb.toString();
        System.out.println("Chat " + text);
    }

    /** v1.6.27: a message from the server itself (e.g. "map not available"), shown like a chat line. */
    public ChannelChatAck(String callsign, String text, boolean system)
    {
        size = 512;
        buffer = ByteBuffer.allocate(size);
        this.callsign = callsign;
        this.text = text.length() > 120 ? text.substring(0, 120) : text;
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
        
        addByte((byte) 0);
        // v1.6.36: CShell 0x34207a51 reads [byte type][byte][int][wstr name][wstr][wstr text]; type and the int
        // (colour) were always 0, so team chat looked like normal chat and the Power User colour was lost.
        addByte(type);
        addByte(extra);
        addInteger(color);
        
        addByte((byte) (callsign.length() * 2));
        addUnicodeString(callsign);
        addByte((byte) (adorn.length() * 2));
        addUnicodeString(adorn);
        addByte((byte) (text.length() * 2));
        addUnicodeString(text);
        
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
    
    public byte getType()
    {
        return type;
    }

    public String getText()
    {
        return text;
    }
}
