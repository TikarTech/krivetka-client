package dev.krivetka.client.mods;

import com.google.gson.*;
import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.config.ConfigManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.SharedConstants;

/**
 * Mod catalog. Live data comes from the public Modrinth API (search, versions, dependencies, icons) filtered by
 * the running Minecraft version and the Fabric loader. When the API is unreachable a small built-in list of
 * well-known Fabric mods is shown instead (marked as offline; their versions are not checked until a file is chosen).
 */
public final class ModCatalog {
    private ModCatalog() {}

    public record Entry(String slug, String name, String author, String description, List<String> categories,
                        String iconUrl, long downloads, String latestVersion, boolean offline) {
        public String page() { return "https://modrinth.com/mod/" + slug; }
    }
    public record Dep(String name, String type) {}
    public record VersionInfo(String version, List<String> loaders, List<String> gameVersions, List<Dep> deps, String error) {}

    public static final String[] CATEGORIES = {"all", "optimization", "utility", "decoration", "adventure", "technology", "magic", "storage", "library", "worldgen", "food", "equipment", "social", "transportation"};
    public static final Map<String, String> CATEGORY_RU = Map.ofEntries(
            Map.entry("all", "Все"), Map.entry("optimization", "Оптимизация"), Map.entry("utility", "Утилиты"), Map.entry("decoration", "Декор"),
            Map.entry("adventure", "Приключения"), Map.entry("technology", "Технологии"), Map.entry("magic", "Магия"), Map.entry("storage", "Хранение"),
            Map.entry("library", "Библиотеки"), Map.entry("worldgen", "Генерация"), Map.entry("food", "Еда"), Map.entry("equipment", "Снаряжение"),
            Map.entry("social", "Общение"), Map.entry("transportation", "Транспорт"));

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final Map<String, CompletableFuture<VersionInfo>> VERSIONS = new ConcurrentHashMap<>();
    private static final Set<String> ICON_REQUESTED = ConcurrentHashMap.newKeySet();

    public static String mcVersion() { return SharedConstants.getGameVersion().name(); }

