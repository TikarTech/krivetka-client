package dev.krivetka.client.config;

import com.google.gson.JsonObject;
import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.ui.ConfigToolsModule;
import dev.krivetka.client.notification.Notifications;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.stream.Stream;

/**
 * Settings Sync through a user-chosen folder (e.g. a Dropbox / OneDrive / Yandex Disk / network folder).
 * Layout: <folder>/KRIVETKA-sync/{meta.json, profiles/*.json, data/*.json}.
 * Conflicts: if both sides changed since the last sync, nothing is overwritten and the user chooses.
 */
public final class SettingsSync {
    private SettingsSync() {}

    public enum State { DISABLED, NO_FOLDER, IN_SYNC, LOCAL_NEWER, REMOTE_NEWER, CONFLICT, REMOTE_EMPTY, REMOTE_INCOMPATIBLE }
    public static String lastMessage = "";

    private static ConfigToolsModule m() { return ConfigToolsModule.INSTANCE; }

    public static Path remote() {
        if (m() == null || m().syncFolder.get().isBlank()) return null;
        return Path.of(m().syncFolder.get().trim()).resolve("KRIVETKA-sync");
    }

    private static JsonObject localState() { return DataStore.read("sync_state"); }

    /** Newest modification time of local synced files. */
    private static long localStamp() {
        long[] max = {0};
        for (Path d : new Path[]{ConfigManager.profilesDir(), DataStore.dir()}) {
            try (Stream<Path> s = Files.list(d)) {
                s.filter(p -> p.toString().endsWith(".json") && !p.getFileName().toString().equals("sync_state.json"))
                 .forEach(p -> { try { max[0] = Math.max(max[0], Files.getLastModifiedTime(p).toMillis()); } catch (IOException ignored) { } });
            } catch (IOException ignored) { }
        }
        return max[0];
    }

    public static State state() {
        if (m() == null || !m().sync.on()) return State.DISABLED;
        Path r = remote();
        if (r == null || !Files.isDirectory(r.getParent())) return State.NO_FOLDER;
        JsonObject meta = ConfigManager.readJson(r.resolve("meta.json"));
        if (meta == null) return State.REMOTE_EMPTY;
        if (meta.has("format") && meta.get("format").getAsInt() > ConfigManager.VERSION) return State.REMOTE_INCOMPATIBLE;
        long remoteTime = meta.has("time") ? meta.get("time").getAsLong() : 0;
        JsonObject st = localState();
        long lastSync = st.has("last_sync_remote") ? st.get("last_sync_remote").getAsLong() : 0;
        long lastLocal = st.has("last_sync_local") ? st.get("last_sync_local").getAsLong() : 0;
        boolean remoteChanged = remoteTime > lastSync;
        boolean localChanged = localStamp() > lastLocal + 1500;
        if (remoteChanged && localChanged) return State.CONFLICT;
        if (remoteChanged) return State.REMOTE_NEWER;
        if (localChanged) return State.LOCAL_NEWER;
        return State.IN_SYNC;
    }

    /** Uploads local profiles and data to the sync folder. */
    public static boolean push() {
        Path r = remote();
        if (r == null) { msg("Choose a sync folder first", true); return false; }
        try {
            ConfigManager.saveNow();
            Files.createDirectories(r);
            mirror(ConfigManager.profilesDir(), r.resolve("profiles"));
            mirror(DataStore.dir(), r.resolve("data"));
            JsonObject meta = new JsonObject();
            long now = System.currentTimeMillis();
            meta.addProperty("format", ConfigManager.VERSION);
            meta.addProperty("client_version", KrivetkaClient.version());
            meta.addProperty("time", now);
            meta.addProperty("machine", machine());
            meta.addProperty("active", ConfigManager.active());
            ConfigManager.writeAtomic(r.resolve("meta.json"), ConfigManager.GSON.toJson(meta));
            remember(now);
            msg("Uploaded to sync folder", false);
            return true;
        } catch (Exception e) { msg("Upload failed: " + e.getMessage(), true); return false; }
    }

    /** Downloads profiles and data from the sync folder (local state is backed up first). */
    public static boolean pull() {
        Path r = remote();
        if (r == null) { msg("Choose a sync folder first", true); return false; }
        JsonObject meta = ConfigManager.readJson(r.resolve("meta.json"));
        if (meta == null) { msg("The sync folder has no KRIVETKA data yet", true); return false; }
        if (meta.has("format") && meta.get("format").getAsInt() > ConfigManager.VERSION) { msg("Synced config is from a newer KRIVETKA version - update this client first", true); return false; }
        try {
            ConfigManager.saveNow();
            ConfigBackup.create("Before sync download");
            copyInto(r.resolve("profiles"), ConfigManager.profilesDir());
            copyInto(r.resolve("data"), DataStore.dir());
            remember(meta.has("time") ? meta.get("time").getAsLong() : System.currentTimeMillis());
            ConfigManager.reloadActive();
            msg("Downloaded from " + (meta.has("machine") ? meta.get("machine").getAsString() : "sync folder"), false);
            return true;
        } catch (Exception e) { msg("Download failed: " + e.getMessage(), true); return false; }
    }

    /** Automatic sync on start: pulls if only remote changed, pushes if only local changed, leaves conflicts to the user. */
    public static void auto() {
        State s = state();
        switch (s) {
            case REMOTE_NEWER -> pull();
            case LOCAL_NEWER, REMOTE_EMPTY -> push();
            case CONFLICT -> Notifications.push("Sync conflict", "Settings changed here and on another PC. Open Configs > Sync to choose.", Notifications.Kind.WARNING, "Configs");
            default -> { }
        }
    }

    private static void remember(long remoteTime) {
        JsonObject st = new JsonObject();
        st.addProperty("last_sync_remote", remoteTime);
        st.addProperty("last_sync_local", Math.max(localStamp(), System.currentTimeMillis()));
        DataStore.writeNow("sync_state", st);
    }

    private static void mirror(Path src, Path dst) throws IOException {
        Files.createDirectories(dst);
        try (Stream<Path> s = Files.list(src)) {
            for (Path p : (Iterable<Path>) s::iterator) {
                String n = p.getFileName().toString();
                if (!n.endsWith(".json") || n.equals("sync_state.json")) continue;
                Files.copy(p, dst.resolve(n), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static void copyInto(Path src, Path dst) throws IOException {
        if (!Files.isDirectory(src)) return;
        Files.createDirectories(dst);
        try (Stream<Path> s = Files.list(src)) {
            for (Path p : (Iterable<Path>) s::iterator) {
                String n = p.getFileName().toString();
                if (!n.endsWith(".json")) continue;
                // validate before overwriting
                if (ConfigManager.readJson(p) == null) { KrivetkaClient.LOG.warn("Skipping damaged synced file {}", p); continue; }
                Files.copy(p, dst.resolve(n), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static String machine() {
        try { return InetAddress.getLocalHost().getHostName(); } catch (Exception e) { return System.getProperty("user.name", "PC"); }
    }

    private static void msg(String s, boolean err) {
        lastMessage = s;
        Notifications.push("Settings Sync", s, err ? Notifications.Kind.ERROR : Notifications.Kind.SUCCESS, "Configs");
    }

    @SuppressWarnings("unused")
    private static String read(Path p) throws IOException { return Files.readString(p, StandardCharsets.UTF_8); }
}
