package com.shooterlab.hub.lobby;

import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;

/** Puts match players and bots into vanilla scoreboard teams so the client knows who is on which side. */
final class TeamBoard {
    private TeamBoard() {}

    static void set(MinecraftServer s, Entity e, int team) {
        try {
            Scoreboard sb = s.getScoreboard();
            String tn = team == 0 ? "shooter_red" : "shooter_blue";
            PlayerTeam t = sb.getPlayerTeam(tn);
            if (t == null) {
                t = sb.addPlayerTeam(tn);
                t.setColor(team == 0 ? ChatFormatting.RED : ChatFormatting.BLUE);
                t.setNameTagVisibility(Team.Visibility.NEVER);
                t.setAllowFriendlyFire(true);
            }
            sb.addPlayerToTeam(e.getScoreboardName(), t);
        } catch (Throwable ignored) {
        }
    }

    static void clear(MinecraftServer s, Entity e) {
        try {
            Scoreboard sb = s.getScoreboard();
            PlayerTeam t = sb.getPlayersTeam(e.getScoreboardName());
            if (t != null && t.getName().startsWith("shooter_")) sb.removePlayerFromTeam(e.getScoreboardName(), t);
        } catch (Throwable ignored) {
        }
    }
}
