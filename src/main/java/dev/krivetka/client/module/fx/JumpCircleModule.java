package dev.krivetka.client.module.fx;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.*;

/** Expanding glowing circle on the ground when you jump (and land). */
public final class JumpCircleModule extends Module implements WorldFx.Renderer {
    public static JumpCircleModule INSTANCE;
    public final ModeSetting style = mode("style", "Style", "Circle look", "Glow", "Glow", "Ring", "Double", "Pulse", "Soft", "Block Waves", "Shockwave");
    public final NumberSetting waveHeight = num("wave_height", "Wave height", "How high blocks jump in Block Waves", 0.35, 0.1, 1.0, 0.05, " b").visibleWhen(() -> style.is("Block Waves"));
    public final BoolSetting blockColors = bool("block_colors", "Real block colours", "Waves keep the colour of the blocks (off = effect colour)", true).visibleWhen(() -> style.is("Block Waves"));
    public final NumberSetting opacity = num("opacity", "Opacity", "Opacity of the effect", 100, 10, 100, 5, "%");
    public final NumberSetting radius = num("radius", "Radius", "Final circle radius", 1.2, 0.4, 3, 0.05, " b");
    public final NumberSetting width = num("width", "Thickness", "Ring thickness", 0.12, 0.03, 0.4, 0.01);
    public final NumberSetting duration = num("duration", "Duration", "How long a circle lives", 22, 8, 60, 1, " t");
    public final ModeSetting colorMode = mode("color_mode", "Color", "Colour scheme", "Theme", FxColor.MODES);
    public final ColorSetting custom = color("color", "Custom color", "Used with the Custom scheme", 0xFF7AD7FF).visibleWhen(() -> colorMode.is("Custom"));
    public final BoolSetting spin = bool("spin", "Rotate colours", "Gradient flows around the ring", true);
    public final BoolSetting landing = bool("landing", "On landing", "Also spawn a smaller circle when landing", true);
    public final BoolSetting others = bool("others", "Other players", "Show for other players too", false);

    private static final class Circle { double x, y, z; int age; int life; float scale; }
    private final List<Circle> circles = new ArrayList<>();
    private final Map<Integer, double[]> otherState = new HashMap<>();
    private boolean wasOnGround = true;
    private int airTicks;
    /** Circles spawned (tests). */
    public int spawned;

    public JumpCircleModule() {
        super("jump_circle", "Jump Circle", "Glowing circle under your feet when you jump", Category.PLAYER, false);
        INSTANCE = this;
    }

    public int active() { return circles.size(); }

    public void onJump(Entity e) { spawn(e, 1f); }

    private void spawn(Entity e, float scale) {
        Circle c = new Circle();
        c.x = e.getX(); c.y = e.getY() + 0.03; c.z = e.getZ();
        c.life = duration.i(); c.scale = scale;
        circles.add(c);
        if (circles.size() > 64) circles.remove(0);
        spawned++;
    }

