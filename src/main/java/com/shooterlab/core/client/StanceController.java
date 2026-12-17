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
 * One key (C):
 *   idle / walking : tap = crouch toggle, hold = prone      (prone = ParCool crawl, Epic Fight crawl animations)
 *   running        : tap = slide,         hold = dive       (slide = ParCool slide, Epic Fight slide animation)
 * Slide / crawl are started by pressing ParCool's (unbound) Crawl key from here. The dive is simulated here and shown with
 * Epic Fight's DIVE motion (see MotionBridge). CodArmor is only used for tactical sprint, freefall, parachute, hang, mantle.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class StanceController {
    static boolean prevDown, holdFired, runningAtPress, crouch, proneVirtual, diving, proneFromDive;
    static Vec3 diveHv = Vec3.ZERO;
    private static boolean forced;
    static int held, codPulse, diveTicks, cooldown, shakeTicks, landedTicks = 99, proneGrace;

    private static boolean running(LocalPlayer p) {
        return p.isSprinting() || CodArmorLink.tacSprinting();
    }

    static void reset() {
        forced = false;
        prevDown = holdFired = crouch = proneVirtual = diving = proneFromDive = false;
        held = codPulse = diveTicks = shakeTicks = proneGrace = 0;
        landedTicks = 99;
        diveHv = Vec3.ZERO;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        try { tick0(e); } catch (Throwable ignored) { }
    }

    private static void tick0(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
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

        // synthetic key presses
        KeyMapping cod = CodArmorLink.slideKey();
        if (cod != null) { cod.setDown(codPulse > 0); if (codPulse > 0) codPulse--; }

        KeyMapping crawl = ParcoolLink.crawlKey();
        if (crawl != null) crawl.setDown(proneVirtual);
        if (proneVirtual && mc.options.keyJump.isDown()) proneVirtual = false;
        if (!proneVirtual) proneFromDive = false;
        // one steady pose while prone: otherwise vanilla stands the player up between ParCool's updates and the camera bounces
        if (proneVirtual) { p.setForcedPose(Pose.SWIMMING); forced = true; }
        else if (forced) { p.setForcedPose(null); forced = false; }
        if (CodArmorLink.present() && CodArmorLink.state() == 1) CodArmorLink.blockTacSprint();   // no tactical sprint restart mid-slide
        if (p.isSprinting() && crouch) crouch = false;
        // double-tap-W sprint stays a NORMAL sprint: only Shift sprints may become tactical
        if (p.isSprinting() && !CodArmorLink.tacSprinting() && !SprintController.shiftIntent()) CodArmorLink.blockTacSprint();

        // dolphin dive physics: momentum from your running speed, no air control, lands into prone
        if (diving) {
            diveTicks++;
            Vec3 mv = p.getDeltaMovement();
            if (p.horizontalCollision) diveHv = Vec3.ZERO;
            p.setDeltaMovement(diveHv.x, mv.y, diveHv.z);
            diveHv = diveHv.scale(0.985);
            p.setSprinting(false);
            if (diveTicks > 3 && p.onGround()) { diving = false; shakeTicks = 0; landedTicks = 0; startProne(); proneFromDive = true; }
            else if (diveTicks > 80) diving = false;
        }
        if (!diving && landedTicks < 40) landedTicks++;
    }

    private static void onTap(LocalPlayer p) {
        if (diving) return;
        int st = CodArmorLink.state();
        if (CodArmorLink.present() && (st == 8 || st == 7 || st == 6 || st == 1)) { codPulse = 2; return; } // cut parachute / let go / end slide
        if (runningAtPress) { codPulse = 2; }       // CodArmor slide (original, non-clipping pose)
        else if (proneVirtual) proneVirtual = false;
        else crouch = !crouch;
    }

    private static void onHold(LocalPlayer p) {
        if (proneVirtual) { proneVirtual = false; return; }
        if (runningAtPress) { if (cooldown == 0 && p.onGround()) dive(p); }
        else { crouch = false; startProne(); }
    }

    private static void startProne() { proneVirtual = true; proneGrace = 6; }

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
        double hs = Mth.clamp(sp * 1.45 + 0.24, 0.5, 1.15);
        diveHv = dir.scale(hs);
        p.setSprinting(false);
        p.setDeltaMovement(diveHv.x, 0.42, diveHv.z);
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
