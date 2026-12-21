package com.shooterlab.hub.lobby;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.shooterlab.hub.ShooterHub;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;

/** Writes the client's custom classes into the mwloadout profile (gun + attachments per class), keeps the rest of the kit. */
final class ServerClasses {
    private ServerClasses() {}

    @SuppressWarnings("unchecked")
    static void apply(ServerPlayer sp, String json) {
        try {
            LoadoutCompat.ensure(sp);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonArray classes = root.getAsJsonArray("classes");
            Object prof = LoadoutCompat.profile(sp.getUUID());
            List<Object> presets = LoadoutCompat.presets(prof);
            Class<?> selC = Class.forName("dev.l41nx.mwloadout.data.LoadoutPreset$Selection");
            for (int i = 0; i < Math.min(10, Math.min(presets.size(), classes.size())); i++) {
                Object preset = presets.get(i);
                Map<String, Object> slots = (Map<String, Object>) preset.getClass().getField("slots").get(preset);
                JsonObject c = classes.get(i).getAsJsonObject();
                setSel(selC, slots, "primary", c.getAsJsonObject("primary"));
                setSel(selC, slots, "secondary", c.getAsJsonObject("secondary"));
                setSel(selC, slots, "melee", c.has("melee") && c.get("melee").isJsonObject() ? c.getAsJsonObject("melee") : null);
                setItem(selC, slots, "tactical", c.has("tactical") ? c.get("tactical").getAsString() : "");
                setItem(selC, slots, "lethal", c.has("lethal") ? c.get("lethal").getAsString() : "");
            }
            int active = root.has("active") ? root.get("active").getAsInt() : 0;
            prof.getClass().getField("activeIndex").setInt(prof, Math.max(0, Math.min(presets.size() - 1, active)));
            LoadoutCompat.save(sp.getUUID());
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("custom classes not applied", t);
        }
    }

    /** tactical / lethal: find the mwloadout catalog entry that wraps this item id and select it (empty = keep the default kit) */
    @SuppressWarnings("unchecked")
    private static void setItem(Class<?> selC, Map<String, Object> slots, String slot, String gameId) throws Exception {
        if (gameId == null || gameId.isEmpty()) return;
        Class<?> regC = Class.forName("dev.l41nx.mwloadout.registry.LoadoutRegistry");
        Object reg = regC.getMethod("get").invoke(null);
        Object entry = regC.getMethod("entryByGameId", String.class).invoke(reg, gameId);
        if (entry == null) {
            ShooterHub.LOGGER.info("no mwloadout catalog entry for {}, keeping default {}", gameId, slot);
            return;
        }
        String entryId = (String) entry.getClass().getField("id").get(entry);
        Object sel = selC.getDeclaredConstructor().newInstance();
        selC.getField("entryId").set(sel, entryId);
        slots.put(slot, sel);
    }

    @SuppressWarnings("unchecked")
    private static void setSel(Class<?> selC, Map<String, Object> slots, String slot, JsonObject o) throws Exception {
        if (o == null || !o.has("gun")) return;
        String gun = o.get("gun").getAsString();
        if (gun.isEmpty()) return;
        Object sel = selC.getDeclaredConstructor().newInstance();
        selC.getField("entryId").set(sel, "gun_" + gun.replace(':', '_').replace('/', '_'));
        Map<String, String> att = (Map<String, String>) selC.getField("attachments").get(sel);
        JsonObject a = o.getAsJsonObject("att");
        if (a != null) for (Map.Entry<String, JsonElement> e : a.entrySet()) att.put(e.getKey(), e.getValue().getAsString());
        slots.put(slot, sel);
    }
}
