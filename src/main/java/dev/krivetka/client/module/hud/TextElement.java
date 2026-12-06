package dev.krivetka.client.module.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Element that renders cached label/value lines refreshed in update(). */
public abstract class TextElement extends HudElement {
    protected final String[] labels = new String[8];
    protected final String[] values = new String[8];
    protected int lines;

    protected TextElement(String id, String name, String desc, boolean on, double x, double y) { super(id, name, desc, on, x, y); }

    protected void set(int i, String label, String value) { labels[i] = label; values[i] = value; lines = Math.max(lines, i + 1); }

    /** Fill lines for the live game. Return false if not available (e.g. no world). */
    protected abstract boolean compute(MinecraftClient mc);
    /** Fill sample lines for the editor preview. */
    protected abstract void sample();

    @Override public void update() {
        lines = 0;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || !compute(mc)) lines = 0;
    }

    @Override protected boolean hasContent(boolean preview) {
        if (lines == 0 && preview) sample();
        return lines > 0;
    }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        drawLines(ctx, labels, values, lines);
    }
}
