package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Once per game launch: samples the game for 15 s while a gun is held and 15 s while it is not, writes shootercore-profile.txt. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class AutoProfile {
    private static boolean gunDone, noGunDone, announced;
    private static int gunTicks, noGunTicks, waitEnd;
    private static Class<?> iGun;
    private static boolean init;

    private static boolean holdingGun(LocalPlayer p) {
        if (!init) { init = true; try { iGun = Class.forName("com.tacz.guns.api.item.IGun"); } catch (Throwable t) { iGun = null; } }
        return iGun != null && iGun.isInstance(p.getMainHandItem().getItem());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        try { onTick0(e); } catch (Throwable ignored) { }
    }

    private static void onTick0(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null) return;
        if (Profiler.isRunning()) { waitEnd = 40; return; }
        if (waitEnd > 0) { waitEnd--; if (waitEnd == 0 && gunDone && noGunDone && !announced) {
            announced = true;
            p.displayClientMessage(Component.literal("[Shooter Core] FPS profile saved: shootercore-profile.txt in the game folder - send it to Claude."), false);
        } return; }
        boolean gun = holdingGun(p);
        if (gun) { gunTicks++; noGunTicks = 0; } else { noGunTicks++; gunTicks = 0; }
        if (!gunDone && gunTicks > 100) {
            gunDone = true;
            p.displayClientMessage(Component.literal("[Shooter Core] profiling 15 s with the gun in hand - keep playing normally."), false);
            Profiler.start(15, "GUN IN HAND");
        } else if (!noGunDone && noGunTicks > 100 && gunDone) {
            noGunDone = true;
            p.displayClientMessage(Component.literal("[Shooter Core] profiling 15 s without a gun - keep playing normally."), false);
            Profiler.start(15, "NO GUN");
        }
    }
}
