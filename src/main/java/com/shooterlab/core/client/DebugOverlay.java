package com.shooterlab.core.client;

import com.shooterlab.core.ShooterCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Field;

/** /scdebug : shows what is really playing, so a screen recording answers "why" instead of guessing. */
@Mod.EventBusSubscriber(modid = ShooterCore.MODID, value = Dist.CLIENT)
public class DebugOverlay {
    static boolean on;
    static String body = "-", arms = "-", clip = "-";

    static void body(Object event) {
        if (!on) return;
        try {
            Object patch = event.getClass().getMethod("getPlayerPatch").invoke(event);
            if (patch.getClass().getMethod("getOriginal").invoke(patch) != Minecraft.getInstance().player) return;
            String now = String.valueOf(event.getClass().getMethod("getMotion").invoke(event));
            if (!now.equals(body)) ShooterCore.LOGGER.info("scdebug body {} -> {} tac={}", body, now, tac());
            body = now;
            Object animator = patch.getClass().getMethod("getAnimator").invoke(patch);
            Object player = field(field(animator, "baseLayer"), "animationPlayer");
            clip = player.getClass().getMethod("getAnimation").invoke(player) + " @ "
                    + String.format("%.2f", (Float) player.getClass().getMethod("getElapsedTime").invoke(player));
        } catch (Throwable t) { clip = t.getClass().getSimpleName(); }
    }

    private static Object field(Object o, String name) throws Exception {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f.get(o); }
            catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }

    private static boolean tac() { return CodArmorLink.present() && CodArmorLink.tacSprinting(); }

    @SubscribeEvent
    public static void command(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("scdebug").executes(c -> { on = !on; return 1; }));
        e.getDispatcher().register(Commands.literal("scperf")
                .executes(c -> { Perf.start(false); return 1; })
                .then(Commands.literal("auto").executes(c -> { Perf.start(true); return 1; }))
                .then(Commands.literal("stop").executes(c -> { Perf.stop(); return 1; })));
        e.getDispatcher().register(Commands.literal("scfx").executes(c -> {
            Minecraft.getInstance().tell(() -> Minecraft.getInstance().setScreen(new EffectsScreen()));
            return 1;
        }));
    }

    @SubscribeEvent
    public static void refit(ScreenEvent.Init.Post e) {
        if (e.getScreen().getClass().getName().equals("com.tacz.guns.client.gui.GunRefitScreen"))
            e.addListener(Button.builder(Component.literal("Recommended"), b -> {
                var p = Minecraft.getInstance().player;
                if (p != null) p.connection.sendCommand("recommended");
            }).bounds(e.getScreen().width / 2 - 45, 4, 90, 20).build());
    }

    @SubscribeEvent
    public static void pauseMenu(ScreenEvent.Init.Post e) {
        if (e.getScreen() instanceof PauseScreen)
            e.addListener(Button.builder(Component.literal("Effects panel"),
                    b -> Minecraft.getInstance().setScreen(new EffectsScreen()))
                    .bounds(e.getScreen().width - 104, 4, 100, 20).build());
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!on || mc.player == null) return;
        var cam = mc.gameRenderer.getMainCamera();
        String[] lines = {
                "FPS " + mc.getFps() + "  held " + ForgeRegistries.ITEMS.getKey(mc.player.getMainHandItem().getItem()),
                "body " + body + "  arms " + arms, "clip " + clip,
                "charge " + String.format("%.2f", TacSprint.charge) + " lock " + TacSprint.lock + " blend " + String.format("%.2f", TacSprint.blend) + " fov " + String.format("%.0f", mc.options.fov().get()) + "  tac " + tac() + "  view " + mc.options.getCameraType() + "  pose " + mc.player.getPose(),
                "slide " + StanceController.sliding + " dive " + StanceController.diving + " prone " + StanceController.proneVirtual,
                String.format("cam pitch %.1f yaw %.1f eye %.2f ground %s", cam.getXRot(), cam.getYRot(),
                        cam.getPosition().y - mc.player.getY(), mc.player.onGround())};
        GuiGraphics g = e.getGuiGraphics();
        for (int i = 0; i < lines.length; i++) g.drawString(mc.font, lines[i], 4, 40 + i * 10, 0xFFFF55);
    }
}
