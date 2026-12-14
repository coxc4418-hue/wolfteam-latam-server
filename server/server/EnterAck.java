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
public class EnterAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_FD_ENTER_ACK;
    short roomNumber;
    public static byte ROOM_OK = 0, ROOM_FULL = 0x7D, WRONG_PASS = 0x7A, DOES_NOT_EXIST = 0x7E, ALMOST_OVER = (byte) 0x8B;
    
    public EnterAck(byte recv_buffer [])
    {
        size = 8;
        buffer = ByteBuffer.allocate(512);
        roomNumber = (short) ((recv_buffer[0] & 0xff) + (recv_buffer[1]*0x100));
        System.out.println("Joining " + roomNumber);
    }
    
    public byte [] getData(short seqNum, Client c, byte status)
    {
        buffer.position(0);
        byte random = (byte) new Random().nextInt();
        addByte(random);
        addShort(msgId);
        addShort(seqNum);
        addShort((short)0);
        byte checksum = 0;
        addByte(checksum);
        
        addByte((byte) status);
        addByte((byte) 0xB0);
        addByte((byte) 0xEC);
        addByte((byte) 0x8E);
        addByte((byte) 0x6);
        
        addShort((short) 0);
        addShort((short) c.getRoomSlot()); //room Number
        addShort((short) 0);
        addByte((byte) 0);
        addByte((byte) c.getRoomTeam()); //Team
        addByte((byte) c.getRoomTeamSlot()); //Slot
        //addShort((short) 2); //Team
        addShort(c.getSessionId());//addInteger(2096);
        addShort((short) 0);
        addByte((byte) c.getUserLevel()); //level
        addInteger(0);
        addInteger(0);
        
        String id = c.getLoginName();
        int n = id.length();
        addByte((byte) n);
        addAsciiString(id);
        String shown = c.getDisplayName();   // v1.6.36: call sign (was the login name)
        addByte((byte) (shown.length() * 2));
        addUnicodeString(shown);
        // v1.6.55: record tail aligned to FUN_3418b9b0 (0x1607 parser): 3rd string len, skillCount, list1Count,
        // list2Count, u16, 3 status bytes, CONN BLOCK, trailerCount. The old tail (addShort(0)+addInteger(4)+regions)
        // made the parser read list1Count=4 and land the endpoint on garbage -> the host (AddPeer flag 1 via
        // Conexion_P2P patch) pinged a bogus address and never reached the joiner's relay port.
        addByte((byte) 0);   // 3rd string len 0
        addByte((byte) 0);   // skillCount
        addByte((byte) 0);   // list1Count
        addByte((byte) 0);   // list2Count
        addShort((short) 0); // u16 -> +0x3c
        addByte((byte) 0);   // -> +0xdc
        addByte((byte) 0);   // -> +0x32
        addByte((byte) 0);   // -> +0x4d
        {
            int[] cb = (wtserver.GameServer.INSTANCE != null)
                     ? wtserver.GameServer.INSTANCE.peerConnBlock(c)
                     : new int[]{ c.getIp(), c.getUdpPort(), c.getUdpIp(), c.getUdpPort() };
            addInteger(cb[0]); addShort(htons((short) cb[1]));
            addInteger(cb[2]); addShort(htons((short) cb[3]));
        }
        addByte((byte) 0);   // trailerCount
        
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
    
    public short getRoomNumber()
    {
        return roomNumber;
    }
}
