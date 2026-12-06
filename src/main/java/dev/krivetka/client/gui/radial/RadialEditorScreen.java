package dev.krivetka.client.gui.radial;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.keybind.KeybindManager;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.utility.RadialMenuModule;
import dev.krivetka.client.util.Render2D;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;

/** Editor for the radial menu sectors. */
public final class RadialEditorScreen extends KitScreen {
    private List<RadialMenuModule.Sector> list;
    public RadialEditorScreen(Screen parent) { super("Radial Menu", parent); prefW = 540; prefH = 320; list = RadialMenuModule.INSTANCE.list(); }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        RadialMenuModule m = RadialMenuModule.INSTANCE;
        subtitle = "Hold " + KeybindManager.keyName(m.openKey.key()) + " in game, point, release";
        int x = px + 10, y = py + 32;
        toggleRow(ctx, mx, my, x, y, 200, "Radial Menu enabled", "", m.isEnabled(), () -> { m.toggle(); dev.krivetka.client.config.ConfigManager.markDirty(); });
        button(ctx, mx, my, x + 210, y, 90, 16, "+ Sector", 0, () -> { if (list.size() < 12) { list.add(new RadialMenuModule.Sector("Module", "fullbright", "")); m.save(list); } });
        button(ctx, mx, my, x + 306, y, 70, 16, "Defaults", 3, () -> confirm("Reset sectors?", "Restore the default 8 sectors.", "Reset", () -> { m.sectors.reset(); list = m.list(); }));
        int lw = pw - 196, top = y + 22;
        int ry = beginScroll(ctx, "sectors", px + 8, top, lw, py + ph - 12 - top);
        for (int i = 0; i < list.size(); i++) {
            var s = list.get(i);
            final int idx = i;
            if (rowVisible(ry, 42)) {
                Render2D.roundRect(ctx, px + 10, ry, lw - 6, 40, 5, Theme.SURFACE_2);
                Render2D.text(ctx, (i + 1) + ".", px + 14, ry + 5, Theme.TEXT_FAINT, false);
                int cx = px + 28;
                for (String t : RadialMenuModule.TYPES) {
                    int w = Render2D.width(t) + 10;
                    chip(ctx, mx, my, cx, ry + 3, w, 14, t, s.type.equals(t), () -> { s.type = t; s.value = t.equals("Item") ? "minecraft:golden_apple" : t.equals("Module") ? "fullbright" : t.equals("Tool") ? "screenshots" : ""; s.label = ""; m.save(list); });
                    cx += w + 3;
                }
                button(ctx, mx, my, px + lw - 50, ry + 3, 18, 14, "\u25B2", 3, () -> { if (idx > 0) { list.add(idx - 1, list.remove(idx)); m.save(list); } });
                button(ctx, mx, my, px + lw - 28, ry + 3, 18, 14, "\u2716", 2, () -> { list.remove(idx); m.save(list); });
                int fy = ry + 21;
                if (s.type.equals("Module")) {
                    Module mod = ModuleManager.byId(s.value);
                    button(ctx, mx, my, px + 28, fy, 150, 15, mod == null ? s.value : mod.name(), 3, () -> {
                        var all = ModuleManager.all();
                        int k = all.indexOf(ModuleManager.byId(s.value));
                        for (int step = 1; step <= all.size(); step++) { Module n = all.get((k + step) % all.size()); if (n.toggleable() || n.keyScreen() != null) { s.value = n.id(); break; } }
                        m.save(list);
                    });
                    Render2D.text(ctx, "click to change", px + 184, fy + 4, Theme.TEXT_FAINT, false);
                } else {
                    String ph = switch (s.type) { case "Item" -> "minecraft:golden_apple"; case "Command" -> "/home"; case "Chat" -> "gg"; default -> "screenshots / waypoints / fonts..."; };
                    field(ctx, mx, my, "v" + i, px + 28, fy, 170, 15, s.value, ph, false, v -> { s.value = v.trim(); m.save(list); });
                    if (s.type.equals("Item")) {
                        var it = RadialMenuModule.itemOf(s.value);
                        if (it != null) ctx.drawItem(new ItemStack(it), px + 202, fy - 1);
                        else Render2D.text(ctx, "unknown item", px + 204, fy + 4, Theme.DANGER, false);
                    }
                }
                field(ctx, mx, my, "l" + i, px + lw - 136, fy, 120, 15, s.label, "Label (optional)", false, v -> { s.label = v; m.save(list); });
            }
            ry += 44;
        }
        endScroll(ctx, ry);
        int sx = px + pw - 182;
        Render2D.roundRect(ctx, sx, top, 172, py + ph - 12 - top, 5, Theme.SURFACE_2);
        int sy = beginScroll(ctx, "rset", sx + 2, top + 2, 168, py + ph - 16 - top);
        sy = settingRows(ctx, mx, my, m, sx + 6, sy + 2, 158);
        sy = paragraph(ctx, "Items are moved with a normal inventory swap and put back afterwards - nothing is created or duplicated.", sx + 6, sy + 4, 158, Theme.TEXT_FAINT);
        endScroll(ctx, sy);
    }
}
