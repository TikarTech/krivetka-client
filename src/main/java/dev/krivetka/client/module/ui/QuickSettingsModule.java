package dev.krivetka.client.module.ui;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.setting.*;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.client.gui.screen.Screen;

/** Quick Settings: a compact panel with the toggles you choose, opened by its key. */
public final class QuickSettingsModule extends Module {
    public static QuickSettingsModule INSTANCE;
    public final TextSetting items = add(new TextSetting("items", "Items", "", "fullbright,zoom,hud_fps,hud_coords,crosshair,minimap,motion_blur,performance,esp,nametags,photo_mode,stopwatch", 4000)).visibleWhen(() -> false);
    public final ModeSetting layout = mode("layout", "Layout", "Grid of tiles or a vertical list", "Grid", "Grid", "List");
    public final BoolSetting closeOnRelease = bool("close_on_release", "Hold to show", "Close the panel when its key is released", false);
    public final ActionSetting open = action("open", "Open Quick Settings", "Edit which toggles appear", () -> net.minecraft.client.MinecraftClient.getInstance().setScreen(new dev.krivetka.client.gui.tools.QuickSettingsScreen(net.minecraft.client.MinecraftClient.getInstance().currentScreen)));

    public QuickSettingsModule() {
        super("quick_settings", "Quick Settings", "Compact panel with your favourite toggles. Bind a key to open it in game", Category.INTERFACE, true);
        setKey(org.lwjgl.glfw.GLFW.GLFW_KEY_GRAVE_ACCENT);
        INSTANCE = this;
    }
    @Override public boolean toggleable() { return false; }
    @Override public Supplier<Screen> keyScreen() { return () -> new dev.krivetka.client.gui.tools.QuickSettingsScreen(null); }

    public List<Module> modules() {
        List<Module> out = new ArrayList<>();
        for (String s : items.get().split(",")) { Module m = ModuleManager.byId(s.trim()); if (m != null && !out.contains(m)) out.add(m); }
        return out;
    }
    public boolean has(Module m) { return modules().contains(m); }
    public void toggleItem(Module m) {
        List<Module> l = modules();
        if (!l.remove(m)) l.add(m);
        StringJoiner j = new StringJoiner(",");
        for (Module x : l) j.add(x.id());
        items.set(j.toString());
        dev.krivetka.client.config.ConfigManager.markDirty();
    }
}
