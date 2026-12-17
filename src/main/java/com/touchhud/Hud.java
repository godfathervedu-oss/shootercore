package com.touchhud;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWCursorPosCallback;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = "touchcontroller", value = Dist.CLIENT)
public class Hud {
    private static final class Finger { float x, y; Layout.B on; boolean look; }

    private static final Map<Integer, Finger> FINGERS = new HashMap<>();
    private static boolean started, synthetic, sprintOn, scopeOn, lockOn, crouchOn;
    private static float joyX, joyY;
    private static int stanceTicks;
    private static long lastTouch;

    /** the mouse is ignored only while the screen is being touched, so a real mouse works the rest of the time */
    private static boolean touching() { return !FINGERS.isEmpty() || System.currentTimeMillis() - lastTouch < 600; }
    private static GLFWCursorPosCallback previousCursor;
    private static Method onPress;
    private static final Map<String, Boolean> HELD = new HashMap<>();

    private static Minecraft mc() { return Minecraft.getInstance(); }

    private static void start() {
        started = true;
        Layout.load();
        Proxy.connect();
        if (!Proxy.connected()) return;
        onPress = ObfuscationReflectionHelper.findMethod(MouseHandler.class, "m_91530_", long.class, int.class, int.class, int.class);
        // the launcher still moves a virtual mouse under our fingers: ignore it while playing
        previousCursor = GLFW.glfwSetCursorPosCallback(mc().getWindow().getWindow(), (w, x, y) -> {
            if ((mc().screen != null || !touching()) && previousCursor != null) previousCursor.invoke(w, x, y);
        });
    }

    // ---- sending input ----
    private static KeyMapping mapping(String name) {
        for (KeyMapping k : mc().options.keyMappings) if (k.getName().equals(name)) return k;
        return null;
    }

    private static void send(InputConstants.Key key, KeyMapping km, boolean down) {
        long window = mc().getWindow().getWindow();
        synthetic = true;
        try {
            if (key.getType() == InputConstants.Type.KEYSYM && key.getValue() > 0)
                mc().keyboardHandler.keyPress(window, key.getValue(), 0, down ? 1 : 0, 0);
            else if (key.getType() == InputConstants.Type.MOUSE)
                onPress.invoke(mc().mouseHandler, window, key.getValue(), down ? 1 : 0, 0);
            else if (km != null) km.setDown(down);
        } catch (Exception ignored) {
        } finally { synthetic = false; }
    }

    private static void mapped(String name, int fallbackKey, boolean down) {
        KeyMapping km = mapping(name);
        if (km != null) send(km.getKey(), km, down);
        else if (fallbackKey > 0) send(InputConstants.Type.KEYSYM.getOrCreate(fallbackKey), null, down);
    }

    /** hold a key only when the wanted state changes, so a real keyboard keeps working */
    private static void keep(String name, boolean want) {
        if (HELD.getOrDefault(name, false) == want) return;
        HELD.put(name, want);
        mapped(name, 0, want);
    }

    private static boolean running() {
        LocalPlayer p = mc().player;
        return p != null && p.isSprinting();
    }

    /** the pack's one stance key: tap = crouch / slide, hold = prone / dive */
    private static boolean stance(int ticks) {
        if (mapping("key.shootercore.stance") == null) return false;
        mapped("key.shootercore.stance", 0, true);
        stanceTicks = ticks;
        return true;
    }

