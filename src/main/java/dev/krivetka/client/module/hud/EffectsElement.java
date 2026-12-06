package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.BoolSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.effect.StatusEffectInstance;

public final class EffectsElement extends HudElement {
    private final BoolSetting effectColor = bool("effect_color", "Effect colors", "Color names with the effect color", true);
    private final List<String> names = new ArrayList<>();
    private final List<String> times = new ArrayList<>();
    private final List<Integer> colors = new ArrayList<>();

    private final BoolSetting icons = bool("icons", "Icons", "Show effect icons", true);
    private final BoolSetting blink = bool("blink", "Blink when ending", "Flash effects with less than 10 seconds left", true);
    private final java.util.List<net.minecraft.util.Identifier> icns = new java.util.ArrayList<>();
    private final java.util.List<Integer> durs = new java.util.ArrayList<>();
    private final BoolSetting hideVanilla = bool("hide_vanilla", "Hide vanilla icons", "Hide the default effect icons in the top-right corner", false);
    public static EffectsElement INSTANCE;
    public EffectsElement() { super("hud_effects", "Potion HUD", "Active effects with icons, levels and remaining time", true, 1.0, 0.3); INSTANCE = this; }
    public static boolean hidesVanilla() { return INSTANCE != null && INSTANCE.isEnabled() && INSTANCE.hideVanilla.on(); }

    @Override public void update() {
        names.clear(); times.clear(); colors.clear(); icns.clear(); durs.clear();
        var p = MinecraftClient.getInstance().player;
        if (p == null) return;
        for (StatusEffectInstance e : p.getStatusEffects()) {
            var type = e.getEffectType().value();
            String n = type.getName().getString();
            if (e.getAmplifier() > 0) n += " " + roman(e.getAmplifier() + 1);
            names.add(n);
            times.add(e.isInfinite() ? "\u221E" : fmt(e.getDuration()));
            colors.add(type.getColor() | 0xFF000000);
            icns.add(net.minecraft.client.gui.hud.InGameHud.getEffectTexture(e.getEffectType()));
            durs.add(e.isInfinite() ? Integer.MAX_VALUE : e.getDuration());
        }
    }

    private static String roman(int n) { return switch (n) { case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V"; default -> Integer.toString(n); }; }
    private static String fmt(int ticks) { int s = ticks / 20; return (s / 60) + ":" + String.format("%02d", s % 60); }

    @Override protected boolean hasContent(boolean preview) { return preview || !names.isEmpty(); }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        List<String> n = names, t = times; List<Integer> c = colors;
        if (preview && n.isEmpty()) { n = List.of("Speed II", "Night Vision"); t = List.of("1:30", "7:59"); c = List.of(0xFF33EBFF, 0xFFC2FF66); }
        boolean ic = icons.on() && (!preview || !names.isEmpty());
        int ix = ic ? 12 : 0;
        int maxW = 0;
        for (int i = 0; i < n.size(); i++) maxW = Math.max(maxW, dev.krivetka.client.util.Render2D.width(n.get(i)) + 6 + dev.krivetka.client.util.Render2D.width(t.get(i)));
        for (int i = 0; i < n.size(); i++) {
            int y = 4 + i * 11;
            int a = 255;
            if (blink.on() && i < durs.size() && durs.get(i) < 200 && !preview) a = (int) (140 + 115 * Math.abs(Math.sin(System.currentTimeMillis() / 180.0)));
            if (ic && i < icns.size()) ctx.drawGuiTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, icns.get(i), 4, y - 1, 9, 9, dev.krivetka.client.util.ColorUtil.withAlpha(0xFFFFFF, a));
            dev.krivetka.client.util.Render2D.text(ctx, n.get(i), 4 + ix, y, dev.krivetka.client.util.ColorUtil.withAlpha(effectColor.on() ? c.get(i) : label(), a), textShadow.on());
            dev.krivetka.client.util.Render2D.text(ctx, t.get(i), 4 + ix + maxW - dev.krivetka.client.util.Render2D.width(t.get(i)), y, dev.krivetka.client.util.ColorUtil.withAlpha(text(), a), textShadow.on());
        }
        w = maxW + 8 + ix; h = n.size() * 11 + 5;
    }
}
