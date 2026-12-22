package com.shooterlab.hub.loadout;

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

/** The player's 10 classes (primary + secondary with attachments), stored on the client: config/shooterhub-classes.json */
public final class ClassStore {
    public static final class Sel {
        public String gun = "";
        public Map<String, String> att = new LinkedHashMap<>();
    }

    public static final class Cls {
        public Sel primary = new Sel(), secondary = new Sel(), melee = new Sel();
        public String tactical = "", lethal = "", meleeItem = "";
    }

    public static final class Data {
        public int active = 0;
        public List<Cls> classes = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Data data;

    private ClassStore() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("shooterhub-classes.json");
    }

    public static synchronized Data get() {
        if (data == null) load();
        return data;
    }

    public static synchronized void load() {
        Data d = null;
        try {
            if (Files.exists(file())) {
                try (Reader r = Files.newBufferedReader(file())) {
                    d = GSON.fromJson(r, Data.class);
                }
            }
        } catch (Exception e) {
            ShooterHub.LOGGER.warn("classes file unreadable", e);
        }
        if (d == null) d = new Data();
        if (d.classes == null) d.classes = new ArrayList<>();
        while (d.classes.size() < 10) d.classes.add(new Cls());
        for (Cls c : d.classes) {
            if (c.primary == null) c.primary = new Sel();
            if (c.secondary == null) c.secondary = new Sel();
            if (c.melee == null) c.melee = new Sel();
            if (c.tactical == null) c.tactical = "";
            if (c.lethal == null) c.lethal = "";
            if (c.meleeItem == null) c.meleeItem = "";
            if (c.melee.att == null) c.melee.att = new LinkedHashMap<>();
            if (c.primary.att == null) c.primary.att = new LinkedHashMap<>();
            if (c.secondary.att == null) c.secondary.att = new LinkedHashMap<>();
        }
        d.active = Math.max(0, Math.min(9, d.active));
        data = d;
    }

    public static synchronized void save() {
        try {
            Files.writeString(file(), GSON.toJson(get()));
        } catch (Exception e) {
            ShooterHub.LOGGER.warn("could not save classes", e);
        }
    }

    public static synchronized String json() {
        return GSON.toJson(get());
    }
}
