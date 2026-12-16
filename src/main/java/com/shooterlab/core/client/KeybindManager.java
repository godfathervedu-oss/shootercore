package com.shooterlab.core.client;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Classifies every key as ACTION or MENU, applies the CoD-style preset, resolves conflicts, remembers deselected menu keys. */
public class KeybindManager {
    public enum Kind { ACTION, MENU }

    private static final Gson GSON = new Gson();
    private static Map<String, String> deselected = new LinkedHashMap<>();
    private static boolean loaded = false;

    // keys that are never useful here: always unbound
    private static final Set<String> FORCE_UNBOUND = new HashSet<>(Arrays.asList(
            "iris.keybind.reload", "iris.keybind.wireframe",
            "key.entityculling.toggle", "key.entityculling.toggleBoxes",
            "key.epicfight.switch_vanilla_model_debug",
            // replaced by the single C stance key
            "key.codarmormod.slide", "key.feimamovemod.slide", "key.feimamovemod.prone", "key.tacz.crawl.desc",
            "key.sneak", "key.parcool.Crawl",
            // fast run is driven by tactical sprint (Shift), so R is only reload
            "key.parcool.FastRun",
            // camera is controlled by Shooter Core (F5 cycle, F4 shoulder view)
            "key.togglePerspective", "key.shouldersurfing.toggle_first_person",
            "key.shouldersurfing.toggle_third_person_front", "key.shouldersurfing.toggle_third_person_back"));

    private static final Map<String, String> PRESET = new LinkedHashMap<>();
    static {
        PRESET.put("key.sprint", "key.keyboard.left.shift");
        PRESET.put("key.shootercore.stance", "key.keyboard.c");
        PRESET.put("key.shootercore.shoulder_view", "key.keyboard.f4");
        PRESET.put("key.shootercore.view_cycle", "key.keyboard.f5");
        PRESET.put("key.epicfight.switch_mode", "key.keyboard.y");
    }

    private static final String[] MENU_WORDS = {"open", "menu", "config", "settings", "gui", "shop", "map", "scoreboard",
            "manager", "loadout", "edit", "panel", "storage", "rooms", "screen", "quick_message", "injuries", "tooltip",
            "hide_icons", "reposition", "radial", "wheel", "coordinate", "zombie_class", "map_vote", "iris.keybind",
            "shaderpack", "toggle_recording", "adjust_volumes", "group", "settings", "tactical_map", "refit", "curios.open",
            "skill_gui", "hud", "commander", "invite", "voice_chat"};
    private static final Set<String> ACTION_OVERRIDE = new HashSet<>(Arrays.asList(
            "key.push_to_talk", "key.mute_microphone", "key.whisper", "key.disable_voice_chat",
            "key.tacz.inspect.desc", "key.tacz.reload.desc", "key.tacz.interact.desc",
            "key.codarmormod.insert_plate", "key.codarmormod.self_revive", "key.codarmormod.ping",
            "key.mwloadout.streak_radial", "key.playervox.radial_wheel", "key.superbwarfare.edit_mode"));

    public static Kind classify(KeyMapping km) {
        String n = km.getName().toLowerCase(Locale.ROOT);
        if (n.startsWith("key.shootercore")) return Kind.ACTION;
        if (ACTION_OVERRIDE.contains(km.getName())) return Kind.ACTION;
        if (n.equals("key.voice_chat") ) return Kind.MENU;
        for (String w : MENU_WORDS) if (n.contains(w)) return Kind.MENU;
        return Kind.ACTION;
    }

