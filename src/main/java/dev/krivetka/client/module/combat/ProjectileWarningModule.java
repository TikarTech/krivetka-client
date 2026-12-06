package dev.krivetka.client.module.combat;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.Projection;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.sound.Sounds;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.*;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Projectile Warning: predicts flight paths of arrows, tridents, fireballs etc. and warns when one will hit you. */
public final class ProjectileWarningModule extends Module implements Overlays.Overlay {
    private final NumberSetting range = num("range", "Range", "Scan distance", 48, 8, 96, 4, " m");
    private final NumberSetting margin = num("margin", "Hit margin", "How close the path must pass to count as incoming", 1.2, 0.3, 3, 0.1, " m");
    private final BoolSetting thrown = bool("thrown", "Thrown items", "Also warn about snowballs, eggs, potions, pearls", false);
    private final BoolSetting sound = bool("sound", "Sound", "Play a warning sound once per projectile", true);
    private final ColorSetting color = color("color", "Color", "Warning colour", 0xFFFF9F1C);
    private final Set<Integer> warned = new HashSet<>();
    public int threats;

    public ProjectileWarningModule() { super("projectile_warning", "Projectile Warning", "Warns about projectiles flying at you", Category.COMBAT_VISUALS, false); }

    /** Ticks until impact, or -1 if the projectile misses. */
    private int impact(Entity p, Box target) {
        Vec3d pos = p.getEntityPos(), v = p.getVelocity();
        if (v.lengthSquared() < 0.01) return -1;
        boolean gravity = !p.hasNoGravity() && !(p instanceof ExplosiveProjectileEntity) && !(p instanceof ShulkerBulletEntity);
        double g = p instanceof ThrownEntity ? 0.03 : 0.05;
        Box hit = target.expand(margin.get());
        for (int t = 0; t < 60; t++) {
            Vec3d next = pos.add(v);
            if (hit.contains(next) || hit.raycast(pos, next).isPresent()) return t;
            pos = next;
            v = v.multiply(p instanceof ExplosiveProjectileEntity ? 1.0 : 0.99);
            if (gravity) v = v.add(0, -g, 0);
        }
        return -1;
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Box me = mc.player.getBoundingBox();
        threats = 0;
        Set<Integer> seen = new HashSet<>();
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof ProjectileEntity pe)) continue;
            if (pe.getOwner() == mc.player) continue;
            if (e instanceof FishingBobberEntity) continue;
            if (e instanceof ThrownEntity && !thrown.on()) continue;
            if (e instanceof PersistentProjectileEntity pp && pp.getVelocity().lengthSquared() < 1.0E-4) continue;
            if (e.squaredDistanceTo(mc.player) > range.get() * range.get()) continue;
            int t = impact(e, me);
            if (t < 0) continue;
            threats++;
            seen.add(e.getId());
            if (sound.on() && warned.add(e.getId())) Sounds.alert(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 2f);
            float blink = (float) (0.6 + 0.4 * Math.sin(System.currentTimeMillis() / 80.0));
            int col = ColorUtil.withAlpha(color.argb(), Math.round(255 * blink));
            String label = String.format("%.1fs", t / 20f);
            Vec3d pos = e.getLerpedPos(td);
            float[] p = Projection.project(pos.x, pos.y, pos.z);
            boolean on = p != null && p[0] > 8 && p[0] < sw - 8 && p[1] > 8 && p[1] < sh - 8;
            if (on) {
                Render2D.ring(ctx, p[0], p[1], 7, 1.5f, col);
                Render2D.centeredText(ctx, label, Math.round(p[0]), Math.round(p[1]) + 9, col, true);
            } else {
                float ang = Projection.angleTo(pos.x, pos.y, pos.z);
                float r = Math.min(sw, sh) / 2f - 24;
                float x = sw / 2f + (float) Math.sin(ang) * r, y = sh / 2f - (float) Math.cos(ang) * r;
                ctx.getMatrices().pushMatrix();
                ctx.getMatrices().translate(x, y);
                ctx.getMatrices().rotate(ang);
                Render2D.roundRect(ctx, -1.5f, -8, 3, 12, 1, col);
                Render2D.roundRect(ctx, -5, -6, 10, 3, 1, col);
                ctx.getMatrices().popMatrix();
                Render2D.centeredText(ctx, label, Math.round(x), Math.round(y) + 8, col, true);
            }
        }
        warned.retainAll(seen);
        if (threats > 0) Render2D.centeredText(ctx, "\u26A0 INCOMING", sw / 2, sh / 2 - 30, color.argb(), true);
    }
}
