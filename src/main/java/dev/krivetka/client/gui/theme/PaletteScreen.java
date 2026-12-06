package dev.krivetka.client.gui.theme;

import com.google.gson.JsonObject;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.module.ui.ThemeModule;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** "Change client colour": three palettes with mock-up previews; Preview applies live, Apply keeps, Revert goes back. */
public final class PaletteScreen extends KitScreen {
    /** Look before this window started previewing (null = nothing previewed). */
    private JsonObject before;
    private String previewing;

    public PaletteScreen(Screen parent) { super("Change client colour", parent); prefW = 560; prefH = 300; subtitle = "three ready palettes for the whole client and HUD"; }

    public static void open() { MinecraftClient mc = MinecraftClient.getInstance(); mc.send(() -> mc.setScreen(new PaletteScreen(mc.currentScreen))); }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        int gap = 8, x = px + 10, y = py + 36, cw = (pw - 20 - gap * 2) / 3, ch = ph - 36 - 44;
        String cur = ThemeModule.INSTANCE.palette.get();
        for (int i = 0; i < ClientPalettes.ALL.size(); i++) {
            ClientPalettes.Palette p = ClientPalettes.ALL.get(i);
            int cx = x + i * (cw + gap);
            boolean sel = p.name().equals(cur), prev = p.name().equals(previewing);
            card(ctx, p, cx, y, cw, ch, sel);
            if (sel) Render2D.roundOutline(ctx, cx - 1, y - 1, cw + 2, ch + 2, 9, 1.5f, ColorUtil.withAlpha(Theme.accent(), 230));
            int by = y + ch - 22;
            button(ctx, mx, my, cx + 8, by, (cw - 20) / 2, 16, prev ? "Previewing" : "Preview", 1, () -> preview(p));
            button(ctx, mx, my, cx + 12 + (cw - 20) / 2, by, (cw - 20) / 2, 16, sel && previewing == null ? "Applied \u2714" : "Apply", 0, () -> applyNow(p));
        }
        int fy = py + ph - 30;
        if (previewing != null) {
            Render2D.text(ctx, "Preview: " + previewing + " \u2014 Apply to keep it or Revert to go back", x, fy + 4, Theme.DESC, false);
            button(ctx, mx, my, px + pw - 110, fy, 100, 16, "Revert preview", 2, this::cancelPreview);
        } else {
            boolean can = ClientPalettes.hasPrevious();
            Render2D.text(ctx, can ? "Previous palette: " + ClientPalettes.previousName() : "Pick a palette \u2014 the whole client changes instantly", x, fy + 4, Theme.DESC, false);
            if (can) button(ctx, mx, my, px + pw - 150, fy, 140, 16, "Revert to previous palette", 3, () -> {
                ClientPalettes.revert();
                Notifications.info("Client colour", "Previous palette restored");
            });
        }
    }

    private void preview(ClientPalettes.Palette p) {
        if (before == null) before = ClientPalettes.snapshot();
        ClientPalettes.apply(p, false);
        previewing = p.name();
    }

    private void applyNow(ClientPalettes.Palette p) {
        if (before != null) { ClientPalettes.restore(before); before = null; }
        ClientPalettes.apply(p, true);
        previewing = null;
        Notifications.success("Client colour", p.name() + " applied");
    }

    private void cancelPreview() {
        if (before != null) ClientPalettes.restore(before);
        before = null; previewing = null;
    }

    @Override public void close() { if (previewing != null) cancelPreview(); super.close(); }

    /** Mock-up of the client in this palette, drawn from the palette's own colours (independent of the current theme). */
    private void card(DrawContext ctx, ClientPalettes.Palette p, int x, int y, int w, int h, boolean sel) {
        int panel = p.panel() | 0xFF000000;
        boolean light = ColorUtil.luminance(p.surface()) > 0.45;
        int s2 = light ? ColorUtil.darken(p.surface(), 0.05f) : ColorUtil.brighten(p.surface(), 0.05f);
        Render2D.roundRect(ctx, x, y, w, h, 8, panel);
        Render2D.roundOutline(ctx, x, y, w, h, 8, 1, light ? 0x30000000 : 0x30FFFFFF);
        Render2D.roundGradientH(ctx, x, y, w, 4, 2, p.accent(), p.accent2());
        int ix = x + 8, iw = w - 16, cy = y + 10;
        Render2D.boldText(ctx, p.name(), ix, cy, p.heading());
        cy += 11;
        Render2D.text(ctx, Render2D.ellipsis(p.tagline(), iw), ix, cy, p.desc(), false);
        cy += 14;
        // module cards
        for (int k = 0; k < 2; k++) {
            boolean on = k == 0;
            Render2D.roundRect(ctx, ix, cy, iw, 24, 5, p.surface());
            if (on) Render2D.roundGradientH(ctx, ix, cy, iw, 24, 5, ColorUtil.withAlpha(p.accent(), 60), ColorUtil.withAlpha(p.accent2(), 20));
            Render2D.text(ctx, on ? "Jump Circle" : "Skybox", ix + 6, cy + 4, on ? ColorUtil.lerp(p.text(), p.active(), 0.55f) : p.text(), false);
            Render2D.text(ctx, on ? "Rings when you land" : "Custom sky styles", ix + 6, cy + 14, p.desc(), false);
            // toggle
            int tx = ix + iw - 22, ty = cy + 8;
            Render2D.roundRect(ctx, tx, ty, 16, 9, 4.5f, on ? p.accent() : s2);
            Render2D.circle(ctx, on ? tx + 11.5f : tx + 4.5f, ty + 4.5f, 3.4f, 0xFFFFFFFF);
            cy += 28;
        }
        // slider row
        Render2D.text(ctx, "Size", ix, cy, p.secondary(), false);
        Render2D.text(ctx, "1.40x", ix + iw - Render2D.width("1.40x"), cy, p.value(), false);
        cy += 11;
        Render2D.roundRect(ctx, ix, cy, iw, 3, 1.5f, s2);
        Render2D.roundGradientH(ctx, ix, cy, iw * 0.6f, 3, 1.5f, p.accent(), p.accent2());
        Render2D.circle(ctx, ix + iw * 0.6f, cy + 1.5f, 3.5f, 0xFFFFFFFF);
        cy += 9;
        // buttons
        Render2D.roundGradientH(ctx, ix, cy, iw / 2 - 2, 14, 4, p.accent(), p.accent2());
        Render2D.text(ctx, "Primary", ix + (iw / 2 - 2 - Render2D.width("Primary")) / 2, cy + 3, 0xFFFFFFFF, false);
        Render2D.roundRect(ctx, ix + iw / 2 + 2, cy, iw / 2 - 2, 14, 4, s2);
        Render2D.text(ctx, "Inactive", ix + iw / 2 + 2 + (iw / 2 - 2 - Render2D.width("Inactive")) / 2, cy + 3, p.inactive(), false);
        cy += 19;
        // HUD sample
        if (cy + 16 < y + h - 26) {
            Render2D.roundRect(ctx, ix, cy, 70, 14, 4, ColorUtil.withAlpha(p.hudBg(), 200));
            Render2D.text(ctx, "FPS", ix + 4, cy + 3, p.accent(), false);
            Render2D.text(ctx, "144", ix + 6 + Render2D.width("FPS"), cy + 3, p.hudText(), false);
        }
    }
}
