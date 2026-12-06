package dev.krivetka.client.module.fx;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.FxParticles;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

/** Block Break Effects: particle burst and an expanding ring when you break a block. */
public final class BlockBreakFxModule extends Module implements GameEvents.Listener, WorldFx.Renderer {
    public final ModeSetting style = mode("style", "Particles", "", "Sparks", "Stars", "Sparks", "Hearts", "Snow", "Bloom", "Mixed", "Orbs");
    public final ModeSetting colorMode = mode("color_mode", "Colours", "Block = colour of the broken block", "Block", "Block", "Theme", "Rainbow", "Astolfo", "Custom");
    public final ColorSetting color = color("color", "Custom colour", "", 0xFFFFD34D).visibleWhen(() -> colorMode.is("Custom"));
    public final NumberSetting count = num("count", "Amount", "", 14, 2, 60, 1);
    public final NumberSetting speed = num("speed", "Speed", "", 0.12, 0.02, 0.5, 0.01);
    public final BoolSetting ring = bool("ring", "Shockwave ring", "", true);
    public final BoolSetting physics = bool("physics", "Gravity", "", true);
    private record Wave(double x, double y, double z, int color, long t) {}
    private final List<Wave> waves = new ArrayList<>();

    public BlockBreakFxModule() { super("block_break_fx", "Block Break Effects", "Particles and a shockwave when you break blocks", Category.WORLD, false); }

    private int colorFor(BlockState st, int i) {
        if (colorMode.is("Block")) {
            var mc = MinecraftClient.getInstance();
            int c = st.getMapColor(mc.world, BlockPos.ORIGIN).color;
            return 0xFF000000 | (c == 0 ? 0xCCCCCC : c);
        }
        return FxColor.get(colorMode.get(), color.argb(), i / 20f);
    }

    @Override public void onBlockBroken(BlockPos pos, BlockState st) {
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        FxParticles.burst(x, y, z, count.i(), style.get(), speed.f(), 0.12f, 30, physics.on(), !colorMode.is("Block"), i -> colorFor(st, i));
        if (ring.on()) waves.add(new Wave(x, pos.getY() + 0.02, z, colorFor(st, 0), System.currentTimeMillis()));
    }

    @Override public void renderWorld(float td) {
        if (waves.isEmpty()) return;
        long now = System.currentTimeMillis();
        waves.removeIf(w -> now - w.t > 500);
        var vc = FxDraw.begin("ring", true);
        for (Wave w : waves) {
            float p = (now - w.t) / 500f;
            FxDraw.flat(vc, w.x, w.y, w.z, 0.4f + p * 1.6f, 0, ColorUtil.withAlpha(w.color, (int) (200 * (1 - p))));
        }
        FxDraw.end();
    }
}
