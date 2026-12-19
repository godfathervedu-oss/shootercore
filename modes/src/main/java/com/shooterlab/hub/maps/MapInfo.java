package com.shooterlab.hub.maps;

import java.nio.file.Path;

/** A map template found on disk (never played directly: a fresh copy is made each time). */
public record MapInfo(String id, String name, String type, Path folder, int width, int depth) {
    public String sessionName() {
        return id + " [MATCH]";
    }
}
