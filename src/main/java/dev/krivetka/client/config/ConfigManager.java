package dev.krivetka.client.config;

import com.google.gson.*;
import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.notification.Notifications;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Stores everything under config/krivetka/:
 *   client.json          - active profile name
 *   profiles/<name>.json - module states, settings, keybinds, HUD layout and theme
 *   accounts.json        - offline profiles (handled by AccountManager)
 * Writes happen on a background thread; files are written atomically via a temp file.
 */
public final class ConfigManager {
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static final int VERSION = 2;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "KRIVETKA-Config-IO"); t.setDaemon(true); return t; });
    private static Path dir, profilesDir;
    private static String active = "default";
    private static volatile boolean dirty;
    private static int ticksSinceDirty;

    private ConfigManager() {}

    public static Path dir() { return dir; }

    public static void init() {
        dir = FabricLoader.getInstance().getConfigDir().resolve("krivetka");
        profilesDir = dir.resolve("profiles");
        try { Files.createDirectories(profilesDir); } catch (IOException e) { KrivetkaClient.LOG.error("Cannot create config dir", e); }
        ConfigBackup.startupBackup();
        JsonObject client = readJson(dir.resolve("client.json"));
        if (client != null && client.has("active") && client.get("active").isJsonPrimitive()) active = sanitize(client.get("active").getAsString());
        if (!Files.exists(profilePath(active))) active = "default";
        load(active, false);
    }

    public static String active() { return active; }

    public static List<String> profiles() {
        List<String> out = new ArrayList<>();
        try (var s = Files.list(profilesDir)) {
            s.filter(p -> p.getFileName().toString().endsWith(".json"))
             .forEach(p -> out.add(p.getFileName().toString().replace(".json", "")));
        } catch (IOException ignored) { }
        if (!out.contains(active)) out.add(active);
        Collections.sort(out);
        return out;
    }

    public static String sanitize(String name) {
        String s = name == null ? "" : name.trim().replaceAll("[^A-Za-z0-9_\\- ]", "");
        if (s.length() > 32) s = s.substring(0, 32);
        return s.isEmpty() ? "default" : s;
    }

    private static Path profilePath(String name) { return profilesDir.resolve(sanitize(name) + ".json"); }

    public static void markDirty() { if (dev.krivetka.client.ClientControl.destructed()) return; dirty = true; ticksSinceDirty = 0; }

    /** Debounced autosave, called each client tick. */
    public static void tick() {
        if (dirty && ++ticksSinceDirty >= 40) { dirty = false; saveAsync(); }
    }

    public static JsonObject snapshot() {
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        root.addProperty("client_version", KrivetkaClient.version());
        root.addProperty("saved_at", System.currentTimeMillis());
        JsonObject mods = new JsonObject();
        for (Module m : ModuleManager.all()) mods.add(m.id(), m.toJson());
        root.add("modules", mods);
        return root;
    }

    public static void saveAsync() {
        if (dev.krivetka.client.ClientControl.destructed()) return; // hidden client never overwrites the user's settings
        String json = GSON.toJson(snapshot()); // serialize on the main thread, write off-thread
        String name = active;
        IO.execute(() -> { writeAtomic(profilePath(name), json); writeClientJson(); });
    }

    public static void saveNow() {
        if (dev.krivetka.client.ClientControl.destructed()) return;
        writeAtomic(profilePath(active), GSON.toJson(snapshot()));
        writeClientJson();
    }

    private static void writeClientJson() {
        JsonObject c = new JsonObject();
        c.addProperty("active", active);
        writeAtomic(dir.resolve("client.json"), GSON.toJson(c));
    }

    /** Loads a profile. Missing → defaults. Corrupt → backed up, defaults loaded, user notified. */
    public static boolean load(String name, boolean notify) {
        name = sanitize(name);
        Path p = profilePath(name);
        for (Module m : ModuleManager.all()) m.resetToDefaults();
        boolean ok = true;
        if (Files.exists(p)) {
            JsonObject root = readJson(p);
            if (root == null || !root.has("modules") || !root.get("modules").isJsonObject()) {
                ok = false;
                backupCorrupt(p);
                Notifications.push("Config damaged", "'" + name + "' was reset. Backup saved.", Notifications.Kind.ERROR, "Configs");
            } else if (root.has("version") && root.get("version").isJsonPrimitive() && root.get("version").getAsInt() > VERSION) {
                ok = false;
                Notifications.push("Newer config", "'" + name + "' was made by a newer KRIVETKA version; loaded what is compatible.", Notifications.Kind.WARNING, "Configs");
                applyModules(root.getAsJsonObject("modules"), name);
            } else {
                JsonObject mods = root.getAsJsonObject("modules");
                for (Module m : ModuleManager.all()) {
                    JsonElement e = mods.get(m.id());
                    if (e != null && e.isJsonObject()) {
                        try { m.fromJson(e.getAsJsonObject()); }
                        catch (Exception ex) { KrivetkaClient.LOG.warn("Bad settings for {} in {}, using defaults", m.id(), name, ex); m.resetToDefaults(); }
                    }
                }
            }
        }
        active = name;
        if (notify && ok) Notifications.push("Config loaded", name, Notifications.Kind.SUCCESS, "Configs");
        saveAsync();
        return ok;
    }

    public static boolean create(String name) {
        name = sanitize(name);
        if (Files.exists(profilePath(name))) return false;
        saveNow();                 // keep the current profile
        active = name;             // new profile starts as a copy of the current state
        saveNow();
        Notifications.push("Config created", name, Notifications.Kind.SUCCESS, "Configs");
        return true;
    }

    public static boolean delete(String name) {
        name = sanitize(name);
        if (name.equals(active)) return false;
        try { Files.deleteIfExists(profilePath(name)); Notifications.push("Config deleted", name, Notifications.Kind.INFO, "Configs"); return true; }
        catch (IOException e) { Notifications.error("Delete failed", e.getMessage()); return false; }
    }

    public static void resetActive() {
        for (Module m : ModuleManager.all()) m.resetToDefaults();
        saveAsync();
        Notifications.push("Settings reset", active, Notifications.Kind.INFO, "Configs");
    }

    private static void applyModules(JsonObject mods, String name) {
        for (Module m : ModuleManager.all()) {
            JsonElement e = mods.get(m.id());
            if (e != null && e.isJsonObject()) {
                try { m.fromJson(e.getAsJsonObject()); }
                catch (Exception ex) { KrivetkaClient.LOG.warn("Bad settings for {} in {}, using defaults", m.id(), name, ex); m.resetToDefaults(); }
            }
        }
    }

    public static Path profilesDir() { return profilesDir; }
    public static Path profileFile(String name) { return profilePath(name); }
    public static boolean exists(String name) { return Files.exists(profilePath(name)); }

    /** Returns a free profile name based on the given one ("name 2", "name 3" ...). */
    public static String freeName(String base) {
        base = sanitize(base);
        if (!exists(base)) return base;
        for (int i = 2; i < 1000; i++) { String n = sanitize(base.length() > 28 ? base.substring(0, 28) : base) + " " + i; if (!exists(n)) return n; }
        return base + System.currentTimeMillis() % 1000;
    }

    public static boolean duplicate(String name) {
        name = sanitize(name);
        if (name.equals(active)) saveNow();
        String target = freeName(name);
        try { Files.copy(profilePath(name), profilePath(target)); Notifications.push("Config duplicated", target, Notifications.Kind.SUCCESS, "Configs"); return true; }
        catch (IOException e) { Notifications.push("Duplicate failed", e.getMessage(), Notifications.Kind.ERROR, "Configs"); return false; }
    }

    public static boolean rename(String from, String to) {
        from = sanitize(from); to = sanitize(to);
        if (from.equals(to)) return true;
        if (exists(to)) { Notifications.push("Rename failed", "'" + to + "' already exists", Notifications.Kind.WARNING, "Configs"); return false; }
        if (from.equals(active)) saveNow();
        try {
            Files.move(profilePath(from), profilePath(to));
            if (from.equals(active)) { active = to; writeClientJson(); }
            Notifications.push("Config renamed", from + " \u2192 " + to, Notifications.Kind.SUCCESS, "Configs");
            return true;
        } catch (IOException e) { Notifications.push("Rename failed", e.getMessage(), Notifications.Kind.ERROR, "Configs"); return false; }
    }

    public static Path exportsDir() { Path d = dir.resolve("exports"); try { Files.createDirectories(d); } catch (IOException ignored) { } return d; }

    /** Writes the profile (current state if active) to target. */
    public static boolean exportTo(String name, Path target) {
        name = sanitize(name);
        try {
            String json = name.equals(active) ? GSON.toJson(snapshot()) : Files.readString(profilePath(name), StandardCharsets.UTF_8);
            Files.createDirectories(target.toAbsolutePath().getParent());
            writeAtomic(target, json);
            Notifications.push("Config exported", target.getFileName().toString(), Notifications.Kind.SUCCESS, "Configs");
            return true;
        } catch (Exception e) { Notifications.push("Export failed", String.valueOf(e.getMessage()), Notifications.Kind.ERROR, "Configs"); return false; }
    }

    /** Validates and copies an exported config into the profiles folder. Returns the new profile name or null. */
    public static String importFrom(Path src) {
        try {
            if (src == null || !Files.isRegularFile(src)) throw new IOException("File not found");
            if (Files.size(src) > 8L * 1024 * 1024) throw new IOException("File is too large for a config");
            JsonElement e = JsonParser.parseString(Files.readString(src, StandardCharsets.UTF_8));
            if (!e.isJsonObject() || !e.getAsJsonObject().has("modules") || !e.getAsJsonObject().get("modules").isJsonObject())
                throw new IOException("Not a KRIVETKA config (no modules section)");
            JsonObject root = e.getAsJsonObject();
            if (root.has("version") && root.get("version").getAsInt() > VERSION) throw new IOException("Made by a newer KRIVETKA version");
            String base = src.getFileName().toString().replaceAll("(?i)\\.json$", "");
            String name = freeName(base);
            writeAtomic(profilePath(name), GSON.toJson(root));
            Notifications.push("Config imported", name, Notifications.Kind.SUCCESS, "Configs");
            return name;
        } catch (Exception ex) {
            Notifications.push("Import failed", String.valueOf(ex.getMessage()), Notifications.Kind.ERROR, "Configs");
            return null;
        }
    }

    /** Reloads the active profile from disk (used after restoring a backup or pulling a sync). */
    public static void reloadActive() { load(active, false); }

    public static JsonObject readJson(Path p) {
        if (!Files.exists(p)) return null;
        try {
            JsonElement e = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
            return e.isJsonObject() ? e.getAsJsonObject() : null;
        } catch (Exception e) {
            KrivetkaClient.LOG.warn("Failed to read {}", p, e);
            return null;
        }
    }

    public static void backupCorrupt(Path p) {
        try { Files.move(p, p.resolveSibling(p.getFileName() + ".corrupt-" + System.currentTimeMillis()), StandardCopyOption.REPLACE_EXISTING); }
        catch (IOException e) { KrivetkaClient.LOG.warn("Could not back up {}", p, e); }
    }

    public static void writeAtomic(Path target, String content) {
        try {
            Files.createDirectories(target.getParent());
            Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.writeString(tmp, content, StandardCharsets.UTF_8);
            try { Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) {
            KrivetkaClient.LOG.error("Failed to write {}", target, e);
        }
    }

    public static void submit(Runnable r) { IO.execute(r); }
}
