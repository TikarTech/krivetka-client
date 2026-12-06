package dev.krivetka.client.module.combat;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxParticles;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.sound.Sounds;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundEvents;

/** Critical Hit Effects: particle burst, optional sound and screen flash when the server confirms a critical hit. */
public final class CritEffectsModule extends Module implements GameEvents.Listener {
    public static CritEffectsModule INSTANCE;
    private final ModeSetting style = mode("style", "Particles", "Burst look", "Sparks", "Sparks", "Stars", "Orbs", "Hearts", "Mixed");
    private final NumberSetting count = num("count", "Amount", "Particles per crit", 18, 4, 60, 1);
    private final NumberSetting size = num("size", "Size", "Particle size", 0.12, 0.04, 0.4, 0.01);
    private final ModeSetting colorMode = mode("color_mode", "Color", "Colour scheme", "Custom", FxColor.MODES);
    private final ColorSetting custom = color("color", "Custom color", "Used with the Custom scheme", 0xFFFFC23D).visibleWhen(() -> colorMode.is("Custom"));
    private final BoolSetting sound = bool("sound", "Sound", "Play an extra sound on crits", false);
    private final NumberSetting pitch = num("pitch", "Pitch", "Sound pitch", 1.4, 0.5, 2, 0.1).visibleWhen(sound::on);
    private final BoolSetting flash = bool("flash", "Crosshair flash", "Pulse the custom crosshair", true);
    public int bursts;

    public CritEffectsModule() { super("crit_effects", "Critical Hit Effects", "Custom particles and sound on critical hits", Category.COMBAT_VISUALS, false); INSTANCE = this; }

    @Override public void onCrit(Entity t) {
        bursts++;
        FxParticles.burst(t.getX(), t.getY() + t.getHeight() * 0.6, t.getZ(), count.i(), style.get(), 0.25f, size.f(), 18, true, true,
                i -> FxColor.get(colorMode.get(), custom.argb(), i / (float) count.i()));
        if (sound.on()) Sounds.alert(SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, pitch.f());
        if (flash.on() && CrosshairModule.INSTANCE != null) CrosshairModule.INSTANCE.onHit();
    }
}
