package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * /scperf        : 12 s sampling of the held item.   /scperf auto : every hotbar item, 10 s each.
 * A sampler thread looks at the render thread every few ms and counts which mod's code is running. The result names the
 * mods that cost the most, and for "auto" which mods cost MORE on the slow items than on the fast ones.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class Perf {
    private record Result(String label, double fps, int samples, Map<String, Double> incl, Map<String, Double> self) { }

    private static final List<Result> RESULTS = new ArrayList<>();
    private static final Map<String, int[]> INCL = new HashMap<>(), SELF = new HashMap<>();
    private static volatile boolean sampling;
    private static int phase, ticks, samples, frames, seconds;
    private static final List<Integer> SLOTS = new ArrayList<>();
    private static int slotIndex, savedSlot;
    private static long t0;
    private static Thread render;

    static void start(boolean auto) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || phase != 0) return;
        RESULTS.clear();
        SLOTS.clear();
        savedSlot = mc.player.getInventory().selected;
        if (auto) { for (int i = 0; i < 9; i++) if (!mc.player.getInventory().getItem(i).isEmpty()) SLOTS.add(i); }
        else SLOTS.add(savedSlot);
        seconds = auto ? 10 : 12;
        slotIndex = 0;
        render = Thread.currentThread();
        beginWarm();
        say("Performance test started (" + SLOTS.size() + " item(s), " + seconds + " s each). Keep still, look at an open area.");
    }

    static void stop() { phase = 0; sampling = false; }

    private static void beginWarm() {
        Minecraft.getInstance().player.getInventory().selected = SLOTS.get(slotIndex);
        phase = 1; ticks = 0;
    }

    private static void say(String s) {
        var p = Minecraft.getInstance().player;
        if (p != null) p.displayClientMessage(Component.literal("[perf] " + s), false);
    }

    private static String owner(StackTraceElement e) {
        String cn = e.getClassName(), mn = e.getMethodName();
        if (mn.startsWith("handler$")) { String[] p = mn.split("\\$"); if (p.length >= 4) return "mixin:" + p[2]; }
        if (cn.startsWith("net.minecraft.") || cn.startsWith("com.mojang.")) return "minecraft";
        if (cn.startsWith("net.minecraftforge.") || cn.startsWith("cpw.") || cn.startsWith("org.spongepowered.") || cn.startsWith("org.objectweb.")) return "forge/loader";
        if (cn.startsWith("org.lwjgl.")) return "gl/driver";
        if (cn.startsWith("java.") || cn.startsWith("jdk.") || cn.startsWith("sun.")) return "jvm";
        String m = e.getModuleName();
        if (m != null && !m.startsWith("java.")) return m;
        String[] parts = cn.split("\\.");
        return parts.length >= 3 ? parts[0] + "." + parts[1] + "." + parts[2] : cn;
    }

    private static void sample() {
        StackTraceElement[] st = render.getStackTrace();
        if (st.length == 0) return;
        Set<String> seen = new HashSet<>();
        String self = null;
        for (StackTraceElement e : st) {
            String o = owner(e);
            if (self == null && !o.equals("jvm")) self = o;
            if (!o.equals("minecraft") && !o.equals("jvm") && !o.equals("forge/loader")) seen.add(o);
        }
        synchronized (INCL) {
            samples++;
            for (String o : seen) INCL.computeIfAbsent(o, k -> new int[1])[0]++;
            if (self != null) SELF.computeIfAbsent(self, k -> new int[1])[0]++;
        }
    }

    private static Map<String, Double> pct(Map<String, int[]> m, int total) {
        Map<String, Double> out = new LinkedHashMap<>();
        m.entrySet().stream().sorted((a, b) -> b.getValue()[0] - a.getValue()[0]).limit(12)
                .forEach(e -> out.put(e.getKey(), 100.0 * e.getValue()[0] / Math.max(1, total)));
        return out;
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (e.phase == TickEvent.Phase.START && phase == 2) frames++;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || phase == 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) { stop(); return; }
        ticks++;
        if (phase == 1 && ticks >= 40) {            // let the gun settle
            phase = 2; ticks = 0; frames = 0; samples = 0;
            synchronized (INCL) { INCL.clear(); SELF.clear(); }
            t0 = System.nanoTime();
            sampling = true;
            Thread t = new Thread(() -> {
                while (sampling) { sample(); try { Thread.sleep(4); } catch (InterruptedException ex) { return; } }
            }, "scperf-sampler");
            t.setDaemon(true);
            t.start();
        } else if (phase == 2 && ticks >= seconds * 20) {
            sampling = false;
            double secs = (System.nanoTime() - t0) / 1e9;
            var stack = mc.player.getMainHandItem();
            String label = String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
            if (stack.getTag() != null && stack.getTag().contains("GunId")) label = stack.getTag().getString("GunId");
            synchronized (INCL) { RESULTS.add(new Result(label, frames / secs, samples, pct(INCL, samples), pct(SELF, samples))); }
            Result r = RESULTS.get(RESULTS.size() - 1);
            say(String.format("%s: %.0f fps", r.label, r.fps));
            if (++slotIndex < SLOTS.size()) beginWarm();
            else { phase = 0; mc.player.getInventory().selected = savedSlot; report(); }
        }
    }

    private static void report() {
        StringBuilder sb = new StringBuilder("Shooter Core performance test\n");
        for (Result r : RESULTS) {
            sb.append(String.format("%n== %s  %.0f fps  (%d samples)%n inclusive (mod code on the stack):", r.label, r.fps, r.samples));
            r.incl.forEach((k, v) -> sb.append(String.format("%n   %5.1f%%  %s", v, k)));
            sb.append("\n self (what the CPU was inside):");
            r.self.forEach((k, v) -> sb.append(String.format("%n   %5.1f%%  %s", v, k)));
        }
        if (RESULTS.size() >= 3) {
            List<Result> sorted = new ArrayList<>(RESULTS);
            sorted.sort(Comparator.comparingDouble(Result::fps));
            int half = sorted.size() / 2;
            List<Result> slow = sorted.subList(0, half), fast = sorted.subList(sorted.size() - half, sorted.size());
            Map<String, Double> diff = new HashMap<>();
            Set<String> all = new HashSet<>();
            RESULTS.forEach(r -> all.addAll(r.incl.keySet()));
            for (String o : all) diff.put(o, avg(slow, o) - avg(fast, o));
            sb.append("\n\nSUSPECTS: costs more on the slowest items than on the fastest:");
            diff.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue(), a.getValue())).limit(8)
                    .forEach(en -> sb.append(String.format("%n   +%.1f%%  %s", en.getValue(), en.getKey())));
        }
        try {
            Path p = Path.of("logs", "scperf.txt");
            Files.createDirectories(p.getParent());
            Files.writeString(p, sb.toString());
            say("Done. Full report: logs/scperf.txt");
        } catch (Exception ex) { say("Could not write logs/scperf.txt"); }
        String[] lines = sb.toString().split("\n");
        int from = sb.indexOf("SUSPECTS") >= 0 ? Arrays.asList(lines).indexOf("SUSPECTS: costs more on the slowest items than on the fastest:") : -1;
        if (from >= 0) for (int i = from; i < Math.min(lines.length, from + 6); i++) say(lines[i].trim());
        else if (!RESULTS.isEmpty()) {
            Result r = RESULTS.get(0);
            r.incl.entrySet().stream().limit(5).forEach(en -> say(String.format("%.0f%% %s", en.getValue(), en.getKey())));
        }
    }

    private static double avg(List<Result> rs, String owner) {
        return rs.stream().mapToDouble(r -> r.incl.getOrDefault(owner, 0.0)).average().orElse(0);
    }
}
