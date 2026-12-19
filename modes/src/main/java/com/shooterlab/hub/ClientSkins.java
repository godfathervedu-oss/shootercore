package com.shooterlab.hub;

import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client side skin state. The chosen skin is applied by writing into each PlayerInfo's texture map,
 * so every renderer (vanilla, Epic Fight, first-person arms) shows it without any mixin.
 */
@Mod.EventBusSubscriber(modid = ShooterHub.MODID, value = Dist.CLIENT)
public final class ClientSkins {
    private static final Map<UUID, String> MAP = new ConcurrentHashMap<>();
    private static String selected;
    private static boolean loaded;
    private static Field texturesField;
    private static Field modelField;
    private static boolean reflectionFailed;

    private ClientSkins() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("shooterhub-client.properties");
    }

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        Path p = file();
        if (!Files.exists(p)) return;
        try (InputStream in = Files.newInputStream(p)) {
            Properties pr = new Properties();
            pr.load(in);
            String s = pr.getProperty("skin", "").trim();
            selected = s.isEmpty() ? null : s;
        } catch (IOException e) {
            ShooterHub.LOGGER.warn("could not read skin config", e);
        }
    }

    public static String selected() {
        ensureLoaded();
        return selected;
    }

    /** Equip a skin (null = back to the account skin). Saves, applies at once and tells the server. */
    public static void setSelected(String id) {
        ensureLoaded();
        selected = (id == null || id.isEmpty()) ? null : id;
        try (OutputStream out = Files.newOutputStream(file())) {
            Properties pr = new Properties();
            pr.setProperty("skin", selected == null ? "" : selected);
            pr.store(out, "Shooter Hub client settings");
        } catch (IOException e) {
            ShooterHub.LOGGER.warn("could not save skin config", e);
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (selected == null) MAP.remove(mc.player.getUUID());
            else MAP.put(mc.player.getUUID(), selected);
            sendToServer();
        }
    }

    private static void sendToServer() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return;
        try {
            SkinNet.CHANNEL.sendToServer(new SkinNet.SelectSkin(selected == null ? "" : selected));
        } catch (Throwable t) {
            ShooterHub.LOGGER.debug("skin packet not sent", t);
        }
    }

    /** called when the server tells us about another player's (or our own) skin */
    public static void remote(UUID player, String id) {
        if (id == null || id.isEmpty()) MAP.remove(player);
        else MAP.put(player, id);
    }

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn e) {
        ensureLoaded();
        if (selected != null && e.getPlayer() != null) {
            MAP.put(e.getPlayer().getUUID(), selected);
            sendToServer();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        MAP.clear();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || MAP.isEmpty() || reflectionFailed) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return;
        for (Map.Entry<UUID, String> en : MAP.entrySet()) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(en.getKey());
            SkinEntry skin = SkinCatalog.byId(en.getValue());
            if (info == null || skin == null) continue;
            apply(info, skin);
        }
    }

    @SuppressWarnings("unchecked")
    private static void apply(PlayerInfo info, SkinEntry skin) {
        try {
            if (texturesField == null) {
                texturesField = ObfuscationReflectionHelper.findField(PlayerInfo.class, "textureLocations");
                try {
                    modelField = ObfuscationReflectionHelper.findField(PlayerInfo.class, "skinModel");
                } catch (Throwable t) {
                    modelField = null;
                }
            }
            Map<MinecraftProfileTexture.Type, ResourceLocation> tex =
                    (Map<MinecraftProfileTexture.Type, ResourceLocation>) texturesField.get(info);
            ResourceLocation loc = SkinCatalog.texture(skin.id());
            if (!loc.equals(tex.get(MinecraftProfileTexture.Type.SKIN))) tex.put(MinecraftProfileTexture.Type.SKIN, loc);
            if (modelField != null) {
                String model = skin.slim() ? "slim" : "default";
                if (!model.equals(modelField.get(info))) modelField.set(info, model);
            }
        } catch (Throwable t) {
            reflectionFailed = true;
            ShooterHub.LOGGER.warn("skin override disabled (reflection failed)", t);
        }
    }
}
