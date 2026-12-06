package dev.krivetka.client.cosmetic;

import com.google.gson.JsonObject;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.util.ColorUtil;

/** Per-cosmetic customisation: colours, size, speed, intensity, opacity, distance, offset, rotation, frequency, glow, parts. */
public final class CosParams {
    public static final String[] PALETTES = {"Solid", "Gradient", "Pulse", "Rainbow", "Theme", "Astolfo"};
    public static final String[] ROTATIONS = {"CW", "CCW", "Swing", "Off"};

    public int c1 = 0xFFFF7A3D, c2 = 0xFFFFD27A;
    public String palette = "Gradient";
    public float size = 1, speed = 1, intensity = 1, opacity = 1, distance = 1, rate = 1;
    public float ox, oy, oz;
    public String rotation = "CW";
    public boolean glow = true;
    /** Bit i = component i enabled. */
    public int parts = 0xFFFF;
    /** Index of the colour variant picked last (UI only). */
    public int variant;

    public CosParams copy() {
        CosParams p = new CosParams();
        p.c1 = c1; p.c2 = c2; p.palette = palette; p.size = size; p.speed = speed; p.intensity = intensity; p.opacity = opacity;
        p.distance = distance; p.rate = rate; p.ox = ox; p.oy = oy; p.oz = oz; p.rotation = rotation; p.glow = glow; p.parts = parts; p.variant = variant;
        return p;
    }

    public boolean part(int i) { return (parts & (1 << i)) != 0; }
    public void togglePart(int i) { parts ^= 1 << i; }

    /** Rotation direction sign (CW 1, CCW -1, Off 0); Swing returns 1 (see {@link #angle}). */
    public int dir() { return switch (rotation) { case "CCW" -> -1; case "Off" -> 0; default -> 1; }; }

    /** Animated rotation angle for a base angular speed (rad/s) at animation time t. */
    public double angle(double t, double radPerSec) {
        return switch (rotation) {
            case "Off" -> 0;
            case "CCW" -> -t * radPerSec;
            case "Swing" -> Math.sin(t * radPerSec * 0.5) * 1.2;
            default -> t * radPerSec;
        };
    }

    /** Colour at position off (0..1 along the effect) at wall-clock time; alpha includes opacity. */
    public int color(float off, double time) {
        int c = switch (palette) {
            case "Solid" -> c1;
            case "Pulse" -> ColorUtil.lerp(c1, c2, (float) (0.5 + 0.5 * Math.sin(time * 2.4 * Math.max(0.2, speed) + off * 2)));
            case "Rainbow" -> ColorUtil.fromHsv((float) (((time * 0.2 * Math.max(0.2, speed) + off) % 1.0 + 1) % 1.0), 0.65f, 1f, 255);
            case "Theme" -> ColorUtil.lerp(Theme.accent(), Theme.accent2(), (float) (0.5 + 0.5 * Math.sin(time * 1.2 + off * 6.28)));
            case "Astolfo" -> ColorUtil.fromHsv(0.48f + 0.42f * (float) (0.5 + 0.5 * Math.sin((time * 0.8 + off * 2.0) * Math.PI)), 0.55f, 1f, 255);
            default -> ColorUtil.lerp(c1, c2, Math.max(0, Math.min(1, off)));
        };
        return ColorUtil.withAlpha(c, Math.round(255 * opacity * ((c1 >>> 24) / 255f)));
    }

