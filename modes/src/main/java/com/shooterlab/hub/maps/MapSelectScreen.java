package com.shooterlab.hub.maps;

import com.shooterlab.hub.FlatButton;
import com.shooterlab.hub.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** PLAY a map: always starts from a fresh copy so the map is reset every time. */
public class MapSelectScreen extends Screen {
    private final Screen parent;
    private final com.shooterlab.hub.OfflineTest.Kind kind;
    private List<MapInfo> maps = new ArrayList<>();

    public MapSelectScreen(Screen parent) {
        this(parent, com.shooterlab.hub.OfflineTest.Kind.NONE);
    }

    public MapSelectScreen(Screen parent, com.shooterlab.hub.OfflineTest.Kind kind) {
        super(Component.literal("MAPS"));
        this.parent = parent;
        this.kind = kind;
    }

    private static String typeLabel(String t) {
        return switch (t) {
            case "battle_royale" -> "BATTLE ROYALE";
            case "resurgence" -> "RESURGENCE";
            default -> "MULTIPLAYER";
        };
    }

    @Override
    protected void init() {
        maps = MapLibrary.list();
        int bw = Math.min(200, width / 2 - 20);
        int n = Math.max(1, maps.size());
        int left = 0, right = 0;
        for (MapInfo m : maps) if (m.type().equals("multiplayer")) left++; else right++;
        int rows = Math.max(1, Math.max(left, right));
        int bh = Math.max(16, Math.min(24, (height - 90) / rows - 4));
        int li = 0, ri = 0;
        int lx = width / 2 - bw - 6, rx = width / 2 + 6;
        for (MapInfo m : maps) {
            boolean mp = m.type().equals("multiplayer");
            int y = 52 + (mp ? li++ : ri++) * (bh + 4);
            String hint = m.width() > 0 ? m.width() + "x" + m.depth() : "";
            addRenderableWidget(new FlatButton(mp ? lx : rx, y, bw, bh, Component.literal(m.name().toUpperCase()), hint,
                    b -> minecraft.setScreen(new MapPrepScreen(this, m, kind))));
        }
        int w = Math.min(200, width - 20);
        if (maps.isEmpty()) {
            int dw = Math.min(260, width - 20);
            addRenderableWidget(new FlatButton(width / 2 - dw / 2, 96, dw, 26, Component.literal("DOWNLOAD MAPS"), "310 MB",
                    b -> minecraft.setScreen(new MapDownloadScreen(parent, () -> new MapSelectScreen(parent, kind)))));
        }
        addRenderableWidget(new FlatButton(width / 2 - w / 2, height - 30, w, 22, Component.literal("BACK"), "", b -> onClose()));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xF0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        g.drawString(font, "MAPS", 14, 12, Theme.ACCENT, false);
        g.drawString(font, "Every PLAY starts a fresh copy, so the map is reset.", 14, 26, Theme.TEXT_DIM, false);
        if (maps.isEmpty()) {
            g.drawString(font, "No maps installed yet. Tap DOWNLOAD MAPS (one time, needs internet).", 14, 56, Theme.TEXT, false);
            g.drawString(font, "They unpack into the game folder: maps/multiplayer/...", 14, 68, Theme.TEXT, false);
        } else {
            int bw = Math.min(200, width / 2 - 20);
            g.drawString(font, "MULTIPLAYER", width / 2 - bw - 6, 40, Theme.TEXT_DIM, false);
            g.drawString(font, "BATTLE ROYALE / RESURGENCE", width / 2 + 6, 40, Theme.TEXT_DIM, false);
        }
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
