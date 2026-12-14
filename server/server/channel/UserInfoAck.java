/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */

package wtserver.server.channel;

import wtserver.client.ServerMsg;
import java.nio.ByteBuffer;
import java.util.Random;
import wtserver.Client;
import wtserver.database.Users;
import wtserver.database.Users.UserInfo;

/**
 *
 * @author MSI
 */
public class UserInfoAck extends ServerMsg{
    private final short msgId = ServerMsg.CS_CH_USERINFO_ACK;
    String callSign;
    
    public UserInfoAck(String callSign)
    {
        size = 8;
        buffer = ByteBuffer.allocate(1024);
        this.callSign = callSign;
    }
    
    public byte [] getData(short seqNum, Client c)
    {
        buffer.position(0);
        byte random = (byte) new Random().nextInt();
        addByte(random);
        addShort(msgId);
        addShort(seqNum);
        addShort((short)0);
        byte checksum = 0;
        addByte(checksum);
        int n = callSign.length() * 2;
        addByte((byte) 0);
        addByte((byte) n);
        size += 2;
        size += n;
        addUnicodeString(callSign);
        //TODO
        byte unks[] = record(c);
        // v1.6.30: [85] = empty string, [86..89] = Pride (clan) id; if != 0 the CShell parser (0x3418cde8)
        // reads the clan block right after it: wstr name, wstr intro, int points, byte rank, wstr master,
        // short members, str, str, byte mark(<10), byte, byte, astr, byte n(list), byte(0 = no extra list).
        String[] pr = wtserver.server.PrideHandler.loginBlock(c);
        for(int i = 0; i < 86; i++)
            addByte(unks[i]);
        addInteger(pr == null ? 0 : Integer.parseInt(pr[0]));
        if (pr != null) {
            wstr(wtserver.server.PrideHandler.dec(pr[1]));
            wstr(wtserver.server.PrideHandler.dec(pr[3]));   // +0x53a = LIDER (CShell 0x34308a05 lo compara con tu apodo)
            addInteger(Integer.parseInt(pr[6]));
            addByte((byte) wtserver.server.PrideHandler.clientRank(Integer.parseInt(pr[11])));
            wstr(wtserver.server.PrideHandler.dec(pr[3]));
            addShort((short) Integer.parseInt(pr[4]));
            addByte((byte) 0);
            addByte((byte) 0);
            addByte((byte) 0);
            addByte((byte) 0);
            addByte((byte) 0);
            addByte((byte) 0);
            addByte((byte) 0);
            addByte((byte) 0);
        }
        for(int i = 90; i < unks.length; i++)
            addByte(unks[i]);
        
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

    private void wstr(String t) {
        if (t.length() > 16) t = t.substring(0, 16);
        addByte((byte) (t.length() * 2));
        addUnicodeString(t);
    }

    /** v1.6.33: the record block of USERINFO (also the tail of CS_FD_ENDGAME_ACK from byte 18 on). */
    public static byte[] record(Client c) {
        return record(c.getUserId(), c.getUserLevel());
    }

    /** v1.6.36: the record of ANY account (also offline: player info window, CS_CH_GETCHARSTDINFO). */
    public static byte[] record(int userId, byte fallbackLevel) {
        byte unks[] = {0x00, 0x00, 0x00, 0x00, 0x00, 0x00, (byte)0xF4, 0x4C, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, (byte)0xD0, 0x07, 0x00, 0x00, 0x00, 0x3D, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x03, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x05, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x05, 0x00, 0x00, 0x00, 0x05, 0x00, 0x00, 0x00, 0x05, 0x00, 0x00, 0x00, 0x13, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00};
        Users users = new Users();
        UserInfo info = users.getUserInfo(userId);
        int currentGold = info != null ? info.gold : 0;
        byte[] gold = ByteBuffer.allocate(4).putInt(currentGold).array();
        unks[6] = gold[3];
        unks[7] = gold[2];
        unks[8] = gold[1];
        unks[9] = gold[0];
        // v1.6.33: [0] -> +0x4c = rank (class.txt serial) used by the header emblem; it was 0 = General of the Army
        unks[0] = info != null ? (byte) info.level : fallbackLevel;
        unks[31] = info != null ? (byte) info.level : fallbackLevel;
        // v1.6.39: +0x838 is also the rank the client compares with each item's minimum rank in the shop
        // (CShell 0x34209ef5: item rank >= +0x838, lower serial = higher rank). GM is serial 62, below Recruit (61),
        // so a GM could not buy anything ("Your rank is too low... [Recruit]"). GM gets 0 (top rank) here; the GM
        // emblem comes from [0] (+0x4c) and is kept.
        if ((unks[31] & 0xff) == wtserver.database.Ranks.GM) unks[31] = 0;
        // v1.6.27: record fields mapped in game (CShell parser 0x3418cac0, checked with marker values):
        // [10] WC, [14] AP, [22] GP, [26] GP of the next rank, [32] ranking, [44]/[48] win/lose,
        // [56]/[60] kill/death. Before, GP/WC/AP showed 0 and K/D a fixed 5/1.
        if (info != null) {
            putInt(unks, 10, info.wc);
            putInt(unks, 14, info.cash);
            putInt(unks, 22, info.gp);
            putInt(unks, 26, wtserver.database.Ranks.nextGp(info.gp));
            putInt(unks, 32, 0);
            putInt(unks, 44, info.win);
            putInt(unks, 48, info.lose);
            putInt(unks, 56, info.kill);
            putInt(unks, 60, info.death);
            // v1.6.36: [64] +0x44 / [68] +0x68 / [72] +0x2b8 = kills by headshot / special weapon / wolf
            // (were a fixed 5): the info window shows them as % of the kills.
            putInt(unks, 64, info.hsKill);
            putInt(unks, 68, info.swKill);
            putInt(unks, 72, info.wolfKill);
        }
        return unks;
    }

    private static void putInt(byte[] b, int at, int v) {
        b[at] = (byte) v; b[at + 1] = (byte) (v >> 8); b[at + 2] = (byte) (v >> 16); b[at + 3] = (byte) (v >> 24);
    }
}
