package com.shooterlab.hub.zone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.shooterlab.hub.ShooterHub;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Warzone style circle stages, editable in config/shooterhub-zone.json. radiusFraction is relative to the start radius. */
public class ZoneConfig {
    public static class Stage {
        public double radiusFraction;
        public int waitSeconds;
        public int shrinkSeconds;
        public float damagePerSecond;

        public Stage() {}

        public Stage(double f, int wait, int shrink, float dps) {
            radiusFraction = f;
            waitSeconds = wait;
            shrinkSeconds = shrink;
            damagePerSecond = dps;
        }
    }

    /** how far the next centre may move inside the old circle (0 = always concentric, 1 = touches the old edge) */
    public double centreDriftFactor = 0.7;
    public List<Stage> stages = new ArrayList<>();

    public static ZoneConfig defaults() {
        ZoneConfig c = new ZoneConfig();
        c.stages.add(new Stage(1.00, 0, 0, 0f));      // stage 0 = start circle (unused timings)
        c.stages.add(new Stage(0.62, 90, 75, 1f));
        c.stages.add(new Stage(0.38, 75, 60, 2f));
        c.stages.add(new Stage(0.22, 60, 50, 3f));
        c.stages.add(new Stage(0.11, 45, 40, 5f));
        c.stages.add(new Stage(0.04, 30, 30, 8f));
        return c;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("shooterhub-zone.json");
    }

    public static ZoneConfig load() {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        Path p = file();
        if (Files.exists(p)) {
            try (Reader r = Files.newBufferedReader(p)) {
                ZoneConfig c = gson.fromJson(r, ZoneConfig.class);
                if (c != null && c.stages != null && c.stages.size() >= 2) return c;
            } catch (Exception e) {
                ShooterHub.LOGGER.warn("zone config unreadable, using defaults", e);
            }
        }
        ZoneConfig d = defaults();
        try (Writer w = Files.newBufferedWriter(p)) {
            gson.toJson(d, w);
        } catch (IOException e) {
            ShooterHub.LOGGER.warn("could not write zone config", e);
        }
        return d;
    }
}
