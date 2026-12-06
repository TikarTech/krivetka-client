package dev.krivetka.client.module.ui;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;

/** Custom hotbar: rounded glass panel, animated selection with glow / outline / fill / underline / pulse styles. */
public final class CustomHotbarModule extends Module {
    public static CustomHotbarModule INSTANCE;
    public static final String[] STYLES = {"Glow Outline", "Neon", "Filled", "Underline", "Pulse", "Gradient", "Minimal"};
    public final ModeSetting style = mode("style", "Selection style", "Look of the selected slot", "Glow Outline", STYLES);
    public final ActionSetting gallery = action("gallery", "Style gallery...", "Pick the hotbar style with previews", CustomHotbarModule::openGallery);
    public final NumberSetting radius = num("radius", "Rounding", "Corner radius of the panel and slots", 6, 0, 11, 1, " px");
    public final NumberSetting opacity = num("opacity", "Background opacity", "Panel transparency", 55, 0, 100, 5, "%");
    public final ColorSetting bgColor = color("bg_color", "Background colour", "Panel colour", 0xFF0C0C12);
    public final BoolSetting blur = bool("blur", "Blur", "Frosted-glass blur behind the hotbar", true);
    public final BoolSetting separate = bool("separate", "Separate slots", "Draw each slot as its own tile", false);
    public final BoolSetting accentSel = bool("accent_sel", "Accent colour", "Selection uses the client accent colours", true);
    public final ColorSetting selColor = color("sel_color", "Selection colour", "Colour of the selected slot", 0xFFFF7A59).visibleWhen(() -> !accentSel.on());
    public final NumberSetting glowSize = num("glow", "Glow strength", "Size of the selection glow", 6, 0, 14, 1, " px");
    public final BoolSetting smooth = bool("smooth", "Smooth movement", "Selection slides between slots", true);
    public final BoolSetting numbers = bool("numbers", "Slot numbers", "Show 1-9 under the slots", false);
    public final BoolSetting outline = bool("outline", "Panel outline", "Thin border around the panel", true);

    private float selX = -1;
    private long last = System.nanoTime();

    public CustomHotbarModule() {
        super("custom_hotbar", "Custom Hotbar", "Rounded hotbar with glowing selected slot, opacity and blur", Category.HUD, false);
        INSTANCE = this;
    }

    public static boolean active() { return INSTANCE != null && INSTANCE.isEnabled() && !dev.krivetka.client.ClientControl.destructed(); }

    public int sel() { return accentSel.on() ? Theme.accent() : selColor.argb() | 0xFF000000; }
    public int sel2() { return accentSel.on() ? Theme.accent2() : ColorUtil.brighten(selColor.argb() | 0xFF000000, 0.25f); }

