package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.FxParticles;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Autumn: dry leaves fall, tumble, roll along the ground and whirl in vortices.
 * "Particles" can be switched from leaves to shrimps (krivetki). Client-side only.
 */
public final class AutumnModule extends Module implements WorldFx.Renderer {
    public static AutumnModule INSTANCE;

    private static final String[] SHAPES = {"leaf", "leaf_maple", "leaf_oak", "leaf_birch"};
    private static final int[] LEAF_COLORS = {0xD9531E, 0xE8892B, 0xF2B632, 0xB22A1E, 0x8C5A2B, 0xC7461B};
    private static final int[] SHRIMP_COLORS = {0xFF7A5C, 0xFF9E80, 0xFF5E4D, 0xFFB199, 0xFF8A65};

    public final ModeSetting particle = mode("particle", "Particles", "What falls from the sky: leaves or shrimps", "Leaves", "Leaves", "Shrimps");
    public final NumberSetting amount = num("amount", "Amount", "Number of leaves in the air", 1400, 100, 2400, 50);
    public final NumberSetting groundLeaves = num("ground_leaves", "Ground leaves", "Number of leaves lying on the ground", 300, 0, 1000, 25);
    public final NumberSetting swirls = num("swirls", "Vortices", "How often whirlwinds pick the leaves up", 50, 0, 100, 5, "%");
    public final NumberSetting cobwebs = num("cobwebs", "Cobwebs", "Floating spider-silk threads", 40, 0, 150, 5);
    public final NumberSetting size = num("size", "Leaf size", "Size of leaves", 1.0, 0.3, 3.0, 0.1);
    public final NumberSetting speed = num("speed", "Speed", "Fall and wind speed", 1.0, 0.2, 3.0, 0.1);
    public final NumberSetting lieTime = num("lie_time", "Lying time", "How long leaves stay on the ground", 1.0, 0.2, 4.0, 0.1);
    public final NumberSetting clearance = num("clearance", "Clearance", "Opacity of the particles", 1.0, 0.2, 1.0, 0.05);
    public final BoolSetting shapes = bool("shapes", "Leaf shapes", "Mix maple, oak and birch leaves", true).visibleWhen(() -> particle.is("Leaves"));

    private static final class P {
        double x, y, z, px, py, pz, vx, vy, vz;
        float rot, prevRot, spin, size, phase;
        int age, life, color, lie;       // lie > 0: lying on the ground, counts down
        String tex;
        boolean ground;
    }

    private static final class Vortex {
        double x, z; int age, life; float radius, power;
    }

    private static final class Web {
        double x, y, z, px, py, pz, vx, vz; float len, yaw, phase; int age, life;
    }

    private final List<P> air = new ArrayList<>();
    private final List<P> floor = new ArrayList<>();
    private final List<Vortex> vortices = new ArrayList<>();
    private final List<Web> webs = new ArrayList<>();
    private final List<String> texBuf = new ArrayList<>(8);
    private static final int AIR_RADIUS = 20;

    public AutumnModule() {
        super("autumn", "Autumn", "Dry autumn leaves fall, tumble, roll along the ground and whirl in vortices", Category.PARTICLES, false);
        INSTANCE = this;
    }

    /** Colour for the animated preview in the menu. */
    public static int previewColor(int i, boolean shrimp) {
        int[] pal = shrimp ? SHRIMP_COLORS : LEAF_COLORS;
        return 0xFF000000 | pal[Math.floorMod(i, pal.length)];
    }
    public static String previewTexture(int i, boolean shrimp, boolean shapes) {
        return shrimp ? "shrimp" : shapes ? SHAPES[Math.floorMod(i, SHAPES.length)] : "leaf";
    }

    private boolean shrimps() { return particle.is("Shrimps"); }

