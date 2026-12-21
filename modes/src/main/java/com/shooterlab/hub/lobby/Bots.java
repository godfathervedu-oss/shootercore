package com.shooterlab.hub.lobby;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** taczcsbot glue: spawn a bot through its own command, catch the entity, put it where we want it. */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
final class Bots {
    private static final List<Entity> captured = new ArrayList<>();
    private static boolean capturing, warned;

    private Bots() {}

    static boolean isBot(Entity e) {
        return e != null && e.getClass().getName().endsWith("taczcsbot.entity.BotEntity");
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (capturing && isBot(e.getEntity())) captured.add(e.getEntity());
    }

    private static void run(MinecraftServer s, ServerPlayer as, String cmd) {
        try {
            s.getCommands().performPrefixedCommand(as.createCommandSourceStack().withPermission(4).withSuppressedOutput(), cmd);
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                ShooterHub.LOGGER.warn("taczcsbot command failed (is the bot mod installed?): {}", cmd, t);
            }
        }
    }

    /** csbot decides who bots attack from the bot-team of each player. */
    static void setPlayerTeam(MinecraftServer s, ServerPlayer p, int team) {
        run(s, p, "taczcsbot team " + (team == 0 ? "red" : team == 1 ? "blue" : "neutral"));
    }

    static Entity spawn(MinecraftServer s, ServerPlayer exec, int team, double x, double y, double z, float yaw, boolean frozen) {
        captured.clear();
        capturing = true;
        try {
            run(s, exec, "taczcsbot spawn " + (team == 0 ? "red" : "blue"));
        } finally {
            capturing = false;
        }
        if (captured.isEmpty()) return null;
        Entity b = captured.get(0);
        captured.clear();
        b.moveTo(x, y, z, yaw, 0f);
        if (b instanceof Mob m) {
            m.getNavigation().stop();
            m.setNoAi(frozen);
        }
        return b;
    }

    static void freeze(MinecraftServer s, Collection<UUID> ids, boolean frozen) {
        for (UUID id : ids) {
            Entity e = s.overworld().getEntity(id);
            if (e instanceof Mob m) m.setNoAi(frozen);
        }
    }

    static void discardAll(MinecraftServer s, Collection<UUID> ids) {
        for (UUID id : new ArrayList<>(ids)) {
            Entity e = s.overworld().getEntity(id);
            if (e != null) {
                TeamBoard.clear(s, e);
                e.discard();
            }
        }
    }
}
