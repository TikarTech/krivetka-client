package dev.krivetka.client.module;

import dev.krivetka.client.notification.Notifications;

/** "Preview 10 s": switches a module on for ten seconds so its effect can be seen, then restores the previous state. */
public final class ModulePreview {
    private ModulePreview() {}
    public static final long DURATION = 10_000;
    private static Module mod;
    private static long until;
    private static boolean wasOn;

    public static void start(Module m) {
        stop();
        if (m == null || !m.toggleable()) return;
        wasOn = m.isEnabled();
        mod = m;
        until = System.currentTimeMillis() + DURATION;
        if (!wasOn) m.setEnabled(true);
        Notifications.info(m.name(), wasOn ? "Already on - showing it for 10 seconds" : "Preview for 10 seconds");
    }

    public static void tick() { if (mod != null && System.currentTimeMillis() > until) stop(); }

    public static void stop() {
        Module m = mod;
        mod = null;
        if (m != null && !wasOn && m.isEnabled()) m.setEnabled(false);
    }

    public static boolean active(Module m) { return m != null && m == mod; }
    /** Seconds left (0 when not previewing). */
    public static int secondsLeft(Module m) { return active(m) ? (int) Math.ceil(Math.max(0, until - System.currentTimeMillis()) / 1000.0) : 0; }
}
