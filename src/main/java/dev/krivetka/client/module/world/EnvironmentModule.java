package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxParticle;
import dev.krivetka.client.render.fx.FxParticles;
import dev.krivetka.client.setting.*;
import java.util.Locale;
import net.minecraft.util.math.random.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/** Environment Effects: biome-aware ambient particles - fireflies, snow, desert dust, falling leaves, nether embers, end sparkles. */
public final class EnvironmentModule extends Module {
    public final NumberSetting density = num("density", "Density", "", 1, 0.2, 4, 0.1, "x");
    public final NumberSetting radius = num("radius", "Radius", "", 16, 6, 32, 1, " m");
    public final BoolSetting fireflies = bool("fireflies", "Fireflies", "Glowing fireflies at night in forests, plains, swamps and jungles", true);
    public final BoolSetting snow = bool("snow", "Snow flakes", "Light snow in cold biomes", true);
    public final BoolSetting dust = bool("dust", "Dust", "Drifting dust in deserts, badlands and savannas", true);
    public final BoolSetting leaves = bool("leaves", "Falling leaves", "Leaves drifting in forests (daytime)", true);
    public final BoolSetting embers = bool("embers", "Nether embers", "Rising embers in the Nether", true);
    public final BoolSetting sparkles = bool("sparkles", "End sparkles", "Floating sparkles in the End", true);
    public String lastKind = "";

    public EnvironmentModule() { super("environment", "Environment Effects", "Biome-based ambient particles", Category.WORLD, false); }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || mc.isPaused()) return;
        Random r = FxParticles.rnd();
        BlockPos pp = mc.player.getBlockPos();
        String biome = mc.world.getBiome(pp).getKey().map(k -> k.getValue().getPath()).orElse("").toLowerCase(Locale.ROOT);
        boolean night = mc.world.getAmbientDarkness() > 6;
        var dim = mc.world.getRegistryKey();
        String kind;
        if (dim == World.NETHER) kind = embers.on() ? "embers" : "";
        else if (dim == World.END) kind = sparkles.on() ? "sparkles" : "";
        else if (biome.contains("snow") || biome.contains("frozen") || biome.contains("ice") || biome.contains("grove") || biome.contains("peaks") && !biome.contains("stony")) kind = snow.on() ? "snow" : "";
        else if (biome.contains("desert") || biome.contains("badlands") || biome.contains("savanna")) kind = dust.on() ? "dust" : "";
        else if (night && (biome.contains("forest") || biome.contains("plains") || biome.contains("swamp") || biome.contains("jungle") || biome.contains("meadow") || biome.contains("taiga") || biome.contains("grove") || biome.contains("cherry"))) kind = fireflies.on() ? "fireflies" : "";
        else if (!night && (biome.contains("forest") || biome.contains("jungle") || biome.contains("cherry") || biome.contains("taiga"))) kind = leaves.on() ? "leaves" : "";
        else kind = "";
        lastKind = kind;
        if (kind.isEmpty()) return;
        int rad = radius.i();
        int n = Math.max(1, (int) Math.round(density.get() * (kind.equals("snow") ? 4 : kind.equals("dust") ? 2 : 1.2)));
        for (int i = 0; i < n; i++) {
            if (r.nextFloat() > Math.min(1, density.get() * 0.8)) continue;
            double x = mc.player.getX() + (r.nextDouble() * 2 - 1) * rad, z = mc.player.getZ() + (r.nextDouble() * 2 - 1) * rad;
            int top = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            double y;
            switch (kind) {
                case "snow" -> {
                    y = Math.max(top, mc.player.getY()) + 4 + r.nextDouble() * 6;
                    FxParticles.add(new FxParticle("snow", x, y, z, (r.nextDouble() - 0.5) * 0.02, -0.04 - r.nextDouble() * 0.03, (r.nextDouble() - 0.5) * 0.02, 120, 0.08f + r.nextFloat() * 0.06f, 0xE0FFFFFF).physics(0f, 1f, true).spin((r.nextFloat() - 0.5f) * 0.1f));
                }
                case "dust" -> {
                    y = top + 0.3 + r.nextDouble() * 3;
                    FxParticles.add(new FxParticle("orb", x, y, z, 0.03 + r.nextDouble() * 0.03, (r.nextDouble() - 0.5) * 0.005, 0.01, 80, 0.05f + r.nextFloat() * 0.05f, 0x70E8C88A).wander(0.003f));
                }
                case "fireflies" -> {
                    y = top + 0.5 + r.nextDouble() * 3;
                    if (Math.abs(y - mc.player.getY()) > 12) continue;
                    FxParticles.add(new FxParticle("bloom", x, y, z, 0, 0, 0, 100 + r.nextInt(80), 0.12f + r.nextFloat() * 0.08f, r.nextBoolean() ? 0xFFD8FF6A : 0xFFFFE27A).additive(true).wander(0.012f));
                }
                case "leaves" -> {
                    y = top + 2 + r.nextDouble() * 6;
                    int c = biome.contains("cherry") ? 0xE0FFB7D5 : biome.contains("taiga") ? 0xE0587A3A : 0xE06AA84F;
                    FxParticles.add(new FxParticle("disc", x, y, z, 0.02, -0.03, 0.01, 140, 0.07f + r.nextFloat() * 0.04f, c).physics(0.001f, 0.98f, true).wander(0.01f).spin((r.nextFloat() - 0.5f) * 0.2f));
                }
                case "embers" -> {
                    y = mc.player.getY() - 4 + r.nextDouble() * 8;
                    FxParticles.add(new FxParticle("spark", x, y, z, (r.nextDouble() - 0.5) * 0.01, 0.02 + r.nextDouble() * 0.03, (r.nextDouble() - 0.5) * 0.01, 70, 0.06f + r.nextFloat() * 0.06f, r.nextBoolean() ? 0xFFFF7A2E : 0xFFFFB347).additive(true).wander(0.006f));
                }
                default -> {
                    y = mc.player.getY() - 3 + r.nextDouble() * 8;
                    FxParticles.add(new FxParticle("star", x, y, z, 0, 0.004, 0, 90, 0.07f + r.nextFloat() * 0.06f, r.nextBoolean() ? 0xFFD38BFF : 0xFFFFFFFF).additive(true).wander(0.004f).spin(0.05f));
                }
            }
        }
    }
}
