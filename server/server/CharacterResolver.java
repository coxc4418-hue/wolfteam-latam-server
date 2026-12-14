package wtserver.server;

import wtserver.database.Users;

/** Resolves one authoritative character for a player/team. */
public final class CharacterResolver {
    private CharacterResolver() { }

    public static short resolve(int userId, byte team) {
        short fallback = CharacterFaction.defaultCharForTeam(team);
        try {
            Users users = new Users();
            Users.CharacterLoadout loadout = users.getCharacterLoadout(userId);
            boolean red = wtserver.ServerConfig.isRedTeam(team);
            int selectedCharId = red ? loadout.redCharId : loadout.blueCharId;
            if (selectedCharId <= 0)
                return fallback;

            // The active loadout stores an item ID, not an equipment-slot number.
            // Verify it is still owned before preview, roster and spawn use it.
            // (v1.6.39: the v1.6.37 "auto-pick an owned character for the side without a choice" was removed:
            // it gave players characters they had not chosen, with other HP - 240/250/400 instead of 200.)
            if (!users.getCharacterListIds(userId).contains(selectedCharId))
                return fallback;

            // A character model from the opposite faction is accepted by the
            // inventory UI but spawns with 0 HP. Never put such an ID into the
            // roster/spawn packets; use the team's basic model instead.
            boolean factionOk = red
                    ? CharacterFaction.isRedFaction(selectedCharId)
                    : CharacterFaction.isBlueFaction(selectedCharId);
            if (!factionOk) {
                System.out.println("[CHARSELECT] user=" + userId + " team=" + team
                        + " rejected cross/unknown faction char=" + selectedCharId
                        + "; fallback=" + fallback);
                return fallback;
            }

            // 0x143A is emitted by the client's red/blue character selector.
            // Its list positions include custom character IDs that are not in the
            // old hardcoded faction table. Rejecting such an owned, client-selected
            // entry is what silently changed 30071 (and similar skins) back to a
            // basic character. Trust the selected owned entry; only a missing slot
            // takes the safe basic-character fallback above.
            System.out.println("[CHARSELECT] user=" + userId + " team=" + team
                    + " selectedCharId=" + selectedCharId);
            return (short) selectedCharId;
        } catch (Exception e) {
            System.out.println("[CHARSELECT] user=" + userId + " team=" + team
                    + " resolver error: " + e + "; fallback=" + fallback);
            return fallback;
        }
    }
}
