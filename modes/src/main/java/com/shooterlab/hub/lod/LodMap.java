package com.shooterlab.hub.lod;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.shooterlab.hub.ShooterHub;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Index of baked far-terrain tiles of one map (folder lod/ with index.json and L{level}_{tx}_{tz}.bin). */
public final class LodMap {
    public final Path dir;
    public final int originX, originZ, base, tile, levels;
    /** per level: tile key -> {minH, maxH} */
    private final Map<Long, int[]>[] tiles;

    @SuppressWarnings("unchecked")
    private LodMap(Path dir, JsonObject o) {
        this.dir = dir;
        JsonArray org = o.getAsJsonArray("origin");
        originX = org.get(0).getAsInt();
        originZ = org.get(1).getAsInt();
        base = o.get("base").getAsInt();
        tile = o.get("tile").getAsInt();
        levels = o.get("levels").getAsInt();
        tiles = new Map[levels + 1];
        JsonObject t = o.getAsJsonObject("tiles");
        for (int k = 1; k <= levels; k++) {
            tiles[k] = new HashMap<>();
            if (!t.has(String.valueOf(k))) continue;
            for (JsonElement e : t.getAsJsonArray(String.valueOf(k))) {
                JsonArray a = e.getAsJsonArray();
                tiles[k].put(key(k, a.get(0).getAsInt(), a.get(1).getAsInt()), new int[]{a.get(2).getAsInt(), a.get(3).getAsInt()});
            }
        }
    }

    public static LodMap load(Path dir) {
        try (Reader r = Files.newBufferedReader(dir.resolve("index.json"))) {
            return new LodMap(dir, JsonParser.parseReader(r).getAsJsonObject());
        } catch (Exception e) {
            ShooterHub.LOGGER.warn("LOD index unreadable in {}", dir, e);
            return null;
        }
    }

    public static long key(int k, int tx, int tz) {
        return ((long) k << 56) | ((long) (tx & 0xFFFFFF) << 28) | (tz & 0xFFFFFFFL);
    }

    public int[] bounds(int k, int tx, int tz) {
        return tiles[k].get(key(k, tx, tz));
    }

    public Iterable<Long> level(int k) {
        return tiles[k].keySet();
    }

    public double cell(int k) {
        return base * (double) (1 << (k - 1));
    }

    public double tileSize(int k) {
        return tile * cell(k);
    }

    public static int keyTx(long key) {
        return (int) ((key >> 28) & 0xFFFFFFL);
    }

    public static int keyTz(long key) {
        return (int) (key & 0xFFFFFFFL);
    }
}
