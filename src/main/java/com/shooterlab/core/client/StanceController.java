package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * One key (C) for crouch / prone / slide / dive, CoD style:
 *  idle or walking: tap = crouch toggle, hold = prone
 *  running:         tap = slide,         hold = dolphin dive
 * Slide and prone are executed by CodArmor's movement system (synthetic key presses);
 * crouch and dive are done here.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class StanceController {
    private static boolean prevDown, holdFired, runningAtPress, crouch, proneVirtual, diving;
    private static int held, pulse, diveTicks, proneGrace, cooldown;

    private static boolean running(LocalPlayer p) {
        return p.isSprinting() || CodArmorLink.tacSprinting();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        KeyMapping slide = CodArmorLink.slideKey();
        if (p == null || mc.screen != null) { prevDown = false; return; }
        if (cooldown > 0) cooldown--;
        boolean down = Keys.STANCE.isDown();
        if (down && !prevDown) { held = 0; holdFired = false; runningAtPress = running(p); }
        if (down) {
            held++;
            if (!holdFired && held >= ClientConfig.HOLD_TICKS.get()) { holdFired = true; onHold(p); }
        }
        if (!down && prevDown && !holdFired) onTap(p);
        prevDown = down;

        // synthetic CodArmor slide key: short pulse for slide, steady hold for prone
        if (slide != null) {
            if (pulse > 0) { slide.setDown(true); pulse--; }
            else slide.setDown(proneVirtual);
        }
        // leave prone when CodArmor leaves its prone state (jump etc.)
        if (proneVirtual) {
            if (proneGrace > 0) proneGrace--;
            else if (CodArmorLink.present() && CodArmorLink.state() != 5) proneVirtual = false;
        }
        // dolphin dive: after landing, go prone
        if (diving) {
            diveTicks++;
            if (diveTicks > 4 && p.onGround()) { diving = false; startProne(); }
            else if (diveTicks > 60) diving = false;
        }
        // sprinting cancels crouch
        if (p.isSprinting() && crouch) crouch = false;
        // Double-tap-W sprint must stay a NORMAL sprint: only Shift-started sprint may become tactical.
        if (p.isSprinting() && !CodArmorLink.tacSprinting() && !SprintController.shiftIntent()) CodArmorLink.blockTacSprint();
    }

    private static void onTap(LocalPlayer p) {
        if (runningAtPress) {
            if (CodArmorLink.present() && CodArmorLink.slideKey() != null) pulse = 2;
        } else if (proneVirtual) {
            proneVirtual = false;
        } else {
            crouch = !crouch;
        }
    }

    private static void onHold(LocalPlayer p) {
        if (proneVirtual) { proneVirtual = false; return; }
        if (runningAtPress && cooldown == 0 && p.onGround()) dive(p);
        else if (!runningAtPress) { crouch = false; startProne(); }
    }

    private static void startProne() {
        if (!CodArmorLink.present()) return;
        proneVirtual = true;
        proneGrace = 6;
    }

    private static void dive(LocalPlayer p) {
        Vec3 look = p.getLookAngle();
        Vec3 h = new Vec3(look.x, 0, look.z);
        h = h.lengthSqr() < 1.0E-4 ? Vec3.ZERO : h.normalize();
        p.setSprinting(false);
        p.setDeltaMovement(h.x * 0.6, 0.38, h.z * 0.6);
        diving = true;
        diveTicks = 0;
        cooldown = 30;
        crouch = false;
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent e) {
        if (!(e.getEntity() instanceof LocalPlayer p) || !crouch) return;
        Input in = e.getInput();
        in.shiftKeyDown = true;
        float slow = Mth.clamp(0.3F + EnchantmentHelper.getSneakingSpeedBonus(p), 0.0F, 1.0F);
        in.leftImpulse *= slow;
        in.forwardImpulse *= slow;
    }
}
