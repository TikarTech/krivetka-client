package dev.krivetka.client.module.fx;

import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.setting.ColorSetting;
import dev.krivetka.client.setting.ModeSetting;

/** Shared colour settings helper for effect modules. */
public final class FxSettings {
    private FxSettings() {}
    public static int color(ModeSetting mode, ColorSetting custom, float offset) { return FxColor.get(mode.get(), custom.argb(), offset); }
}
