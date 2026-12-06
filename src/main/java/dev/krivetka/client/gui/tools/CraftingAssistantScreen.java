package dev.krivetka.client.gui.tools;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.RecipeDisplayEntry;
import net.minecraft.recipe.display.SlotDisplayContexts;
import net.minecraft.util.context.ContextParameterMap;

/** Crafting Assistant: searches recipes unlocked in the player's recipe book and shows what is missing. */
public final class CraftingAssistantScreen extends KitScreen {
    private static String query = "";
    private static boolean onlyCraftable;
    private static int mult = 1;
    private static final int[] MULTS = {1, 4, 16, 64};

    private record Need(Ingredient ing, ItemStack icon, int count) {}
    private record Entry(RecipeDisplayEntry e, ItemStack result, String name, ItemStack station, List<Need> needs) {}

    private List<Entry> all;
    private Entry selected;
    private Map<Item, Integer> inv = new HashMap<>();
    private long invAt;

    public CraftingAssistantScreen(Screen parent) { super("Crafting Assistant", parent); prefW = 540; prefH = 320; }

    private void build() {
        all = new ArrayList<>();
        var pl = client.player;
        if (pl == null || client.world == null) return;
        ContextParameterMap params = SlotDisplayContexts.createParameters(client.world);
        java.util.Set<Object> seen = new java.util.HashSet<>();
        for (var col : pl.getRecipeBook().getOrderedResults()) {
            for (RecipeDisplayEntry e : col.getAllRecipes()) {
                if (!seen.add(e.id())) continue;
                ItemStack res;
                try { res = e.display().result().getFirst(params); } catch (Exception ex) { continue; }
                if (res == null || res.isEmpty()) continue;
                ItemStack station = ItemStack.EMPTY;
                try { station = e.display().craftingStation().getFirst(params); } catch (Exception ignored) {}
                LinkedHashMap<Ingredient, Integer> grouped = new LinkedHashMap<>();
                for (Ingredient i : e.craftingRequirements().orElse(List.of())) if (!i.isEmpty()) grouped.merge(i, 1, Integer::sum);
                List<Need> needs = new ArrayList<>();
                for (var g : grouped.entrySet()) {
                    ItemStack icon = g.getKey().getMatchingItems().findFirst().map(r -> new ItemStack(r.value())).orElse(ItemStack.EMPTY);
                    needs.add(new Need(g.getKey(), icon, g.getValue()));
                }
                all.add(new Entry(e, res, res.getName().getString(), station, needs));
            }
        }
        all.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
    }

    private void scanInventory() {
        if (System.currentTimeMillis() - invAt < 500) return;
        invAt = System.currentTimeMillis();
        inv = new HashMap<>();
        maxCache.clear();
        var pl = client.player;
        if (pl == null) return;
        var pi = pl.getInventory();
        for (int i = 0; i < 36; i++) { ItemStack s = pi.getStack(i); if (!s.isEmpty()) inv.merge(s.getItem(), s.getCount(), Integer::sum); }
    }

    /** Returns have-counts per need using greedy allocation so one stack is not counted twice. */
    private int[] have(Entry en, int times) {
        Map<Item, Integer> pool = new HashMap<>(inv);
        int[] out = new int[en.needs.size()];
        for (int k = 0; k < en.needs.size(); k++) {
            Need n = en.needs.get(k);
            int want = n.count * times, got = 0;
            for (var it : pool.entrySet()) {
                if (got >= want) break;
                if (it.getValue() <= 0 || !n.ing.test(new ItemStack(it.getKey()))) continue;
                int take = Math.min(want - got, it.getValue());
                it.setValue(it.getValue() - take); got += take;
            }
            out[k] = got;
        }
        return out;
    }

