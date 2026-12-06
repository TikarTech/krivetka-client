package dev.krivetka.client.render.fx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** Custom particle engine: bouncing, glowing sprites that look nothing like vanilla particles. */
public final class FxParticles {
    private FxParticles() {}
    public static final int MAX = 2500;
    private static final List<FxParticle> LIST = new ArrayList<>();
    private static final Random RND = Random.create();
    /** Total particles ever spawned (tests). */
    public static int spawned;

    public static Random rnd() { return RND; }
    public static int count() { return LIST.size(); }
    public static void clear() { LIST.clear(); }

    public static FxParticle add(FxParticle p) {
        int cap = dev.krivetka.client.module.ui.PerformanceModule.particleCap(MAX); while (LIST.size() >= cap && !LIST.isEmpty()) LIST.remove(0);
        LIST.add(p);
        spawned++;
        return p;
    }

    /** Texture name for a style ("Orbs", "Stars", ...); "Mixed" picks randomly. */
    public static String texture(String style) {
        return switch (style) {
            case "Stars" -> "star";
            case "Hearts" -> "heart";
            case "Sparks" -> "spark";
            case "Snow" -> "snow";
            case "Bloom" -> "bloom";
            case "Mixed" -> switch (RND.nextInt(5)) { case 0 -> "star"; case 1 -> "heart"; case 2 -> "spark"; case 3 -> "snow"; default -> "orb"; };
            default -> "orb";
        };
    }

    static void tick(World world) {
        for (int i = LIST.size() - 1; i >= 0; i--) {
            FxParticle p = LIST.get(i);
            p.px = p.x; p.py = p.y; p.pz = p.z; p.prevRot = p.rot;
            if (++p.age >= p.life) { LIST.remove(i); continue; }
            p.vy -= p.gravity;
            if (p.wander > 0) {
                p.vx += (RND.nextFloat() - 0.5f) * p.wander;
                p.vy += (RND.nextFloat() - 0.5f) * p.wander * 0.5f;
                p.vz += (RND.nextFloat() - 0.5f) * p.wander;
            }
            p.vx *= p.drag; p.vy *= p.drag; p.vz *= p.drag;
            p.rot += p.spin;
            if (p.collide && world != null) {
                if (solid(world, p.x + p.vx, p.y, p.z)) p.vx = -p.vx * 0.45;
                if (solid(world, p.x, p.y + p.vy, p.z)) {
                    p.vy = -p.vy * 0.45;
                    p.vx *= 0.75; p.vz *= 0.75;
                    if (Math.abs(p.vy) < 0.02) p.vy = 0;
                }
                if (solid(world, p.x, p.y, p.z + p.vz)) p.vz = -p.vz * 0.45;
            }
            p.x += p.vx; p.y += p.vy; p.z += p.vz;
        }
    }

    private static boolean solid(World w, double x, double y, double z) {
        BlockPos bp = BlockPos.ofFloored(x, y, z);
        if (!w.isChunkLoaded(bp)) return false;
        VoxelShape s = w.getBlockState(bp).getCollisionShape(w, bp);
        if (s.isEmpty()) return false;
        double lx = x - bp.getX(), ly = y - bp.getY(), lz = z - bp.getZ();
        for (var box : s.getBoundingBoxes()) {
            if (lx >= box.minX && lx <= box.maxX && ly >= box.minY && ly <= box.maxY && lz >= box.minZ && lz <= box.maxZ) return true;
        }
        return false;
    }

    static void render(float td) {
        if (LIST.isEmpty()) return;
        // group by texture + blend so each layer is drawn once
        // pass 1: every particle's sprite with normal alpha blending (keeps colours visible on bright backgrounds)
        // pass 2: additive bloom halo for glowing particles
        List<String> keys = new ArrayList<>(6);
        boolean anyGlow = false;
        for (FxParticle p : LIST) { if (!keys.contains(p.texture)) keys.add(p.texture); anyGlow |= p.additive; }
        if (anyGlow) keys.add("+bloom");
        for (String k : keys) {
            boolean halo = k.equals("+bloom");
            String tex = halo ? "bloom" : k;
            VertexConsumer vc = FxDraw.begin(tex, halo);
            for (FxParticle p : LIST) {
                if (halo ? !p.additive : !p.texture.equals(tex)) continue;
                float lifeT = (p.age + td) / p.life;
                float fadeIn = Math.min(1f, (p.age + td) / 3f);
                float a = fadeIn * (1f - lifeT * lifeT);
                float size = p.shrink ? p.size * (1f - 0.55f * lifeT) : p.size;
                int c = dev.krivetka.client.util.ColorUtil.mulAlpha(p.color, a);
                double x = MathHelper.lerp(td, p.px, p.x), y = MathHelper.lerp(td, p.py, p.y), z = MathHelper.lerp(td, p.pz, p.z);
                if (halo) {
                    if (!p.texture.equals("bloom")) FxDraw.billboard(vc, x, y, z, size * 1.9f, 0, dev.krivetka.client.util.ColorUtil.mulAlpha(p.color, a * 0.45f));
                } else {
                    FxDraw.billboard(vc, x, y, z, size, MathHelper.lerp(td, p.prevRot, p.rot), c);
                }
            }
            FxDraw.end();
        }
    }

    /** Spherical burst helper. */
    public static void burst(double x, double y, double z, int count, String style, float speed, float size, int life,
                             boolean physics, boolean additive, java.util.function.IntUnaryOperator colorFor) {
        MinecraftClient mc = MinecraftClient.getInstance();
        for (int i = 0; i < count; i++) {
            double th = RND.nextDouble() * Math.PI * 2, ph = Math.acos(2 * RND.nextDouble() - 1);
            double sp = speed * (0.4 + RND.nextDouble() * 0.8);
            double vx = Math.sin(ph) * Math.cos(th) * sp, vy = Math.cos(ph) * sp * 0.8 + speed * 0.35, vz = Math.sin(ph) * Math.sin(th) * sp;
            FxParticle p = new FxParticle(texture(style), x, y, z, vx, vy, vz, Math.round(life * (0.7f + RND.nextFloat() * 0.6f)),
                    size * (0.7f + RND.nextFloat() * 0.6f), colorFor.applyAsInt(i));
            p.physics(physics ? 0.012f : 0f, physics ? 0.95f : 0.9f, physics && mc.world != null);
            p.spin((RND.nextFloat() - 0.5f) * 0.3f).additive(additive);
            add(p);
        }
    }
}
