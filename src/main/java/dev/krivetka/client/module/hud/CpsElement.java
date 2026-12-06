package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.InputStats;
import net.minecraft.client.MinecraftClient;

/** Clicks per second for the left/right mouse button over a configurable interval. */
public final class CpsElement extends TextElement {
    private final ModeSetting buttons = mode("buttons", "Buttons", "Which buttons to count", "Both", "Both", "Left", "Right");
    private final NumberSetting interval = num("interval", "Interval", "Time window the clicks are averaged over", 1000, 250, 3000, 250, " ms");
    private final ModeSetting style = mode("style", "Style", "Text layout", "L | R", "L | R", "Two lines");
    private final BoolSetting best = bool("best", "Show best", "Highest CPS this session", false);
    public CpsElement() { super("hud_cps", "CPS", "Clicks per second counter", false, 0.0, 0.0); }

    @Override protected boolean compute(MinecraftClient mc) {
        long win = interval.get().longValue();
        String l = fmt(InputStats.cps(0, win)), r = fmt(InputStats.cps(1, win));
        fill(l, r, InputStats.bestLeft + " | " + InputStats.bestRight);
        return true;
    }
    private static String fmt(double v) { return v >= 10 || Math.abs(v - Math.round(v)) < 0.05 ? String.valueOf(Math.round(v)) : String.format("%.1f", v); }
    private void fill(String l, String r, String b) {
        int i = 0;
        if (style.is("Two lines") || !buttons.is("Both")) {
            if (!buttons.is("Right")) set(i++, "LMB", l);
            if (!buttons.is("Left")) set(i++, "RMB", r);
        } else set(i++, "CPS", l + " | " + r);
        if (best.on()) set(i, "Best", b);
    }
    @Override protected void sample() { fill("12", "4", "15 | 8"); }
}
