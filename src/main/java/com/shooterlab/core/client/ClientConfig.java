package com.shooterlab.core.client;

import net.minecraftforge.common.ForgeConfigSpec;

public class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue THIRD_PERSON_FOV;
    public static final ForgeConfigSpec.BooleanValue SPRINT_TOGGLE;
    public static final ForgeConfigSpec.IntValue HOLD_TICKS;
    public static final ForgeConfigSpec.BooleanValue UNIFIED_EPIC, BLOCK_DEFAULT_THIRD, CHUTE_THIRD_PERSON, GUN_VANILLA_ARMS;
    public static final ForgeConfigSpec.BooleanValue PRESET_APPLIED;
    public static final ForgeConfigSpec.ConfigValue<String> TPS_SPRINT_ANIM, SHOULDER_SIDE;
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
        SPRINT_TOGGLE = b.comment("false = hold Shift for tactical sprint, true = tap Shift to toggle it.")
                .define("sprintToggle", false);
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
        b.push("sprintFov");
        TPS_TAC_FOV = b.comment("Third person widening during a tactical sprint. 1.2 is the value CodArmor uses.")
                .defineInRange("tpsTacSprintWiden", 1.2, 1.0, 1.3);
        TPS_SPRINT_ANIM = b.comment("Epic Fight animation shown during a third person tactical sprint.")
                .define("tpsSprintAnimation", "epicparcool:biped/fast_run");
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
