package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.util.Mth;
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
 *   running        : tap = slide,         hold = dive       (slide = simulated here, Epic ParCool slide animation)
 * Prone is ParCool's crawl, started by pressing ParCool's (unbound) Crawl key from here. Slide and dive are simulated here and
 * shown with Epic Fight motions (see MotionBridge). CodArmor is only used for tactical sprint, freefall, parachute, hang, mantle.
 */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class StanceController {
    private static boolean forced;
    static boolean prevDown, holdFired, runningAtPress, crouch, proneVirtual, proneFromDive, diving, sliding;
    static boolean slideWasRunning, runBefore;
    static int slideMax = 36;

    /** the stance (slide / dive / prone) ends: go back to the run you were in, or keep walking */
    static void leaveStance() {
        if (runBefore) SprintController.resume(true);
        runBefore = false;
    }
    static Vec3 diveHv = Vec3.ZERO, slideHv = Vec3.ZERO;
    static int held, codPulse, crawlPulse, diveTicks, cooldown, shakeTicks, landedTicks, slideTicks, slideAir, slideCooldown;

    private static boolean running(LocalPlayer p) {
        return p.isSprinting() || CodArmorLink.tacSprinting();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null) { prevDown = false; return; }
        if (cooldown > 0) cooldown--;
        if (slideCooldown > 0) slideCooldown--;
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
        if (crawl != null) { crawl.setDown(crawlPulse > 0 || proneVirtual); if (crawlPulse > 0) crawlPulse--; }

        if (proneVirtual && mc.options.keyJump.isDown()) { proneVirtual = false; leaveStance(); }
        if (p.isSprinting() && crouch) crouch = false;
        // double-tap-W sprint stays a NORMAL sprint: only Shift sprints may become tactical
        if (p.isSprinting() && !CodArmorLink.tacSprinting() && !SprintController.shiftIntent()) CodArmorLink.blockTacSprint();

        // slide: momentum from your running speed that fades out, ends standing
        // one steady pose: otherwise vanilla stands the player up between ParCool's updates and the camera bounces
        holdPose(p);
        if (sliding) {
            CodArmorLink.blockTacSprint();   // keeps tactical sprint from restarting mid-slide
            slideTicks++;
            Vec3 mv = p.getDeltaMovement();
            if (p.horizontalCollision) slideHv = Vec3.ZERO;
            p.setDeltaMovement(slideHv.x, mv.y, slideHv.z);
            slideHv = slideHv.scale(slideTicks < slideMax * 0.55 ? 0.992 : 0.91);   // holds its speed first, then brakes
            p.setSprinting(false);
            slideAir = p.onGround() ? 0 : slideAir + 1;
            double sp = Math.sqrt(slideHv.x * slideHv.x + slideHv.z * slideHv.z);
            if (slideTicks > slideMax || sp < 0.10 || slideAir > 4 || p.isInWater()) endSlide();
        }

        // dolphin dive physics: momentum from your running speed, no air control, goes flat at the top and lands prone
        if (diving) {
            diveTicks++;
            if (diveTicks == 3) proneVirtual = true; // ParCool crawl in the air: low hitbox + low camera, no standing pose on landing
            Vec3 mv = p.getDeltaMovement();
            if (p.horizontalCollision) diveHv = Vec3.ZERO;
            p.setDeltaMovement(diveHv.x, mv.y, diveHv.z);
            diveHv = diveHv.scale(0.985);
            p.setSprinting(false);
            if (diveTicks > 3 && p.onGround()) { diving = false; shakeTicks = 5; landedTicks = 0; startProne(); proneFromDive = true;
                p.setDeltaMovement(0, mv.y, 0); }   // stop where you touch down
            else if (diveTicks > 80) diving = false;
        }
        if (!diving && landedTicks < 40) landedTicks++;
        if (!proneVirtual) proneFromDive = false;
    }

    private static void onTap(LocalPlayer p) {
        if (diving || sliding) { if (sliding) endSlide(); return; }
        int st = CodArmorLink.state();
        if (CodArmorLink.present() && (st == 8 || st == 7 || st == 6 || st == 1)) { codPulse = 2; return; } // cut parachute / let go / end slide
        if (runningAtPress) { if (slideCooldown == 0 && p.onGround() && !p.isInWater()) startSlide(p); }
        else if (proneVirtual) { proneVirtual = false; leaveStance(); }
        else crouch = !crouch;
    }

    private static void onHold(LocalPlayer p) {
        if (sliding) { endSlide(); return; }
        if (proneVirtual) { proneVirtual = false; leaveStance(); return; }
        if (runningAtPress) { if (cooldown == 0 && p.onGround()) { runBefore = true; dive(p); } }
        else { crouch = false; runBefore = false; startProne(); }
    }

    private static void startProne() { proneVirtual = true; }

    private static void startSlide(LocalPlayer p) {
        Vec3 mv = p.getDeltaMovement();
        double sp = Math.sqrt(mv.x * mv.x + mv.z * mv.z);
        Vec3 dir;
        if (sp > 0.05) dir = new Vec3(mv.x / sp, 0, mv.z / sp);
        else {
            Vec3 look = p.getLookAngle();
            dir = new Vec3(look.x, 0, look.z);
            dir = dir.lengthSqr() < 1.0E-4 ? Vec3.ZERO : dir.normalize();
        }
        slideWasRunning = p.isSprinting() || SprintController.shiftIntent() || (CodArmorLink.present() && CodArmorLink.tacSprinting());
        double fast = ClientConfig.SLIDE_SPEED.get();
        double hs = Mth.clamp((sp * 2.4 + 0.12) * fast, 0.45, 1.3);   // walk = short, run = long, tactical sprint = longest
        slideMax = (int) (Mth.clamp(16 + sp * 60, 18, 40) * ClientConfig.SLIDE_LENGTH.get());
        slideHv = dir.scale(hs);
        sliding = true;
        slideTicks = 0;
        slideAir = 0;
        crouch = false;
        proneVirtual = true;          // small hitbox + low camera (ParCool crawl pose)
        CodArmorLink.stopTac(p);
        p.setSprinting(false);
        CodArmorLink.blockTacSprint();
    }

    /** the lying pose is kept by us alone: forced, and set again if ParCool / vanilla cleared it */
    static void holdPose(LocalPlayer p) {
        if (proneVirtual) {
            p.setForcedPose(Pose.SWIMMING);
            if (p.getPose() != Pose.SWIMMING) p.setPose(Pose.SWIMMING);
            forced = true;
        } else if (forced) {
            p.setForcedPose(null);
            forced = false;
        }
    }

    @SubscribeEvent
    public static void everyFrame(TickEvent.RenderTickEvent e) {
        var p = Minecraft.getInstance().player;
        if (p != null && e.phase == TickEvent.Phase.START && proneVirtual) holdPose(p);
    }

    @SubscribeEvent
    public static void afterTick(TickEvent.ClientTickEvent e) {
        var p = Minecraft.getInstance().player;
        if (p != null && e.phase == TickEvent.Phase.END && proneVirtual) holdPose(p);
    }

    static void endSlide() {
        if (!sliding) return;
        sliding = false;
        slideCooldown = 12;
        proneVirtual = false;         // a slide ends standing (hold C afterwards for prone)
        runBefore = slideWasRunning;
        leaveStance();                // running before = running after, walking = walking (never tactical)
    }

    /** logout / world change: never carry a state into the next world */
    static void reset() {
        diving = false; sliding = false; proneVirtual = false; proneFromDive = false; runBefore = false; crouch = false; prevDown = false; holdFired = false;
        diveHv = Vec3.ZERO; slideHv = Vec3.ZERO; shakeTicks = 0; codPulse = 0; crawlPulse = 0;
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
        double hs = Mth.clamp(sp * 1.45 + 0.24, 0.5, 1.15);
        diveHv = dir.scale(hs);
        p.setSprinting(false);
        p.setDeltaMovement(diveHv.x, 0.46, diveHv.z);   // a little more air time so the body gets flat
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
        if (sliding) { if (in.jumping) endSlide(); in.forwardImpulse = 0; in.leftImpulse = 0; in.shiftKeyDown = false; return; }
        if (!crouch) return;
        in.shiftKeyDown = true;
        float slow = Mth.clamp(0.3F + EnchantmentHelper.getSneakingSpeedBonus(p), 0.0F, 1.0F);
        in.leftImpulse *= slow;
        in.forwardImpulse *= slow;
    }
}