    private static void set(Layout.B b, boolean down) {
        b.down = down;
        b.age = 0;
        switch (b.id) {
            case "fire" -> mapped("key.attack", 0, down);
            case "adsfire" -> { if (!scopeOn) mapped("key.use", 0, down); mapped("key.attack", 0, down); }
            case "jump" -> mapped("key.jump", 0, down);
            case "use" -> mapped("key.use", 0, down);
            case "reload" -> mapped("key.tacz.reload.desc", GLFW.GLFW_KEY_R, down);
            case "knife" -> mapped("key.tacz.melee.desc", GLFW.GLFW_KEY_V, down);
            case "nade1" -> send(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_G), null, down);
            case "nade2" -> send(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_H), null, down);
            case "ping" -> mapped("key.codarmormod.ping", GLFW.GLFW_KEY_Z, down);
            case "menu" -> send(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_ESCAPE), null, down);
            case "f5" -> send(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F5), null, down);
            case "f4" -> send(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F4), null, down);
            case "bag" -> mapped("key.inventory", 0, down);
            case "drop" -> mapped("key.drop", 0, down);
            case "chat" -> mapped("key.chat", 0, down);
            default -> { if (down) tap(b.id); }
        }
    }

    private static void tap(String id) {
        switch (id) {
            case "sprint" -> { sprintOn = !sprintOn; lockOn = false; }
            case "lock" -> lockOn = !lockOn;
            case "scope" -> { scopeOn = !scopeOn; mapped("key.use", 0, scopeOn); }
            case "edit" -> mc().setScreen(new EditScreen());
            case "slide" -> { if (!stance(2)) crouchOn = !crouchOn; }
            case "prone", "dive" -> {
                if (id.equals("dive") && !running()) return;
                if (!stance(12)) {
                    String crawl = mapping("key.parcool.Crawl") != null ? "key.parcool.Crawl" : "key.tacz.crawl.desc";
                    keep(crawl, !HELD.getOrDefault(crawl, false));
                }
            }
            default -> { }
        }
    }

    private static void releaseAll() {
        FINGERS.clear();
        joyX = joyY = 0;
        for (Layout.B b : Layout.ALL) { b.fingers = 0; if (b.down) set(b, false); }
        if (scopeOn) { scopeOn = false; mapped("key.use", 0, false); }
        sprintOn = lockOn = crouchOn = false;
        for (String k : HELD.keySet().toArray(String[]::new)) keep(k, false);
        if (stanceTicks > 0) { stanceTicks = 0; mapped("key.shootercore.stance", 0, false); }
    }

    // ---- fingers ----
    private static final Proxy.Sink SINK = new Proxy.Sink() {
        public void add(int id, float x, float y) {
            lastTouch = System.currentTimeMillis();
            if (mc().player == null || mc().screen != null) return;
            Finger f = FINGERS.get(id);
            if (f == null) { down(id, x, y); return; }
            move(f, x, y);
        }
        public void remove(int id) {
            lastTouch = System.currentTimeMillis();
            Finger f = FINGERS.remove(id);
            if (f == null || f.on == null) return;
            f.on.fingers--;
            if (f.on.id.equals("joy")) joyX = joyY = 0;
        }
        public void clear() {
            for (Integer id : FINGERS.keySet().toArray(Integer[]::new)) remove(id);
        }
    };

    private static void down(int id, float x, float y) {
        int w = mc().getWindow().getGuiScaledWidth(), h = mc().getWindow().getGuiScaledHeight();
        Finger f = new Finger();
        f.x = x; f.y = y;
        FINGERS.put(id, f);
        // hotbar slots
        float gx = x * w, gy = y * h;
        if (gy > h - 23 && gx >= w / 2F - 91 && gx < w / 2F + 91) {
            mc().player.getInventory().selected = Math.min(8, (int) ((gx - (w / 2F - 91)) / 20.22F));
            return;
        }
        float best = Float.MAX_VALUE;
        for (Layout.B b : Layout.ALL) {
            if (b.hidden) continue;
            float d = (float) Math.hypot(gx - b.x * w, gy - b.y * h) / (b.r * h);
            if (d < (b.id.equals("joy") ? 1.5F : 1.0F) && d < best) { best = d; f.on = b; }
        }
        f.look = f.on == null || f.on.id.equals("fire") || f.on.id.equals("adsfire") || f.on.id.equals("scope");
        if (f.on == null) return;
        f.on.fingers++;
        if (f.on.id.equals("joy")) move(f, x, y);
        else if (!f.on.down) set(f.on, true);
        else f.on.age = 0;
    }

    private static void move(Finger f, float x, float y) {
        int w = mc().getWindow().getGuiScaledWidth(), h = mc().getWindow().getGuiScaledHeight();
        if (f.on != null && f.on.id.equals("joy")) {
            joyX = (x - f.on.x) * w / (f.on.r * h);
            joyY = (y - f.on.y) * h / (f.on.r * h);
            if (joyY > 0.35F) sprintOn = lockOn = false;
            if (joyY < -1.8F) sprintOn = true;                 // push far up = sprint lock
        } else if (f.look && mc().player != null) {
            double deg = 180.0 * Layout.sens * (scopeOn ? 0.55 : 1.0);
            mc().player.turn((x - f.x) * deg / 0.15, (y - f.y) * deg * h / w / 0.15);
        }
        f.x = x; f.y = y;
    }

    // ---- events ----
    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        if (!started) start();
        Proxy.poll(SINK);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START || !Proxy.connected()) return;
        if (mc().player == null || mc().screen != null) { releaseAll(); return; }
        for (Layout.B b : Layout.ALL)
            if (b.down && ++b.age >= 2 && b.fingers <= 0) set(b, false);
        if (stanceTicks > 0 && --stanceTicks == 0) mapped("key.shootercore.stance", 0, false);
        keep("key.forward", joyY < -0.35F || sprintOn || lockOn);
        keep("key.back", joyY > 0.35F);
        keep("key.left", joyX < -0.35F);
        keep("key.right", joyX > 0.35F);
        keep("key.sprint", sprintOn);
        keep("key.sneak", crouchOn);
    }

    @SubscribeEvent
    public static void realMouse(InputEvent.MouseButton.Pre e) {
        if (Proxy.connected() && !synthetic && touching() && mc().screen == null && mc().player != null) e.setCanceled(true);
    }

    static void circle(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int y = -r; y < r; y++) {
            int half = (int) Math.sqrt(r * r - (y + 0.5) * (y + 0.5));
            g.fill(cx - half, cy + y, cx + half, cy + y + 1, color);
        }
    }

    static void draw(GuiGraphics g, Layout.B b, boolean active, int w, int h) {
        int cx = (int) (b.x * w), cy = (int) (b.y * h), r = (int) (b.r * h);
        int a = (int) (Layout.alpha * 255);
        g.drawManaged(() -> {
            circle(g, cx, cy, r, (a / 2 << 24) | (active ? 0x3C78C8 : 0x101418));
            if (b.id.equals("joy")) circle(g, cx + (int) (clamp(joyX) * r), cy + (int) (clamp(joyY) * r), r / 3, (a << 24) | 0xC8C8C8);
        });
        String text = b.label;
        if (b.id.equals("slide") && running()) text = "SLIDE";
        if (b.id.equals("prone") && running()) text = "DIVE";
        var font = Minecraft.getInstance().font;
        float s = Math.min(1.0F, r * 1.8F / Math.max(1, font.width(text)));
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(s, s, 1);
        if (!b.id.equals("joy")) g.drawCenteredString(font, text, 0, -4, 0xE0FFFFFF);
        g.pose().popPose();
    }

    private static float clamp(float v) { return Math.max(-1, Math.min(1, v)); }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post e) {
        if (mc().player == null || mc().screen != null || mc().options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        if (!Proxy.connected()) {
            g.drawCenteredString(mc().font, "Touch HUD: " + Proxy.error, w / 2, 24, 0xFF5555);
            return;
        }
        for (Layout.B b : Layout.ALL) {
            if (b.hidden) continue;
            boolean on = b.down || b.fingers > 0 || (b.id.equals("sprint") && sprintOn)
                    || (b.id.equals("scope") && scopeOn) || (b.id.equals("lock") && lockOn);
            draw(g, b, on, w, h);
        }
    }

    @SubscribeEvent
    public static void pauseMenu(ScreenEvent.Init.Post e) {
        if (e.getScreen() instanceof PauseScreen)
            e.addListener(Button.builder(Component.literal("Touch HUD layout"), b -> mc().setScreen(new EditScreen()))
                    .bounds(4, 4, 110, 20).build());
    }
}
