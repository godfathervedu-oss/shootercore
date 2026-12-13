package com.shooterlab.core.client;

import net.minecraftforge.common.ForgeConfigSpec;

public class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue THIRD_PERSON_FOV;
    public static final ForgeConfigSpec.BooleanValue SPRINT_TOGGLE;
    public static final ForgeConfigSpec.IntValue HOLD_TICKS;
    public static final ForgeConfigSpec.IntValue HAND_HEIGHT, HAND_SPREAD, HAND_TILT;
    public static final ForgeConfigSpec.BooleanValue PRESET_APPLIED;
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
        b.push("parachuteHands");
        HAND_HEIGHT = b.comment("First-person parachute hands: height (percent of a block)").defineInRange("height2", 8, -100, 200);
        HAND_SPREAD = b.comment("First-person parachute hands: spread").defineInRange("spread2", -30, -80, 100);
        HAND_TILT = b.comment("First-person parachute hands: tilt degrees").defineInRange("tilt2", 0, -80, 80);
        b.pop();
        b.push("internal");
        PRESET_APPLIED = b.define("keyPresetApplied", false);
        PERF_APPLIED = b.define("perfPresetApplied", false);
        b.pop();
        SPEC = b.build();
    }
}