    private final Map<Entry, Integer> maxCache = new java.util.IdentityHashMap<>();
    private int maxCrafts(Entry en) { return maxCache.computeIfAbsent(en, this::computeMax); }
    private int computeMax(Entry en) {
        if (en.needs.isEmpty()) return 0;
        int lo = 0, hi = 2304;
        if (!ok(en, 1)) return 0;
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            int[] h = have(en, mid);
            boolean ok = true;
            for (int k = 0; k < h.length; k++) if (h[k] < en.needs.get(k).count * mid) { ok = false; break; }
            if (ok) lo = mid; else hi = mid - 1;
        }
        return lo;
    }

    private boolean ok(Entry en, int t) {
        int[] h = have(en, t);
        for (int k = 0; k < h.length; k++) if (h[k] < en.needs.get(k).count * t) return false;
        return true;
    }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        if (all == null) build();
        scanInventory();
        int x = px + 10, y = py + 32;
        subtitle = all.size() + " recipes unlocked in your recipe book";
        field(ctx, mx, my, "q", x, y, pw - 92, 16, query, "Search item...", true, v -> query = v);
        button(ctx, mx, my, px + pw - 70, y, 60, 16, "Refresh", 0, () -> { all = null; invAt = 0; });
        y += 20;
        chip(ctx, mx, my, x, y, 96, 16, "Craftable now", onlyCraftable, () -> onlyCraftable = !onlyCraftable);
        int cx = x + 102;
        for (int m : MULTS) { chip(ctx, mx, my, cx, y, 34, 16, "x" + m, mult == m, () -> mult = m); cx += 38; }
        if (all == null) return;

        String q = query.toLowerCase(Locale.ROOT).trim();
        int listW = Math.min(220, (pw - 28) / 2), top = y + 24, h = py + ph - 12 - top;
        List<Entry> shown = new ArrayList<>();
        for (Entry en : all) {
            if (!q.isEmpty() && !en.name.toLowerCase(Locale.ROOT).contains(q)) continue;
            if (onlyCraftable && maxCrafts(en) <= 0) continue;
            shown.add(en);
            if (shown.size() >= 400) break;
        }
        int ry = beginScroll(ctx, "rec", px + 8, top, listW, h);
        if (shown.isEmpty()) { Render2D.text(ctx, all.isEmpty() ? "No recipes in the recipe book yet." : "Nothing found.", px + 14, ry + 4, Theme.TEXT_FAINT, false); ry += 18; }
        for (Entry en : shown) {
            int rh = 20;
            if (rowVisible(ry, rh)) {
                boolean sel = en == selected, hov = hover(mx, my, px + 10, ry, listW - 6, rh - 2);
                Render2D.roundRect(ctx, px + 10, ry, listW - 6, rh - 2, 4, sel ? Theme.SURFACE_3 : hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
                if (sel) Render2D.roundRect(ctx, px + 10, ry + 3, 2, rh - 8, 1, Theme.accent());
                ctx.drawItem(en.result, px + 13, ry + 1);
                int can = maxCrafts(en);
                Render2D.text(ctx, Render2D.ellipsis(en.name, listW - 70), px + 33, ry + 5, Theme.TEXT, false);
                String c = can > 0 ? "\u2714 " + can : "\u2716";
                Render2D.text(ctx, c, px + listW - 6 - Render2D.width(c), ry + 5, can > 0 ? Theme.SUCCESS : Theme.TEXT_FAINT, false);
                region(px + 10, ry, listW - 6, rh - 2, b -> selected = en);
            }
            ry += rh;
        }
        endScroll(ctx, ry);

        int dx = px + listW + 18, dw = pw - listW - 28;
        Render2D.roundRect(ctx, dx, top, dw, h, 6, Theme.SURFACE_2);
        if (selected == null) { paragraph(ctx, "Select a recipe on the left to see the ingredients you have and what is still missing. Only recipes unlocked in your recipe book are listed.", dx + 10, top + 10, dw - 20, Theme.TEXT_DIM); return; }
        Entry en = selected;
        ctx.drawItem(en.result, dx + 10, top + 10);
        Render2D.boldText(ctx, Render2D.ellipsis(en.name, dw - 40), dx + 32, top + 10, Theme.TEXT);
        int outCount = en.result.getCount() * mult;
        String st = en.station.isEmpty() ? "" : "  \u2022  " + en.station.getName().getString();
        Render2D.text(ctx, "Makes " + outCount + " (x" + mult + " crafts)" + st, dx + 32, top + 21, Theme.TEXT_DIM, false);
        int[] hv = have(en, mult);
        int iy = top + 40;
        int missingTotal = 0;
        for (int k = 0; k < en.needs.size(); k++) {
            Need n = en.needs.get(k);
            int need = n.count * mult, got = hv[k];
            boolean ok = got >= need;
            if (!ok) missingTotal += need - got;
            Render2D.roundRect(ctx, dx + 8, iy, dw - 16, 20, 4, Theme.SURFACE_3);
            if (!n.icon.isEmpty()) ctx.drawItem(n.icon, dx + 11, iy + 2);
            String nm = n.icon.isEmpty() ? "Any" : n.icon.getName().getString();
            long variants = n.ing.getMatchingItems().count();
            if (variants > 1) nm += " (or " + (variants - 1) + " similar)";
            Render2D.text(ctx, Render2D.ellipsis(nm, dw - 110), dx + 31, iy + 6, Theme.TEXT, false);
            String c = Math.min(got, need) + " / " + need;
            Render2D.text(ctx, c, dx + dw - 14 - Render2D.width(c), iy + 6, ok ? Theme.SUCCESS : Theme.DANGER, false);
            iy += 22;
            if (iy > top + h - 40) break;
        }
        int can = maxCrafts(en);
        String sum = missingTotal == 0 ? "You have everything for x" + mult + ". Max now: " + can : "Missing " + missingTotal + " items for x" + mult + ". Max now: " + can;
        Render2D.text(ctx, sum, dx + 10, top + h - 16, missingTotal == 0 ? Theme.SUCCESS : Theme.WARNING, false);
    }
}
