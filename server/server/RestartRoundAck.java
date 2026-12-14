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
public class RestartRoundAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_FD_RESTARTROUND_ACK;
    
    // v1.6.44: client parser (CShell 0x342d8dd0, after the leading result byte): [u8 round][u16 time+5]
    // [u8 count] count x [u8 absolute slot][u8 team]; a listed player whose team differs is MOVED to that team.
    // The old fixed bytes (round 2, 120 s, slot0->team1, slot1->team2) swapped players' teams every round and
    // gave the clients a 2:00 clock whatever the room time.
    private final byte round;
    private final short time;
    private final int[][] teams;

    public RestartRoundAck(byte round, short time, int[][] teams)
    {
        this.round = round;
        this.time = time;
        this.teams = teams;
        size = 8;
        buffer = ByteBuffer.allocate(64 + teams.length * 2);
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

        addByte((byte)0);
        addByte(round);
        addShort((short) (time + 5));
        addByte((byte) teams.length);
        for (int[] t : teams) {
            addByte((byte) t[0]);
            addByte((byte) t[1]);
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
