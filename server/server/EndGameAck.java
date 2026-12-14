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
public class EndGameAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_FD_ENDGAME_ACK;

    private int gold = 0, gp = 0, nextGp = 0, f10 = 19;
    private byte[] record;

    /** v1.6.33 (checked in memory): after the result byte the client reads the SAME record as USERINFO from
     *  the gold on, minus WC/AP: [gold][+0x82c][GP][next GP][+0x36][rank +0x838]...[win][lose]..[kill][death]..
     *  = USERINFO record bytes [6..9] + [18..80). Zeros there reset GP, rank, kills... after every match. */
    private java.util.List<int[]> entries = new java.util.ArrayList<>();

    public EndGameAck(byte[] record)
    {
        this();
        this.record = record;
    }

    /** v1.6.37: {slot, gold, EXP, bonus gold, bonus EXP, bonus icons} of each player of the room */
    public EndGameAck(byte[] record, java.util.List<int[]> entries)
    {
        this(record);
        if (entries != null) this.entries = entries;
    }

    /** v1.6.33: the first int is the player's GOLD shown in the room header after the match (was a fixed 2000). */
    public EndGameAck(int gold)
    {
        this();
        this.gold = gold;
    }

    /** v1.6.33: [gold +0x258][GP +0x70][GP of next rank +0x38][+0x10 = 19 as in USERINFO]. Zeros reset the
     *  player's GP to 0 after every match, so the header emblem showed a wrong rank until restarting. */
    public EndGameAck(int gold, int gp, int nextGp)
    {
        this();
        this.gold = gold;
        this.gp = gp;
        this.nextGp = nextGp;
    }

    public EndGameAck()
    {
        size = 1024;
        buffer = ByteBuffer.allocate(size);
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
        if (record != null) {
            // v1.6.33: layout read by CShell 0x342da2f0 (checked): gold +0x258, +0x82c, GP +0x70, next GP +0x38,
            // byte rank +0x838, +0x10, +0x00, +0x6c, +0x40, bstr +0x7e4, bstr +0x14, int +0x7b0, int +0xa94, byte, count
            for (int i = 6; i < 10; i++) addByte(record[i]);      // gold
            for (int i = 18; i < 30; i++) addByte(record[i]);     // +0x82c, GP, next GP
            addByte(record[31]);                                  // rank (level)
            for (int i = 76; i < 80; i++) addByte(record[i]);     // +0x10 (19, same as USERINFO)
            addInteger(0); addInteger(0); addInteger(0);
            addByte((byte) 0); addByte((byte) 0);                 // two empty strings
            addInteger(0); addInteger(0);
            // v1.6.37: player entries (CShell loop 0x342da543): [byte slot][int gold +0x38][int EXP +0x44]
            // [int bonus gold +0x118][int bonus EXP +0x124][int BONUS icons +0x19c][byte +0x1aa][byte +0xd2].
            // With 0 entries the result table showed "0(+bonus)" for everybody.
            addByte((byte) 0);
            addByte((byte) entries.size());
            for (int[] e : entries) {
                addByte((byte) e[0]);
                addInteger(e[1]); addInteger(e[2]); addInteger(e[3]); addInteger(e[4]); addInteger(e[5]);
                addByte((byte) 0); addByte((byte) 0);
            }
        } else {
            addInteger(gold);
            addInteger(0);
            addInteger(0);
            addInteger(0);
        }
        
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