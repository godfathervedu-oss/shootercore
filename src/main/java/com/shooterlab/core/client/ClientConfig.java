package com.shooterlab.core.client;

import net.minecraftforge.common.ForgeConfigSpec;

public class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue THIRD_PERSON_FOV;
    public static final ForgeConfigSpec.BooleanValue SPRINT_TOGGLE;
    public static final ForgeConfigSpec.IntValue HOLD_TICKS;
    public static final ForgeConfigSpec.BooleanValue UNIFIED_EPIC, BLOCK_DEFAULT_THIRD, CHUTE_THIRD_PERSON, GUN_VANILLA_ARMS;
    public static final ForgeConfigSpec.BooleanValue PRESET_APPLIED;
    public static final ForgeConfigSpec.ConfigValue<String> SHOULDER_SIDE;
    public static final ForgeConfigSpec.DoubleValue TAC_RUN, TAC_HOLD, TAC_REFILL, TAC_WIDEN, HR_PITCH, HR_X, HR_Y, HR_Z, HR_YAW, HR_ROLL;
    public static final ForgeConfigSpec.BooleanValue TAC_BAR, HR_ON;
    public static final ForgeConfigSpec.IntValue TAC_BAR_Y;
    public static final ForgeConfigSpec.DoubleValue AIM_X_MUL, AIM_Y_MUL, AIM_Z_MUL, AIM_FOV_MUL, TPS_TAC_FOV, TAC_FOV_FIRST, TAC_FOV_THIRD;
    public static final ForgeConfigSpec.BooleanValue SCOPED_AIM_FIRST_PERSON, CHUTE_BODY_VIEW, AUTO_PROFILE, NON_TACZ_GUN_ANIMS;
    public static final ForgeConfigSpec.BooleanValue PERF_APPLIED;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("fov");
        THIRD_PERSON_FOV = b.comment("Field of view used in third person / shoulder view (first person uses the normal Minecraft FOV slider).")
                .defineInRange("thirdPersonFov", 70, 30, 110);
        b.pop();
        b.push("movement");
        SPRINT_TOGGLE = b.comment("true = tap Shift once to sprint and again to stop, false = hold Shift. Double tapping W never sprints.")
                .define("sprintToggleMode", true);
        HOLD_TICKS = b.comment("Ticks the stance key (C) must be held to count as a hold (20 ticks = 1 second).")
                .defineInRange("holdTicksV2", 10, 3, 30);
        b.pop();
        b.push("animation");
        UNIFIED_EPIC = b.comment("Third person uses Epic Fight animations (also with guns); first person stays vanilla/TaCZ.").define("unifiedEpicThirdPerson", true);
        GUN_VANILLA_ARMS = b.comment("Holding a gun in third person: use the vanilla model with TaCZ First-to-Third arms instead of Epic Arsenal poses (needs the optional First-to-Third jar).").define("gunVanillaArms", false);
        b.pop();
        b.push("camera");
        BLOCK_DEFAULT_THIRD = b.comment("Never show Minecraft's default third person; only first person, shoulder view and front view.").define("blockDefaultThirdPerson", true);
        CHUTE_THIRD_PERSON = b.comment("LEGACY (no longer used): switching camera on parachute. Use parachuteBodyView instead.").define("parachuteThirdPerson", false);
        b.pop();
        b.push("aim");
        SCOPED_AIM_FIRST_PERSON = b.comment("Guns with a scope / red dot go to first person when you aim. Guns with iron sights keep the over-the-shoulder (Resident Evil style) aim.")
                .define("scopedAimFirstPerson", true);
        AIM_X_MUL = b.comment("Over-the-shoulder aim: sideways camera offset multiplier (bigger = camera sits further over the shoulder).")
                .defineInRange("aimOffsetXMul", 1.55, 0.5, 3.0);
        AIM_Y_MUL = b.comment("Over-the-shoulder aim: height offset multiplier.")
                .defineInRange("aimOffsetYMul", 1.0, 0.0, 3.0);
        AIM_Z_MUL = b.comment("Over-the-shoulder aim: camera distance multiplier (smaller = camera closer to the player).")
                .defineInRange("aimOffsetZMul", 0.42, 0.1, 1.5);
        AIM_FOV_MUL = b.comment("Over-the-shoulder aim: FOV multiplier while aiming (smaller = more zoom).")
                .defineInRange("aimFovMul", 0.88, 0.5, 1.2);
        b.pop();
        b.push("tacticalSprint");
        TAC_RUN = b.comment("Seconds of tactical sprint from a full bar (Double Time: 3). 0 = never runs out.").defineInRange("runSeconds", 3.0, 0.0, 60.0);
        TAC_HOLD = b.comment("Seconds after it empties before the bar starts refilling (Double Time: 3).").defineInRange("holdSeconds", 3.0, 0.0, 60.0);
        TAC_REFILL = b.comment("Seconds to refill from empty (Double Time: 2.5).").defineInRange("refillSeconds", 2.5, 0.5, 60.0);
        TAC_WIDEN = b.comment("How much wider the view gets while tactical sprinting, first AND third person (Double Time: 0.30 = 30%).").defineInRange("fovWiden", 0.30, 0.0, 1.0);
        TAC_BAR = b.comment("Show the charge bar above the hotbar.").define("showBar", true);
        TAC_BAR_Y = b.comment("Bar height offset in pixels (negative = up).").defineInRange("barY", -35, -400, 400);
        HR_ON = b.comment("First person: lift the gun slightly while tactical sprinting.").define("handPose", true);
        HR_PITCH = b.comment("How far the muzzle tips up, degrees. Starts small: gun mods already play their own run pose.").defineInRange("handPitch", 30.0, 0.0, 90.0);
        HR_X = b.comment("Gun shifts sideways, positive = towards the weapon hand.").defineInRange("handX", 0.0, -1.0, 1.0);
        HR_Y = b.comment("Gun shifts up (positive) or down.").defineInRange("handY", 0.08, -1.0, 1.0);
        HR_Z = b.comment("Gun shifts away (negative) or towards you.").defineInRange("handZ", 0.0, -1.0, 1.0);
        HR_YAW = b.comment("Turns the muzzle inwards, degrees.").defineInRange("handYaw", 10.0, -45.0, 45.0);
        HR_ROLL = b.comment("Cants the gun, degrees.").defineInRange("handRoll", 8.0, -45.0, 45.0);
        b.pop();
        b.push("sprintFov");
        TPS_TAC_FOV = b.comment("Third person widening during a tactical sprint. 1.2 is the value CodArmor uses.")
                .defineInRange("tpsTacSprintWiden", 1.2, 1.0, 1.3);
        SHOULDER_SIDE = b.comment("Side of the screen the character stays on: left or right.")
                .define("characterSide", "left");
        TAC_FOV_FIRST = b.comment("Maximum FOV modifier during a tactical sprint in first person (1.0 = no change).")
                .defineInRange("tacticalSprintFovFirst", 1.03, 1.0, 1.3);
        TAC_FOV_THIRD = b.comment("Maximum FOV modifier during a tactical sprint in third person (1.0 = no change).")
                .defineInRange("tacticalSprintFovThird", 1.01, 1.0, 1.3);
        b.pop();
        b.push("misc");
        CHUTE_BODY_VIEW = b.comment("Parachute / freefall: first person stays first person and shows your animated arms + canopy lines; third person stays third person.")
                .define("parachuteBodyView", true);
        AUTO_PROFILE = b.comment("Run the one-time FPS profiler on launch (costs FPS while it samples; off by default).")
                .define("autoProfile", false);
        NON_TACZ_GUN_ANIMS = b.comment("Give Superb Warfare and other non-TaCZ guns Epic Arsenal third-person animations.")
                .define("nonTaczGunAnimations", true);
        b.pop();
        b.push("internal");
        PRESET_APPLIED = b.define("keyPresetApplied", false);
        PERF_APPLIED = b.define("perfPresetApplied", false);
        b.pop();
        SPEC = b.build();
    }
}
