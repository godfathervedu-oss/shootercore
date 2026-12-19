package com.shooterlab.hub;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Opens the training range world: any save whose folder name contains "training" or "range". */
public final class TrainingRange {
    private TrainingRange() {}

    public static String findSave() {
        Path saves = Minecraft.getInstance().gameDirectory.toPath().resolve("saves");
        if (!Files.isDirectory(saves)) return null;
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(saves)) {
            for (Path p : ds) {
                if (!Files.isDirectory(p) || !Files.exists(p.resolve("level.dat"))) continue;
                String name = p.getFileName().toString();
                String l = name.toLowerCase(Locale.ROOT);
                if (l.contains("training") || l.contains("range")) return name;
            }
        } catch (IOException e) {
            ShooterHub.LOGGER.warn("training range scan failed", e);
        }
        return null;
    }

    public static void launch(Screen from) {
        Minecraft mc = Minecraft.getInstance();
        String save = findSave();
        if (save == null) {
            mc.setScreen(new InfoScreen(from, "TRAINING RANGE", List.of(
                    "No training range map is installed yet.",
                    "",
                    "Put a map folder in the saves folder and name it with",
                    "\"Training Range\" (any name containing training or range).",
                    "The hub then opens it from here with one tap.",
                    "",
                    "Map ideas and links: modes/RESEARCH.md on branch modes.")));
            return;
        }
        ShooterHub.LOGGER.info("opening training range save {}", save);
        mc.createWorldOpenFlows().openWorld(save, () -> mc.setScreen(from));
    }
}
