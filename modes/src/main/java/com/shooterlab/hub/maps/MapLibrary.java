package com.shooterlab.hub.maps;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.shooterlab.hub.ShooterHub;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Finds map templates in .minecraft/shooter_maps or .minecraft/maps (layout of SHOOTER_MAPS.zip:
 * multiplayer/<Map>, BR/<Map>) and starts them from a fresh copy in saves/ so a map is always reset.
 */
public final class MapLibrary {
    public static final String SUFFIX = " [MATCH]";

    private MapLibrary() {}

    private static Path gameDir() {
        return Minecraft.getInstance().gameDirectory.toPath();
    }

    public static Path savesDir() {
        return gameDir().resolve("saves");
    }

    public static List<MapInfo> list() {
        List<MapInfo> out = new ArrayList<>();
        for (String root : new String[]{"shooter_maps", "maps"}) {
            Path base = gameDir().resolve(root);
            for (String group : new String[]{"multiplayer", "BR"}) {
                Path g = base.resolve(group);
                if (!Files.isDirectory(g)) continue;
                try (DirectoryStream<Path> ds = Files.newDirectoryStream(g)) {
                    for (Path p : ds) {
                        if (!Files.isDirectory(p) || !Files.exists(p.resolve("level.dat"))) continue;
                        out.add(read(p, group));
                    }
                } catch (IOException e) {
                    ShooterHub.LOGGER.warn("map scan failed {}", g, e);
                }
            }
        }
        out.sort(Comparator.comparing(MapInfo::type).thenComparing(MapInfo::name));
        return out;
    }

    private static MapInfo read(Path folder, String group) {
        String id = folder.getFileName().toString();
        String name = id.replace('_', ' ');
        String type = group.equals("BR") ? "battle_royale" : "multiplayer";
        int w = 0, d = 0;
        Path meta = folder.resolve("shooter_map.json");
        if (Files.exists(meta)) {
            try (Reader r = Files.newBufferedReader(meta)) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                if (o.has("name")) name = o.get("name").getAsString();
                if (o.has("type")) type = o.get("type").getAsString();
                JsonArray b = o.getAsJsonArray("bounds");
                w = b.get(2).getAsInt() - b.get(0).getAsInt() + 1;
                d = b.get(3).getAsInt() - b.get(1).getAsInt() + 1;
            } catch (Exception e) {
                ShooterHub.LOGGER.warn("bad shooter_map.json in {}", folder, e);
            }
        }
        return new MapInfo(id, name, type, folder, w, d);
    }

    public static MapInfo findById(String id) {
        for (MapInfo m : list()) if (m.id().equals(id)) return m;
        return null;
    }

    public static long sizeOf(Path folder) {
        AtomicLong total = new AtomicLong();
        try {
            Files.walkFileTree(folder, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                    total.addAndGet(a.size());
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) {
        }
        return total.get();
    }

    public static void deleteTree(Path p) throws IOException {
        if (!Files.exists(p)) return;
        Files.walkFileTree(p, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                Files.delete(f);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
                Files.delete(d);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Replaces saves/<id> [MATCH] with a fresh copy of the template. Blocking: call from a worker thread. */
    public static void freshCopy(MapInfo m, AtomicLong copied) throws IOException {
        Path dest = savesDir().resolve(m.sessionName());
        deleteTree(dest);
        Files.createDirectories(dest);
        Files.walkFileTree(m.folder(), new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) throws IOException {
                Files.createDirectories(dest.resolve(m.folder().relativize(d).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                Files.copy(f, dest.resolve(m.folder().relativize(f).toString()), StandardCopyOption.REPLACE_EXISTING);
                copied.addAndGet(a.size());
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
