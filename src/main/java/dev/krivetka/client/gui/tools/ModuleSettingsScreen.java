package dev.krivetka.client.gui.tools;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Standalone settings window for one module (used by tool tiles and in-game hotkeys). */
public class ModuleSettingsScreen extends KitScreen {
    protected final Module module;

    public ModuleSettingsScreen(Screen parent, Module m) { super(m.name(), parent); this.module = m; prefW = 380; prefH = 300; subtitle = m.category().display(); }

    public static void open(Module m) { MinecraftClient mc = MinecraftClient.getInstance(); mc.send(() -> mc.setScreen(new ModuleSettingsScreen(mc.currentScreen, m))); }

    /** Extra content above the settings (status, actions). Returns y after it. */
    protected int header(DrawContext ctx, int mx, int my, int x, int y, int w) { return y; }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        int x = px + 12, w = pw - 24, y = py + 34;
        int top = y, h = py + ph - 16 - top;
        int cy = beginScroll(ctx, "ms", x - 2, top, w + 4, h);
        cy = paragraph(ctx, module.description(), x, cy, w, Theme.DESC) + 4;
        if (module.toggleable()) cy = toggleRow(ctx, mx, my, x, cy, w - 4, "Enabled", null, module.isEnabled(), module::toggle);
        cy = header(ctx, mx, my, x, cy, w - 4);
        cy = settingRows(ctx, mx, my, module, x, cy, w - 4);
        endScroll(ctx, cy + 6);
        if (hint.isEmpty()) hint = Render2D.ellipsis(module.description(), pw - 20);
    }
}
