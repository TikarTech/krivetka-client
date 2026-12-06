package dev.krivetka.client.gui.widget;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.util.Anim;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

/** Branded button. Styles: PRIMARY (accent fill), SECONDARY (surface), GHOST (text only), DANGER, MENU (main menu row). */
public class KButton extends ClickableWidget {
    public enum Style { PRIMARY, SECONDARY, GHOST, DANGER, MENU }
    private final Runnable action;
    private Style style;
    private final Anim hover = new Anim(0);
    private String hint;

    public KButton(int x, int y, int w, int h, String label, Style style, Runnable action) {
        super(x, y, w, h, Text.literal(label));
        this.style = style; this.action = action;
    }

    public KButton hint(String h) { this.hint = h; return this; }
    public String hint() { return hint; }
    public void setStyle(Style s) { this.style = s; }

    @Override public void onClick(Click click, boolean doubled) { if (active && action != null) { dev.krivetka.client.sound.Sounds.click(); action.run(); } }
    @Override public void playDownSound(net.minecraft.client.sound.SoundManager sm) { }

    /** Purely visual horizontal offset (used by intro animations). Hit-testing always uses the real bounds. */
    private int renderDx;
    public void setRenderOffset(int dx) { this.renderDx = dx; }

    @Override protected void renderWidget(DrawContext ctx, int mx, int my, float delta) {
        if (renderDx != 0) {
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(renderDx, 0);
            try { drawButton(ctx, mx, my, delta); } finally { ctx.getMatrices().popMatrix(); }
        } else drawButton(ctx, mx, my, delta);
    }

    private void drawButton(DrawContext ctx, int mx, int my, float delta) {
        float h = hover.update(active && isHovered() ? 1 : 0, 16);
        int x = getX(), y = getY(), w = getWidth(), hh = getHeight();
        int r = Math.min(Theme.radius(), hh / 2);
        String label = getMessage().getString();
        int textColor = active ? Theme.TEXT : Theme.TEXT_FAINT;
        switch (style) {
            case PRIMARY -> {
                switch (Theme.buttonStyle()) {
                    case "Flat" -> { Render2D.roundRect(ctx, x, y, w, hh, r, ColorUtil.brighten(Theme.accent(), 0.12f * h)); textColor = 0xFFFFFFFF; }
                    case "Outline" -> {
                        Render2D.roundRect(ctx, x, y, w, hh, r, ColorUtil.withAlpha(Theme.accent(), 30 + Math.round(50 * h)));
                        Render2D.roundOutline(ctx, x, y, w, hh, r, 1f, Theme.accent());
                        textColor = ColorUtil.lerp(Theme.accent(), 0xFFFFFFFF, 0.5f + 0.5f * h);
                    }
                    default -> {
                        if (h > 0.01f && Theme.glow()) Render2D.glow(ctx, x, y, w, hh, r, 5, Theme.glowA(Math.round(50 * h)));
                        Render2D.roundGradient(ctx, x, y, w, hh, r, ColorUtil.brighten(Theme.accent(), 0.12f * h), ColorUtil.brighten(Theme.accent2(), 0.12f * h));
                        textColor = 0xFFFFFFFF;
                    }
                }
            }
            case DANGER -> Render2D.roundRect(ctx, x, y, w, hh, r, ColorUtil.lerp(0xFF3A1A20, Theme.DANGER, 0.35f + h * 0.4f));
            case SECONDARY -> {
                Render2D.roundRect(ctx, x, y, w, hh, r, ColorUtil.lerp(Theme.SURFACE_2, Theme.SURFACE_3, h));
                if (isFocused()) Render2D.outline(ctx, x, y, w, hh, ColorUtil.withAlpha(Theme.accent(), 160));
            }
            case GHOST -> {
                if (h > 0.01f) Render2D.roundRect(ctx, x, y, w, hh, r, ColorUtil.withAlpha(0xFFFFFF, Math.round(18 * h)));
                textColor = ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, h);
            }
            case MENU -> {
                var mm = dev.krivetka.client.module.ui.MainMenuModule.INSTANCE;
                String ms = mm == null ? "Cards" : mm.style.get();
                if (ms.equals("Minimal")) {
                    int tx = x + 4 + Math.round(6 * h);
                    Render2D.text(ctx, label, tx, y + (hh - 8) / 2, ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, h), true);
                    int lw = Math.round(Render2D.width(label) * h);
                    if (lw > 0) Render2D.roundRect(ctx, tx, y + hh - 3, lw, 1, 0, Theme.accent());
                    return;
                }
                if (ms.equals("Classic")) {
                    Render2D.roundRect(ctx, x, y, w, hh, r, ColorUtil.lerp(ColorUtil.withAlpha(Theme.SURFACE_2, 200), ColorUtil.withAlpha(Theme.accent(), 200), h * 0.6f));
                    Render2D.roundOutline(ctx, x, y, w, hh, r, 1f, ColorUtil.withAlpha(Theme.accent(), 60 + Math.round(150 * h)));
                    Render2D.centeredText(ctx, label, x + w / 2, y + (hh - 8) / 2, Theme.TEXT, false);
                    return;
                }
                Render2D.roundRect(ctx, x, y, w, hh, r, ColorUtil.withAlpha(0x0E0E14, 120 + Math.round(60 * h)));
                int barW = Math.round(3 + (w - 3) * 0.0f + 3 * h);
                Render2D.roundRect(ctx, x, y + 4, barW, hh - 8, 1, ColorUtil.mulAlpha(Theme.accent(), 0.4f + 0.6f * h));
                if (h > 0.01f) Render2D.hGradient(ctx, x + barW, y, Math.round((w - barW) * h), hh, ColorUtil.withAlpha(Theme.accent(), Math.round(40 * h)), 0x00000000);
                int tx = x + 14 + Math.round(4 * h);
                Render2D.text(ctx, label, tx, y + (hh - 8) / 2, ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, h), false);
                return;
            }
        }
        Render2D.centeredText(ctx, label, x + w / 2, y + (hh - 8) / 2, textColor, false);
    }

    @Override protected void appendClickableNarrations(NarrationMessageBuilder builder) { appendDefaultNarrations(builder); }
}
