package com.shooterlab.hub.lobby;

import com.shooterlab.hub.SkinNet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** server to client: the match countdown started (seconds). The client shows the loadout menu in the first 5 s. */
public record WarmupSync(int seconds) {
    public static void encode(WarmupSync m, FriendlyByteBuf b) {
        b.writeVarInt(m.seconds);
    }

    public static WarmupSync decode(FriendlyByteBuf b) {
        return new WarmupSync(b.readVarInt());
    }

    public static void handle(WarmupSync m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.shooterlab.hub.hud.WarmupClient.begin(m.seconds)));
        c.setPacketHandled(true);
    }

    public static void send(ServerPlayer p, int seconds) {
        try {
            SkinNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new WarmupSync(seconds));
        } catch (Throwable ignored) {
        }
    }
}
