package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Third person: the FOV is the third-person slider, widened by Shooter Core's own sprint factors (nothing from any other mod,
 * including CodArmor's tactical sprint, ParCool or Epic Fight, can change it). The factors copy CodArmor's first-person effect:
 * tactical sprint x1.20, slide x1.13, normal sprint x1.08, eased in and out. First person is never touched.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class FovHandler {
    private static float factor = 1.0F, prev = 1.0F;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        LocalPlayer p = Minecraft.getInstance().player;
        prev = factor;
        float target = 1.0F;
        if (p != null) {
            int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
            float pct = ClientConfig.SPRINT_FOV_SCALE.get() / 100.0F;
            if (st == 1) target = 1.0F + 0.13F * pct;
            else if (CodArmorLink.tacSprinting() || st == 2) target = 1.0F + 0.20F * pct;
            else if (p.isSprinting()) target = 1.0F + 0.08F * pct;
        }
        factor += (target - factor) * 0.22F;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType().isFirstPerson() || CameraController.chuteFirst) return;   // parachute camera keeps the first-person FOV
        float f = Mth.lerp((float) event.getPartialTick(), prev, factor);
        event.setFOV(ClientConfig.THIRD_PERSON_FOV.get() * f);
    }
}
