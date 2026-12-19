package com.taczrooms.server;

/** Added into SHOOTER_UNIFIED: attachments are only applied automatically if -Dshooter.autoattach=true, or once on request. */
public final class AttachGate {
    public static volatile boolean once;

    public static boolean allowed() {
        return once || Boolean.getBoolean("shooter.autoattach");
    }
}
