package com.shooterlab.hub.maps;

import com.shooterlab.hub.InfoScreen;
import com.shooterlab.hub.ShooterHub;
import com.shooterlab.hub.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Downloads SHOOTER_MAPS.zip from the GitHub release and unpacks it to <game folder>/maps. */
public class MapDownloadScreen extends Screen {
    public static final String URL = "https://github.com/godfathervedu-oss/shootercore/releases/download/pack-latest/SHOOTER_MAPS.zip";
    private final Screen parent;
    private final Supplier<Screen> next;
    private final AtomicLong got = new AtomicLong();
    private final AtomicLong total = new AtomicLong(310_000_000L);
    private final AtomicBoolean done = new AtomicBoolean();
    private final AtomicReference<String> error = new AtomicReference<>();
    private volatile String phase = "DOWNLOADING MAPS";
    private boolean started;

    public MapDownloadScreen(Screen parent, Supplier<Screen> next) {
        super(Component.literal("DOWNLOAD MAPS"));
        this.parent = parent;
        this.next = next;
    }

    @Override
    protected void init() {
        if (started) return;
        started = true;
        Thread t = new Thread(this::work, "shooterhub-map-download");
        t.setDaemon(true);
        t.start();
    }

    private void work() {
        Path game = Minecraft.getInstance().gameDirectory.toPath();
        Path tmp = game.resolve("shooter_maps_download.part");
        try {
            String url = URL;
            HttpURLConnection c = null;
            for (int i = 0; i < 6; i++) {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(20000);
                c.setReadTimeout(30000);
                c.setRequestProperty("User-Agent", "ShooterHub");
                int code = c.getResponseCode();
                if (code / 100 == 3) {
                    url = new URL(new URL(url), c.getHeaderField("Location")).toString();
                    c.disconnect();
                    c = null;
                    continue;
                }
                if (code != 200) throw new IOException("download failed, HTTP " + code);
                break;
            }
            if (c == null) throw new IOException("too many redirects");
            long len = c.getContentLengthLong();
            if (len > 0) total.set(len);
            try (InputStream in = c.getInputStream(); OutputStream out = Files.newOutputStream(tmp)) {
                byte[] buf = new byte[1 << 16];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    got.addAndGet(n);
                }
            }
            phase = "UNPACKING MAPS";
            long size = Files.size(tmp);
            total.set(size);
            got.set(0);
            Path root = game.toAbsolutePath().normalize();
            try (ZipInputStream zin = new ZipInputStream(new CountingStream(Files.newInputStream(tmp), got))) {
                ZipEntry e;
                byte[] buf = new byte[1 << 16];
                while ((e = zin.getNextEntry()) != null) {
                    Path dest = root.resolve(e.getName()).normalize();
                    if (!dest.startsWith(root)) continue;
                    if (e.isDirectory()) {
                        Files.createDirectories(dest);
                        continue;
                    }
                    Files.createDirectories(dest.getParent());
                    try (OutputStream out = Files.newOutputStream(dest)) {
                        int n;
                        while ((n = zin.read(buf)) > 0) out.write(buf, 0, n);
                    }
                }
            }
            Files.deleteIfExists(tmp);
            done.set(true);
        } catch (Exception ex) {
            ShooterHub.LOGGER.warn("map download failed", ex);
            error.set(String.valueOf(ex.getMessage()));
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
            }
        }
    }

    private static final class CountingStream extends FilterInputStream {
        private final AtomicLong counter;

        CountingStream(InputStream in, AtomicLong counter) {
            super(in);
            this.counter = counter;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            if (n > 0) counter.addAndGet(n);
            return n;
        }

        @Override
        public int read() throws IOException {
            int n = super.read();
            if (n >= 0) counter.incrementAndGet();
            return n;
        }
    }

    @Override
    public void tick() {
        if (error.get() != null) {
            minecraft.setScreen(new InfoScreen(parent, "MAP DOWNLOAD FAILED", List.of(error.get(), "",
                    "Check your internet and free storage (about 1 GB), then try again.", "",
                    "Or download SHOOTER_MAPS.zip yourself from the shootercore releases (pack-latest)",
                    "and extract it into your game folder so  maps/multiplayer/...  exists.")));
        } else if (done.get()) {
            done.set(false);
            minecraft.setScreen(next.get());
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xF0080A0D);
        g.fill(0, 0, width, 3, Theme.ACCENT);
        g.drawCenteredString(font, phase, width / 2, height / 2 - 26, Theme.TEXT);
        g.drawCenteredString(font, "Keep the app open. This only happens once.", width / 2, height / 2 - 12, Theme.TEXT_DIM);
        int bw = Math.min(260, width - 40);
        int x = width / 2 - bw / 2, y = height / 2 + 6;
        long tot = Math.max(1, total.get());
        g.fill(x, y, x + bw, y + 8, 0x66000000);
        g.fill(x, y, x + (int) (bw * Math.min(1.0, (double) got.get() / tot)), y + 8, Theme.ACCENT);
        g.drawCenteredString(font, (got.get() >> 20) + " / " + (tot >> 20) + " MB", width / 2, y + 14, Theme.TEXT_DIM);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