    private static boolean skyOpen(ClientWorld w, int x, int y, int z) {
        return w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) <= y + 1;
    }

    private P make(double x, double y, double z) {
        var r = FxParticles.rnd();
        P p = new P();
        p.x = p.px = x; p.y = p.py = y; p.z = p.pz = z;
        p.rot = p.prevRot = r.nextFloat() * 6.2832f;
        p.spin = (r.nextFloat() - 0.5f) * 0.25f;
        p.phase = r.nextFloat() * 6.2832f;
        p.size = 0.16f * size.f() * (0.7f + r.nextFloat() * 0.7f);
        int[] pal = shrimps() ? SHRIMP_COLORS : LEAF_COLORS;
        p.color = pal[r.nextInt(pal.length)];
        p.tex = shrimps() ? "shrimp" : (shapes.on() ? SHAPES[r.nextInt(SHAPES.length)] : "leaf");
        p.life = 1200;
        return p;
    }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.isPaused()) return;
        ClientWorld w = mc.world;
        var r = FxParticles.rnd();
        var pl = mc.player;
        double k = speed.get();
        double t = w.getTime() * 0.02;
        // slowly changing global wind
        double windX = (Math.sin(t * 0.7) * 0.6 + 0.4) * 0.025 * k, windZ = Math.cos(t * 0.5) * 0.012 * k;
        double gust = Math.max(0, Math.sin(t * 1.3 + 1.7));  // 0..1

        tickVortices(pl.getX(), pl.getZ(), r);

        // ---- spawn falling leaves up to the target amount
        int target = amount.i();
        int deficit = target - air.size();
        int spawn = Math.min(60, deficit > 0 ? Math.max(1, deficit / 25) : 0);
        for (int i = 0; i < spawn; i++) {
            double x = pl.getX() + (r.nextDouble() * 2 - 1) * AIR_RADIUS - windX * 120;
            double z = pl.getZ() + (r.nextDouble() * 2 - 1) * AIR_RADIUS - windZ * 120;
            double y = pl.getY() + 4 + r.nextDouble() * 14;
            if (!skyOpen(w, MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z))) continue;
            P p = make(x, y, z);
            p.vx = windX; p.vz = windZ; p.vy = -0.02;
            air.add(p);
        }

        // ---- air physics
        for (int i = air.size() - 1; i >= 0; i--) {
            P p = air.get(i);
            p.px = p.x; p.py = p.y; p.pz = p.z; p.prevRot = p.rot;
            p.age++;
            double dxp = p.x - pl.getX(), dzp = p.z - pl.getZ();
            if (dxp * dxp + dzp * dzp > (AIR_RADIUS + 6) * (AIR_RADIUS + 6) || p.age > p.life) { air.remove(i); continue; }
            // flutter: side sway and lift while the leaf "glides"
            double flutter = Math.sin(p.age * 0.18 + p.phase);
            p.vx += (windX * (1 + gust) - p.vx) * 0.04 + Math.cos(p.age * 0.11 + p.phase) * 0.0016 * k;
            p.vz += (windZ * (1 + gust) - p.vz) * 0.04 + flutter * 0.0016 * k;
            double fall = -(0.028 + 0.012 * (0.5 + 0.5 * Math.sin(p.age * 0.25 + p.phase))) * k;
            p.vy += (fall - p.vy) * 0.08;
            applyVortices(p, k);
            p.rot += p.spin * (float) (0.6 + Math.abs(flutter));
            p.x += p.vx; p.y += p.vy; p.z += p.vz;
            int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(p.x), MathHelper.floor(p.z));
            if (p.y < top - 0.6) { air.remove(i); continue; }               // drifted under a roof / canopy
            if (p.y <= top + 0.03) {                                         // landed
                air.remove(i);
                if (floor.size() >= groundLeaves.i() || groundLeaves.i() == 0) continue;
                p.y = p.py = top + 0.015 + r.nextFloat() * 0.01;
                p.vx = p.vz = 0; p.vy = 0;
                p.ground = true;
                p.lie = (int) (200 + r.nextInt(500) * lieTime.f());
                p.life = p.lie;
                floor.add(p);
            }
        }

        // ---- ground leaves: lie, roll in gusts, get lifted by vortices, fade
        int maxGround = groundLeaves.i();
        for (int i = floor.size() - 1; i >= 0; i--) {
            P p = floor.get(i);
            p.px = p.x; p.py = p.y; p.pz = p.z; p.prevRot = p.rot;
            double dxp = p.x - pl.getX(), dzp = p.z - pl.getZ();
            if (dxp * dxp + dzp * dzp > (AIR_RADIUS + 8) * (AIR_RADIUS + 8) || --p.lie <= 0 || floor.size() > maxGround) { floor.remove(i); continue; }
            // lifted by a nearby vortex
            boolean lifted = false;
            for (Vortex v : vortices) {
                double dx = p.x - v.x, dz = p.z - v.z, d2 = dx * dx + dz * dz;
                if (d2 < v.radius * v.radius * 0.5 && r.nextFloat() < 0.08f * v.power) { lifted = true; break; }
            }
            if (lifted) {
                floor.remove(i);
                p.ground = false; p.vy = 0.05 + r.nextDouble() * 0.05; p.vx = p.vz = 0; p.age = 0; p.life = 1200;
                p.spin = (r.nextFloat() - 0.5f) * 0.4f;
                air.add(p);
                continue;
            }
            // roll along the ground in a gust
            if (gust > 0.55 && r.nextFloat() < 0.06f * gust * k) {
                double nx = p.x + windX * 6 + (r.nextDouble() - 0.5) * 0.1, nz = p.z + windZ * 6 + (r.nextDouble() - 0.5) * 0.1;
                int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(nx), MathHelper.floor(nz));
                if (Math.abs(top - p.y) <= 1.1) { p.x = nx; p.z = nz; p.y = top + 0.015; p.rot += 0.35f; }
            }
        }
        // top the ground carpet up from the air layer even if it was thin at the start
        // ---- cobwebs
        tickWebs(pl.getX(), pl.getY(), pl.getZ(), r, windX, windZ);
    }

    private void tickVortices(double cx, double cz, net.minecraft.util.math.random.Random r) {
        for (int i = vortices.size() - 1; i >= 0; i--) {
            Vortex v = vortices.get(i);
            if (++v.age > v.life) vortices.remove(i);
        }
        float s = swirls.f() / 100f;
        int maxV = Math.round(4 * s);
        if (vortices.size() < maxV && r.nextFloat() < 0.012f + 0.03f * s) {
            Vortex v = new Vortex();
            double a = r.nextDouble() * Math.PI * 2, d = 4 + r.nextDouble() * 14;
            v.x = cx + Math.cos(a) * d; v.z = cz + Math.sin(a) * d;
            v.life = 100 + r.nextInt(160); v.radius = 3.5f + r.nextFloat() * 3.5f; v.power = 0.6f + 0.8f * s;
            vortices.add(v);
        }
    }

    private void applyVortices(P p, double k) {
        for (Vortex v : vortices) {
            double dx = p.x - v.x, dz = p.z - v.z, d2 = dx * dx + dz * dz, rr = v.radius * v.radius;
            if (d2 > rr || d2 < 1e-4) continue;
            double d = Math.sqrt(d2), f = (1 - d / v.radius);
            double fade = Math.min(1.0, Math.min(v.age / 20.0, (v.life - v.age) / 20.0));
            double tang = 0.045 * f * v.power * fade * k;
            p.vx += (-dz / d) * tang - (dx / d) * tang * 0.35;       // swirl + slight pull inward
            p.vz += (dx / d) * tang - (dz / d) * tang * 0.35;
            p.vy += 0.006 * f * v.power * fade * k;                  // lift
            p.spin += 0.01f * (float) f;
        }
    }

    private void tickWebs(double px, double py, double pz, net.minecraft.util.math.random.Random r, double windX, double windZ) {
        int target = cobwebs.i();
        for (int i = webs.size() - 1; i >= 0; i--) {
            Web q = webs.get(i);
            q.px = q.x; q.py = q.y; q.pz = q.z;
            double dx = q.x - px, dz = q.z - pz;
            if (++q.age > q.life || dx * dx + dz * dz > 26 * 26 || webs.size() > target) { webs.remove(i); continue; }
            q.x += q.vx + windX * 0.6; q.z += q.vz + windZ * 0.6;
            q.y += Math.sin(q.age * 0.07 + q.phase) * 0.004 - 0.002;
            q.yaw += 0.004f;
        }
        if (webs.size() < target && r.nextFloat() < 0.5f) {
            Web q = new Web();
            q.x = q.px = px + (r.nextDouble() * 2 - 1) * 18; q.z = q.pz = pz + (r.nextDouble() * 2 - 1) * 18;
            q.y = q.py = py + 0.5 + r.nextDouble() * 6;
            q.vx = (r.nextDouble() - 0.5) * 0.01; q.vz = (r.nextDouble() - 0.5) * 0.01;
            q.len = 0.6f + r.nextFloat() * 1.4f; q.yaw = r.nextFloat() * 6.2832f; q.phase = r.nextFloat() * 6.2832f;
            q.life = 300 + r.nextInt(400);
            webs.add(q);
        }
    }

    @Override public void renderWorld(float td) {
        if (air.isEmpty() && floor.isEmpty() && webs.isEmpty()) return;
        float op = Math.min(1f, clearance.f());
        // --- leaves, grouped by texture so each layer is drawn once
        texBuf.clear();
        for (P p : air) if (!texBuf.contains(p.tex)) texBuf.add(p.tex);
        for (P p : floor) if (!texBuf.contains(p.tex)) texBuf.add(p.tex);
        for (String tex : texBuf) {
            VertexConsumer vc = FxDraw.begin(tex, false);
            for (P p : air) {
                if (!p.tex.equals(tex)) continue;
                float fadeIn = Math.min(1f, p.age / 12f);
                double x = MathHelper.lerp(td, p.px, p.x), y = MathHelper.lerp(td, p.py, p.y), z = MathHelper.lerp(td, p.pz, p.z);
                FxDraw.billboard(vc, x, y, z, p.size, MathHelper.lerp(td, p.prevRot, p.rot),
                        ColorUtil.withAlpha(p.color, Math.round(255 * fadeIn * op)));
            }
            for (P p : floor) {
                if (!p.tex.equals(tex)) continue;
                float fade = Math.min(1f, p.lie / 60f);
                double x = MathHelper.lerp(td, p.px, p.x), y = MathHelper.lerp(td, p.py, p.y), z = MathHelper.lerp(td, p.pz, p.z);
                int c = ColorUtil.withAlpha(darker(p.color, 0.85f), Math.round(255 * fade * op));
                FxDraw.flat(vc, x, y, z, p.size * 0.9f, MathHelper.lerp(td, p.prevRot, p.rot), c);
            }
            FxDraw.end();
        }
        // --- cobwebs: thin, faint, softly glinting threads
        if (!webs.isEmpty()) {
            VertexConsumer vc = FxDraw.begin("white", false);
            for (Web q : webs) {
                float life = Math.min(1f, Math.min(q.age / 40f, (q.life - q.age) / 40f));
                double x = MathHelper.lerp(td, q.px, q.x), y = MathHelper.lerp(td, q.py, q.y), z = MathHelper.lerp(td, q.pz, q.z);
                double dx = Math.cos(q.yaw) * q.len * 0.5, dz = Math.sin(q.yaw) * q.len * 0.5, dy = Math.sin(q.phase) * 0.15;
                int a = Math.round(120 * life * op);
                FxDraw.line(vc, new Vec3d(x - dx, y - dy, z - dz), new Vec3d(x + dx, y + dy, z + dz), 0.006f,
                        ColorUtil.withAlpha(0xF2F2F2, a), ColorUtil.withAlpha(0xF2F2F2, a / 3));
            }
            FxDraw.end();
        }
    }

    private static int darker(int rgb, float k) {
        int r = Math.round(((rgb >> 16) & 255) * k), g = Math.round(((rgb >> 8) & 255) * k), b = Math.round((rgb & 255) * k);
        return (r << 16) | (g << 8) | b;
    }

    @Override protected void onDisable() { air.clear(); floor.clear(); vortices.clear(); webs.clear(); }

    /** Reset when the particle type changes so old sprites do not linger. */
    public void clearAll() { air.clear(); floor.clear(); }
}
