package dev.krivetka.client.module.utility;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.krivetka.client.gui.radial.RadialMenuScreen;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Radial Menu: hold a key, point at a sector, release. Sectors can toggle modules, run commands, send chat,
 * open client tools or use an item: the item is swapped into your hand with a normal inventory swap,
 * optionally used, then swapped back and your slot is restored. Pressing the key again cancels a pending use.
 */
public final class RadialMenuModule extends Module implements Overlays.Overlay {
    public static RadialMenuModule INSTANCE;
    public static final String[] TYPES = {"Module", "Item", "Command", "Chat", "Tool"};
    public final KeySetting openKey = keySetting("open_key", "Open key", "Hold to open, release to choose", GLFW.GLFW_KEY_V);
    public final BoolSetting autoUse = bool("auto_use", "Auto-use items", "Use the item automatically after it is moved to your hand", true);
    public final NumberSetting delay = num("delay", "Use delay", "Wait before using (press the key again to cancel)", 4, 0, 40, 1, " t");
    public final BoolSetting returnItem = bool("return", "Return item", "Put the item back where it was afterwards", true);
    public final NumberSetting returnAfter = num("return_after", "Return after (no auto-use)", "When auto-use is off: return the item after this time", 3, 1, 20, 1, " s").visibleWhen(() -> !autoUse.on());
    public final BoolSetting restoreSlot = bool("restore_slot", "Restore selected slot", "Re-select the hotbar slot you had before", true);
    public final TextSetting sectors = add(new TextSetting("sectors", "Sectors", "", DEFAULT, 4000)).visibleWhen(() -> false);

    private static final String DEFAULT = "[{\"type\":\"Module\",\"value\":\"fullbright\",\"label\":\"Full Bright\"},"
            + "{\"type\":\"Item\",\"value\":\"minecraft:golden_apple\",\"label\":\"Golden Apple\"},"
            + "{\"type\":\"Item\",\"value\":\"minecraft:ender_pearl\",\"label\":\"Ender Pearl\"},"
            + "{\"type\":\"Module\",\"value\":\"photo_mode\",\"label\":\"Photo Mode\"},"
            + "{\"type\":\"Tool\",\"value\":\"waypoints\",\"label\":\"Markers\"},"
            + "{\"type\":\"Item\",\"value\":\"minecraft:cooked_beef\",\"label\":\"Eat\"},"
            + "{\"type\":\"Module\",\"value\":\"hud_minimap\",\"label\":\"MiniMap\"},"
            + "{\"type\":\"Tool\",\"value\":\"screenshots\",\"label\":\"Screenshots\"}]";

    public static final class Sector { public String type, value, label; public Sector(String t, String v, String l) { type = t; value = v; label = l; } }

    // item task
    private enum Phase { NONE, WAIT, USING, HOLD, RETURN }
    private Phase phase = Phase.NONE;
    private int timer, fromSlot = -1, hotbarSlot, prevSelected;
    private Item item;
    private String status;
    private long statusUntil;

    public RadialMenuModule() { super("radial_menu", "Radial Menu", "Hold a key for a wheel of quick actions and items", Category.UTILITY, false); INSTANCE = this; }

    public List<Sector> list() {
        List<Sector> out = new ArrayList<>();
        try {
            for (var e : JsonParser.parseString(sectors.get()).getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject();
                out.add(new Sector(o.get("type").getAsString(), o.get("value").getAsString(), o.has("label") ? o.get("label").getAsString() : ""));
            }
        } catch (Exception ignored) { }
        return out;
    }

    public void save(List<Sector> l) {
        JsonArray a = new JsonArray();
        for (Sector s : l) { JsonObject o = new JsonObject(); o.addProperty("type", s.type); o.addProperty("value", s.value); o.addProperty("label", s.label); a.add(o); }
        sectors.set(a.toString());
        dev.krivetka.client.config.ConfigManager.markDirty();
    }

    public static String label(Sector s) {
        if (!s.label.isBlank()) return s.label;
        if (s.type.equals("Module")) { var m = ModuleManager.byId(s.value); return m == null ? s.value : m.name(); }
        if (s.type.equals("Item")) { var it = itemOf(s.value); return it == null ? s.value : new ItemStack(it).getName().getString(); }
        return s.value;
    }

    public static Item itemOf(String id) {
        try { Identifier i = Identifier.of(id.contains(":") ? id : "minecraft:" + id); return Registries.ITEM.containsId(i) ? Registries.ITEM.get(i) : null; } catch (Exception e) { return null; }
    }

