package dev.krivetka.client.module;

import com.google.gson.JsonObject;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.Lang;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class Module {
    private final String id;
    private final String name;
    private final String description;
    private final Category category;
    private final boolean defaultEnabled;
    private boolean enabled;
    private int key = -1; // GLFW key code, -1 = unbound
    private int defaultKey = -1;
    private final List<Setting<?>> settings = new ArrayList<>();

    protected Module(String id, String name, String description, Category category, boolean defaultEnabled) {
        this.id = id; this.name = name; this.description = description; this.category = category;
        this.defaultEnabled = defaultEnabled; this.enabled = defaultEnabled;
    }

    protected <S extends Setting<?>> S add(S s) { settings.add(s); return s; }
    protected BoolSetting bool(String id, String name, String desc, boolean def) { return add(new BoolSetting(id, name, desc, def)); }
    protected NumberSetting num(String id, String name, String desc, double def, double min, double max, double step) { return add(new NumberSetting(id, name, desc, def, min, max, step)); }
    protected NumberSetting num(String id, String name, String desc, double def, double min, double max, double step, String suffix) { return add(new NumberSetting(id, name, desc, def, min, max, step, suffix)); }
    protected ModeSetting mode(String id, String name, String desc, String def, String... modes) { return add(new ModeSetting(id, name, desc, def, modes)); }
    protected ColorSetting color(String id, String name, String desc, int def) { return add(new ColorSetting(id, name, desc, def)); }
    protected TextSetting text(String id, String name, String desc, String def, int max) { return add(new TextSetting(id, name, desc, def, max)); }
    protected KeySetting keySetting(String id, String name, String desc, int def) { return add(new KeySetting(id, name, desc, def)); }
    protected ActionSetting action(String id, String name, String desc, Runnable r) { return add(new ActionSetting(id, name, desc, r)); }
    protected ColorSetting colorA(String id, String name, String desc, int def) { return add(new ColorSetting(id, name, desc, def, true)); }

    public String id() { return id; }
    public String name() { return Lang.t("krivetka.module." + id, name); }
    public String description() { return Lang.t("krivetka.module." + id + ".desc", description); }
    public Category category() { return category; }
    public List<Setting<?>> settings() { return Collections.unmodifiableList(settings); }
    public boolean isEnabled() { return enabled; }
    public int key() { return key; }
    public void setKey(int key) { this.key = key; }
    public int defaultKey() { return defaultKey; }
    /** Called by ModuleManager after construction: remembers the default key binding. */
    public void captureDefaults() { defaultKey = key; }
    /** A module-owned extra key (KeySetting) was pressed in game. Only called while the module is enabled. */
    public void onKeyBind(KeySetting k) {}
    /** When non-null, the module key opens this screen instead of toggling the module. */
    public java.util.function.Supplier<net.minecraft.client.gui.screen.Screen> keyScreen() { return null; }
    /** Modules that cannot be toggled (e.g. pure settings holders) override this. */
    public boolean toggleable() { return true; }

    public final void setEnabled(boolean on) {
        if (on == enabled) return;
        enabled = on;
        try { if (on) onEnable(); else onDisable(); }
        catch (Throwable t) { dev.krivetka.client.KrivetkaClient.LOG.error("Module {} toggle failed", id, t); }
    }
    public final void toggle() { setEnabled(!enabled); }

    protected void onEnable() {}
    protected void onDisable() {}
    /** Called every client tick while enabled. */
    public void onTick() {}

    public void resetToDefaults() {
        settings.forEach(Setting::reset);
        key = defaultKey;
        setEnabled(defaultEnabled);
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("enabled", enabled);
        o.addProperty("key", key);
        JsonObject s = new JsonObject();
        for (Setting<?> st : settings) if (!(st instanceof ActionSetting)) s.add(st.id(), st.toJson());
        o.add("settings", s);
        return o;
    }

    public void fromJson(JsonObject o) {
        if (o == null) return;
        if (o.has("settings") && o.get("settings").isJsonObject()) {
            JsonObject s = o.getAsJsonObject("settings");
            for (Setting<?> st : settings) if (s.has(st.id())) st.fromJson(s.get(st.id()));
        }
        try { if (o.has("key")) key = o.get("key").getAsInt(); } catch (Exception ignored) { }
        try { if (o.has("enabled")) setEnabled(o.get("enabled").getAsBoolean()); } catch (Exception ignored) { }
    }
}
