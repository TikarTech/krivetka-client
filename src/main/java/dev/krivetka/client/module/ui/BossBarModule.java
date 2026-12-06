package dev.krivetka.client.module.ui;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.mixin.BossBarHudAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.entity.boss.BossBar;

/** Boss Bar Editor: restyled, movable and scalable boss bars with percentages. */
public final class BossBarModule extends Module {
    public static BossBarModule INSTANCE;
    public final ModeSetting style = mode("style", "Style", "", "Rounded", "Rounded", "Slim", "Vanilla", "Hidden");
    public final ModeSetting colors = mode("colors", "Bar colour", "Boss colour, theme accent or custom", "Boss", "Boss", "Theme", "Custom").visibleWhen(this::custom);
    public final ColorSetting customColor = color("custom_color", "Custom colour", "", 0xFFFF5577).visibleWhen(() -> custom() && colors.is("Custom"));
    public final BoolSetting percent = bool("percent", "Percentage", "Show health percentage", true).visibleWhen(this::custom);
    public final BoolSetting names = bool("names", "Names", "Show boss names", true).visibleWhen(this::custom);
    public final NumberSetting width = num("width", "Width", "", 182, 80, 400, 2, " px").visibleWhen(this::custom);
    public final NumberSetting scale = num("scale", "Size", "", 1, 0.5, 2, 0.05, "x").visibleWhen(() -> !style.is("Hidden"));
    public final NumberSetting offsetY = num("offset_y", "Vertical offset", "Move the bars down", 0, 0, 200, 1, " px").visibleWhen(() -> !style.is("Hidden"));
    public final NumberSetting maxBars = num("max", "Max bars", "", 4, 1, 10, 1).visibleWhen(this::custom);

    public BossBarModule() { super("boss_bar", "Boss Bar Editor", "Restyle, move, scale or hide boss bars", Category.INTERFACE, false); INSTANCE = this; }
    private boolean custom() { return style.is("Rounded") || style.is("Slim"); }

    static int bossColor(BossBar.Color c) {
        return switch (c) { case PINK -> 0xFFFF6FB5; case BLUE -> 0xFF4DA6FF; case RED -> 0xFFFF4D4D; case GREEN -> 0xFF5CE17A; case YELLOW -> 0xFFFFD34D; case PURPLE -> 0xFFB46CFF; default -> 0xFFE8E8F0; };
    }

    /** Returns true when the vanilla boss bar should not be drawn. */
    public static boolean replace(DrawContext ctx) {
        BossBarModule m = INSTANCE;
        if (m == null || !m.isEnabled()) return false;
        if (m.style.is("Hidden")) return true;
        MinecraftClient mc = MinecraftClient.getInstance();
        var hud = mc.inGameHud.getBossBarHud();
        if (m.style.is("Vanilla")) {
            if (m.scale.get() == 1 && m.offsetY.get() == 0) return false;
            var mx = ctx.getMatrices();
            mx.pushMatrix();
            float s = m.scale.f();
            int sw = ctx.getScaledWindowWidth();
            mx.translate(sw / 2f * (1 - s), m.offsetY.f());
            mx.scale(s, s);
            try { hud.render(ctx); } finally { mx.popMatrix(); }
            return true;
        }
        var bars = ((BossBarHudAccessor) hud).krivetka$bars().values();
        if (bars.isEmpty()) return true;
        int sw = ctx.getScaledWindowWidth();
        float s = m.scale.f();
        var mx = ctx.getMatrices();
        mx.pushMatrix();
        mx.translate(sw / 2f, 4 + m.offsetY.f());
        mx.scale(s, s);
        int w = m.width.i(), y = 0, n = 0;
        boolean slim = m.style.is("Slim");
        for (ClientBossBar b : bars) {
            if (n++ >= m.maxBars.i()) break;
            int col = m.colors.is("Theme") ? Theme.accent() : m.colors.is("Custom") ? m.customColor.argb() | 0xFF000000 : bossColor(b.getColor());
            if (m.names.on()) {
                String name = b.getName().getString();
                String txt = m.percent.on() ? name + "  " + Math.round(b.getPercent() * 100) + "%" : name;
                Render2D.centeredText(ctx, txt, 0, y, 0xFFFFFFFF, true);
                y += 10;
            } else if (m.percent.on()) { Render2D.centeredText(ctx, Math.round(b.getPercent() * 100) + "%", 0, y, 0xFFFFFFFF, true); y += 10; }
            int h = slim ? 3 : 7;
            Render2D.roundRect(ctx, -w / 2f, y, w, h, h / 2f, 0xA0101018);
            int fw = Math.round(w * b.getPercent());
            if (fw > 0) Render2D.roundGradientH(ctx, -w / 2, y, fw, h, h / 2, col, ColorUtil.brighten(col, 0.25f));
            if (!slim && b.getStyle() != BossBar.Style.PROGRESS) {
                int notches = switch (b.getStyle()) { case NOTCHED_6 -> 6; case NOTCHED_10 -> 10; case NOTCHED_12 -> 12; case NOTCHED_20 -> 20; default -> 0; };
                for (int i = 1; i < notches; i++) ctx.fill(-w / 2 + w * i / notches, y + 1, -w / 2 + w * i / notches + 1, y + h - 1, 0x60000000);
            }
            y += h + 6;
        }
        mx.popMatrix();
        return true;
    }
}
