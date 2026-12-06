package dev.krivetka.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** ARGB color. Stored as a hex string (#AARRGGBB). */
public final class ColorSetting extends Setting<Integer> {
    private final boolean alpha;
    public ColorSetting(String id, String name, String desc, int def, boolean allowAlpha) { super(id, name, desc, def); this.alpha = allowAlpha; }
    public ColorSetting(String id, String name, String desc, int def) { this(id, name, desc, def, false); }
    public boolean allowsAlpha() { return alpha; }
    public int argb() { return value; }
    public int rgb() { return value & 0xFFFFFF; }
    @Override public JsonElement toJson() { return new JsonPrimitive(String.format("#%08X", value)); }
    @Override public void fromJson(JsonElement e) {
        try {
            if (e != null && e.isJsonPrimitive()) {
                String s = e.getAsString().trim();
                if (s.startsWith("#")) s = s.substring(1);
                if (s.length() == 6) s = "FF" + s;
                if (s.length() == 8) value = (int) Long.parseLong(s, 16);
            }
        } catch (NumberFormatException ignored) { }
    }
}
