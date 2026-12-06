package dev.krivetka.client.module.fx;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Visual attack-range ring around the player; entities within reach are highlighted. Purely visual. */
public final class AttackRangeModule extends Module implements WorldFx.Renderer {
    public static AttackRangeModule INSTANCE;
    public final NumberSetting range = num("range", "Range", "Ring radius / reach distance", 3, 1, 8, 0.1, " m");
    public final ModeSetting colorMode = mode("color_mode", "Ring color", "Colour scheme of the ring", "Theme", FxColor.MODES);
    public final ColorSetting color = color("color", "Custom color", "Used with the Custom scheme", 0xFF5C9DFF).visibleWhen(() -> colorMode.is("Custom"));
    public final NumberSetting opacity = num("opacity", "Opacity", "Ring opacity", 70, 5, 100, 1, "%");
    public final NumberSetting thickness = num("thickness", "Thickness", "Ring line thickness", 0.06, 0.01, 0.3, 0.01, " m");
    public final BoolSetting fill = bool("fill", "Fill", "Soft filled disc inside the ring", true);
    public final BoolSetting players = bool("players", "Highlight players", "Highlight players inside the range", true);
    public final BoolSetting mobs = bool("mobs", "Highlight mobs", "Highlight other living entities inside the range", false);
    public final ColorSetting highlight = color("highlight", "Highlight color", "Colour for entities within reach", 0xFFFF4D5E);
    public final ModeSetting highlightStyle = mode("highlight_style", "Highlight style", "Glow outline (through walls like ESP) or a box", "Outline", "Outline", "Box", "Both");
    public final BoolSetting reachCheck = bool("reach_check", "Real reach check", "Measure from your eyes to the nearest point of the hitbox (like vanilla reach)", true);

    private final Set<Integer> inRange = new HashSet<>();
    /** Entities currently highlighted (tests). */
    public int highlighted;

    public AttackRangeModule() {
        super("attack_range", "Attack Range", "Ring showing your reach; entities inside are highlighted", Category.COMBAT_VISUALS, false);
        INSTANCE = this;
    }

    @Override protected void onDisable() { inRange.clear(); highlighted = 0; }

    public boolean isInRange(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || e == mc.player || !(e instanceof LivingEntity) || !e.isAlive()) return false;
        double r = range.get();
        if (reachCheck.on()) {
            Vec3d eye = mc.player.getEyePos();
            Box b = e.getBoundingBox();
            double cx = Math.max(b.minX, Math.min(eye.x, b.maxX)), cy = Math.max(b.minY, Math.min(eye.y, b.maxY)), cz = Math.max(b.minZ, Math.min(eye.z, b.maxZ));
            return eye.squaredDistanceTo(cx, cy, cz) <= r * r;
        }
        double dx = e.getX() - mc.player.getX(), dz = e.getZ() - mc.player.getZ();
        return dx * dx + dz * dz <= r * r;
    }

    private boolean wants(Entity e) { return e instanceof PlayerEntity ? players.on() : mobs.on(); }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        inRange.clear();
        if (mc.world == null) return;
        for (Entity e : mc.world.getEntities()) if (wants(e) && isInRange(e)) inRange.add(e.getId());
        highlighted = inRange.size();
    }

    /** Outline colour for the entity renderer mixin, 0 = none. */
    public int outlineFor(Entity e) {
        if (highlightStyle.is("Box") || !inRange.contains(e.getId())) return 0;
        return highlight.argb() | 0xFF000000;
    }

    @Override public void renderWorld(float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        Vec3d p = mc.player.getLerpedPos(td);
        float r = range.f();
        double y = p.y + 0.02;
        float a = opacity.f() / 100f;
        int segs = Math.max(48, Math.round(r * 24));
        long t = System.currentTimeMillis();
        VertexConsumer vc = FxDraw.begin("white", false);
        FxDraw.ringBand(vc, p.x, y, p.z, r, thickness.f() / 2f, segs, 0, i -> ColorUtil.mulAlpha(FxColor.get(colorMode.get(), color.argb(), i / 1000f + t / 4000f), a));
        if (fill.on()) {
            FxDraw.ringBand(vc, p.x, y, p.z, r / 2f, r / 2f, segs, 0, i -> ColorUtil.mulAlpha(FxColor.get(colorMode.get(), color.argb(), i / 1000f), a * 0.12f));
        }
        if (!highlightStyle.is("Outline")) {
            int hc = ColorUtil.mulAlpha(highlight.argb() | 0xFF000000, 0.9f);
            for (Entity e : mc.world.getEntities()) {
                if (!inRange.contains(e.getId())) continue;
                Vec3d ep = e.getLerpedPos(td);
                Box b = e.getBoundingBox().offset(ep.subtract(e.getEntityPos())).expand(0.05);
                float w = (float) (0.0016 * Math.max(1, ep.distanceTo(FxDraw.cam())));
                Vec3d[] v = {new Vec3d(b.minX, b.minY, b.minZ), new Vec3d(b.maxX, b.minY, b.minZ), new Vec3d(b.maxX, b.minY, b.maxZ), new Vec3d(b.minX, b.minY, b.maxZ),
                        new Vec3d(b.minX, b.maxY, b.minZ), new Vec3d(b.maxX, b.maxY, b.minZ), new Vec3d(b.maxX, b.maxY, b.maxZ), new Vec3d(b.minX, b.maxY, b.maxZ)};
                int[][] edges = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
                for (int[] ed : edges) FxDraw.line(vc, v[ed[0]], v[ed[1]], w, hc, hc);
                // ground marker under the entity
                FxDraw.ringBand(vc, ep.x, ep.y + 0.03, ep.z, e.getWidth() * 0.75f, 0.035f, 32, 0, i -> hc);
            }
        }
        FxDraw.end();
    }
}