    private static String get(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12))
                .header("User-Agent", "KRIVETKA-CLIENT/" + KrivetkaClient.version() + " (mod manager)").GET().build();
        HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new Exception("HTTP " + r.statusCode());
        return r.body();
    }

    /** Searches Modrinth. On failure completes with the filtered built-in list. */
    public static CompletableFuture<List<Entry>> search(String query, String category) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                StringBuilder facets = new StringBuilder("[[\"project_type:mod\"],[\"categories:fabric\"],[\"versions:" + mcVersion() + "\"]");
                if (category != null && !category.equals("all")) facets.append(",[\"categories:").append(category).append("\"]");
                facets.append("]");
                String url = "https://api.modrinth.com/v2/search?limit=40&index=" + (query.isBlank() ? "downloads" : "relevance")
                        + "&query=" + URLEncoder.encode(query, StandardCharsets.UTF_8) + "&facets=" + URLEncoder.encode(facets.toString(), StandardCharsets.UTF_8);
                JsonObject o = JsonParser.parseString(get(url)).getAsJsonObject();
                List<Entry> out = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("hits")) {
                    JsonObject h = e.getAsJsonObject();
                    List<String> cats = new ArrayList<>();
                    if (h.has("display_categories")) for (JsonElement c : h.getAsJsonArray("display_categories")) cats.add(c.getAsString());
                    out.add(new Entry(str(h, "slug"), str(h, "title"), str(h, "author"), str(h, "description"), cats,
                            str(h, "icon_url"), h.has("downloads") ? h.get("downloads").getAsLong() : 0, str(h, "latest_version"), false));
                }
                return out;
            } catch (Exception ex) {
                KrivetkaClient.LOG.info("Modrinth search unavailable: {}", ex.toString());
                List<Entry> out = new ArrayList<>();
                String q = query.toLowerCase(Locale.ROOT);
                for (Entry b : BUILTIN) {
                    if (!q.isBlank() && !(b.name + " " + b.description + " " + b.slug).toLowerCase(Locale.ROOT).contains(q)) continue;
                    if (category != null && !category.equals("all") && !b.categories.contains(category)) continue;
                    out.add(b);
                }
                return out;
            }
        });
    }

    /** Latest Fabric version for the running Minecraft, with required/optional dependency names. */
    public static CompletableFuture<VersionInfo> versions(String slug) {
        return VERSIONS.computeIfAbsent(slug, s -> CompletableFuture.supplyAsync(() -> {
            try {
                String url = "https://api.modrinth.com/v2/project/" + URLEncoder.encode(s, StandardCharsets.UTF_8) + "/version?loaders="
                        + URLEncoder.encode("[\"fabric\"]", StandardCharsets.UTF_8) + "&game_versions=" + URLEncoder.encode("[\"" + mcVersion() + "\"]", StandardCharsets.UTF_8);
                JsonArray arr = JsonParser.parseString(get(url)).getAsJsonArray();
                if (arr.isEmpty()) return new VersionInfo(null, List.of(), List.of(), List.of(), "Нет версии для Fabric " + mcVersion());
                JsonObject v = arr.get(0).getAsJsonObject();
                List<String> loaders = new ArrayList<>(), games = new ArrayList<>();
                for (JsonElement e : v.getAsJsonArray("loaders")) loaders.add(e.getAsString());
                for (JsonElement e : v.getAsJsonArray("game_versions")) games.add(e.getAsString());
                Map<String, String> depTypes = new LinkedHashMap<>();
                for (JsonElement e : v.getAsJsonArray("dependencies")) {
                    JsonObject d = e.getAsJsonObject();
                    if (d.has("project_id") && !d.get("project_id").isJsonNull()) depTypes.put(d.get("project_id").getAsString(), str(d, "dependency_type"));
                }
                List<Dep> deps = new ArrayList<>();
                if (!depTypes.isEmpty()) {
                    JsonArray ids = new JsonArray();
                    depTypes.keySet().forEach(ids::add);
                    try {
                        JsonArray projects = JsonParser.parseString(get("https://api.modrinth.com/v2/projects?ids=" + URLEncoder.encode(ids.toString(), StandardCharsets.UTF_8))).getAsJsonArray();
                        for (JsonElement e : projects) { JsonObject p = e.getAsJsonObject(); deps.add(new Dep(str(p, "title"), depTypes.getOrDefault(str(p, "id"), "required"))); }
                    } catch (Exception ex) { depTypes.forEach((id, t) -> deps.add(new Dep(id, t))); }
                }
                return new VersionInfo(str(v, "version_number"), loaders, games, deps, null);
            } catch (Exception ex) {
                VERSIONS.remove(s);
                return new VersionInfo(null, List.of(), List.of(), List.of(), "Нет связи с каталогом: " + ex.getMessage());
            }
        }));
    }

    /** Local icon file for an entry (downloaded once into the cache). Null until available. */
    public static Path icon(Entry e) {
        if (e.iconUrl == null || e.iconUrl.isBlank()) return null;
        Path dir = ConfigManager.dir().resolve("cache").resolve("mod_icons");
        String ext = e.iconUrl.toLowerCase(Locale.ROOT).contains(".webp") ? ".webp" : e.iconUrl.toLowerCase(Locale.ROOT).contains(".jpg") ? ".jpg" : ".png";
        Path f = dir.resolve(e.slug.replaceAll("[^a-zA-Z0-9_-]", "_") + ext);
        if (Files.isRegularFile(f)) return f;
        if (ICON_REQUESTED.add(e.slug)) CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(dir);
                HttpRequest req = HttpRequest.newBuilder(URI.create(e.iconUrl)).timeout(Duration.ofSeconds(12)).header("User-Agent", "KRIVETKA-CLIENT").GET().build();
                HttpResponse<byte[]> r = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
                if (r.statusCode() == 200 && r.body().length < 2_000_000) {
                    Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
                    Files.write(tmp, r.body());
                    Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception ignored) { }
        });
        return null;
    }

    private static String str(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }

    private static Entry b(String slug, String name, String author, String desc, String... cats) {
        return new Entry(slug, name, author, desc, List.of(cats), "", 0, "", true);
    }

    /** Offline fallback: well-known Fabric mods (descriptions written by us; versions are verified on install). */
    public static final List<Entry> BUILTIN = List.of(
            b("sodium", "Sodium", "jellysquid3", "Современный движок рендеринга, значительно повышает FPS.", "optimization"),
            b("lithium", "Lithium", "jellysquid3", "Оптимизация игровой логики без изменения механик.", "optimization"),
            b("iris", "Iris Shaders", "coderbot", "Поддержка шейдеров, совместимая с Sodium.", "decoration", "optimization"),
            b("entityculling", "Entity Culling", "tr7zw", "Не рисует сущности, которые не видны.", "optimization"),
            b("ferrite-core", "FerriteCore", "malte0811", "Снижает потребление памяти.", "optimization"),
            b("immediatelyfast", "ImmediatelyFast", "RaphiMC", "Ускоряет немедленный рендеринг (интерфейс, текст, сущности).", "optimization"),
            b("modmenu", "Mod Menu", "Prospector", "Список модов с настройками.", "utility"),
            b("fabric-api", "Fabric API", "modmuss50", "Базовая библиотека для модов Fabric.", "library"),
            b("cloth-config", "Cloth Config API", "shedaniel", "Библиотека экранов настроек.", "library"),
            b("yacl", "YetAnotherConfigLib", "isXander", "Библиотека конфигураций для модов.", "library"),
            b("appleskin", "AppleSkin", "squeek502", "Показывает насыщение и восстановление голода от еды.", "food", "utility"),
            b("jei", "Just Enough Items", "mezz", "Просмотр предметов и рецептов.", "utility"),
            b("rei", "Roughly Enough Items", "shedaniel", "Просмотр предметов и рецептов.", "utility"),
            b("xaeros-minimap", "Xaero's Minimap", "xaero96", "Мини-карта.", "utility", "adventure"),
            b("journeymap", "JourneyMap", "techbrew", "Карта мира в реальном времени.", "utility", "adventure"),
            b("continuity", "Continuity", "PepperCode1", "Соединённые текстуры.", "decoration"),
            b("lambdynamiclights", "LambDynamicLights", "LambdAurora", "Динамическое освещение от предметов в руке.", "decoration"),
            b("zoomify", "Zoomify", "isXander", "Настраиваемый зум.", "utility"),
            b("sound-physics-remastered", "Sound Physics Remastered", "henkelmax", "Реалистичная акустика.", "decoration"),
            b("simple-voice-chat", "Simple Voice Chat", "henkelmax", "Голосовой чат (нужен и на сервере).", "social"),
            b("mouse-tweaks", "Mouse Tweaks", "YaLTeR", "Удобное перемещение предметов мышью.", "utility", "storage"),
            b("inventory-profiles-next", "Inventory Profiles Next", "jsnimda", "Сортировка инвентаря.", "storage", "utility"),
            b("waystones", "Waystones", "BlayTheNinth", "Камни телепортации.", "transportation", "adventure"),
            b("create-fabric", "Create", "Fabricators of Create", "Механизмы и автоматизация.", "technology")
    );
}
