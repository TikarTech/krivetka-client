package dev.krivetka.client.gui.tools;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Item Browser (JEI / REI-like, own implementation): every registered item in a searchable grid with category chips,
 * "@mod" filter, details (id, mod, stack size, rarity, food, light, durability), how many unlocked recipes make or use
 * it, copy id, and in creative mode a one-click give into the hotbar.
 */
public final class ItemBrowserScreen extends KitScreen {
    public static String query = "";
    public static String category = "All";
    private static final String[] CATS = {"All", "Blocks", "Items", "Food", "Tools", "Light"};
    private static List<ItemStack> all;
    private ItemStack selected = ItemStack.EMPTY;
    private int recipesMake = -1, recipesUse = -1;
    public static int lastShown;

    public ItemBrowserScreen(Screen parent) { super("Item Browser", parent); prefW = 560; prefH = 330; }

    public static List<ItemStack> allItems() {
        if (all == null) {
            all = new ArrayList<>();
            for (Item it : Registries.ITEM) { if (it == net.minecraft.item.Items.AIR) continue; all.add(new ItemStack(it)); }
        }
        return all;
    }

    public static List<ItemStack> filter(String q, String cat) {
        String s = q.toLowerCase(Locale.ROOT).trim();
        String mod = null;
        if (s.startsWith("@")) { int sp = s.indexOf(' '); mod = sp < 0 ? s.substring(1) : s.substring(1, sp); s = sp < 0 ? "" : s.substring(sp + 1).trim(); }
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack st : allItems()) {
            Identifier id = Registries.ITEM.getId(st.getItem());
            if (mod != null && !id.getNamespace().startsWith(mod)) continue;
            if (!matchesCat(st, cat)) continue;
            if (!s.isEmpty() && !st.getName().getString().toLowerCase(Locale.ROOT).contains(s) && !id.getPath().contains(s)) continue;
            out.add(st);
        }
        return out;
    }

    private static boolean matchesCat(ItemStack st, String cat) {
        return switch (cat) {
            case "Blocks" -> st.getItem() instanceof BlockItem;
            case "Items" -> !(st.getItem() instanceof BlockItem);
            case "Food" -> st.get(DataComponentTypes.FOOD) != null;
            case "Tools" -> st.isDamageable();
            case "Light" -> dev.krivetka.client.module.integration.DynamicLightsModule.luminance(st) > 0;
            default -> true;
        };
    }

    public void select(ItemStack st) {
        selected = st;
        recipesMake = recipesUse = -1;
        var pl = client.player;
        if (pl == null || client.world == null) return;
        try {
            var params = net.minecraft.recipe.display.SlotDisplayContexts.createParameters(client.world);
            int make = 0, use = 0;
            for (var col : pl.getRecipeBook().getOrderedResults()) for (var e : col.getAllRecipes()) {
                try { if (e.display().result().getStacks(params).stream().anyMatch(r -> r.isOf(st.getItem()))) make++; } catch (Exception ignored) {}
                for (var ing : e.craftingRequirements().orElse(List.of())) if (ing.test(st)) { use++; break; }
            }
            recipesMake = make; recipesUse = use;
        } catch (Exception ignored) {}
    }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        int x = px + 10, y = py + 32;
        field(ctx, mx, my, "q", x, y, pw - 20, 16, query, "Search item...  (@mod to filter by mod)", true, v -> query = v);
        y += 20;
        int cx = x;
        for (String c : CATS) { int w = buttonW(c) + 4; chip(ctx, mx, my, cx, y, w, 16, c, category.equals(c), () -> category = c); cx += w + 4; }
        List<ItemStack> shown = filter(query, category);
        lastShown = shown.size();
        subtitle = shown.size() + " / " + allItems().size() + " items";
        int top = y + 22, h = py + ph - 12 - top;
        int detW = 190, gridW = pw - detW - 28;
        int cols = Math.max(1, (gridW - 6) / 20);
        int gy = beginScroll(ctx, "grid", px + 8, top, gridW, h);
        if (shown.isEmpty()) Render2D.text(ctx, "Nothing found.", px + 14, gy + 4, Theme.TEXT_FAINT, false);
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < shown.size(); i++) {
            int col = i % cols, row = i / cols;
            int ix = px + 11 + col * 20, iy = gy + row * 20;
            if (!rowVisible(iy, 20)) continue;
            ItemStack st = shown.get(i);
            boolean sel = !selected.isEmpty() && selected.getItem() == st.getItem();
            boolean hov = hover(mx, my, ix, iy, 19, 19);
            if (sel || hov) Render2D.roundRect(ctx, ix, iy, 19, 19, 3, sel ? Theme.accent() & 0x80FFFFFF : Theme.SURFACE_3);
            ctx.drawItem(st, ix + 2, iy + 2);
            if (hov) hovered = st;
            region(ix, iy, 19, 19, b -> select(st));
        }
        endScroll(ctx, gy + ((shown.size() + cols - 1) / cols) * 20 + 4);

        int dx = px + pw - detW - 10;
        Render2D.roundRect(ctx, dx, top, detW, h, 6, Theme.SURFACE_2);
        if (selected.isEmpty()) {
            paragraph(ctx, "Click an item to see its details. Type @minecraft or another mod id to show only that mod.", dx + 10, top + 10, detW - 20, Theme.TEXT_DIM);
        } else {
            ItemStack st = selected;
            Identifier id = Registries.ITEM.getId(st.getItem());
            ctx.drawItem(st, dx + 10, top + 10);
            Render2D.boldText(ctx, Render2D.ellipsis(st.getName().getString(), detW - 40), dx + 32, top + 10, Theme.TEXT);
            Render2D.text(ctx, Render2D.ellipsis(id.toString(), detW - 40), dx + 32, top + 21, Theme.TEXT_DIM, false);
            int ly = top + 40;
            ly = line(ctx, dx, ly, "Mod", modName(id.getNamespace()));
            ly = line(ctx, dx, ly, "Max stack", String.valueOf(st.getMaxCount()));
            ly = line(ctx, dx, ly, "Rarity", st.getRarity().name().charAt(0) + st.getRarity().name().substring(1).toLowerCase(Locale.ROOT));
            if (st.isDamageable()) ly = line(ctx, dx, ly, "Durability", String.valueOf(st.getMaxDamage()));
            FoodComponent f = st.get(DataComponentTypes.FOOD);
            if (f != null) ly = line(ctx, dx, ly, "Food values", "+" + f.nutrition() + " / " + String.format(Locale.ROOT, "%.1f", f.saturation()));
            int lum = dev.krivetka.client.module.integration.DynamicLightsModule.luminance(st);
            if (lum > 0) ly = line(ctx, dx, ly, "Light level", String.valueOf(lum));
            if (recipesMake >= 0) { ly = line(ctx, dx, ly, "Recipes", String.valueOf(recipesMake)); ly = line(ctx, dx, ly, "Used in", String.valueOf(recipesUse)); }
            else ly = line(ctx, dx, ly, "Recipes", "join a world");
            int by = top + h - 22;
            button(ctx, mx, my, dx + 8, by, 80, 16, "Copy id", 3, () -> client.keyboard.setClipboard(id.toString()));
            boolean creative = client.player != null && client.player.getAbilities().creativeMode && client.interactionManager != null;
            if (creative) button(ctx, mx, my, dx + 94, by, detW - 102, 16, "Give stack", 0, () -> give(st));
            else Render2D.text(ctx, "Give: creative only", dx + 96, by + 4, Theme.TEXT_FAINT, false);
        }
        if (!hovered.isEmpty()) ctx.drawItemTooltip(textRenderer, hovered, mx, my);
    }

    private int line(DrawContext ctx, int dx, int y, String k, String v) {
        Render2D.text(ctx, k, dx + 10, y, Theme.TEXT_DIM, false);
        Render2D.text(ctx, v, dx + 186 - 6 - Render2D.width(v), y, Theme.TEXT, false);
        return y + 13;
    }

    private static String modName(String ns) {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(ns).map(c -> c.getMetadata().getName()).orElse(ns);
    }

    /** Creative only: put a full stack into the selected (or first empty) hotbar slot. */
    public boolean give(ItemStack st) {
        var pl = client.player;
        if (pl == null || client.interactionManager == null || !pl.getAbilities().creativeMode) return false;
        var inv = pl.getInventory();
        int slot = inv.getSelectedSlot();
        for (int i = 0; i < 9; i++) if (inv.getStack(i).isEmpty()) { slot = i; break; }
        ItemStack give = st.copyWithCount(st.getMaxCount());
        inv.setStack(slot, give);
        client.interactionManager.clickCreativeStack(give, 36 + slot);
        pl.playerScreenHandler.sendContentUpdates();
        return true;
    }
}
