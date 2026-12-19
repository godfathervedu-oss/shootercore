package com.touchhud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Button positions: x = share of screen width, y and r = share of screen height. */
final class Layout {
    static final class B {
        final String id, label;
        float x, y, r;
        boolean hidden;
        final float dx, dy, dr;
        // runtime
        transient int fingers, age;
        transient boolean down;
        B(String id, String label, float x, float y, float r) {
            this.id = id; this.label = label; this.x = dx = x; this.y = dy = y; this.r = dr = r;
        }
    }

    static final List<B> ALL = new ArrayList<>();
    static float sens = 1.0F, alpha = 0.6F;
    static boolean enabled = true, autoHide = true, vanilla;   // vanilla = launcher controls instead of ours

    private static void b(String id, String label, double x, double y, double r) {
        ALL.add(new B(id, label, (float) x, (float) y, (float) r));
    }

    static {
        b("joy", "MOVE", .210, .771, .135);
        b("lock", "LOCK", .210, .547, .052);
        b("sprint", "TAC", .128, .227, .110);
        b("scope", "SCOPE", .252, .164, .130);
        b("fire", "FIRE", .751, .165, .165);
        b("adsfire", "ADS+FIRE", .878, .185, .100);
        b("jump", "JUMP", .844, .659, .101);
        b("slide", "CROUCH", .767, .865, .108);
        b("prone", "PRONE", .878, .865, .100);
        b("dive", "DIVE", .945, .715, .052);
        b("reload", "RELOAD", .613, .860, .050);
        b("knife", "KNIFE", .348, .888, .052);
        b("nade1", "G", .612, .945, .034);
        b("nade2", "H", .650, .945, .034);
        b("use", "USE", .627, .564, .065);
        b("ping", "PING", .916, .535, .050);
        b("menu", "MENU", .974, .071, .040);
        b("f5", "F5", .974, .190, .040);
        b("f4", "F4", .974, .309, .040);
        b("bag", "BAG", .028, .950, .040);
        b("drop", "DROP", .028, .840, .040);
        b("chat", "CHAT", .470, .060, .035);
        b("edit", "EDIT", .530, .060, .035);
    }

    static B get(String id) {
        for (B x : ALL) if (x.id.equals(id)) return x;
        return null;
    }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("touchhud.json"); }

    static void save() {
        Map<String, float[]> m = new LinkedHashMap<>();
        for (B b : ALL) m.put(b.id, new float[]{b.x, b.y, b.r, b.hidden ? 1 : 0});
        m.put("_settings", new float[]{sens, alpha});
        m.put("_flags", new float[]{enabled ? 1 : 0, autoHide ? 1 : 0, vanilla ? 1 : 0});
        try { Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(m)); } catch (Exception ignored) { }
    }

    static void load() {
        try {
            if (!Files.exists(file())) return;
            Map<String, float[]> m = new Gson().fromJson(Files.readString(file()), new TypeToken<Map<String, float[]>>() { }.getType());
            for (B b : ALL) {
                float[] v = m.get(b.id);
                if (v != null && v.length == 4) { b.x = v[0]; b.y = v[1]; b.r = v[2]; b.hidden = v[3] > 0; }
            }
            float[] s = m.get("_settings");
            if (s != null) { sens = s[0]; alpha = s[1]; }
            float[] f = m.get("_flags");
            if (f != null && f.length == 3) { enabled = f[0] > 0; autoHide = f[1] > 0; vanilla = f[2] > 0; }
        } catch (Exception ignored) { }
    }

    static void reset() {
        for (B b : ALL) { b.x = b.dx; b.y = b.dy; b.r = b.dr; b.hidden = false; }
        sens = 1.0F; alpha = 0.6F;
    }
}
