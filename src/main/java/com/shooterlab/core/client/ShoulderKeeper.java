package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;

/**
 * After aiming down sights, other mods (Epic Arsenal, TaCZ Addon, Epic Fight) put the camera back to NORMAL third person.
 * This remembers that you were in Shoulder Surfing view before aiming and puts it back, whoever changed it.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class ShoulderKeeper {
    private static boolean lastShoulder, restore, prevAim;
    private static int pendingTicks, stableTicks;

    private static Method opFrom, isAim, ssGet, ssChange, perspCurrent;
    private static Class<?> perspClass;
    private static boolean init, ok;

    private static void init() {
        if (init) return;
        init = true;
        try {
            Class<?> op = Class.forName("com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator");
            opFrom = op.getMethod("fromLocalPlayer", net.minecraft.client.player.LocalPlayer.class);
            isAim = op.getMethod("isAim");
            Class<?> ss = Class.forName("com.github.exopandora.shouldersurfing.api.client.ShoulderSurfing");
            ssGet = ss.getMethod("getInstance");
            perspClass = Class.forName("com.github.exopandora.shouldersurfing.api.model.Perspective");
            perspCurrent = perspClass.getMethod("current");
            ssChange = Class.forName("com.github.exopandora.shouldersurfing.api.client.IShoulderSurfing").getMethod("changePerspective", perspClass);
            ok = true;
        } catch (Throwable t) {
            ok = false;
        }
    }

    private static boolean aiming(net.minecraft.client.player.LocalPlayer p) {
        try { return (Boolean) isAim.invoke(opFrom.invoke(null, p)); } catch (Throwable t) { return false; }
    }

    private static String current() {
        try { return String.valueOf(perspCurrent.invoke(null)); } catch (Throwable t) { return ""; }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setShoulder() {
        try { ssChange.invoke(ssGet.invoke(null), Enum.valueOf((Class<Enum>) perspClass, "SHOULDER_SURFING")); } catch (Throwable ignored) { }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        init();
        if (!ok) return;
        boolean aim = aiming(mc.player);
        String cur = current();
        if (aim && !prevAim) { restore = lastShoulder; pendingTicks = 0; stableTicks = 0; }
        if (!aim && prevAim && restore) { pendingTicks = 1; stableTicks = 0; }
        if (!aim && pendingTicks == 0) lastShoulder = cur.equals("SHOULDER_SURFING");
        if (!aim && pendingTicks > 0) {
            pendingTicks++;
            if (!cur.equals("SHOULDER_SURFING")) { setShoulder(); stableTicks = 0; }
            else stableTicks++;
            if (stableTicks >= 12 || pendingTicks > 60) { pendingTicks = 0; restore = false; lastShoulder = true; }
        }
        if (aim) pendingTicks = 0;
        prevAim = aim;
    }
}
