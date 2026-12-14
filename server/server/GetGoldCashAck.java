/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */

package wtserver.server;

import java.nio.ByteBuffer;
import java.util.Random;
import wtserver.Client;
import wtserver.client.ServerMsg;

/**
 *
 * @author MSI
 */
public class GetGoldCashAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_IN_GETGOLDCASH_ACK;
    int gold, wc, cash, gp, level;

    /** v1.6.34: the client (CShell 0x341feba0) reads gold +0x258, WC +0xa98, cash +0x794, GP +0x70, int +0x82c,
     *  GP of the next rank +0x38 and the rank byte +0x838. Only gold/WC/cash were sent, so after opening the shop
     *  the header showed rank 0 (a high emblem) and a GP bar without limit (next rank GP = 0). */
    public GetGoldCashAck(int gold, int wc, int cash, int gp, int level)
    {
        size = 8;
        buffer = ByteBuffer.allocate(64);
        this.gold = gold;
        this.wc = wc;
        this.cash = cash;
        this.gp = gp;
        this.level = level;
    }
    
    public byte [] getData(short seqNum)
    {
        buffer.position(0);
        byte random = (byte) new Random().nextInt();
        addByte(random);
        addShort(msgId);
        addShort(seqNum);
        addShort((short)0);
        byte checksum = 0;
        addByte(checksum);
        
        addByte((byte) 0);
        addInteger(gold);
        addInteger(wc);
        addInteger(cash);
        addInteger(gp);
        addInteger(0);
        addInteger(wtserver.database.Ranks.nextGp(gp));
        addByte((byte) (level == wtserver.database.Ranks.GM ? 0 : level));   // v1.6.39: +0x838 shop rank (GM -> top)
        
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
}