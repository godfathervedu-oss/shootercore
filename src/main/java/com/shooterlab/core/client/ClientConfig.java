package com.shooterlab.core.client;

import net.minecraftforge.common.ForgeConfigSpec;

public class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue THIRD_PERSON_FOV;
    public static final ForgeConfigSpec.BooleanValue SPRINT_TOGGLE;
    public static final ForgeConfigSpec.IntValue HOLD_TICKS;
    public static final ForgeConfigSpec.BooleanValue UNIFIED_EPIC, BLOCK_DEFAULT_THIRD, CHUTE_THIRD_PERSON, GUN_VANILLA_ARMS;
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
        b.push("animation");
        UNIFIED_EPIC = b.comment("Third person uses Epic Fight animations (also with guns); first person stays vanilla/TaCZ.").define("unifiedEpicThirdPerson", true);
        GUN_VANILLA_ARMS = b.comment("Holding a gun in third person: use the vanilla model with TaCZ First-to-Third arms instead of Epic Arsenal poses (needs the optional First-to-Third jar).").define("gunVanillaArms", false);
        b.pop();
        b.push("camera");
        BLOCK_DEFAULT_THIRD = b.comment("Never show Minecraft's default third person; only first person, shoulder view and front view.").define("blockDefaultThirdPerson", true);
        CHUTE_THIRD_PERSON = b.comment("Switch to shoulder view while freefalling / parachuting.").define("parachuteThirdPerson", true);
        b.pop();
        b.push("internal");
        PRESET_APPLIED = b.define("keyPresetApplied", false);
        PERF_APPLIED = b.define("perfPresetApplied", false);
        b.pop();
        SPEC = b.build();
    }
}
