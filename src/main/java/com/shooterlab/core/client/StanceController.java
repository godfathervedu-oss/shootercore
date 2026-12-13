package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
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
    private static Vec3 diveHv = Vec3.ZERO;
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
        while (Keys.PRONE_DIVE.consumeClick()) {
            if (diving) continue;
            int st0 = CodArmorLink.state();
            if (running(p) && cooldown == 0 && p.onGround()) dive(p);
            else if (proneVirtual) proneVirtual = false;
            else if (st0 != 8 && st0 != 7) { crouch = false; startProne(); }
        }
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
            Vec3 mv = p.getDeltaMovement();
            if (p.horizontalCollision) diveHv = Vec3.ZERO;
            p.setDeltaMovement(diveHv.x, mv.y, diveHv.z);
            diveHv = diveHv.scale(0.985);
            p.setSprinting(false);
            if (diveTicks > 3 && p.onGround()) { diving = false; p.setForcedPose(null); startProne(); }
            else if (diveTicks > 80) { diving = false; p.setForcedPose(null); }
        }
        // sprinting cancels crouch
        if (p.isSprinting() && crouch) crouch = false;
        // Double-tap-W sprint must stay a NORMAL sprint: only Shift-started sprint may become tactical.
        if (p.isSprinting() && !CodArmorLink.tacSprinting() && !SprintController.shiftIntent()) CodArmorLink.blockTacSprint();
    }

    private static void onTap(LocalPlayer p) {
        if (diving) return;
        int st = CodArmorLink.state();
        if (CodArmorLink.present() && (st == 8 || st == 7 || st == 6 || st == 1)) { pulse = 2; return; } // cut parachute / let go / end slide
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
        Vec3 mv = p.getDeltaMovement();
        double sp = Math.sqrt(mv.x * mv.x + mv.z * mv.z);
        Vec3 dir;
        if (sp > 0.05) dir = new Vec3(mv.x / sp, 0, mv.z / sp);
        else {
            Vec3 look = p.getLookAngle();
            dir = new Vec3(look.x, 0, look.z);
            dir = dir.lengthSqr() < 1.0E-4 ? Vec3.ZERO : dir.normalize();
        }
        double hs = Mth.clamp(sp * 1.45 + 0.24, 0.5, 1.15); // faster run (tactical sprint) = longer dive
        diveHv = dir.scale(hs);
        p.setSprinting(false);
        p.setDeltaMovement(diveHv.x, 0.42, diveHv.z);
        p.setForcedPose(Pose.SWIMMING);
        diving = true;
        diveTicks = 0;
        cooldown = 30;
        crouch = false;
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent e) {
        if (!(e.getEntity() instanceof LocalPlayer p)) return;
        Input in = e.getInput();
        if (diving) { in.forwardImpulse = 0; in.leftImpulse = 0; in.jumping = false; in.shiftKeyDown = false; return; }
        if (!crouch) return;
        in.shiftKeyDown = true;
        float slow = Mth.clamp(0.3F + EnchantmentHelper.getSneakingSpeedBonus(p), 0.0F, 1.0F);
        in.leftImpulse *= slow;
        in.forwardImpulse *= slow;
    }
}
