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

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType().isFirstPerson()) return;
        double vanilla = mc.options.fov().get();
        if (vanilla <= 0) return;
        double fov = event.getFOV() * ClientConfig.THIRD_PERSON_FOV.get() / vanilla;
        float b = AimCamera.blend();
        if (b > 0.001F) fov *= Mth.lerp(b, 1.0, ClientConfig.AIM_FOV_MUL.get());
        event.setFOV(fov);
    }

    /** the sprint speed FOV modifier is what made tactical sprint "warp" */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onModifier(ComputeFovModifierEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getPlayer() != mc.player) return;
        boolean tac = CodArmorLink.present() && (CodArmorLink.state() == 2 || CodArmorLink.tacSprinting());
        if (!tac) return;
        boolean first = mc.options.getCameraType().isFirstPerson();
        float cap = (float) (double) (first ? ClientConfig.TAC_FOV_FIRST.get() : ClientConfig.TAC_FOV_THIRD.get());
        if (event.getNewFovModifier() > cap) event.setNewFovModifier(cap);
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
