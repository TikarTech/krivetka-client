package dev.krivetka.client.module.ui;

import dev.krivetka.client.gui.KrivetkaScreen;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;

/**
 * HUD Blur: frosted-glass backdrops for HUD elements. The backdrop is a blurred copy of exactly what is behind
 * the element: the world in game, and the open inventory / chest / menu when the HUD is drawn over menus
 * (a second GUI pass after the menu is rendered, so the blur samples the menu itself).
 */
public final class HudBlurModule extends Module {
    public static HudBlurModule INSTANCE;
    public final BoolSetting all = bool("all", "Blur all elements", "Apply the blur backdrop to every HUD element (otherwise per element: HUD editor \u2192 element \u2192 Blur)", true);
    public final ModeSetting background = mode("background", "Panel background", "Keep = element colour on top of the blur, Tint = light theme tint, None = blur only (no opaque panel)", "Tint", "Keep", "Tint", "None").visibleWhen(all::on);
    public final NumberSetting tintOpacity = num("tint_opacity", "Tint opacity", "How much colour lies on top of the blur", 30, 0, 100, 5, "%").visibleWhen(() -> all.on() && !background.is("None"));
    public final NumberSetting radius = num("radius", "Blur strength", "Blur radius behind HUD elements", 8, 2, 20, 1, " px");
    public final ModeSetting quality = mode("quality", "Quality", "Resolution of the blurred backdrop (Low is the fastest)", "Medium", "Low", "Medium", "High");
    public final ModeSetting overMenus = mode("over_menus", "HUD over menus", "Keep HUD elements visible above open menus; their blur then shows the menu behind them", "Inventories", "Off", "Inventories", "All menus");

    public HudBlurModule() {
        super("hud_blur", "HUD Blur", "Frosted-glass HUD backgrounds that blur the current screen (world, inventory, chest, menus)", Category.HUD, true);
        INSTANCE = this;
    }

    public static boolean blurAll() { return INSTANCE != null && INSTANCE.isEnabled() && INSTANCE.all.on(); }

    /** True when the HUD should be drawn in the second pass above the open screen. */
    public static boolean overlayActive() {
        HudBlurModule m = INSTANCE;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (dev.krivetka.client.ClientControl.destructed()) return false;
        if (m == null || mc.world == null || mc.player == null || mc.options.hudHidden) return false;
        var s = mc.currentScreen;
        if (s == null || s instanceof KrivetkaScreen || s instanceof ChatScreen) return false;
        if (mc.getDebugHud().shouldShowDebugHud()) return false;
        return switch (m.overMenus.get()) {
            case "Inventories" -> s instanceof HandledScreen<?>;
            case "All menus" -> !(s instanceof dev.krivetka.client.gui.hud.HudEditorScreen);
            default -> false;
        };
    }
}
