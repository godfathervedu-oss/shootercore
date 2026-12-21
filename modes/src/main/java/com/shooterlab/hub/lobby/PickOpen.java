package com.shooterlab.hub.lobby;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import com.shooterlab.hub.SkinNet;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** server to client: open the loadout pick screen for N seconds. */
public record PickOpen(int seconds, int active, List<String> classes) {
    public static void encode(PickOpen m, FriendlyByteBuf b) {
        b.writeVarInt(m.seconds);
        b.writeVarInt(m.active);
        b.writeVarInt(m.classes.size());
        for (String s : m.classes) b.writeUtf(s, 200);
    }

    public static PickOpen decode(FriendlyByteBuf b) {
        int sec = b.readVarInt(), act = b.readVarInt(), n = b.readVarInt();
        List<String> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(b.readUtf(200));
        return new PickOpen(sec, act, l);
    }

    public static void handle(PickOpen m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LoadoutPickScreen.open(m)));
        c.setPacketHandled(true);
    }

    public static void send(ServerPlayer p, int seconds) {
        try {
            List<String> l = LoadoutCompat.summaries(p);
            if (l.isEmpty()) return;
            SkinNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new PickOpen(seconds, LoadoutCompat.active(p), l));
        } catch (Throwable ignored) {
        }
    }
}
