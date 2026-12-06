package dev.krivetka.client.gui.tools;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.hud.HudEditorScreen;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.hud.WidgetElement;
import dev.krivetka.client.util.Placeholders;
import dev.krivetka.client.util.Render2D;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Widget Studio: build up to 8 custom text widgets from placeholders. */
public final class WidgetStudioScreen extends KitScreen {
    private static int slot = 1;
    public WidgetStudioScreen(Screen parent) { super("Widget Studio", parent); prefW = 520; prefH = 320; }

    static WidgetElement widget(int i) { return ModuleManager.byId("hud_widget_" + i) instanceof WidgetElement w ? w : null; }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        subtitle = "Custom HUD widgets with live {placeholders}";
        int x = px + 10, y = py + 32;
        for (int i = 1; i <= 8; i++) {
            WidgetElement w = widget(i);
            final int s = i;
            String label = (w != null && w.isEnabled() ? "\u25CF " : "") + i;
            chip(ctx, mx, my, x + (i - 1) * 30, y, 27, 16, label, slot == i, () -> { slot = s; resetScroll("ws"); });
        }
        WidgetElement w = widget(slot);
        if (w == null) return;
        button(ctx, mx, my, px + pw - 100, y, 90, 16, "HUD editor", 3, () -> client.setScreen(new HudEditorScreen(this)));
        y += 24;
        int lw = pw / 2 - 14;
        toggleRow(ctx, mx, my, x, y, lw, "Show on HUD", "Enable this widget", w.isEnabled(), () -> { w.toggle(); ConfigManager.markDirty(); });
        y += 20;
        Render2D.text(ctx, "Name", x, y + 4, Theme.TEXT_DIM, false);
        field(ctx, mx, my, "title" + slot, x + 40, y, lw - 40, 16, w.title.get(), "Widget name", false, v -> { w.title.set(v); ConfigManager.markDirty(); });
        y += 20;
        Render2D.text(ctx, "Text", x, y + 4, Theme.TEXT_DIM, false);
        field(ctx, mx, my, "tpl" + slot, x + 40, y, lw - 40, 16, w.template.get(), "e.g. FPS {fps} | Ping {ping}", true, v -> { w.template.set(v); ConfigManager.markDirty(); });
        y += 22;
        caption(ctx, "Preview", x, y);
        y += 12;
        String[] lines = w.template.get().split("\\|", 4);
        int ph2 = lines.length * 11 + 8;
        Render2D.roundRect(ctx, x, y, lw, ph2, 5, 0xB00E0E14);
        for (int i = 0; i < lines.length; i++) Render2D.text(ctx, Render2D.ellipsis(client.player == null ? lines[i].trim() : Placeholders.apply(lines[i].trim()), lw - 10), x + 5, y + 4 + i * 11, Theme.TEXT, true);
        y += ph2 + 6;
        caption(ctx, "Style", x, y);
        y += 12;
        int sy = beginScroll(ctx, "ws", x, y, lw, py + ph - 12 - y);
        for (var st : w.settings()) {
            String id = st.id();
            if (id.equals("title") || id.equals("template") || id.startsWith("pos") || id.startsWith("off")) continue;
            sy = settingRow(ctx, mx, my, w, st, x, sy, lw - 6);
        }
        endScroll(ctx, sy);
        int hx = px + pw / 2 + 4, hy = py + 56, hw = pw / 2 - 14;
        caption(ctx, "Placeholders (click to insert)", hx, hy);
        hy += 12;
        int ly = beginScroll(ctx, "ph", hx, hy, hw, py + ph - 12 - hy);
        for (Map.Entry<String, String> e : Placeholders.HELP.entrySet()) {
            if (rowVisible(ly, 13)) {
                boolean hov = hover(mx, my, hx, ly, hw, 12);
                if (hov) Render2D.roundRect(ctx, hx, ly, hw - 6, 12, 3, Theme.SURFACE_2);
                Render2D.text(ctx, "{" + e.getKey() + "}", hx + 3, ly + 2, Theme.accent(), false);
                Render2D.text(ctx, Render2D.ellipsis(e.getValue(), hw - 90), hx + 80, ly + 2, Theme.TEXT_DIM, false);
                String key = "{" + e.getKey() + "}";
                region(hx, ly, hw - 6, 12, b -> { w.template.set(w.template.get() + key); ConfigManager.markDirty(); });
            }
            ly += 13;
        }
        endScroll(ctx, ly);
    }
}
