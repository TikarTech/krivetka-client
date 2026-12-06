package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;

/** Enemy Armor Status: armour and held items of the player you look at or last hit, with durability. */
public final class EnemyArmorElement extends HudElement {
    private final BoolSetting hands = bool("hands", "Held items", "Show main and off hand", true);
    private final ModeSetting layout = mode("layout", "Layout", "Arrangement", "Horizontal", "Horizontal", "Vertical");
    private final BoolSetting percent = bool("percent", "Percent", "Durability as percent", true);
    private final BoolSetting name = bool("name", "Name", "Show the player's name", true);
    private final NumberSetting memory = num("memory", "Keep shown", "How long the last target stays after looking away", 4, 0, 15, 1, " s");
    private LivingEntity target;
    private long seen;

    public EnemyArmorElement() { super("hud_enemy_armor", "Enemy Armor", "Armor and durability of your opponent", false, 0.5, 0.72); }

    @Override public void update() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) { target = null; return; }
        if (mc.crosshairTarget instanceof EntityHitResult eh && eh.getEntity() instanceof PlayerEntity p) { target = p; seen = System.currentTimeMillis(); }
        else if (target != null && (!target.isAlive() || target.isRemoved() || System.currentTimeMillis() - seen > memory.get() * 1000)) target = null;
    }

    @Override protected boolean hasContent(boolean preview) { return preview || target != null; }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        ItemStack[] items = new ItemStack[6];
        String nm;
        if (target == null) {
            items = new ItemStack[]{new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.NETHERITE_SWORD), new ItemStack(Items.TOTEM_OF_UNDYING)};
            items[1].setDamage(300); nm = "Opponent";
        } else {
            EquipmentSlot[] sl = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
            for (int i = 0; i < 6; i++) items[i] = target.getEquippedStack(sl[i]);
            nm = target.getName().getString();
        }
        boolean vert = layout.is("Vertical");
        int x = 2, y = 2, maxW = 0;
        if (name.on()) { Render2D.text(ctx, nm, 2, 2, label(), textShadow.on()); y += 11; maxW = Render2D.width(nm) + 4; }
        int count = hands.on() ? 6 : 4;
        int rowX = x;
        for (int i = 0; i < count; i++) {
            ItemStack s = items[i];
            if (s == null || s.isEmpty()) continue;
            int used = ItemRow.draw(ctx, s, rowX, y, text(), percent.on(), textShadow.on());
            if (vert) { y += 18; maxW = Math.max(maxW, used + 2); }
            else rowX += used + 2;
        }
        w = Math.max(maxW, vert ? maxW : rowX);
        h = vert ? y : y + 18;
        w = Math.max(w, 30);
    }
}
