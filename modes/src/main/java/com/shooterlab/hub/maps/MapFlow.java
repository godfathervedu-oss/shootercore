package com.shooterlab.hub.maps;

import com.shooterlab.hub.OfflineTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Picks a map for the quick buttons (downloads the maps first when none are installed). */
public final class MapFlow {
    private static final Random RNG = new Random();
    private static String wantId;

    /** quick match on the map the player chose in the setup screen (null = random) */
    public static void quick(Screen from, OfflineTest.Kind kind, String mapId) {
        wantId = mapId;
        go(from, kind, false);
    }

    public static List<MapInfo> multiplayerMaps() {
        List<MapInfo> mp = new ArrayList<>();
        for (MapInfo m : MapLibrary.list()) if (m.type().equals("multiplayer")) mp.add(m);
        return mp;
    }

    private MapFlow() {}

    /** random multiplayer map, test match started for you */
    public static void quick(Screen from, OfflineTest.Kind kind) {
        go(from, kind, false);
    }

    /** the small range-like map (or any map), used by TRAINING RANGE and LOADOUT */
    public static void training(Screen from, OfflineTest.Kind kind) {
        go(from, kind, true);
    }

    /** random battle royale map */
    public static void battleRoyale(Screen from) {
        Minecraft mc = Minecraft.getInstance();
        java.util.function.Supplier<Screen> open = () -> {
            List<MapInfo> br = new ArrayList<>();
            for (MapInfo m : MapLibrary.list()) if (m.type().equals("battle_royale")) br.add(m);
            return br.isEmpty() ? from : new MapPrepScreen(from, br.get(RNG.nextInt(br.size())), OfflineTest.Kind.BR);
        };
        if (MapLibrary.list().isEmpty()) mc.setScreen(new MapDownloadScreen(from, open));
        else mc.setScreen(open.get());
    }

    private static void go(Screen from, OfflineTest.Kind kind, boolean small) {
        Minecraft mc = Minecraft.getInstance();
        if (MapLibrary.list().isEmpty()) mc.setScreen(new MapDownloadScreen(from, () -> pick(from, kind, small)));
        else mc.setScreen(pick(from, kind, small));
    }

    static Screen pick(Screen from, OfflineTest.Kind kind, boolean small) {
        List<MapInfo> all = MapLibrary.list();
        List<MapInfo> mp = new ArrayList<>();
        for (MapInfo m : all) if (m.type().equals("multiplayer")) mp.add(m);
        if (mp.isEmpty()) mp = all;
        if (mp.isEmpty()) return from;
        MapInfo m;
        if (small) {
            m = null;
            for (MapInfo c : mp) {
                String n = c.name().toLowerCase(Locale.ROOT);
                if (n.contains("range") || n.contains("training") || n.contains("yard")) {
                    m = c;
                    break;
                }
            }
            if (m == null) {
                m = mp.get(0);
                long best = Long.MAX_VALUE;
                for (MapInfo c : mp) {
                    long a = c.width() > 0 ? (long) c.width() * c.depth() : Long.MAX_VALUE - 1;
                    if (a < best) {
                        best = a;
                        m = c;
                    }
                }
            }
        } else {
            m = mp.get(RNG.nextInt(mp.size()));
            if (wantId != null) {
                for (MapInfo c : mp) if (c.id().equalsIgnoreCase(wantId) || c.name().equalsIgnoreCase(wantId)) m = c;
            }
            wantId = null;
        }
        return new MapPrepScreen(from, m, kind);
    }
}
