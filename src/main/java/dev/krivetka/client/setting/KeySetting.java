package dev.krivetka.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** An extra key binding owned by a module (e.g. stopwatch start/pause). -1 = unbound. */
public final class KeySetting extends Setting<Integer> {
    public KeySetting(String id, String name, String desc, int def) { super(id, name, desc, def); }
    public int key() { return value; }
    public boolean bound() { return value >= 0; }
    @Override public JsonElement toJson() { return new JsonPrimitive(value); }
    @Override public void fromJson(JsonElement e) {
        try { if (e != null && e.isJsonPrimitive()) value = e.getAsInt(); } catch (Exception ignored) { }
    }
}
