package dev.krivetka.client.module.fx;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.FxParticle;
import dev.krivetka.client.render.fx.FxParticles;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Impact Effects (2.2): death spirits (ghost / angel / shrimp soul), explosions that look different by distance, landing smoke after
 * long falls and optional shrimp particles on hits, crits, deaths and block breaking. Purely visual and client-side.
 */
public final class ImpactFxModule extends Module implements GameEvents.Listener, WorldFx.Renderer, Overlays.Overlay {
    public static ImpactFxModule INSTANCE;
    public final ModeSetting death = mode("death", "Death effect", "What rises from a dying entity", "Angel", "Off", "Ghost", "Angel", "Shrimp soul");
    public final ModeSetting deathWho = mode("death_who", "Death effect for", "", "My kills", "My kills", "Players", "All deaths").visibleWhen(() -> !death.is("Off"));
    public final NumberSetting deathSize = num("death_size", "Spirit size", "", 1, 0.5, 2, 0.05, "x").visibleWhen(() -> !death.is("Off"));
    public final ModeSetting deathColor = mode("death_color", "Spirit colour", "", "White", "White", "Theme", "Rainbow", "Custom").visibleWhen(() -> !death.is("Off"));
    public final ColorSetting deathCustom = color("death_custom", "Custom colour", "", 0xFFBFE8FF).visibleWhen(() -> deathColor.is("Custom"));
    public final BoolSetting explosions = bool("explosions", "Explosion effects", "Shockwave, flash and smoke on explosions - stronger when close", true);
    public final ModeSetting explosionStyle = mode("explosion_style", "Explosion style", "", "Shockwave", "Shockwave", "Fireball", "Shrimp").visibleWhen(explosions::on);
    public final BoolSetting flash = bool("flash", "Screen flash when close", "", true).visibleWhen(explosions::on);
    public final NumberSetting explosionScale = num("explosion_scale", "Explosion size", "", 1, 0.3, 2, 0.05, "x").visibleWhen(explosions::on);
    public final BoolSetting fallSmoke = bool("fall_smoke", "Landing smoke", "A puff of dust when someone lands after a long fall", true);
    public final NumberSetting minFall = num("min_fall", "Minimum fall height", "", 4, 2, 30, 1, " blocks").visibleWhen(fallSmoke::on);
    public final ModeSetting fallWho = mode("fall_who", "Landing smoke for", "", "All players", "Me", "All players").visibleWhen(fallSmoke::on);
    public final BoolSetting shrimpHit = bool("shrimp_hit", "Shrimps on hit", "Tiny shrimps fly out when you hit something", false);
    public final BoolSetting shrimpCrit = bool("shrimp_crit", "Shrimps on critical hit", "", true);
    public final BoolSetting shrimpDeath = bool("shrimp_death", "Shrimps on death", "", false);
    public final BoolSetting shrimpBreak = bool("shrimp_break", "Shrimps on block break", "", false);

    private static final Random RND = new Random();
    private record Spirit(Vec3d at, String kind, int color, float size, long t) {}
    private record Blast(Vec3d at, float radius, double dist, long t) {}
    private final List<Spirit> spirits = new ArrayList<>();
    private final List<Blast> blasts = new ArrayList<>();
    private final Map<Integer, Double> peak = new HashMap<>();
    private float flashA;
    public int spawnedSpirits, spawnedBlasts, spawnedSmoke;

    public ImpactFxModule() {
        super("impact_fx", "Impact Effects", "Ghost / angel death spirits, distance-aware explosions, landing smoke and shrimp particles", Category.WORLD, false);
        INSTANCE = this;
    }

    @Override protected void onDisable() { spirits.clear(); blasts.clear(); peak.clear(); flashA = 0; }

    private int spiritColor(int i) {
        return switch (deathColor.get()) {
            case "Theme" -> FxColor.get("Theme", 0, i / 6f);
            case "Rainbow" -> FxColor.get("Rainbow", 0, i / 6f);
            case "Custom" -> deathCustom.argb() | 0xFF000000;
            default -> 0xFFFFFFFF;
        };
    }

