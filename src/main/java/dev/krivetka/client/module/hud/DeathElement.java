package dev.krivetka.client.module.hud;

import dev.krivetka.client.module.world.DeathRecoveryModule;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;

/** Last death point with distance, direction and time since death. */
public final class DeathElement extends TextElement {
    private final BoolSetting coords = bool("coords", "Coordinates", "Show the death coordinates", true);
    private final BoolSetting time = bool("time", "Time", "Time since death", true);
    public DeathElement() { super("hud_death", "Death Point", "Where you died last and how far it is", false, 0.0, 0.7); }

    @Override protected boolean compute(MinecraftClient mc) {
        DeathRecoveryModule.Death d = DeathRecoveryModule.last();
        if (d == null) return false;
        int i = 0;
        boolean sameDim = d.dim().equals(mc.world.getRegistryKey().getValue().toString());
        if (coords.on()) set(i++, "Death", (int) d.x() + " " + (int) d.y() + " " + (int) d.z() + (sameDim ? "" : "  (" + d.dim().replace("minecraft:", "") + ")"));
        if (sameDim) {
            double dx = d.x() - mc.player.getX(), dz = d.z() - mc.player.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz + Math.pow(d.y() - mc.player.getY(), 2));
            double yaw = Math.toDegrees(Math.atan2(-dx, dz));
            double rel = net.minecraft.util.math.MathHelper.wrapDegrees(yaw - mc.player.getYaw());
            String[] arrows = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};
            String arrow = arrows[(int) Math.floorMod(Math.round(rel / 45.0), 8)];
            set(i++, "Distance", String.format("%.0f m %s", dist, arrow));
        }
        if (time.on()) set(i++, "Ago", dev.krivetka.client.stats.SessionStats.duration(System.currentTimeMillis() - d.time()));
        return i > 0;
    }
    @Override protected void sample() { set(0, "Death", "120 63 -440"); set(1, "Distance", "86 m \u2197"); if (time.on()) set(2, "Ago", "3m 12s"); }
}
