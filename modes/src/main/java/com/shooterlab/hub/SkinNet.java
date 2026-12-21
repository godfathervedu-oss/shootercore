package com.shooterlab.hub;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.fml.DistExecutor;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** Keeps every player's chosen skin id in sync. Works if the server has the mod; clients without it on the server just see their own skin. */
public final class SkinNet {
    private static final String PROTOCOL = "1";
    private static final Pattern VALID = Pattern.compile("^[a-z0-9_]{1,40}$");
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ShooterHub.MODID, "skins"), () -> PROTOCOL, v -> true, v -> true);
    /** server side: who wears what */
    public static final Map<UUID, String> SERVER = new ConcurrentHashMap<>();

    private SkinNet() {}

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, SelectSkin.class, SelectSkin::encode, SelectSkin::decode, SelectSkin::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, SkinSync.class, SkinSync::encode, SkinSync::decode, SkinSync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, com.shooterlab.hub.zone.ZoneSync.class, com.shooterlab.hub.zone.ZoneSync::encode,
                com.shooterlab.hub.zone.ZoneSync::decode, com.shooterlab.hub.zone.ZoneSync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, com.shooterlab.hub.border.BorderSync.class, com.shooterlab.hub.border.BorderSync::encode,
                com.shooterlab.hub.border.BorderSync::decode, com.shooterlab.hub.border.BorderSync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, com.shooterlab.hub.lobby.PickOpen.class, com.shooterlab.hub.lobby.PickOpen::encode,
                com.shooterlab.hub.lobby.PickOpen::decode, com.shooterlab.hub.lobby.PickOpen::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id++, com.shooterlab.hub.lobby.ClassesSync.class, com.shooterlab.hub.lobby.ClassesSync::encode,
                com.shooterlab.hub.lobby.ClassesSync::decode, com.shooterlab.hub.lobby.ClassesSync::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, com.shooterlab.hub.lobby.PickChoose.class, com.shooterlab.hub.lobby.PickChoose::encode,
                com.shooterlab.hub.lobby.PickChoose::decode, com.shooterlab.hub.lobby.PickChoose::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(id++, com.shooterlab.hub.lobby.HotbarSync.class, com.shooterlab.hub.lobby.HotbarSync::encode,
                com.shooterlab.hub.lobby.HotbarSync::decode, com.shooterlab.hub.lobby.HotbarSync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    /** client to server: "I wear this skin" (empty string = account skin) */
    public record SelectSkin(String skinId) {
        static void encode(SelectSkin m, FriendlyByteBuf b) { b.writeUtf(m.skinId, 64); }
        static SelectSkin decode(FriendlyByteBuf b) { return new SelectSkin(b.readUtf(64)); }
        static void handle(SelectSkin m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> {
                ServerPlayer sp = c.getSender();
                if (sp == null) return;
                String id = m.skinId;
                if (id.isEmpty()) SERVER.remove(sp.getUUID());
                else if (VALID.matcher(id).matches()) SERVER.put(sp.getUUID(), id);
                else return;
                CHANNEL.send(PacketDistributor.ALL.noArg(), new SkinSync(sp.getUUID(), id));
            });
            c.setPacketHandled(true);
        }
    }

    /** server to client: this player wears this skin (empty = account skin) */
    public record SkinSync(UUID player, String skinId) {
        static void encode(SkinSync m, FriendlyByteBuf b) { b.writeUUID(m.player); b.writeUtf(m.skinId, 64); }
        static SkinSync decode(FriendlyByteBuf b) { return new SkinSync(b.readUUID(), b.readUtf(64)); }
        static void handle(SkinSync m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSkins.remote(m.player, m.skinId)));
            c.setPacketHandled(true);
        }
    }
}
