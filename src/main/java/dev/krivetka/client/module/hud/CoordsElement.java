package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.BoolSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;

public final class CoordsElement extends TextElement {
    private final BoolSetting decimals = bool("decimals", "Decimals", "Show one decimal place", false);
    private final BoolSetting otherDim = bool("other_dim", "Nether/Overworld", "Show matching coordinates in the other dimension", true);
    public CoordsElement() { super("hud_coords", "Coordinates", "Your X Y Z position", true, 0.0, 0.05); }
    private String f(double v) { return decimals.on() ? String.format(java.util.Locale.ROOT, "%.1f", v) : Long.toString((long) Math.floor(v)); }
    @Override protected boolean compute(MinecraftClient mc) {
        var p = mc.player;
        set(0, "XYZ", f(p.getX()) + " " + f(p.getY()) + " " + f(p.getZ()));
        if (otherDim.on()) {
            var key = mc.world.getRegistryKey();
            if (key == World.NETHER) set(1, "Overworld", f(p.getX() * 8) + " " + f(p.getZ() * 8));
            else if (key == World.OVERWORLD) set(1, "Nether", f(p.getX() / 8) + " " + f(p.getZ() / 8));
        }
        return true;
    }
    @Override protected void sample() { set(0, "XYZ", "128 64 -256"); if (otherDim.on()) set(1, "Nether", "16 -32"); }
}
