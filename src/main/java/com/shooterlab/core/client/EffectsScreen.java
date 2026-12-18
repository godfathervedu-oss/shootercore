package com.shooterlab.core.client;

import com.electronwill.nightconfig.core.Config;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;

import java.util.*;
import java.util.regex.Pattern;

/** Every mod's own effect settings in one place. Changes are written to that mod's config; nothing is deleted. */
final class EffectsScreen extends Screen {
    private record Entry(ModConfig config, List<String> path, String label) { }

    private static final Pattern EFFECTS = Pattern.compile(
            "shootercore|particle|shake|blood|gore|ragdoll|dismember|flash|smoke|hole|shell|casing|tracer|trail|lean|bob|recoil|overlay|marker|indicator|effect|blur|camera|light|laser|impact|explosion|stain");

    private static String search = "";
    private final List<Entry> shown = new ArrayList<>();
    private int page;

    EffectsScreen() { super(Component.literal("Effects panel")); }

    private void collect(ModConfig c, Config data, List<String> path) {
        for (Map.Entry<String, Object> e : data.valueMap().entrySet()) {
            List<String> p = new ArrayList<>(path);
            p.add(e.getKey());
            Object v = e.getValue();
            if (v instanceof Config child) collect(c, child, p);
            else if (v instanceof Boolean || v instanceof Number) {
                String label = c.getModId() + ": " + String.join(".", p);
                String low = label.toLowerCase(Locale.ROOT);
                if (search.isEmpty() ? EFFECTS.matcher(low).find() : low.contains(search)) shown.add(new Entry(c, p, label));
            }
        }
    }

    private void refresh() {
        shown.clear();
        for (ModConfig.Type type : new ModConfig.Type[]{ModConfig.Type.CLIENT, ModConfig.Type.COMMON})
            for (ModConfig c : ConfigTracker.INSTANCE.configSets().get(type))
                if (c.getConfigData() != null) collect(c, c.getConfigData(), List.of());
        shown.sort(Comparator.comparing(Entry::label));
        rebuild();
    }

    private int perPage() { return Math.max(1, (height - 70) / 22); }

    private void set(Entry e, Object value) {
        try {
            if (e.config.getSpec() instanceof ForgeConfigSpec spec) {
                Object rule = spec.getSpec().get(e.path);
                if (rule instanceof ForgeConfigSpec.ValueSpec vs && !vs.test(value)) return;   // out of range
                e.config.getConfigData().set(e.path, value);
                e.config.save();
                spec.afterReload();
            }
        } catch (Exception ignored) { }
        rebuild();
    }

    private static Object step(Object v, int dir) {
        if (v instanceof Integer i) return i + dir * Math.max(1, Math.abs(i) / 5);
        if (v instanceof Long l) return l + dir * Math.max(1L, Math.abs(l) / 5);
        double d = ((Number) v).doubleValue();
        return Math.round((d + dir * Math.max(0.05, Math.abs(d) * 0.2)) * 1000) / 1000.0;
    }

    private void rebuild() {
        clearWidgets();
        EditBox box = new EditBox(font, width / 2 - 100, 18, 200, 18, Component.literal("search"));
        box.setValue(search);
        addRenderableWidget(box);
        addRenderableWidget(Button.builder(Component.literal("Find"), b -> {
            search = box.getValue().toLowerCase(Locale.ROOT); page = 0; refresh();
        }).bounds(width / 2 + 104, 17, 40, 20).build());
        for (int i = 0; i < perPage() && page * perPage() + i < shown.size(); i++) {
            Entry e = shown.get(page * perPage() + i);
            Object v = e.config.getConfigData().get(e.path);
            int y = 42 + i * 22;
            if (v instanceof Boolean on) {
                addRenderableWidget(Button.builder(Component.literal(on ? "ON" : "OFF"), b -> set(e, !on))
                        .bounds(width - 92, y, 84, 20).build());
            } else {
                addRenderableWidget(Button.builder(Component.literal("-"), b -> set(e, step(v, -1))).bounds(width - 92, y, 20, 20).build());
                addRenderableWidget(Button.builder(Component.literal("+"), b -> set(e, step(v, 1))).bounds(width - 28, y, 20, 20).build());
            }
        }
        addRenderableWidget(Button.builder(Component.literal("<"), b -> { page = Math.max(0, page - 1); rebuild(); })
                .bounds(8, height - 24, 30, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> { if ((page + 1) * perPage() < shown.size()) page++; rebuild(); })
                .bounds(42, height - 24, 30, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(width / 2 - 40, height - 24, 80, 20).build());
    }

    @Override
    protected void init() { refresh(); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, shown.size() + " settings, page " + (page + 1) + ". Some need a restart.", width / 2, 6, 0xFFFFFF);
        for (int i = 0; i < perPage() && page * perPage() + i < shown.size(); i++) {
            Entry e = shown.get(page * perPage() + i);
            String label = e.label.length() > 70
                    ? e.config.getModId() + ": ..." + e.label.substring(e.label.length() - 55) : e.label;
            g.drawString(font, label, 8, 48 + i * 22, 0xDDDDDD);
            Object v = e.config.getConfigData().get(e.path);
            if (v instanceof Number) g.drawCenteredString(font, String.valueOf(v), width - 50, 48 + i * 22, 0xFFFF55);
        }
        super.render(g, mx, my, pt);
    }
}
