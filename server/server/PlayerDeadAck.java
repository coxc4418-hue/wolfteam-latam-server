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
public class PlayerDeadAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_FD_PLAYERDEAD_ACK;
    private byte killer;
    private byte victim;
    private byte slot;
    private short weapon;
    private boolean headshot;   // v1.6.36: [3] = first flag of the kill (CShell 0x342d74ef, esi+9) = headshot
    private short redScore, blueScore;

    public PlayerDeadAck(byte recv_buffer [])
    {
        size = 24;
        buffer = ByteBuffer.allocate(size);
        // v1.6.31: CS_FD_PLAYERDEAD_REQ (CShell 0x342d7534): [0] = KILLER slot, [1] = VICTIM slot, [2..5] flags,
        // [6..7] = weapon. Before, the killer was read from [1] (the victim) -> every death counted as a kill of
        // the dead player himself (kill == death for every account, "60/0" in the record).
        killer = recv_buffer[0];
        victim = recv_buffer[1];
        weapon = (short) ((recv_buffer[6] & 0xff) | ((recv_buffer[7] & 0xff) << 8));
        headshot = recv_buffer.length > 3 && recv_buffer[3] != 0;

        System.out.println("Killer " + killer + " Victim " + victim + " Weapon " + weapon);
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
        
        addByte((byte) 0);
        //addByte((byte) 2);
        //addByte((byte) 0);
        addShort((short) redScore); //Red Score
        //addByte((byte) 1);
        //addByte((byte) 0);
        addShort((short) blueScore); //Red Score
        // v1.6.40: [killer][victim] (CShell 0x342d9350 -> kill message 0xbb (killer, victim)). The killer was always
        // sent as 0, so every client credited the kill to whoever sat in slot 0 - often the OTHER team
        // ("yo mato y le sube kill al otro bando", "no salio el kill").
        addByte((byte) killer);
        addByte((byte) slot);//dead slot
        addByte((byte) 1);
        
        for(int i = buffer.position(); i < buffer.capacity(); i++)
        {
            addByte((byte)0);
        }
        return buffer.array();
    }
    
    public void setScore(short redScore, short blueScore)
    {
        this.redScore = redScore;
        this.blueScore = blueScore;
    }
    
    public void setSlot(byte slot)
    {
        this.slot = slot;
    }
        
    public byte getVictimSlot()
    {
        return victim;
    }

    public boolean isHeadshot()
    {
        return headshot;
    }

    public byte getKillerSlot()
    {
        return killer;
    }
}