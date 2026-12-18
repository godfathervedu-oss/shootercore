package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Shift = sprint key. Hold (default) or click-to-toggle. Only Shift sprints may become tactical sprints. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class SprintController {
    private static boolean prev, toggled, intent;

    public static boolean shiftIntent() { return intent; }

    /** after a slide: go back to running if you were running */
    static void resume(boolean running) {
        toggled = running;
        intent = running;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && running && p.input.hasForwardImpulse()) p.setSprinting(true);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) { prev = false; intent = false; return; }
        KeyMapping sprint = mc.options.keySprint;
        boolean physical = sprint.isDown();
        if (StanceController.sliding) { prev = physical; return; }   // a slide freezes the state, it is restored afterwards
        if (ClientConfig.SPRINT_TOGGLE.get()) {
            if (physical && !prev) toggled = !toggled;
            if (toggled && !mc.player.input.hasForwardImpulse()) toggled = false;
            if (toggled) sprint.setDown(true);
            intent = toggled;
        } else {
            toggled = false;
            intent = physical;
        }
        // sprint only ever comes from the Shift key: double tapping W is switched off
        if (!intent && mc.player.isSprinting() && !StanceController.diving && !StanceController.proneVirtual
                && !(CodArmorLink.present() && (CodArmorLink.state() == 7 || CodArmorLink.state() == 8)))
            mc.player.setSprinting(false);
        prev = physical;
    }
}
