package dev.krivetka.client.module.ui;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;

public final class PauseMenuModule extends Module {
    public static PauseMenuModule INSTANCE;
    public final ModeSetting layout = mode("layout", "Layout", "Button placement", "Left", "Left", "Center");
    public final BoolSetting animations = bool("animations", "Animations", "Fade and slide-in animations", true);
    public final BoolSetting infoCard = bool("info_card", "Info card", "Show world/server, player, FPS and coordinates", true);
    public final NumberSetting dim = num("dim", "Background dim", "How dark the game behind the menu gets", 55, 0, 90, 5, "%");

    public PauseMenuModule() {
        super("pause_menu", "Pause Menu", "Themed KRIVETKA pause menu instead of the vanilla Game Menu (Esc)", Category.INTERFACE, true);
        INSTANCE = this;
    }
}
