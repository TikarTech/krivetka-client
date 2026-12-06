package dev.krivetka.client.gui.tools;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.keybind.KeybindManager;
import dev.krivetka.client.keybind.KeybindManager.Bind;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Keybind Manager: every client key binding in one list with conflict detection, rebind and reset. */
public final class KeybindsScreen extends KitScreen {
    private static int filter; // 0 all, 1 bound, 2 conflicts
    private String query = "";

    public KeybindsScreen(Screen parent) { super("Keybind Manager", parent); prefW = 460; prefH = 310; }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        List<Bind> all = KeybindManager.allBinds();
        int bound = 0, conflicts = 0;
        for (Bind b : all) { if (b.key() >= 0) bound++; if (KeybindManager.conflict(b) != null) conflicts++; }
        subtitle = bound + " bound \u2022 " + conflicts + " conflicts";
        int x = px + 10, y = py + 34;
        String[] f = {"All", "Bound", "Conflicts"};
        for (int i = 0; i < 3; i++) { int idx = i; int bw = buttonW(f[i]) + 6; chip(ctx, mx, my, x, y, bw, 16, f[i], filter == i, () -> { filter = idx; resetScroll("kb"); }); x += bw + 3; }
        field(ctx, mx, my, "q", x + 6, y, 120, 16, query, "Search", true, v -> query = v);
        button(ctx, mx, my, px + pw - 96, y, 86, 16, "Reset all keys", 2, () -> confirm("Reset all keys?", "Every client binding returns to its default.", "Reset", () -> {
            for (Bind b : KeybindManager.allBinds()) b.set(b.def());
            ConfigManager.markDirty(); Notifications.info("Keybinds", "All keys reset to defaults");
        }));
        int top = y + 22, h = py + ph - 16 - top;
        int cy = beginScroll(ctx, "kb", px + 8, top, pw - 16, h);
        String q = query.toLowerCase(Locale.ROOT);
        int rw = pw - 24;
        for (Bind b : all) {
            String c = KeybindManager.conflict(b);
            if (filter == 1 && b.key() < 0) continue;
            if (filter == 2 && c == null) continue;
            if (!q.isEmpty() && !b.name().toLowerCase(Locale.ROOT).contains(q) && !KeybindManager.keyName(b.key()).toLowerCase(Locale.ROOT).contains(q)) continue;
            if (rowVisible(cy, 22)) {
                int rx = px + 12;
                Render2D.roundRect(ctx, rx, cy, rw, 20, 4, Theme.SURFACE_2);
                Render2D.text(ctx, Render2D.ellipsis(b.name(), rw / 2 - 10), rx + 8, cy + 6, Theme.TEXT, false);
                String sub = b.setting() == null ? b.module().category().display() : "extra key";
                if (c != null) { sub = "\u26A0 also: " + c; }
                Render2D.text(ctx, Render2D.ellipsis(sub, rw / 2 - 100), rx + rw / 2, cy + 6, c != null ? Theme.WARNING : Theme.TEXT_FAINT, false);
                keyChip(ctx, mx, my, "k" + b.module().id() + (b.setting() == null ? "" : b.setting().id()), rx + rw - 120, cy + 3, 70, 14, b.key(), k -> b.set(k));
                boolean isDef = b.key() == b.def();
                button(ctx, mx, my, rx + rw - 46, cy + 3, 42, 14, "Reset", isDef ? 3 : 1, () -> { b.set(b.def()); ConfigManager.markDirty(); });
            }
            cy += 22;
        }
        endScroll(ctx, cy);
        if (hint.isEmpty()) hint = "Conflicts with Minecraft controls are shown too - both actions fire on that key";
    }
}
