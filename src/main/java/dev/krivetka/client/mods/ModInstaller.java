package dev.krivetka.client.mods;

import com.google.gson.*;
import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.config.ConfigManager;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

/**
 * Validates and installs mod JARs. Files are only read (never executed); other mods are never deleted.
 * Replacing an older copy of the same mod requires confirmation and moves the old file to a backup folder.
 */
public final class ModInstaller {
    private ModInstaller() {}

    public static final class Report {
        public Path file;
        public String id = "", name = "", version = "";
        public final List<String> errors = new ArrayList<>();
        public final List<String> warnings = new ArrayList<>();
        public final List<String> info = new ArrayList<>();
        public Path existing;          // older copy of the same mod in the target folder
        public String existingVersion;
        public boolean ok() { return errors.isEmpty(); }
    }

    /** Folder Fabric actually loads mods from, or null when it cannot be determined (the UI then asks). */
    public static Path modsFolder() {
        String prop = System.getProperty("fabric.modsFolder");
        if (prop != null && !prop.isBlank()) { Path p = Path.of(prop); if (Files.isDirectory(p)) return p.toAbsolutePath(); }
        // the folder our own jar was loaded from
        Optional<ModContainer> self = FabricLoader.getInstance().getModContainer(KrivetkaClient.MOD_ID);
        if (self.isPresent()) for (Path p : self.get().getOrigin().getPaths()) {
            if (Files.isRegularFile(p) && p.toString().toLowerCase(Locale.ROOT).endsWith(".jar") && p.getParent() != null) return p.getParent().toAbsolutePath();
        }
        // folder of any other regular mod jar
        for (ModContainer c : FabricLoader.getInstance().getAllMods()) {
            try {
                if (c.getContainingMod().isPresent()) continue;
                for (Path p : c.getOrigin().getPaths())
                    if (Files.isRegularFile(p) && p.toString().endsWith(".jar") && p.getParent() != null && p.getParent().getFileName() != null
                            && p.getParent().getFileName().toString().equals("mods")) return p.getParent().toAbsolutePath();
            } catch (Throwable ignored) { }
        }
        Path def = FabricLoader.getInstance().getGameDir().resolve("mods");
        return Files.isDirectory(def) ? def.toAbsolutePath() : null;
    }

    /** Remembered folder chosen by the user when automatic detection failed. */
    public static Path userFolder() {
        JsonObject o = dev.krivetka.client.config.DataStore.read("mod_manager");
        if (o.has("folder")) { Path p = Path.of(o.get("folder").getAsString()); if (Files.isDirectory(p)) return p; }
        return null;
    }
    public static void setUserFolder(Path p) {
        JsonObject o = dev.krivetka.client.config.DataStore.read("mod_manager");
        o.addProperty("folder", p.toAbsolutePath().toString());
        dev.krivetka.client.config.DataStore.write("mod_manager", o);
    }
    public static Path target() { Path p = modsFolder(); return p != null ? p : userFolder(); }

