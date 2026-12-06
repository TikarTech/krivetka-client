package dev.krivetka.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Small JSON documents that are not module settings (markers, chat history, presets, stats ...),
 * stored in config/krivetka/data/<name>.json. Writes are atomic and off-thread; damaged files are moved
 * aside (".corrupt-<time>") instead of being silently overwritten.
 */
public final class DataStore {
    private DataStore() {}

    public static Path dir() { Path d = ConfigManager.dir().resolve("data"); try { Files.createDirectories(d); } catch (Exception ignored) { } return d; }
    public static Path file(String name) { return dir().resolve(name + ".json"); }

    public static JsonObject read(String name) {
        Path p = file(name);
        if (!Files.exists(p)) return new JsonObject();
        try {
            JsonElement e = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
            if (e.isJsonObject()) return e.getAsJsonObject();
        } catch (Exception ignored) { }
        ConfigManager.backupCorrupt(p);
        return new JsonObject();
    }

    public static void write(String name, JsonObject o) {
        String json = ConfigManager.GSON.toJson(o);
        Path p = file(name);
        ConfigManager.submit(() -> ConfigManager.writeAtomic(p, json));
    }

    public static void writeNow(String name, JsonObject o) { ConfigManager.writeAtomic(file(name), ConfigManager.GSON.toJson(o)); }
}
