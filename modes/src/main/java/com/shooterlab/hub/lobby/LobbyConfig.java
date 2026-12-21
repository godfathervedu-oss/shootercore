package com.shooterlab.hub.lobby;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.shooterlab.hub.ShooterHub;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Global lobby settings: config/shooterhub-lobby.json (created on first start). A map can override per mode rules. */
public final class LobbyConfig {
    public static class ModeRules {
        public int maxPlayers, minPlayers, scoreLimit, timeLimit, respawn, hillSeconds;

        public ModeRules() {}

        public ModeRules(int max, int min, int score, int time, int resp, int hill) {
            maxPlayers = max; minPlayers = min; scoreLimit = score; timeLimit = time; respawn = resp; hillSeconds = hill;
        }

        public ModeRules copy() {
            return new ModeRules(maxPlayers, minPlayers, scoreLimit, timeLimit, respawn, hillSeconds);
        }

        /** Values above 0 in o replace ours (0 = not set). */
        public void overlay(ModeRules o) {
            if (o.maxPlayers > 0) maxPlayers = o.maxPlayers;
            if (o.minPlayers > 0) minPlayers = o.minPlayers;
            if (o.scoreLimit > 0) scoreLimit = o.scoreLimit;
            if (o.timeLimit > 0) timeLimit = o.timeLimit;
            if (o.respawn > 0) respawn = o.respawn;
            if (o.hillSeconds > 0) hillSeconds = o.hillSeconds;
        }
    }

    /** humans + bots in team modes (0 = no bots) */
    public int botTotal = 8;
    /** quick match: bots on the player's team / on the enemy team (-1 = use botTotal) */
    public int botsAlly = -1;
    public int botsEnemy = -1;
    public int warmup = 10;
    public int lobbyCountdown = 20;
    public int endScreen = 12;
    public boolean autoRotate = true;
    public boolean autoJoin = true;
    public List<String> rotation = new ArrayList<>(List.of("TDM", "HARDPOINT", "FFA"));
    public Map<String, ModeRules> modes = new LinkedHashMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static LobbyConfig inst;

    public static synchronized LobbyConfig get() {
        if (inst == null) inst = load();
        return inst;
    }

    public static synchronized void reload() {
        inst = null;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("shooterhub-lobby.json");
    }

    private static LobbyConfig load() {
        LobbyConfig c = null;
        Path f = file();
        try {
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f)) {
                    c = GSON.fromJson(r, LobbyConfig.class);
                }
            }
        } catch (Exception e) {
            ShooterHub.LOGGER.warn("lobby config unreadable, using defaults", e);
        }
        if (c == null) c = new LobbyConfig();
        if (c.modes == null) c.modes = new LinkedHashMap<>();
        if (c.rotation == null || c.rotation.isEmpty()) c.rotation = new ArrayList<>(List.of("TDM", "HARDPOINT", "FFA"));
        c.modes.putIfAbsent("TDM", new ModeRules(12, 2, 75, 600, 3, 0));
        c.modes.putIfAbsent("FFA", new ModeRules(12, 2, 30, 600, 3, 0));
        c.modes.putIfAbsent("SND", new ModeRules(12, 2, 6, 100, 1, 0));
        c.modes.putIfAbsent("HARDPOINT", new ModeRules(12, 2, 250, 600, 5, 60));
        try {
            Files.writeString(f, GSON.toJson(c));
        } catch (Exception e) {
            ShooterHub.LOGGER.warn("could not write lobby config", e);
        }
        return c;
    }
}
