package dev.krivetka.client.module.inventory;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.krivetka.client.config.DataStore;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.mixin.HandledScreenFocusAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;

/** Container Preview: see shulker box and (remembered) ender chest contents by hovering the item. */
public final class ContainerPreviewModule extends Module {
    public static ContainerPreviewModule INSTANCE;
    public final BoolSetting shulkers = bool("shulkers", "Shulker boxes", "", true);
    public final BoolSetting enderChest = bool("ender_chest", "Ender chest", "Remembers your ender chest each time you open it", true);
    public final BoolSetting tinted = bool("tinted", "Box colour", "Tint the preview with the shulker colour", true);
    public final BoolSetting requireShift = bool("require_shift", "Only with Shift", "Show the preview only while Shift is held", false);
    private final List<ItemStack> ender = new ArrayList<>();
    private String enderKey = "";

    public ContainerPreviewModule() {
        super("container_preview", "Container Preview", "Preview shulker and ender chest contents in tooltips", Category.UTILITY, true);
        INSTANCE = this;
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof HandledScreen<?> hs)) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, d) -> { if (isEnabled()) render(hs, ctx, mx, my); });
            ScreenEvents.remove(screen).register(s -> { if (isEnabled()) capture(hs); });
        });
    }

    private static boolean isEnderTitle(HandledScreen<?> s) {
        return s.getTitle().getContent() instanceof TranslatableTextContent t && t.getKey().equals("container.enderchest");
    }

    private String worldKey() {
        var mc = MinecraftClient.getInstance();
        if (mc.getCurrentServerEntry() != null) return "mp:" + mc.getCurrentServerEntry().address;
        if (mc.getServer() != null) return "sp:" + mc.getServer().getSaveProperties().getLevelName();
        return "unknown";
    }

    private void capture(HandledScreen<?> s) {
        if (!enderChest.on() || !(s instanceof GenericContainerScreen gc) || !isEnderTitle(s)) return;
        var inv = gc.getScreenHandler().getInventory();
        JsonArray a = new JsonArray();
        ender.clear();
        var mc = MinecraftClient.getInstance();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i).copy();
            ender.add(st);
            JsonObject o = new JsonObject();
            o.addProperty("id", Registries.ITEM.getId(st.getItem()).toString());
            o.addProperty("n", st.getCount());
            a.add(o);
        }
        enderKey = worldKey();
        JsonObject all = DataStore.read("ender_chests");
        all.add(enderKey, a);
        DataStore.write("ender_chests", all);
    }

    private List<ItemStack> enderContents() {
        String k = worldKey();
        if (!k.equals(enderKey)) {
            ender.clear();
            enderKey = k;
            JsonObject all = DataStore.read("ender_chests");
            if (all.has(k)) for (var e : all.getAsJsonArray(k)) {
                JsonObject o = e.getAsJsonObject();
                var item = Registries.ITEM.get(Identifier.of(o.get("id").getAsString()));
                ender.add(new ItemStack(item, o.get("n").getAsInt()));
            }
        }
        return ender;
    }

    private void render(HandledScreen<?> hs, DrawContext ctx, int mx, int my) {
        if (requireShift.on() && !dev.krivetka.client.util.InputStats.shift()) return;
        var slot = ((HandledScreenFocusAccessor) hs).krivetka$focused();
        if (slot == null || !slot.hasStack()) return;
        ItemStack st = slot.getStack();
        List<ItemStack> items = null;
        int tint = Theme.accent();
        String title = st.getName().getString();
        if (shulkers.on() && st.getItem() instanceof BlockItem bi && bi.getBlock() instanceof ShulkerBoxBlock sb) {
            var c = st.get(DataComponentTypes.CONTAINER);
            items = new ArrayList<>();
            if (c != null) c.stream().forEach(items::add);
            while (items.size() < 27) items.add(ItemStack.EMPTY);
            DyeColor dc = sb.getColor();
            if (tinted.on()) tint = dc == null ? 0xFF9A6FA8 : (0xFF000000 | dc.getEntityColor());
        } else if (enderChest.on() && st.isOf(Items.ENDER_CHEST)) {
            items = enderContents();
            tint = 0xFF1F5C5A;
            if (items.isEmpty()) { tip(ctx, mx, my, "Open your ender chest once to remember its contents"); return; }
        }
        if (items == null) return;
        int cols = 9, rows = (items.size() + 8) / 9;
        int w = cols * 18 + 8, h = rows * 18 + 18;
        int x = mx + 10, y = my - h - 10;
        if (y < 2) y = my + 20;
        if (x + w > hs.width - 2) x = hs.width - 2 - w;
        ctx.createNewRootLayer();
        Render2D.roundRect(ctx, x, y, w, h, 5, 0xF0101018);
        Render2D.roundOutline(ctx, x, y, w, h, 5, 1, ColorUtil.withAlpha(tint, 220));
        Render2D.text(ctx, Render2D.ellipsis(title, w - 8), x + 4, y + 4, ColorUtil.lerp(tint, 0xFFFFFFFF, 0.5f), false);
        var tr = MinecraftClient.getInstance().textRenderer;
        for (int i = 0; i < items.size(); i++) {
            int sx = x + 4 + (i % 9) * 18, sy = y + 14 + (i / 9) * 18;
            ctx.fill(sx, sy, sx + 17, sy + 17, ColorUtil.withAlpha(tint, 40));
            ItemStack it = items.get(i);
            if (!it.isEmpty()) { ctx.drawItem(it, sx, sy); ctx.drawStackOverlay(tr, it, sx, sy); }
        }
    }

    private void tip(DrawContext ctx, int mx, int my, String t) {
        int w = Render2D.width(t) + 8;
        ctx.createNewRootLayer();
        Render2D.roundRect(ctx, mx + 10, my - 24, w, 13, 4, 0xF0101018);
        Render2D.text(ctx, t, mx + 14, my - 21, Theme.TEXT_DIM, false);
    }
}
