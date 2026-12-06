package dev.krivetka.client.module.player;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Hurt Camera (BetterHurtCam-style): tilt strength / direction, shake and a coloured damage flash. */
public final class NoHurtCamModule extends Module implements Overlays.Overlay {
    public static NoHurtCamModule INSTANCE;
    public final NumberSetting intensity = num("intensity", "Intensity", "0% removes the camera shake when taking damage", 0, 0, 200, 5, "%");
    public final ModeSetting style = mode("style", "Tilt style", "How the camera reacts to damage", "Vanilla", "Vanilla", "Inverted", "Shake");
    public final BoolSetting flash = bool("flash", "Damage flash", "Coloured vignette when you take damage", false);
    public final ColorSetting flashColor = color("flash_color", "Flash colour", "Colour of the damage flash", 0xFFFF2030).visibleWhen(() -> flash.on());
    public final NumberSetting flashOpacity = num("flash_opacity", "Flash opacity", "Strength of the flash", 45, 5, 100, 5, "%").visibleWhen(() -> flash.on());

    public NoHurtCamModule() {
        super("hurt_cam", "Hurt Camera", "BetterHurtCam-style damage tilt, shake and flash", Category.COMBAT_VISUALS, false);
        INSTANCE = this;
    }

    public float apply(float v) {
        float k = intensity.f() / 100f;
        MinecraftClient mc = MinecraftClient.getInstance();
        return switch (style.get()) {
            case "Inverted" -> -v * k;
            case "Shake" -> v * k * (float) Math.cos((mc.player == null ? 0 : mc.player.hurtTime) * 2.4);
            default -> v * k;
        };
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!flash.on() || mc.player == null || mc.player.hurtTime <= 0) return;
        float f = (mc.player.hurtTime - td) / Math.max(1f, mc.player.maxHurtTime);
        if (f <= 0) return;
        int a = Math.round(255 * flashOpacity.f() / 100f * f);
        int c = flashColor.rgb();
        int band = Math.max(20, sh / 5);
        ctx.fillGradient(0, 0, sw, band, ColorUtil.withAlpha(c, a), ColorUtil.withAlpha(c, 0));
        ctx.fillGradient(0, sh - band, sw, sh, ColorUtil.withAlpha(c, 0), ColorUtil.withAlpha(c, a));
        for (int i = 0; i < band; i += 2) {
            int aa = Math.round(a * (1 - i / (float) band));
            ctx.fill(i, 0, i + 2, sh, ColorUtil.withAlpha(c, aa / 2));
            ctx.fill(sw - i - 2, 0, sw - i, sh, ColorUtil.withAlpha(c, aa / 2));
        }
    }
}
