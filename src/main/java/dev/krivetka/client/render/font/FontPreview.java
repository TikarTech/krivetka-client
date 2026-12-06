package dev.krivetka.client.render.font;

import dev.krivetka.client.KrivetkaClient;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** Validates TTF/OTF files, checks Cyrillic coverage and rasterises a preview line into a texture. */
public final class FontPreview {
    private FontPreview() {}

    public record Info(boolean valid, String error, boolean cyrillic, int missing, String family) {}
    public record Tex(Identifier id, int w, int h) {}
    private static final Map<String, Tex> TEX = new HashMap<>();
    private static final Map<String, Info> INFO = new HashMap<>();
    private static int counter;
    public static final String CYRILLIC = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя";

    public static Info info(String key, byte[] bytes) {
        return INFO.computeIfAbsent(key, k -> analyse(bytes));
    }

    public static Info analyse(byte[] bytes) {
        if (bytes == null || bytes.length < 12) return new Info(false, "File is empty or unreadable", false, 0, "");
        ByteBuffer buf = MemoryUtil.memAlloc(bytes.length);
        buf.put(bytes).flip();
        try (STBTTFontinfo fi = STBTTFontinfo.malloc()) {
            int off = STBTruetype.stbtt_GetFontOffsetForIndex(buf, 0);
            if (off < 0 || !STBTruetype.stbtt_InitFont(fi, buf, off)) return new Info(false, "Not a valid TrueType/OpenType font", false, 0, "");
            int missing = 0;
            for (int i = 0; i < CYRILLIC.length(); i++) if (STBTruetype.stbtt_FindGlyphIndex(fi, CYRILLIC.charAt(i)) == 0) missing++;
            if (STBTruetype.stbtt_FindGlyphIndex(fi, 'A') == 0) return new Info(false, "Font has no Latin glyphs (unicode cmap missing)", false, missing, "");
            return new Info(true, null, missing == 0, missing, "");
        } catch (Throwable t) {
            return new Info(false, "Cannot read font: " + t.getMessage(), false, 0, "");
        } finally { MemoryUtil.memFree(buf); }
    }

    /** Preview texture of {@code text} at {@code px} pixels height. Null if the font cannot be rendered. Render thread. */
    public static Tex preview(String key, byte[] bytes, String text, int px) {
        String k = key + "|" + text + "|" + px;
        Tex t = TEX.get(k);
        if (t != null || TEX.containsKey(k)) return t;
        TEX.put(k, null);
        if (bytes == null) return null;
        ByteBuffer buf = MemoryUtil.memAlloc(bytes.length);
        buf.put(bytes).flip();
        try (STBTTFontinfo fi = STBTTFontinfo.malloc(); MemoryStack st = MemoryStack.stackPush()) {
            int off = STBTruetype.stbtt_GetFontOffsetForIndex(buf, 0);
            if (off < 0 || !STBTruetype.stbtt_InitFont(fi, buf, off)) return null;
            float scale = STBTruetype.stbtt_ScaleForPixelHeight(fi, px);
            var asc = st.mallocInt(1); var desc = st.mallocInt(1); var gap = st.mallocInt(1);
            STBTruetype.stbtt_GetFontVMetrics(fi, asc, desc, gap);
            int baseline = Math.round(asc.get(0) * scale);
            int height = Math.max(1, Math.round((asc.get(0) - desc.get(0)) * scale)) + 2;
            var adv = st.mallocInt(1); var lsb = st.mallocInt(1);
            float width = 0;
            int[] cps = text.codePoints().toArray();
            for (int cp : cps) { STBTruetype.stbtt_GetCodepointHMetrics(fi, cp, adv, lsb); width += adv.get(0) * scale; }
            int w = Math.max(1, Math.min(2048, (int) Math.ceil(width) + 4));
            NativeImage img = new NativeImage(w, height, true);
            img.fillRect(0, 0, w, height, 0);
            float x = 1;
            var x0 = st.mallocInt(1); var y0 = st.mallocInt(1); var x1 = st.mallocInt(1); var y1 = st.mallocInt(1);
            for (int cp : cps) {
                STBTruetype.stbtt_GetCodepointBitmapBox(fi, cp, scale, scale, x0, y0, x1, y1);
                int gw = x1.get(0) - x0.get(0), gh = y1.get(0) - y0.get(0);
                if (gw > 0 && gh > 0) {
                    ByteBuffer g = MemoryUtil.memAlloc(gw * gh);
                    STBTruetype.stbtt_MakeCodepointBitmap(fi, g, gw, gh, gw, scale, scale, cp);
                    for (int yy = 0; yy < gh; yy++) for (int xx = 0; xx < gw; xx++) {
                        int a = g.get(yy * gw + xx) & 0xFF;
                        int dx = Math.round(x) + x0.get(0) + xx, dy = baseline + y0.get(0) + yy;
                        if (a > 0 && dx >= 0 && dx < w && dy >= 0 && dy < height) img.setColorArgb(dx, dy, (a << 24) | 0xFFFFFF);
                    }
                    MemoryUtil.memFree(g);
                }
                STBTruetype.stbtt_GetCodepointHMetrics(fi, cp, adv, lsb);
                x += adv.get(0) * scale;
            }
            Identifier id = Identifier.of(KrivetkaClient.MOD_ID, "font_preview_" + (counter++));
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "krivetka font preview", img));
            t = new Tex(id, w, height);
            TEX.put(k, t);
            return t;
        } catch (Throwable e) {
            KrivetkaClient.LOG.warn("Font preview failed: {}", e.toString());
            return null;
        } finally { MemoryUtil.memFree(buf); }
    }

    public static void forget(String key) {
        TEX.entrySet().removeIf(e -> {
            if (!e.getKey().startsWith(key + "|")) return false;
            if (e.getValue() != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(e.getValue().id());
            return true;
        });
        INFO.remove(key);
    }
}
