package dev.krivetka.client.module.inventory;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.mixin.HandledScreenAccessor;
import dev.krivetka.client.mixin.MerchantScreenAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.MerchantScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.village.TradeOffer;

/** Trade Assistant: overview of all villager offers with real prices, stock, affordability and enchantments; click to select. */
public final class TradeAssistantModule extends Module {
    public final BoolSetting onlyAffordable = bool("only_affordable", "Only affordable", "Hide trades you cannot pay for", false);
    public final BoolSetting enchants = bool("enchants", "Enchantment names", "Show enchantments of books and gear", true);
    public final BoolSetting stock = bool("stock", "Stock", "Show remaining uses", true);
    private final List<int[]> hits = new ArrayList<>();

    public TradeAssistantModule() {
        super("trade_assistant", "Trade Assistant", "Clear overview of villager trades with prices and stock", Category.UTILITY, false);
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof MerchantScreen ms)) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, d) -> { if (isEnabled()) render(ms, ctx, mx, my); });
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !(isEnabled() && click(ms, click.x(), click.y())));
        });
    }

    private static int count(ItemStack want) {
        var p = MinecraftClient.getInstance().player;
        int n = 0;
        for (int i = 0; i < p.getInventory().size(); i++) { ItemStack s = p.getInventory().getStack(i); if (ItemStack.areItemsEqual(s, want)) n += s.getCount(); }
        return n;
    }

    static boolean affordable(TradeOffer o) {
        ItemStack a = o.getDisplayedFirstBuyItem(), b = o.getDisplayedSecondBuyItem();
        return count(a) >= a.getCount() && (b.isEmpty() || count(b) >= b.getCount());
    }

    private static String enchantText(ItemStack s) {
        var c = s.get(DataComponentTypes.STORED_ENCHANTMENTS);
        if (c == null || c.isEmpty()) c = s.get(DataComponentTypes.ENCHANTMENTS);
        if (c == null || c.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (var e : c.getEnchantmentEntries()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(net.minecraft.enchantment.Enchantment.getName(e.getKey(), e.getIntValue()).getString());
        }
        return sb.toString();
    }

    private void render(MerchantScreen ms, DrawContext ctx, int mx, int my) {
        hits.clear();
        var offers = ms.getScreenHandler().getRecipes();
        if (offers.isEmpty()) return;
        var a = (HandledScreenAccessor) ms;
        int x = a.krivetka$x() + a.krivetka$bgW() + 4, y = a.krivetka$y();
        int w = Math.min(190, ms.width - x - 4);
        if (w < 120) return;
        int sel = ((MerchantScreenAccessor) ms).krivetka$selected();
        int rowH = enchants.on() ? 26 : 20;
        int shownCount = 0;
        for (TradeOffer o : offers) if (!onlyAffordable.on() || affordable(o)) shownCount++;
        int h = Math.min(ms.height - y - 4, 16 + shownCount * rowH);
        ctx.createNewRootLayer();
        Render2D.roundRect(ctx, x, y, w, h, 6, 0xE0101018);
        Render2D.text(ctx, "Trades (" + offers.size() + ")  click to select", x + 6, y + 4, Theme.accent(), false);
        int ry = y + 15;
        var tr = MinecraftClient.getInstance().textRenderer;
        for (int i = 0; i < offers.size(); i++) {
            TradeOffer o = offers.get(i);
            boolean can = affordable(o);
            if (onlyAffordable.on() && !can) continue;
            if (ry + rowH > y + h) break;
            boolean hov = mx >= x && mx < x + w && my >= ry && my < ry + rowH - 1;
            int bg = i == sel ? ColorUtil.withAlpha(Theme.accent(), 70) : hov ? 0x30FFFFFF : 0x14FFFFFF;
            Render2D.roundRect(ctx, x + 3, ry, w - 6, rowH - 2, 4, bg);
            ItemStack p1 = o.getDisplayedFirstBuyItem(), p2 = o.getDisplayedSecondBuyItem(), out = o.getSellItem();
            ctx.drawItem(p1, x + 5, ry + 1); ctx.drawStackOverlay(tr, p1, x + 5, ry + 1);
            int cx = x + 23;
            if (!p2.isEmpty()) { ctx.drawItem(p2, cx, ry + 1); ctx.drawStackOverlay(tr, p2, cx, ry + 1); cx += 18; }
            Render2D.text(ctx, "\u2192", cx + 1, ry + 5, Theme.TEXT_DIM, false);
            ctx.drawItem(out, cx + 10, ry + 1); ctx.drawStackOverlay(tr, out, cx + 10, ry + 1);
            int tx = cx + 30;
            boolean disabled = o.isDisabled();
            Render2D.text(ctx, Render2D.ellipsis(out.getName().getString(), x + w - tx - 6), tx, ry + 2, disabled ? Theme.TEXT_FAINT : can ? 0xFFFFFFFF : 0xFFFF8080, false);
            String info = disabled ? "Out of stock" : (stock.on() ? (o.getMaxUses() - o.getUses()) + "/" + o.getMaxUses() + " left" : "");
            if (o.getSpecialPrice() < 0) info += (info.isEmpty() ? "" : "  ") + "discount";
            Render2D.text(ctx, info, tx, ry + 11, disabled ? Theme.DANGER : Theme.TEXT_FAINT, false);
            if (enchants.on()) {
                String et = enchantText(out);
                if (et != null) Render2D.text(ctx, Render2D.ellipsis(et, w - 12), x + 6, ry + 18, 0xFFC08CFF, false);
            }
            hits.add(new int[]{x, ry, w, rowH - 1, i});
            ry += rowH;
        }
    }

    private boolean click(MerchantScreen ms, double mx, double my) {
        for (int[] r : hits) {
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                var acc = (MerchantScreenAccessor) ms;
                acc.krivetka$setSelected(r[4]);
                acc.krivetka$setOffset(Math.max(0, Math.min(r[4], ms.getScreenHandler().getRecipes().size() - 7)));
                acc.krivetka$sync();
                dev.krivetka.client.sound.Sounds.click();
                return true;
            }
        }
        return false;
    }
}
