package dev.krivetka.client.module.hud;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.Anim;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector2f;

/** Information about your current target: name, health, armor, distance and held/worn items. */
public final class TargetInfoElement extends HudElement {
    private final ModeSetting source = mode("source", "Target", "Which entity is shown", "Attacked + look", "Attacked + look", "Attacked", "Look");
    private final NumberSetting lookRange = num("look_range", "Look range", "How far the crosshair target is picked", 24, 4, 96, 1, " m").visibleWhen(() -> !source.is("Attacked"));
    private final NumberSetting timeout = num("timeout", "Timeout", "Keep showing the target this long after losing it", 4, 0.5, 20, 0.5, " s");
    private final ModeSetting portrait = mode("portrait", "Portrait", "Head for players, 3D model for mobs", "Auto", "Auto", "Model", "None");
    private final BoolSetting healthBar = bool("health_bar", "Health bar", "Animated health bar", true);
    private final ModeSetting healthText = mode("health_text", "Health text", "Health number format", "HP", "HP", "Hearts", "Percent");
    private final BoolSetting armor = bool("armor", "Armor", "Armor points", true);
    private final BoolSetting distance = bool("distance", "Distance", "Distance to the target", true);
    private final BoolSetting items = bool("items", "Items", "Held items and armor pieces", true);
    private final ModeSetting barColor = mode("bar_color", "Bar color", "Health bar colouring", "Health", "Health", "Theme");

    private LivingEntity target;
    private long lastSeen;
    private final Anim hpAnim = new Anim(1), lagAnim = new Anim(1), show = new Anim(0);
    private int lastTargetId = -1;

    public TargetInfoElement() { super("hud_target_info", "Target Info", "Name, health, armor, distance and items of your target", false, 0.72, 0.52); }

    public LivingEntity target() { return target; }

