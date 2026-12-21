package com.shooterlab.hub.maps;

import com.shooterlab.hub.FlatButton;
import com.shooterlab.hub.InfoScreen;
import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Copies the map template to a fresh session world with a progress bar, then opens it. */
public class MapPrepScreen extends Screen {
    private final Screen parent;
    private final MapInfo map;
    private final com.shooterlab.hub.OfflineTest.Kind kind;
    private final AtomicLong copied = new AtomicLong();
    private final AtomicBoolean done = new AtomicBoolean();
    private final AtomicReference<String> error = new AtomicReference<>();
    private long total = 1;
    private boolean started;

    public MapPrepScreen(Screen parent, MapInfo map) {
        this(parent, map, com.shooterlab.hub.OfflineTest.Kind.NONE);
    }

    public MapPrepScreen(Screen parent, MapInfo map, com.shooterlab.hub.OfflineTest.Kind kind) {
        super(Component.literal("PREPARING MAP"));
        this.parent = parent;
        this.map = map;
        this.kind = kind;
    }

    @Override
    protected void init() {
        if (started) return;
        started = true;
        Thread t = new Thread(() -> {
            try {
                total = Math.max(1, MapLibrary.sizeOf(map.folder()));
                MapLibrary.freshCopy(map, copied);
                done.set(true);
            } catch (Exception e) {
                ShooterHub.LOGGER.warn("map copy failed", e);
                error.set(String.valueOf(e.getMessage()));
            }
        }, "shooterhub-map-copy");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void tick() {
        if (error.get() != null) {
            minecraft.setScreen(new InfoScreen(parent, "MAP COPY FAILED", List.of(error.get(), "", "Check free storage space and try again.")));
        } else if (done.get()) {
            done.set(false);
            com.shooterlab.hub.OfflineTest.arm(kind);
            minecraft.createWorldOpenFlows().loadLevel(parent, map.sessionName());
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xF0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        g.drawCenteredString(font, "PREPARING " + map.name().toUpperCase(), width / 2, height / 2 - 26, Theme.TEXT);
        g.drawCenteredString(font, "Fresh copy of the map, untouched by earlier matches", width / 2, height / 2 - 12, Theme.TEXT_DIM);
        int bw = Math.min(260, width - 40);
        int x = width / 2 - bw / 2, y = height / 2 + 6;
        g.fill(x, y, x + bw, y + 8, 0x66000000);
        g.fill(x, y, x + (int) (bw * Math.min(1.0, (double) copied.get() / total)), y + 8, Theme.ACCENT);
        g.drawCenteredString(font, (copied.get() >> 20) + " / " + (total >> 20) + " MB", width / 2, y + 14, Theme.TEXT_DIM);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
