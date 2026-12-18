package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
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

    private static float tacBlend, tacBlendOld;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        tacBlendOld = tacBlend;
        tacBlend = Mth.clamp(tacBlend + (TpsSprint.wanted() ? 0.2F : -0.2F), 0.0F, 1.0F);
    }

    /** registered at load complete, so it runs after every other mod's FOV listener */
    static void onFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !event.usedConfiguredFov()) return;
        if (mc.options.getCameraType().isFirstPerson()) {
            int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
            double base = mc.options.fov().get();
            // freefall / parachute: never narrower than the normal first person FOV (aiming still zooms)
            if ((st == 7 || st == 8) && event.getFOV() < base && !CameraController.aiming(mc.player) && !mc.player.isScoping())
                event.setFOV(base);
            return;
        }
        // third person: nothing from vanilla or other mods, only our base, tactical sprint widening and aim zoom
        double fov = ClientConfig.THIRD_PERSON_FOV.get();
        float t = Mth.lerp((float) event.getPartialTick(), tacBlendOld, tacBlend);
        fov *= Mth.lerp(t, 1.0, ClientConfig.TPS_TAC_FOV.get());
        float aim = AimCamera.blend();
        if (aim > 0.001F) fov *= Mth.lerp(aim, 1.0, ClientConfig.AIM_FOV_MUL.get());
        event.setFOV(fov);
    }

    /** the sprint speed FOV modifier is what made tactical sprint "warp" */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onModifier(ComputeFovModifierEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getPlayer() != mc.player) return;
        boolean tac = CodArmorLink.present() && (CodArmorLink.state() == 2 || CodArmorLink.tacSprinting());
        if (!mc.options.getCameraType().isFirstPerson()) return;
        if (!tac) {   // no second kind of sprint: nothing but the tactical sprint may widen the view
            if (mc.player.isSprinting()) event.setNewFovModifier(1.0F);
            return;
        }
        float cap = (float) (double) ClientConfig.TAC_FOV_FIRST.get();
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
