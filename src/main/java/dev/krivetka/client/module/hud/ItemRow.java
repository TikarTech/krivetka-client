package dev.krivetka.client.module.hud;

import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

final class ItemRow {
    private ItemRow() {}
    /** Draws an item icon with a durability or count label to its right. Returns used width. */
    static int draw(DrawContext ctx, ItemStack s, int x, int y, int textColor, boolean percent, boolean shadow) {
        ctx.drawItem(s, x, y);
        String label; int color = textColor;
        if (s.isDamageable() && s.getMaxDamage() > 0) {
            int left = s.getMaxDamage() - s.getDamage();
            float r = left / (float) s.getMaxDamage();
            label = percent ? Math.round(r * 100) + "%" : Integer.toString(left);
            color = ColorUtil.lerp(0xFFFF3B5C, 0xFF5CE1A0, r);
        } else if (s.getCount() > 1) {
            label = "x" + s.getCount();
        } else label = "";
        if (!label.isEmpty()) dev.krivetka.client.util.Render2D.text(ctx, label, x + 18, y + 4, color, shadow);
        return 18 + (label.isEmpty() ? 0 : dev.krivetka.client.util.Render2D.width(label) + 2);
    }
}
