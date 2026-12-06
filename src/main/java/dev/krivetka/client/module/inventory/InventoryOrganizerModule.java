package dev.krivetka.client.module.inventory;

import dev.krivetka.client.gui.widget.KButton;
import dev.krivetka.client.mixin.HandledScreenAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.ingame.ShulkerBoxScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/**
 * Inventory Organizer: sorts the inventory / containers and quick-stacks into chests.
 * Uses normal slot clicks (the same packets as moving items by hand), one small step per tick,
 * so the server stays authoritative and nothing can be duplicated.
 */
public final class InventoryOrganizerModule extends Module {
    public static InventoryOrganizerModule INSTANCE;
    public final ModeSetting order = mode("order", "Sort by", "", "Category", "Category", "Name", "Count");
    public final NumberSetting speed = num("speed", "Speed", "Moves per tick (lower = safer on strict servers)", 2, 1, 8, 1);
    public final BoolSetting hotbar = bool("hotbar", "Include hotbar", "Also sort the hotbar when sorting the inventory", false);
    public final BoolSetting buttons = bool("buttons", "Buttons", "Show Sort / Stack buttons next to inventories", true);

    private ScreenHandler handler;
    private List<Slot> region;
    private int ops;
    private String job;

    public InventoryOrganizerModule() {
        super("inventory_organizer", "Inventory Organizer", "Sort inventories and quick-stack items into containers", Category.UTILITY, true);
        INSTANCE = this;
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!isEnabled() || !buttons.on() || !(screen instanceof HandledScreen<?> hs)) return;
            boolean inv = screen instanceof InventoryScreen;
            boolean cont = screen instanceof GenericContainerScreen || screen instanceof ShulkerBoxScreen;
            if (!inv && !cont) return;
            var a = (HandledScreenAccessor) hs;
            int x = a.krivetka$x() + a.krivetka$bgW() + 3, y = a.krivetka$y();
            if (inv) {
                Screens.getButtons(screen).add(new KButton(a.krivetka$x() + a.krivetka$bgW() - 44, Math.max(0, y - 16), 44, 14, "Sort", KButton.Style.SECONDARY, () -> start(hs, false)).hint("Sort your inventory"));
            } else {
                Screens.getButtons(screen).add(new KButton(x, y, 44, 14, "Sort", KButton.Style.SECONDARY, () -> start(hs, true)).hint("Sort this container"));
                Screens.getButtons(screen).add(new KButton(x, y + 16, 44, 14, "Sort inv", KButton.Style.SECONDARY, () -> start(hs, false)).hint("Sort your inventory"));
                Screens.getButtons(screen).add(new KButton(x, y + 32, 44, 14, "Stack \u2191", KButton.Style.SECONDARY, () -> quickStack(hs)).hint("Move items that the container already has"));
            }
        });
    }

    public boolean busy() { return job != null; }

    private List<Slot> slots(HandledScreen<?> hs, boolean container) {
        ScreenHandler h = hs.getScreenHandler();
        List<Slot> out = new ArrayList<>();
        var mc = MinecraftClient.getInstance();
        for (Slot s : h.slots) {
            boolean playerInv = s.inventory == mc.player.getInventory();
            if (container) { if (!playerInv) out.add(s); }
            else if (playerInv) {
                int idx = s.getIndex();
                if (idx >= 9 && idx < 36 || hotbar.on() && idx >= 0 && idx < 9) out.add(s);
            }
        }
        return out;
    }

    public void start(HandledScreen<?> hs, boolean container) {
        if (job != null) return;
        handler = hs.getScreenHandler();
        region = slots(hs, container);
        if (region.size() < 2) return;
        ops = 0;
        job = "sort";
    }

    public void quickStack(HandledScreen<?> hs) {
        var mc = MinecraftClient.getInstance();
        ScreenHandler h = hs.getScreenHandler();
        List<ItemStack> inside = new ArrayList<>();
        for (Slot s : slots(hs, true)) if (s.hasStack()) inside.add(s.getStack());
        int moved = 0;
        for (Slot s : slots(hs, false)) {
            if (!s.hasStack()) continue;
            ItemStack st = s.getStack();
            boolean match = inside.stream().anyMatch(i -> ItemStack.areItemsAndComponentsEqual(i, st));
            if (match) { mc.interactionManager.clickSlot(h.syncId, s.id, 0, SlotActionType.QUICK_MOVE, mc.player); moved++; }
        }
        Notifications.info("Inventory Organizer", moved == 0 ? "Nothing to stack" : "Moved " + moved + " stacks");
    }

    private Comparator<ItemStack> comparator() {
        Comparator<ItemStack> c = switch (order.get()) {
            case "Name" -> Comparator.comparing(s -> s.getName().getString());
            case "Count" -> Comparator.comparingInt(ItemStack::getCount).reversed();
            default -> Comparator.comparingInt(s -> Registries.ITEM.getRawId(s.getItem()));
        };
        return c.thenComparing(s -> Registries.ITEM.getId(s.getItem()).toString()).thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed());
    }

    private void click(Slot s) {
        var mc = MinecraftClient.getInstance();
        mc.interactionManager.clickSlot(handler.syncId, s.id, 0, SlotActionType.PICKUP, mc.player);
        ops++;
    }

    private static boolean same(ItemStack a, ItemStack b) { return a.isEmpty() && b.isEmpty() || ItemStack.areItemsAndComponentsEqual(a, b) && a.getCount() == b.getCount(); }

    /** One step of the sort; returns false when finished. */
    private boolean step() {
        var mc = MinecraftClient.getInstance();
        ItemStack cursor = handler.getCursorStack();
        if (!cursor.isEmpty()) {
            for (Slot s : region) if (!s.hasStack()) { click(s); return true; }
            Notifications.warn("Inventory Organizer", "No free slot for the item on the cursor");
            return false;
        }
        // 1) merge partial stacks
        for (int i = 0; i < region.size(); i++) {
            ItemStack a = region.get(i).getStack();
            if (a.isEmpty() || a.getCount() >= a.getMaxCount()) continue;
            for (int j = i + 1; j < region.size(); j++) {
                ItemStack b = region.get(j).getStack();
                if (!b.isEmpty() && ItemStack.areItemsAndComponentsEqual(a, b)) {
                    click(region.get(j)); click(region.get(i));
                    if (!handler.getCursorStack().isEmpty()) click(region.get(j));
                    return true;
                }
            }
        }
        // 2) order
        List<ItemStack> want = new ArrayList<>();
        for (Slot s : region) if (s.hasStack()) want.add(s.getStack().copy());
        want.sort(comparator());
        for (int k = 0; k < region.size(); k++) {
            ItemStack target = k < want.size() ? want.get(k) : ItemStack.EMPTY;
            if (same(region.get(k).getStack(), target)) continue;
            if (target.isEmpty()) return false;
            for (int j = k + 1; j < region.size(); j++) {
                if (!same(region.get(j).getStack(), target)) continue;
                boolean kEmpty = !region.get(k).hasStack();
                click(region.get(j)); click(region.get(k));
                if (!kEmpty) click(region.get(j));
                return true;
            }
            return false;
        }
        return false;
    }

    @Override public void onTick() {
        if (job == null) return;
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.player.currentScreenHandler != handler) { job = null; return; }
        for (int i = 0; i < speed.i(); i++) {
            boolean more;
            try { more = step() && ops < 600; } catch (Throwable t) { more = false; }
            if (!more) { job = null; Notifications.success("Inventory Organizer", "Sorted (" + ops + " clicks)"); return; }
        }
    }
}
