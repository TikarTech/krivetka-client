package dev.krivetka.client.gui.mods;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.widget.KButton;
import dev.krivetka.client.gui.widget.KTextField;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Lists the Fabric mods that are actually loaded. */
public final class ModsScreen extends Screen implements dev.krivetka.client.gui.KrivetkaScreen {
    private final Screen parent;
    private final List<ModContainer> all = new ArrayList<>();
    private final List<ModContainer> shown = new ArrayList<>();
    private KTextField search;
    private String query = "";
    private boolean showLibraries;
    private double scroll;
    private int px, py, pw, ph;

    public ModsScreen(Screen parent) {
        super(Text.literal("Mods"));
        this.parent = parent;
        all.addAll(FabricLoader.getInstance().getAllMods());
        all.sort(Comparator.comparing(m -> m.getMetadata().getName().toLowerCase(Locale.ROOT)));
    }

    @Override protected void init() {
        pw = Math.min(460, width - 20); ph = height - 30; px = (width - pw) / 2; py = 15;
        search = addDrawableChild(new KTextField(textRenderer, px + 10, py + 30, pw - 150, 18, "Search mods"));
        search.setText(query);
        search.setChangedListener(s -> { query = s; scroll = 0; filter(); });
        addDrawableChild(new KButton(px + pw - 134, py + 31, 70, 16, showLibraries ? "All mods" : "Main mods", KButton.Style.SECONDARY,
                () -> { showLibraries = !showLibraries; filter(); clearAndInit(); })).hint("Toggle libraries and built-in mods");
        addDrawableChild(new KButton(px + pw - 60, py + 31, 50, 16, "Done", KButton.Style.SECONDARY, this::close));
        filter();
    }

    private void filter() {
        shown.clear();
        String q = query.toLowerCase(Locale.ROOT);
        for (ModContainer m : all) {
            var md = m.getMetadata();
            boolean lib = m.getContainingMod().isPresent() || md.getType().equals("builtin") || md.getId().startsWith("fabric-") || md.getId().equals("mixinextras");
            if (!showLibraries && lib) continue;
            if (!q.isEmpty() && !md.getName().toLowerCase(Locale.ROOT).contains(q) && !md.getId().contains(q)) continue;
            shown.add(m);
        }
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.max(0, Math.min(Math.max(0, shown.size() * 32 - (ph - 64)), scroll - v * 20));
        return true;
    }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        if (parent != null && client.world == null) parent.renderBackground(ctx, mx, my, delta);
        dev.krivetka.client.gui.KrivetkaScreen.backdrop(ctx, width, height, Math.max(0.3f, dev.krivetka.client.gui.Theme.dim()));
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        Paint.panel(ctx, px, py, pw, ph);
        Render2D.scaledText(ctx, "Mods", px + 10, py + 9, 1.5f, Theme.TEXT, false);
        Render2D.text(ctx, shown.size() + " shown  \u2022  " + all.size() + " loaded", px + 60, py + 13, Theme.TEXT_DIM, false);
        int top = py + 56, bottom = py + ph - 6;
        ctx.enableScissor(px, top, px + pw, bottom);
        int y = top - (int) scroll;
        for (ModContainer m : shown) {
            if (y + 30 >= top && y <= bottom) {
                var md = m.getMetadata();
                boolean krivetka = md.getId().equals("krivetka");
                Render2D.roundRect(ctx, px + 8, y, pw - 16, 30, 4, krivetka ? 0x30FF7A59 : 0x16FFFFFF);
                Render2D.text(ctx, md.getName(), px + 16, y + 5, krivetka ? Theme.accent() : Theme.TEXT, false);
                String v = md.getVersion().getFriendlyString();
                Render2D.text(ctx, v, px + pw - 16 - Render2D.width(v), y + 5, Theme.TEXT_FAINT, false);
                String d = md.getDescription().replace('\n', ' ');
                int max = pw - 40;
                d = Render2D.ellipsis(d, max);
                Render2D.text(ctx, d.isEmpty() ? md.getId() : d, px + 16, y + 17, Theme.TEXT_DIM, false);
            }
            y += 32;
        }
        ctx.disableScissor();
        super.render(ctx, mx, my, delta);
    }

    @Override public void close() { client.setScreen(parent); }
}
