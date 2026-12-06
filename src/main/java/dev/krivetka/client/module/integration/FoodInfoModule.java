package dev.krivetka.client.module.integration;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.player.HungerManager;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Food Info - own implementation of the AppleSkin idea: saturation overlay on the hunger bar, flashing preview of
 * what the held food restores, exhaustion line and food values in tooltips. Client-side only.
 */
public final class FoodInfoModule extends Module implements Overlays.Overlay {
    public static FoodInfoModule INSTANCE;
    public final BoolSetting saturation = bool("saturation", "Saturation overlay", "Golden outline over the hunger bar shows hidden saturation", true);
    public final BoolSetting preview = bool("preview", "Food preview", "Flashing preview of hunger restored by the held food", true);
    public final BoolSetting exhaustion = bool("exhaustion", "Exhaustion bar", "Thin line under the hunger bar - when full you lose saturation/hunger", true);
    public final BoolSetting tooltip = bool("tooltip", "Tooltip values", "Hunger and saturation in food tooltips", true);
    public final ColorSetting satColor = color("sat_color", "Saturation colour", "Colour of the saturation overlay", 0xFFFFC94A);

    public FoodInfoModule() {
        super("food_info", "Food Info", "AppleSkin-style hunger, saturation and food previews (own implementation)", Category.HUD, false);
        INSTANCE = this;
        ItemTooltipCallback.EVENT.register((stack, ctx, type, lines) -> {
            if (!isEnabled() || !tooltip.on() || dev.krivetka.client.ClientControl.destructed()) return;
            FoodComponent f = stack.get(DataComponentTypes.FOOD);
            if (f == null) return;
            lines.add(Text.literal("\uD83C\uDF57 +" + f.nutrition() + "   \u2726 +" + String.format("%.1f", f.saturation())).formatted(Formatting.GOLD));
        });
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.interactionManager == null || !mc.interactionManager.hasStatusBars() || mc.options.hudHidden) return;
        if (mc.player.getVehicle() instanceof net.minecraft.entity.LivingEntity) return;
        HungerManager hm = mc.player.getHungerManager();
        int right = sw / 2 + 91, y = sh - 39;
        int food = hm.getFoodLevel();
        float sat = hm.getSaturationLevel();
        int col = satColor.argb() | 0xFF000000;
        if (saturation.on() && sat > 0) {
            for (int i = 0; i < 10; i++) {
                float v = Math.min(2f, sat - i * 2f);
                if (v <= 0) break;
                int x = right - i * 8 - 9;
                int wpx = Math.round(9 * v / 2f);
                int a = 230;
                ctx.fill(x + 9 - wpx, y, x + 9, y + 1, ColorUtil.withAlpha(col, a));
                ctx.fill(x + 9 - wpx, y + 8, x + 9, y + 9, ColorUtil.withAlpha(col, a));
                ctx.fill(x + 8, y, x + 9, y + 9, ColorUtil.withAlpha(col, a));
                if (v >= 2f) ctx.fill(x, y, x + 1, y + 9, ColorUtil.withAlpha(col, a));
            }
        }
        if (preview.on()) {
            ItemStack s = mc.player.getMainHandStack();
            FoodComponent f = s.get(DataComponentTypes.FOOD);
            if (f == null) { s = mc.player.getOffHandStack(); f = s.get(DataComponentTypes.FOOD); }
            if (f != null) {
                int after = Math.min(20, food + f.nutrition());
                int a = Math.round(70 + 90 * (0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 180.0)));
                for (int i = food / 2; i < (after + 1) / 2; i++) {
                    int x = right - i * 8 - 9;
                    boolean half = i * 2 + 1 == after && after % 2 == 1;
                    ctx.fill(x + (half ? 5 : 1), y + 1, x + 8, y + 8, ColorUtil.withAlpha(0xFFD27A, a));
                }
                float satAfter = Math.min(after, sat + f.saturation());
                if (saturation.on() && satAfter > sat) {
                    for (int i = (int) (sat / 2); i < Math.ceil(satAfter / 2); i++) {
                        int x = right - i * 8 - 9;
                        ctx.fill(x, y - 1, x + 9, y, ColorUtil.withAlpha(col, a));
                    }
                }
            }
        }
        if (exhaustion.on()) {
            float ex = 0;
            try { ex = ((dev.krivetka.client.mixin.HungerManagerAccessor) hm).krivetka$exhaustion(); } catch (Throwable ignored) { }
            int wpx = Math.round(81 * Math.min(4f, ex) / 4f);
            if (wpx > 0) ctx.fill(right - wpx, y + 10, right, y + 11, 0x90FFFFFF);
        }
    }
}
