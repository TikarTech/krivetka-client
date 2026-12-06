package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.BoolSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class HeldItemsElement extends HudElement {
    private final BoolSetting names = bool("names", "Item names", "Show item names", true);
    private final BoolSetting totals = bool("totals", "Inventory total", "Count the same item across the inventory", true);
    private ItemStack main = ItemStack.EMPTY, off = ItemStack.EMPTY;
    private int mainTotal;

    public HeldItemsElement() { super("hud_items", "Held Items", "Main hand and offhand items", false, 1.0, 0.7); }

    @Override public void update() {
        var p = MinecraftClient.getInstance().player;
        if (p == null) { main = off = ItemStack.EMPTY; return; }
        main = p.getMainHandStack(); off = p.getOffHandStack();
        mainTotal = 0;
        if (totals.on() && !main.isEmpty()) {
            var inv = p.getInventory();
            for (int i = 0; i < inv.size(); i++) { ItemStack s = inv.getStack(i); if (s.isOf(main.getItem())) mainTotal += s.getCount(); }
        }
    }

    @Override protected boolean hasContent(boolean preview) { return preview || !main.isEmpty() || !off.isEmpty(); }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        ItemStack a = main, b = off; int total = mainTotal;
        if (preview && a.isEmpty() && b.isEmpty()) { a = new ItemStack(Items.GOLDEN_APPLE, 12); b = new ItemStack(Items.TORCH, 48); total = 30; }
        int y = 3, maxW = 0;
        for (int i = 0; i < 2; i++) {
            ItemStack s = i == 0 ? a : b;
            if (s.isEmpty()) continue;
            int used = ItemRow.draw(ctx, s, 3, y, text(), false, textShadow.on());
            int x = 3 + used + 2;
            if (names.on()) { String n = s.getName().getString(); dev.krivetka.client.util.Render2D.text(ctx, n, x, y + 4, label(), textShadow.on()); x += dev.krivetka.client.util.Render2D.width(n) + 4; }
            if (i == 0 && totals.on() && total > s.getCount()) { String t = "(" + total + ")"; dev.krivetka.client.util.Render2D.text(ctx, t, x, y + 4, 0xFF9A9AAE, textShadow.on()); x += dev.krivetka.client.util.Render2D.width(t); }
            maxW = Math.max(maxW, x); y += 17;
        }
        w = maxW + 4; h = y + 2;
    }
}
