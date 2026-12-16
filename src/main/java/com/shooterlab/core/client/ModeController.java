package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Single owner of Epic Fight's mode:
 *  third person -> Epic Fight mode (Epic Fight / Epic ParCool / Epic Arsenal animations, bendable joints)
 *  first person holding a TaCZ gun -> vanilla mode (TaCZ's own first-person gun animations)
 * Nothing else may switch the mode (the Epic-TaCZ compat tick is switched off).
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class ModeController {
    private static Class<?> iGun;
    private static boolean init;
    private static int cooldown;

    static boolean holdingGun(LocalPlayer p) {
        if (!init) { init = true; try { iGun = Class.forName("com.tacz.guns.api.item.IGun"); } catch (Throwable t) { iGun = null; } }
        return iGun != null && iGun.isInstance(p.getMainHandItem().getItem());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !ClientConfig.UNIFIED_EPIC.get() || !EpicLink.present()) return;
        if (cooldown > 0) { cooldown--; return; }
        boolean first = mc.options.getCameraType().isFirstPerson();
        boolean gun = holdingGun(p) || GunStyleMap.isGunClass(p.getMainHandItem().getItem().getClass());
        boolean wantEpic = !(first && gun) && !(gun && ClientConfig.GUN_VANILLA_ARMS.get());
        if (wantEpic != EpicLink.isEpic()) { EpicLink.setEpic(wantEpic); cooldown = 6; }
    }
}
