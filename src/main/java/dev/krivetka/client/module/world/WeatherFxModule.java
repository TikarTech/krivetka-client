package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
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
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.Biome;

/**
 * Weather FX: Better Rain (dense streaks, splashes, darker mood), Snowfall / Blizzard with snow that really piles up
 * on the blocks around you and melts away with dripping water when the snow stops. Client-side only.
 */
public final class WeatherFxModule extends Module implements WorldFx.Renderer, Overlays.Overlay {
    public static WeatherFxModule INSTANCE;
    public final ModeSetting rain = mode("rain", "Rain", "Rain style", "Better Rain", "Vanilla", "Better Rain", "Storm");
    public final NumberSetting rainAmount = num("rain_amount", "Rain amount", "Number of extra rain streaks", 60, 10, 100, 5, "%").visibleWhen(() -> !rain.is("Vanilla"));
    public final ColorSetting rainColor = colorA("rain_color", "Rain colour", "Colour of the rain streaks", 0xB0A8C8FF).visibleWhen(() -> !rain.is("Vanilla"));
    public final BoolSetting splashes = bool("splashes", "Splashes", "Rings and droplets where rain hits the ground", true).visibleWhen(() -> !rain.is("Vanilla"));
    public final ModeSetting snow = mode("snow", "Snow", "Snow style", "Snowfall", "Vanilla", "Snowfall", "Blizzard");
    public final ModeSetting when = mode("when", "Snow when", "When the snow effects run", "Snowy weather", "Snowy weather", "Any rain", "Always");
    public final NumberSetting snowAmount = num("snow_amount", "Snow amount", "Number of snowflakes", 50, 10, 100, 5, "%").visibleWhen(() -> !snow.is("Vanilla"));
    public final NumberSetting snowSize = num("snow_size", "Snowflake size", "Size of snowflakes", 0.08, 0.03, 0.25, 0.01).visibleWhen(() -> !snow.is("Vanilla"));
    public final ColorSetting snowColor = color("snow_color", "Snow colour", "Colour of snowflakes and snow cover", 0xFFF4F8FF);
    public final BoolSetting accumulate = bool("accumulate", "Snow covers the ground", "Snow piles up on the blocks around you and melts afterwards", true);
    public final NumberSetting depth = num("depth", "Max snow depth", "Maximum height of the snow cover", 3, 1, 8, 1, "/16").visibleWhen(accumulate::on);
    public final NumberSetting growSpeed = num("grow_speed", "Accumulation speed", "How fast the snow piles up", 1, 0.2, 5, 0.1, "x").visibleWhen(accumulate::on);
    public final NumberSetting meltSpeed = num("melt_speed", "Melting speed", "How fast it melts after snowfall", 1, 0.2, 5, 0.1, "x").visibleWhen(accumulate::on);
    public final NumberSetting coverRadius = num("cover_radius", "Cover radius", "Radius of the snow cover", 14, 6, 28, 1, " b").visibleWhen(accumulate::on);
    public final NumberSetting wind = num("wind", "Wind", "Wind strength", 30, 0, 100, 5, "%");

    private final List<double[]> drops = new ArrayList<>();      // x, y, z, vx, vy, vz, len
    private final List<double[]> rings = new ArrayList<>();      // x, y, z, age
    private final Map<Long, float[]> cover = new HashMap<>();    // column -> {level, surfaceY, light, wet}
    private long lastNs;
    private int scanTick;
    public static int coverColumns;

    public WeatherFxModule() {
        super("weather_fx", "Weather FX", "Better rain, blizzards and snow that piles up on blocks and melts", Category.WORLD, false);
        INSTANCE = this;
    }

    private static float rainLevel(MinecraftClient mc) {
        WeatherModule w = WeatherModule.INSTANCE;
        if (w != null && w.isEnabled()) return w.rain();
        return mc.world == null ? 0 : mc.world.getRainGradient(1f);
    }

