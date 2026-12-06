package dev.krivetka.client.module.fx;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.Projection;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.Vec3d;

/** Item Effects: rarity glow, light beams and name labels for dropped items. */
public final class ItemEffectsModule extends Module implements WorldFx.Renderer, Overlays.Overlay {
    public final BoolSetting glow = bool("glow", "Glow", "Soft glow under dropped items", true);
    public final BoolSetting beams = bool("beams", "Light beams", "Beams of light above valuable items", true);
    public final ModeSetting minRarity = mode("min_rarity", "Beams from", "Minimum rarity for beams", "Uncommon", "Common", "Uncommon", "Rare", "Epic").visibleWhen(beams::on);
    public final BoolSetting enchanted = bool("enchanted", "Enchanted = rare", "Treat enchanted items as rare", true);
    public final BoolSetting labels = bool("labels", "Name labels", "Item name and count above drops", true);
    public final NumberSetting range = num("range", "Range", "", 24, 4, 64, 2, " m");

    public ItemEffectsModule() { super("item_effects", "Item Effects", "Glow, beams and labels for dropped items", Category.WORLD, false); }

    static int level(ItemStack s, boolean ench) {
        Rarity r = s.getRarity();
        int l = r == Rarity.EPIC ? 3 : r == Rarity.RARE ? 2 : r == Rarity.UNCOMMON ? 1 : 0;
        if (ench && s.hasEnchantments()) l = Math.max(l, 2);
        return l;
    }
    static int color(int level) { return switch (level) { case 3 -> 0xFFD35CFF; case 2 -> 0xFF5CE1FF; case 1 -> 0xFFFFE15C; default -> 0xFFFFFFFF; }; }

    private boolean inRange(Entity e) { var p = MinecraftClient.getInstance().player; return e.squaredDistanceTo(p) < range.get() * range.get(); }

    @Override public void renderWorld(float td) {
        var mc = MinecraftClient.getInstance();
        int minL = minRarity.index();
        var vc = FxDraw.begin("bloom", true);
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof ItemEntity ie) || !inRange(e)) continue;
            int l = level(ie.getStack(), enchanted.on());
            int c = color(l);
            Vec3d p = e.getLerpedPos(td);
            if (glow.on()) FxDraw.flat(vc, p.x, p.y + 0.03, p.z, 0.35f + l * 0.08f, 0, ColorUtil.withAlpha(c, 120));
        }
        FxDraw.end();
        if (!beams.on()) return;
        vc = FxDraw.begin("ribbon", true);
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof ItemEntity ie) || !inRange(e)) continue;
            int l = level(ie.getStack(), enchanted.on());
            if (l < minL || l == 0 && minL > 0) continue;
            Vec3d p = e.getLerpedPos(td);
            int c = color(l);
            FxDraw.wall(vc, p.x, p.y, p.y + 2.5 + l, p.z, 0.08f, 6, 0, k -> ColorUtil.withAlpha(c, 160), 0);
        }
        FxDraw.end();
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        if (!labels.on()) return;
        var mc = MinecraftClient.getInstance();
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof ItemEntity ie) || e.squaredDistanceTo(mc.player) > Math.min(range.get(), 16) * Math.min(range.get(), 16)) continue;
            Vec3d p = e.getLerpedPos(td).add(0, 0.7, 0);
            float[] s = Projection.project(p.x, p.y, p.z);
            if (s == null) continue;
            ItemStack st = ie.getStack();
            String t = st.getName().getString() + (st.getCount() > 1 ? " x" + st.getCount() : "");
            if (st.isDamageable()) t += "  " + Math.round(100f * (st.getMaxDamage() - st.getDamage()) / st.getMaxDamage()) + "%";
            int w = Render2D.width(t);
            Render2D.roundRect(ctx, s[0] - w / 2f - 3, s[1] - 5, w + 6, 11, 3, 0x90000000);
            Render2D.text(ctx, t, Math.round(s[0] - w / 2f), Math.round(s[1] - 3), color(level(st, enchanted.on())), false);
        }
    }
}
