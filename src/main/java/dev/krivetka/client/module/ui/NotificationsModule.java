package dev.krivetka.client.module.ui;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;

/** Notifications (toasts) + Custom Notifications look + Notification Center filters. */
public final class NotificationsModule extends Module {
    public static NotificationsModule INSTANCE;
    public final NumberSetting duration = num("duration", "Duration", "How long notifications stay", 2.5, 1, 8, 0.5, " s");
    public final ModeSetting position = mode("position", "Position", "Screen corner for notifications (Auto = bottom-right, clear of menus and the hotbar)", "Auto", "Auto", "Top Right", "Bottom Right", "Top Left", "Bottom Left");
    public final BoolSetting toggles = bool("toggles", "Module toggles", "Notify when a module is toggled by key", true);
    public final BoolSetting configs = bool("configs", "Config events", "Notify about loading, saving, backups and sync", true);
    public final BoolSetting game = bool("game", "Game events", "Totem pops, deaths, fishing, durability and similar alerts", true);
    public final NumberSetting maxVisible = num("max_visible", "Max on screen", "How many notifications can be visible at once", 5, 1, 8, 1);
    // ---- look (Custom Notifications)
    public final ModeSetting animation = mode("animation", "Animation", "How notifications appear and disappear", "Slide", "Slide", "Fade", "Scale", "Drop");
    public final NumberSetting animSpeed = num("anim_speed", "Animation speed", "", 1, 0.3, 2.5, 0.1, "x");
    public final ColorSetting bgColor = color("bg_color", "Background", "Notification background colour", 0xFF141419);
    public final NumberSetting opacity = num("opacity", "Opacity", "Background opacity", 94, 20, 100, 1, "%");
    public final NumberSetting radius = num("radius", "Corner radius", "", 5, 0, 12, 1, " px");
    public final BoolSetting customAccent = bool("custom_accent", "Custom accent", "Use your own colour for info notifications instead of the theme accent", false);
    public final ColorSetting accentColor = color("accent_color", "Accent", "", 0xFFFF7A2E).visibleWhen(() -> customAccent.on());
    public final BoolSetting glowEdge = bool("glow_edge", "Glow", "Soft coloured glow around notifications", false);
    // ---- notification center
    public final NumberSetting historySize = num("history", "History size", "Notifications kept in the Notification Center", 100, 20, 300, 10);
    public final ActionSetting center = action("open_center", "Open Notification Center", "History of all notifications", () -> dev.krivetka.client.gui.tools.NotificationCenterScreen.open());
    public final ActionSetting test = action("test", "Show test notification", "", () -> dev.krivetka.client.notification.Notifications.info("KRIVETKA", "Test notification"));

    public NotificationsModule() {
        super("notifications", "Notifications", "Toasts, their look, and the Notification Center", Category.INTERFACE, true);
        INSTANCE = this;
    }

    public boolean allows(String category) {
        return switch (category) {
            case "Modules" -> toggles.on();
            case "Configs" -> configs.on();
            case "Game", "Durability", "Combat", "Fishing" -> game.on();
            default -> true;
        };
    }
}
