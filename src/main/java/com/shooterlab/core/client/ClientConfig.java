package com.shooterlab.core.client;

import net.minecraftforge.common.ForgeConfigSpec;

public class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue THIRD_PERSON_FOV;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("fov");
        THIRD_PERSON_FOV = b.comment("Field of view used in third person (first person uses the normal Minecraft FOV slider).")
                .defineInRange("thirdPersonFov", 70, 30, 110);
        b.pop();
        SPEC = b.build();
    }
}
