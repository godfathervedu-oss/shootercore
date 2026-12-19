package com.shooterlab.hub;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Client side list of the skins shipped in this mod (assets/shooterhub/skins/index.json). */
public final class SkinCatalog {
    private static List<SkinEntry> list;

    private SkinCatalog() {}

    public static synchronized List<SkinEntry> all() {
        if (list == null) load();
        return list;
    }

    public static SkinEntry byId(String id) {
        if (id == null) return null;
        for (SkinEntry e : all()) if (e.id().equals(id)) return e;
        return null;
    }

    public static ResourceLocation texture(String id) {
        return new ResourceLocation(ShooterHub.MODID, "textures/skins/" + id + ".png");
    }

    private static void load() {
        list = new ArrayList<>();
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(new ResourceLocation(ShooterHub.MODID, "skins/index.json"));
            if (res.isEmpty()) return;
            try (InputStreamReader r = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
                JsonArray arr = JsonParser.parseReader(r).getAsJsonObject().getAsJsonArray("skins");
                for (JsonElement el : arr) {
                    JsonObject o = el.getAsJsonObject();
                    list.add(new SkinEntry(o.get("id").getAsString(), o.get("name").getAsString(),
                            o.get("category").getAsString(), o.has("slim") && o.get("slim").getAsBoolean()));
                }
            }
        } catch (Exception e) {
            ShooterHub.LOGGER.warn("skin catalog load failed", e);
        }
    }
}
