package com.shooterlab.hub;

import net.minecraftforge.fml.common.Mod;

@Mod(ShooterHub.MODID)
public class ShooterHub {
    public static final String MODID = "shooterhub";
    public static final String VERSION = "0.1.0";
    public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    public ShooterHub() {
        LOGGER.info("Shooter Hub {} loaded", VERSION);
    }
}
