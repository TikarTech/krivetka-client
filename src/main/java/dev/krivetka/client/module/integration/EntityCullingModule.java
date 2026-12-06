package dev.krivetka.client.module.integration;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.BoolSetting;
import dev.krivetka.client.setting.NumberSetting;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Entity Culling - own implementation of the EntityCulling idea: entities hidden behind solid blocks are not rendered.
 * Visibility is checked with a few cached raycasts per entity (spread over ticks), plus an optional distance limit for
 * decorations (item frames, armor stands, paintings). Purely client-side rendering optimisation.
 */
public final class EntityCullingModule extends Module {
    public static EntityCullingModule INSTANCE;
    public final BoolSetting occlusion = bool("occlusion", "Hide entities behind walls", "Skip rendering entities fully hidden behind blocks", true);
    public final NumberSetting minDistance = num("min_distance", "Never cull closer than", "Entities this close are always drawn", 8, 2, 32, 1, " blocks");
    public final NumberSetting interval = num("interval", "Recheck every", "Ticks between visibility checks of one entity", 4, 1, 20, 1, " ticks");
    public final BoolSetting players = bool("players", "Cull players", "Also hide players behind walls (their name tags too)", true);
    public final BoolSetting decorations = bool("decorations", "Limit decorations", "Hide item frames, armor stands and paintings far away", true);
    public final NumberSetting decoDistance = num("deco_distance", "Decoration distance", "Item frames / armor stands / paintings farther than this are hidden", 48, 8, 128, 4, " blocks");
    public final NumberSetting budget = num("budget", "Raycasts per frame", "Upper limit of visibility checks per frame", 120, 20, 600, 10);

    private final Map<Integer, long[]> cache = new HashMap<>();
    private long frameStamp;
    private int usedBudget;
    public static int culledLastSecond, checks, culledNow;
    private int culledCounter;
    private long secondStart;

    public EntityCullingModule() {
        super("entity_culling", "Entity Culling", "Skips rendering entities hidden behind blocks (EntityCulling-like, own implementation)", Category.WORLD, false);
        INSTANCE = this;
    }

    @Override protected void onDisable() { cache.clear(); }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) { cache.clear(); return; }
        if (cache.size() > 4096) cache.clear();
        long now = System.currentTimeMillis();
        if (now - secondStart >= 1000) { culledLastSecond = culledCounter; culledCounter = 0; secondStart = now; }
    }

    /** Called after vanilla decided the entity is inside the frustum. Returns true to skip rendering. */
    public boolean hide(Entity e, double camX, double camY, double camZ) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || e == mc.player || e == mc.getCameraEntity()) return false;
        if (dev.krivetka.client.ClientControl.destructed()) return false;
        if (e.hasPassenger(mc.player) || e.isGlowing() || dev.krivetka.client.module.utility.FakePlayerModule.isFake(e)) return false;
        double dx = e.getX() - camX, dy = e.getY() - camY, dz = e.getZ() - camZ;
        double d2 = dx * dx + dy * dy + dz * dz;
        if (decorations.on() && (e instanceof ItemFrameEntity || e instanceof ArmorStandEntity || e instanceof PaintingEntity)) {
            double dd = decoDistance.get();
            if (d2 > dd * dd) { culledCounter++; return true; }
        }
        if (!occlusion.on()) return false;
        double md = minDistance.get();
        if (d2 < md * md) return false;
        if (e instanceof PlayerEntity && !players.on()) return false;
        long tick = mc.world.getTime();
        long[] c = cache.get(e.getId());
        if (c != null && tick - c[0] < interval.i()) { if (c[1] == 0) culledCounter++; return c[1] == 0; }
        long fs = System.nanoTime() / 8_000_000L;
        if (frameStamp != fs) { frameStamp = fs; usedBudget = 0; }
        if (usedBudget >= budget.i()) return c != null && c[1] == 0;
        usedBudget++;
        boolean visible = visible(mc, e, new Vec3d(camX, camY, camZ));
        checks++;
        cache.put(e.getId(), new long[]{tick, visible ? 1 : 0});
        if (!visible) culledCounter++;
        return !visible;
    }

    private static boolean visible(MinecraftClient mc, Entity e, Vec3d cam) {
        var box = e.getBoundingBox();
        double cx = (box.minX + box.maxX) / 2, cz = (box.minZ + box.maxZ) / 2;
        Vec3d[] pts = {
            new Vec3d(cx, box.maxY - 0.05, cz), new Vec3d(cx, (box.minY + box.maxY) / 2, cz), new Vec3d(cx, box.minY + 0.1, cz),
            new Vec3d(box.minX, box.maxY - 0.05, box.minZ), new Vec3d(box.maxX, box.maxY - 0.05, box.maxZ)
        };
        for (Vec3d p : pts) {
            HitResult hit = mc.world.raycast(new RaycastContext(cam, p, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit.getType() == HitResult.Type.MISS || hit.getPos().squaredDistanceTo(p) < 0.04) return true;
        }
        return false;
    }

    /** Test hook: forget cached results. */
    public void resetCache() { cache.clear(); }
}
