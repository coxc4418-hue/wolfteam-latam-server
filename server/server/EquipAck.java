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
import wtserver.database.Users;

/**
 * CS_IN_EQUIP_ACK (0x1414/0x1415) - handles the client's equip-change request.
 *
 * BUG FIXED (the "all guns 0 0 0 0" issue): the old version wrote equipment using NAMED fields
 * (setEquip("primary_wp1", ...)). The PHP equip handler does intval($_GET['field']), and
 * intval("primary_wp1") == 0 (PHP stops at the first non-digit), so EVERY equip write - primary,
 * secondary, knife, all 4 weapon sets - collapsed into equipment slot 0, each clobbering the last.
 * Only slot 0 ended up set; EquipListAck then read slots [0],[6],[12],[18] and found only [0]
 * non-zero -> the client showed all-but-one weapon as empty/0.
 *
 * THE FIX: write to NUMBERED slots that match exactly what EquipListAck READS back, so the round
 * trip is consistent. EquipListAck reads, per weapon set i (i=0..3, wp=i*6):
 *     equipList[wp]   = primary     equipList[wp+2] = secondary    equipList[wp+4] = knife
 *     equipList[wp+5] = grenade1    equipList[wp+3] = grenade2
 *   powerups (set 0 only): equipList[24..28]
 * So we write each piece to that same slot number (passed to setEquip as a numeric string, which
 * PHP intval()s correctly into the slot column).
 *
 * Also fixed the copy-paste bug where power4 and power5 both wrote "powerup1".
 *
 * The value stored is the UNIQUE id the client sent (which equals the inventory Unique we handed
 * out in ItemListAck); EquipListAck sends it back and the client matches it to the owned item.
 *
 * @author MSI
 */
public class EquipAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_IN_EQUIP_ACK;

    public EquipAck(byte recv_buffer [], int usr_id)
    {
        size = 8;
        buffer = ByteBuffer.allocate(32);
        if (recv_buffer == null || recv_buffer.length < 1) {
            System.out.println("Equip ignored: empty payload");
            return;
        }
        byte n = recv_buffer[0];
        Users users = new Users();
        for(int i = 0; i < n; i++)
        {
            int index = i * 89;
            if (1 + index + 88 >= recv_buffer.length) {
                System.out.println("Equip truncated at set " + i + " (payload=" + recv_buffer.length + "B)");
                break;
            }
            byte slot = recv_buffer[1 + index];
            // Wire block layout (Ghidra live-confirmed FUN_341ff350 == FUN_34188de0). The weapon
            // uniques are interleaved with single flag bytes and sent out of struct order. Entry =
            // [presetIdx:1] then the block; block starts at 2+index. Block-relative offsets:
            //   block+0  = KNIFE      (@2  + index)
            //   block+5  = EXTRA MAIN (@7  + index; the bought main-slot expansion)
            //   block+10 = PRIMARY    (@12 + index)
            //   block+15 = GRENADE 1  (@17 + index)
            //   block+19 = GRENADE 2  (@21 + index)
            //   block+23 = power slot 1 (@25 + index); slots 1..10 are ten
            //              consecutive dwords through block+59 (@61 + index)
            //   block+83 = SECONDARY  (@85 + index)  <- note: at the END, after the powerup region
            // The old code had the right byte positions but the wrong LABELS (knife<->primary<->
            // secondary were scrambled), which is what jammed knives into grenade slots on the
            // round trip. Labels corrected below.
            int knife     = readInt(recv_buffer, 2  + index);
            int extraMain = readInt(recv_buffer, 7  + index);
            int primary   = readInt(recv_buffer, 12 + index);
            int grenade1  = readInt(recv_buffer, 17 + index);
            int grenade2  = readInt(recv_buffer, 21 + index);
            int power1    = readInt(recv_buffer, 25 + index);
            int power2    = readInt(recv_buffer, 29 + index);
            int power3    = readInt(recv_buffer, 33 + index);
            int power4    = readInt(recv_buffer, 37 + index);
            int power5    = readInt(recv_buffer, 41 + index);
            int power6    = readInt(recv_buffer, 45 + index);
            int power7    = readInt(recv_buffer, 49 + index);
            int power8    = readInt(recv_buffer, 53 + index);
            int power9    = readInt(recv_buffer, 57 + index);
            int power10   = readInt(recv_buffer, 61 + index);
            int secondary = readInt(recv_buffer, 85 + index);
            System.out.println("Equip " + slot + " primary=" + primary + " extraMain=" + extraMain
                    + " secondary=" + secondary + " knife=" + knife + " grenade1=" + grenade1
                    + " grenade2=" + grenade2 + " pw=" + power1 + "," + power2 + ","
                    + power3 + "," + power4 + "," + power5 + "," + power6 + ","
                    + power7 + "," + power8 + "," + power9 + "," + power10);

            // 'slot' is the weapon-set index (0..3). Map each piece to the NUMBERED equipment slot
            // that EquipListAck reads for that set, so the round trip is consistent.
            int set = slot & 0xff;
            if (set < 0 || set > 3)
                continue;
            int wp = set * 6;                 // base slot for this weapon set

            users.setEquip(String.valueOf(wp),     primary,   usr_id); // slot wp   = primary
            // wp+1 was deliberately unused by the original five-item mapping.  It is the
            // second primary/main-weapon field at wire block+5, not a transient UI flag.
            // Persisting it is what makes a weapon placed in the purchased second main slot
            // survive a channel/server re-entry.
            users.setEquip(String.valueOf(wp + 1), extraMain, usr_id);
            users.setEquip(String.valueOf(wp + 2), secondary, usr_id); // slot wp+2 = secondary
            users.setEquip(String.valueOf(wp + 4), knife,     usr_id); // slot wp+4 = knife
            users.setEquip(String.valueOf(wp + 5), grenade1,  usr_id); // slot wp+5 = grenade1
            users.setEquip(String.valueOf(wp + 3), grenade2,  usr_id); // slot wp+3 = grenade2

            // Powerups belong to weapon set 0 only.  The client record has ten
            // adjacent dwords, so retain every installed power item in slots 24..33.
            if(set != 0)
                continue;
            users.setEquip("24", power1, usr_id);
            users.setEquip("25", power2, usr_id);
            users.setEquip("26", power3, usr_id);
            users.setEquip("27", power4, usr_id);
            users.setEquip("28", power5, usr_id);
            users.setEquip("29", power6, usr_id);
            users.setEquip("30", power7, usr_id);
            users.setEquip("31", power8, usr_id);
            users.setEquip("32", power9, usr_id);
            users.setEquip("33", power10, usr_id);
            PowerItemResolver.invalidate(usr_id);   // v1.6.20: next room shows the new power items
        }
    }

    /** Read a little-endian u32 from recv_buffer at offset off. */
    private static int readInt(byte[] b, int off)
    {
        return (b[off] & 0xff)
             + ((b[off + 1] & 0xff) * 0x100)
             + ((b[off + 2] & 0xff) * 0x10000)
             + ((b[off + 3] & 0xff) * 0x1000000);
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
