package com.shooterlab.hub;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * Offline test flow: after a map world opens from the hub, this drives the match system by itself
 * (lobby on, join, start, bots) so everything can be tested on one device with no friends and no server.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public final class OfflineTest {
    public enum Kind { NONE, QUICK, PRIVATE, LOADOUT, BR }

    /** mode picked on the MULTIPLAYER screen (tdm, ffa, hardpoint) or null */
    public static String quickMode;
    /** bots on the player's team / enemy team chosen in the quick setup (-1 = default) */
    public static int botsAlly = -1, botsEnemy = -1;

    public static final int BOTS_PER_TEAM = 3;
    private static Kind kind = Kind.NONE;
    private static int tick;

    private OfflineTest() {}

    public static void arm(Kind k) {
        kind = k;
        tick = 0;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || kind == Kind.NONE) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        tick++;
        if (kind == Kind.LOADOUT) {
            if (tick >= 30) {
                kind = Kind.NONE;
                if (!openLoadout(null)) say("Loadout screen not available in this pack.");
            }
            return;
        }
        if (kind == Kind.BR) {
            if (tick >= 60) {
                kind = Kind.NONE;
                com.shooterlab.hub.br.BrQuickStart.request();
                say("Battle Royale map loaded. The match starts in a few seconds.");
            }
            return;
        }
        MinecraftServer srv = mc.getSingleplayerServer();
        if (srv == null) {
            kind = Kind.NONE;
            return;
        }
        if (tick == 40) {
            if (kind == Kind.QUICK && quickMode != null && botsAlly >= 0) run(srv, "match on", "match mode " + quickMode, "match bots " + botsAlly + " " + botsEnemy, "match join");
            else if (kind == Kind.QUICK && quickMode != null) run(srv, "match on", "match mode " + quickMode, "match join");
            else run(srv, "match on", "match join");
        }
        if (kind == Kind.QUICK && tick == 80) run(srv, "match start");
        if (tick == 150) {
            if (kind == Kind.PRIVATE) say("Lobby is ON and you joined. Pause menu > MATCH to start. SPAWN BOTS adds bots.");
            else say("Test match started with bots. Pause menu has LOADOUT, SPAWN BOTS, MATCH, RESET MAP.");
            kind = Kind.NONE;
            quickMode = null;
            botsAlly = -1;
            botsEnemy = -1;
        }
    }

    private static void say(String s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("[Shooter] " + s), false);
    }

    private static void run(MinecraftServer srv, String... cmds) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        UUID id = mc.player.getUUID();
        srv.execute(() -> {
            ServerPlayer sp = srv.getPlayerList().getPlayer(id);
            if (sp == null) return;
            CommandSourceStack src = sp.createCommandSourceStack().withPermission(4);
            for (String c : cmds) {
                try {
                    srv.getCommands().performPrefixedCommand(src, c);
                } catch (Throwable t) {
                    ShooterHub.LOGGER.warn("offline test command failed: {}", c, t);
                }
            }
        });
    }

    /** n bots for each team, next to the player (works in single player / LAN host). */
    public static void spawnBots(int perTeam) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer srv = mc.getSingleplayerServer();
        if (srv == null) {
            say("Bots can only be spawned in a world you host.");
            return;
        }
        String[] cmds = new String[perTeam * 2];
        for (int i = 0; i < perTeam; i++) {
            cmds[i * 2] = "taczcsbot spawn red";
            cmds[i * 2 + 1] = "taczcsbot spawn blue";
        }
        run(srv, cmds);
    }

    /** Opens the Modern Loadout / gunsmith screen (needs to be inside a world so the server data is there). */
    public static boolean openLoadout(Screen parent) {
        try {
            Class<?> c = Class.forName("dev.l41nx.mwloadout.client.gui.CustomizationsScreen");
            Object o = c.getConstructor(Screen.class).newInstance(parent);
            Minecraft.getInstance().setScreen((Screen) o);
            return true;
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("could not open loadout screen", t);
            return false;
        }
    }

    /** Hub button: inside a world open it at once, otherwise open a map and show it as soon as you spawn. */
    public static void loadoutFromHub(Screen from) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && openLoadout(from)) return;
        com.shooterlab.hub.maps.MapFlow.training(from, Kind.LOADOUT);
    }
}
