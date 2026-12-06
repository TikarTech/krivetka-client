package dev.krivetka.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

/**
 * Interface scale for KRIVETKA screens (Theme > Menu scale). The screen is laid out in a virtual
 * resolution (real / factor) and drawn with a matrix scale; mouse coordinates are converted in Mouse.scaleX/Y.
 */
public final class UiScale {
    private UiScale() {}

    public static float factor(Screen s) {
        if (!(s instanceof KrivetkaScreen)) return 1f;
        float f = Theme.uiScale();
        if (Math.abs(f - 1f) < 0.001f) return 1f;
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = mc.getWindow().getScaledWidth(), h = mc.getWindow().getScaledHeight();
        // never make the virtual screen smaller than 320x220 (menus must still fit)
        f = Math.min(f, Math.max(1f, Math.min(w / 320f, h / 220f)));
        return Math.max(0.5f, f);
    }

    public static float current() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc == null ? 1f : factor(mc.currentScreen);
    }
}
