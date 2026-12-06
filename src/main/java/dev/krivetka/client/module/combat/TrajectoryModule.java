package dev.krivetka.client.module.combat;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.item.*;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Trajectory Preview: simulated flight path of bows, crossbows, tridents and throwables, with the landing point. */
public final class TrajectoryModule extends Module implements WorldFx.Renderer {
    private final ColorSetting color = color("color", "Color", "Path colour (black = accent)", 0xFF000000);
    private final ColorSetting hitColor = color("hit_color", "Entity hit colour", "Colour when the path hits an entity", 0xFFFF4D6A);
    private final NumberSetting width = num("width", "Width", "Line width", 0.03, 0.01, 0.1, 0.005);
    private final BoolSetting landing = bool("landing", "Landing marker", "Ring where the projectile lands", true);
    private final BoolSetting entities = bool("entities", "Entity hits", "Detect and highlight entities on the path", true);
    private final BoolSetting throwables = bool("throwables", "Throwables", "Snowballs, eggs, pearls, potions, bottles", true);
    public int lastPoints;

    public TrajectoryModule() { super("trajectories", "Trajectory Preview", "Shows where your projectile will fly", Category.COMBAT_VISUALS, false); }

    private record Kind(double speed, double gravity, double drag, float pitchOffset) {}

    private Kind kind(ClientPlayerEntity p, ItemStack s) {
        Item i = s.getItem();
        if (i instanceof BowItem) {
            if (!p.isUsingItem() || p.getActiveItem() != s) return null;
            float pull = BowItem.getPullProgress(p.getItemUseTime());
            return pull < 0.1f ? null : new Kind(pull * 3.0, 0.05, 0.99, 0);
        }
        if (i instanceof CrossbowItem) return CrossbowItem.isCharged(s) ? new Kind(3.15, 0.05, 0.99, 0) : null;
        if (i instanceof TridentItem) return p.isUsingItem() && p.getActiveItem() == s ? new Kind(2.5, 0.05, 0.99, 0) : null;
        if (!throwables.on()) return null;
        if (i instanceof SnowballItem || i instanceof EggItem || i instanceof EnderPearlItem) return new Kind(1.5, 0.03, 0.99, 0);
        if (i instanceof ExperienceBottleItem) return new Kind(0.7, 0.07, 0.99, -20);
        if (i instanceof SplashPotionItem || i instanceof LingeringPotionItem) return new Kind(0.5, 0.05, 0.99, -20);
        return null;
    }

    @Override public void renderWorld(float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (!mc.options.getPerspective().isFirstPerson() && false) return;
        ItemStack stack = null; Kind k = null;
        for (Hand h : Hand.values()) { ItemStack s = p.getStackInHand(h); Kind kk = kind(p, s); if (kk != null) { stack = s; k = kk; break; } }
        if (k == null) { lastPoints = 0; return; }
        float yaw = p.getYaw(td), pitch = p.getPitch(td) + k.pitchOffset;
        Vec3d dir = new Vec3d(-MathHelper.sin(yaw * 0.017453292f) * MathHelper.cos(pitch * 0.017453292f), -MathHelper.sin(pitch * 0.017453292f),
                MathHelper.cos(yaw * 0.017453292f) * MathHelper.cos(pitch * 0.017453292f)).normalize();
        Vec3d pos = p.getLerpedPos(td).add(0, p.getStandingEyeHeight() - 0.1, 0);
        Vec3d vel = dir.multiply(k.speed).add(p.getVelocity().x, p.isOnGround() ? 0 : p.getVelocity().y, p.getVelocity().z);
        List<Vec3d> pts = new ArrayList<>();
        pts.add(pos.add(dir.multiply(0.6)));
        Entity hitEntity = null; HitResult hitBlock = null;
        for (int t = 0; t < 200; t++) {
            Vec3d next = pos.add(vel);
            BlockHitResult bh = mc.world.raycast(new RaycastContext(pos, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
            if (entities.on()) {
                Box seg = new Box(pos, next).expand(1);
                double best = Double.MAX_VALUE;
                for (Entity e : mc.world.getOtherEntities(p, seg, en -> en.canHit() && !en.isSpectator())) {
                    var r = e.getBoundingBox().expand(0.3).raycast(pos, next);
                    if (r.isPresent() && r.get().squaredDistanceTo(pos) < best) { best = r.get().squaredDistanceTo(pos); hitEntity = e; next = r.get(); }
                }
                if (hitEntity != null) { pts.add(next); break; }
            }
            if (bh.getType() != HitResult.Type.MISS) { pts.add(bh.getPos()); hitBlock = bh; break; }
            pts.add(next);
            pos = next;
            boolean water = mc.world.getFluidState(net.minecraft.util.math.BlockPos.ofFloored(pos)).isIn(net.minecraft.registry.tag.FluidTags.WATER);
            vel = vel.multiply(water ? 0.6 : k.drag).add(0, -k.gravity, 0);
            if (pos.y < mc.world.getBottomY() - 64) break;
        }
        lastPoints = pts.size();
        int base = (color.argb() & 0xFFFFFF) == 0 ? Theme.accent() : color.argb();
        int c = hitEntity != null ? hitColor.argb() : base;
        var vc = FxDraw.begin("white", false);
        for (int i = 1; i < pts.size(); i++) {
            float a0 = Math.min(1, i / 6f);
            FxDraw.line(vc, pts.get(i - 1), pts.get(i), width.f(), ColorUtil.withAlpha(c, Math.round(200 * a0)), ColorUtil.withAlpha(c, Math.round(200 * a0)));
        }
        if (hitEntity != null) FxDraw.box(vc, hitEntity.getBoundingBox().offset(hitEntity.getLerpedPos(td).subtract(hitEntity.getEntityPos())), 0.02f, c);
        FxDraw.end();
        if (landing.on() && hitBlock instanceof BlockHitResult b) {
            var rv = FxDraw.begin("ring", true);
            Vec3d hp = b.getPos();
            FxDraw.flat(rv, hp.x, hp.y + 0.02, hp.z, 0.45f, (System.currentTimeMillis() % 4000) / 4000f * 6.28f, ColorUtil.withAlpha(c, 220));
            FxDraw.end();
        }
    }
}
