package dev.krivetka.client.module.inventory;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/** Item Overlay Editor: durability bar style, durability numbers, stack count look and cooldown overlay colour. */
public final class ItemOverlayModule extends Module {
    public static ItemOverlayModule INSTANCE;
    public final ModeSetting bar = mode("bar", "Durability bar", "", "Rounded", "Vanilla", "Rounded", "Thin", "Percent", "Number", "Hidden");
    public final ModeSetting barColor = mode("bar_color", "Bar colour", "", "Health", "Health", "Theme", "Custom").visibleWhen(() -> !bar.is("Vanilla") && !bar.is("Hidden"));
    public final ColorSetting customBar = color("custom_bar", "Custom bar colour", "", 0xFF5CE1FF).visibleWhen(() -> barColor.is("Custom"));
    public final BoolSetting alwaysBar = bool("always_bar", "Show at full durability", "Also show the bar on undamaged items", false);
    public final ColorSetting countColor = color("count_color", "Count colour", "Stack size colour", 0xFFFFFFFF);
    public final BoolSetting countShadow = bool("count_shadow", "Count shadow", "", true);
    public final NumberSetting countScale = num("count_scale", "Count size", "", 1, 0.5, 1.2, 0.05, "x");
    public final BoolSetting showOne = bool("show_one", "Show count of 1", "Also show \"1\" on single stackable items", false);
    public final ColorSetting cooldownColor = color("cooldown_color", "Cooldown overlay", "Colour of the cooldown shade", 0x80FFFFFF);

    public ItemOverlayModule() { super("item_overlay", "Item Overlay Editor", "Durability bars, numbers, stack counts and cooldown overlay", Category.INTERFACE, false); INSTANCE = this; }
    static boolean on() { return INSTANCE != null && INSTANCE.isEnabled(); }

    private int colorFor(ItemStack s, float frac) {
        return switch (barColor.get()) {
            case "Theme" -> Theme.accent();
            case "Custom" -> customBar.argb() | 0xFF000000;
            default -> ColorUtil.lerp(0xFFFF3B30, 0xFF5CE17A, frac);
        };
    }

    public static boolean drawBar(DrawContext ctx, ItemStack s, int x, int y) {
        ItemOverlayModule m = INSTANCE;
        if (!on() || m.bar.is("Vanilla")) return false;
        if (m.bar.is("Hidden")) return true;
        if (!s.isDamageable() || !s.isItemBarVisible() && !m.alwaysBar.on()) return true;
        float frac = (s.getMaxDamage() - s.getDamage()) / (float) s.getMaxDamage();
        int col = m.colorFor(s, frac);
        var tr = MinecraftClient.getInstance().textRenderer;
        switch (m.bar.get()) {
            case "Percent", "Number" -> {
                String t = m.bar.is("Percent") ? Math.round(frac * 100) + "%" : String.valueOf(s.getMaxDamage() - s.getDamage());
                var mx = ctx.getMatrices();
                mx.pushMatrix();
                mx.translate(x + 1, y + 1);
                mx.scale(0.5f, 0.5f);
                ctx.drawText(tr, t, 0, 0, col, true);
                mx.popMatrix();
            }
            case "Thin" -> {
                ctx.fill(x + 2, y + 14, x + 15, y + 15, 0xFF000000);
                ctx.fill(x + 2, y + 14, x + 2 + Math.round(13 * frac), y + 15, col);
            }
            default -> {
                dev.krivetka.client.util.Render2D.roundRect(ctx, x + 2f, y + 13f, 13f, 2f, 1f, 0xC0000000);
                dev.krivetka.client.util.Render2D.roundRect(ctx, x + 2f, y + 13f, Math.max(1f, 13f * frac), 2f, 1f, col);
            }
        }
        return true;
    }

    public static boolean drawCount(DrawContext ctx, TextRenderer tr, ItemStack s, int x, int y, String override) {
        ItemOverlayModule m = INSTANCE;
        if (!on()) return false;
        if (s.getCount() == 1 && override == null && !(m.showOne.on() && s.getMaxCount() > 1)) return true;
        String t = override == null ? String.valueOf(s.getCount()) : override;
        float sc = m.countScale.f();
        var mx = ctx.getMatrices();
        mx.pushMatrix();
        mx.translate(x + 17 - tr.getWidth(t) * sc, y + 17 - 8 * sc);
        mx.scale(sc, sc);
        ctx.drawText(tr, t, 0, 0, m.countColor.argb() | 0xFF000000, m.countShadow.on());
        mx.popMatrix();
        return true;
    }

    public static boolean drawCooldown(DrawContext ctx, ItemStack s, int x, int y) {
        ItemOverlayModule m = INSTANCE;
        if (!on()) return false;
        var p = MinecraftClient.getInstance().player;
        if (p == null) return true;
        float f = p.getItemCooldownManager().getCooldownProgress(s, MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true));
        if (f > 0) {
            int top = y + net.minecraft.util.math.MathHelper.floor(16.0F * (1.0F - f));
            ctx.fill(x, top, x + 16, top + net.minecraft.util.math.MathHelper.ceil(16.0F * f), m.cooldownColor.argb());
        }
        return true;
    }
}
