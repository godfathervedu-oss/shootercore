package com.shooterlab.hub.loadout;

import com.shooterlab.hub.ShooterHub;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Client side access to TACZ guns and attachments (reflection, works on the title screen, no world needed). */
public final class Tacz {
    public record Gun(ResourceLocation id, String name, String category, String group, boolean display) {}

    public record Att(ResourceLocation id, String name, String slot, ItemStack stack) {}

    public static final List<String> CATS = List.of("AR", "SMG", "LMG", "SNIPER", "SHOTGUN", "PISTOL", "LAUNCHER");
    public static final List<String> SLOTS = List.of("SCOPE", "MUZZLE", "GRIP", "STOCK", "LASER", "EXTENDED_MAG");

    private static List<Gun> guns;
    private static List<Att> atts;
    private static final Map<ResourceLocation, ItemStack> iconCache = new HashMap<>();
    private static final Map<String, List<Att>> attCache = new HashMap<>();

    private Tacz() {}

    private static String category(String type) {
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "rifle" -> "AR";
            case "smg" -> "SMG";
            case "mg" -> "LMG";
            case "sniper" -> "SNIPER";
            case "shotgun" -> "SHOTGUN";
            case "pistol" -> "PISTOL";
            case "rpg" -> "LAUNCHER";
            default -> type.toUpperCase(Locale.ROOT);
        };
    }

    private static String pretty(ResourceLocation id) {
        String p = id.getPath().replace('_', ' ');
        return p.isEmpty() ? p : Character.toUpperCase(p.charAt(0)) + p.substring(1);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static synchronized List<Gun> guns() {
        if (guns != null && !guns.isEmpty()) return guns;
        List<Gun> out = new ArrayList<>();
        try {
            Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
            // client index = guns that have a working model/display. It silently drops guns whose model or animation failed to
            // parse (melee guns, some pistols), so the COMMON index is the source of truth and the client index only adds names/icons.
            Map<ResourceLocation, String> clientNames = new HashMap<>();
            try {
                Set<Map.Entry<ResourceLocation, Object>> cs = (Set) api.getMethod("getAllClientGunIndex").invoke(null);
                for (Map.Entry<ResourceLocation, Object> e : cs) {
                    try {
                        clientNames.put(e.getKey(), String.valueOf(e.getValue().getClass().getMethod("getName").invoke(e.getValue())));
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable ignored) {
            }
            Set<Map.Entry<ResourceLocation, Object>> set = (Set) api.getMethod("getAllCommonGunIndex").invoke(null);
            for (Map.Entry<ResourceLocation, Object> e : set) {
                try {
                    Object idx = e.getValue();
                    String type = String.valueOf(idx.getClass().getMethod("getType").invoke(idx));
                    String key = clientNames.get(e.getKey());
                    if (key == null) {
                        try {
                            Object pojo = idx.getClass().getMethod("getPojo").invoke(idx);
                            key = String.valueOf(pojo.getClass().getMethod("getName").invoke(pojo));
                        } catch (Throwable ignored) {
                            key = "";
                        }
                    }
                    String name = key.isEmpty() || key.equals("null") ? "" : I18n.get(key);
                    if (name == null || name.isEmpty() || name.startsWith("tacz.") || name.contains(".name") || name.equals(key) && key.contains(".")) name = pretty(e.getKey());
                    String group = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
                    out.add(new Gun(e.getKey(), name, category(type), group, clientNames.containsKey(e.getKey())));
                } catch (Throwable one) {
                    ShooterHub.LOGGER.debug("skipping gun {}", e.getKey(), one);
                }
            }
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("TACZ gun list failed", t);
        }
        out.sort(Comparator.comparingInt((Gun g) -> CATS.indexOf(g.category()) < 0 ? 99 : CATS.indexOf(g.category()))
                .thenComparing(Gun::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(g -> g.id().getNamespace().equals("tacz") ? 0 : 1)
                .thenComparing(g -> g.id().toString()));
        guns = out;
        return out;
    }

    /** gun groups: same display name = same weapon from different packs (blueprints). The first entry is the default. */
    public static Map<String, List<Gun>> groups(List<Gun> in) {
        Map<String, List<Gun>> m = new LinkedHashMap<>();
        for (Gun g : in) m.computeIfAbsent(g.group(), k -> new ArrayList<>()).add(g);
        return m;
    }

    public static Gun gun(String id) {
        for (Gun g : guns()) if (g.id().toString().equals(id)) return g;
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static ItemStack gunStack(ResourceLocation id, Map<String, String> att) {
        try {
            Class<?> gb = Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
            Object b = gb.getMethod("create").invoke(null);
            b = gb.getMethod("setId", ResourceLocation.class).invoke(b, id);
            Class<?> at = Class.forName("com.tacz.guns.api.item.attachment.AttachmentType");
            Method put = gb.getMethod("putAttachment", at, ResourceLocation.class);
            for (Map.Entry<String, String> e : att.entrySet()) {
                if (e.getKey().startsWith("__")) continue;
                try {
                    b = put.invoke(b, Enum.valueOf((Class) at, e.getKey()), new ResourceLocation(e.getValue()));
                } catch (Throwable ignored) {
                }
            }
            return (ItemStack) gb.getMethod("forceBuild").invoke(b);
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }

    private static boolean model3dFailed;

    public static boolean model3dOk() {
        return !model3dFailed;
    }

    /** Real 3D gun with its attachments, using TACZ's own bedrock model renderer. false = not possible, draw the flat icon. */
    public static boolean render3d(net.minecraft.client.gui.GuiGraphics g, ItemStack stack, float cx, float cy, float scale, float yaw) {
        if (model3dFailed || stack.isEmpty()) return false;
        try {
            Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
            java.util.Optional<?> opt = (java.util.Optional<?>) api.getMethod("getGunDisplay", ItemStack.class).invoke(null, stack);
            if (opt.isEmpty()) return false;
            Object display = opt.get();
            Object model = display.getClass().getMethod("getGunModel").invoke(display);
            ResourceLocation tex = (ResourceLocation) display.getClass().getMethod("getModelTexture").invoke(display);
            if (model == null || tex == null) return false;
            Method render = model.getClass().getMethod("render", com.mojang.blaze3d.vertex.PoseStack.class, ItemStack.class,
                    net.minecraft.world.item.ItemDisplayContext.class, net.minecraft.client.renderer.RenderType.class, int.class, int.class);
            com.mojang.blaze3d.vertex.PoseStack ps = g.pose();
            ps.pushPose();
            ps.translate(cx, cy, 200f);
            ps.scale(scale, scale, -scale);
            ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw));
            ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(180f));
            com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
            com.mojang.blaze3d.platform.Lighting.setupForFlatItems();
            render.invoke(model, ps, stack, net.minecraft.world.item.ItemDisplayContext.GROUND,
                    net.minecraft.client.renderer.RenderType.entityTranslucentCull(tex), 0xF000F0,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
            g.flush();
            ps.popPose();
            com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
            com.mojang.blaze3d.systems.RenderSystem.clear(256, net.minecraft.client.Minecraft.ON_OSX);
            return true;
        } catch (Throwable t) {
            model3dFailed = true;
            ShooterHub.LOGGER.warn("3D gun preview disabled (falls back to icon)", t);
            return false;
        }
    }

    public static ItemStack icon(ResourceLocation id) {
        Gun g = gun(id.toString());
        if (g != null && !g.display()) return ItemStack.EMPTY;
        return iconCache.computeIfAbsent(id, k -> gunStack(k, Map.of()));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static synchronized List<Att> allAtts() {
        if (atts != null && !atts.isEmpty()) return atts;
        List<Att> out = new ArrayList<>();
        try {
            Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
            Class<?> ab = Class.forName("com.tacz.guns.api.item.builder.AttachmentItemBuilder");
            Class<?> ia = Class.forName("com.tacz.guns.api.item.IAttachment");
            Set<Map.Entry<ResourceLocation, Object>> set = (Set) api.getMethod("getAllClientAttachmentIndex").invoke(null);
            for (Map.Entry<ResourceLocation, Object> e : set) {
                try {
                    Object b = ab.getMethod("create").invoke(null);
                    b = ab.getMethod("setId", ResourceLocation.class).invoke(b, e.getKey());
                    ItemStack st = (ItemStack) ab.getMethod("build").invoke(b);
                    Object iatt = ia.getMethod("getIAttachmentOrNull", ItemStack.class).invoke(null, st);
                    if (iatt == null) continue;
                    Object type = ia.getMethod("getType", ItemStack.class).invoke(iatt, st);
                    Object idx = e.getValue();
                    String name = I18n.get(String.valueOf(idx.getClass().getMethod("getName").invoke(idx)));
                    if (name == null || name.startsWith("tacz.") || name.contains(".name")) name = pretty(e.getKey());
                    out.add(new Att(e.getKey(), name, ((Enum) type).name(), st));
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable t) {
            ShooterHub.LOGGER.warn("TACZ attachment list failed", t);
        }
        out.sort(Comparator.comparing(Att::name, String.CASE_INSENSITIVE_ORDER));
        atts = out;
        return out;
    }

    private static Object igun(ItemStack gun) throws Exception {
        return Class.forName("com.tacz.guns.api.item.IGun").getMethod("getIGunOrNull", ItemStack.class).invoke(null, gun);
    }

    /** attachment slots this gun accepts */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static List<String> slotsOf(ResourceLocation gunId) {
        List<String> out = new ArrayList<>();
        try {
            ItemStack gun = gunStack(gunId, Map.of());
            Object ig = igun(gun);
            Class<?> at = Class.forName("com.tacz.guns.api.item.attachment.AttachmentType");
            Method m = Class.forName("com.tacz.guns.api.item.IGun").getMethod("allowAttachmentType", ItemStack.class, at);
            for (String s : SLOTS) {
                if ((boolean) m.invoke(ig, gun, Enum.valueOf((Class) at, s))) out.add(s);
            }
        } catch (Throwable t) {
            ShooterHub.LOGGER.debug("slotsOf failed", t);
        }
        return out;
    }

    /** attachments that fit this gun in the given slot */
    public static List<Att> attachments(ResourceLocation gunId, String slot) {
        return attCache.computeIfAbsent(gunId + "|" + slot, k -> {
            List<Att> out = new ArrayList<>();
            try {
                ItemStack gun = gunStack(gunId, Map.of());
                Object ig = igun(gun);
                Method allow = Class.forName("com.tacz.guns.api.item.IGun").getMethod("allowAttachment", ItemStack.class, ItemStack.class);
                for (Att a : allAtts()) {
                    if (a.slot().equals(slot) && (boolean) allow.invoke(ig, gun, a.stack())) out.add(a);
                }
            } catch (Throwable t) {
                ShooterHub.LOGGER.debug("attachments failed", t);
            }
            return out;
        });
    }

    /** damage, fire rate, range, accuracy, mobility as 0..100 (null if unknown) */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static int[] stats(ResourceLocation id) {
        try {
            Class<?> api = Class.forName("com.tacz.guns.api.TimelessAPI");
            Object opt = api.getMethod("getClientGunIndex", ResourceLocation.class).invoke(null, id);
            Object idx = ((java.util.Optional<Object>) opt).orElse(null);
            if (idx == null) return null;
            Object gd = idx.getClass().getMethod("getGunData").invoke(idx);
            Object bd = gd.getClass().getMethod("getBulletData").invoke(gd);
            float dmg = (float) bd.getClass().getMethod("getDamageAmount").invoke(bd);
            int pellets = (int) bd.getClass().getMethod("getBulletAmount").invoke(bd);
            float speed = (float) bd.getClass().getMethod("getSpeed").invoke(bd);
            float life = (float) bd.getClass().getMethod("getLifeSecond").invoke(bd);
            int rpm = (int) gd.getClass().getMethod("getRoundsPerMinute").invoke(gd);
            float weight = (float) gd.getClass().getMethod("getWeight").invoke(gd);
            float inacc = 1.5f;
            try {
                Class<?> it = Class.forName("com.tacz.guns.resource.pojo.data.gun.InaccuracyType");
                inacc = (float) gd.getClass().getMethod("getInaccuracy", it).invoke(gd, Enum.valueOf((Class) it, "STAND"));
            } catch (Throwable ignored) {
            }
            int d = clamp(dmg * Math.max(1, pellets) / 45f * 100f);
            int r = clamp(rpm / 1000f * 100f);
            int rg = clamp(speed * life / 450f * 100f);
            int a = clamp(100f - inacc * 18f);
            int m = clamp(100f - weight * 11f);
            return new int[]{d, r, rg, a, m};
        } catch (Throwable t) {
            return null;
        }
    }

    private static int clamp(float v) {
        return Math.max(4, Math.min(100, Math.round(v)));
    }

    public static String attName(String id) {
        for (Att a : allAtts()) if (a.id().toString().equals(id)) return a.name();
        return id;
    }
}
