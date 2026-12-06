package dev.krivetka.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;

public final class ModeSetting extends Setting<String> {
    private final List<String> modes;

    public ModeSetting(String id, String name, String desc, String def, String... modes) {
        super(id, name, desc, def);
        this.modes = new java.util.ArrayList<>(List.of(modes));
    }
    public List<String> modes() { return java.util.Collections.unmodifiableList(modes); }
    /** Adds a mode at runtime (e.g. an imported font). */
    public void addMode(String m) { if (!modes.contains(m)) modes.add(m); }
    public void removeMode(String m) { if (modes.size() > 1 && modes.remove(m) && value.equals(m)) value = modes.get(0); }
    public boolean is(String m) { return value.equals(m); }
    public int index() { return Math.max(0, modes.indexOf(value)); }
    public void cycle(int dir) { value = modes.get(Math.floorMod(index() + dir, modes.size())); }
    @Override public void set(String v) { if (modes.contains(v)) value = v; }
    @Override public JsonElement toJson() { return new JsonPrimitive(value); }
    @Override public void fromJson(JsonElement e) {
        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) set(e.getAsString());
    }
}
