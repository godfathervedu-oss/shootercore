package com.shooterlab.hub.lobby;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** mwloadout glue (reflection): make sure the 10 default classes really hold guns, apply, pick. */
final class LoadoutCompat {
    private static final String PM = "dev.l41nx.mwloadout.server.ProfileManager";
    private static boolean scanned;

    private LoadoutCompat() {}

    private static Object manager() throws Exception {
        return Class.forName(PM).getMethod("get").invoke(null);
    }

    private static Object profile(UUID id) throws Exception {
        return Class.forName(PM).getMethod("profile", UUID.class).invoke(manager(), id);
    }

    @SuppressWarnings("unchecked")
    private static List<Object> presets(Object profile) throws Exception {
        return (List<Object>) profile.getClass().getField("presets").get(profile);
    }

    private static void save(UUID id) {
        try {
            Class.forName(PM).getMethod("save", UUID.class).invoke(manager(), id);
        } catch (Throwable ignored) {
        }
    }

    private static void cmd(MinecraftServer s, String c) {
        try {
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), c);
        } catch (Throwable ignored) {
        }
    }

    private static void resync(MinecraftServer s) {
        try {
            for (Method m : Class.forName("dev.l41nx.mwloadout.server.ServerEvents").getDeclaredMethods()) {
                if (m.getName().equals("resyncAll") && m.getParameterCount() == 1) {
                    m.setAccessible(true);
                    m.invoke(null, s);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
        cmd(s, "mwloadout weaponscan");
    }

    private static String primaryOf(Object preset) throws Exception {
        Object slots = preset.getClass().getField("slots").get(preset);
        Object sel = ((Map<?, ?>) slots).get("primary");
        if (sel == null) return null;
        Field f = sel.getClass().getField("entryId");
        return (String) f.get(sel);
    }

    /** scan the weapon catalog once per session and rebuild the default classes of a player whose classes hold no guns. */
    static void ensure(ServerPlayer sp) {
        if (sp == null) return;
        MinecraftServer s = sp.getServer();
        if (s == null) return;
        try {
            if (!scanned) {
                scanned = true;
                cmd(s, "mwloadout weaponscan");
            }
            Object prof = profile(sp.getUUID());
            boolean hasGun = false;
            for (Object p : presets(prof)) if (primaryOf(p) != null) hasGun = true;
            if (!hasGun) {
                presets(prof).clear();
                Class<?> dl = Class.forName("dev.l41nx.mwloadout.server.DefaultLoadouts");
                dl.getMethod("populate", prof.getClass(), UUID.class).invoke(null, prof, sp.getUUID());
                save(sp.getUUID());
                resync(s);
                ShooterHub.LOGGER.info("rebuilt default classes for {}", sp.getGameProfile().getName());
            }
        } catch (Throwable t) {
            ShooterHub.LOGGER.debug("loadout ensure skipped", t);
        }
    }

    static void forgetScan() {
        scanned = false;
    }

    /** hands the selected class to the player, ignoring mwloadout's zone/cooldown rules. */
    static boolean apply(ServerPlayer sp) {
        try {
            Object prof = profile(sp.getUUID());
            List<Object> ps = presets(prof);
            if (ps.isEmpty()) return false;
            int idx = prof.getClass().getField("activeIndex").getInt(prof);
            Object preset = ps.get(Math.max(0, Math.min(idx, ps.size() - 1)));
            Class<?> ap = Class.forName("dev.l41nx.mwloadout.server.LoadoutApplier");
            ap.getMethod("apply", ServerPlayer.class, preset.getClass()).invoke(null, sp, preset);
            return true;
        } catch (Throwable t) {
            ShooterHub.LOGGER.debug("loadout apply failed", t);
            return false;
        }
    }

    static List<String> summaries(ServerPlayer sp) {
        List<String> out = new ArrayList<>();
        try {
            Object prof = profile(sp.getUUID());
            for (Object p : presets(prof)) {
                if (out.size() >= 10) break;
                String name = (String) p.getClass().getField("name").get(p);
                Object slots = p.getClass().getField("slots").get(p);
                out.add(name + "|" + pretty(sel(slots, "primary")) + "|" + pretty(sel(slots, "secondary")));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    static int active(ServerPlayer sp) {
        try {
            Object prof = profile(sp.getUUID());
            return prof.getClass().getField("activeIndex").getInt(prof);
        } catch (Throwable t) {
            return 0;
        }
    }

    private static String sel(Object slots, String id) {
        try {
            Object sel = ((Map<?, ?>) slots).get(id);
            return sel == null ? null : (String) sel.getClass().getField("entryId").get(sel);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String pretty(String id) {
        if (id == null || id.isEmpty()) return "-";
        int i = Math.max(id.lastIndexOf(':'), id.lastIndexOf('/'));
        return (i >= 0 ? id.substring(i + 1) : id).replace('_', ' ').toUpperCase();
    }

    static void select(ServerPlayer sp, int idx) {
        try {
            Object prof = profile(sp.getUUID());
            List<Object> ps = presets(prof);
            if (idx < 0 || idx >= ps.size()) return;
            prof.getClass().getField("activeIndex").setInt(prof, idx);
            save(sp.getUUID());
            apply(sp);
        } catch (Throwable t) {
            ShooterHub.LOGGER.debug("loadout select failed", t);
        }
    }
}
