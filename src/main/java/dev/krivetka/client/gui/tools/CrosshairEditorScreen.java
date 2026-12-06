package dev.krivetka.client.gui.tools;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.module.combat.CrosshairModule;
import dev.krivetka.client.setting.Setting;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Crosshair Editor: live preview on several backgrounds plus all crosshair settings. */
public final class CrosshairEditorScreen extends KitScreen {
    private static int bg = 0;
    private static final int[][] BGS = {{0xFF7FB2FF, 0xFFCFE3FF}, {0xFF4C8A3A, 0xFF2E5A22}, {0xFF151519, 0xFF2A2A33}, {0xFFE8E8E8, 0xFFB0B0B0}};
    private static final String[] BG_NAMES = {"Sky", "Grass", "Dark", "Light"};

    public CrosshairEditorScreen(Screen parent) { super("Crosshair Editor", parent); prefW = 520; prefH = 320; }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        CrosshairModule m = CrosshairModule.INSTANCE;
        subtitle = m.isEnabled() ? "Custom crosshair active" : "Vanilla crosshair (enable to use)";
        int lx = px + 10, ly = py + 32, lw = 200;
        int shapeRows = 1, tx = 0;
        for (String s : CrosshairModule.SHAPES) { int w = Render2D.width(s) + 8; if (tx + w > lw) { tx = 0; shapeRows++; } tx += w + 2; }
        int below = 20 + 18 + 11 + shapeRows * 15 + 6 + 28;
        int pv = Math.max(64, Math.min(150, ph - 32 - below));
        float big = pv >= 120 ? 3f : 2f;
        // preview
        Render2D.roundGradient(ctx, lx, ly, lw, pv, 6, BGS[bg][0], BGS[bg][1]);
        m.draw(ctx, lx + lw / 2f, ly + pv * 0.42f, big, true);
        Render2D.roundRect(ctx, lx + lw - 46, ly + pv - 38, 40, 32, 4, 0x40000000);
        m.draw(ctx, lx + lw - 26, ly + pv - 22, 1f, true);
        Render2D.text(ctx, (int) big + "x", lx + 6, ly + 6, 0xC0FFFFFF, true);
        Render2D.text(ctx, "1x", lx + lw - 44, ly + pv - 48, 0xC0FFFFFF, true);
        int bx = lx;
        for (int i = 0; i < BG_NAMES.length; i++) { int fi = i; chip(ctx, mx, my, bx, ly + pv + 6, 48, 14, BG_NAMES[i], bg == i, () -> bg = fi); bx += 50; }
        int y = ly + pv + 26;
        toggle(ctx, mx, my, lx, y, "en", m.isEnabled(), () -> { m.toggle(); ConfigManager.markDirty(); });
        Render2D.text(ctx, "Use custom crosshair", lx + 26, y + 2, Theme.TEXT, false);
        y += 18;
        Render2D.text(ctx, "Shape", lx, y, Theme.TEXT_DIM, false);
        y += 11;
        int sx = lx, row = 0;
        for (String s : CrosshairModule.SHAPES) {
            int w = Render2D.width(s) + 8;
            if (sx + w > lx + lw) { sx = lx; y += 15; row++; }
            chip(ctx, mx, my, sx, y, w, 13, s, m.shape.is(s), () -> { m.shape.set(s); if (s.equals("Image") && m.image.get().isBlank()) m.pickImage.run(); ConfigManager.markDirty(); });
            sx += w + 2;
        }
        button(ctx, mx, my, lx, py + ph - 28, 96, 16, "Reset crosshair", 2, () -> confirm("Reset crosshair?", "All crosshair settings return to their defaults.", "Reset", () -> {
            boolean on = m.isEnabled(); m.resetToDefaults(); m.setEnabled(on); ConfigManager.markDirty();
        }));
        button(ctx, mx, my, lx + 100, py + ph - 28, 100, 16, "Choose image...", 1, m.pickImage::run);
        // settings
        int rx = lx + lw + 12, rw = pw - lw - 32;
        int top = py + 32;
        int cy = beginScroll(ctx, "xs", rx - 2, top, rw + 4, py + ph - 10 - top);
        for (Setting<?> st : m.settings()) {
            if (st == m.shape || !st.isVisible()) continue;
            cy = settingRow(ctx, mx, my, m, st, rx, cy, rw - 6);
        }
        endScroll(ctx, cy);
    }
}
