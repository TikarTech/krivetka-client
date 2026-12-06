package dev.krivetka.client.gui.kit;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.Setting;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/**
 * Generic visual picker: a grid of live preview tiles on the left and the owning module's settings on the right.
 * Used for menu backgrounds, skyboxes, hotbar styles, highlight styles, jump circle styles...
 */
public class GalleryScreen extends KitScreen {
    public interface Tile { void draw(DrawContext ctx, String option, int x, int y, int w, int h); }

    private final List<String> options;
    private final Supplier<String> current;
    private final Consumer<String> select;
    private final Tile tile;
    private final Module module;
    private final List<Setting<?>> shown;

    public GalleryScreen(String title, Screen parent, List<String> options, Supplier<String> current, Consumer<String> select,
                         Tile tile, Module module, List<Setting<?>> shown, String subtitle) {
        super(title, parent);
        this.options = options; this.current = current; this.select = select; this.tile = tile; this.module = module; this.shown = shown;
        this.subtitle = subtitle;
        prefW = 640; prefH = 340;
    }

    public static void open(GalleryScreen s) { MinecraftClient mc = MinecraftClient.getInstance(); mc.send(() -> mc.setScreen(s)); }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        int settingsW = module == null ? 0 : 190;
        int gx = px + 10, gy = py + 34, gw = pw - 20 - (settingsW > 0 ? settingsW + 10 : 0), gh = ph - 44;
        int cols = Math.max(2, gw / 120), tw = (gw - (cols - 1) * 6 - 4) / cols, th = Math.round(tw * 0.62f) + 14;
        int y = beginScroll(ctx, "tiles", gx, gy, gw, gh);
        String cur = current.get();
        for (int i = 0; i < options.size(); i++) {
            int cx = gx + (i % cols) * (tw + 6), cy = y + (i / cols) * (th + 6);
            if (!rowVisible(cy, th)) continue;
            String o = options.get(i);
            boolean sel = o.equals(cur), hov = hover(mx, my, cx, cy, tw, th) && my >= gy && my < gy + gh;
            Render2D.roundRect(ctx, cx, cy, tw, th, 6, hov ? Theme.SURFACE_2 : Theme.SURFACE);
            ctx.enableScissor(cx + 3, cy + 3, cx + tw - 3, cy + th - 14);
            try { tile.draw(ctx, o, cx + 3, cy + 3, tw - 6, th - 17); } finally { ctx.disableScissor(); }
            Render2D.text(ctx, Render2D.ellipsis(o, tw - 8), cx + 5, cy + th - 11, sel ? Theme.ACTIVE : Theme.VALUE, false);
            if (sel) Render2D.roundOutline(ctx, cx, cy, tw, th, 6, 1.5f, ColorUtil.withAlpha(Theme.accent(), 230));
            region(cx, cy, tw, th, b -> { select.accept(o); ConfigManager.markDirty(); dev.krivetka.client.sound.Sounds.click(); });
        }
        int rows = (options.size() + cols - 1) / cols;
        endScroll(ctx, y + rows * (th + 6));
        if (module != null) {
            int sx = px + pw - settingsW - 10;
            Render2D.roundRect(ctx, sx - 4, gy, settingsW + 4, gh, 6, ColorUtil.withAlpha(Theme.SURFACE, 160));
            int sy = beginScroll(ctx, "settings", sx, gy + 4, settingsW, gh - 8);
            if (shown == null) sy = settingRows(ctx, mx, my, module, sx + 2, sy, settingsW - 8);
            else for (Setting<?> st : shown) if (st.isVisible()) sy = settingRow(ctx, mx, my, module, st, sx + 2, sy, settingsW - 8);
            endScroll(ctx, sy + 4);
        }
    }
}
