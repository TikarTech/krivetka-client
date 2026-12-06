package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.ModeSetting;
import net.minecraft.client.MinecraftClient;

public final class SpeedElement extends TextElement {
    private final ModeSetting unit = mode("unit", "Unit", "Speed unit", "m/s", "m/s", "km/h");
    private final ModeSetting axes = mode("axes", "Axes", "Which movement to measure", "Horizontal", "Horizontal", "3D");
    private double lx = Double.NaN, ly, lz, smooth;
    public SpeedElement() { super("hud_speed", "Speed", "Movement speed", false, 0.0, 0.17); }
    @Override protected boolean compute(MinecraftClient mc) {
        var p = mc.player;
        if (Double.isNaN(lx)) { lx = p.getX(); ly = p.getY(); lz = p.getZ(); }
        double dx = p.getX() - lx, dy = axes.is("3D") ? p.getY() - ly : 0, dz = p.getZ() - lz;
        lx = p.getX(); ly = p.getY(); lz = p.getZ();
        double bps = Math.sqrt(dx * dx + dy * dy + dz * dz) * 20.0;
        if (bps > 200) bps = 0; // teleport
        smooth += (bps - smooth) * 0.35;
        double v = unit.is("km/h") ? smooth * 3.6 : smooth;
        set(0, "Speed", String.format(java.util.Locale.ROOT, "%.2f %s", v, unit.get()));
        return true;
    }
    @Override protected void sample() { set(0, "Speed", "4.32 " + unit.get()); }
}
