package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.BoolSetting;
import dev.krivetka.client.setting.KeySetting;
import dev.krivetka.client.setting.ModeSetting;
import dev.krivetka.client.setting.NumberSetting;
import dev.krivetka.client.notification.Notifications;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;

/** Full Bright: lightmap gamma boost with a max mode, per-dimension levels, hotkey and auto-enable on join. */
public final class FullbrightModule extends Module {
    public static FullbrightModule INSTANCE;
    public final NumberSetting brightness = num("brightness", "Brightness", "Lightmap gamma. Vanilla maximum is 100%", 1000, 0, 1500, 10, "%").visibleWhen(() -> this.mode.is("Custom"));
    public final ModeSetting mode = mode("mode", "Mode", "Custom = your intensity, Max = brightest possible", "Custom", "Custom", "Max");
    public final BoolSetting perDimension = bool("per_dimension", "Per dimension", "Separate brightness for the Overworld, Nether and End", false);
    public final NumberSetting overworld = num("overworld", "Overworld", "", 1000, 0, 1500, 10, "%").visibleWhen(perDimension::on);
    public final NumberSetting nether = num("nether", "Nether", "", 600, 0, 1500, 10, "%").visibleWhen(perDimension::on);
    public final NumberSetting end = num("end", "End", "", 800, 0, 1500, 10, "%").visibleWhen(perDimension::on);
    public final BoolSetting autoJoin = bool("auto_join", "Enable on join", "Turn Full Bright on automatically when you join a world", false);
    public final KeySetting maxKey = keySetting("max_key", "Max hotkey", "Switch between Custom and Max while enabled", -1);

    public FullbrightModule() {
        super("fullbright", "Full Bright", "Raises world brightness beyond the vanilla limit", Category.WORLD, false);
        INSTANCE = this;
    }

    public float gamma() {
        if (mode.is("Max")) return 15f;
        if (perDimension.on()) {
            var w = MinecraftClient.getInstance().world;
            if (w != null) {
                var k = w.getRegistryKey();
                if (k == World.NETHER) return nether.f() / 100f;
                if (k == World.END) return end.f() / 100f;
                return overworld.f() / 100f;
            }
        }
        return brightness.f() / 100f;
    }

    @Override public void onKeyBind(KeySetting k) {
        if (k == maxKey) { mode.set(mode.is("Max") ? "Custom" : "Max"); Notifications.info("Full Bright", "Mode: " + mode.get()); }
    }

    public static void onJoin() { if (INSTANCE != null && INSTANCE.autoJoin.on() && !INSTANCE.isEnabled()) INSTANCE.setEnabled(true); }
}
