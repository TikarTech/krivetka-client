package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.BoolSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

public final class DirectionElement extends TextElement {
    private static final String[] NAMES = {"South (+Z)", "South-West", "West (-X)", "North-West", "North (-Z)", "North-East", "East (+X)", "South-East"};
    private final BoolSetting angles = bool("angles", "Yaw / pitch", "Show exact angles", true);
    public DirectionElement() { super("hud_direction", "Direction", "Where you are facing", true, 0.0, 0.1); }
    @Override protected boolean compute(MinecraftClient mc) {
        float yaw = MathHelper.wrapDegrees(mc.player.getYaw());
        int idx = Math.floorMod(Math.round(yaw / 45f), 8);
        set(0, "Facing", NAMES[idx]);
        if (angles.on()) set(1, "Yaw/Pitch", String.format(java.util.Locale.ROOT, "%.1f / %.1f", yaw, mc.player.getPitch()));
        return true;
    }
    @Override protected void sample() { set(0, "Facing", "North (-Z)"); if (angles.on()) set(1, "Yaw/Pitch", "180.0 / 12.5"); }
}
