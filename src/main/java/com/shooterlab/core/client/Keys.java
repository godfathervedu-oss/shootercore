package com.shooterlab.core.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.shooterlab.core.ShooterCore;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Keys {
    public static final String CAT = "key.categories.shootercore";
    public static final KeyMapping STANCE = new KeyMapping("key.shootercore.stance", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CAT);
    public static final KeyMapping SHOULDER = new KeyMapping("key.shootercore.shoulder_view", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F4, CAT);
    public static final KeyMapping CYCLE = new KeyMapping("key.shootercore.view_cycle", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F5, CAT);
    public static final KeyMapping PRONE_DIVE = new KeyMapping("key.shootercore.prone_dive", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CAT);

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent e) {
        e.register(STANCE);
        e.register(SHOULDER);
        e.register(CYCLE);
        e.register(PRONE_DIVE);
    }
}
