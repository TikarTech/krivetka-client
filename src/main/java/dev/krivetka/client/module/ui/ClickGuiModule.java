package dev.krivetka.client.module.ui;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.setting.*;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW;

public final class ClickGuiModule extends Module {
    public static ClickGuiModule INSTANCE;
    public final ModeSetting language = mode("language", "Client language", "Language of KRIVETKA menus and HUD (Auto = Minecraft language)", "Auto", "Auto", "English", "Русский");
    public final ModeSetting style = mode("style", "Menu style", "Classic = the 1.x list window, Modern = ClickGUI 2.0 with tiles, favorites and an inspector", "Modern", "Modern", "Classic");
    public final ModeSetting openAnimation = mode("open_animation", "Opening animation", "Modern style: a glowing shrimp swims across the menu when it opens", "Shrimp", "Shrimp", "Zoom", "Off");
    public final NumberSetting dim = num("dim", "Background dim", "Darkening behind the menu", 45, 0, 90, 1, "%");
    public final BoolSetting descriptions = bool("descriptions", "Show hints", "Show module and setting hints", true);
    public final NumberSetting columns = num("columns", "Tile columns", "Modern style: module tiles per row (0 = automatic)", 0, 0, 4, 1);
    public final NumberSetting recentSize = num("recent_size", "Recent history", "How many recently changed settings are remembered", 20, 5, 50, 1);
    public final ActionSetting clearRecent = action("clear_recent", "Clear recent history", "Forget the recently changed settings", () -> { recent().clear(); saveLists(); });
    // Persisted window geometry (scaled GUI pixels).
    public final NumberSetting winX = add(new NumberSetting("win_x", "Window X", "", -1, -1, 10000, 1)).visibleWhen(() -> false);
    public final NumberSetting winY = add(new NumberSetting("win_y", "Window Y", "", -1, -1, 10000, 1)).visibleWhen(() -> false);
    public final NumberSetting winW = add(new NumberSetting("win_w", "Window W", "", 420, 300, 10000, 1)).visibleWhen(() -> false);
    public final NumberSetting winH = add(new NumberSetting("win_h", "Window H", "", 260, 180, 10000, 1)).visibleWhen(() -> false);
    public final TextSetting favorites = add(new TextSetting("favorites", "Favorites", "", "", 4000)).visibleWhen(() -> false);
    public final TextSetting recentList = add(new TextSetting("recent", "Recent", "", "", 4000)).visibleWhen(() -> false);

    private final LinkedHashSet<String> favs = new LinkedHashSet<>();
    private final LinkedList<String> recent = new LinkedList<>();
    private String loadedFav = null, loadedRecent = null;

    public ClickGuiModule() {
        super("click_gui", "ClickGUI", "Module menu. Bind opens it", Category.INTERFACE, true);
        setKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
        INSTANCE = this;
    }
    @Override public boolean toggleable() { return false; }
    @Override public void resetToDefaults() { super.resetToDefaults(); setKey(GLFW.GLFW_KEY_RIGHT_SHIFT); }

    /** Opens the menu in the selected style. */
    public static Screen create(Screen parent) {
        dev.krivetka.client.sound.Sounds.openMenu();
        if (INSTANCE != null && INSTANCE.style.is("Classic")) return new dev.krivetka.client.gui.clickgui.ClickGuiScreen(parent);
        return new dev.krivetka.client.gui.clickgui.ModernClickGuiScreen(parent);
    }
    public static void open(Screen parent) { MinecraftClient.getInstance().setScreen(create(parent)); }

    private void sync() {
        if (!Objects.equals(loadedFav, favorites.get())) {
            loadedFav = favorites.get(); favs.clear();
            for (String s : loadedFav.split(",")) if (!s.isBlank()) favs.add(s.trim());
        }
        if (!Objects.equals(loadedRecent, recentList.get())) {
            loadedRecent = recentList.get(); recent.clear();
            for (String s : loadedRecent.split(",")) if (!s.isBlank()) recent.add(s.trim());
        }
    }
    private void saveLists() {
        favorites.set(String.join(",", favs)); loadedFav = favorites.get();
        recentList.set(String.join(",", recent)); loadedRecent = recentList.get();
        dev.krivetka.client.config.ConfigManager.markDirty();
    }

    public boolean isFavorite(Module m) { sync(); return favs.contains(m.id()); }
    public void toggleFavorite(Module m) { sync(); if (!favs.remove(m.id())) favs.add(m.id()); saveLists(); }
    public List<Module> favoriteModules() {
        sync(); List<Module> out = new ArrayList<>();
        for (String id : favs) { Module m = ModuleManager.byId(id); if (m != null) out.add(m); }
        return out;
    }
    /** Recently changed settings, newest first, as "module/setting". */
    public List<String> recent() { sync(); return recent; }

    /** Records that a setting was changed from a menu (for the "Recent" list). */
    public static void touch(Module m, Setting<?> s) {
        ClickGuiModule c = INSTANCE;
        if (c == null || m == null || s == null || m == c) return;
        c.sync();
        String k = m.id() + "/" + s.id();
        if (!c.recent.isEmpty() && c.recent.getFirst().equals(k)) return;
        c.recent.remove(k); c.recent.addFirst(k);
        while (c.recent.size() > c.recentSize.i()) c.recent.removeLast();
        c.saveLists();
    }
}
