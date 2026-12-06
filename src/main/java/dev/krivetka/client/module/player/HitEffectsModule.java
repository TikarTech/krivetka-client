package dev.krivetka.client.module.player;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxParticle;
import dev.krivetka.client.render.fx.FxParticles;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

/** Glowing custom particle bursts (with physics) when you hit an entity. Purely visual. */
public final class HitEffectsModule extends Module {
    public static HitEffectsModule INSTANCE;
    public final ModeSetting style = mode("style", "Style", "Particle look", "Orbs", "Orbs", "Stars", "Hearts", "Sparks", "Snow", "Bloom", "Mixed", "Vanilla");
    public final NumberSetting count = num("count", "Count", "Particles per hit", 18, 1, 60, 1);
    public final NumberSetting speed = num("speed", "Speed", "Burst speed", 0.22, 0.05, 0.8, 0.01).visibleWhen(this::custom);
    public final NumberSetting size = num("size", "Size", "Particle size", 0.14, 0.04, 0.5, 0.01).visibleWhen(this::custom);
    public final NumberSetting life = num("life", "Lifetime", "How long particles live", 35, 8, 100, 1, " t").visibleWhen(this::custom);
    public final BoolSetting physics = bool("physics", "Physics", "Gravity and bouncing off blocks", true).visibleWhen(this::custom);
    public final BoolSetting glow = bool("glow", "Glow", "Additive glowing blend", true).visibleWhen(this::custom);
    public final BoolSetting flash = bool("flash", "Hit flash", "Bright bloom flash at the hit point", true).visibleWhen(this::custom);
    public final ModeSetting colorMode = mode("color_mode", "Color", "Colour scheme", "Theme", FxColor.MODES).visibleWhen(this::custom);
    public final ColorSetting customColor = color("color", "Custom color", "Used with the Custom scheme", 0xFFFF6B9A).visibleWhen(() -> custom() && colorMode.is("Custom"));
    public final ModeSetting type = mode("type", "Vanilla particle", "Particle used by the Vanilla style", "Crit", "Crit", "Magic", "Heart", "Flame", "Soul", "End Rod", "Spark")
            .visibleWhen(() -> style.is("Vanilla"));
    public final NumberSetting spread = num("spread", "Spread", "How wide particles spread", 0.4, 0.1, 1.5, 0.05).visibleWhen(() -> style.is("Vanilla"));

    public HitEffectsModule() {
        super("hit_effects", "Hit Effects", "Glowing particle bursts when you hit something", Category.COMBAT_VISUALS, false);
        INSTANCE = this;
    }

    private boolean custom() { return !style.is("Vanilla"); }

    /** Number of hits handled (diagnostics / tests). */
    public int hits;

    public void onHit(Entity target) {
        hits++;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || target == null) return;
        double cx = target.getX(), cy = target.getY() + target.getHeight() * 0.6, cz = target.getZ();
        if (custom()) {
            int n = count.i();
            FxParticles.burst(cx, cy, cz, n, style.get(), speed.f(), size.f(), life.i(), physics.on(), glow.on(),
                    i -> FxColor.get(colorMode.get(), customColor.argb(), i / (float) n));
            if (flash.on()) {
                FxParticles.add(new FxParticle("bloom", cx, cy, cz, 0, 0, 0, 8, target.getWidth() * 1.4f,
                        FxColor.get(colorMode.get(), customColor.argb(), 0)).physics(0, 1, false).shrink(false));
            }
            return;
        }
        ParticleEffect p = particle(type.get());
        var rnd = mc.world.random;
        double s = spread.get();
        for (int i = 0; i < count.i(); i++) {
            mc.world.addParticleClient(p, cx + (rnd.nextDouble() - .5) * s * 2, cy + (rnd.nextDouble() - .5) * s * 2, cz + (rnd.nextDouble() - .5) * s * 2,
                    (rnd.nextDouble() - .5) * s, rnd.nextDouble() * s * 0.5, (rnd.nextDouble() - .5) * s);
        }
    }

    public static ParticleEffect particle(String name) {
        return switch (name) {
            case "Magic" -> ParticleTypes.ENCHANTED_HIT;
            case "Heart" -> ParticleTypes.HEART;
            case "Flame" -> ParticleTypes.FLAME;
            case "Soul" -> ParticleTypes.SOUL_FIRE_FLAME;
            case "End Rod" -> ParticleTypes.END_ROD;
            case "Spark" -> ParticleTypes.ELECTRIC_SPARK;
            default -> ParticleTypes.CRIT;
        };
    }
}
