package dev.krivetka.client.module.utility;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.sound.Sounds;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;

/** Durability Alerts: warns once (notification, sound, screen flash) when worn armour or held tools get low. */
public final class DurabilityAlertsModule extends Module implements Overlays.Overlay {
    public final NumberSetting threshold = num("threshold", "Warn below", "", 15, 2, 50, 1, "%");
    public final NumberSetting critical = num("critical", "Critical below", "Second, louder warning", 5, 1, 20, 1, "%");
    public final BoolSetting armor = bool("armor", "Armour", "", true);
    public final BoolSetting hands = bool("hands", "Held items", "", true);
    public final BoolSetting sound = bool("sound", "Sound", "", true);
    public final BoolSetting flash = bool("flash", "Screen warning", "Show a blinking warning while an item is critical", true);
    private final Map<String, Integer> warned = new HashMap<>();
    private String criticalName;

    public DurabilityAlertsModule() { super("durability_alerts", "Durability Alerts", "Warns before your armour or tools break", Category.UTILITY, false); }

    @Override public void onTick() {
        var p = MinecraftClient.getInstance().player;
        if (p == null) return;
        criticalName = null;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            boolean isArmor = slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
            boolean isHand = slot.getType() == EquipmentSlot.Type.HAND;
            if (!(isArmor && armor.on() || isHand && hands.on())) continue;
            ItemStack s = p.getEquippedStack(slot);
            String key = slot.getName();
            if (s.isEmpty() || !s.isDamageable()) { warned.remove(key); continue; }
            int pct = Math.round(100f * (s.getMaxDamage() - s.getDamage()) / s.getMaxDamage());
            int level = pct <= critical.get() ? 2 : pct <= threshold.get() ? 1 : 0;
            int prev = warned.getOrDefault(key + "|" + s.getItem(), 0);
            if (level == 2) criticalName = s.getName().getString() + " " + pct + "%";
            if (level > prev) {
                String name = s.getName().getString();
                if (level == 2) Notifications.error("Durability critical", name + ": " + pct + "% left (" + (s.getMaxDamage() - s.getDamage()) + ")");
                else Notifications.warn("Low durability", name + ": " + pct + "% left");
                if (sound.on()) Sounds.alert(level == 2 ? SoundEvents.BLOCK_ANVIL_LAND : SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), level == 2 ? 1.6f : 1.2f);
            }
            warned.keySet().removeIf(k -> k.startsWith(key + "|") && !k.equals(key + "|" + s.getItem()));
            warned.put(key + "|" + s.getItem(), level);
        }
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        if (!flash.on() || criticalName == null) return;
        int a = (int) (120 + 120 * Math.abs(Math.sin(System.currentTimeMillis() / 220.0)));
        String t = "\u26A0 " + criticalName;
        int w = Render2D.width(t) + 12;
        Render2D.roundRect(ctx, sw / 2f - w / 2f, sh / 2f + 18, w, 13, 4, ColorUtil.withAlpha(0x3A0A0A, a));
        Render2D.centeredText(ctx, t, sw / 2, sh / 2 + 21, ColorUtil.withAlpha(0xFF6B6B, Math.min(255, a + 40)), false);
    }
}
