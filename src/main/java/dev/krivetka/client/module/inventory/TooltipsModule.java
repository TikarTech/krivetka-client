package dev.krivetka.client.module.inventory;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.BoolSetting;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Advanced Tooltips: durability numbers, food values, inventory totals, repair cost, item id and more. */
public final class TooltipsModule extends Module {
    public final BoolSetting durability = bool("durability", "Durability", "Remaining / maximum durability", true);
    public final BoolSetting food = bool("food", "Food values", "Hunger and saturation restored", true);
    public final BoolSetting total = bool("total", "Inventory total", "How many of this item you carry", true);
    public final BoolSetting repair = bool("repair", "Repair cost", "Anvil work penalty", true);
    public final BoolSetting stack = bool("stack", "Max stack", "", false);
    public final BoolSetting id = bool("id", "Item id", "Registry id (e.g. minecraft:diamond)", false);
    public final BoolSetting components = bool("components", "Component count", "Number of data components (with Shift)", false);

    public TooltipsModule() {
        super("tooltips", "Advanced Tooltips", "Extra information in item tooltips", Category.UTILITY, false);
        ItemTooltipCallback.EVENT.register((st, ctx, type, lines) -> { if (isEnabled()) append(st, lines); });
    }

    private void append(ItemStack st, List<Text> lines) {
        var mc = MinecraftClient.getInstance();
        if (durability.on() && st.isDamageable()) {
            int left = st.getMaxDamage() - st.getDamage();
            float f = left / (float) st.getMaxDamage();
            Formatting c = f > 0.5f ? Formatting.GREEN : f > 0.2f ? Formatting.YELLOW : Formatting.RED;
            lines.add(Text.literal("Durability: ").formatted(Formatting.GRAY).append(Text.literal(left + " / " + st.getMaxDamage() + String.format(Locale.ROOT, " (%.0f%%)", f * 100)).formatted(c)));
        }
        var fc = st.get(DataComponentTypes.FOOD);
        if (food.on() && fc != null)
            lines.add(Text.literal("Food: ").formatted(Formatting.GRAY).append(Text.literal(fc.nutrition() + " \u2022 Saturation " + String.format(Locale.ROOT, "%.1f", fc.saturation())).formatted(Formatting.GOLD)));
        if (repair.on()) {
            Integer rc = st.get(DataComponentTypes.REPAIR_COST);
            if (rc != null && rc > 0) lines.add(Text.literal("Repair cost: " + rc).formatted(Formatting.DARK_GRAY));
        }
        if (total.on() && mc.player != null && !st.isEmpty()) {
            int n = 0;
            var inv = mc.player.getInventory();
            for (int i = 0; i < inv.size(); i++) { ItemStack s = inv.getStack(i); if (s.isOf(st.getItem())) n += s.getCount(); }
            if (n > st.getCount()) lines.add(Text.literal("In inventory: " + n).formatted(Formatting.DARK_AQUA));
        }
        if (stack.on() && st.getMaxCount() > 1) lines.add(Text.literal("Max stack: " + st.getMaxCount()).formatted(Formatting.DARK_GRAY));
        if (id.on()) lines.add(Text.literal(Registries.ITEM.getId(st.getItem()).toString()).formatted(Formatting.DARK_GRAY));
        if (components.on() && dev.krivetka.client.util.InputStats.shift()) lines.add(Text.literal("Components: " + st.getComponents().size()).formatted(Formatting.DARK_GRAY));
    }
}
