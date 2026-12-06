package dev.krivetka.client.module.hud;

import net.minecraft.client.MinecraftClient;

public final class FpsElement extends TextElement {
    public FpsElement() { super("hud_fps", "FPS", "Frames per second", true, 0.0, 0.0); }
    @Override protected boolean compute(MinecraftClient mc) { set(0, "FPS", Integer.toString(mc.getCurrentFps())); return true; }
    @Override protected void sample() { set(0, "FPS", "144"); }
}
