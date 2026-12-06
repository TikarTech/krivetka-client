package dev.krivetka.client.module.ui;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.font.FontReplacer;
import dev.krivetka.client.setting.*;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

/** Replaces the Minecraft font everywhere (menus, chat, inventory, item names, tooltips, tab list, subtitles). */
public final class FontModule extends Module {
    public static FontModule INSTANCE;
    public static final String USER_PREFIX = dev.krivetka.client.render.font.FontFamilies.USER_PREFIX;

    public final ModeSetting font;
    public final ModeSetting weight = mode("weight", "Weight", "Font weight (variable fonts support every weight, others Regular/Bold)", "Medium", dev.krivetka.client.render.font.FontFamilies.WEIGHTS);
    public final NumberSetting size = num("size", "Size", "Glyph size in GUI pixels", 9, 6, 13, 0.5, " px");
    public final ModeSetting antialias = mode("antialias", "Antialiasing", "Off = crisp pixels, Auto = match GUI scale, High = extra smooth", "Auto", "Off", "Auto", "High");
    public final NumberSetting shiftY = num("shift_y", "Vertical offset", "Move glyphs up/down to align with the vanilla baseline", 1, -2, 3, 0.5, " px");

    private String appliedKey = "";

    public FontModule() {
        super("font_replace", "Custom Font", "Replace the Minecraft font everywhere with a smooth TrueType font (Cyrillic supported)", Category.INTERFACE, false);
        List<String> modes = dev.krivetka.client.render.font.FontFamilies.names();
        font = add(new ModeSetting("font", "Font", "Font family. Put your own .ttf/.otf files into config/krivetka/fonts", "Onest", modes.toArray(String[]::new)));
        INSTANCE = this;
    }

    public float oversample() {
        int gs = 2;
        try { gs = Math.max(1, (int) MinecraftClient.getInstance().getWindow().getScaleFactor()); } catch (Throwable ignored) { }
        return switch (antialias.get()) {
            case "Off" -> 1f;
            case "High" -> Math.min(8, gs * 2);
            default -> Math.max(2, gs);
        };
    }

    private dev.krivetka.client.render.font.FontFamilies.Resolved resolved() {
        return dev.krivetka.client.render.font.FontFamilies.resolve(font.get(), dev.krivetka.client.render.font.FontFamilies.weightValue(weight.get()));
    }

    public int variableWeight() { var r = resolved(); return r == null ? 0 : r.weight(); }

    public String buildKey() {
        return font.get() + "|" + weight.get() + "|" + size.get() + "|" + oversample() + "|" + shiftY.get();
    }

    /** Raw bytes of the selected font file, or null. */
    public byte[] fontBytes() { var r = resolved(); return r == null ? null : r.bytes(); }

    /** Applies changes made in the ClickGUI (checked every tick, also while disabled to restore vanilla). */
    public static void pollStatic() { if (INSTANCE != null) INSTANCE.poll(); }

    public void poll() {
        String key = isEnabled() + "|" + buildKey();
        if (key.equals(appliedKey)) return;
        appliedKey = key;
        if (!isEnabled()) FontReplacer.invalidate();
        FontReplacer.refreshCaches();
    }
}
