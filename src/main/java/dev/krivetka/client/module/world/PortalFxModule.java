package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxParticle;
import dev.krivetka.client.render.fx.FxParticles;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.BlockPos;

/** Portal Effects: custom portal screen overlay and glowing particles around nearby portals. */
public final class PortalFxModule extends Module {
    public static PortalFxModule INSTANCE;
    public final ModeSetting overlay = mode("overlay", "Screen effect", "What you see while standing in a portal", "Swirl", "Swirl", "Tint", "Vanilla", "Hidden");
    public final ModeSetting colorMode = mode("color_mode", "Colours", "", "Custom", FxColor.MODES);
    public final ColorSetting color = color("color", "Custom colour", "", 0xFFB45CFF).visibleWhen(() -> colorMode.is("Custom"));
    public final BoolSetting particles = bool("particles", "Portal particles", "Glowing particles around nearby nether / end portals", true);
    public final NumberSetting amount = num("amount", "Particle amount", "", 1, 0.2, 4, 0.1, "x").visibleWhen(particles::on);
    public final NumberSetting range = num("range", "Range", "", 12, 4, 24, 1, " m").visibleWhen(particles::on);

    public PortalFxModule() { super("portal_fx", "Portal Effects", "Custom portal overlay and glowing portal particles", Category.WORLD, false); INSTANCE = this; }

    private int col(float off) { return FxColor.get(colorMode.get(), color.argb(), off); }

    public static boolean replace(DrawContext ctx, float strength) {
        PortalFxModule m = INSTANCE;
        if (m == null || !m.isEnabled() || m.overlay.is("Vanilla")) return false;
        if (m.overlay.is("Hidden") || strength <= 0) return true;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        float s = Math.min(1f, strength);
        int c = m.col(0);
        if (m.overlay.is("Tint")) { ctx.fill(0, 0, w, h, ColorUtil.withAlpha(c, (int) (150 * s))); return true; }
        // swirl: edge vignette + rotating rings
        int edge = ColorUtil.withAlpha(c, (int) (200 * s));
        ctx.fillGradient(0, 0, w, h / 3, edge, 0);
        ctx.fillGradient(0, h - h / 3, w, h, 0, edge);
        Render2D.hGradient(ctx, 0, 0, w / 3, h, edge, 0);
        Render2D.hGradient(ctx, w - w / 3, 0, w / 3, h, 0, edge);
        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < 4; i++) {
            float r = (float) ((t * 60 + i * 60) % 240) * (Math.max(w, h) / 240f);
            int a = (int) (90 * s * (1 - r / Math.max(w, h)));
            if (a > 0) Render2D.ring(ctx, w / 2f, h / 2f, r, 3, ColorUtil.withAlpha(m.col(i * 0.25f), a));
        }
        return true;
    }

    private int timer;
    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!particles.on() || mc.world == null || mc.player == null || ++timer % 2 != 0) return;
        BlockPos base = mc.player.getBlockPos();
        int r = range.i();
        var rnd = FxParticles.rnd();
        int tries = (int) (40 * amount.get());
        for (int i = 0; i < tries; i++) {
            BlockPos p = base.add(rnd.nextInt(r * 2 + 1) - r, rnd.nextInt(r + 1) - r / 2, rnd.nextInt(r * 2 + 1) - r);
            var st = mc.world.getBlockState(p);
            boolean nether = st.isOf(Blocks.NETHER_PORTAL), end = st.isOf(Blocks.END_PORTAL) || st.isOf(Blocks.END_GATEWAY);
            if (!nether && !end) continue;
            double x = p.getX() + rnd.nextDouble(), y = p.getY() + rnd.nextDouble(), z = p.getZ() + rnd.nextDouble();
            int c = end ? ColorUtil.lerp(col(rnd.nextFloat()), 0xFF5CFFE0, 0.4f) : col(rnd.nextFloat());
            FxParticles.add(new FxParticle(FxParticles.texture(end ? "Stars" : "Bloom"), x, y, z,
                    (rnd.nextDouble() - 0.5) * 0.02, 0.02 + rnd.nextDouble() * 0.03, (rnd.nextDouble() - 0.5) * 0.02, 30 + rnd.nextInt(30), 0.12f + rnd.nextFloat() * 0.1f, c).additive(true).wander(0.01f));
        }
    }
}