    private boolean snowy(MinecraftClient mc, BlockPos at) {
        if (when.is("Always")) return true;
        float r = rainLevel(mc);
        if (r < 0.2f) return false;
        if (when.is("Any rain")) return true;
        Biome b = mc.world.getBiome(at).value();
        return b.getPrecipitation(at, mc.world.getSeaLevel()) == Biome.Precipitation.SNOW;
    }

    public boolean snowingNow() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && !snow.is("Vanilla") && snowy(mc, mc.player.getBlockPos());
    }

    public boolean rainingNow() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && !rain.is("Vanilla") && rainLevel(mc) > 0.2f && !snowy(mc, mc.player.getBlockPos());
    }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.isPaused()) return;
        var r = FxParticles.rnd();
        var p = mc.player;
        boolean snowing = snowingNow();
        double windX = wind.get() / 100.0 * 0.12, windZ = wind.get() / 100.0 * 0.05;
        if (snowing) {
            boolean bliz = snow.is("Blizzard");
            int n = (int) Math.round(snowAmount.get() / 100.0 * (bliz ? 26 : 9));
            for (int i = 0; i < n; i++) {
                double ox = (r.nextDouble() * 2 - 1) * 16, oz = (r.nextDouble() * 2 - 1) * 16;
                double x = p.getX() + ox - windX * 40, z = p.getZ() + oz - windZ * 40;
                double y = p.getY() + 8 + r.nextDouble() * 6;
                if (!skyOpen(mc.world, BlockPos.ofFloored(x, p.getY() + 2, z))) continue;
                float wmul = bliz ? 2.5f : 1f;
                FxParticle f = new FxParticle("snow", x, y, z, windX * wmul, -0.05 - r.nextDouble() * 0.04, windZ * wmul, 170,
                        snowSize.f() * (0.6f + r.nextFloat() * 0.8f), ColorUtil.withAlpha(snowColor.rgb(), 235))
                        .physics(0.0008f, 0.985f, true).spin((r.nextFloat() - 0.5f) * 0.12f).wander(bliz ? 0.02f : 0.006f).shrink(false);
                f.additive(false);
                FxParticles.add(f);
            }
        }
        if (rainingNow()) {
            boolean storm = rain.is("Storm");
            int n = (int) Math.round(rainAmount.get() / 100.0 * (storm ? 70 : 35));
            for (int i = 0; i < n && drops.size() < 2500; i++) {
                double x = p.getX() + (r.nextDouble() * 2 - 1) * 14, z = p.getZ() + (r.nextDouble() * 2 - 1) * 14;
                double y = p.getY() + 10 + r.nextDouble() * 8;
                drops.add(new double[]{x, y, z, windX * (storm ? 3 : 1), -1.1 - r.nextDouble() * 0.5, windZ * (storm ? 3 : 1), 0.6 + r.nextDouble() * 0.7});
            }
        }
        if (accumulate.on()) tickCover(mc, snowing);
    }

    private static boolean skyOpen(ClientWorld w, BlockPos pos) {
        return w.getTopY(Heightmap.Type.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY() + 1;
    }

    private void tickCover(MinecraftClient mc, boolean snowing) {
        ClientWorld w = mc.world;
        BlockPos c = mc.player.getBlockPos();
        int R = coverRadius.i();
        boolean rescan = ++scanTick % 10 == 0;
        float grow = 0.0035f * growSpeed.f() * (snow.is("Blizzard") ? 2f : 1f), melt = 0.004f * meltSpeed.f();
        var rnd = FxParticles.rnd();
        if (snowing || !cover.isEmpty()) {
            for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
                if (dx * dx + dz * dz > R * R) continue;
                int x = c.getX() + dx, z = c.getZ() + dz;
                long key = BlockPos.asLong(x, 0, z);
                float[] col = cover.get(key);
                if (col == null) {
                    if (!snowing) continue;
                    col = new float[]{0, Float.NaN, 1, 0};
                    cover.put(key, col);
                    rescan = true;
                }
                if (rescan || Float.isNaN(col[1])) {
                    int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
                    BlockPos bp = new BlockPos(x, top - 1, z);
                    BlockState st = w.getBlockState(bp);
                    if (!st.getFluidState().isEmpty() || st.isAir()) { col[1] = Float.NaN; col[0] = 0; continue; }
                    var shape = st.getCollisionShape(w, bp);
                    double h = shape.isEmpty() ? 1 : shape.getMax(Direction.Axis.Y);
                    col[1] = (float) (top - 1 + h);
                    BlockPos lp = bp.up();
                    int sky = w.getLightLevel(LightType.SKY, lp) - w.getAmbientDarkness();
                    int block = w.getLightLevel(LightType.BLOCK, lp);
                    col[2] = 0.22f + 0.78f * Math.max(0, Math.max(sky, block)) / 15f;
                }
                // per-column variation so the cover grows unevenly
                float var = 0.6f + 0.8f * (float) (((x * 73856093L ^ z * 19349663L) & 1023) / 1023.0);
                if (snowing) { col[0] = Math.min(1f, col[0] + grow * var); col[3] = Math.max(0, col[3] - 0.01f); }
                else {
                    col[0] -= melt * (1.6f - var * 0.5f);
                    col[3] = Math.min(1, col[3] + 0.02f);
                    if (col[0] > 0.05f && rnd.nextFloat() < 0.004f * meltSpeed.f() && !Float.isNaN(col[1])) {
                        FxParticle d = new FxParticle("orb", x + rnd.nextDouble(), col[1] + col[0] * depth.f() / 16f, z + rnd.nextDouble(), 0, -0.02, 0, 30, 0.035f, 0xC09CC8FF)
                                .physics(0.03f, 0.98f, true);
                        d.additive(false);
                        FxParticles.add(d);
                    }
                }
            }
            cover.entrySet().removeIf(e -> e.getValue()[0] <= 0 && !snowing);
            // forget columns far away
            if (rescan) cover.entrySet().removeIf(e -> { BlockPos b = BlockPos.fromLong(e.getKey()); int ddx = b.getX() - c.getX(), ddz = b.getZ() - c.getZ(); return ddx * ddx + ddz * ddz > (R + 4) * (R + 4); });
        }
        coverColumns = cover.size();
    }

    @Override public void renderWorld(float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.nanoTime();
        double dt = lastNs == 0 ? 0.016 : Math.min(0.1, (now - lastNs) / 1e9);
        lastNs = now;
        if (!drops.isEmpty() || !rings.isEmpty()) renderRain(mc, dt);
        if (!cover.isEmpty()) renderCover();
    }

    private void renderRain(MinecraftClient mc, double dt) {
        ClientWorld w = mc.world;
        int col = rainColor.argb();
        VertexConsumer vc = FxDraw.begin("white", false);
        double k = dt * 20;
        for (int i = drops.size() - 1; i >= 0; i--) {
            double[] d = drops.get(i);
            d[0] += d[3] * k; d[1] += d[4] * k; d[2] += d[5] * k;
            int top = w.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(d[0]), (int) Math.floor(d[2]));
            if (d[1] <= top) {
                if (splashes.on() && rings.size() < 400) rings.add(new double[]{d[0], top + 0.02, d[2], 0});
                drops.remove(i);
                continue;
            }
            Vec3d a = new Vec3d(d[0], d[1], d[2]);
            Vec3d b = new Vec3d(d[0] - d[3] * d[6], d[1] - d[4] * d[6], d[2] - d[5] * d[6]);
            FxDraw.line(vc, a, b, 0.012f, col, ColorUtil.mulAlpha(col, 0.1f));
        }
        FxDraw.end();
        if (rings.isEmpty()) return;
        vc = FxDraw.begin("ring", false);
        for (int i = rings.size() - 1; i >= 0; i--) {
            double[] r = rings.get(i);
            r[3] += dt;
            if (r[3] > 0.35) { rings.remove(i); continue; }
            float t = (float) (r[3] / 0.35);
            FxDraw.flat(vc, r[0], r[1], r[2], 0.05f + 0.22f * t, 0, ColorUtil.mulAlpha(col, (1 - t) * 0.9f));
        }
        FxDraw.end();
    }

    private void renderCover() {
        float maxH = depth.f() / 16f;
        int base = snowColor.rgb();
        VertexConsumer vc = FxDraw.begin("white", false);
        for (var e : cover.entrySet()) {
            float[] c = e.getValue();
            if (c[0] <= 0.01f || Float.isNaN(c[1])) continue;
            BlockPos b = BlockPos.fromLong(e.getKey());
            double x0 = b.getX(), z0 = b.getZ(), y0 = c[1] + 0.002, y1 = c[1] + Math.max(0.01, c[0] * maxH);
            float l = c[2] * (1f - 0.18f * c[3]);
            int alpha = Math.round(255 * Math.min(1f, 0.35f + c[0] * 1.3f) * (1f - 0.25f * c[3]));
            int top = ColorUtil.withAlpha(scale(base, l), alpha), side = ColorUtil.withAlpha(scale(base, l * 0.82f), alpha);
            // shrink the top a little while melting so it looks like it recedes
            double in = c[3] > 0 ? (1 - c[0]) * 0.18 : 0;
            FxDraw.quad(vc, x0 + in, y1, z0 + in, x0 + 1 - in, y1, z0 + in, x0 + 1 - in, y1, z0 + 1 - in, x0 + in, y1, z0 + 1 - in, top, top, top, top, 0, 1);
            FxDraw.quad(vc, x0, y0, z0, x0 + 1, y0, z0, x0 + 1, y1, z0, x0, y1, z0, side, side, side, side, 0, 1);
            FxDraw.quad(vc, x0, y0, z0 + 1, x0 + 1, y0, z0 + 1, x0 + 1, y1, z0 + 1, x0, y1, z0 + 1, side, side, side, side, 0, 1);
            FxDraw.quad(vc, x0, y0, z0, x0, y0, z0 + 1, x0, y1, z0 + 1, x0, y1, z0, side, side, side, side, 0, 1);
            FxDraw.quad(vc, x0 + 1, y0, z0, x0 + 1, y0, z0 + 1, x0 + 1, y1, z0 + 1, x0 + 1, y1, z0, side, side, side, side, 0, 1);
        }
        FxDraw.end();
    }

    private static int scale(int rgb, float k) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 255) * k)), g = Math.min(255, Math.round(((rgb >> 8) & 255) * k)), b = Math.min(255, Math.round((rgb & 255) * k));
        return (r << 16) | (g << 8) | b;
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        if (snow.is("Blizzard") && snowingNow()) {
            int a = 40 + Math.round(20 * (float) Math.sin(System.currentTimeMillis() / 900.0));
            ctx.fillGradient(0, 0, sw, sh, ColorUtil.withAlpha(0xE8F0FF, a), ColorUtil.withAlpha(0xE8F0FF, a / 2));
        } else if (rain.is("Storm") && rainingNow()) {
            ctx.fillGradient(0, 0, sw, sh, 0x30101820, 0x10101820);
        }
    }

    @Override protected void onDisable() { drops.clear(); rings.clear(); cover.clear(); coverColumns = 0; }

    /** Tests: force snow cover around the player. */
    public void debugFill(float level) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        BlockPos c = mc.player.getBlockPos();
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) cover.put(BlockPos.asLong(c.getX() + dx, 0, c.getZ() + dz), new float[]{level, Float.NaN, 1, 0});
        scanTick = 9;
        tickCover(mc, true);
    }
}
