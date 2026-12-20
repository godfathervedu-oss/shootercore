package com.shooterlab.hub.lobby;

import com.shooterlab.hub.SkinNet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** server to client: "you are in a match, only hotbar slots 1-5 (primary, secondary, melee, tactical, lethal) work". */
public record HotbarSync(boolean on) {
    public static void encode(HotbarSync m, FriendlyByteBuf b) {
        b.writeBoolean(m.on);
    }

    public static HotbarSync decode(FriendlyByteBuf b) {
        return new HotbarSync(b.readBoolean());
    }

    public static void handle(HotbarSync m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HotbarClient.set(m.on)));
        c.setPacketHandled(true);
    }

    public static void send(ServerPlayer p, boolean on) {
        try {
            SkinNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new HotbarSync(on));
        } catch (Throwable ignored) {
        }
    }
}
