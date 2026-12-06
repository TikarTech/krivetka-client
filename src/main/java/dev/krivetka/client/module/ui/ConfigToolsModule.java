package dev.krivetka.client.module.ui;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;

/** Config Manager / Backup / Settings Sync options. The manager itself is ConfigScreen. */
public final class ConfigToolsModule extends Module {
    public static ConfigToolsModule INSTANCE;
    public final BoolSetting autoBackup = bool("auto_backup", "Automatic backups", "Back up all settings periodically and on every start", true);
    public final NumberSetting backupInterval = num("backup_interval", "Backup every", "Minutes between automatic backups", 30, 5, 240, 5, " min").visibleWhen(() -> autoBackup.on());
    public final NumberSetting keepBackups = num("keep_backups", "Keep backups", "Older backups are deleted", 10, 2, 50, 1);
    public final BoolSetting sync = bool("sync", "Settings Sync", "Synchronise settings through a folder (cloud drive or network share)", false);
    public final TextSetting syncFolder = text("sync_folder", "Sync folder", "Folder path, e.g. a Dropbox / OneDrive / Yandex Disk folder", "", 260).visibleWhen(() -> sync.on());
    public final BoolSetting syncOnStart = bool("sync_on_start", "Sync on start", "Download/upload automatically when the game starts (never overwrites on conflict)", true).visibleWhen(() -> sync.on());
    public final BoolSetting syncOnExit = bool("sync_on_exit", "Upload on exit", "Upload settings when the game closes (skipped on conflict)", true).visibleWhen(() -> sync.on());
    public final ActionSetting open = action("open", "Open Config Manager", "Profiles, import/export, backups, sync, module sets", () -> dev.krivetka.client.gui.config.ConfigScreen.open());

    public ConfigToolsModule() {
        super("config_tools", "Config Manager", "Profiles, import/export, automatic backups and settings sync", Category.INTERFACE, true);
        INSTANCE = this;
    }
    @Override public boolean toggleable() { return false; }
}
