package com.shooterlab.hub;

import com.shooterlab.hub.maps.MapInfo;
import com.shooterlab.hub.maps.MapLibrary;
import com.shooterlab.hub.maps.MapPrepScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Operator skin button on the pause menu (bottom left) so the skin can be changed inside a world. */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public class PauseHook {
    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof PauseScreen s)) return;
        try {
            event.addListener(new FlatButton(4, s.height - 26, 130, 22, Component.literal("OPERATOR SKIN"), "",
                    b -> Minecraft.getInstance().setScreen(new SkinSelectorScreen(s))));
            addResetButton(event, s);
            event.addListener(new FlatButton(4, s.height - 78, 130, 22, Component.literal("LOADOUT"), "",
                    b -> {
                        if (!OfflineTest.openLoadout(s)) b.setMessage(Component.literal("NOT AVAILABLE"));
                    }));
            event.addListener(new FlatButton(s.width - 134, s.height - 52, 130, 22, Component.literal("SPAWN BOTS"), "",
                    b -> OfflineTest.spawnBots(OfflineTest.BOTS_PER_TEAM)));
            event.addListener(new FlatButton(s.width - 134, s.height - 26, 130, 22, Component.literal("MATCH"), "",
                    b -> Minecraft.getInstance().setScreen(new com.shooterlab.hub.lobby.MatchScreen(s))));
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("pause button failed", t);
        }
    }

    private static void addResetButton(ScreenEvent.Init.Post event, PauseScreen s) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isLocalServer() || mc.getSingleplayerServer() == null) return;
        String folder = mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .toAbsolutePath().normalize().getFileName().toString();
        if (!folder.endsWith(MapLibrary.SUFFIX)) return;
        MapInfo info = MapLibrary.findById(folder.substring(0, folder.length() - MapLibrary.SUFFIX.length()));
        if (info == null) return;
        event.addListener(new FlatButton(4, s.height - 52, 130, 22, Component.literal("RESET MAP"), "",
                b -> {
                    mc.level.disconnect();
                    mc.clearLevel(new GenericDirtMessageScreen(Component.literal("RESETTING MAP")));
                    mc.setScreen(new MapPrepScreen(new TitleScreen(), info));
                }));
    }
}
