package dev.krivetka.client.module.ui;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;

/**
 * Global look of the client: accent colours (Accent Color Customizer), ClickGUI theme (Theme Editor),
 * background of client menus (Background Customizer), effect intensity (Advanced UI Effects) and interface scaling.
 * Saved colour schemes / themes live in config/krivetka/themes and are managed by ThemeStudioScreen.
 */
public final class ThemeModule extends Module {
    public static ThemeModule INSTANCE;
    public static final int BRAND_ACCENT = 0xFFFF7A2E, BRAND_ACCENT2 = 0xFFFF3B4E, BRAND_GLOW = 0xFFFF5A36;

    // ---- colours
    public final ColorSetting accent = color("accent", "Accent", "Primary accent color", BRAND_ACCENT);
    public final ColorSetting accent2 = color("accent2", "Accent 2", "Secondary gradient color", BRAND_ACCENT2);
    public final ColorSetting glowColor = color("glow_color", "Glow color", "Colour of glows around panels and active controls", BRAND_GLOW);
    public final ColorSetting panel = colorA("panel", "Panel", "Panel background (alpha = glass transparency)", 0xD8121218);
    public final ColorSetting surface = color("surface", "Surface", "Cards, buttons and rows", 0xFF1B1B24);
    public final ColorSetting textColor = color("text", "Main text", "Main text colour", 0xFFF2F2F7);
    public final ColorSetting textHeading = color("text_heading", "Headings", "Titles and section headings", 0xFFFFB088);
    public final ColorSetting textDesc = color("text_desc", "Descriptions", "Descriptions of functions", 0xFFC8C8D4);
    public final ColorSetting textValue = color("text_value", "Values", "Values of settings (numbers, colours, chosen options)", 0xFFFFD2B8);
    public final ColorSetting textSecondary = color("text_secondary", "Secondary info", "Labels and secondary information", 0xFFB4B4C4);
    public final ColorSetting textInactive = color("text_inactive", "Inactive elements", "Disabled modules, placeholders, hints", 0xFF8A8AA0);
    public final ColorSetting textActive = color("text_active", "Active elements", "Enabled modules and selected items", 0xFFFF9A66);
    public final BoolSetting contrastGuard = bool("contrast_guard", "Contrast protection", "Automatically fixes text colours that would blend into the background (no black on black, no white on light)", true);
    public final ModeSetting palette = mode("palette", "Client palette", "Last applied client colour palette", "KRIVETKA ORIGINAL", "KRIVETKA ORIGINAL", "DARK", "LIGHT", "Custom").visibleWhen(() -> false);
    // ---- shape & effects
    public final NumberSetting radius = num("radius", "Corner radius", "Rounded corner size", 8, 0, 14, 1, " px");
    public final ModeSetting font = mode("font", "Font", "Interface font engine (Client = Interface Fonts settings)", "Client", "Client", "Minecraft");
    public final BoolSetting blur = bool("blur", "Background blur", "Blur the game behind client menus", true);
    public final NumberSetting blurStrength = num("blur_strength", "Blur strength", "Background blur radius", 5, 1, 10, 1).visibleWhen(() -> blur.on());
    public final NumberSetting dim = num("dim", "Background dim", "Darkening behind client menus", 35, 0, 90, 5, "%");
    public final BoolSetting glow = bool("glow", "Accent glow", "Soft coloured glow around active elements", true);
    public final NumberSetting glowIntensity = num("glow_intensity", "Glow intensity", "Strength of glows", 100, 10, 250, 5, "%").visibleWhen(() -> glow.on());
    public final BoolSetting shadows = bool("shadows", "Shadows", "Soft shadows under panels", true);
    public final NumberSetting shadowIntensity = num("shadow_intensity", "Shadow intensity", "Strength of panel shadows", 100, 10, 250, 5, "%").visibleWhen(() -> shadows.on());
    public final BoolSetting glass = bool("glass", "Glass panels", "Frosted, slightly see-through panels with a light edge", true);
    public final BoolSetting gradients = bool("gradients", "Gradients", "Gradient fills on buttons, sliders and toggles (off = flat accent)", true);
    // ---- animations
    public final BoolSetting animations = bool("animations", "Animations", "Animate menus and controls", true);
    public final NumberSetting animSpeed = num("anim_speed", "Animation speed", "Global UI animation speed", 1, 0.25, 3, 0.05, "x").visibleWhen(() -> animations.on());
    // ---- controls
    public final ModeSetting buttonStyle = mode("button_style", "Button style", "Look of primary buttons", "Gradient", "Gradient", "Flat", "Outline");
    public final ModeSetting toggleStyle = mode("toggle_style", "Toggle style", "Look of switches", "Pill", "Pill", "Square", "Dot");
    public final NumberSetting density = num("density", "Density", "Row height and spacing in menus", 100, 80, 130, 5, "%");
    // ---- interface scaling
    public final NumberSetting uiScale = num("ui_scale", "Menu scale", "Size of KRIVETKA menus relative to the Minecraft GUI scale", 100, 60, 150, 5, "%");
    public final NumberSetting hudScale = num("hud_scale", "HUD scale", "Global size multiplier for all HUD elements", 100, 50, 200, 5, "%");
    public final NumberSetting textScale = num("text_scale", "Text scale", "Size of client-font text in HUD elements and notifications", 100, 80, 125, 5, "%");
    // ---- background customizer (ClickGUI and other client menus)
    public final ModeSetting background = mode("background", "Menu background", "What is drawn behind client menus", "Blur", "Blur", "Gradient", "Animated", "Image", "None");
    public final TextSetting bgImage = text("bg_image", "Background image", "Image file (PNG/JPG; absolute path or a name in config/krivetka/backgrounds)", "", 512).visibleWhen(() -> background.is("Image"));
    public final NumberSetting bgOpacity = num("bg_opacity", "Background opacity", "Opacity of the gradient / image background", 70, 0, 100, 5, "%").visibleWhen(() -> !background.is("Blur") && !background.is("None"));
    public final NumberSetting bgIntensity = num("bg_intensity", "Effect intensity", "Colour intensity / animation strength", 60, 0, 100, 5, "%").visibleWhen(() -> background.is("Gradient") || background.is("Animated"));
    public final BoolSetting bgBlurWorld = bool("bg_blur_world", "Blur the world too", "Also blur the game behind gradient / animated / image backgrounds", true).visibleWhen(() -> !background.is("Blur") && !background.is("None"));
    public final ActionSetting pickBg = action("pick_bg", "Choose background image", "Pick a PNG/JPG file for the menu background", () -> dev.krivetka.client.util.FileDialogs.openFile("Background image", null, dev.krivetka.client.util.ImageFiles.PATTERNS, "Images", p -> {
        String err = dev.krivetka.client.util.ImageFiles.check(p);
        if (err != null) { dev.krivetka.client.notification.Notifications.error("Background image", err); return; }
        bgImage.set(p.toAbsolutePath().toString()); background.set("Image"); dev.krivetka.client.config.ConfigManager.markDirty();
        dev.krivetka.client.notification.Notifications.success("Background image", p.getFileName().toString());
    })).visibleWhen(() -> background.is("Image"));
    public final ActionSetting changeColour = action("change_colour", "Change client colour", "Three ready palettes: KRIVETKA ORIGINAL, DARK, LIGHT", () -> dev.krivetka.client.gui.theme.PaletteScreen.open());
    public final ActionSetting studio = action("studio", "Open Theme Studio", "Colour palette, presets, saved schemes and live preview", () -> dev.krivetka.client.gui.theme.ThemeStudioScreen.open());

    public ThemeModule() {
        super("theme", "Theme", "Accent colours, theme editor, menu background, effects and interface scale", Category.INTERFACE, true);
        INSTANCE = this;
    }
    @Override public boolean toggleable() { return false; }

    /** Restores the brand orange-red scheme (keeps layout options). */
    public void brandColors() {
        accent.set(BRAND_ACCENT); accent2.set(BRAND_ACCENT2); glowColor.set(BRAND_GLOW);
        panel.reset(); surface.reset(); textColor.reset();
        textHeading.reset(); textDesc.reset(); textValue.reset(); textSecondary.reset(); textInactive.reset(); textActive.reset();
    }
}
