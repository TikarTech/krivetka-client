package dev.krivetka.client.module.player;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.item.Item;
import net.minecraft.screen.slot.SlotActionType;

/**
 * Automatic item swapping by conditions:
 *  - keeps a Totem of Undying in the off-hand (always or below a health threshold), optionally restoring the old item;
 *  - replaces an almost broken tool/weapon in the main hand with a fresh one of the same kind.
 * Uses normal inventory clicks (the same packets as doing it by hand).
 */
public final class AutoSwapModule extends Module {
    public static AutoSwapModule INSTANCE;
    public final BoolSetting allowServers = bool("allow_servers", "Allow on servers", "Off = singleplayer only. Automation may be against the rules of some servers", false);
    public final BoolSetting totem = bool("totem", "Off-hand totem", "Put a totem into the off-hand", true);
    public final ModeSetting totemMode = mode("totem_mode", "Totem condition", "When to move a totem to the off-hand", "Always", "Always", "Low health").visibleWhen(() -> totem.on());
    public final NumberSetting totemHealth = num("totem_health", "Health threshold", "Health (hearts x2) at or below which the totem is equipped", 10, 1, 20, 1, " hp").visibleWhen(() -> totem.on() && totemMode.is("Low health"));
    public final BoolSetting restore = bool("restore", "Restore off-hand item", "Put the previous off-hand item back when health is restored", true).visibleWhen(() -> totem.on() && totemMode.is("Low health"));
    public final BoolSetting durability = bool("durability", "Replace worn tools", "Swap an almost broken item in the main hand for a fresh one of the same type", true);
    public final NumberSetting durabilityPct = num("durability_pct", "Durability threshold", "Swap when remaining durability is at or below this", 5, 1, 50, 1, "%").visibleWhen(() -> durability.on());
    public final BoolSetting fromInventory = bool("from_inventory", "Search whole inventory", "Also take replacements from the main inventory (not only the hotbar)", true).visibleWhen(() -> durability.on());
    public final NumberSetting delay = num("delay", "Delay", "Minimum ticks between swaps", 4, 1, 20, 1, " t");

    private int cooldown;
    private int restoreSlot = -1;
    /** Swaps performed (tests). */
    public int actions;

    public AutoSwapModule() {
        super("auto_swap", "AutoSwap", "Automatically swaps items by conditions: off-hand totem, worn-out tools", Category.PLAYER, false);
        INSTANCE = this;
    }

    public boolean allowedHere() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.isInSingleplayer() || allowServers.on();
    }

    @Override protected void onDisable() { restoreSlot = -1; }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.interactionManager == null || !allowedHere() || p.isSpectator() || !p.isAlive()) return;
        if (mc.currentScreen != null && !(mc.currentScreen instanceof InventoryScreen)) return;
        if (!p.currentScreenHandler.getCursorStack().isEmpty() || p.currentScreenHandler != p.playerScreenHandler) return;
        if (cooldown > 0) { cooldown--; return; }
        if (totem.on() && totemStep(mc, p)) { cooldown = delay.i(); return; }
        if (durability.on() && durabilityStep(mc, p)) cooldown = delay.i();
    }

    private static int handlerSlot(int invIndex) { return invIndex < 9 ? 36 + invIndex : invIndex; }

    private void swap(MinecraftClient mc, ClientPlayerEntity p, int invIndex, int button) {
        mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, handlerSlot(invIndex), button, SlotActionType.SWAP, p);
        actions++;
    }

    private boolean totemStep(MinecraftClient mc, ClientPlayerEntity p) {
        PlayerInventory inv = p.getInventory();
        boolean low = p.getHealth() + p.getAbsorptionAmount() <= totemHealth.f();
        boolean need = totemMode.is("Always") || low;
        ItemStack off = p.getOffHandStack();
        if (need && !off.isOf(Items.TOTEM_OF_UNDYING)) {
            int idx = -1;
            for (int i = 9; i < 36 && idx < 0; i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) idx = i;
            for (int i = 0; i < 9 && idx < 0; i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) idx = i;
            if (idx < 0) return false;
            swap(mc, p, idx, 40);
            restoreSlot = totemMode.is("Low health") && restore.on() && !off.isEmpty() ? idx : -1;
            return true;
        }
        if (!need && restoreSlot >= 0) {
            int s = restoreSlot;
            restoreSlot = -1;
            if (off.isOf(Items.TOTEM_OF_UNDYING) && !inv.getStack(s).isEmpty() && !inv.getStack(s).isOf(Items.TOTEM_OF_UNDYING)) {
                swap(mc, p, s, 40);
                return true;
            }
        }
        return false;
    }

    private static final java.util.List<TagKey<Item>> KINDS = java.util.List.of(ItemTags.SWORDS, ItemTags.AXES, ItemTags.PICKAXES, ItemTags.SHOVELS, ItemTags.HOES);

    private static boolean sameKind(ItemStack a, ItemStack b) {
        if (a.isOf(b.getItem())) return true;
        for (TagKey<Item> t : KINDS) if (a.isIn(t) && b.isIn(t)) return true;
        return false;
    }

    private boolean worn(ItemStack s) {
        if (!s.isDamageable() || s.getMaxDamage() <= 0) return false;
        int left = s.getMaxDamage() - s.getDamage();
        return left * 100.0 / s.getMaxDamage() <= durabilityPct.get();
    }

    private boolean durabilityStep(MinecraftClient mc, ClientPlayerEntity p) {
        PlayerInventory inv = p.getInventory();
        int sel = inv.getSelectedSlot();
        ItemStack cur = inv.getStack(sel);
        if (cur.isEmpty() || !worn(cur)) return false;
        int best = -1, bestLeft = -1;
        int max = fromInventory.on() ? 36 : 9;
        for (int i = 0; i < max; i++) {
            if (i == sel) continue;
            ItemStack s = inv.getStack(i);
            if (s.isEmpty() || !sameKind(cur, s) || worn(s)) continue;
            int left = s.isDamageable() ? s.getMaxDamage() - s.getDamage() : Integer.MAX_VALUE / 2;
            // prefer the exact same item, then the most durable
            int score = left + (s.isOf(cur.getItem()) ? 1_000_000 : 0);
            if (score > bestLeft) { bestLeft = score; best = i; }
        }
        if (best < 0) return false;
        if (best < 9) { inv.setSelectedSlot(best); actions++; }
        else swap(mc, p, best, sel);
        return true;
    }
}
