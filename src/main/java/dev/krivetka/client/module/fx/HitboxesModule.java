package dev.krivetka.client.module.fx;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Draws entity hitboxes (bounding boxes) with configurable colour, opacity and line thickness. */
public final class HitboxesModule extends Module implements WorldFx.Renderer {
    public static HitboxesModule INSTANCE;
    public final BoolSetting players = bool("players", "Players", "Show player hitboxes", true);
    public final BoolSetting hostile = bool("hostile", "Hostile mobs", "Show hostile mob hitboxes", true);
    public final BoolSetting passive = bool("passive", "Passive mobs", "Show animal/villager hitboxes", true);
    public final BoolSetting items = bool("items", "Items", "Show dropped item hitboxes", false);
    public final BoolSetting projectiles = bool("projectiles", "Projectiles", "Show arrows, tridents ...", false);
    public final BoolSetting self = bool("self", "Self (third person)", "Show your own hitbox in third person", false);
    public final ModeSetting colorMode = mode("color_mode", "Color", "Colour scheme", "Custom", FxColor.MODES);
    public final ColorSetting color = color("color", "Line color", "Box colour (Custom scheme)", 0xFFFFFFFF).visibleWhen(() -> colorMode.is("Custom"));
    public final BoolSetting typeColors = bool("type_colors", "Color by type", "Players / hostile / passive get their own colours", false);
    public final ColorSetting playerColor = color("player_color", "Player color", "", 0xFF5C9DFF).visibleWhen(() -> typeColors.on());
    public final ColorSetting hostileColor = color("hostile_color", "Hostile color", "", 0xFFFF4D5E).visibleWhen(() -> typeColors.on());
    public final ColorSetting passiveColor = color("passive_color", "Passive color", "", 0xFF5CE1A0).visibleWhen(() -> typeColors.on());
    public final NumberSetting opacity = num("opacity", "Opacity", "Line opacity", 85, 5, 100, 1, "%");
    public final NumberSetting thickness = num("thickness", "Thickness", "Line thickness", 1.5, 0.5, 5, 0.25, " px");
    public final BoolSetting fill = bool("fill", "Fill", "Fill box faces", false);
    public final NumberSetting fillOpacity = num("fill_opacity", "Fill opacity", "", 15, 1, 60, 1, "%").visibleWhen(() -> fill.on());
    public final BoolSetting lookLine = bool("look_line", "Look direction", "Line showing where the entity is looking (living entities)", true);
    public final BoolSetting hurtFlash = bool("hurt_flash", "Hurt flash", "Box turns red while the entity is hurt", true);
    public final NumberSetting range = num("range", "Range", "Max distance", 48, 8, 128, 4, " m");
    /** Boxes drawn last frame (tests). */
    public int drawnLastFrame;

    public HitboxesModule() {
        super("hitboxes", "Hitboxes", "Render entity hitboxes with custom colour, opacity and thickness", Category.COMBAT_VISUALS, false);
        INSTANCE = this;
    }

    public boolean shows(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (e == mc.player) return self.on() && !mc.options.getPerspective().isFirstPerson();
        if (e instanceof PlayerEntity) return players.on();
        if (e instanceof Monster) return hostile.on();
        if (e instanceof LivingEntity) return passive.on();
        if (e instanceof ItemEntity) return items.on();
        if (e instanceof ProjectileEntity) return projectiles.on();
        return false;
    }

    private int baseColor(Entity e, float off) {
        if (typeColors.on()) {
            if (e instanceof PlayerEntity) return playerColor.argb() | 0xFF000000;
            if (e instanceof Monster) return hostileColor.argb() | 0xFF000000;
            if (e instanceof LivingEntity) return passiveColor.argb() | 0xFF000000;
        }
        return FxColor.get(colorMode.get(), color.argb(), off) | 0xFF000000;
    }

    @Override public void renderWorld(float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int n = 0;
        double r2 = range.get() * range.get();
        Vec3d cam = FxDraw.cam();
        VertexConsumer vc = FxDraw.begin("white", false);
        for (Entity e : mc.world.getEntities()) {
            if (!shows(e) || e.isInvisibleTo(mc.player)) continue;
            Vec3d p = e.getLerpedPos(td);
            if (p.squaredDistanceTo(cam) > r2) continue;
            Box b = e.getBoundingBox().offset(p.subtract(e.getEntityPos()));
            int c = baseColor(e, n * 0.13f);
            if (hurtFlash.on() && e instanceof LivingEntity l && l.hurtTime > 0) c = ColorUtil.lerp(c, 0xFFFF3040, l.hurtTime / 10f);
            int lineC = ColorUtil.mulAlpha(c, opacity.f() / 100f);
            drawBox(vc, b, lineC, cam);
            if (fill.on()) fillBox(vc, b, ColorUtil.mulAlpha(c, fillOpacity.f() / 100f));
            if (lookLine.on() && e instanceof LivingEntity l) {
                Vec3d eye = new Vec3d(p.x, p.y + e.getStandingEyeHeight(), p.z);
                Vec3d look = l.getRotationVec(td).multiply(Math.max(1.2, e.getWidth() * 2));
                FxDraw.line(vc, eye, eye.add(look), width(eye, cam), ColorUtil.mulAlpha(0xFF5C9DFF, opacity.f() / 100f), ColorUtil.mulAlpha(0xFF5C9DFF, 0.1f));
            }
            n++;
        }
        FxDraw.end();
        drawnLastFrame = n;
    }

    private float width(Vec3d at, Vec3d cam) {
        // keep roughly constant on-screen thickness
        double d = Math.max(1, at.distanceTo(cam));
        return (float) (thickness.get() * 0.0011 * d);
    }

    private void drawBox(VertexConsumer vc, Box b, int c, Vec3d cam) {
        Vec3d[] v = {
                new Vec3d(b.minX, b.minY, b.minZ), new Vec3d(b.maxX, b.minY, b.minZ), new Vec3d(b.maxX, b.minY, b.maxZ), new Vec3d(b.minX, b.minY, b.maxZ),
                new Vec3d(b.minX, b.maxY, b.minZ), new Vec3d(b.maxX, b.maxY, b.minZ), new Vec3d(b.maxX, b.maxY, b.maxZ), new Vec3d(b.minX, b.maxY, b.maxZ)};
        int[][] edges = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        float w = width(b.getCenter(), cam);
        for (int[] ed : edges) FxDraw.line(vc, v[ed[0]], v[ed[1]], w, c, c);
    }

    private static void fillBox(VertexConsumer vc, Box b, int c) {
        double x0 = b.minX, y0 = b.minY, z0 = b.minZ, x1 = b.maxX, y1 = b.maxY, z1 = b.maxZ;
        FxDraw.quad(vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, c, c, c, c, 0, 1);
        FxDraw.quad(vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, c, c, c, c, 0, 1);
        FxDraw.quad(vc, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, c, c, c, c, 0, 1);
        FxDraw.quad(vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, c, c, c, c, 0, 1);
        FxDraw.quad(vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, c, c, c, c, 0, 1);
        FxDraw.quad(vc, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, c, c, c, c, 0, 1);
    }
}
