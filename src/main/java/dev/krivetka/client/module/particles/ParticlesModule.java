package dev.krivetka.client.module.particles;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;

public final class ParticlesModule extends Module {
    public static ParticlesModule INSTANCE;
    public final NumberSetting density = num("density", "Amount", "Particle amount multiplier", 1, 0, 3, 0.05, "x");
    public final NumberSetting size = num("size", "Size", "Particle size multiplier", 1, 0.2, 3, 0.05, "x");
    public final BoolSetting tint = bool("tint", "Custom color", "Tint billboard particles", false);
    public final ColorSetting color = color("color", "Color", "Particle tint color", 0xFFFF8FA3);
    public final BoolSetting rainbow = bool("rainbow", "Rainbow", "Cycle colors over time", false);
    public ParticlesModule() {
        super("particles", "Particles", "Controls amount, size and color of particles", Category.PARTICLES, false);
        INSTANCE = this;
    }
    public int currentColor() {
        if (!rainbow.on()) return color.argb();
        float h = (System.currentTimeMillis() % 4000L) / 4000f;
        return java.awt.Color.HSBtoRGB(h, 0.6f, 1f);
    }
}
