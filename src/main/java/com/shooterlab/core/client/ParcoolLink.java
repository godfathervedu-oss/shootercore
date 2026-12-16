package com.shooterlab.core.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** ParCool's slide and crawl are started by its Crawl key; Shooter Core presses that key for you (the key itself is unbound). */
public class ParcoolLink {
    private static KeyMapping crawl, fastRun;
    private static boolean searched;

    public static KeyMapping fastRunKey() { crawlKey(); return fastRun; }

    public static KeyMapping crawlKey() {
        if (!searched) {
            searched = true;
            for (KeyMapping km : Minecraft.getInstance().options.keyMappings) {
                if (km.getName().equals("key.parcool.Crawl")) crawl = km;
                if (km.getName().equals("key.parcool.FastRun")) fastRun = km;
            }
        }
        return crawl;
    }
}
