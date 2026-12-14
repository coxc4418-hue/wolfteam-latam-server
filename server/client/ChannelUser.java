/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package wtserver.client;

/**
 *
 * @author MSI
 */
public class ChannelUser {
    String id, name, pride = "";   // v1.6.41: pride = clan name (3rd string of the channel user list)
    byte level;
    public ChannelUser(String id, String name, byte level)
    {
        this.id = id;
        this.name = name;
        this.level = level;
    }
    public String getID()
    {
        return id;
    }
    public String getCallsign()
    {
        return name;
    }
    public ChannelUser(String id, String name, byte level, String pride)
    {
        this(id, name, level);
        this.pride = pride == null ? "" : pride;
    }
    public String getPride()
    {
        return pride;
    }
    public byte getLevel()
    {
        return level;
    }
}