    @Override public void onKeyBind(KeySetting k) {
        if (k != openKey) return;
        if (phase == Phase.WAIT) { cancel("Cancelled"); return; }
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> { if (mc.currentScreen == null && mc.player != null) mc.setScreen(new RadialMenuScreen(this)); });
    }

    public void run(Sector s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        switch (s.type) {
            case "Module" -> {
                var m = ModuleManager.byId(s.value);
                if (m == null) { Notifications.warn("Radial Menu", "Unknown module: " + s.value); return; }
                if (m.keyScreen() != null) { mc.setScreen(m.keyScreen().get()); return; }
                m.toggle(); Notifications.module(m); dev.krivetka.client.config.ConfigManager.markDirty();
            }
            case "Command" -> { if (mc.player != null) mc.player.networkHandler.sendChatCommand(s.value.startsWith("/") ? s.value.substring(1) : s.value); }
            case "Chat" -> { if (mc.player != null && !s.value.isBlank()) mc.player.networkHandler.sendChatMessage(s.value); }
            case "Tool" -> dev.krivetka.client.gui.tools.ToolsScreen.open(s.value, null);
            case "Item" -> useItem(s.value);
            default -> { }
        }
    }

    private void status(String s, int ms) { status = s; statusUntil = System.currentTimeMillis() + ms; }

    public void useItem(String id) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (phase != Phase.NONE) { status("Busy - previous item action still running", 1500); return; }
        Item it = itemOf(id);
        if (it == null || mc.player == null) { status("Unknown item " + id, 2000); return; }
        var inv = mc.player.getInventory();
        prevSelected = inv.getSelectedSlot();
        int found = -1;
        if (inv.getStack(prevSelected).isOf(it)) found = prevSelected;
        for (int i = 0; i < 9 && found < 0; i++) if (inv.getStack(i).isOf(it)) found = i;
        for (int i = 9; i < 36 && found < 0; i++) if (inv.getStack(i).isOf(it)) found = i;
        if (found < 0) { status(new ItemStack(it).getName().getString() + " not found", 2000); Notifications.warn("Radial Menu", new ItemStack(it).getName().getString() + " is not in your inventory"); return; }
        item = it;
        if (found < 9) { fromSlot = -1; hotbarSlot = found; inv.setSelectedSlot(found); }
        else {
            if (mc.currentScreen != null && !(mc.currentScreen instanceof RadialMenuScreen)) { status("Close the open screen first", 1500); return; }
            hotbarSlot = prevSelected; fromSlot = found;
            // player inventory screen handler: main slots 9..35 have the same ids, SWAP with hotbar button
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, found, hotbarSlot, SlotActionType.SWAP, mc.player);
        }
        if (autoUse.on()) { phase = Phase.WAIT; timer = delay.i(); status("Using " + new ItemStack(it).getName().getString() + (timer > 0 ? " - press " + dev.krivetka.client.keybind.KeybindManager.keyName(openKey.key()) + " to cancel" : ""), 60000); }
        else { phase = Phase.HOLD; timer = returnAfter.i() * 20; status(new ItemStack(it).getName().getString() + " in hand", timer * 50); }
    }

    private void cancel(String why) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.options.useKey.setPressed(false);
        restore();
        status(why, 1500);
    }

    private void restore() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            if (fromSlot >= 0 && returnItem.on() && mc.player.currentScreenHandler == mc.player.playerScreenHandler)
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, fromSlot, hotbarSlot, SlotActionType.SWAP, mc.player);
            if (restoreSlot.on()) mc.player.getInventory().setSelectedSlot(prevSelected);
        }
        phase = Phase.NONE; fromSlot = -1; item = null;
    }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (phase == Phase.NONE) return;
        if (mc.player == null) { phase = Phase.NONE; return; }
        var inv = mc.player.getInventory();
        switch (phase) {
            case WAIT -> {
                if (inv.getSelectedSlot() != hotbarSlot) inv.setSelectedSlot(hotbarSlot);
                if (--timer > 0) return;
                ItemStack st = inv.getStack(hotbarSlot);
                if (!st.isOf(item)) { cancel("Item moved - cancelled"); return; }
                int use = st.getMaxUseTime(mc.player);
                timer = use > 0 ? use + 4 : 2;
                mc.options.useKey.setPressed(true);
                if (use <= 0) mc.interactionManager.interactItem(mc.player, net.minecraft.util.Hand.MAIN_HAND);
                phase = Phase.USING;
                status("Using " + st.getName().getString() + "...", timer * 50 + 500);
            }
            case USING -> {
                if (--timer > 0 && inv.getSelectedSlot() == hotbarSlot) return;
                mc.options.useKey.setPressed(false);
                phase = Phase.RETURN; timer = 2;
            }
            case HOLD -> { if (--timer <= 0 || inv.getSelectedSlot() != hotbarSlot) { phase = Phase.RETURN; timer = 0; } }
            case RETURN -> { if (--timer <= 0) { restore(); status("Done", 800); } }
            default -> { }
        }
    }

    @Override public void onDisable() { if (phase != Phase.NONE) cancel("Stopped"); }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        if (status == null || System.currentTimeMillis() > statusUntil) return;
        int w = Render2D.width(status) + 12;
        int x = sw / 2 - w / 2, y = sh - 92;
        Render2D.roundRect(ctx, x, y, w, 14, 5, 0xB0101018);
        Render2D.roundOutline(ctx, x, y, w, 14, 5, 1, ColorUtil.withAlpha(dev.krivetka.client.gui.Theme.accent(), 160));
        Render2D.centeredText(ctx, status, sw / 2, y + 3, 0xFFFFFFFF, false);
    }
}
