package com.shooterlab.hub;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;

/** Sends the current skin list to joining players and cleans up on logout. */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID)
public class SkinServerEvents {
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        for (Map.Entry<UUID, String> en : SkinNet.SERVER.entrySet()) {
            SkinNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new SkinNet.SkinSync(en.getKey(), en.getValue()));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (SkinNet.SERVER.remove(sp.getUUID()) != null) {
            SkinNet.CHANNEL.send(PacketDistributor.ALL.noArg(), new SkinNet.SkinSync(sp.getUUID(), ""));
        }
    }
}
