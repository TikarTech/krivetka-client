package dev.krivetka.client.account;

import com.google.gson.*;
import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.mixin.MinecraftClientAccessor;
import dev.krivetka.client.notification.Notifications;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;

/**
 * Offline account manager. Stores only nicknames and labels (no passwords, tokens or e-mail).
 * Switching swaps the client session to an offline session; the launcher session is kept
 * in memory so the user can switch back to it.
 */
public final class AccountManager {
    public static final Pattern VALID = Pattern.compile("^[A-Za-z0-9_]{3,16}$");
    private static final List<OfflineAccount> ACCOUNTS = new ArrayList<>();
    private static Session launcherSession;
    private static String selected; // username, or null for the launcher session
    private static Path file;

    private AccountManager() {}

    public static void init() {
        launcherSession = MinecraftClient.getInstance().getSession();
        file = ConfigManager.dir().resolve("accounts.json");
        load();
        if (selected != null) {
            OfflineAccount a = find(selected);
            if (a != null) apply(a, false); else selected = null;
        }
    }

    public static List<OfflineAccount> accounts() { return Collections.unmodifiableList(ACCOUNTS); }
    public static Session launcherSession() { return launcherSession; }
    public static String selected() { return selected; }
    public static boolean isSelected(OfflineAccount a) { return a.username().equalsIgnoreCase(selected == null ? "" : selected); }

    /** @return null if valid, otherwise a human readable reason. */
    public static String validate(String name) {
        if (name == null || name.isEmpty()) return "Enter a nickname";
        if (name.length() < 3) return "At least 3 characters";
        if (name.length() > 16) return "At most 16 characters";
        if (!VALID.matcher(name).matches()) return "Only letters, digits and _";
        if (find(name) != null) return "This nickname is already saved";
        return null;
    }

    public static OfflineAccount find(String name) {
        for (OfflineAccount a : ACCOUNTS) if (a.username().equalsIgnoreCase(name)) return a;
        return null;
    }

    public static OfflineAccount add(String name, String label) {
        if (validate(name) != null) return null;
        OfflineAccount a = new OfflineAccount(name, label);
        ACCOUNTS.add(a);
        save();
        Notifications.success("Account added", name);
        return a;
    }

    public static void remove(OfflineAccount a) {
        ACCOUNTS.remove(a);
        if (isSelected(a)) useLauncherSession();
        save();
        Notifications.info("Account removed", a.username());
    }

    public static void rename(OfflineAccount a, String label) { a.setLabel(label); save(); }

    public static void select(OfflineAccount a) { apply(a, true); save(); }

    private static void apply(OfflineAccount a, boolean notify) {
        Session s = new Session(a.username(), a.uuid(), "", Optional.empty(), Optional.empty());
        ((MinecraftClientAccessor) MinecraftClient.getInstance()).krivetka$setSession(s);
        selected = a.username();
        a.touch();
        KrivetkaClient.LOG.info("Switched to offline profile {}", a.username());
        if (notify) Notifications.success("Profile selected", a.username());
    }

    public static void useLauncherSession() {
        ((MinecraftClientAccessor) MinecraftClient.getInstance()).krivetka$setSession(launcherSession);
        selected = null;
        save();
        Notifications.info("Profile selected", launcherSession.getUsername() + " (launcher)");
    }

    public static boolean usingOffline() { return selected != null; }

    private static void load() {
        ACCOUNTS.clear();
        JsonObject root = ConfigManager.readJson(file);
        if (root == null) {
            if (java.nio.file.Files.exists(file)) { ConfigManager.backupCorrupt(file); Notifications.error("Accounts file damaged", "A backup was saved"); }
            return;
        }
        try {
            if (root.has("accounts") && root.get("accounts").isJsonArray()) {
                for (JsonElement e : root.getAsJsonArray("accounts")) {
                    if (!e.isJsonObject()) continue;
                    JsonObject o = e.getAsJsonObject();
                    String n = o.has("username") ? o.get("username").getAsString() : null;
                    if (n == null || !VALID.matcher(n).matches() || find(n) != null) continue;
                    OfflineAccount a = new OfflineAccount(n, o.has("label") ? o.get("label").getAsString() : "");
                    if (o.has("lastUsed")) a.setLastUsed(o.get("lastUsed").getAsLong());
                    ACCOUNTS.add(a);
                }
            }
            if (root.has("selected") && root.get("selected").isJsonPrimitive()) selected = root.get("selected").getAsString();
        } catch (Exception ex) {
            KrivetkaClient.LOG.warn("Accounts file partially invalid", ex);
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        JsonArray arr = new JsonArray();
        for (OfflineAccount a : ACCOUNTS) {
            JsonObject o = new JsonObject();
            o.addProperty("username", a.username());
            o.addProperty("label", a.rawLabel());
            o.addProperty("lastUsed", a.lastUsed());
            arr.add(o);
        }
        root.add("accounts", arr);
        if (selected != null) root.addProperty("selected", selected);
        String json = ConfigManager.GSON.toJson(root);
        ConfigManager.submit(() -> ConfigManager.writeAtomic(file, json));
    }
}
