package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.BoolSetting;
import dev.krivetka.client.setting.NumberSetting;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;

/** Underwater Vision: clearer water and lava (longer fog distance), no water / fire overlay. */
public final class UnderwaterVisionModule extends Module {
    public static UnderwaterVisionModule INSTANCE;
    public final NumberSetting water = num("water", "Water visibility", "Fog distance multiplier under water", 4, 1, 12, 0.5, "x");
    public final NumberSetting lava = num("lava", "Lava visibility", "Fog distance multiplier in lava", 6, 1, 30, 1, "x");
    public final NumberSetting snow = num("snow", "Powder snow visibility", "Fog distance multiplier in powder snow", 4, 1, 12, 0.5, "x");
    public final BoolSetting overlay = bool("overlay", "Hide water overlay", "Remove the dark texture over the screen under water", true);
    public final BoolSetting fire = bool("fire", "Lower fire overlay", "Hide the fire overlay while burning (with fire resistance only)", true);

    public UnderwaterVisionModule() { super("underwater_vision", "Underwater Vision", "See further in water, lava and powder snow", Category.WORLD, false); INSTANCE = this; }

    public static float fogMul() {
        UnderwaterVisionModule m = INSTANCE;
        if (m == null || !m.isEnabled()) return 1f;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.gameRenderer == null) return 1f;
        CameraSubmersionType t = mc.gameRenderer.getCamera().getSubmersionType();
        return switch (t) { case WATER -> m.water.f(); case LAVA -> m.lava.f(); case POWDER_SNOW -> m.snow.f(); default -> 1f; };
    }
    public static boolean hideOverlay() { return INSTANCE != null && INSTANCE.isEnabled() && INSTANCE.overlay.on(); }
    public static boolean hideFire() {
        if (INSTANCE == null || !INSTANCE.isEnabled() || !INSTANCE.fire.on()) return false;
        var p = MinecraftClient.getInstance().player;
        return p != null && p.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.FIRE_RESISTANCE);
    }
}
