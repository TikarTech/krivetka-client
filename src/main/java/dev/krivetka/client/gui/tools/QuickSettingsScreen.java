package dev.krivetka.client.gui.tools;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.keybind.KeybindManager;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.ui.QuickSettingsModule;
import dev.krivetka.client.sound.Sounds;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;

/** Quick Settings panel. Edit mode lets the user choose which modules appear. */
public final class QuickSettingsScreen extends KitScreen {
    private boolean edit;
    private String query = "";
    private final long openedAt = System.currentTimeMillis();

    public QuickSettingsScreen(Screen parent) { super("Quick Settings", parent); prefW = 360; prefH = 230; }

    private QuickSettingsModule q() { return QuickSettingsModule.INSTANCE; }

    @Override public void tick() {
        // "Hold to show": close when the key is released (after a short grace period).
        if (!edit && q().closeOnRelease.on() && q().key() >= 0 && System.currentTimeMillis() - openedAt > 250
                && org.lwjgl.glfw.GLFW.glfwGetKey(client.getWindow().getHandle(), q().key()) != org.lwjgl.glfw.GLFW.GLFW_PRESS) close();
    }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        subtitle = edit ? "choose toggles" : KeybindManager.keyName(q().key());
        button(ctx, mx, my, px + pw - 22 - 56, py + 6, 52, 16, edit ? "Done" : "Edit", edit ? 0 : 1, () -> { edit = !edit; resetScroll("qs"); });
        int x = px + 10, w = pw - 20, top = py + 34, h = py + ph - 16 - top;
        if (edit) { editList(ctx, mx, my, x, top, w, h); return; }
        List<Module> mods = q().modules();
        int cy = beginScroll(ctx, "qs", x - 2, top, w + 4, h);
        if (mods.isEmpty()) Render2D.centeredText(ctx, "Empty - press Edit to add toggles", x + w / 2, cy + 30, Theme.TEXT_FAINT, false);
        boolean grid = q().layout.is("Grid");
        int cols = grid ? Math.max(2, w / 110) : 1, gap = 5, tw = (w - (cols - 1) * gap) / cols, th = grid ? 34 : 20;
        for (int i = 0; i < mods.size(); i++) {
            Module m = mods.get(i);
            int tx = x + (i % cols) * (tw + gap), ty = cy + (i / cols) * (th + gap);
            boolean hov = hover(mx, my, tx, ty, tw, th);
            float on = anim("q" + m.id(), m.isEnabled() ? 1 : 0).update(m.isEnabled() ? 1 : 0, 14);
            Render2D.roundRect(ctx, tx, ty, tw, th, 6, ColorUtil.lerp(hov ? Theme.SURFACE_3 : Theme.SURFACE_2, ColorUtil.withAlpha(Theme.accent(), 255), 0.35f * on));
            Render2D.text(ctx, Render2D.ellipsis(m.name(), tw - 34), tx + 8, grid ? ty + 7 : ty + 6, Theme.TEXT, false);
            if (grid) Render2D.text(ctx, m.toggleable() ? (m.isEnabled() ? "On" : "Off") : "Open", tx + 8, ty + 19, m.isEnabled() ? Theme.accent() : Theme.TEXT_FAINT, false);
            if (m.toggleable()) Paint.toggle(ctx, tx + tw - 24, ty + (th - 10) / 2, on);
            region(tx, ty, tw, th, b -> {
                if (b == 1 || !m.toggleable()) { client.setScreen(new ModuleSettingsScreen(this, m)); return; }
                m.toggle(); Sounds.toggle(m.isEnabled()); ConfigManager.markDirty();
            });
            if (hov) hint = m.description() + "  \u2022  right-click: settings";
        }
        endScroll(ctx, cy + ((mods.size() + cols - 1) / cols) * (th + gap));
    }

    private void editList(DrawContext ctx, int mx, int my, int x, int top, int w, int h) {
        field(ctx, mx, my, "q", x, top, w, 16, query, "Search modules", true, v -> query = v);
        top += 20; h -= 20;
        int cy = beginScroll(ctx, "qs", x - 2, top, w + 4, h);
        String ql = query.toLowerCase(Locale.ROOT);
        for (Module m : ModuleManager.all()) {
            if (!ql.isEmpty() && !m.name().toLowerCase(Locale.ROOT).contains(ql)) continue;
            if (rowVisible(cy, 18)) toggleRow(ctx, mx, my, x, cy, w - 6, m.name() + "  \u00B7 " + m.category().display(), m.description(), q().has(m), () -> q().toggleItem(m));
            cy += 18;
        }
        endScroll(ctx, cy);
    }

    @Override protected boolean onKey(KeyInput input) {
        if (input.key() == q().key() && !edit) { close(); return true; }
        return false;
    }
}
