package com.shooterlab.hub.lod;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.LightTexture;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/** One baked tile turned into a GPU mesh (32x32 quads + edge skirts). */
public final class LodTile {
    public final int level, tx, tz;
    public VertexBuffer vb;
    public long lastUsed;

    public LodTile(int level, int tx, int tz) {
        this.level = level;
        this.tx = tx;
        this.tz = tz;
    }

    private static final int N = 65;

    public boolean build(LodMap map) {
        short[] h = new short[N * N];
        short[] c = new short[N * N];
        try {
            Path f = map.dir.resolve("L" + level + "_" + tx + "_" + tz + ".bin");
            byte[] comp = Files.readAllBytes(f);
            Inflater inf = new Inflater();
            inf.setInput(comp);
            byte[] raw = new byte[4 + N * N * 4];
            int off = 0;
            while (off < raw.length && !inf.finished()) off += inf.inflate(raw, off, raw.length - off);
            inf.end();
            ByteBuffer bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
            bb.position(4);
            for (int i = 0; i < N * N; i++) h[i] = bb.getShort();
            for (int i = 0; i < N * N; i++) c[i] = bb.getShort();
        } catch (IOException | DataFormatException e) {
            return false;
        }
        double cell = map.cell(level);
        double x0 = map.originX + (double) tx * map.tile * cell;
        double z0 = map.originZ + (double) tz * map.tile * cell;
        float drop = 1.5f * level;
        int light = LightTexture.pack(15, 15);
        BufferBuilder b = new BufferBuilder(140_000);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_LIGHTMAP);
        final int S = 2;
        for (int j = 0; j < N - 1; j += S) {
            for (int i = 0; i < N - 1; i += S) {
                int[] ix = {i, i + S, i + S, i};
                int[] iz = {j, j, j + S, j + S};
                boolean ok = true;
                for (int q = 0; q < 4; q++) if (h[Math.min(iz[q], N - 1) * N + Math.min(ix[q], N - 1)] < -30000) ok = false;
                if (!ok) continue;
                for (int q = 0; q < 4; q++) vertex(b, h, c, ix[q], iz[q], x0, z0, cell, drop, light, 1f, 0f);
            }
        }
        // skirts hide cracks between tiles of different detail
        float depth = (float) (cell * 3 + 6);
        for (int s = 0; s < N - 1; s += S) {
            skirt(b, h, c, s, 0, s + S, 0, x0, z0, cell, drop, depth, light);
            skirt(b, h, c, s, N - 1, s + S, N - 1, x0, z0, cell, drop, depth, light);
            skirt(b, h, c, 0, s, 0, s + S, x0, z0, cell, drop, depth, light);
            skirt(b, h, c, N - 1, s, N - 1, s + S, x0, z0, cell, drop, depth, light);
        }
        BufferBuilder.RenderedBuffer rb = b.end();
        vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vb.bind();
        vb.upload(rb);
        VertexBuffer.unbind();
        return true;
    }

    private void skirt(BufferBuilder b, short[] h, short[] c, int ia, int ja, int ib, int jb, double x0, double z0,
                       double cell, float drop, float depth, int light) {
        if (h[ja * N + ia] < -30000 || h[jb * N + ib] < -30000) return;
        vertex(b, h, c, ia, ja, x0, z0, cell, drop, light, 1f, 0f);
        vertex(b, h, c, ib, jb, x0, z0, cell, drop, light, 1f, 0f);
        vertex(b, h, c, ib, jb, x0, z0, cell, drop, light, 0.6f, depth);
        vertex(b, h, c, ia, ja, x0, z0, cell, drop, light, 0.6f, depth);
    }

    private void vertex(BufferBuilder b, short[] h, short[] c, int i, int j, double x0, double z0, double cell,
                        float drop, int light, float mul, float extraDrop) {
        i = Math.min(i, N - 1);
        j = Math.min(j, N - 1);
        int idx = j * N + i;
        float y = h[idx] - drop - extraDrop;
        int col = c[idx] & 0xFFFF;
        float r = ((col >> 11) & 31) / 31f, g = ((col >> 5) & 63) / 63f, bl = (col & 31) / 31f;
        // slope shading so far hills keep their shape
        float dx = hAt(h, i - 2, j, h[idx]) - hAt(h, i + 2, j, h[idx]);
        float dz = hAt(h, i, j - 2, h[idx]) - hAt(h, i, j + 2, h[idx]);
        float slope = (float) ((dx * 0.6 + dz * 0.4) / (4 * cell));
        float shade = Math.max(0.55f, Math.min(1.15f, 0.88f + slope * 0.9f)) * mul;
        r = Math.min(1f, r * shade);
        g = Math.min(1f, g * shade);
        bl = Math.min(1f, bl * shade);
        b.vertex((float) (x0 + i * cell), y, (float) (z0 + j * cell)).color(r, g, bl, 1f).uv2(light).endVertex();
    }

    private static float hAt(short[] h, int i, int j, float fallback) {
        i = Math.max(0, Math.min(N - 1, i));
        j = Math.max(0, Math.min(N - 1, j));
        short v = h[j * N + i];
        return v < -30000 ? fallback : v;
    }

    public void close() {
        if (vb != null) {
            vb.close();
            vb = null;
        }
    }
}
