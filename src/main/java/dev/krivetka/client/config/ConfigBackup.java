package dev.krivetka.client.config;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.ui.ConfigToolsModule;
import dev.krivetka.client.notification.Notifications;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Stream;

/**
 * Config Backup: copies of profiles/, data/, client.json and accounts.json under config/krivetka/backups/<stamp>/.
 * Made on startup, periodically, and before risky operations (restore, import, sync pull, reset).
 */
public final class ConfigBackup {
    private ConfigBackup() {}
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static long lastAuto = System.currentTimeMillis();
    private static boolean startupDone;

    public static Path dir() { Path d = ConfigManager.dir().resolve("backups"); try { Files.createDirectories(d); } catch (IOException ignored) { } return d; }

    public record Backup(String name, Path path, long time, int files, String reason) {}

    public static List<Backup> list() {
        List<Backup> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(dir())) {
            s.filter(Files::isDirectory).forEach(p -> {
                int[] n = {0};
                try (Stream<Path> w = Files.walk(p)) { n[0] = (int) w.filter(Files::isRegularFile).count(); } catch (IOException ignored) { }
                String reason = "";
                try { Path r = p.resolve("reason.txt"); if (Files.exists(r)) reason = Files.readString(r).trim(); } catch (IOException ignored) { }
                long t;
                try { t = Files.getLastModifiedTime(p).toMillis(); } catch (IOException e) { t = 0; }
                out.add(new Backup(p.getFileName().toString(), p, t, n[0], reason));
            });
        } catch (IOException ignored) { }
        out.sort(Comparator.comparing(Backup::name).reversed());
        return out;
    }

    /** Synchronous backup. Returns the created folder or null. */
    public static Path create(String reason) {
        Path root = ConfigManager.dir();
        String stamp = LocalDateTime.now().format(FMT);
        Path target = dir().resolve(stamp);
        int i = 2;
        while (Files.exists(target)) target = dir().resolve(stamp + "_" + i++);
        try {
            Files.createDirectories(target);
            copyTree(root.resolve("profiles"), target.resolve("profiles"));
            copyTree(root.resolve("data"), target.resolve("data"));
            for (String f : new String[]{"client.json", "accounts.json"}) {
                Path p = root.resolve(f);
                if (Files.exists(p)) Files.copy(p, target.resolve(f), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.writeString(target.resolve("reason.txt"), reason);
            prune();
            return target;
        } catch (IOException e) {
            KrivetkaClient.LOG.warn("Backup failed", e);
            return null;
        }
    }

    private static void copyTree(Path src, Path dst) throws IOException {
        if (!Files.isDirectory(src)) return;
        try (Stream<Path> s = Files.walk(src)) {
            for (Path p : (Iterable<Path>) s::iterator) {
                if (p.getFileName().toString().endsWith(".tmp") || p.getFileName().toString().contains(".corrupt-")) continue;
                Path t = dst.resolve(src.relativize(p).toString());
                if (Files.isDirectory(p)) Files.createDirectories(t);
                else { Files.createDirectories(t.getParent()); Files.copy(p, t, StandardCopyOption.REPLACE_EXISTING); }
            }
        }
    }

    private static void prune() {
        int keep = ConfigToolsModule.INSTANCE == null ? 10 : ConfigToolsModule.INSTANCE.keepBackups.i();
        List<Backup> l = list();
        for (int i = keep; i < l.size(); i++) delete(l.get(i).path());
    }

    public static boolean delete(Path p) {
        try (Stream<Path> w = Files.walk(p)) {
            List<Path> all = new ArrayList<>(w.toList());
            Collections.reverse(all);
            for (Path x : all) Files.deleteIfExists(x);
            return true;
        } catch (IOException e) { return false; }
    }

    /** Restores a backup: makes a safety backup of the current state first, then copies the files back and reloads. */
    public static boolean restore(Backup b) {
        ConfigManager.saveNow();
        create("Before restoring " + b.name());
        Path root = ConfigManager.dir();
        try {
            copyTree(b.path().resolve("profiles"), root.resolve("profiles"));
            copyTree(b.path().resolve("data"), root.resolve("data"));
            Path c = b.path().resolve("client.json");
            if (Files.exists(c)) Files.copy(c, root.resolve("client.json"), StandardCopyOption.REPLACE_EXISTING);
            ConfigManager.init();
            Notifications.push("Backup restored", b.name(), Notifications.Kind.SUCCESS, "Configs");
            return true;
        } catch (IOException e) {
            Notifications.push("Restore failed", e.getMessage(), Notifications.Kind.ERROR, "Configs");
            return false;
        }
    }

    /** Once per launch, before the config is loaded. */
    static void startupBackup() {
        if (startupDone) return;
        startupDone = true;
        if (Files.isDirectory(ConfigManager.dir().resolve("profiles"))) {
            try (Stream<Path> s = Files.list(ConfigManager.dir().resolve("profiles"))) { if (s.findAny().isEmpty()) return; } catch (IOException e) { return; }
            create("Startup");
        }
    }

    /** Periodic automatic backup; called every tick. */
    public static void tick() {
        ConfigToolsModule m = ConfigToolsModule.INSTANCE;
        if (m == null || !m.autoBackup.on()) return;
        long now = System.currentTimeMillis();
        if (now - lastAuto < m.backupInterval.get() * 60_000L) return;
        lastAuto = now;
        String json = ConfigManager.GSON.toJson(ConfigManager.snapshot());
        String active = ConfigManager.active();
        ConfigManager.submit(() -> { ConfigManager.writeAtomic(ConfigManager.profileFile(active), json); create("Automatic"); });
    }
}
