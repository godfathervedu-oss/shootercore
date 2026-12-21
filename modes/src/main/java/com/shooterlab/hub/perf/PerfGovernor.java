package com.shooterlab.hub.perf;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.border.BorderClient;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Adaptive render distance for phones: when FPS drops the real chunk distance is lowered step by step (the baked far
 * terrain keeps the horizon), when FPS is high again it climbs back up to the value the player chose.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public final class PerfGovernor {
    private static boolean enabled = true;
    private static int userMax = -1, minRd = 6, lowFps = 26, highFps = 48;
    private static int tick, cooldown;
    private static int minFpsWindow = 999;

    private PerfGovernor() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || mc.level == null || mc.player == null || BorderClient.mapName().isEmpty()) return;
        tick++;
        if (tick % 10 == 0) minFpsWindow = Math.min(minFpsWindow, mc.getFps());
        if (tick % 100 != 0) return;
        if (cooldown > 0) {
            cooldown--;
            minFpsWindow = 999;
            return;
        }
        int rd = mc.options.renderDistance().get();
        if (userMax < 0) userMax = rd;
        int fps = minFpsWindow;
        minFpsWindow = 999;
        if (fps < lowFps && rd > minRd) {
            mc.options.renderDistance().set(rd - 1);
            cooldown = 1;
        } else if (fps > highFps && rd < userMax) {
            mc.options.renderDistance().set(rd + 1);
            cooldown = 2;
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        restore();
    }

    private static void restore() {
        Minecraft mc = Minecraft.getInstance();
        if (userMax > 0 && mc.options.renderDistance().get() != userMax) mc.options.renderDistance().set(userMax);
        userMax = -1;
    }

    @SubscribeEvent
    public static void onCommands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("hubperf")
                .then(Commands.literal("on").executes(c -> say(c.getSource(), "adaptive render distance on", () -> enabled = true)))
                .then(Commands.literal("off").executes(c -> say(c.getSource(), "adaptive render distance off", () -> {
                    enabled = false;
                    restore();
                })))
                .then(Commands.literal("min").then(Commands.argument("chunks", IntegerArgumentType.integer(2, 16)).executes(c ->
                        say(c.getSource(), "minimum render distance set", () -> minRd = IntegerArgumentType.getInteger(c, "chunks")))))
                .then(Commands.literal("status").executes(c -> say(c.getSource(),
                        "governor " + (enabled ? "on" : "off") + ", chosen max " + userMax + ", now " + Minecraft.getInstance().options.renderDistance().get() + ", min " + minRd, () -> {}))));
    }

    private static int say(CommandSourceStack s, String m, Runnable r) {
        r.run();
        s.sendSuccess(() -> Component.literal(m), false);
        return 1;
    }
}
