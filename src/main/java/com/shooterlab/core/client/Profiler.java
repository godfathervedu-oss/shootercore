package com.shooterlab.core.client;

import net.minecraft.client.Minecraft;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Samples the main thread for N seconds and writes which mods / methods take the time: shootercore-profile.txt */
public class Profiler {
    private static volatile boolean running;
    public static boolean isRunning() { return running; }

    public static void start(int seconds) { start(seconds, "manual"); }

    public static void start(int seconds, String label) {
        if (running) return;
        Minecraft mc = Minecraft.getInstance();
        Thread target = Thread.currentThread();
        Path out = mc.gameDirectory.toPath().resolve("shootercore-profile.txt");
        running = true;
        Thread t = new Thread(() -> {
            Map<String, Integer> byMod = new HashMap<>(), byLeaf = new HashMap<>(), byMethod = new HashMap<>();
            int samples = 0;
            long end = System.currentTimeMillis() + seconds * 1000L;
            try {
                while (System.currentTimeMillis() < end) {
                    StackTraceElement[] st = target.getStackTrace();
                    if (st.length > 0) {
                        samples++;
                        StackTraceElement top = st[0];
                        byLeaf.merge(top.getClassName() + "." + top.getMethodName(), 1, Integer::sum);
                        String mod = "minecraft/other";
                        String method = null;
                        for (StackTraceElement f : st) {
                            String c = f.getClassName();
                            if (c.startsWith("java.") || c.startsWith("jdk.") || c.startsWith("sun.") || c.startsWith("org.lwjgl")
                                    || c.startsWith("net.minecraft.") || c.startsWith("com.mojang.") || c.startsWith("net.minecraftforge.")
                                    || c.startsWith("cpw.") || c.startsWith("org.spongepowered") || c.startsWith("com.shooterlab")) continue;
                            String[] seg = c.split("\\.");
                            mod = seg.length >= 3 ? seg[0] + "." + seg[1] + "." + seg[2] : c;
                            method = c + "." + f.getMethodName();
                            break;
                        }
                        byMod.merge(mod, 1, Integer::sum);
                        if (method != null) byMethod.merge(method, 1, Integer::sum);
                    }
                    Thread.sleep(8);
                }
            } catch (InterruptedException ignored) { }
            StringBuilder sb = new StringBuilder("\n\n##### SECTION: " + label + " (" + samples + " samples over " + seconds + " s)\n\n## Time by mod (first non-vanilla frame on the stack)\n");
            top(byMod, samples, 25, sb);
            sb.append("\n## Hottest mod methods\n");
            top(byMethod, samples, 30, sb);
            sb.append("\n## Hottest leaf frames (where the CPU actually is)\n");
            top(byLeaf, samples, 30, sb);
            try { Files.writeString(out, sb.toString(), java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND); } catch (Exception ignored) { }
            running = false;
        }, "shootercore-profiler");
        t.setDaemon(true);
        t.start();
    }

    private static void top(Map<String, Integer> m, int total, int n, StringBuilder sb) {
        m.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(n)
                .forEach(e -> sb.append(String.format("%5.1f%%  %s%n", 100.0 * e.getValue() / Math.max(1, total), e.getKey())));
    }
}
