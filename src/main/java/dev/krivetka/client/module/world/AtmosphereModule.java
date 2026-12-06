package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxParticle;
import dev.krivetka.client.render.fx.FxParticles;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.MinecraftClient;

/** Tints the fog/horizon color (which also colors the lower sky) and adds glowing particles floating in the air. */
public final class AtmosphereModule extends Module {
    public static AtmosphereModule INSTANCE;
    public final ColorSetting tint = color("tint", "Tint", "Atmosphere color", 0xFFFF8FA3);
    public final NumberSetting strength = num("strength", "Strength", "How strongly the tint is applied", 40, 0, 100, 1, "%");
    public final NumberSetting saturation = num("saturation", "Saturation", "Fog color saturation", 100, 0, 200, 5, "%");
    public final BoolSetting motes = bool("motes", "Glowing sky particles", "Soft glowing particles floating in the air and sky", true);
    public final ModeSetting moteStyle = mode("mote_style", "Particle style", "Look of the floating particles", "Orbs", "Orbs", "Stars", "Sparkles", "Bloom").visibleWhen(motes::on);
    public final NumberSetting moteCount = num("mote_count", "Particle amount", "Particles per second", 6, 1, 30, 1).visibleWhen(motes::on);
    public final NumberSetting moteSize = num("mote_size", "Particle size", "Size of the floating particles", 0.14, 0.04, 0.5, 0.01).visibleWhen(motes::on);
    public final BoolSetting moteTint = bool("mote_tint", "Use tint colour", "Particles use the atmosphere tint (off = own colour)", true).visibleWhen(motes::on);
    public final ColorSetting moteColor = color("mote_color", "Particle colour", "Own colour of the particles", 0xFFFFE6A8).visibleWhen(() -> motes.on() && !moteTint.on());
    private float acc;

    public AtmosphereModule() {
        super("atmosphere", "Atmosphere", "Fog / horizon colour mood and glowing particles floating in the sky", Category.WORLD, false);
        INSTANCE = this;
    }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!motes.on() || mc.player == null || mc.world == null || mc.isPaused()) return;
        acc += moteCount.f() / 20f;
        var r = FxParticles.rnd();
        var p = mc.player;
        while (acc >= 1) {
            acc--;
            double a = r.nextDouble() * Math.PI * 2, d = 6 + r.nextDouble() * 22;
            double x = p.getX() + Math.cos(a) * d, z = p.getZ() + Math.sin(a) * d, y = p.getY() + 1 + r.nextDouble() * 18;
            int c = moteTint.on() ? ColorUtil.lerp(tint.argb() | 0xFF000000, 0xFFFFFFFF, 0.35f) : moteColor.argb() | 0xFF000000;
            String tex = switch (moteStyle.get()) { case "Stars" -> "star"; case "Sparkles" -> "twinkle"; case "Bloom" -> "bloom"; default -> "orb"; };
            FxParticle f = new FxParticle(tex, x, y, z, 0, 0.006 + r.nextDouble() * 0.01, 0, 160 + r.nextInt(120), moteSize.f() * (0.6f + r.nextFloat() * 0.8f), ColorUtil.withAlpha(c, 220))
                    .physics(-0.0001f, 0.99f, false).wander(0.003f).shrink(false).spin((r.nextFloat() - 0.5f) * 0.04f);
            f.additive(true);
            FxParticles.add(f);
        }
    }
}
