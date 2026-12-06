package dev.krivetka.client.module.hud;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;

/**
 * Audio Visualizer: bars driven by the sounds the game really plays (each sound event adds energy to the bands of
 * its category, scaled by its volume and pitch). Over a custom menu track it uses that track's spectrum.
 */
public final class AudioVisualizerElement extends HudElement {
    private final NumberSetting bars = num("bars", "Bars", "Number of bars", 16, 6, 32, 1);
    private final NumberSetting height = num("height", "Height", "Bar height", 24, 10, 60, 1, " px");
    private final NumberSetting decay = num("decay", "Decay", "How fast bars fall", 5, 1, 15, 1);
    private final ModeSetting colors = mode("colors", "Colors", "Bar colours", "Accent", "Accent", "Gradient", "Rainbow");
    private final BoolSetting mirror = bool("mirror", "Mirror", "Mirror bars vertically", false);
    private static final float[] LEVEL = new float[32];
    private static long last = System.nanoTime();
    private static boolean registered;

    public AudioVisualizerElement() { super("hud_audio", "Audio Visualizer", "Bars that react to game sounds", false, 0.5, 0.9); }

    @Override protected void onEnable() {
        if (registered) return;
        registered = true;
        MinecraftClient.getInstance().getSoundManager().registerListener((SoundInstance s, net.minecraft.client.sound.WeightedSoundSet set, float range) -> {
            if (s == null) return;
            float vol;
            try { vol = Math.min(1.5f, s.getVolume()); } catch (Throwable t) { vol = 1f; }
            float pitch;
            try { pitch = s.getPitch(); } catch (Throwable t) { pitch = 1f; }
            SoundCategory c = s.getCategory();
            int center = switch (c) {
                case MUSIC, RECORDS -> 5; case HOSTILE -> 9; case PLAYERS -> 13; case BLOCKS -> 18; case WEATHER, AMBIENT -> 3; case NEUTRAL -> 22; default -> 26;
            };
            center = Math.max(0, Math.min(31, center + Math.round((pitch - 1f) * 8)));
            for (int i = 0; i < 32; i++) {
                float d = Math.abs(i - center);
                LEVEL[i] = Math.min(1.2f, LEVEL[i] + vol * 0.55f * (float) Math.exp(-d * d / 10f));
            }
        });
    }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        for (int i = 0; i < 32; i++) LEVEL[i] = Math.max(0, LEVEL[i] - LEVEL[i] * decay.f() * dt - 0.05f * dt);
        int n = bars.i(), bh = height.i(), bw = 3, gap = 1;
        w = n * (bw + gap) + 3; h = bh * (mirror.on() ? 2 : 1) + 4;
        float[] music = dev.krivetka.client.sound.MenuMusic.active() ? dev.krivetka.client.sound.MenuMusic.clip().bands() : null;
        for (int i = 0; i < n; i++) {
            float v;
            if (music != null) v = music[Math.min(music.length - 1, i * music.length / n)];
            else v = LEVEL[Math.min(31, i * 32 / n)];
            if (preview && v < 0.02f) v = 0.25f + 0.6f * (float) Math.abs(Math.sin(i * 0.7 + System.currentTimeMillis() / 400.0));
            v = Math.min(1f, v);
            int col = switch (colors.get()) {
                case "Gradient" -> ColorUtil.lerp(Theme.accent(), Theme.accent2(), i / (float) Math.max(1, n - 1));
                case "Rainbow" -> ColorUtil.fromHsv((i / (float) n + System.currentTimeMillis() / 6000f) % 1f, 0.7f, 1f, 255);
                default -> Theme.accent();
            };
            int hh = Math.max(1, Math.round(v * bh));
            int x = 2 + i * (bw + gap);
            int base = 2 + bh;
            Render2D.roundRect(ctx, x, base - hh, bw, hh, 1, ColorUtil.withAlpha(col, 230));
            if (mirror.on()) Render2D.roundRect(ctx, x, base, bw, Math.max(1, hh / 2), 1, ColorUtil.withAlpha(col, 90));
        }
    }
}
