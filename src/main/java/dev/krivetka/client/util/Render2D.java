package dev.krivetka.client.util;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.ui.ThemeModule;
import dev.krivetka.client.render.gui.RoundRectState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

/**
 * GUI primitives. Shapes are drawn by an SDF shader (smooth anti-aliased corners at any GUI scale),
 * text uses the client font (Inter TTF) unless the theme selects the vanilla font.
 */
public final class Render2D {
    private Render2D() {}

    public static final StyleSpriteSource FONT = new StyleSpriteSource.Font(Identifier.of(KrivetkaClient.MOD_ID, "ui"));
    public static final StyleSpriteSource FONT_BOLD = new StyleSpriteSource.Font(Identifier.of(KrivetkaClient.MOD_ID, "ui_bold"));
    private static final Style STYLE = Style.EMPTY.withFont(FONT), STYLE_BOLD = Style.EMPTY.withFont(FONT_BOLD);
    private static final Style STYLE_HUD = st("hud"), STYLE_HUD_BOLD = st("hud_bold");
    private static final Style[] FAM = new Style[dev.krivetka.client.render.font.FontFamilies.BUILTIN.size()], FAM_B = new Style[FAM.length];
    static { for (int i = 0; i < FAM.length; i++) { FAM[i] = st("fam_" + i); FAM_B[i] = st("fam_" + i + "_b"); } }
    private static Style st(String id) { return Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of(KrivetkaClient.MOD_ID, id))); }
    /** Font override codes for {@link #pushStyle}. */
    public static final int F_MENU = 0, F_MENU_BOLD = 1, F_MINECRAFT = 2, F_HUD = 3, F_HUD_BOLD = 4, F_FAMILY = 100, F_FAMILY_BOLD = 200;

    private static Style regularStyle() {
        int f = fontOverride;
        if (f == 1) return STYLE_BOLD;
        if (f == F_HUD) return STYLE_HUD;
        if (f == F_HUD_BOLD) return STYLE_HUD_BOLD;
        if (f >= F_FAMILY_BOLD && f - F_FAMILY_BOLD < FAM.length) return FAM_B[f - F_FAMILY_BOLD];
        if (f >= F_FAMILY && f - F_FAMILY < FAM.length) return FAM[f - F_FAMILY];
        return STYLE;
    }
    private static Style boldStyle() {
        int f = fontOverride;
        if (f == F_HUD || f == F_HUD_BOLD) return STYLE_HUD_BOLD;
        if (f >= F_FAMILY_BOLD && f - F_FAMILY_BOLD < FAM.length) return FAM_B[f - F_FAMILY_BOLD];
        if (f >= F_FAMILY && f - F_FAMILY < FAM.length) return FAM_B[f - F_FAMILY];
        return STYLE_BOLD;
    }
    /** Style of the menu font (for code that builds Text objects itself). */
    public static Style menuStyle() { return STYLE; }
    public static Style hudStyle() { return STYLE_HUD; }

    // ------------------------------------------------------------------ shapes

    // ------------------------------------------------------------------ per-element style overrides (HUD editor)

    /** -1 = theme font, 0 = client font, 1 = client bold, 2 = Minecraft font. */
    private static int fontOverride = -1;
    private static float alphaMul = 1f;

    /** Sets the font/opacity used by following text and shape calls; returns the previous packed state for {@link #restoreStyle}. */
    public static long pushStyle(int font, float alpha) {
        long prev = ((long) (fontOverride + 1) << 32) | Float.floatToIntBits(alphaMul);
        fontOverride = font; alphaMul = Math.max(0, Math.min(1, alpha));
        return prev;
    }
    public static void restoreStyle(long prev) { fontOverride = (int) (prev >>> 32) - 1; alphaMul = Float.intBitsToFloat((int) prev); }
    public static float alpha() { return alphaMul; }

    private static int ma(int c) {
        if (alphaMul >= 1f) return c;
        int a = Math.round((c >>> 24) * alphaMul);
        return (a << 24) | (c & 0xFFFFFF);
    }
    private static int ta(int c) {
        if (alphaMul >= 1f || (c >>> 24) == 0) return c;
        int a = Math.max(6, Math.round((c >>> 24) * alphaMul));
        return (a << 24) | (c & 0xFFFFFF);
    }

    /** Frosted-glass rounded panel: the blurred game scene behind (x,y,w,h), tinted by color. Falls back to a plain fill. */
    public static void blurRect(DrawContext ctx, float x, float y, float w, float h, float r, int tint) {
        if (w <= 0 || h <= 0) return;
        dev.krivetka.client.render.post.PostFx.requestBlur();
        var view = dev.krivetka.client.render.post.PostFx.blurView();
        if (view == null) return;
        int color = ma(tint);
        if ((color >>> 24) == 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2f));
        float qx0 = x - 0.5f, qy0 = y - 0.5f, qx1 = x + w + 0.5f, qy1 = y + h + 0.5f;
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        ScreenRect scissor = ctx.scissorStack.peekLast();
        int bx = (int) Math.floor(qx0), by = (int) Math.floor(qy0);
        ScreenRect bounds = new ScreenRect(bx, by, (int) Math.ceil(qx1) - bx, (int) Math.ceil(qy1) - by).transformEachVertex(pose);
        if (scissor != null) { bounds = scissor.intersection(bounds); if (bounds == null) return; }
        var setup = net.minecraft.client.texture.TextureSetup.of(view, com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().get(com.mojang.blaze3d.textures.FilterMode.LINEAR));
        ctx.state.addSimpleElement(new dev.krivetka.client.render.gui.BlurRectState(pose, qx0, qy0, qx1, qy1, x + w / 2f, y + h / 2f, w / 2f, h / 2f, r,
                dev.krivetka.client.render.post.PostFx.downscale(), color, setup, scissor, bounds));
    }

    private static void shape(DrawContext ctx, float x, float y, float w, float h, float r, int mode, float param, float pad,
                              int tl, int tr, int br, int bl) {
        if (w <= 0 || h <= 0) return;
        if (alphaMul < 1f) { tl = ma(tl); tr = ma(tr); br = ma(br); bl = ma(bl); }
        if (((tl | tr | br | bl) >>> 24) == 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2f));
        float qx0 = x - pad, qy0 = y - pad, qx1 = x + w + pad, qy1 = y + h + pad;
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        ScreenRect scissor = ctx.scissorStack.peekLast();
        int bx = (int) Math.floor(qx0), by = (int) Math.floor(qy0);
        ScreenRect bounds = new ScreenRect(bx, by, (int) Math.ceil(qx1) - bx, (int) Math.ceil(qy1) - by).transformEachVertex(pose);
        if (scissor != null) { bounds = scissor.intersection(bounds); if (bounds == null) return; }
        ctx.state.addSimpleElement(new RoundRectState(pose, qx0, qy0, qx1, qy1, x + w / 2f, y + h / 2f, w / 2f, h / 2f, r, mode, param,
                tl, tr, br, bl, scissor, bounds));
    }

    /** Filled rounded rectangle. */
    public static void roundRect(DrawContext ctx, int x, int y, int w, int h, int radius, int color) {
        shape(ctx, x, y, w, h, radius, 0, 0, 0.5f, color, color, color, color);
    }

    public static void roundRect(DrawContext ctx, float x, float y, float w, float h, float radius, int color) {
        shape(ctx, x, y, w, h, radius, 0, 0, 0.5f, color, color, color, color);
    }

    /** Rounded rectangle with a vertical gradient. */
    public static void roundGradient(DrawContext ctx, int x, int y, int w, int h, int radius, int top, int bottom) {
        shape(ctx, x, y, w, h, radius, 0, 0, 0f, top, top, bottom, bottom);
    }

    /** Rounded rectangle with a horizontal gradient. */
    public static void roundGradientH(DrawContext ctx, float x, float y, float w, float h, float radius, int left, int right) {
        shape(ctx, x, y, w, h, radius, 0, 0, 0f, left, right, right, left);
    }

    /** Rounded outline of the given thickness (drawn inside the bounds). */
    public static void roundOutline(DrawContext ctx, float x, float y, float w, float h, float radius, float thickness, int color) {
        shape(ctx, x, y, w, h, radius, 1, thickness, 0.5f, color, color, color, color);
    }

    public static void roundOutlineGradient(DrawContext ctx, float x, float y, float w, float h, float radius, float thickness, int left, int right) {
        shape(ctx, x, y, w, h, radius, 1, thickness, 0.5f, left, right, right, left);
    }

    /** Soft drop shadow around a rounded rectangle. size = blur distance in GUI px. */
    public static void shadow(DrawContext ctx, int x, int y, int w, int h, int radius, int size, float strength) {
        int a = Math.round(110 * Math.max(0, Math.min(1.5f, strength)));
        int c = ColorUtil.argb(Math.min(255, a), 0, 0, 0);
        shape(ctx, x, y + size * 0.35f, w, h, radius, 2, size, size * 1.6f, c, c, c, c);
    }

    /** Coloured outer glow. */
    public static void glow(DrawContext ctx, float x, float y, float w, float h, float radius, float size, int color) {
        shape(ctx, x, y, w, h, radius, 2, size, size * 1.6f, color, color, color, color);
    }

    public static void glowGradient(DrawContext ctx, float x, float y, float w, float h, float radius, float size, int left, int right) {
        shape(ctx, x, y, w, h, radius, 2, size, size * 1.6f, left, right, right, left);
    }

    public static void circle(DrawContext ctx, float cx, float cy, float r, int color) {
        shape(ctx, cx - r, cy - r, r * 2, r * 2, r, 0, 0, 0.5f, color, color, color, color);
    }

    public static void ring(DrawContext ctx, float cx, float cy, float r, float thickness, int color) {
        shape(ctx, cx - r, cy - r, r * 2, r * 2, r, 1, thickness, 0.5f, color, color, color, color);
    }

    public static void outline(DrawContext ctx, int x, int y, int w, int h, int color) {
        roundOutline(ctx, x, y, w, h, 0, 1, color);
    }

    public static void hGradient(DrawContext ctx, int x, int y, int w, int h, int left, int right) {
        roundGradientH(ctx, x, y, w, h, 0, left, right);
    }

    // ------------------------------------------------------------------ text

    public static boolean customFont() {
        if (fontOverride == 2) return false;
        if (fontOverride >= 0) return true;
        return ThemeModule.INSTANCE == null || !"Minecraft".equals(ThemeModule.INSTANCE.font.get());
    }

    public static Text styled(String s) { s = Tr.t(s); return customFont() ? Text.literal(s).setStyle(regularStyle()) : Text.literal(s); }
    public static Text bold(String s) { s = Tr.t(s); return customFont() ? Text.literal(s).setStyle(boldStyle()) : Text.literal(s).styled(st -> st.withBold(true)); }

    public static void text(DrawContext ctx, String s, int x, int y, int color, boolean shadow) {
        ctx.drawText(tr(), styled(s), x, y, ta(color), shadow && !customFont());
    }

    public static void text(DrawContext ctx, Text t, int x, int y, int color, boolean shadow) {
        ctx.drawText(tr(), t, x, y, ta(color), shadow && !customFont());
    }

    public static void boldText(DrawContext ctx, String s, int x, int y, int color) {
        ctx.drawText(tr(), bold(s), x, y, ta(color), false);
    }

    public static void scaledText(DrawContext ctx, String s, float x, float y, float scale, int color, boolean shadow) {
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(scale, scale);
        text(ctx, s, 0, 0, color, shadow);
        m.popMatrix();
    }

    public static void centeredText(DrawContext ctx, String s, int cx, int y, int color, boolean shadow) {
        text(ctx, s, cx - width(s) / 2, y, color, shadow);
    }

    public static TextRenderer tr() { return MinecraftClient.getInstance().textRenderer; }
    public static int width(String s) { return tr().getWidth(styled(s)); }
    public static int boldWidth(String s) { return tr().getWidth(bold(s)); }

    /** Trims text to a pixel width using the active font. */
    public static String trim(String s, int maxW) {
        if (maxW <= 0) return "";
        return tr().trimToWidth(styled(s), maxW).getString();
    }

    /** Trims text and adds an ellipsis when it had to be cut. */
    public static String ellipsis(String s, int maxW) {
        s = Tr.t(s);
        if (width(s) <= maxW) return s;
        String e = "\u2026";
        return trim(s, maxW - width(e)).stripTrailing() + e;
    }

    public static boolean hovered(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }
}
