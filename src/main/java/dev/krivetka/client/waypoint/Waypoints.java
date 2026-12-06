package dev.krivetka.client.waypoint;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.krivetka.client.config.DataStore;
import java.util.*;
import net.minecraft.client.MinecraftClient;

/** World Markers storage, per server / singleplayer world and dimension. Saved in config/krivetka/data/waypoints.json. */
public final class Waypoints {
    private Waypoints() {}

    public static final class Point {
        public String name; public double x, y, z; public String dim; public int color; public boolean visible = true; public String type = "marker"; public long created;
        public Point(String name, double x, double y, double z, String dim, int color, String type) { this.name = name; this.x = x; this.y = y; this.z = z; this.dim = dim; this.color = color; this.type = type; this.created = System.currentTimeMillis(); }
        public boolean death() { return "death".equals(type); }
    }

    private static final Map<String, List<Point>> BY_WORLD = new HashMap<>();
    private static boolean loaded;

    public static String worldKey() {
        MinecraftClient mc = MinecraftClient.getInstance();
        try {
            if (mc.isInSingleplayer() && mc.getServer() != null) return "sp:" + mc.getServer().getSaveProperties().getLevelName();
            var e = mc.getCurrentServerEntry();
            return "mp:" + (e == null ? "unknown" : e.address.toLowerCase(Locale.ROOT));
        } catch (Throwable t) { return "unknown"; }
    }

    public static String dim() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.world == null ? "" : mc.world.getRegistryKey().getValue().toString();
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        JsonObject o = DataStore.read("waypoints");
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            if (!e.getValue().isJsonArray()) continue;
            List<Point> list = new ArrayList<>();
            for (JsonElement el : e.getValue().getAsJsonArray()) {
                try {
                    JsonObject p = el.getAsJsonObject();
                    Point pt = new Point(p.get("name").getAsString(), p.get("x").getAsDouble(), p.get("y").getAsDouble(), p.get("z").getAsDouble(),
                            p.get("dim").getAsString(), p.has("color") ? p.get("color").getAsInt() : 0xFFFF7A2E, p.has("type") ? p.get("type").getAsString() : "marker");
                    if (p.has("visible")) pt.visible = p.get("visible").getAsBoolean();
                    if (p.has("created")) pt.created = p.get("created").getAsLong();
                    list.add(pt);
                } catch (Exception ignored) { }
            }
            BY_WORLD.put(e.getKey(), list);
        }
    }

    public static void save() {
        JsonObject o = new JsonObject();
        for (var e : BY_WORLD.entrySet()) {
            JsonArray a = new JsonArray();
            for (Point p : e.getValue()) {
                JsonObject j = new JsonObject();
                j.addProperty("name", p.name); j.addProperty("x", p.x); j.addProperty("y", p.y); j.addProperty("z", p.z);
                j.addProperty("dim", p.dim); j.addProperty("color", p.color); j.addProperty("visible", p.visible); j.addProperty("type", p.type); j.addProperty("created", p.created);
                a.add(j);
            }
            o.add(e.getKey(), a);
        }
        DataStore.write("waypoints", o);
    }

    /** All points of the current world (all dimensions). */
    public static List<Point> all() { load(); return BY_WORLD.computeIfAbsent(worldKey(), k -> new ArrayList<>()); }

    /** Points of the current world in the current dimension. */
    public static List<Point> here() {
        String d = dim();
        List<Point> out = new ArrayList<>();
        for (Point p : all()) if (p.dim.equals(d)) out.add(p);
        return out;
    }

    public static Point add(String name, double x, double y, double z, int color, String type) {
        Point p = new Point(name, x, y, z, dim(), color, type);
        all().add(p);
        save();
        return p;
    }

    public static void remove(Point p) { all().remove(p); save(); }

    public static String freeName(String base) {
        Set<String> names = new HashSet<>();
        for (Point p : all()) names.add(p.name);
        if (!names.contains(base)) return base;
        for (int i = 2; ; i++) if (!names.contains(base + " " + i)) return base + " " + i;
    }
}
