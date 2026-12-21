package com.shooterlab.hub;

import com.shooterlab.hub.maps.MapFlow;
import com.shooterlab.hub.maps.MapInfo;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Quick match setup: choose the map and how many bots fight on your team and on the enemy team. */
public class QuickSetupScreen extends Screen {
    private static int ally = 3, enemy = 4;
    private static int mapIdx = 0; // 0 = random
    private final Screen parent;
    private final String mode;
    private final List<String> maps = new ArrayList<>();

    public QuickSetupScreen(Screen parent, String mode) {
        super(Component.literal("QUICK MATCH"));
        this.parent = parent;
        this.mode = mode;
        maps.add("RANDOM");
        for (MapInfo m : MapFlow.multiplayerMaps()) maps.add(m.name());
        if (mapIdx >= maps.size()) mapIdx = 0;
    }

    @Override
    protected void init() {
        int bw = Math.min(260, width - 30), x = width / 2 - bw / 2, y = 60, bh = 26, gap = 8;
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("MAP:  " + maps.get(mapIdx)), "TAP", b -> {
            mapIdx = (mapIdx + 1) % maps.size();
            rebuildWidgets();
        }));
        y += bh + gap;
        stepper(x, y, bw, bh, "YOUR TEAM BOTS", true);
        y += bh + gap;
        stepper(x, y, bw, bh, "ENEMY TEAM BOTS", false);
        y += bh + gap + 6;
        addRenderableWidget(new FlatButton(x, y, bw, 30, Component.literal("START MATCH"), "", b -> start()));
        y += 30 + gap;
        addRenderableWidget(new FlatButton(x, y, bw, 22, Component.literal("BACK"), "", b -> onClose()));
    }

    private void stepper(int x, int y, int bw, int bh, String label, boolean mine) {
        int small = 34;
        addRenderableWidget(new FlatButton(x, y, small, bh, Component.literal("-"), "", b -> {
            if (mine) ally = Math.max(0, ally - 1);
            else enemy = Math.max(0, enemy - 1);
            rebuildWidgets();
        }));
        addRenderableWidget(new FlatButton(x + small + 4, y, bw - 2 * small - 8, bh,
                Component.literal(label + ":  " + (mine ? ally : enemy)), "", b -> {}));
        addRenderableWidget(new FlatButton(x + bw - small, y, small, bh, Component.literal("+"), "", b -> {
            if (mine) ally = Math.min(11, ally + 1);
            else enemy = Math.min(12, enemy + 1);
            rebuildWidgets();
        }));
    }

    private void start() {
        OfflineTest.quickMode = mode;
        OfflineTest.botsAlly = ally;
        OfflineTest.botsEnemy = enemy;
        MapFlow.quick(this, OfflineTest.Kind.QUICK, mapIdx == 0 ? null : maps.get(mapIdx));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xF0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        g.drawString(font, "QUICK MATCH  -  " + mode.toUpperCase(), 20, 18, Theme.ACCENT, false);
        g.drawString(font, "Pick the map and the bots. Your team bots do not include you.", 20, 32, Theme.TEXT_DIM, false);
        super.render(g, mx, my, pt);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
