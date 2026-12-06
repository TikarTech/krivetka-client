package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class ArmorElement extends HudElement {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private final ModeSetting layout = mode("layout", "Layout", "Arrangement", "Vertical", "Vertical", "Horizontal");
    private final BoolSetting percent = bool("percent", "Percent", "Show durability as percent", true);
    private final ItemStack[] stacks = new ItemStack[4];
    private int count;

    public ArmorElement() { super("hud_armor", "Armor", "Armor pieces and durability", true, 1.0, 0.85); }

    @Override public void update() {
        count = 0;
        var p = MinecraftClient.getInstance().player;
        if (p == null) return;
        for (EquipmentSlot slot : SLOTS) { ItemStack s = p.getEquippedStack(slot); if (!s.isEmpty()) stacks[count++] = s; }
    }

    @Override protected boolean hasContent(boolean preview) { return count > 0 || preview; }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        ItemStack[] list = stacks; int n = count;
        if (n == 0 && preview) {
            list = new ItemStack[]{new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS)};
            n = 4;
        }
        boolean vertical = layout.is("Vertical");
        int x = 3, y = 3, maxW = 0;
        for (int i = 0; i < n; i++) {
            int used = ItemRow.draw(ctx, list[i], x, y, text(), percent.on(), textShadow.on());
            if (vertical) { maxW = Math.max(maxW, used); y += 17; } else { x += used + 4; }
        }
        if (vertical) { w = maxW + 6; h = n * 17 + 5; } else { w = x + 2; h = 22; }
    }
}
