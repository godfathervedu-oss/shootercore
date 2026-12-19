package com.shooterlab.core.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Two separate sprints. Double tapping W = the normal vanilla sprint (normal run animation, nothing of ours).
 * Shift (tap = on / tap = off, or hold) = the TACTICAL sprint, one state for first and third person. CodArmor's own trigger is patched out (tools/patch); we start
 * and stop its engine, so its first person hand animation, speed and energy are unchanged. Third person shows the R run.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class SprintController {
    private static boolean prev, toggled, intent;

    public static boolean shiftIntent() { return intent; }

    /** the charge bar ran empty: walk until it is back */
    static void forceStop(LocalPlayer p) {
        toggled = false;
        intent = false;
        CodArmorLink.stopTac(p);
        p.setSprinting(false);
    }

    /** after a slide: go back to running if you were running */
    static void resume(boolean running) {
        toggled = false;
        intent = false;
        resumeTicks = running ? 8 : 0;      // running before = a plain run after; walking stays walking; never the tactical sprint
    }

    private static int resumeTicks;
    private static boolean touchDown;

    /** Touch HUD: the tactical sprint button, same as holding / tapping Shift */
    public static void touchPress(boolean down) { touchDown = down; }

    private static boolean physicalDown(Minecraft mc, KeyMapping km) {
        InputConstants.Key key = km.getKey();
        long window = mc.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.KEYSYM) return InputConstants.isKeyDown(window, key.getValue());
        if (key.getType() == InputConstants.Type.MOUSE) return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        return km.isDown();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null) { prev = false; intent = false; return; }
        KeyMapping sprintKey = mc.options.keySprint;
        boolean physical = physicalDown(mc, sprintKey) || touchDown;
        sprintKey.setDown(false);                                   // Shift never starts a plain sprint, only the tactical one
        if (StanceController.sliding) { prev = physical; return; }  // a slide freezes the state, it is restored afterwards

        if (resumeTicks > 0 && !StanceController.diving && !StanceController.proneVirtual) {
            resumeTicks--;
            if (p.input.hasForwardImpulse()) { p.setSprinting(true); resumeTicks = 0; }
        }
        boolean toggleMode = ClientConfig.SPRINT_TOGGLE.get();
        boolean moving = p.input.hasForwardImpulse();
        if (toggleMode) {
            if (physical && !prev) toggled = !toggled;
            if (toggled && !moving) toggled = false;                // stop moving = off
            intent = toggled;
        } else {
            toggled = false;
            intent = physical;
        }
        prev = physical;

        int st = CodArmorLink.present() ? CodArmorLink.state() : 0;
        boolean chute = st == 7 || st == 8;
        boolean blocked = p.isUsingItem() || mc.options.keyUse.isDown() || mc.options.keyAttack.isDown()
                || p.isInWater() || p.isPassenger() || StanceController.diving || StanceController.proneVirtual || chute;
        boolean tac = CodArmorLink.tacSprinting();
        if (intent && moving && !blocked) {
            if (!tac) {
                if (TacSprint.canStart()) CodArmorLink.startTac(p);
                else { toggled = false; intent = false; }           // out of breath: walk until it recharges
            }
        } else if (tac) {
            CodArmorLink.stopTac(p);
            if (!intent || blocked) p.setSprinting(false);          // switching it off walks, it never turns into a plain sprint
        }
    }
}
