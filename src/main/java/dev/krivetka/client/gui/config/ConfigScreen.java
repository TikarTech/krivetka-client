package dev.krivetka.client.gui.config;

import dev.krivetka.client.config.*;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.hud.HudElement;
import dev.krivetka.client.module.ui.ConfigToolsModule;
import dev.krivetka.client.presets.Presets;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.FileDialogs;
import dev.krivetka.client.util.Render2D;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Util;

/** Config Manager: profiles, import/export, backups, settings sync, module profiles and HUD presets. */
public final class ConfigScreen extends KitScreen {
    public static String tab = "Profiles";
    private static final String[] TABS = {"Profiles", "Backups", "Sync", "Module sets", "HUD presets"};
    private String newName = "", renameFrom, renameTo = "", newSet = "", newHud = "";
    private String selectedPreset;
    private static final SimpleDateFormat DATE = new SimpleDateFormat("dd.MM.yyyy HH:mm");

    public ConfigScreen(Screen parent) { super("Config Manager", parent); prefW = 470; prefH = 300; }

    public static void open() { MinecraftClient mc = MinecraftClient.getInstance(); mc.setScreen(new ConfigScreen(mc.currentScreen)); }
    public static void open(String t) { tab = t; open(); }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        subtitle = "Active: " + ConfigManager.active();
        int tx = px + 10;
        for (String t : TABS) {
            int w = buttonW(t);
            chip(ctx, mx, my, tx, py + 33, w, 16, t, tab.equals(t), () -> { tab = t; focusId = null; });
            tx += w + 4;
        }
        int x = px + 10, y = py + 56, w = pw - 20, h = ph - 56 - 16;
        switch (tab) {
            case "Backups" -> backups(ctx, mx, my, x, y, w, h);
            case "Sync" -> sync(ctx, mx, my, x, y, w, h);
            case "Module sets" -> moduleSets(ctx, mx, my, x, y, w, h);
            case "HUD presets" -> hudPresets(ctx, mx, my, x, y, w, h);
            default -> profiles(ctx, mx, my, x, y, w, h);
        }
    }

    // ------------------------------------------------------------------ profiles

    private void profiles(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        List<String> names = ConfigManager.profiles();
        int listH = h - 26;
        int ry = beginScroll(ctx, "profiles", x, y, w, listH);
        for (String n : names) {
            if (rowVisible(ry, 22)) {
                boolean active = n.equals(ConfigManager.active());
                Render2D.roundRect(ctx, x, ry, w - 4, 20, 4, active ? ColorUtil.withAlpha(Theme.accent(), 40) : Theme.SURFACE);
                if (n.equals(renameFrom)) {
                    field(ctx, mx, my, "rename", x + 6, ry + 2, 140, 16, renameTo, "New name", true, s -> renameTo = s);
                    button(ctx, mx, my, x + 150, ry + 2, 44, 16, "Save", 0, () -> { ConfigManager.rename(renameFrom, renameTo); renameFrom = null; });
                    button(ctx, mx, my, x + 198, ry + 2, 50, 16, "Cancel", 1, () -> renameFrom = null);
                } else {
                    Render2D.text(ctx, Render2D.ellipsis(n, w - 290), x + 8, ry + 6, active ? Theme.accent() : Theme.TEXT, false);
                    if (active) Render2D.text(ctx, "active", x + 12 + Render2D.width(Render2D.ellipsis(n, w - 290)), ry + 6, Theme.TEXT_FAINT, false);
                }
                int bx = x + w - 6;
                bx -= 44; button(ctx, mx, my, bx, ry + 2, 42, 16, "Delete", 2, active ? null : () -> confirm("Delete config?", "'" + n + "' will be removed (a backup is kept).", "Delete", () -> { ConfigBackup.create("Before deleting " + n); ConfigManager.delete(n); }));
                bx -= 46; button(ctx, mx, my, bx, ry + 2, 44, 16, "Export", 1, () -> export(n));
                bx -= 46; button(ctx, mx, my, bx, ry + 2, 44, 16, "Rename", 1, () -> { renameFrom = n; renameTo = n; focusId = null; });
                bx -= 34; button(ctx, mx, my, bx, ry + 2, 32, 16, "Copy", 1, () -> ConfigManager.duplicate(n));
                bx -= 42; button(ctx, mx, my, bx, ry + 2, 40, 16, active ? "Active" : "Load", active ? 4 : 0, active ? null : () -> { ConfigManager.saveNow(); ConfigManager.load(n, true); });
            }
            ry += 22;
        }
        endScroll(ctx, ry);
        int by = y + h - 20;
        field(ctx, mx, my, "newcfg", x, by, 130, 18, newName, "New config name", true, s -> newName = s);
        button(ctx, mx, my, x + 134, by, 54, 18, "Create", 0, () -> {
            if (newName.isBlank()) { dev.krivetka.client.notification.Notifications.warn("Configs", "Enter a name first"); return; }
            if (!ConfigManager.create(newName)) dev.krivetka.client.notification.Notifications.warn("Configs", "A config with this name exists");
            newName = ""; focusId = null;
        });
        button(ctx, mx, my, x + 192, by, 56, 18, "Import\u2026", 1, () -> FileDialogs.openFile("Import KRIVETKA config", ConfigManager.exportsDir(), new String[]{"*.json"}, "KRIVETKA config", p -> { if (p != null) ConfigManager.importFrom(p); else importFallbackHint(); }));
        button(ctx, mx, my, x + 252, by, 70, 18, "Open folder", 1, () -> Util.getOperatingSystem().open(ConfigManager.dir()));
        button(ctx, mx, my, x + w - 74, by, 74, 18, "Reset current", 2, () -> confirm("Reset all settings?", "'" + ConfigManager.active() + "' returns to defaults (a backup is kept).", "Reset", () -> { ConfigBackup.create("Before reset"); ConfigManager.resetActive(); }));
    }

    private void importFallbackHint() {
        // No native dialog available: import every config placed in the exports folder.
        java.io.File[] files = ConfigManager.exportsDir().toFile().listFiles((d, n) -> n.endsWith(".json"));
        if (files == null || files.length == 0) {
            dev.krivetka.client.notification.Notifications.info("Import", "Put a .json file into config/krivetka/exports and press Import again");
            Util.getOperatingSystem().open(ConfigManager.exportsDir());
            return;
        }
        Arrays.sort(files, Comparator.comparingLong(java.io.File::lastModified).reversed());
        ConfigManager.importFrom(files[0].toPath());
    }

    private void export(String n) {
        Path def = ConfigManager.exportsDir().resolve(n + ".json");
        FileDialogs.saveFile("Export config", def, new String[]{"*.json"}, "KRIVETKA config", p -> ConfigManager.exportTo(n, p != null ? p : def));
    }

    // ------------------------------------------------------------------ backups

    private void backups(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        ConfigToolsModule m = ConfigToolsModule.INSTANCE;
        int ty = y;
        ty = toggleRow(ctx, mx, my, x, ty, w / 2 - 10, "Automatic backups", m.autoBackup.description(), m.autoBackup.on(), m.autoBackup::toggle);
        sliderRow(ctx, mx, my, x + w / 2 + 6, y - 2, w / 2 - 6, "Every", m.backupInterval.display(), m.backupInterval.fraction(), m.backupInterval::setFraction);
        List<ConfigBackup.Backup> list = ConfigBackup.list();
        Render2D.text(ctx, list.size() + " backups, keeping the newest " + m.keepBackups.i(), x, ty + 2, Theme.TEXT_FAINT, false);
        int ry = beginScroll(ctx, "backups", x, ty + 14, w, h - (ty + 14 - y) - 24);
        for (ConfigBackup.Backup b : list) {
            if (rowVisible(ry, 22)) {
                Render2D.roundRect(ctx, x, ry, w - 4, 20, 4, Theme.SURFACE);
                Render2D.text(ctx, DATE.format(new Date(b.time())), x + 8, ry + 6, Theme.TEXT, false);
                Render2D.text(ctx, Render2D.ellipsis(b.reason() + "  \u2022  " + b.files() + " files", w - 250), x + 100, ry + 6, Theme.TEXT_DIM, false);
                button(ctx, mx, my, x + w - 54, ry + 2, 46, 16, "Delete", 2, () -> confirm("Delete backup?", b.name(), "Delete", () -> ConfigBackup.delete(b.path())));
                button(ctx, mx, my, x + w - 112, ry + 2, 54, 16, "Restore", 0, () -> confirm("Restore backup?", "Settings from " + DATE.format(new Date(b.time())) + " replace the current ones.", "Restore", () -> ConfigBackup.restore(b)));
            }
            ry += 22;
        }
        endScroll(ctx, ry);
        int by = y + h - 20;
        button(ctx, mx, my, x, by, 90, 18, "Back up now", 0, () -> { if (ConfigBackup.create("Manual") != null) dev.krivetka.client.notification.Notifications.push("Backup created", "", dev.krivetka.client.notification.Notifications.Kind.SUCCESS, "Configs"); });
        button(ctx, mx, my, x + 94, by, 80, 18, "Open folder", 1, () -> Util.getOperatingSystem().open(ConfigBackup.dir()));
    }

    // ------------------------------------------------------------------ sync

    private void sync(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        ConfigToolsModule m = ConfigToolsModule.INSTANCE;
        int ty = toggleRow(ctx, mx, my, x, y, w, "Settings Sync", "Synchronise profiles, presets, markers and other data through a folder", m.sync.on(), m.sync::toggle);
        if (!m.sync.on()) {
            Render2D.text(ctx, "Turn on to sync settings between computers through a shared folder", x, ty + 4, Theme.TEXT_FAINT, false);
            Render2D.text(ctx, "(Dropbox, OneDrive, Google Drive, Yandex Disk, a USB stick or a network share).", x, ty + 16, Theme.TEXT_FAINT, false);
            return;
        }
        Render2D.text(ctx, "Folder", x, ty + 5, Theme.TEXT_DIM, false);
        field(ctx, mx, my, "syncdir", x + 44, ty, w - 44 - 70, 18, m.syncFolder.get(), "Path to a synced folder", false, s -> { m.syncFolder.set(s.trim()); dev.krivetka.client.config.ConfigManager.markDirty(); });
        button(ctx, mx, my, x + w - 66, ty, 66, 18, "Browse\u2026", 1, () -> FileDialogs.selectFolder("Sync folder", null, p -> { if (p != null) { m.syncFolder.set(p.toString()); ConfigManager.markDirty(); } }));
        ty += 24;
        ty = toggleRow(ctx, mx, my, x, ty, w / 2 - 8, "Sync on start", m.syncOnStart.description(), m.syncOnStart.on(), m.syncOnStart::toggle);
        toggleRow(ctx, mx, my, x + w / 2 + 8, ty - 18, w / 2 - 8, "Upload on exit", m.syncOnExit.description(), m.syncOnExit.on(), m.syncOnExit::toggle);
        SettingsSync.State st = SettingsSync.state();
        String desc = switch (st) {
            case NO_FOLDER -> "Folder not found - choose an existing folder";
            case REMOTE_EMPTY -> "The folder has no KRIVETKA data yet - upload to start";
            case IN_SYNC -> "Up to date";
            case LOCAL_NEWER -> "This computer has newer settings - upload";
            case REMOTE_NEWER -> "The folder has newer settings - download";
            case CONFLICT -> "Conflict: settings changed here and on another computer";
            case REMOTE_INCOMPATIBLE -> "Synced settings come from a newer KRIVETKA version";
            default -> "";
        };
        int col = st == SettingsSync.State.CONFLICT || st == SettingsSync.State.REMOTE_INCOMPATIBLE || st == SettingsSync.State.NO_FOLDER ? Theme.DANGER : st == SettingsSync.State.IN_SYNC ? Theme.SUCCESS : Theme.accent();
        Render2D.roundRect(ctx, x, ty + 4, w, 34, 5, Theme.SURFACE);
        Render2D.roundRect(ctx, x + 6, ty + 10, 3, 22, 1, col);
        Render2D.text(ctx, desc, x + 16, ty + 10, Theme.TEXT, false);
        Render2D.text(ctx, Render2D.ellipsis(SettingsSync.lastMessage, w - 30), x + 16, ty + 23, Theme.TEXT_FAINT, false);
        ty += 46;
        boolean ok = st != SettingsSync.State.NO_FOLDER && st != SettingsSync.State.DISABLED;
        if (st == SettingsSync.State.CONFLICT) {
            button(ctx, mx, my, x, ty, 140, 18, "Keep this PC (upload)", 0, () -> SettingsSync.push());
            button(ctx, mx, my, x + 144, ty, 150, 18, "Use folder (download)", 1, () -> SettingsSync.pull());
            Render2D.text(ctx, "A backup is made before downloading.", x, ty + 24, Theme.TEXT_FAINT, false);
        } else {
            button(ctx, mx, my, x, ty, 90, 18, "Upload", 0, ok ? SettingsSync::push : null);
            button(ctx, mx, my, x + 94, ty, 90, 18, "Download", 1, ok && st != SettingsSync.State.REMOTE_EMPTY && st != SettingsSync.State.REMOTE_INCOMPATIBLE ? SettingsSync::pull : null);
        }
    }

    // ------------------------------------------------------------------ module sets

    private void moduleSets(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        List<String> names = Presets.moduleSetNames();
        int ry = beginScroll(ctx, "sets", x, y, w, h - 26);
        for (String n : names) {
            if (rowVisible(ry, 30)) {
                boolean act = n.equals(Presets.activeSet);
                Render2D.roundRect(ctx, x, ry, w - 4, 28, 4, act ? ColorUtil.withAlpha(Theme.accent(), 40) : Theme.SURFACE);
                Render2D.text(ctx, n, x + 8, ry + 5, act ? Theme.accent() : Theme.TEXT, false);
                Set<String> c = Presets.setContents(n);
                String d = Presets.isBuiltinSet(n) ? Presets.SETS_DESC.get(n) : c.size() + " modules: " + String.join(", ", names(c));
                Render2D.text(ctx, Render2D.ellipsis(d, w - 130), x + 8, ry + 16, Theme.TEXT_FAINT, false);
                if (!Presets.isBuiltinSet(n)) button(ctx, mx, my, x + w - 54, ry + 6, 46, 16, "Delete", 2, () -> confirm("Delete module profile?", n, "Delete", () -> Presets.deleteSet(n)));
                button(ctx, mx, my, x + w - (Presets.isBuiltinSet(n) ? 58 : 108), ry + 6, 50, 16, "Apply", 0, () -> Presets.applySet(n));
            }
            ry += 30;
        }
        endScroll(ctx, ry);
        int by = y + h - 20;
        field(ctx, mx, my, "newset", x, by, 150, 18, newSet, "Name for current modules", true, s -> newSet = s);
        button(ctx, mx, my, x + 154, by, 110, 18, "Save current set", 0, () -> { if (!newSet.isBlank()) { Presets.saveSet(newSet); newSet = ""; focusId = null; } });
        Render2D.text(ctx, "Interface and HUD are not changed", x + 272, by + 5, Theme.TEXT_FAINT, false);
    }

    private static List<String> names(Set<String> ids) {
        List<String> out = new ArrayList<>();
        for (String id : ids) { var m = ModuleManager.byId(id); if (m != null) out.add(m.name()); }
        return out;
    }

    // ------------------------------------------------------------------ HUD presets

    private void hudPresets(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        List<String> names = Presets.hudPresetNames();
        if (selectedPreset == null || !names.contains(selectedPreset)) selectedPreset = names.get(0);
        int lw = 150;
        int ry = beginScroll(ctx, "hudp", x, y, lw, h - 26);
        for (String n : names) {
            if (rowVisible(ry, 20)) chip(ctx, mx, my, x, ry, lw - 6, 18, n, n.equals(selectedPreset), () -> selectedPreset = n);
            ry += 20;
        }
        endScroll(ctx, ry);
        // preview: a miniature screen with the element boxes
        int vx = x + lw + 6, vw = w - lw - 6, vh = Math.min(h - 50, vw * 9 / 16);
        Render2D.roundRect(ctx, vx, y, vw, vh, 5, 0xFF0B0B10);
        Render2D.roundOutline(ctx, vx, y, vw, vh, 5, 1, 0x30FFFFFF);
        int sw = MinecraftClient.getInstance().getWindow().getScaledWidth(), sh = MinecraftClient.getInstance().getWindow().getScaledHeight();
        float sx = vw / (float) sw, sy = vh / (float) sh;
        for (String[] e : Presets.previewOf(selectedPreset)) {
            var mod = ModuleManager.byId(e[0]);
            if (!(mod instanceof HudElement he)) continue;
            int ew = Math.max(30, he.scaledW()), eh = Math.max(12, he.scaledH());
            int ex, ey;
            if (e[1].equals("Free")) { ex = (int) (Double.parseDouble(e[2]) * (sw - ew)); ey = (int) (Double.parseDouble(e[3]) * (sh - eh)); }
            else {
                int ai = Arrays.asList(HudElement.ANCHORS).indexOf(e[1]) - 1, c = ai % 3, r = ai / 3;
                ex = (c == 0 ? 0 : c == 1 ? (sw - ew) / 2 : sw - ew) + (int) Double.parseDouble(e[2]);
                ey = (r == 0 ? 0 : r == 1 ? (sh - eh) / 2 : sh - eh) + (int) Double.parseDouble(e[3]);
            }
            int bx = vx + Math.round(ex * sx), by = y + Math.round(ey * sy), bw = Math.max(6, Math.round(ew * sx)), bh = Math.max(4, Math.round(eh * sy));
            Render2D.roundRect(ctx, bx, by, bw, bh, 2, ColorUtil.withAlpha(Theme.accent(), 90));
            if (bw > 24) Render2D.scaledText(ctx, Render2D.ellipsis(he.name(), (int) (bw / 0.6f) - 4), bx + 2, by + 1, 0.6f, 0xFFFFFFFF, false);
        }
        String d = Presets.isBuiltinHud(selectedPreset) ? Presets.HUD_DESC.get(selectedPreset) : "Your saved layout";
        Render2D.text(ctx, Render2D.ellipsis(d, vw), vx, y + vh + 5, Theme.TEXT_DIM, false);
        button(ctx, mx, my, vx, y + vh + 18, 70, 18, "Apply", 0, () -> Presets.applyHud(selectedPreset));
        button(ctx, mx, my, vx + 74, y + vh + 18, 80, 18, "Edit layout", 1, () -> client.setScreen(new dev.krivetka.client.gui.hud.HudEditorScreen(this)));
        if (!Presets.isBuiltinHud(selectedPreset)) button(ctx, mx, my, vx + 158, y + vh + 18, 50, 18, "Delete", 2, () -> { String s = selectedPreset; confirm("Delete preset?", s, "Delete", () -> Presets.deleteHud(s)); });
        int by = y + h - 20;
        field(ctx, mx, my, "newhud", x, by, 130, 18, newHud, "Name for current HUD", true, s -> newHud = s);
        button(ctx, mx, my, x + 134, by, 90, 18, "Save current", 0, () -> { if (!newHud.isBlank()) { Presets.saveHud(newHud); selectedPreset = ConfigManager.sanitize(newHud); newHud = ""; focusId = null; } });
    }
}
