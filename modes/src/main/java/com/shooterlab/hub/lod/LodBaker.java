package com.shooterlab.hub.lod;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.shooterlab.hub.ShooterHub;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.Deflater;

/**
 * Builds the far-terrain tiles (same format as the offline baker) from a world's region files, so any world can get LOD.
 * Run on a worker thread. Only saved chunks are included, so save and quit once before baking a world you just explored.
 */
public final class LodBaker {
    private static final int MAX_CELLS = 4096;   // 16384 blocks across at 4 blocks per cell
    private static final short NONE = -32768;

    private LodBaker() {}

    public static boolean bake(Path world, Path out, double centreX, double centreZ, Consumer<String> say) throws IOException {
        Path regionDir = world.resolve("region");
        if (!Files.isDirectory(regionDir)) {
            say.accept("no region folder in this world");
            return false;
        }
        List<int[]> regions = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(regionDir, "r.*.*.mca")) {
            for (Path p : ds) {
                String[] a = p.getFileName().toString().split("\\.");
                if (Files.size(p) < 8192) continue;
                regions.add(new int[]{Integer.parseInt(a[1]), Integer.parseInt(a[2])});
            }
        }
        if (regions.isEmpty()) {
            say.accept("no saved terrain found yet");
            return false;
        }
        int cr = (int) Math.floor(centreX / 512), cz = (int) Math.floor(centreZ / 512);
        int maxR = MAX_CELLS / 128 / 2;
        regions.removeIf(r -> Math.abs(r[0] - cr) > maxR - 1 || Math.abs(r[1] - cz) > maxR - 1);
        int rxMin = Integer.MAX_VALUE, rzMin = Integer.MAX_VALUE, rxMax = Integer.MIN_VALUE, rzMax = Integer.MIN_VALUE;
        for (int[] r : regions) {
            rxMin = Math.min(rxMin, r[0]); rxMax = Math.max(rxMax, r[0]);
            rzMin = Math.min(rzMin, r[1]); rzMax = Math.max(rzMax, r[1]);
        }
        int ox = rxMin * 512 - 256, oz = rzMin * 512 - 256;
        int w = (((rxMax - rxMin + 1) * 128 + 64) + 63) / 64 * 64, h = (((rzMax - rzMin + 1) * 128 + 64) + 63) / 64 * 64;
        short[] hs = new short[w * h];
        int[] cs = new int[w * h];
        java.util.Arrays.fill(hs, NONE);
        int done = 0;
        for (int[] r : regions) {
            say.accept("sampling region " + (++done) + "/" + regions.size());
            sampleRegion(regionDir.resolve("r." + r[0] + "." + r[1] + ".mca"), world.resolve("region"), r[0], r[1], rxMin, rzMin, w, hs, cs);
        }
        Files.createDirectories(out);
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(out)) {
            for (Path p : ds) Files.deleteIfExists(p);
        }
        JsonObject index = new JsonObject();
        index.addProperty("format", 1);
        JsonArray org = new JsonArray();
        org.add(ox);
        org.add(oz);
        index.add("origin", org);
        index.addProperty("base", 4);
        index.addProperty("tile", 64);
        index.addProperty("levels", 5);
        JsonObject tiles = new JsonObject();
        short[] ch = hs;
        int[] cc = cs;
        int cw = w, chh = h;
        for (int k = 1; k <= 5; k++) {
            JsonArray list = new JsonArray();
            for (int tz = 0; tz * 64 < chh; tz++) {
                for (int tx = 0; tx * 64 < cw; tx++) {
                    int[] mm = writeTile(out, k, tx, tz, ch, cc, cw, chh);
                    if (mm != null) {
                        JsonArray e = new JsonArray();
                        e.add(tx); e.add(tz); e.add(mm[0]); e.add(mm[1]);
                        list.add(e);
                    }
                }
            }
            tiles.add(String.valueOf(k), list);
            say.accept("level " + k + ": " + list.size() + " tiles");
            if (k < 5) {
                int nw = cw / 2, nh = chh / 2;
                short[] nhs = new short[nw * nh];
                int[] ncs = new int[nw * nh];
                for (int z = 0; z < nh; z++) {
                    for (int x = 0; x < nw; x++) {
                        int n = 0, sh = 0, sr = 0, sg = 0, sb = 0;
                        for (int dz = 0; dz < 2; dz++) {
                            for (int dx = 0; dx < 2; dx++) {
                                int i = (z * 2 + dz) * cw + x * 2 + dx;
                                if (ch[i] > -30000) {
                                    n++; sh += ch[i];
                                    sr += (cc[i] >> 16) & 255; sg += (cc[i] >> 8) & 255; sb += cc[i] & 255;
                                }
                            }
                        }
                        int o = z * nw + x;
                        if (n == 0) nhs[o] = NONE;
                        else {
                            nhs[o] = (short) Math.round(sh / (float) n);
                            ncs[o] = ((sr / n) << 16) | ((sg / n) << 8) | (sb / n);
                        }
                    }
                }
                ch = nhs; cc = ncs; cw = nw; chh = nh;
            }
        }
        index.add("tiles", tiles);
        Files.writeString(out.resolve("index.json"), index.toString());
        return true;
    }

    private static int[] writeTile(Path out, int k, int tx, int tz, short[] hs, int[] cs, int w, int h) throws IOException {
        final int N = 65;
        ByteBuffer bb = ByteBuffer.allocate(4 + N * N * 4).order(ByteOrder.LITTLE_ENDIAN);
        int mn = Integer.MAX_VALUE, mx = Integer.MIN_VALUE, valid = 0;
        short[] th = new short[N * N];
        short[] tc = new short[N * N];
        for (int j = 0; j < N; j++) {
            for (int i = 0; i < N; i++) {
                int x = tx * 64 + i, z = tz * 64 + j;
                int o = j * N + i;
                if (x < w && z < h && hs[z * w + x] > -30000) {
                    short v = hs[z * w + x];
                    th[o] = v;
                    int c = cs[z * w + x];
                    int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                    tc[o] = (short) (((r >> 3) << 11) | ((g >> 2) << 5) | (b >> 3));
                    mn = Math.min(mn, v); mx = Math.max(mx, v); valid++;
                } else th[o] = NONE;
            }
        }
        if (valid < 4) return null;
        bb.putShort((short) mn).putShort((short) mx);
        for (short s : th) bb.putShort(s);
        for (short s : tc) bb.putShort(s);
        Deflater d = new Deflater(9);
        d.setInput(bb.array());
        d.finish();
        byte[] buf = new byte[bb.array().length + 64];
        int len = d.deflate(buf);
        d.end();
        Files.write(out.resolve("L" + k + "_" + tx + "_" + tz + ".bin"), java.util.Arrays.copyOf(buf, len));
        return new int[]{mn, mx};
    }

    private static void sampleRegion(Path file, Path dir, int rx, int rz, int rxMin, int rzMin, int w, short[] hs, int[] cs) {
        try (RegionFile rf = new RegionFile(file, dir, false)) {
            for (int cx = 0; cx < 32; cx++) {
                for (int cz = 0; cz < 32; cz++) {
                    ChunkPos cp = new ChunkPos(rx * 32 + cx, rz * 32 + cz);
                    if (!rf.hasChunk(cp)) continue;
                    try (DataInputStream in = rf.getChunkDataInputStream(cp)) {
                        if (in == null) continue;
                        CompoundTag tag = NbtIo.read(in);
                        sampleChunk(tag, ((rx - rxMin) * 128 + cx * 4 + 64), ((rz - rzMin) * 128 + cz * 4 + 64), w, hs, cs);
                    } catch (Exception ignored) {
                    }
                }
            }
        } catch (IOException e) {
            ShooterHub.LOGGER.warn("LOD bake: cannot read {}", file, e);
        }
    }

    private static void sampleChunk(CompoundTag tag, int gx, int gz, int w, short[] hs, int[] cs) {
        ListTag secs = tag.getList("sections", Tag.TAG_COMPOUND);
        int n = secs.size();
        String[][] pal = new String[n][];
        int[][] idx = new int[n][];
        int[] ys = new int[n];
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            CompoundTag s = secs.getCompound(i);
            ys[i] = s.getByte("Y");
            order[i] = i;
        }
        java.util.Arrays.sort(order, (a, b) -> Integer.compare(ys[b], ys[a]));
        for (int sx = 0; sx < 4; sx++) {
            for (int sz = 0; sz < 4; sz++) {
                int lx = sx * 4 + 2, lz = sz * 4 + 2;
                int waterTop = Integer.MIN_VALUE;
                String hitName = null;
                int hitY = 0;
                outer:
                for (int oi = 0; oi < n; oi++) {
                    int si = order[oi];
                    CompoundTag bs = secs.getCompound(si).getCompound("block_states");
                    if (bs.isEmpty()) continue;
                    if (pal[si] == null) {
                        ListTag p = bs.getList("palette", Tag.TAG_COMPOUND);
                        pal[si] = new String[p.size()];
                        for (int q = 0; q < p.size(); q++) pal[si][q] = p.getCompound(q).getString("Name").replace("minecraft:", "");
                        if (bs.contains("data") && pal[si].length > 1) idx[si] = decode(bs.getLongArray("data"), pal[si].length);
                    }
                    for (int ly = 15; ly >= 0; ly--) {
                        String name = idx[si] == null ? pal[si][0] : pal[si][idx[si][(ly * 16 + lz) * 16 + lx]];
                        if (LodColors.SKIP.contains(name)) continue;
                        int y = ys[si] * 16 + ly;
                        if (name.equals("water")) {
                            if (waterTop == Integer.MIN_VALUE) waterTop = y;
                            continue;
                        }
                        hitName = name;
                        hitY = y;
                        break outer;
                    }
                }
                if (hitName == null && waterTop == Integer.MIN_VALUE) continue;
                int r, g, b, y;
                if (waterTop != Integer.MIN_VALUE) {
                    int floor = hitName != null ? hitY : waterTop - 30;
                    float t = Math.min(1f, Math.max(0, waterTop - floor) / 18f);
                    r = (int) (70 * (1 - t) + 18 * t);
                    g = (int) (150 * (1 - t) + 55 * t);
                    b = (int) (215 * (1 - t) + 120 * t);
                    y = waterTop;
                } else {
                    int[] c = LodColors.of(hitName);
                    r = c[0]; g = c[1]; b = c[2];
                    y = hitY;
                }
                int o = (gz + sz) * w + gx + sx;
                if (o >= 0 && o < hs.length) {
                    hs[o] = (short) y;
                    cs[o] = (r << 16) | (g << 8) | b;
                }
            }
        }
    }

    private static int[] decode(long[] data, int paletteSize) {
        int bits = Math.max(4, 32 - Integer.numberOfLeadingZeros(paletteSize - 1));
        int per = 64 / bits;
        long mask = (1L << bits) - 1;
        int[] out = new int[4096];
        for (int i = 0; i < 4096; i++) {
            int li = i / per;
            if (li >= data.length) break;
            out[i] = (int) ((data[li] >>> ((i % per) * bits)) & mask);
        }
        return out;
    }
}
