package com.shooterlab.hub.lobby;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.shooterlab.hub.ShooterHub;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Per map setup: spawns, hills, lobby point, allowed modes, rule overrides. File: config/shooterhub-maps/(map id).json */
public final class MapRules {
    public static class Pt {
        public double x, y, z;
        public float yaw;

        public Pt() {}

        public Pt(double x, double y, double z, float yaw) {
            this.x = x; this.y = y; this.z = z; this.yaw = yaw;
        }
    }

    public static class Border {
        public double minX, minZ, maxX, maxZ;
        public double minY = -1e9, maxY = 1e9;

        public Border() {}

        public boolean outside(double x, double z) {
            return x < minX || x > maxX || z < minZ || z > maxZ;
        }

        public boolean outside(double x, double y, double z) {
            return outside(x, z) || y < minY || y > maxY;
        }
    }

    public static class Hill {
        public double x, y, z, r = 8;

        public Hill() {}
    }

    public String name;
    public List<String> modes = new ArrayList<>();
    public Pt lobby;
    /** fixed start spawns (like the real CoD map); later respawns use red/blue */
    public List<Pt> startRed = new ArrayList<>();
    public List<Pt> startBlue = new ArrayList<>();
    public Border border;
    public List<Pt> red = new ArrayList<>();
    public List<Pt> blue = new ArrayList<>();
    public List<Pt> ffa = new ArrayList<>();
    public List<Hill> hills = new ArrayList<>();
    /** Search and Destroy bomb sites (A, B); empty = taken from the hills */
    public List<Hill> sites = new ArrayList<>();
    public Map<String, LobbyConfig.ModeRules> rules = new LinkedHashMap<>();

    private transient String id = "map";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MapRules cur;
    private static String curId;

    public static synchronized MapRules forServer(MinecraftServer s) {
        String id = idOf(s);
        if (cur == null || !id.equals(curId)) {
            cur = load(id);
            curId = id;
        }
        return cur;
    }

    public static synchronized void forget() {
        cur = null;
        curId = null;
    }

    private static String idOf(MinecraftServer s) {
        String n = s.getWorldData().getLevelName();
        if (n.endsWith(" [MATCH]")) n = n.substring(0, n.length() - " [MATCH]".length());
        return n;
    }

    private static Path file(String id) {
        return FMLPaths.CONFIGDIR.get().resolve("shooterhub-maps").resolve(id.replaceAll("[^A-Za-z0-9._ -]", "_") + ".json");
    }

    private static MapRules load(String id) {
        MapRules m = null;
        try {
            Path f = file(id);
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f)) {
                    m = GSON.fromJson(r, MapRules.class);
                }
            } else {
                try (java.io.InputStream in = MapRules.class.getResourceAsStream("/shooterhub_maps/" + id.replaceAll("[^A-Za-z0-9._ -]", "_") + ".json")) {
                    if (in != null) m = GSON.fromJson(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8), MapRules.class);
                }
            }
        } catch (Exception e) {
            ShooterHub.LOGGER.warn("map rules unreadable for {}", id, e);
        }
        if (m == null) m = new MapRules();
        m.id = id;
        if (m.name == null || m.name.isEmpty()) m.name = id;
        if (m.modes == null) m.modes = new ArrayList<>();
        if (m.startRed == null) m.startRed = new ArrayList<>();
        if (m.startBlue == null) m.startBlue = new ArrayList<>();
        if (m.red == null) m.red = new ArrayList<>();
        if (m.blue == null) m.blue = new ArrayList<>();
        if (m.ffa == null) m.ffa = new ArrayList<>();
        if (m.hills == null) m.hills = new ArrayList<>();
        if (m.sites == null) m.sites = new ArrayList<>();
        if (m.rules == null) m.rules = new LinkedHashMap<>();
        return m;
    }

    public synchronized void save() {
        try {
            Path f = file(id);
            Files.createDirectories(f.getParent());
            Files.writeString(f, GSON.toJson(this));
        } catch (Exception e) {
            ShooterHub.LOGGER.warn("could not save map rules", e);
        }
    }

    public boolean allows(String mode) {
        if (modes.isEmpty()) return true;
        for (String m : modes) if (m.equalsIgnoreCase(mode)) return true;
        return false;
    }
}
