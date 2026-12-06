package dev.krivetka.client.module.ui;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.mixin.HandledScreenAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;

/** Client watermark drawn on top of inventory and container screens. */
public final class InventoryWatermarkModule extends Module {
    public static InventoryWatermarkModule INSTANCE;
    public final TextSetting label = text("label", "Text", "Watermark text", "KRIVETKA CLIENT", 32);
    public final ModeSetting position = mode("position", "Position", "Where the watermark is drawn", "Above inventory",
            "Above inventory", "Below inventory", "Top Left", "Top Right", "Bottom Left", "Bottom Right");
    public final NumberSetting scale = num("scale", "Scale", "Watermark size", 1.0, 0.5, 2.5, 0.1, "x");
    public final NumberSetting opacity = num("opacity", "Opacity", "Watermark opacity", 85, 10, 100, 5, "%");
    public final BoolSetting icon = bool("icon", "Shrimp icon", "Draw the KRIVETKA icon", true);
    public final BoolSetting version = bool("version", "Version", "Append the client version", false);
    public final BoolSetting gradient = bool("gradient", "Accent gradient", "Colour the text with the theme gradient", true);

    public static long frames;

    public InventoryWatermarkModule() {
        super("inventory_watermark", "Inventory Watermark", "Shows the client logo and name on inventory screens", Category.INTERFACE, true);
        INSTANCE = this;
    }

    public static void render(HandledScreen<?> hs, DrawContext ctx) {
        InventoryWatermarkModule m = INSTANCE;
        if (m == null || !m.isEnabled()) return;
        try { m.draw(hs, ctx); } catch (Throwable t) { KrivetkaClient.LOG.warn("Inventory watermark failed", t); }
    }

    private void draw(HandledScreen<?> hs, DrawContext ctx) {
        String text = label.get().isBlank() ? "KRIVETKA CLIENT" : label.get();
        if (version.on()) text += " " + KrivetkaClient.version();
        float s = scale.f();
        float a = opacity.f() / 100f;
        int icon = this.icon.on() ? 10 : 0;
        int tw = Render2D.width(text);
        int w = Math.round((tw + (icon > 0 ? icon + 4 : 0)) * s), h = Math.round(10 * s);
        HandledScreenAccessor acc = (HandledScreenAccessor) hs;
        int bx = acc.krivetka$x(), by = acc.krivetka$y(), bw = acc.krivetka$bgW(), bh = acc.krivetka$bgH();
        String pos = position.get();
        if (hs instanceof CreativeInventoryScreen && pos.endsWith("inventory")) pos = pos.startsWith("Above") ? "Top Left" : "Bottom Left";
        int x, y;
        switch (pos) {
            case "Below inventory" -> { x = bx + bw / 2 - w / 2; y = by + bh + 4; }
            case "Top Left" -> { x = 6; y = 6; }
            case "Top Right" -> { x = hs.width - w - 6; y = 6; }
            case "Bottom Left" -> { x = 6; y = hs.height - h - 6; }
            case "Bottom Right" -> { x = hs.width - w - 6; y = hs.height - h - 6; }
            default -> { x = bx + bw / 2 - w / 2; y = by - h - 5; }
        }
        x = Math.max(2, Math.min(hs.width - w - 2, x));
        y = Math.max(2, Math.min(hs.height - h - 2, y));
        frames++;
        var mx = ctx.getMatrices();
        mx.pushMatrix();
        mx.translate(x, y);
        mx.scale(s, s);
        int cx = 0;
        if (icon > 0) {
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, KrivetkaTitleScreen.SHRIMP, 0, -1, 0, 0, icon, icon, 64, 64, 64, 64, ColorUtil.mulAlpha(Theme.accent(), a));
            cx = icon + 4;
        }
        if (gradient.on()) {
            int n = text.length();
            for (int i = 0; i < n; i++) {
                String ch = String.valueOf(text.charAt(i));
                int c = ColorUtil.lerp(Theme.accent(), Theme.accent2(), n <= 1 ? 0 : i / (float) (n - 1));
                Render2D.text(ctx, ch, cx, 0, ColorUtil.mulAlpha(c, a), true);
                cx += Render2D.width(ch);
            }
        } else {
            Render2D.text(ctx, text, cx, 0, ColorUtil.mulAlpha(Theme.TEXT, a), true);
        }
        mx.popMatrix();
    }
}
