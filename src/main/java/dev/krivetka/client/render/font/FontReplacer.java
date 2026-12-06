package dev.krivetka.client.render.font;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.ui.FontModule;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.*;
import net.minecraft.util.Identifier;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FreeType;

/**
 * Replaces the vanilla default font (menus, chat, inventory, tooltips, tab list, subtitles ...) with a TrueType font.
 * Our storage contains the chosen TTF first and then every vanilla default provider, so glyphs missing from the
 * TTF (symbols, rare scripts) still render with vanilla glyphs.
 */
public final class FontReplacer {
    private FontReplacer() {}

    private static FontStorage storage;
    private static TrueTypeFont ttf;
    private static String builtKey;
    private static boolean failed;
    private static int generation;
    /** Times the replacement storage was handed to the text renderer (tests). */
    public static long served;

    /** Called from the FontManager mixin for every glyph-provider lookup. */
    public static FontStorage storageFor(FontManager fm, Identifier id) {
        if (!MinecraftClient.DEFAULT_FONT_ID.equals(id)) return null;
        FontModule m = FontModule.INSTANCE;
        if (m == null || !m.isEnabled()) return null;
        String key = m.buildKey();
        if (storage == null || !key.equals(builtKey)) {
            if (failed && key.equals(builtKey)) return null;
            rebuild(fm, m, key);
        }
        if (storage != null) served++;
        return storage;
    }

    public static boolean active() { return storage != null && FontModule.INSTANCE != null && FontModule.INSTANCE.isEnabled(); }

    private static void rebuild(FontManager fm, FontModule m, String key) {
        closeOwn();
        builtKey = key;
        failed = false;
        try {
            FontStorage vanilla = fm.fontStorages.get(MinecraftClient.DEFAULT_FONT_ID);
            byte[] bytes = m.fontBytes();
            if (bytes == null) throw new IllegalStateException("font file not found: " + m.font.get());
            ttf = load(bytes, m.size.f(), m.oversample(), m.shiftY.f(), m.variableWeight());
            List<Font.FontFilterPair> fonts = new ArrayList<>();
            fonts.add(new Font.FontFilterPair(ttf, FontFilterType.FilterMap.NO_FILTER));
            if (vanilla != null) fonts.addAll(vanilla.allFonts);
            FontStorage st = new FontStorage(new GlyphBaker(fm.textureManager, Identifier.of(KrivetkaClient.MOD_ID, "font_replace_" + (generation++))));
            st.setFonts(fonts, FontManager.getActiveFilters(MinecraftClient.getInstance().options));
            storage = st;
            KrivetkaClient.LOG.info("Font replacement active: {}", key);
        } catch (Throwable t) {
            failed = true;
            closeOwn();
            KrivetkaClient.LOG.error("Font replacement failed ({}), using vanilla font", key, t);
        }
    }

    static TrueTypeFont load(byte[] bytes, float size, float oversample, float shiftY, int weight) {
        ByteBuffer buf = MemoryUtil.memAlloc(bytes.length);
        buf.put(bytes).flip();
        FT_Face face = null;
        try {
            synchronized (FreeTypeUtil.LOCK) {
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    PointerBuffer pb = stack.mallocPointer(1);
                    FreeTypeUtil.checkFatalError(FreeType.FT_New_Memory_Face(FreeTypeUtil.initialize(), buf, 0L, pb), "Initializing font face");
                    face = FT_Face.create(pb.get());
                }
                FreeTypeUtil.checkFatalError(FreeType.FT_Select_Charmap(face, FreeType.FT_ENCODING_UNICODE), "Find unicode charmap");
                if (weight > 0) VariableFonts.setWeight(face, weight);
                return new TrueTypeFont(buf, face, size, oversample, 0f, shiftY, "");
            }
        } catch (RuntimeException e) {
            synchronized (FreeTypeUtil.LOCK) { if (face != null) FreeType.FT_Done_Face(face); }
            MemoryUtil.memFree(buf);
            throw e;
        }
    }

    /** Drops the replacement (e.g. before a resource reload closes the vanilla fonts it references). */
    public static void invalidate() {
        closeOwn();
        builtKey = null;
        failed = false;
    }

    /** Forces text renderers to look the default font up again (after toggling or changing settings). */
    public static void refreshCaches() {
        MinecraftClient mc = MinecraftClient.getInstance();
        FontManager fm = mc.fontManager;
        if (fm == null) return;
        try { fm.anyFonts.clear(); fm.advanceValidatedFonts.clear(); } catch (Throwable t) { KrivetkaClient.LOG.warn("Font cache refresh failed", t); }
        if (mc.inGameHud != null) mc.inGameHud.getChatHud().reset();
        if (mc.currentScreen != null) mc.currentScreen.resize(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
    }

    private static void closeOwn() {
        if (storage != null) { try { storage.close(); } catch (Throwable ignored) { } storage = null; }
        if (ttf != null) { try { ttf.close(); } catch (Throwable ignored) { } ttf = null; }
    }

    /** User fonts: config/krivetka/fonts/*.ttf|*.otf */
    public static Path userDir() { return FabricLoader.getInstance().getConfigDir().resolve("krivetka").resolve("fonts"); }

    public static List<String> userFonts() {
        List<String> out = new ArrayList<>();
        try {
            Files.createDirectories(userDir());
            try (var s = Files.list(userDir())) {
                s.map(p -> p.getFileName().toString()).filter(n -> n.toLowerCase().endsWith(".ttf") || n.toLowerCase().endsWith(".otf")).sorted().forEach(out::add);
            }
        } catch (Exception e) { KrivetkaClient.LOG.warn("Cannot list user fonts", e); }
        return out;
    }
}
