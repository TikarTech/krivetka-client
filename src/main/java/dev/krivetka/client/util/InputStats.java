package dev.krivetka.client.util;

import java.util.ArrayDeque;

/** Mouse click timestamps for CPS counters (only in-game clicks, no screen open). */
public final class InputStats {
    private InputStats() {}
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    public static long lastLeft, lastRight;
    public static int bestLeft, bestRight;

    public static synchronized void click(int button) {
        long now = System.currentTimeMillis();
        if (button == 0) { LEFT.addLast(now); lastLeft = now; }
        else if (button == 1) { RIGHT.addLast(now); lastRight = now; }
    }

    /** Clicks within the last windowMs, scaled to clicks per second. */
    public static synchronized double cps(int button, long windowMs) {
        ArrayDeque<Long> q = button == 0 ? LEFT : RIGHT;
        long now = System.currentTimeMillis();
        while (!q.isEmpty() && now - q.peekFirst() > 5000) q.pollFirst();
        int n = 0;
        for (long t : q) if (now - t <= windowMs) n++;
        double v = n * 1000.0 / Math.max(100, windowMs);
        if (button == 0) bestLeft = Math.max(bestLeft, (int) Math.round(v)); else bestRight = Math.max(bestRight, (int) Math.round(v));
        return v;
    }
    public static boolean shift() {
        var w = net.minecraft.client.MinecraftClient.getInstance().getWindow();
        return net.minecraft.client.util.InputUtil.isKeyPressed(w, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT) || net.minecraft.client.util.InputUtil.isKeyPressed(w, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT);
    }
    public static boolean keyDown(int key) {
        if (key <= 0) return false;
        return net.minecraft.client.util.InputUtil.isKeyPressed(net.minecraft.client.MinecraftClient.getInstance().getWindow(), key);
    }
}
