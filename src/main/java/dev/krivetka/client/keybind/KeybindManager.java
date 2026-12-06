package dev.krivetka.client.keybind;

import dev.krivetka.client.gui.clickgui.ClickGuiScreen;
import dev.krivetka.client.gui.hud.HudEditorScreen;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.ui.ClickGuiModule;
import dev.krivetka.client.module.ui.HudEditorModule;
import dev.krivetka.client.notification.Notifications;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Event-driven module keybinds. Key events arrive from {@code KeyboardMixin} (Keyboard#onKey), so the same
 * path works for physical keys and synthetic input. Toggles fire on press only while no screen is open.
 */
public final class KeybindManager {
    private static final boolean[] HELD = new boolean[GLFW.GLFW_KEY_LAST + 1];

    private KeybindManager() {}

    /** Called for every key event on the game window. action: GLFW_PRESS / GLFW_RELEASE / GLFW_REPEAT. */
    public static void onKey(MinecraftClient mc, int key, int action) {
        if (key < 0 || key > GLFW.GLFW_KEY_LAST) return;
        if (action == GLFW.GLFW_RELEASE) { HELD[key] = false; return; }
        if (action != GLFW.GLFW_PRESS) return;
        HELD[key] = true;
        if (dev.krivetka.client.ClientControl.destructed()) return;
        if (mc.currentScreen != null || mc.getOverlay() != null) return;
        for (Module m : ModuleManager.all()) {
            if (m.key() == key) onPress(mc, m);
            if (m.isEnabled()) for (var st : m.settings()) if (st instanceof dev.krivetka.client.setting.KeySetting ks && ks.key() == key) {
                try { m.onKeyBind(ks); } catch (Throwable t) { dev.krivetka.client.KrivetkaClient.LOG.warn("Key action failed in {}", m.id(), t); }
            }
        }
    }

    /** Clears held state when the window loses focus so keys never get "stuck". */
    private static boolean wasFocused = true;
    private static java.util.function.Supplier<net.minecraft.client.gui.screen.Screen> pendingScreen;

    public static void tick(MinecraftClient mc) {
        if (pendingScreen != null) {
            var sup = pendingScreen; pendingScreen = null;
            if (mc.currentScreen == null) mc.setScreen(sup.get());
        }
        boolean f = mc.isWindowFocused();
        if (wasFocused && !f) java.util.Arrays.fill(HELD, false);
        wasFocused = f;
    }

    private static void onPress(MinecraftClient mc, Module m) {
        // Opening is deferred to the next tick: the same key press would otherwise reach the new screen and close it.
        if (m instanceof ClickGuiModule) { pendingScreen = () -> dev.krivetka.client.module.ui.ClickGuiModule.create(null); return; }
        if (m instanceof HudEditorModule) { pendingScreen = () -> new HudEditorScreen(null); return; }
        if (m.keyScreen() != null) { pendingScreen = m.keyScreen(); return; }
        if (m instanceof dev.krivetka.client.module.animation.ZoomModule) return; // hold-to-zoom, handled in module
        if (!m.toggleable()) return;
        m.toggle();
        dev.krivetka.client.sound.Sounds.toggle(m.isEnabled());
        Notifications.module(m);
        dev.krivetka.client.config.ConfigManager.markDirty();
    }

    public static boolean isHeld(int key) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return key >= 0 && key <= GLFW.GLFW_KEY_LAST && mc.currentScreen == null && HELD[key];
    }

    /** Returns the name of a vanilla binding using this key, or null. */
    public static String vanillaConflict(int key) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (key < 0) return null;
        for (KeyBinding kb : mc.options.allKeys) {
            if (KeyBinding_code(kb) == key) return net.minecraft.text.Text.translatable(kb.getId()).getString();
        }
        return null;
    }

    /** One binding row for the Keybind Manager. */
    public record Bind(Module module, dev.krivetka.client.setting.KeySetting setting) {
        public int key() { return setting == null ? module.key() : setting.key(); }
        public String name() { return setting == null ? module.name() : module.name() + " \u203A " + setting.name(); }
        public void set(int k) { if (setting == null) module.setKey(k); else setting.set(k); }
        public int def() { return setting == null ? module.defaultKey() : setting.defaultValue(); }
    }

    /** All client key bindings: module toggles/openers and module-owned extra keys. */
    public static java.util.List<Bind> allBinds() {
        java.util.List<Bind> out = new java.util.ArrayList<>();
        for (Module m : ModuleManager.all()) {
            out.add(new Bind(m, null));
            for (var st : m.settings()) if (st instanceof dev.krivetka.client.setting.KeySetting ks) out.add(new Bind(m, ks));
        }
        return out;
    }

    /** Describes what else uses the key (other client binds and vanilla), or null when it is free. */
    public static String conflict(Bind self) {
        int k = self.key();
        if (k < 0) return null;
        for (Bind b : allBinds()) if (b.key() == k && !(b.module() == self.module() && b.setting() == self.setting())) return b.name();
        return vanillaConflict(k);
    }

    /** Returns another KRIVETKA module bound to the key, or null. */
    public static Module moduleConflict(int key, Module self) {
        if (key < 0) return null;
        for (Module m : ModuleManager.all()) if (m != self && m.key() == key) return m;
        return null;
    }

    private static int KeyBinding_code(KeyBinding kb) {
        InputUtil.Key k = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(kb);
        return k.getCategory() == InputUtil.Type.KEYSYM ? k.getCode() : Integer.MIN_VALUE;
    }

    public static String keyName(int key) {
        if (key < 0) return "None";
        return InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
    }
}
