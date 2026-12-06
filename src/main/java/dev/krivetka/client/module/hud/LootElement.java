package dev.krivetka.client.module.hud;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Loot Tracker: items you actually picked up this session (from pickup packets), with rate per hour. */
public final class LootElement extends HudElement implements GameEvents.Listener {
    private final NumberSetting rows = num("rows", "Rows", "How many item types to list", 5, 1, 10, 1);
    private final ModeSetting sort = mode("sort", "Sort", "Order of the list", "Recent", "Recent", "Amount");
    private final BoolSetting rate = bool("rate", "Per hour", "Show the pickup rate per hour", true);
    public final ActionSetting resetAction = action("reset", "Reset", "Clear tracked loot", this::clear);

    private final Map<Item, int[]> counts = new LinkedHashMap<>();
    private final Map<Item, Long> lastAt = new HashMap<>();
    private final Map<Item, ItemStack> icons = new HashMap<>();
    private long since = System.currentTimeMillis();
    private int total;

    public LootElement() { super("hud_loot", "Loot Tracker", "Counts the items you pick up", false, 1.0, 0.55); }

    private void clear() { counts.clear(); lastAt.clear(); icons.clear(); total = 0; since = System.currentTimeMillis(); }

    @Override public void onPickup(ItemStack stack, int count) {
        if (stack.isEmpty() || count <= 0) return;
        counts.computeIfAbsent(stack.getItem(), k -> new int[1])[0] += count;
        lastAt.put(stack.getItem(), System.currentTimeMillis());
        icons.putIfAbsent(stack.getItem(), stack.copyWithCount(1));
        total += count;
    }

    @Override protected boolean hasContent(boolean preview) { return preview || total > 0; }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        List<Map.Entry<Item, int[]>> list = new ArrayList<>(counts.entrySet());
        Map<Item, int[]> demo = new LinkedHashMap<>();
        if (preview && list.isEmpty()) { demo.put(Items.DIAMOND, new int[]{12}); demo.put(Items.IRON_INGOT, new int[]{40}); demo.put(Items.COBBLESTONE, new int[]{256}); list = new ArrayList<>(demo.entrySet()); }
        if (sort.is("Amount")) list.sort((a, b) -> b.getValue()[0] - a.getValue()[0]);
        else list.sort((a, b) -> Long.compare(lastAt.getOrDefault(b.getKey(), 0L), lastAt.getOrDefault(a.getKey(), 0L)));
        double hours = Math.max(1 / 60.0, (System.currentTimeMillis() - since) / 3_600_000.0);
        int y = 2, maxW = 60;
        String head = "Loot  " + (preview && total == 0 ? 308 : total);
        Render2D.text(ctx, head, 3, y, label(), textShadow.on()); y += 11;
        for (int i = 0; i < Math.min(rows.i(), list.size()); i++) {
            var e = list.get(i);
            ItemStack icon = icons.getOrDefault(e.getKey(), new ItemStack(e.getKey()));
            ctx.drawItem(icon, 2, y);
            String t = "x" + e.getValue()[0] + (rate.on() ? "  " + Math.round(e.getValue()[0] / hours) + "/h" : "");
            Render2D.text(ctx, t, 21, y + 4, text(), textShadow.on());
            maxW = Math.max(maxW, 24 + Render2D.width(t));
            y += 17;
        }
        w = maxW; h = y + 1;
    }
}
