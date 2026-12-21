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
        int leftW = width / 2 - 20;
        int gap = 8;
        int rx = leftW + 16, rw = width - rx - 14;
        int cw = (rw - gap) / 2;
        int ch = Math.max(44, Math.min(76, (height - 84) / 3 - gap));
        int y0 = Math.max(54, (height - (3 * ch + 2 * gap)) / 2 + 8);
        int x1 = rx, x2 = rx + cw + gap;
        addRenderableWidget(new HomeCard(x1, y0, cw, ch, "MULTIPLAYER", "Quick match, pick a mode", Theme.ACCENT,
                b -> mc.setScreen(new ModePickScreen(this))));
        addRenderableWidget(new HomeCard(x2, y0, cw, ch, "BATTLE ROYALE", "Big maps, zone, loot", 0xFF4CAF50,
                b -> com.shooterlab.hub.maps.MapFlow.battleRoyale(this)));
        y0 += ch + gap;
        addRenderableWidget(new HomeCard(x1, y0, cw, ch, "RESURGENCE", "Coming soon", 0xFFB06AFF,
                b -> mc.setScreen(new InfoScreen(this, "RESURGENCE", java.util.List.of(
                        "Resurgence (small map battle royale with respawns) is not built yet.",
                        "Use BATTLE ROYALE or MULTIPLAYER for now.")))));
        addRenderableWidget(new HomeCard(x2, y0, cw, ch, "PRIVATE MP", "Pick map and mode yourself", 0xFF4DA3FF,
                b -> mc.setScreen(new MapSelectScreen(this, OfflineTest.Kind.PRIVATE))));
        y0 += ch + gap;
        addRenderableWidget(new HomeCard(x1, y0, cw, ch, "LOADOUTS", "Guns, attachments, perks", 0xFFFF7A3D,
                b -> mc.setScreen(new com.shooterlab.hub.loadout.LoadoutStudioScreen(this))));
        addRenderableWidget(new HomeCard(x2, y0, cw, ch, "EXIT", "Close the game", Theme.RED,
                b -> mc.stop()));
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
        SkinCard.renderEquippedBig(g, cx, top, scale, time + pt);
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
