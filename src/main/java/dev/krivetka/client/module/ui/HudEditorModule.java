package dev.krivetka.client.module.ui;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import org.lwjgl.glfw.GLFW;

public final class HudEditorModule extends Module {
    public static HudEditorModule INSTANCE;
    public final BoolSetting snap = bool("snap", "Snap to grid", "Snap elements to a grid while dragging", true);
    public final NumberSetting grid = num("grid", "Grid size", "Snap grid size", 4, 1, 16, 1, " px");
    public final NumberSetting blurRadius = num("blur_radius", "HUD blur radius", "Blur strength behind HUD elements with Blur enabled", 8, 2, 20, 1, " px").visibleWhen(() -> false);
    public final ModeSetting blurQuality = mode("blur_quality", "HUD blur quality", "Resolution of the blurred backdrop (Low is the fastest)", "Medium", "Low", "Medium", "High").visibleWhen(() -> false);
    public final BoolSetting avoidToasts = bool("avoid_toasts", "Avoid vanilla toasts", "Move top-right HUD elements down while advancement/recipe toasts are shown", true);
    /** HUD groups (elements merged into one row). Stored inside this module's config entry. */
    public final java.util.List<dev.krivetka.client.module.hud.HudGroup> groups = new java.util.ArrayList<>();
    public HudEditorModule() {
        super("hud_editor", "HUD Editor", "Drag, resize and style HUD elements. Bind opens it", Category.INTERFACE, true);
        setKey(GLFW.GLFW_KEY_RIGHT_CONTROL);
        INSTANCE = this;
    }
    @Override public boolean toggleable() { return false; }
    @Override public void resetToDefaults() { super.resetToDefaults(); setKey(GLFW.GLFW_KEY_RIGHT_CONTROL); groups.clear(); }

    @Override public com.google.gson.JsonObject toJson() {
        var o = super.toJson();
        var arr = new com.google.gson.JsonArray();
        for (var g : groups) arr.add(g.toJson());
        o.add("groups", arr);
        return o;
    }

    @Override public void fromJson(com.google.gson.JsonObject o) {
        super.fromJson(o);
        groups.clear();
        if (o != null && o.has("groups") && o.get("groups").isJsonArray()) {
            for (var e : o.getAsJsonArray("groups")) {
                var g = dev.krivetka.client.module.hud.HudGroup.fromJson(e);
                if (g != null) groups.add(g);
            }
        }
    }
}
