package dev.krivetka.client.gui.radial;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.utility.RadialMenuModule;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.InputStats;
import dev.krivetka.client.util.Render2D;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/** The radial wheel itself: point with the mouse, release the key (or click) to choose. */
public final class RadialMenuScreen extends Screen {
    private final RadialMenuModule m;
    private final List<RadialMenuModule.Sector> sectors;
    private int hovered = -1;
    private final long opened = System.currentTimeMillis();
    private boolean done;

    public RadialMenuScreen(RadialMenuModule m) { super(Text.literal("Radial Menu")); this.m = m; this.sectors = m.list(); }

    @Override public boolean shouldPause() { return false; }
    @Override public void renderBackground(DrawContext ctx, int mx, int my, float d) { ctx.fill(0, 0, width, height, 0x40000000); }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        int cx = width / 2, cy = height / 2, n = Math.max(1, sectors.size());
        float open = Math.min(1f, (System.currentTimeMillis() - opened) / 120f);
        float R = 78 * (0.7f + 0.3f * open), r0 = 26;
        double dx = mx - cx, dy = my - cy;
        hovered = -1;
        if (Math.hypot(dx, dy) > r0 && !sectors.isEmpty()) {
            double a = Math.atan2(dy, dx) + Math.PI / 2 + Math.PI / n;
            if (a < 0) a += Math.PI * 2;
            hovered = (int) (a / (Math.PI * 2 / n)) % n;
        }
        Render2D.circle(ctx, cx, cy, R + 4, ColorUtil.mulAlpha(0xC0101018, open));
        for (int i = 0; i < sectors.size(); i++) {
            double ang = -Math.PI / 2 + i * Math.PI * 2 / n;
            float sx = (float) (cx + Math.cos(ang) * (R - 24)), sy = (float) (cy + Math.sin(ang) * (R - 24));
            boolean h = i == hovered;
            Render2D.circle(ctx, sx, sy, h ? 19 : 16, h ? ColorUtil.withAlpha(Theme.accent(), 220) : ColorUtil.mulAlpha(0xFF2A2A36, open));
            var s = sectors.get(i);
            if (s.type.equals("Item")) {
                var it = RadialMenuModule.itemOf(s.value);
                if (it != null) ctx.drawItem(new ItemStack(it), Math.round(sx) - 8, Math.round(sy) - 8);
            } else {
                String ic = switch (s.type) { case "Module" -> moduleOn(s) ? "\u25C9" : "\u25CB"; case "Command" -> "/"; case "Chat" -> "\u2709"; default -> "\u2726"; };
                Render2D.centeredText(ctx, ic, Math.round(sx), Math.round(sy) - 4, 0xFFFFFFFF, false);
            }
        }
        Render2D.ring(ctx, cx, cy, r0, 2, ColorUtil.withAlpha(Theme.accent(), 160));
        String center = hovered >= 0 ? RadialMenuModule.label(sectors.get(hovered)) : sectors.isEmpty() ? "No sectors" : "Choose";
        Render2D.centeredText(ctx, Render2D.ellipsis(center, 120), cx, cy + (int) R + 10, 0xFFFFFFFF, true);
        if (hovered >= 0) Render2D.centeredText(ctx, sectors.get(hovered).type, cx, cy - 4, Theme.TEXT_DIM, false);
    }

    private static boolean moduleOn(RadialMenuModule.Sector s) { var mod = dev.krivetka.client.module.ModuleManager.byId(s.value); return mod != null && mod.isEnabled(); }

    @Override public void tick() {
        if (done) return;
        if (System.currentTimeMillis() - opened > 150 && !InputStats.keyDown(m.openKey.key())) choose();
    }

    private void choose() {
        done = true;
        int h = hovered;
        close();
        if (h >= 0 && h < sectors.size()) m.run(sectors.get(h));
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) { choose(); return true; }
}
