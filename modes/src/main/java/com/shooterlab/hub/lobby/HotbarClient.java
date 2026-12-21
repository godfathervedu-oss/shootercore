package com.shooterlab.hub.lobby;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Match hotbar: five slots only. Scrolling and number keys wrap inside slots 1-5, slots 6-9 are greyed out. */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public final class HotbarClient {
    public static final int SLOTS = 5;
    private static boolean on;

    private HotbarClient() {}

    static void set(boolean v) {
        on = v;
        if (!v) {
            com.shooterlab.hub.hud.TeamData.clear();
            com.shooterlab.hub.hud.WarmupClient.reset();
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (!on || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            on = false;
            return;
        }
        Inventory inv = mc.player.getInventory();
        if (inv.selected >= SLOTS) inv.selected = inv.selected == SLOTS ? 0 : SLOTS - 1;
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        on = false;
    }

    @SubscribeEvent
    public static void onHotbar(RenderGuiOverlayEvent.Post e) {
        if (!on || !e.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) return;
        int w = e.getWindow().getGuiScaledWidth();
        int h = e.getWindow().getGuiScaledHeight();
        int x0 = w / 2 - 91 + 1 + SLOTS * 20;
        int x1 = w / 2 + 90;
        e.getGuiGraphics().fill(x0, h - 21, x1, h - 1, 0xEE101010);
    }
}
