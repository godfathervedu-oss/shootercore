package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;

/** ParCool's whole-body animations only play in normal movement; slide / prone / dive / parachute / mantle belong to CodArmor. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class AnimationArbiter {
    private static Object enable;
    private static Method get, set;
    private static boolean init, ok, userPref, current;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!init) {
            init = true;
            try {
                Class<?> b = Class.forName("com.alrex.parcool.config.ParCoolConfig$Client$Booleans");
                enable = b.getField("EnableAnimation").get(null);
                get = b.getMethod("get");
                set = b.getMethod("set", Boolean.class);
                userPref = (Boolean) get.invoke(enable);
                current = userPref;
                ok = true;
            } catch (Throwable t) { ok = false; }
        }
        if (!ok || !userPref) return;
        boolean want = CodArmorLink.state() == 0 && !StanceController.diving && !StanceController.proneVirtual;
        if (want != current) {
            try { set.invoke(enable, want); current = want; } catch (Throwable ignored) { }
        }
    }
}