    /** Replaces the vanilla hotbar (returns false when it must not). */
    public boolean render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(mc.getCameraEntity() instanceof PlayerEntity p) || mc.player == null) return false;
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        int x0 = sw / 2 - 91, y0 = sh - 22;
        int slot = p.getInventory().getSelectedSlot();
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f); last = now;
        float target = x0 + slot * 20;
        if (selX < 0 || !smooth.on()) selX = target; else selX += (target - selX) * (1 - (float) Math.exp(-dt * 18));
        drawBar(ctx, x0, y0, selX, style.get(), true);
        for (int i = 0; i < 9; i++) item(ctx, mc, p, p.getInventory().getStack(i), x0 + i * 20 + 3, y0 + 3, i + 1);
        ItemStack off = p.getOffHandStack();
        if (!off.isEmpty()) {
            boolean left = p.getMainArm().getOpposite() == Arm.LEFT;
            int ox = left ? x0 - 29 : x0 + 182 + 7;
            panel(ctx, ox, y0, 22, 22);
            item(ctx, mc, p, off, ox + 3, y0 + 3, 0);
        }
        return true;
    }

    private void panel(DrawContext ctx, float x, float y, float w, float h) {
        int r = radius.i();
        if (blur.on() && PerformanceModule.allowBlur()) Render2D.blurRect(ctx, x, y, w, h, r, 0xFFFFFFFF);
        Render2D.roundRect(ctx, x, y, w, h, r, ColorUtil.withAlpha(bgColor.rgb(), Math.round(opacity.f() * 2.55f)));
        if (outline.on()) Render2D.roundOutline(ctx, x, y, w, h, r, 1, 0x30FFFFFF);
    }

    /** The bar without items (also used for gallery previews). */
    public void drawBar(DrawContext ctx, float x0, float y0, float sx, String st, boolean real) {
        int r = radius.i();
        if (separate.on()) for (int i = 0; i < 9; i++) panel(ctx, x0 + i * 20 + 1, y0 + 1, 20, 20);
        else panel(ctx, x0, y0, 182, 22);
        int c = sel(), c2 = sel2();
        float g = glowSize.f();
        double t = System.currentTimeMillis() / 1000.0;
        float x = sx, y = y0, w = 22, h = 22;
        int sr = Math.max(0, r);
        switch (st) {
            case "Neon" -> {
                if (g > 0) Render2D.glowGradient(ctx, x, y, w, h, sr, g * 1.6f, ColorUtil.withAlpha(c, 200), ColorUtil.withAlpha(c2, 200));
                Render2D.roundOutlineGradient(ctx, x, y, w, h, sr, 1.5f, c, c2);
                Render2D.roundRect(ctx, x + 1, y + 1, w - 2, h - 2, Math.max(0, sr - 1), ColorUtil.withAlpha(c, 40));
            }
            case "Filled" -> Render2D.roundRect(ctx, x + 1, y + 1, w - 2, h - 2, Math.max(0, sr - 1), ColorUtil.withAlpha(c, 110));
            case "Underline" -> {
                Render2D.roundRect(ctx, x + 1, y + 1, w - 2, h - 2, Math.max(0, sr - 1), 0x22FFFFFF);
                if (g > 0) Render2D.glow(ctx, x + 4, y + h - 3, w - 8, 2, 1, g, ColorUtil.withAlpha(c, 180));
                Render2D.roundRect(ctx, x + 4, y + h - 3, w - 8, 2, 1, c);
            }
            case "Pulse" -> {
                float k = 0.5f + 0.5f * (float) Math.sin(t * 4);
                if (g > 0) Render2D.glow(ctx, x, y, w, h, sr, g * (0.6f + k), ColorUtil.withAlpha(c, Math.round(120 + 100 * k)));
                Render2D.roundOutline(ctx, x, y, w, h, sr, 1.5f, ColorUtil.withAlpha(c, Math.round(170 + 85 * k)));
            }
            case "Gradient" -> {
                Render2D.roundGradientH(ctx, x + 1, y + 1, w - 2, h - 2, Math.max(0, sr - 1), ColorUtil.withAlpha(c, 150), ColorUtil.withAlpha(c2, 150));
                if (g > 0) Render2D.glowGradient(ctx, x, y, w, h, sr, g, ColorUtil.withAlpha(c, 140), ColorUtil.withAlpha(c2, 140));
            }
            case "Minimal" -> Render2D.roundOutline(ctx, x + 1, y + 1, w - 2, h - 2, Math.max(0, sr - 1), 1, 0xC0FFFFFF);
            default -> { // Glow Outline
                if (g > 0) Render2D.glow(ctx, x, y, w, h, sr, g, ColorUtil.withAlpha(c, 190));
                Render2D.roundOutline(ctx, x, y, w, h, sr, 1.5f, c);
                Render2D.roundRect(ctx, x + 1.5f, y + 1.5f, w - 3, h - 3, Math.max(0, sr - 1), 0x18FFFFFF);
            }
        }
        if (!real) for (int i = 0; i < 9; i++) Render2D.roundRect(ctx, x0 + i * 20 + 7, y0 + 7, 8, 8, 2, ColorUtil.withAlpha(0xFFFFFF, 50 + i * 15));
    }

    private void item(DrawContext ctx, MinecraftClient mc, PlayerEntity p, ItemStack s, int x, int y, int n) {
        if (numbers.on() && n > 0) Render2D.scaledText(ctx, String.valueOf(n), x + 1, y + 13, 0.55f, 0x90FFFFFF, false);
        if (s.isEmpty()) return;
        ctx.drawItem(p, s, x, y, n);
        ctx.drawStackOverlay(mc.textRenderer, s, x, y);
    }

    public static void openGallery() {
        CustomHotbarModule m = INSTANCE;
        var mc = MinecraftClient.getInstance();
        dev.krivetka.client.gui.kit.GalleryScreen.open(new dev.krivetka.client.gui.kit.GalleryScreen("Hotbar styles", mc.currentScreen,
                java.util.List.of(STYLES), m.style::get, m.style::set,
                (ctx, o, x, y, w, h) -> {
                    ctx.fill(x, y, x + w, y + h, 0xFF2A3A2A);
                    dev.krivetka.client.render.ProcBg.draw(ctx, x, y, w, h, 13, 0xFF4C8C5A, 0xFF5A7FC8, 0xFF1C2A1C, 0, 0, 0, 0.8f);
                    var mat = ctx.getMatrices(); mat.pushMatrix();
                    float s = (w - 6) / 182f; mat.translate(x + 3, y + h / 2f - 11 * s); mat.scale(s, s);
                    m.drawBar(ctx, 0, 0, 2 * 20, o, false);
                    mat.popMatrix();
                }, m, null, "selected slot styles \u2014 enable the module to use it in game"));
    }
}
