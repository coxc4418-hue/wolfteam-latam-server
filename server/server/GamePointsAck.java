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
import wtserver.database.Users.UserInfo;

/**
 *
 * @author MSI
 */
public class GamePointsAck extends ServerMsg {
    private final short msgId = ServerMsg.CS_FD_GAMEPOINTS_ACK;

    public GamePointsAck()
    {
        size = 64;
        buffer = ByteBuffer.allocate(size);
    }
    
    public byte [] getData(short seqNum, Client c)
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
        
        Users users = new Users();
        // Do not mutate progression merely because the client requested the
        // result screen. The old fixed +3000 Gold/+2500 GP made repeated
        // requests mint currency and desynchronised rank. Real awards will be
        // committed once the completed-match payload/score fields are mapped.
        UserInfo userInfo = users.getUserInfo(c.getUserId());
        // v1.6.33: the reward is committed in Room.giveMatchRewards (before this screen) and kept on the Client.
        // v1.6.36: field order read by CShell 0x341fe636 (checked): [gold +0x258][+0x82c][GP +0x70][next rank GP +0x38]
        // [byte rank +0x838][int P.T bonus +0x10][byte +0xa54][int earned gold][int earned GP][int][byte][byte]
        // [int kills +0x840][int deaths +0x7ac]. Before, earned GP landed on "next rank GP" and a stray 0x18 byte
        // shifted everything: +0x10 got a huge number (P.T Bonus bar filled after every match) and the record's
        // kills/deaths were reset to 0. The values now come from the same record USERINFO sends.
        byte[] rec = wtserver.server.channel.UserInfoAck.record(c);
        addByte((byte) 0);
        addInteger(userInfo.gold);                 // total gold
        addInteger(0);                             // +0x82c (0, as in USERINFO)
        addInteger(userInfo.gp);                   // total GP
        addInteger(wtserver.database.Ranks.nextGp(userInfo.gp));   // GP of the next rank
        addByte((byte) (userInfo.level == wtserver.database.Ranks.GM ? 0 : userInfo.level));   // rank (+0x838; GM -> 0, see UserInfoAck)
        for (int i = 76; i < 80; i++) addByte(rec[i]);   // +0x10 P.T bonus, same as USERINFO
        addByte(rec[80]);                          // +0xa54
        // v1.6.37: these two are the item BONUS: the client shows "(total change - bonus) (+bonus)", so sending
        // the whole reward here made the result read "0(+375)" (checked in game).
        addInteger(c.lastBonusGold);               // GOLD (+n)
        addInteger(c.lastBonusGp);                 // EXP (+n)
        addInteger(c.lastBonusIcons);              // per-player +0x19c: BONUS icons (was a fixed 6 = G + GP)
        addByte((byte) 0);
        addByte((byte) 0);
        addInteger(userInfo.kill);                 // +0x840 kills (record)
        addInteger(userInfo.death);                // +0x7ac deaths (record)
        for(int i = buffer.position(); i < buffer.capacity(); i++)
        {
            addByte((byte)0);
        }
        return buffer.array();
    }
    

        
}
