package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;

/** One key: first person <-> shoulder view (Shoulder Surfing). Works through reflection. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class ShoulderToggle {
    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        while (Keys.SHOULDER.consumeClick()) {
            if (mc.player == null) continue;
            toggle();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void toggle() {
        try {
            Class<?> ss = Class.forName("com.github.exopandora.shouldersurfing.api.client.ShoulderSurfing");
            Object inst = ss.getMethod("getInstance").invoke(null);
            Class<?> persp = Class.forName("com.github.exopandora.shouldersurfing.api.model.Perspective");
            Object cur = persp.getMethod("current").invoke(null);
            Object target = Enum.valueOf((Class<Enum>) persp, cur.toString().equals("SHOULDER_SURFING") ? "FIRST_PERSON" : "SHOULDER_SURFING");
            Method change = Class.forName("com.github.exopandora.shouldersurfing.api.client.IShoulderSurfing").getMethod("changePerspective", persp);
            change.invoke(inst, target);
        } catch (Throwable t) {
            // Shoulder Surfing missing: fall back to vanilla F5 cycle
            Minecraft mc = Minecraft.getInstance();
            mc.options.setCameraType(mc.options.getCameraType().cycle());
        }
    }
}
