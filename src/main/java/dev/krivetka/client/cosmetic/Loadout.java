package dev.krivetka.client.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/** Ordered list of worn cosmetics (render order = list order) with per-cosmetic parameters. */
public final class Loadout {
    public static final int MAX = 32;

    public static final class Entry {
        public final CosmeticDef def;
        public CosParams params;
        public boolean visible = true;
        public Entry(CosmeticDef def, CosParams params) { this.def = def; this.params = params; }
        public Entry copy() { Entry e = new Entry(def, params.copy()); e.visible = visible; return e; }
    }

    public final List<Entry> entries = new ArrayList<>();

    public Entry find(String id) { for (Entry e : entries) if (e.def.id.equals(id)) return e; return null; }
    public boolean has(String id) { return find(id) != null; }
    public boolean isEmpty() { return entries.isEmpty(); }
    public int size() { return entries.size(); }

    /** Entries that would be replaced when adding def (same exclusive slot). */
    public List<Entry> conflicts(CosmeticDef def) {
        List<Entry> out = new ArrayList<>();
        if (def.slot == null) return out;
        for (Entry e : entries) if (e.def != def && def.slot.equals(e.def.slot)) out.add(e);
        return out;
    }

    /** Soft overlaps (same zone) for the studio warning. */
    public List<Entry> overlaps(CosmeticDef def) {
        List<Entry> out = new ArrayList<>();
        if (def.zone == null) return out;
        for (Entry e : entries) if (e.def != def && def.zone.equals(e.def.zone)) out.add(e);
        return out;
    }

    /** Adds (or keeps) the cosmetic; same-slot entries are removed. Returns the removed entries. */
    public List<Entry> add(CosmeticDef def, CosParams params) {
        List<Entry> removed = conflicts(def);
        entries.removeAll(removed);
        if (!has(def.id) && entries.size() < MAX) entries.add(new Entry(def, params));
        return removed;
    }

    public void remove(String id) { entries.removeIf(e -> e.def.id.equals(id)); }

    public void move(int index, int delta) {
        int j = index + delta;
        if (index < 0 || index >= entries.size() || j < 0 || j >= entries.size()) return;
        Entry e = entries.remove(index);
        entries.add(j, e);
    }

    public Loadout copy() { Loadout l = new Loadout(); for (Entry e : entries) l.entries.add(e.copy()); return l; }

    public int cost() { int c = 0; for (Entry e : entries) if (e.visible) c += e.def.cost; return c; }

    public JsonArray toJson() {
        JsonArray a = new JsonArray();
        for (Entry e : entries) {
            JsonObject o = new JsonObject();
            o.addProperty("id", e.def.id);
            o.add("p", e.params.toJson());
            if (!e.visible) o.addProperty("hidden", true);
            a.add(o);
        }
        return a;
    }

    /** Parses a loadout; unknown ids are skipped, conflicting slots keep the first, params are clamped. */
    public static Loadout fromJson(JsonElement el) {
        Loadout l = new Loadout();
        if (el == null || !el.isJsonArray()) return l;
        for (JsonElement x : el.getAsJsonArray()) {
            if (!x.isJsonObject() || l.entries.size() >= MAX) continue;
            JsonObject o = x.getAsJsonObject();
            try {
                CosmeticDef d = Catalog.get(o.get("id").getAsString());
                if (d == null || l.has(d.id) || !l.conflicts(d).isEmpty()) continue;
                Entry e = new Entry(d, d.freshParams().read(o.has("p") && o.get("p").isJsonObject() ? o.getAsJsonObject("p") : null));
                e.visible = !(o.has("hidden") && o.get("hidden").getAsBoolean());
                l.entries.add(e);
            } catch (Exception ignored) { }
        }
        return l;
    }
}
