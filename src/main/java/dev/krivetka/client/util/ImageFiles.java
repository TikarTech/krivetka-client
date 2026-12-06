package dev.krivetka.client.util;

import dev.krivetka.client.KrivetkaClient;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * Loads user image files (PNG, JPG, BMP, TGA, GIF first frame via stb_image) into GUI textures.
 * WEBP (static, lossy and lossless) is decoded by the bundled TwelveMonkeys ImageIO plugin (registered explicitly, because
 * ServiceLoader does not see jar-in-jar plugins under Fabric's class loader).
 * Textures are cached per file and reloaded when the file changes.
 */
public final class ImageFiles {
    private ImageFiles() {}

    public record Img(Identifier id, int w, int h, long mtime) {}
    private static final Map<String, Img> CACHE = new HashMap<>();
    private static final Map<String, String> ERRORS = new HashMap<>();
    private static int counter;
    public static final String[] PATTERNS = {"*.png", "*.jpg", "*.jpeg", "*.webp", "*.bmp", "*.tga", "*.gif"};

    /** Returns the texture for the file, loading it if needed (render thread). Null on error, see {@link #error}. */
    public static Img get(Path p) {
        if (p == null) return null;
        String k = p.toAbsolutePath().toString();
        long mt;
        try { mt = Files.getLastModifiedTime(p).toMillis(); } catch (Exception e) { ERRORS.put(k, "File not found: " + p.getFileName()); release(k); return null; }
        Img c = CACHE.get(k);
        if (c != null && c.mtime == mt) return c;
        if (c == null && ERRORS.containsKey(k + "@" + mt)) return null;
        release(k);
        try {
            NativeImage img = decode(p);
            Identifier id = Identifier.of(KrivetkaClient.MOD_ID, "user_image_" + (counter++));
            NativeImageBackedTexture tex = new NativeImageBackedTexture(() -> "krivetka user image", img);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, tex);
            Img r = new Img(id, img.getWidth(), img.getHeight(), mt);
            CACHE.put(k, r); ERRORS.remove(k);
            return r;
        } catch (Throwable t) {
            String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            ERRORS.put(k, msg); ERRORS.put(k + "@" + mt, msg);
            KrivetkaClient.LOG.warn("Cannot load image {}: {}", p, msg);
            return null;
        }
    }

    private static final Map<String, Img> THUMBS = new HashMap<>();
    private static long lastThumbFrame;

    /** Small (max 160 px wide) cached preview; decodes at most one new file per call frame to keep the UI smooth. */
    public static Img thumb(Path p) {
        String k = p.toAbsolutePath().toString();
        Img c = THUMBS.get(k);
        if (c != null) return c;
        long now = System.nanoTime();
        if (now - lastThumbFrame < 12_000_000L) return null;
        lastThumbFrame = now;
        try {
            NativeImage src = decode(p);
            int tw = Math.min(160, src.getWidth()), th = Math.max(1, src.getHeight() * tw / src.getWidth());
            NativeImage img = new NativeImage(tw, th, false);
            for (int y = 0; y < th; y++) for (int x = 0; x < tw; x++) img.setColorArgb(x, y, src.getColorArgb(x * src.getWidth() / tw, y * src.getHeight() / th));
            src.close();
            Identifier id = Identifier.of(KrivetkaClient.MOD_ID, "thumb_" + (counter++));
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "krivetka thumb", img));
            Img r = new Img(id, tw, th, 0);
            THUMBS.put(k, r);
            return r;
        } catch (Throwable t) {
            ERRORS.put(k, String.valueOf(t.getMessage()));
            Img none = new Img(null, 0, 0, 0);
            THUMBS.put(k, none);
            return none;
        }
    }

    public static void releaseThumb(Path p) {
        Img c = THUMBS.remove(p.toAbsolutePath().toString());
        if (c != null && c.id != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(c.id);
    }

    public static void releaseThumbs() { for (String k : new java.util.ArrayList<>(THUMBS.keySet())) releaseThumb(Path.of(k)); }

    public static String error(Path p) { return p == null ? null : ERRORS.get(p.toAbsolutePath().toString()); }

    /** Validates a file without creating a texture. Returns null when it can be loaded, else the reason. */
    public static String check(Path p) {
        try { decode(p).close(); return null; } catch (Throwable t) { return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage(); }
    }

    private static void release(String k) {
        Img c = CACHE.remove(k);
        if (c != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(c.id);
    }

    static NativeImage decode(Path p) throws Exception {
        if (!Files.isRegularFile(p)) throw new IllegalArgumentException("File not found: " + p.getFileName());
        long size = Files.size(p);
        if (size > 32L * 1024 * 1024) throw new IllegalArgumentException("Image is larger than 32 MB");
        byte[] data = Files.readAllBytes(p);
        String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
        boolean webp = data.length > 12 && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F' && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P';
        if (webp || name.endsWith(".webp")) return viaImageIO(data, "WEBP");
        ByteBuffer buf = MemoryUtil.memAlloc(data.length);
        try (MemoryStack st = MemoryStack.stackPush()) {
            buf.put(data).flip();
            IntBuffer w = st.mallocInt(1), h = st.mallocInt(1), ch = st.mallocInt(1);
            ByteBuffer px = STBImage.stbi_load_from_memory(buf, w, h, ch, 4);
            if (px == null) {
                String why = STBImage.stbi_failure_reason();
                try { return viaImageIO(data, "image"); } catch (Exception e) { throw new IllegalArgumentException("Unsupported image (" + why + ")"); }
            }
            try {
                int iw = w.get(0), ih = h.get(0);
                if (iw > 8192 || ih > 8192) throw new IllegalArgumentException("Image is larger than 8192 px");
                NativeImage img = new NativeImage(iw, ih, false);
                for (int y = 0; y < ih; y++) for (int x = 0; x < iw; x++) {
                    int i = (y * iw + x) * 4;
                    int r = px.get(i) & 255, g = px.get(i + 1) & 255, b = px.get(i + 2) & 255, a = px.get(i + 3) & 255;
                    img.setColorArgb(x, y, (a << 24) | (r << 16) | (g << 8) | b);
                }
                return img;
            } finally { STBImage.stbi_image_free(px); }
        } finally { MemoryUtil.memFree(buf); }
    }

    private static volatile boolean webpRegistered;

    /** Registers the bundled WEBP reader with ImageIO (idempotent). Returns false if the plugin is missing. */
    public static boolean webpSupported() {
        if (webpRegistered) return true;
        synchronized (ImageFiles.class) {
            if (webpRegistered) return true;
            try {
                javax.imageio.spi.IIORegistry.getDefaultInstance().registerServiceProvider(new com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi());
                webpRegistered = true;
            } catch (Throwable t) { return false; }
        }
        return true;
    }

    private static NativeImage viaImageIO(byte[] data, String what) throws Exception {
        webpSupported();
        java.awt.image.BufferedImage bi;
        try { bi = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(data)); } catch (Throwable t) { bi = null; }
        if (bi == null) {
            if (what.equals("WEBP")) throw new IllegalArgumentException("Could not decode this WEBP file (animated WEBP is not supported) - save it as PNG or JPG");
            throw new IllegalArgumentException("Unsupported image format");
        }
        NativeImage img = new NativeImage(bi.getWidth(), bi.getHeight(), false);
        for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) img.setColorArgb(x, y, bi.getRGB(x, y));
        return img;
    }
}