    // ---- persistence ----
    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("shootercore-menukeys.json"); }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            Path f = file();
            if (Files.exists(f)) {
                Map<String, String> m = GSON.fromJson(Files.readString(f), new TypeToken<LinkedHashMap<String, String>>() { }.getType());
                if (m != null) deselected = m;
            }
        } catch (Exception ignored) { }
    }

    private static void save() {
        try { Files.writeString(file(), GSON.toJson(deselected)); } catch (Exception ignored) { }
    }

    public static boolean isDeselected(KeyMapping km) { load(); return deselected.containsKey(km.getName()); }

    public static void deselect(KeyMapping km) {
        load();
        if (!km.isUnbound()) deselected.put(km.getName(), km.getKey().getName());
        else deselected.putIfAbsent(km.getName(), "");
        km.setKey(InputConstants.UNKNOWN);
        KeyMapping.resetMapping();
        save();
        Minecraft.getInstance().options.save();
    }

    public static void reselect(KeyMapping km) {
        load();
        String k = deselected.remove(km.getName());
        if (k != null && !k.isEmpty()) {
            try { km.setKey(InputConstants.getKey(k)); } catch (Exception ignored) { }
        }
        KeyMapping.resetMapping();
        save();
        Minecraft.getInstance().options.save();
    }

    // ---- startup ----
    public static void startup() {
        load();
        Minecraft mc = Minecraft.getInstance();
        boolean changed = false;
        if (!ClientConfig.PRESET_APPLIED.get()) {
            for (KeyMapping km : mc.options.keyMappings) {
                String key = PRESET.get(km.getName());
                if (key != null) { try { km.setKey(InputConstants.getKey(key)); } catch (Exception ignored) { } }
            }
            KeyMapping.resetMapping();
            autoResolve(mc);
            ClientConfig.PRESET_APPLIED.set(true);
            ClientConfig.SPEC.save();
            changed = true;
        }
        for (KeyMapping km : mc.options.keyMappings) {
            if (FORCE_UNBOUND.contains(km.getName()) && !km.isUnbound()) { km.setKey(InputConstants.UNKNOWN); changed = true; }
        }
        // sneak is now handled by the C stance key; keep vanilla sneak key unbound
        if (changed) { KeyMapping.resetMapping(); mc.options.save(); save(); }
    }

    /** Actions keep their keys. Menu keys that clash with an action (or an earlier menu key) are deselected. */
    private static void autoResolve(Minecraft mc) {
        Map<String, List<KeyMapping>> groups = new LinkedHashMap<>();
        for (KeyMapping km : mc.options.keyMappings) {
            if (km.isUnbound() || FORCE_UNBOUND.contains(km.getName())) continue;
            groups.computeIfAbsent(km.getKey().getName() + "+" + km.getKeyModifier(), k -> new ArrayList<>()).add(km);
        }
        for (List<KeyMapping> g : groups.values()) {
            if (g.size() < 2) continue;
            boolean actionHere = false;
            boolean menuKept = false;
            for (KeyMapping km : g) if (classify(km) == Kind.ACTION) actionHere = true;
            for (KeyMapping km : g) {
                if (classify(km) != Kind.MENU) continue;
                if (actionHere || menuKept) {
                    boolean clash = false;
                    for (KeyMapping o : g) if (o != km && km.getKeyConflictContext().conflicts(o.getKeyConflictContext())) clash = true;
                    if (clash) { deselectQuiet(km); continue; }
                }
                menuKept = true;
            }
        }
    }

    private static void deselectQuiet(KeyMapping km) {
        deselected.put(km.getName(), km.getKey().getName());
        km.setKey(InputConstants.UNKNOWN);
    }

    public static List<KeyMapping> all(Kind kind) {
        load();
        List<KeyMapping> out = new ArrayList<>();
        for (KeyMapping km : Minecraft.getInstance().options.keyMappings) {
            if (classify(km) == kind && !FORCE_UNBOUND.contains(km.getName())) out.add(km);
        }
        out.sort(Comparator.comparing(KeyMapping::getCategory).thenComparing(k -> k.getName()));
        return out;
    }

    // ---- opening a menu without its key ----
    private static final List<Object[]> scheduled = new ArrayList<>();

    public static void openMenu(KeyMapping km) {
        Minecraft mc = Minecraft.getInstance();
        InputConstants.Key old = km.getKey();
        InputConstants.Key dummy = InputConstants.Type.KEYSYM.getOrCreate(313); // F24
        km.setKey(dummy);
        KeyMapping.resetMapping();
        mc.setScreen(null);
        scheduled.add(new Object[]{2, (Runnable) () -> KeyMapping.click(dummy)});
        scheduled.add(new Object[]{4, (Runnable) () -> { km.setKey(old); KeyMapping.resetMapping(); }});
    }

    public static void tickScheduled() {
        if (scheduled.isEmpty()) return;
        Iterator<Object[]> it = scheduled.iterator();
        List<Runnable> run = new ArrayList<>();
        while (it.hasNext()) {
            Object[] s = it.next();
            int t = (Integer) s[0] - 1;
            if (t <= 0) { run.add((Runnable) s[1]); it.remove(); } else s[0] = t;
        }
        run.forEach(Runnable::run);
    }
}