    @Override protected void onDisable() { circles.clear(); otherState.clear(); }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) { circles.clear(); return; }
        if (mc.isPaused()) return;
        circles.removeIf(c -> ++c.age >= c.life);
        var p = mc.player;
        boolean og = p.isOnGround();
        if (!og) airTicks++;
        if (og && !wasOnGround && airTicks > 6 && landing.on()) spawn(p, 0.65f);
        if (og) airTicks = 0;
        wasOnGround = og;
        if (others.on()) {
            Set<Integer> seen = new HashSet<>();
            for (PlayerEntity o : mc.world.getPlayers()) {
                if (o == p) continue;
                seen.add(o.getId());
                double[] st = otherState.get(o.getId());
                if (st != null && st[0] > 0 && !o.isOnGround() && o.getY() - st[1] > 0.05) spawn(o, 1f);
                otherState.put(o.getId(), new double[]{o.isOnGround() ? 1 : 0, o.getY()});
            }
            otherState.keySet().retainAll(seen);
        }
    }

    @Override public void renderWorld(float td) {
        if (circles.isEmpty()) return;
        if (style.is("Block Waves")) { blockWaves(td); return; }
        draw(td, false);
        if (!style.is("Ring") && !style.is("Soft")) draw(td, true);
    }

    private void blockWaves(float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        var vc = FxDraw.begin("white", false);
        float op = opacity.f() / 100f;
        for (Circle c : circles) {
            float t = Math.min(1f, (c.age + td) / c.life);
            float r = radius.f() * 2.2f * c.scale * ease(t);
            float fade = (float) Math.pow(1 - t, 0.8);
            int R = (int) Math.ceil(radius.f() * 2.2f * c.scale) + 1;
            int bx = (int) Math.floor(c.x), bz = (int) Math.floor(c.z), by = (int) Math.floor(c.y - 0.05) - 1;
            for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
                double d = Math.sqrt((bx + dx + 0.5 - c.x) * (bx + dx + 0.5 - c.x) + (bz + dz + 0.5 - c.z) * (bz + dz + 0.5 - c.z));
                double w = Math.exp(-Math.pow((d - r) / 0.55, 2));
                if (w < 0.06) continue;
                var pos = new net.minecraft.util.math.BlockPos(bx + dx, by, bz + dz);
                var st = mc.world.getBlockState(pos);
                if (st.isAir()) { pos = pos.down(); st = mc.world.getBlockState(pos); if (st.isAir()) continue; }
                double lift = waveHeight.f() * w * fade;
                int base = FxColor.get(colorMode.get(), custom.argb(), (float) (d / Math.max(0.1, r)));
                int col = blockColors.on() ? (st.getMapColor(mc.world, pos).color | 0xFF000000) : base;
                col = ColorUtil.lerp(col, base, blockColors.on() ? 0.25f * (float) w : 0f);
                int a = Math.round(235 * op * Math.min(1f, (float) w * 1.4f) * fade);
                int top = ColorUtil.withAlpha(ColorUtil.brighten(col, 0.08f), a), side = ColorUtil.withAlpha(ColorUtil.darken(col, 0.25f), a);
                double x0 = pos.getX(), z0 = pos.getZ(), y1 = pos.getY() + 1 + lift + 0.003, y0 = pos.getY() + 1 - 0.002;
                FxDraw.quad(vc, x0, y1, z0, x0 + 1, y1, z0, x0 + 1, y1, z0 + 1, x0, y1, z0 + 1, top, top, top, top, 0, 1);
                FxDraw.quad(vc, x0, y0, z0, x0 + 1, y0, z0, x0 + 1, y1, z0, x0, y1, z0, side, side, side, side, 0, 1);
                FxDraw.quad(vc, x0, y0, z0 + 1, x0 + 1, y0, z0 + 1, x0 + 1, y1, z0 + 1, x0, y1, z0 + 1, side, side, side, side, 0, 1);
                FxDraw.quad(vc, x0, y0, z0, x0, y0, z0 + 1, x0, y1, z0 + 1, x0, y1, z0, side, side, side, side, 0, 1);
                FxDraw.quad(vc, x0 + 1, y0, z0, x0 + 1, y0, z0 + 1, x0 + 1, y1, z0 + 1, x0 + 1, y1, z0, side, side, side, side, 0, 1);
            }
        }
        FxDraw.end();
        // thin glowing ring at the wave front
        var g = FxDraw.begin("trail", true);
        for (Circle c : circles) {
            float t = Math.min(1f, (c.age + td) / c.life);
            band(g, c, radius.f() * 2.2f * c.scale * ease(t), width.f() * 0.5f, (float) Math.pow(1 - t, 1.4) * 0.6f * opacity.f() / 100f, 0);
        }
        FxDraw.end();
    }

    /** glowPass = additive halo pass; the normal pass uses alpha blending so the ring is visible on bright ground. */
    private boolean glowPassNow;

    private void draw(float td, boolean glowPass) {
        glowPassNow = glowPass;
        var vc = FxDraw.begin(style.is("Soft") ? "disc" : "trail", glowPass);
        float baseR = radius.f(), hw = width.f();
        double time = System.currentTimeMillis() / 1000.0;
        for (Circle c : circles) {
            float t = Math.min(1f, (c.age + td) / c.life);
            float a = (float) Math.pow(1 - t, 1.4);
            float rot = spin.on() ? (float) (time * 1.6) : 0;
            switch (style.get()) {
                case "Soft" -> {
                    float r = baseR * c.scale * ease(t);
                    FxDraw.flat(vc, c.x, c.y, c.z, r, rot, ColorUtil.mulAlpha(FxColor.get(colorMode.get(), custom.argb(), 0), a * 0.75f));
                }
                case "Double" -> {
                    band(vc, c, baseR * c.scale * ease(t), hw, a, rot);
                    float t2 = Math.max(0, t - 0.18f) / 0.82f;
                    if (t2 > 0) band(vc, c, baseR * 0.62f * c.scale * ease(t2), hw * 0.8f, a, -rot);
                }
                case "Pulse" -> {
                    for (int k = 0; k < 3; k++) {
                        float tk = Math.max(0, t - k * 0.16f) / (1 - k * 0.16f);
                        if (tk > 0) band(vc, c, baseR * c.scale * ease(tk) * (1 - k * 0.15f), hw * (1 - k * 0.25f), a * (1 - k * 0.25f), rot + k);
                    }
                }
                case "Ring" -> band(vc, c, baseR * c.scale * ease(t), hw * 0.7f, a, rot);
                case "Shockwave" -> {
                    float r = baseR * 1.6f * c.scale * ease(t);
                    band(vc, c, r, hw * 2.4f * (1 - t), a * 0.5f, rot);
                    band(vc, c, r * 0.97f, hw * 0.35f, a, rot);
                    if (!glowPass) FxDraw.wall(vc, c.x, c.y, c.y + 0.5 * (1 - t), c.z, r, 48, rot, i -> ColorUtil.mulAlpha(FxColor.get(colorMode.get(), custom.argb(), i / 1000f), a * 0.35f), 0f);
                }
                default -> { // Glow: wide soft band + bright core
                    float r = baseR * c.scale * ease(t);
                    band(vc, c, r, hw * 1.8f, a * 0.55f, rot);
                    band(vc, c, r, hw * 0.6f, a, rot);
                }
            }
        }
        FxDraw.end();
    }

    private void band(net.minecraft.client.render.VertexConsumer vc, Circle c, float r, float hw, float a, float rot) {
        if (r <= 0.01f) return;
        float w = glowPassNow ? hw * 2.2f : hw, al = glowPassNow ? a * 0.5f : a;
        FxDraw.ringBand(vc, c.x, c.y, c.z, r, Math.min(w, r), 48, rot,
                pm -> ColorUtil.mulAlpha(FxColor.get(colorMode.get(), custom.argb(), pm / 1000f), al));
    }

    private static float ease(float t) { float u = 1 - t; return 0.12f + 0.88f * (1 - u * u * u); }
}
