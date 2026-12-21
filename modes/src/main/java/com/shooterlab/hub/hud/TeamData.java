package com.shooterlab.hub.hud;

import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Client copy of "who is on which team" sent by the match. */
public final class TeamData {
    private static final Map<UUID, Integer> MAP = new HashMap<>();
    private static long last = -1000;

    private TeamData() {}

    public static void update(List<UUID> ids, List<Byte> teams) {
        Minecraft mc = Minecraft.getInstance();
        MAP.clear();
        for (int i = 0; i < ids.size(); i++) MAP.put(ids.get(i), (int) teams.get(i));
        last = mc.level == null ? 0 : mc.level.getGameTime();
    }

    public static void clear() {
        MAP.clear();
        last = -1000;
    }

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && !MAP.isEmpty() && mc.level.getGameTime() - last < 100;
    }

    public static Integer team(UUID id) {
        return MAP.get(id);
    }

    public static int myTeam() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return -1;
        Integer t = MAP.get(mc.player.getUUID());
        return t == null ? -1 : t;
    }

    /** true when the other one is an enemy (free for all: everybody else is) */
    public static boolean enemy(int theirTeam) {
        int my = myTeam();
        return my < 0 || theirTeam < 0 || my != theirTeam;
    }
}
