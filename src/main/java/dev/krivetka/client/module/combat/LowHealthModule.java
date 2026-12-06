package dev.krivetka.client.module.combat;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.sound.Sounds;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundEvents;

/** Low Health Warning: pulsing vignette, text and heartbeat when your health is below a threshold. */
public final class LowHealthModule extends Module implements Overlays.Overlay {
    private final NumberSetting threshold = num("threshold", "Threshold", "Warn at or below this health", 6, 1, 19, 1, " hp");
    private final ColorSetting color = color("color", "Color", "Vignette colour", 0xFFFF1E3C);
    private final NumberSetting intensity = num("intensity", "Intensity", "Vignette strength", 60, 10, 100, 5, "%");
    private final BoolSetting pulse = bool("pulse", "Pulse", "Pulse faster at lower health", true);
    private final BoolSetting text = bool("text", "Text", "Show a LOW HEALTH label", true);
    private final BoolSetting sound = bool("sound", "Heartbeat", "Play a heartbeat sound", true);
    private final NumberSetting volume = num("volume", "Heartbeat volume", "", 60, 0, 100, 5, "%").visibleWhen(sound::on);
    private long lastBeat;
    public boolean active;

    public LowHealthModule() { super("low_health", "Low Health Warning", "Visual and sound warning when health is low", Category.COMBAT_VISUALS, false); }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float hp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        active = !mc.player.isCreative() && !mc.player.isSpectator() && mc.player.isAlive() && hp <= threshold.f();
        if (!active) return;
        float danger = 1f - hp / threshold.f();
        double period = pulse.on() ? 1100 - 600 * danger : 1000;
        float ph = (float) ((System.currentTimeMillis() % (long) period) / period);
        float beat = (float) Math.pow(Math.max(0, Math.sin(ph * Math.PI)), 3);
        float k = intensity.f() / 100f * (0.45f + 0.55f * (pulse.on() ? beat : 1f)) * (0.6f + 0.4f * danger);
        int a = Math.round(200 * k);
        int band = Math.max(20, Math.min(sw, sh) / 5);
        int c = color.argb();
        ctx.fillGradient(0, 0, sw, band, ColorUtil.withAlpha(c, a), 0);
        ctx.fillGradient(0, sh - band, sw, sh, 0, ColorUtil.withAlpha(c, a));
        Render2D.hGradient(ctx, 0, 0, band, sh, ColorUtil.withAlpha(c, a), 0);
        Render2D.hGradient(ctx, sw - band, 0, band, sh, 0, ColorUtil.withAlpha(c, a));
        if (text.on()) {
            String s = "LOW HEALTH  " + String.format("%.1f", hp / 2f) + "\u2764";
            Render2D.centeredText(ctx, s, sw / 2, sh / 2 + 24, ColorUtil.withAlpha(c, 140 + Math.round(115 * beat)), true);
        }
        if (sound.on() && System.currentTimeMillis() - lastBeat > period) {
            lastBeat = System.currentTimeMillis();
            Sounds.play(SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value(), 0.6f, volume.f() / 100f);
        }
    }
}
