package dev.krivetka.client.module.ui;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.BoolSetting;
import dev.krivetka.client.setting.ModeSetting;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;

/** Custom Minecraft GUI: restyles vanilla buttons, sliders and menu backgrounds with the client theme. */
public final class VanillaGuiModule extends Module {
    public static VanillaGuiModule INSTANCE;
    public final BoolSetting buttons = bool("buttons", "Buttons", "Rounded themed buttons in all vanilla menus", true);
    public final ModeSetting style = mode("style", "Button style", "", "Glass", "Glass", "Solid", "Outline", "Accent").visibleWhen(buttons::on);
    public final BoolSetting sliders = bool("sliders", "Sliders", "Themed sliders (options, volume, FOV...)", true);
    public final BoolSetting background = bool("background", "Menu background", "Use the KRIVETKA main menu background in vanilla menus outside of a world", true);
    public final BoolSetting hoverGlow = bool("hover_glow", "Hover glow", "Accent glow on hovered buttons", true);

    public VanillaGuiModule() { super("vanilla_gui", "Custom Minecraft GUI", "Restyles vanilla menus, buttons and sliders with the client theme", Category.INTERFACE, false); INSTANCE = this; }

    static boolean on() { return INSTANCE != null && INSTANCE.isEnabled(); }

    private static void box(DrawContext ctx, int x, int y, int w, int h, boolean hov, boolean active) {
        VanillaGuiModule m = INSTANCE;
        int r = Math.min(Theme.radius(), h / 2);
        int acc = Theme.accent();
        if (hov && active && m.hoverGlow.on() && Theme.glow()) Render2D.glow(ctx, x, y, w, h, r, 5, ColorUtil.withAlpha(acc, 70));
        switch (m.style.get()) {
            case "Solid" -> Render2D.roundRect(ctx, x, y, w, h, r, !active ? 0xFF1A1A22 : hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
            case "Outline" -> { Render2D.roundRect(ctx, x, y, w, h, r, hov ? 0x70101018 : 0x50101018); Render2D.roundOutline(ctx, x, y, w, h, r, 1, active ? ColorUtil.withAlpha(acc, hov ? 255 : 150) : 0x40FFFFFF); }
            case "Accent" -> Render2D.roundGradient(ctx, x, y, w, h, r, active ? ColorUtil.brighten(acc, hov ? 0.15f : 0f) : 0xFF2A2A33, active ? ColorUtil.brighten(Theme.accent2(), hov ? 0.15f : 0f) : 0xFF22222A);
            default -> { Render2D.roundRect(ctx, x, y, w, h, r, !active ? 0x90101016 : hov ? 0xD02C2C3A : 0xB01C1C26); Render2D.roundOutline(ctx, x, y, w, h, r, 1, hov && active ? ColorUtil.withAlpha(acc, 200) : 0x26FFFFFF); }
        }
    }

    public static boolean drawButton(DrawContext ctx, ClickableWidget w) {
        if (!on() || !INSTANCE.buttons.on()) return false;
        box(ctx, w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.isSelected(), w.active);
        return true;
    }

    public static boolean drawSlider(DrawContext ctx, SliderWidget s, double value) {
        if (!on() || !INSTANCE.sliders.on()) return false;
        int x = s.getX(), y = s.getY(), w = s.getWidth(), h = s.getHeight();
        boolean hov = s.isSelected();
        int r = Math.min(Theme.radius(), h / 2);
        Render2D.roundRect(ctx, x, y, w, h, r, hov ? 0xD02C2C3A : 0xB01C1C26);
        int fill = (int) Math.round((w - 4) * value);
        if (fill > 0) Render2D.roundGradientH(ctx, x + 2, y + 2, fill, h - 4, Math.max(0, r - 2), ColorUtil.withAlpha(Theme.accent(), 150), ColorUtil.withAlpha(Theme.accent2(), 150));
        int kx = x + 2 + fill - 3;
        Render2D.roundRect(ctx, Math.max(x + 1, Math.min(x + w - 7, kx)), y + 1, 6, h - 2, 3, 0xFFFFFFFF);
        if (hov) Render2D.roundOutline(ctx, x, y, w, h, r, 1, ColorUtil.withAlpha(Theme.accent(), 200));
        Render2D.centeredText(ctx, s.getMessage().getString(), x + w / 2, y + (h - 8) / 2, s.active ? 0xFFFFFFFF : 0xFFA0A0A0, true);
        return true;
    }

    /** Background for vanilla menus outside of a world. */
    public static boolean drawBackground(DrawContext ctx, Screen s) {
        if (!on() || !INSTANCE.background.on() || MinecraftClient.getInstance().world != null) return false;
        if (s.getClass().getName().startsWith("dev.krivetka")) return false;
        KrivetkaTitleScreen.drawMenuBackground(ctx, s.width, s.height);
        return true;
    }
}
