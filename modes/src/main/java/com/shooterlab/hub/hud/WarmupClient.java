package com.shooterlab.hub.hud;

import com.shooterlab.hub.OfflineTest;
import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Match countdown: big timer, and the loadout menu is open for the first 5 seconds (like Call of Duty). */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public final class WarmupClient {
    private static int total;
    private static long start = -1;
    private static boolean opened;

    private WarmupClient() {}

    public static void begin(int seconds) {
        Minecraft mc = Minecraft.getInstance();
        total = seconds;
        start = mc.level == null ? -1 : mc.level.getGameTime();
        opened = false;
    }

    public static void reset() {
        total = 0;
        start = -1;
        opened = false;
    }

    private static boolean loadoutOpen(Minecraft mc) {
        return mc.screen != null && mc.screen.getClass().getName().startsWith("dev.l41nx.mwloadout.client.gui");
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || total <= 0 || start < 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        long el = mc.level.getGameTime() - start;
        if (el >= total * 20L) {
            if (loadoutOpen(mc)) mc.setScreen(null);
            reset();
            return;
        }
        if (!opened && el < 100 && mc.screen == null) {
            opened = true;
            OfflineTest.openLoadout(null);
        }
        if (el >= 100 && loadoutOpen(mc)) mc.setScreen(null);
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        if (total <= 0 || start < 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long el = mc.level.getGameTime() - start;
        int left = (int) Math.ceil((total * 20L - el) / 20.0);
        if (left <= 0) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth();
        g.pose().pushPose();
        g.pose().translate(w / 2f, 18, 0);
        g.pose().scale(3f, 3f, 1f);
        g.drawCenteredString(mc.font, String.valueOf(left), 0, 0, Theme.ACCENT);
        g.pose().popPose();
        g.drawCenteredString(mc.font, "MATCH STARTS IN", w / 2, 8, Theme.TEXT);
        if (el < 100) {
            int sel = (int) Math.ceil((100 - el) / 20.0);
            g.drawCenteredString(mc.font, "SELECT YOUR LOADOUT  (" + sel + "s)", w / 2, 50, Theme.TEXT_DIM);
        }
    }
}
