package dev.krivetka.client.module.ui;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.font.FontFamilies;
import dev.krivetka.client.render.font.FontReplacer;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;

/** Interface &amp; HUD fonts: family, weight and size for client menus and for HUD elements (per element override in the HUD editor). */
public final class UiFontsModule extends Module {
    public static UiFontsModule INSTANCE;
    public final ModeSetting menuFont, hudFont;
    public final ModeSetting menuWeight = mode("menu_weight", "Menu weight", "Weight of normal menu text", "Medium", FontFamilies.WEIGHTS);
    public final ModeSetting menuBold = mode("menu_bold", "Menu heading weight", "Weight of titles and headings", "Bold", FontFamilies.WEIGHTS);
    public final NumberSetting menuSize = num("menu_size", "Menu text size", "Glyph size of menu text", 9, 7, 11, 0.5, " px");
    public final ModeSetting hudWeight = mode("hud_weight", "HUD weight", "Weight of HUD text", "Medium", FontFamilies.WEIGHTS);
    public final ModeSetting hudBold = mode("hud_bold", "HUD bold weight", "Weight of bold HUD text (titles, values)", "Bold", FontFamilies.WEIGHTS);
    public final NumberSetting hudSize = num("hud_size", "HUD text size", "Glyph size of HUD text", 9, 7, 11, 0.5, " px");
    public final ModeSetting smoothing = mode("smoothing", "Smoothing", "Off = crisp pixels, Auto = match GUI scale, High = extra smooth", "Auto", "Off", "Auto", "High");
    public final ActionSetting open = action("open", "Open font picker", "Live preview of every font for menus and HUD", () -> dev.krivetka.client.gui.tools.FontsScreen.open());
    private String applied = "";

    public UiFontsModule() {
        super("ui_fonts", "Interface Fonts", "Fonts of KRIVETKA menus and HUD: family, weight, size, preview", Category.INTERFACE, true);
        String[] names = FontFamilies.names().toArray(String[]::new);
        menuFont = add(new ModeSetting("menu_font", "Menu font", "Font of client menus", "Manrope", names));
        hudFont = add(new ModeSetting("hud_font", "HUD font", "Default font of HUD elements (each element can override it)", "Onest", names));
        INSTANCE = this;
    }
    @Override public boolean toggleable() { return false; }

    public int menuW() { return FontFamilies.weightValue(menuWeight.get()); }
    public int menuBoldW() { return FontFamilies.weightValue(menuBold.get()); }
    public int hudW() { return FontFamilies.weightValue(hudWeight.get()); }
    public int hudBoldW() { return FontFamilies.weightValue(hudBold.get()); }
    /** Vertical shift that keeps glyphs centred in the 9px vanilla line for any size. */
    public float shift(float size) { return Math.round((1f + (9f - size) * 0.5f) * 2f) / 2f; }

    public float oversample() {
        int gs = 2;
        try { gs = Math.max(1, (int) MinecraftClient.getInstance().getWindow().getScaleFactor()); } catch (Throwable ignored) { }
        return switch (smoothing.get()) { case "Off" -> 1f; case "High" -> Math.min(8, gs * 2); default -> Math.max(2, gs); };
    }

    public void addUserFont(String mode) { menuFont.addMode(mode); hudFont.addMode(mode); }
    public void removeUserFont(String mode) { menuFont.removeMode(mode); hudFont.removeMode(mode); }

    /** Re-applies changed settings (called every tick, cheap). */
    public static void pollStatic() {
        UiFontsModule m = INSTANCE;
        if (m == null) return;
        String k = m.menuFont.get() + m.menuWeight.get() + m.menuBold.get() + m.menuSize.get() + m.hudFont.get() + m.hudWeight.get() + m.hudBold.get() + m.hudSize.get() + m.oversample();
        if (k.equals(m.applied)) return;
        m.applied = k;
        FontReplacer.refreshCaches();
    }
}