    private static float clamp(float v, float lo, float hi) { return Float.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v)); }

    public void sanitize() {
        size = clamp(size, 0.3f, 2.5f); speed = clamp(speed, 0, 3); intensity = clamp(intensity, 0.2f, 2); opacity = clamp(opacity, 0.1f, 1);
        distance = clamp(distance, 0.5f, 2); rate = clamp(rate, 0, 3); ox = clamp(ox, -1, 1); oy = clamp(oy, -1, 1); oz = clamp(oz, -1, 1);
        if (!java.util.Arrays.asList(PALETTES).contains(palette)) palette = "Gradient";
        if (!java.util.Arrays.asList(ROTATIONS).contains(rotation)) rotation = "CW";
        c1 |= 0xFF000000; c2 |= 0xFF000000;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("c1", c1); o.addProperty("c2", c2); o.addProperty("pal", palette);
        o.addProperty("size", r(size)); o.addProperty("speed", r(speed)); o.addProperty("int", r(intensity)); o.addProperty("op", r(opacity));
        o.addProperty("dist", r(distance)); o.addProperty("rate", r(rate));
        if (ox != 0) o.addProperty("ox", r(ox)); if (oy != 0) o.addProperty("oy", r(oy)); if (oz != 0) o.addProperty("oz", r(oz));
        o.addProperty("rot", rotation); o.addProperty("glow", glow); o.addProperty("parts", parts); o.addProperty("var", variant);
        return o;
    }
    private static float r(float v) { return Math.round(v * 1000) / 1000f; }

    /** Reads values over the defaults in this object; unknown / broken values keep the default. */
    public CosParams read(JsonObject o) {
        if (o == null) return this;
        try { if (o.has("c1")) c1 = o.get("c1").getAsInt(); } catch (Exception ignored) { }
        try { if (o.has("c2")) c2 = o.get("c2").getAsInt(); } catch (Exception ignored) { }
        try { if (o.has("pal")) palette = o.get("pal").getAsString(); } catch (Exception ignored) { }
        size = f(o, "size", size); speed = f(o, "speed", speed); intensity = f(o, "int", intensity); opacity = f(o, "op", opacity);
        distance = f(o, "dist", distance); rate = f(o, "rate", rate); ox = f(o, "ox", 0); oy = f(o, "oy", 0); oz = f(o, "oz", 0);
        try { if (o.has("rot")) rotation = o.get("rot").getAsString(); } catch (Exception ignored) { }
        try { if (o.has("glow")) glow = o.get("glow").getAsBoolean(); } catch (Exception ignored) { }
        try { if (o.has("parts")) parts = o.get("parts").getAsInt(); } catch (Exception ignored) { }
        try { if (o.has("var")) variant = o.get("var").getAsInt(); } catch (Exception ignored) { }
        sanitize();
        return this;
    }
    private static float f(JsonObject o, String k, float d) { try { return o.has(k) ? o.get(k).getAsFloat() : d; } catch (Exception e) { return d; } }

    /** A named two-colour palette (colour variant). */
    public record Variant(String name, int c1, int c2, String palette) {
        public Variant(String name, int c1, int c2) { this(name, c1, c2, "Gradient"); }
    }

    public static final Variant FIRE = new Variant("Fire", 0xFFFFD23F, 0xFFFF3A1F);
    public static final Variant ICE = new Variant("Ice", 0xFFFFFFFF, 0xFF7FD8FF);
    public static final Variant TOXIC = new Variant("Toxic", 0xFFB8FF4F, 0xFF1E9C3A);
    public static final Variant VOID = new Variant("Void", 0xFFB070FF, 0xFF2A0050);
    public static final Variant GOLD = new Variant("Gold", 0xFFFFF0A0, 0xFFD69A1E);
    public static final Variant ROSE = new Variant("Rose", 0xFFFFD1E8, 0xFFFF5FA2);
    public static final Variant OCEAN = new Variant("Ocean", 0xFF7FF3FF, 0xFF1A5BD8);
    public static final Variant SHADOW = new Variant("Shadow", 0xFF5A5A70, 0xFF0B0B12);
    public static final Variant HOLY = new Variant("Holy", 0xFFFFFFFF, 0xFFFFE6A0);
    public static final Variant NATURE = new Variant("Nature", 0xFFC8FF8A, 0xFF2F9E44);
    public static final Variant KRIVETKA = new Variant("KRIVETKA", 0xFFFF8A3D, 0xFFE0203A);
    public static final Variant NEON = new Variant("Neon", 0xFF00FFE0, 0xFFFF00C8);
    public static final Variant RAINBOW = new Variant("Rainbow", 0xFFFF5F5F, 0xFF5FA8FF, "Rainbow");
    public static final Variant[] COMMON = {FIRE, ICE, TOXIC, VOID, GOLD, ROSE, OCEAN, NEON, RAINBOW};
}
