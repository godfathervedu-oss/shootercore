package com.shooterlab.hub;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.PanoramaRenderer;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import com.shooterlab.hub.maps.MapSelectScreen;
import net.minecraft.network.chat.Component;

/** The Shooter Pack hub: dark cinematic panorama, character card on the left, flat buttons on the right. */
public class HubScreen extends Screen {
    private final Screen parent;
    private final PanoramaRenderer panorama = new PanoramaRenderer(TitleScreen.CUBE_MAP);
    private float time;

    public HubScreen(Screen parent) {
        super(Component.literal("SHOOTER PACK"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        int bw = Math.min(230, width / 2 - 10);
        int n = 8, gap = 4;
        int bh = Math.max(16, Math.min(24, (height - 80) / n - gap));
        int total = n * (bh + gap);
        int x = width - bw - Math.max(14, width / 20);
        int y = Math.max(56, (height - total) / 2 + 16);
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("MULTIPLAYER"), ">",
                b -> mc.setScreen(new MultiplayerHubScreen(this))));
        y += bh + gap;
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("PLAY MAPS"), ">",
                b -> mc.setScreen(new MapSelectScreen(this))));
        y += bh + gap;
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("TRAINING RANGE"), TrainingRange.findSave() == null ? "NO MAP" : ">",
                b -> TrainingRange.launch(this)));
        y += bh + gap;
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("OPERATOR SKIN"), ">",
                b -> mc.setScreen(new SkinSelectorScreen(this))));
        y += bh + gap;
        FlatButton loadout = new FlatButton(x, y, bw, bh, Component.literal("LOADOUT / GUNSMITH"), "SOON", b -> {});
        loadout.active = false;
        addRenderableWidget(loadout);
        y += bh + gap;
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("SINGLEPLAYER"), ">",
                b -> mc.setScreen(new SelectWorldScreen(this))));
        y += bh + gap;
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("SETTINGS"), ">",
                b -> mc.setScreen(new OptionsScreen(this, mc.options))));
        y += bh + gap;
        addRenderableWidget(new FlatButton(x, y, bw, bh, Component.literal("BACK"), "", b -> onClose()));
    }

    @Override
    public void tick() {
        time += 1f;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        panorama.render(pt, 1.0F);
        g.fillGradient(0, 0, width, height, 0xA0000000, 0xF0000000);
        int leftW = width / 2 - 20;
        g.fill(0, 0, leftW, height, 0x66000000);
        g.fill(leftW, 0, leftW + 1, height, 0x22FFFFFF);
        // title
        g.pose().pushPose();
        g.pose().translate(18, 16, 0);
        g.pose().scale(2f, 2f, 1f);
        g.drawString(font, "SHOOTER", 0, 0, Theme.TEXT, false);
        g.pose().popPose();
        g.drawString(font, "PACK", 18, 34, Theme.ACCENT, false);
        g.drawString(font, "TACTICAL MULTIPLAYER", 50, 34, Theme.TEXT_DIM, false);
        // moving accent line
        int lineW = 60 + (int) (20 * Math.sin((time + pt) * 0.06));
        g.fill(18, 46, 18 + lineW, 48, Theme.ACCENT);
        // character card
        float scale = Math.max(3f, Math.min(6f, (height - 120) / 32f));
        int cx = leftW / 2;
        int top = Math.max(60, (int) ((height - 32 * scale) / 2) + 6);
        SkinCard.renderEquipped(g, cx, top, scale, time + pt);
        String name = Minecraft.getInstance().getUser().getName();
        g.drawCenteredString(font, name, cx, (int) (top + 32 * scale + 8), Theme.TEXT);
        g.drawString(font, "v" + ShooterHub.VERSION + " (modes branch)", 6, height - 12, Theme.TEXT_DIM, false);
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
