package dev.krivetka.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Short free-form text (custom labels, client name ...). */
public final class TextSetting extends Setting<String> {
    private final int maxLength;
    public TextSetting(String id, String name, String desc, String def, int maxLength) { super(id, name, desc, def); this.maxLength = maxLength; }
    public int maxLength() { return maxLength; }
    @Override public void set(String v) {
        if (v == null) return;
        v = v.replaceAll("[\\p{Cntrl}]", "");
        value = v.length() > maxLength ? v.substring(0, maxLength) : v;
    }
    @Override public JsonElement toJson() { return new JsonPrimitive(value); }
    @Override public void fromJson(JsonElement e) {
        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) set(e.getAsString());
    }
}
