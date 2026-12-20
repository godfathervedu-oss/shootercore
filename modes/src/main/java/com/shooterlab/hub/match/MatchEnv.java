package com.shooterlab.hub.match;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/**
 * Same light in every match on every device: fixed noon, clear sky, no day/night or weather change.
 * The world's own rules and time are put back when the last match ends (and when the world closes).
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public final class MatchEnv {
    public static final long MATCH_TIME = 6000L;
    private static final Set<String> owners = new HashSet<>();
    private static boolean savedDaylight, savedWeather;
    private static long savedTime;
    private static int keep;

    private MatchEnv() {}

    public static void begin(MinecraftServer s, String owner) {
        try {
            boolean first = owners.isEmpty();
            owners.add(owner);
            if (!first) return;
            ServerLevel lv = s.overworld();
            GameRules gr = s.getGameRules();
            savedDaylight = gr.getBoolean(GameRules.RULE_DAYLIGHT);
            savedWeather = gr.getBoolean(GameRules.RULE_WEATHER_CYCLE);
            savedTime = lv.getDayTime();
            gr.getRule(GameRules.RULE_DAYLIGHT).set(false, s);
            gr.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, s);
            apply(lv);
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("match light setup failed", t);
        }
    }

    public static void end(MinecraftServer s, String owner) {
        try {
            if (!owners.remove(owner) || !owners.isEmpty()) return;
            GameRules gr = s.getGameRules();
            gr.getRule(GameRules.RULE_DAYLIGHT).set(savedDaylight, s);
            gr.getRule(GameRules.RULE_WEATHER_CYCLE).set(savedWeather, s);
            if (savedDaylight) s.overworld().setDayTime(savedTime);
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("match light restore failed", t);
        }
    }

    /** Called often; every 10 seconds it puts the time back to noon in case another mod moved it. */
    public static void keep(MinecraftServer s) {
        if (owners.isEmpty() || ++keep < 200) return;
        keep = 0;
        try {
            apply(s.overworld());
        } catch (Throwable ignored) {
        }
    }

    private static void apply(ServerLevel lv) {
        long t = lv.getDayTime();
        lv.setDayTime(t - Math.floorMod(t, 24000L) + MATCH_TIME);
        lv.setWeatherParameters(24000, 0, false, false);
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        for (String o : new HashSet<>(owners)) end(e.getServer(), o);
        owners.clear();
    }
}
