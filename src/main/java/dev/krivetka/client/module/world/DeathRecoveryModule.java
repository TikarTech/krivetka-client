package dev.krivetka.client.module.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.krivetka.client.config.DataStore;
import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.waypoint.Waypoints;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/** Death Recovery: remembers where you died, creates a death marker and guides you back (with World Markers / Death HUD). */
public final class DeathRecoveryModule extends Module implements GameEvents.Listener {
    public static DeathRecoveryModule INSTANCE;
    public record Death(double x, double y, double z, String dim, String world, long time, int items) {}
    private final BoolSetting marker = bool("marker", "Death marker", "Create a World Marker at the death point", true);
    private final BoolSetting chat = bool("chat", "Chat message", "Print the coordinates to your chat (only you see it)", true);
    private final BoolSetting notify = bool("notify", "Notification", "Show a notification with the coordinates", true);
    private final NumberSetting keep = num("keep", "Keep markers", "How many death markers to keep per world", 3, 1, 10, 1);
    private final BoolSetting autoRemove = bool("auto_remove", "Remove on arrival", "Delete the death marker when you get within 4 blocks", true);
    private static final List<Death> DEATHS = new ArrayList<>();
    private static boolean loaded;

    public DeathRecoveryModule() { super("death_recovery", "Death Recovery", "Saves your death point and helps you get back to your items", Category.WORLD, true); INSTANCE = this; }

    private static void load() {
        if (loaded) return;
        loaded = true;
        JsonObject o = DataStore.read("deaths");
        if (o.has("list")) for (var e : o.getAsJsonArray("list")) {
            try {
                JsonObject j = e.getAsJsonObject();
                DEATHS.add(new Death(j.get("x").getAsDouble(), j.get("y").getAsDouble(), j.get("z").getAsDouble(), j.get("dim").getAsString(), j.get("world").getAsString(), j.get("time").getAsLong(), j.has("items") ? j.get("items").getAsInt() : 0));
            } catch (Exception ignored) { }
        }
    }
    private static void save() {
        JsonArray a = new JsonArray();
        for (Death d : DEATHS) {
            JsonObject j = new JsonObject();
            j.addProperty("x", d.x); j.addProperty("y", d.y); j.addProperty("z", d.z); j.addProperty("dim", d.dim); j.addProperty("world", d.world); j.addProperty("time", d.time); j.addProperty("items", d.items);
            a.add(j);
        }
        JsonObject o = new JsonObject(); o.add("list", a);
        DataStore.write("deaths", o);
    }

    /** Last death in the current world, or null. */
    public static Death last() {
        load();
        String w = Waypoints.worldKey();
        for (int i = DEATHS.size() - 1; i >= 0; i--) if (DEATHS.get(i).world.equals(w)) return DEATHS.get(i);
        return null;
    }
    public static List<Death> all() { load(); return new ArrayList<>(DEATHS); }

    @Override public void onSelfDeath() {
        load();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        int items = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) if (!mc.player.getInventory().getStack(i).isEmpty()) items++;
        Death d = new Death(mc.player.getX(), mc.player.getY(), mc.player.getZ(), Waypoints.dim(), Waypoints.worldKey(), System.currentTimeMillis(), items);
        DEATHS.add(d);
        while (DEATHS.size() > 50) DEATHS.remove(0);
        save();
        String coords = (int) Math.floor(d.x) + " " + (int) Math.floor(d.y) + " " + (int) Math.floor(d.z);
        if (marker.on()) {
            Waypoints.add(Waypoints.freeName("Death"), d.x, d.y, d.z, 0xFFFF3B4E, "death");
            List<Waypoints.Point> deaths = new ArrayList<>();
            for (Waypoints.Point p : Waypoints.all()) if (p.death()) deaths.add(p);
            while (deaths.size() > keep.i()) Waypoints.remove(deaths.remove(0));
        }
        if (chat.on()) mc.inGameHud.getChatHud().addMessage(Text.literal("\u00a7c\u2620 \u00a77You died at \u00a7f" + coords + " \u00a78(" + d.dim.replace("minecraft:", "") + ")"));
        if (notify.on()) Notifications.push("You died", coords + "  " + d.dim.replace("minecraft:", ""), Notifications.Kind.WARNING, "Game");
    }

    @Override public void onTick() {
        if (!autoRemove.on()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || !mc.player.isAlive() || mc.player.age % 10 != 0) return;
        String dim = Waypoints.dim();
        for (Waypoints.Point p : new ArrayList<>(Waypoints.all())) {
            if (!p.death() || !p.dim.equals(dim)) continue;
            if (System.currentTimeMillis() - p.created < 5000) continue;
            if (mc.player.squaredDistanceTo(p.x, p.y, p.z) < 16) { Waypoints.remove(p); Notifications.push("Death point reached", p.name + " removed", Notifications.Kind.SUCCESS, "Game"); }
        }
    }
}