    public static Report validate(Path file, Path folder) {
        Report r = new Report();
        r.file = file;
        try {
            if (!Files.isRegularFile(file)) { r.errors.add("Файл не найден: " + file); return r; }
            String fn = file.getFileName().toString().toLowerCase(Locale.ROOT);
            if (!fn.endsWith(".jar")) { r.errors.add("Это не JAR-файл: " + file.getFileName()); return r; }
            long size = Files.size(file);
            if (size < 22) { r.errors.add("Файл пустой или недокачан (" + size + " байт)"); return r; }
            if (size > 512L * 1024 * 1024) { r.errors.add("Файл больше 512 МБ"); return r; }
            JsonObject meta;
            try (ZipFile zip = new ZipFile(file.toFile())) {
                // integrity: read every entry so CRC errors surface
                byte[] buf = new byte[16384];
                Enumeration<? extends ZipEntry> en = zip.entries();
                int count = 0;
                while (en.hasMoreElements()) {
                    ZipEntry ze = en.nextElement();
                    count++;
                    if (ze.isDirectory()) continue;
                    try (InputStream in = zip.getInputStream(ze)) { while (in.read(buf) > 0) { } }
                }
                if (count == 0) { r.errors.add("Архив пустой"); return r; }
                ZipEntry fm = zip.getEntry("fabric.mod.json");
                if (fm == null) {
                    if (zip.getEntry("quilt.mod.json") != null) r.errors.add("Это мод для Quilt, а не Fabric");
                    else if (zip.getEntry("META-INF/neoforge.mods.toml") != null) r.errors.add("Это мод для NeoForge, он не работает на Fabric");
                    else if (zip.getEntry("META-INF/mods.toml") != null) r.errors.add("Это мод для Forge, он не работает на Fabric");
                    else r.errors.add("В архиве нет fabric.mod.json - это не мод Fabric");
                    return r;
                }
                try (InputStream in = zip.getInputStream(fm)) {
                    meta = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                } catch (Exception e) { r.errors.add("fabric.mod.json повреждён: " + e.getMessage()); return r; }
            } catch (java.util.zip.ZipException e) {
                r.errors.add("JAR повреждён или недокачан (" + e.getMessage() + ")"); return r;
            }
            r.id = s(meta, "id"); r.version = s(meta, "version"); r.name = meta.has("name") ? s(meta, "name") : r.id;
            if (r.id.isBlank()) r.errors.add("В fabric.mod.json не указан id");
            if (r.version.isBlank()) r.warnings.add("Не указана версия мода");
            String env = s(meta, "environment");
            if (env.equals("server")) r.errors.add("Мод предназначен только для сервера");
            r.info.add("ID: " + r.id + "   Версия: " + r.version);

            // dependencies
            if (meta.has("depends") && meta.get("depends").isJsonObject()) {
                Map<String, String> folderMods = scanFolder(folder);
                for (Map.Entry<String, JsonElement> d : meta.getAsJsonObject("depends").entrySet()) {
                    String dep = d.getKey();
                    List<String> preds = new ArrayList<>();
                    if (d.getValue().isJsonArray()) for (JsonElement e : d.getValue().getAsJsonArray()) preds.add(e.getAsString());
                    else preds.add(d.getValue().getAsString());
                    String have = installedVersion(dep);
                    String where = "загружен";
                    if (have == null && folderMods.containsKey(dep)) { have = folderMods.get(dep); where = "в папке модов"; }
                    String label = switch (dep) { case "minecraft" -> "Minecraft"; case "fabricloader" -> "Fabric Loader"; case "java" -> "Java"; case "fabric-api", "fabric" -> "Fabric API"; default -> dep; };
                    if (have == null) { r.errors.add("Нет зависимости: " + label + " " + String.join(" или ", preds)); continue; }
                    if (!matches(preds, have)) {
                        String msg = label + " " + have + " не подходит, нужно " + String.join(" или ", preds);
                        if (dep.equals("minecraft") || dep.equals("fabricloader") || dep.equals("java")) r.errors.add("Несовместимо: " + msg);
                        else r.errors.add("Неподходящая зависимость: " + msg);
                    } else r.info.add(label + ": " + have + " (" + where + ")");
                }
            }
            if (meta.has("breaks") && meta.get("breaks").isJsonObject()) {
                for (Map.Entry<String, JsonElement> d : meta.getAsJsonObject("breaks").entrySet()) {
                    String have = installedVersion(d.getKey());
                    if (have == null) continue;
                    List<String> preds = new ArrayList<>();
                    if (d.getValue().isJsonArray()) for (JsonElement e : d.getValue().getAsJsonArray()) preds.add(e.getAsString()); else preds.add(d.getValue().getAsString());
                    if (matches(preds, have)) r.errors.add("Конфликт: мод несовместим с установленным " + d.getKey() + " " + have);
                }
            }
            // duplicates
            if (folder != null && !r.id.isBlank()) {
                for (Path p : jars(folder)) {
                    if (p.toAbsolutePath().equals(file.toAbsolutePath())) continue;
                    JsonObject m = readMeta(p);
                    if (m != null && r.id.equals(s(m, "id"))) { r.existing = p; r.existingVersion = s(m, "version"); break; }
                }
                if (r.existing == null && Files.exists(folder.resolve(file.getFileName())) && !folder.resolve(file.getFileName()).toAbsolutePath().equals(file.toAbsolutePath()))
                    r.existing = folder.resolve(file.getFileName());
            }
            if (r.existing == null && !r.id.isBlank() && FabricLoader.getInstance().isModLoaded(r.id))
                r.warnings.add("Мод с id \"" + r.id + "\" уже загружен (" + installedVersion(r.id) + ") из другого места");
        } catch (Exception e) {
            r.errors.add("Не удалось проверить файл: " + e.getMessage());
        }
        return r;
    }

