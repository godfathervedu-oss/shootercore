package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Single owner of Epic Fight's mode.
 *  EPIC (Epic Fight / Epic ParCool / Epic Arsenal animations): ordinary movement and tactical sprint in third person.
 *  VANILLA (original animation + hitbox match): first person with a gun, and every CodArmor movement state
 *          (slide, prone, dolphin dive, mantle, hang, freefall, parachute), because those poses were made for the vanilla model.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class ModeController {
    private static int cooldown;

    static boolean holdingGun(LocalPlayer p) { return ScopeUtil.holdingGun(p); }

    static boolean movementOwnsPose() {
        int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
        return st == 1 || st == 7 || st == 8;   // slide and freefall/parachute keep CodArmor's original poses
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        try { tick0(e); } catch (Throwable ignored) { }
    }

    private static void tick0(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !ClientConfig.UNIFIED_EPIC.get() || !EpicLink.present()) return;
        if (cooldown > 0) { cooldown--; return; }
        boolean movement = movementOwnsPose();
        boolean gun = holdingGun(p);
        boolean first = mc.options.getCameraType().isFirstPerson();
        boolean wantEpic = !movement && !(first && gun) && !(gun && ClientConfig.GUN_VANILLA_ARMS.get());
        if (wantEpic != EpicLink.isEpic()) {
            String view = CameraController.current();
            EpicLink.setEpic(wantEpic);
            CameraController.set(view);                 // Epic Fight changes the camera on a mode switch: put it back at once
            CameraController.suspend = 12;              // and do not fight other camera changes for a moment
            cooldown = movement ? 1 : 8;
        }
    }
}