    @Override public void update() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) { target = null; return; }
        LivingEntity found = null;
        if (!source.is("Look")) {
            Entity t = dev.krivetka.client.combat.DamageTracker.lastAttacked(Math.round(timeout.get() * 1000 + 6000));
            if (t instanceof LivingEntity l && l.isAlive() && !l.isRemoved()) found = l;
        }
        if (found == null && !source.is("Attacked")) found = lookTarget(mc);
        long now = System.currentTimeMillis();
        if (found != null) { target = found; lastSeen = now; }
        else if (target != null && (now - lastSeen > timeout.get() * 1000 || target.isRemoved() || target.getEntityWorld() != mc.world)) target = null;
        if (target != null && target.getId() != lastTargetId) {
            lastTargetId = target.getId();
            float f = hp(target);
            hpAnim.set(f); lagAnim.set(f);
        }
    }

    private LivingEntity lookTarget(MinecraftClient mc) {
        if (mc.targetedEntity instanceof LivingEntity l && l.isAlive()) return l;
        Vec3d eye = mc.player.getEyePos();
        double r = lookRange.get();
        Vec3d end = eye.add(mc.player.getRotationVec(1f).multiply(r));
        LivingEntity best = null;
        double bestD = r * r;
        Box area = mc.player.getBoundingBox().stretch(end.subtract(eye)).expand(1);
        for (Entity e : mc.world.getOtherEntities(mc.player, area, x -> x instanceof LivingEntity && x.isAlive() && !x.isInvisibleTo(mc.player))) {
            var hit = e.getBoundingBox().expand(0.25).raycast(eye, end);
            if (hit.isPresent()) {
                double d = eye.squaredDistanceTo(hit.get());
                if (d < bestD) { bestD = d; best = (LivingEntity) e; }
            }
        }
        return best;
    }

    private static float hp(LivingEntity e) { return Math.max(0, Math.min(1, e.getHealth() / Math.max(1, e.getMaxHealth()))); }

    @Override protected boolean hasContent(boolean preview) { return preview || target != null || show.get() > 0.02f; }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        MinecraftClient mc = MinecraftClient.getInstance();
        LivingEntity t = target;
        if (t == null && preview) t = mc.player;
        float vis = show.update(t != null ? 1 : 0, 12);
        if (t == null) { w = Math.max(w, 60); return; }
        long st = Render2D.pushStyle(fontIndex(), Render2D.alpha() * Math.max(vis, preview ? 1 : 0));
        try { drawTarget(ctx, mc, t); } finally { Render2D.restoreStyle(st); }
    }

    private void drawTarget(DrawContext ctx, MinecraftClient mc, LivingEntity t) {
        boolean isPlayer = t instanceof AbstractClientPlayerEntity;
        boolean head = portrait.is("Auto") && isPlayer;
        boolean model = portrait.is("Model") || (portrait.is("Auto") && !isPlayer);
        int px = 5, py = 5, ps = 26;
        int x = portrait.is("None") ? 5 : px + ps + 6;
        int width = 132;
        int y = 5;
        // portrait
        if (head) {
            PlayerSkinDrawer.draw(ctx, ((AbstractClientPlayerEntity) t).getSkin(), px, py, ps, ColorUtil.mulAlpha(0xFFFFFFFF, Render2D.alpha()));
        } else if (model) {
            Render2D.roundRect(ctx, px, py, ps, ps, 4, ColorUtil.withAlpha(0x000000, 70));
            drawModel(ctx, t, px, py, ps);
        }
        // name + distance
        String name = Render2D.ellipsis(t.getName().getString(), width - (x - 5) - 34);
        Render2D.text(ctx, name, x, y, text(), textShadow.on());
        if (distance.on() && t != mc.player) {
            String d = String.format(Locale.ROOT, "%.1fm", t.distanceTo(mc.player));
            Render2D.text(ctx, d, x + width - (x - 5) - Render2D.width(d) - 2, y, Theme.TEXT_DIM, textShadow.on());
        }
        y += 11;
        // health bar
        float f = hp(t);
        float shown = hpAnim.update(f, 10), lag = lagAnim.update(f, 3);
        if (lag < shown) lagAnim.set(shown);
        int bw = width - (x - 5) - 2;
        if (healthBar.on()) {
            Render2D.roundRect(ctx, x, y, bw, 5, 2, 0x50FFFFFF & 0x50FFFFFF);
            if (lag > shown) Render2D.roundRect(ctx, x, y, bw * lag, 5, 2, 0xC0FFFFFF);
            int c1, c2;
            if (barColor.is("Theme")) { c1 = Theme.accent(); c2 = Theme.accent2(); }
            else { c1 = ColorUtil.lerp(0xFFFF3B5C, 0xFFFFC24D, Math.min(1, f * 2)); c2 = ColorUtil.lerp(0xFFFFC24D, 0xFF5CE1A0, Math.max(0, f * 2 - 1)); }
            if (shown > 0.001f) Render2D.roundGradientH(ctx, x, y, Math.max(2, bw * shown), 5, 2, c1, c2);
            y += 8;
        }
        // health + armor text
        String hpS = switch (healthText.get()) {
            case "Hearts" -> String.format(Locale.ROOT, "%.1f \u2764", t.getHealth() / 2f);
            case "Percent" -> Math.round(f * 100) + "%";
            default -> String.format(Locale.ROOT, "%.1f HP", t.getHealth());
        };
        float abs = t.getAbsorptionAmount();
        if (abs > 0) hpS += String.format(Locale.ROOT, " +%.0f", abs);
        Render2D.text(ctx, hpS, x, y, ColorUtil.lerp(0xFFFF6B7F, 0xFFB8F5D2, f), textShadow.on());
        if (armor.on()) {
            String a = "\u26E8 " + t.getArmor();
            Render2D.text(ctx, a, x + bw - Render2D.width(a), y, 0xFF9FC4FF, textShadow.on());
        }
        y += 11;
        int contentBottom = Math.max(y, py + ps + 2);
        // items
        if (items.on()) {
            int ix = 5, iy = contentBottom + 1;
            int n = 0;
            EquipmentSlot[] order = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            var m = ctx.getMatrices();
            for (EquipmentSlot s : order) {
                ItemStack st = t.getEquippedStack(s);
                if (st.isEmpty()) continue;
                m.pushMatrix();
                m.translate(ix, iy);
                m.scale(0.75f, 0.75f);
                ctx.drawItem(st, 0, 0);
                if (st.isDamageable() && st.getMaxDamage() > 0) {
                    float r = (st.getMaxDamage() - st.getDamage()) / (float) st.getMaxDamage();
                    ctx.fill(1, 15, 15, 17, 0xA0000000);
                    ctx.fill(1, 15, 1 + Math.round(14 * r), 16, ColorUtil.lerp(0xFFFF3B5C, 0xFF5CE1A0, r));
                } else if (st.getCount() > 1) {
                    Render2D.text(ctx, String.valueOf(st.getCount()), 17, 6, text(), true);
                }
                m.popMatrix();
                ix += 15;
                n++;
            }
            if (n > 0) contentBottom = iy + 14;
        }
        w = width + 5;
        h = contentBottom + 4;
    }

    private static void drawModel(DrawContext ctx, LivingEntity e, int x, int y, int s) {
        // drawEntity works in absolute screen coordinates: transform our local box with the current matrix
        var mat = ctx.getMatrices();
        Vector2f a = mat.transformPosition(x, y, new Vector2f()), b = mat.transformPosition(x + s, y + s, new Vector2f());
        float scale = (b.x - a.x) / s;
        float size = Math.max(e.getWidth(), e.getHeight());
        int px = Math.round(s * scale / Math.max(0.5f, size) * 0.85f);
        int x1 = Math.round(a.x), y1 = Math.round(a.y), x2 = Math.round(b.x), y2 = Math.round(b.y);
        try {
            InventoryScreen.drawEntity(ctx, x1, y1, x2, y2, Math.max(4, px), 0.0625f, (x1 + x2) / 2f + 20, y1 + 6, e);
        } catch (Throwable ignored) { }
    }
}
