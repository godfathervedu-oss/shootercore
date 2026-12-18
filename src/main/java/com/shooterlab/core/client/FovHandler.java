package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;

/**
 * FOV rules:
 *  - third person / shoulder view has its own FOV slider
 *  - tactical sprint only nudges the FOV (capped modifier, separate caps for first / third person)
 *  - Epic ParCool Momentum's fast-run FOV boost + radial stretch (which stacked on top of the sprint FOV) are zeroed
 *  - over-the-shoulder aim zooms a little
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class FovHandler {

    static void onFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !event.usedConfiguredFov()) return;
        if (mc.options.getCameraType().isFirstPerson()) {
            int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
            double base = mc.options.fov().get();
            // freefall / parachute: never narrower than the normal first person FOV (aiming still zooms)
            if ((st == 7 || st == 8) && event.getFOV() < base && !CameraController.aiming(mc.player) && !mc.player.isScoping())
                event.setFOV(base);
            float w = TacSprint.widen((float) event.getPartialTick());
            if (w > 0.001F) {   // tactical sprint: a width above your own FOV setting, whatever the sprint speed did to it
                float k = TacSprint.blend > 0.001F ? Mth.clamp(Mth.lerp((float) event.getPartialTick(), TacSprint.blendOld, TacSprint.blend), 0F, 1F) : 0F;
                event.setFOV(Mth.lerp(k, event.getFOV(), base * (1.0 + (double) ClientConfig.TAC_WIDEN.get())));
            }
            return;
        }
        // third person: nothing from vanilla or other mods, only our base, tactical sprint widening and aim zoom
        double fov = ClientConfig.THIRD_PERSON_FOV.get();
        fov *= 1.0 + TacSprint.widen((float) event.getPartialTick());
        float aim = AimCamera.blend();
        if (aim > 0.001F) fov *= Mth.lerp(aim, 1.0, ClientConfig.AIM_FOV_MUL.get());
        event.setFOV(fov);
    }

    /** the sprint speed FOV modifier is what made tactical sprint "warp" */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onModifier(ComputeFovModifierEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getPlayer() != mc.player) return;
        if (!mc.options.getCameraType().isFirstPerson()) return;
        if (TacSprint.active || TacSprint.blend > 0.001F) event.setNewFovModifier(1.0F);   // the width above replaces the speed widening
    }

    private static void zero(String field) {
        try {
            Field f = Class.forName("dev.spake404.epm.config.EPMConfig").getDeclaredField(field);
            f.setAccessible(true);
            Object v = f.get(null);
            v.getClass().getMethod("set", Object.class).invoke(v, 0.0D);
        } catch (Throwable ignored) { }
    }

    static void setup() {
        zero("FAST_RUN_CAMERA_FOV_BOOST_DEGREES");
        zero("FAST_RUN_CAMERA_RADIAL_STRETCH_STRENGTH");
        zero("FAST_RUN_CAMERA_WARP_STRENGTH");
    }
}
