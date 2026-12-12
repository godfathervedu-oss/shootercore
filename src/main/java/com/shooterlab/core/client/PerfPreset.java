package com.shooterlab.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.ParticleStatus;

/** One-time lighter default settings for phones; change them later in Video Settings, they are not forced again. */
public class PerfPreset {
    public static void applyOnce() {
        if (ClientConfig.PERF_APPLIED.get()) return;
        Minecraft mc = Minecraft.getInstance();
        Options o = mc.options;
        try {
            o.renderDistance().set(8);
            o.simulationDistance().set(6);
            o.entityDistanceScaling().set(0.75);
            o.cloudStatus().set(CloudStatus.OFF);
            o.particles().set(ParticleStatus.DECREASED);
            o.entityShadows().set(false);
            o.biomeBlendRadius().set(1);
            o.ambientOcclusion().set(net.minecraft.client.AmbientOcclusionStatus.OFF);
            o.save();
        } catch (Throwable ignored) { }
        ClientConfig.PERF_APPLIED.set(true);
        ClientConfig.SPEC.save();
    }
}