    /** Copies the validated file into the folder. Returns null on success, else the error text. */
    public static String install(Report r, Path folder, boolean replace) {
        if (!r.ok()) return "Мод не прошёл проверку";
        if (folder == null) return "Папка модов не выбрана";
        try {
            Files.createDirectories(folder);
            Path dest = folder.resolve(r.file.getFileName().toString());
            if (dest.toAbsolutePath().equals(r.file.toAbsolutePath())) return null; // already in place
            if (r.existing != null) {
                if (!replace) return "Требуется подтверждение замены";
                Path backup = ConfigManager.dir().resolve("mod_backups");
                Files.createDirectories(backup);
                Files.move(r.existing, backup.resolve(r.existing.getFileName() + "." + System.currentTimeMillis() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            }
            Path tmp = folder.resolve(dest.getFileName() + ".krivetka-tmp");
            Files.copy(r.file, tmp, StandardCopyOption.REPLACE_EXISTING);
            if (Files.size(tmp) != Files.size(r.file)) { Files.deleteIfExists(tmp); return "Копирование прервано"; }
            try { Files.move(tmp, dest, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING); }
            return null;
        } catch (AccessDeniedException e) {
            return "Нет доступа к папке: " + e.getFile();
        } catch (Exception e) {
            return "Ошибка копирования: " + e.getMessage();
        }
    }

    public static List<Path> jars(Path folder) {
        List<Path> out = new ArrayList<>();
        if (folder == null || !Files.isDirectory(folder)) return out;
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(folder, "*.jar")) { for (Path p : ds) out.add(p); } catch (Exception ignored) { }
        return out;
    }

    private static Map<String, String> scanFolder(Path folder) {
        Map<String, String> m = new HashMap<>();
        for (Path p : jars(folder)) {
            JsonObject o = readMeta(p);
            if (o == null) continue;
            m.put(s(o, "id"), s(o, "version"));
            if (o.has("provides") && o.get("provides").isJsonArray()) for (JsonElement e : o.getAsJsonArray("provides")) m.put(e.getAsString(), s(o, "version"));
        }
        return m;
    }

    public static JsonObject readMeta(Path jar) {
        try (ZipFile z = new ZipFile(jar.toFile())) {
            ZipEntry e = z.getEntry("fabric.mod.json");
            if (e == null) return null;
            try (InputStream in = z.getInputStream(e)) { return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject(); }
        } catch (Exception e) { return null; }
    }

    private static String installedVersion(String id) {
        if (id.equals("java")) return Runtime.version().feature() + "";
        if (id.equals("fabric")) id = "fabric-api";
        return FabricLoader.getInstance().getModContainer(id).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(null);
    }

    private static boolean matches(List<String> preds, String have) {
        try {
            Version v = Version.parse(have);
            for (String p : preds) if (VersionPredicate.parse(p).test(v)) return true;
            return false;
        } catch (Exception e) { return true; } // unparsable predicate: let Fabric decide at launch
    }

    private static String s(JsonObject o, String k) { return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : ""; }
}