    // ------------------------------------------------------------------ events
    @Override public void onEntityDeath(LivingEntity e, boolean byMe) {
        boolean who = switch (deathWho.get()) { case "My kills" -> byMe; case "Players" -> e instanceof PlayerEntity; default -> true; };
        if (!death.is("Off") && who) spawnSpirit(e.getEntityPos().add(0, e.getHeight() * 0.5, 0), death.get(), Math.max(0.6f, e.getHeight() / 1.8f));
        if (shrimpDeath.on()) shrimps(e.getEntityPos().add(0, e.getHeight() * 0.6, 0), 14, 0.18f);
    }

    /** Public for tests / previews. */
    public void spawnSpirit(Vec3d at, String kind, float scale) {
        spirits.add(new Spirit(at, kind, spiritColor(spirits.size()), scale * deathSize.f(), System.currentTimeMillis()));
        spawnedSpirits++;
        if (spirits.size() > 24) spirits.remove(0);
        for (int i = 0; i < 10; i++)
            FxParticles.add(new FxParticle("twinkle", at.x + RND.nextGaussian() * 0.3, at.y + RND.nextGaussian() * 0.4, at.z + RND.nextGaussian() * 0.3, 0, 0.03 + RND.nextFloat() * 0.03, 0, 30, 0.08f, spiritColor(i)).physics(0, 0.95f, false));
    }

    @Override public void onAttack(Entity target) { if (shrimpHit.on()) shrimps(target.getEntityPos().add(0, target.getHeight() * 0.6, 0), 5, 0.12f); }
    @Override public void onCrit(Entity target) { if (shrimpCrit.on()) shrimps(target.getEntityPos().add(0, target.getHeight() * 0.7, 0), 9, 0.16f); }
    @Override public void onBlockBroken(BlockPos pos, BlockState state) { if (shrimpBreak.on()) shrimps(Vec3d.ofCenter(pos), 7, 0.12f); }

    public void shrimps(Vec3d at, int n, float speed) {
        for (int i = 0; i < n; i++) {
            double th = RND.nextDouble() * Math.PI * 2, sp = speed * (0.5 + RND.nextDouble() * 0.7);
            FxParticle p = new FxParticle("shrimp", at.x, at.y, at.z, Math.cos(th) * sp, 0.08 + RND.nextDouble() * speed, Math.sin(th) * sp, 26 + RND.nextInt(12), 0.13f + RND.nextFloat() * 0.06f,
                    ColorUtil.lerp(0xFFFF8A5B, 0xFFE0203A, RND.nextFloat()));
            p.physics(0.02f, 0.95f, true).spin((RND.nextFloat() - 0.5f) * 0.4f).additive(false);
            FxParticles.add(p);
        }
    }

    @Override public void onExplosion(Vec3d c, float radius) {
        if (!explosions.on()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        double d = mc.player == null ? 0 : mc.player.getEntityPos().distanceTo(c);
        explode(c, radius, d);
    }

    /** Spawns an explosion effect (public for tests). Near: flash + big shockwave + debris; medium: ring + smoke; far: glow + smoke column. */
    public void explode(Vec3d c, float radius, double dist) {
        float s = Math.max(0.5f, radius / 4f) * explosionScale.f();
        blasts.add(new Blast(c, s, dist, System.currentTimeMillis()));
        spawnedBlasts++;
        if (blasts.size() > 16) blasts.remove(0);
        int tier = dist < 10 ? 0 : dist < 40 ? 1 : 2;
        boolean shrimp = explosionStyle.is("Shrimp"), fire = explosionStyle.is("Fireball");
        int smoke = tier == 0 ? 26 : tier == 1 ? 18 : 10;
        for (int i = 0; i < smoke; i++) {
            double th = RND.nextDouble() * Math.PI * 2, sp = (0.05 + RND.nextDouble() * 0.12) * s;
            int grey = 0xFF000000 | (0x5A + RND.nextInt(0x40)) * 0x010101;
            FxParticles.add(new FxParticle("smoke", c.x, c.y + 0.3, c.z, Math.cos(th) * sp, 0.03 + RND.nextDouble() * 0.06 * s + (tier == 2 ? 0.05 : 0), Math.sin(th) * sp, 50 + RND.nextInt(30),
                    (0.6f + RND.nextFloat() * 0.6f) * s * (tier == 2 ? 1.4f : 1f), grey).physics(-0.002f, 0.94f, false).spin((RND.nextFloat() - 0.5f) * 0.05f).additive(false).shrink(false));
        }
        if (tier < 2) {
            int n = tier == 0 ? 34 : 16;
            for (int i = 0; i < n; i++) {
                double th = RND.nextDouble() * Math.PI * 2, ph = Math.acos(2 * RND.nextDouble() - 1), sp = (0.2 + RND.nextDouble() * 0.35) * s;
                String tex = shrimp && i % 2 == 0 ? "shrimp" : fire ? "flame" : "spark";
                int col = shrimp ? ColorUtil.lerp(0xFFFF8A5B, 0xFFFFD23F, RND.nextFloat()) : ColorUtil.lerp(0xFFFFE08A, 0xFFFF5A1F, RND.nextFloat());
                FxParticles.add(new FxParticle(tex, c.x, c.y + 0.5, c.z, Math.sin(ph) * Math.cos(th) * sp, Math.abs(Math.cos(ph)) * sp, Math.sin(ph) * Math.sin(th) * sp, 18 + RND.nextInt(16),
                        tex.equals("shrimp") ? 0.18f : 0.1f + RND.nextFloat() * 0.08f, col).physics(0.025f, 0.93f, true).additive(!tex.equals("shrimp")));
            }
        }
        if (tier == 0 && flash.on()) flashA = Math.min(0.75f, flashA + (float) (0.75 * (1 - dist / 10.0)) * Math.min(1, s));
    }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || !fallSmoke.on()) { peak.clear(); return; }
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (fallWho.is("Me") && p != mc.player) continue;
            if (p.squaredDistanceTo(mc.player) > 64 * 64) continue;
            int id = p.getId();
            double y = p.getY();
            if (!p.isOnGround() && !p.isTouchingWater() && !p.getAbilities().flying && !p.isGliding()) {
                Double pk = peak.get(id);
                if (pk == null || y > pk) peak.put(id, y);
            } else {
                Double pk = peak.remove(id);
                if (pk != null && p.isOnGround() && pk - y >= minFall.get()) landingSmoke(p.getEntityPos(), (float) (pk - y));
            }
        }
        peak.keySet().removeIf(id -> mc.world.getEntityById(id) == null);
    }

    /** Landing dust ring (public for tests). */
    public void landingSmoke(Vec3d at, float height) {
        spawnedSmoke++;
        float k = Math.min(3f, 0.6f + height / 10f);
        int n = Math.round(14 * k);
        for (int i = 0; i < n; i++) {
            double th = i * Math.PI * 2 / n + RND.nextDouble() * 0.3, sp = (0.08 + RND.nextDouble() * 0.06) * k;
            int grey = 0xFF000000 | (0x9A + RND.nextInt(0x30)) * 0x010101;
            FxParticles.add(new FxParticle("smoke", at.x + Math.cos(th) * 0.3, at.y + 0.1, at.z + Math.sin(th) * 0.3, Math.cos(th) * sp, 0.015 + RND.nextDouble() * 0.02, Math.sin(th) * sp,
                    28 + RND.nextInt(16), (0.35f + RND.nextFloat() * 0.3f) * Math.min(2f, k), grey).physics(-0.001f, 0.9f, false).additive(false).shrink(false).spin((RND.nextFloat() - 0.5f) * 0.1f));
        }
        blasts.add(new Blast(at, -k, 0, System.currentTimeMillis()));
    }

    // ------------------------------------------------------------------ rendering
    @Override public void renderWorld(float td) {
        long now = System.currentTimeMillis();
        spirits.removeIf(s -> now - s.t > 2600);
        blasts.removeIf(b -> now - b.t > 1400);
        if (spirits.isEmpty() && blasts.isEmpty()) return;
        // spirits
        for (Spirit s : spirits) {
            float p = (now - s.t) / 2600f, a = p < 0.1f ? p / 0.1f : 1 - (p - 0.1f) / 0.9f;
            double rise = (s.kind.equals("Angel") ? 3.2 : 2.2) * (1 - Math.pow(1 - p, 2)) * s.size;
            double wob = Math.sin(p * 12) * 0.12;
            Vec3d o = s.at.add(wob, rise, 0);
            String tex = switch (s.kind) { case "Ghost" -> "ghost"; case "Shrimp soul" -> "shrimp"; default -> "angel"; };
            if (s.kind.equals("Angel")) {
                var beam = FxDraw.begin("beam", true);
                FxDraw.line(beam, s.at.add(0, -0.5, 0), o.add(0, 2.5 * s.size, 0), 0.35f * s.size, ColorUtil.withAlpha(s.color, (int) (90 * a)), ColorUtil.withAlpha(s.color, 0));
                FxDraw.end();
            }
            var glow = FxDraw.begin("bloom", true);
            FxDraw.billboard(glow, o.x, o.y, o.z, 1.3f * s.size, 0, ColorUtil.withAlpha(s.color, (int) (110 * a)));
            FxDraw.end();
            var vc = FxDraw.begin(tex, false);
            float flap = s.kind.equals("Angel") ? (float) (1 + Math.sin(p * 30) * 0.04) : 1;
            FxDraw.billboard(vc, o.x, o.y, o.z, (s.kind.equals("Shrimp soul") ? 0.45f : 0.75f) * s.size * flap, (float) (wob * 0.6), ColorUtil.withAlpha(s.color, (int) (235 * a)));
            FxDraw.end();
            if (s.kind.equals("Angel")) {
                var ring = FxDraw.begin("ring_glow", true);
                FxDraw.flat(ring, o.x, o.y + 0.85 * s.size, o.z, 0.32f * s.size, p * 4, ColorUtil.withAlpha(0xFFFFE6A0, (int) (220 * a)));
                FxDraw.end();
            }
        }
        // blasts and landing rings
        for (Blast b : blasts) {
            float p = (now - b.t) / (b.radius < 0 ? 700f : 1400f);
            if (p > 1) continue;
            if (b.radius < 0) {
                float k = -b.radius;
                var vc = FxDraw.begin("ring", false);
                FxDraw.flat(vc, b.at.x, b.at.y + 0.03, b.at.z, (0.4f + p * 1.6f) * k, 0, ColorUtil.withAlpha(0xFFD8D0C0, (int) (150 * (1 - p))));
                FxDraw.end();
                continue;
            }
            int tier = b.dist < 10 ? 0 : b.dist < 40 ? 1 : 2;
            float s = b.radius;
            boolean shrimp = explosionStyle.is("Shrimp");
            int core = shrimp ? 0xFFFF8A5B : explosionStyle.is("Fireball") ? 0xFFFF7A2A : 0xFFFFE6B0;
            var glow = FxDraw.begin("bloom", true);
            float fa = (float) Math.pow(1 - p, 2.5);
            FxDraw.billboard(glow, b.at.x, b.at.y + 0.5, b.at.z, (tier == 2 ? 3.5f : 2.5f) * s * (0.6f + p), 0, ColorUtil.withAlpha(core, (int) (230 * fa)));
            FxDraw.end();
            if (tier < 2) {
                var ring = FxDraw.begin("ring_glow", true);
                FxDraw.flat(ring, b.at.x, b.at.y + 0.1, b.at.z, (0.5f + p * (tier == 0 ? 7 : 5)) * s, 0, ColorUtil.withAlpha(core, (int) (200 * (1 - p))));
                if (tier == 0) FxDraw.flat(ring, b.at.x, b.at.y + 0.12, b.at.z, (0.3f + p * 4) * s, 0, ColorUtil.withAlpha(0xFFFFFFFF, (int) (160 * (1 - p))));
                FxDraw.end();
                if (tier == 0) {
                    var wall = FxDraw.begin("white", true);
                    FxDraw.wall(wall, b.at.x, b.at.y, b.at.y + 1.2 * s * (1 - p), b.at.z, (0.5f + p * 6) * s, 32, 0, i -> ColorUtil.withAlpha(core, (int) (120 * (1 - p))), 1f);
                    FxDraw.end();
                }
            }
        }
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        if (flashA <= 0.003f) { flashA = 0; return; }
        ctx.fill(0, 0, sw, sh, ColorUtil.withAlpha(explosionStyle.is("Shrimp") ? 0xFFFFC8A8 : 0xFFFFF4E0, (int) (255 * flashA)));
        flashA *= 0.9f;
    }

    public int activeEffects() { return spirits.size() + blasts.size(); }
    public float flash() { return flashA; }
}
