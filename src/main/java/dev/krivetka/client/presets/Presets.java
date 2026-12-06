package dev.krivetka.client.presets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.config.DataStore;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.hud.HudElement;
import dev.krivetka.client.module.hud.HudModules;
import dev.krivetka.client.module.ui.HudEditorModule;
import dev.krivetka.client.notification.Notifications;
import java.util.*;

/**
 * HUD Presets (layouts of HUD elements) and Module Profiles (sets of enabled gameplay/visual modules).
 * Built-in presets are defined in code; user presets are stored in data/hud_presets.json and data/module_sets.json.
 */
public final class Presets {
    private Presets() {}

    // ================================================================== HUD presets

    /** Element placement in a built-in preset: id, anchor, offX, offY. */
    private record P(String id, String anchor, int ox, int oy) {}

    public static final Map<String, List<P>> HUD_BUILTIN = new LinkedHashMap<>();
    public static final Map<String, String> HUD_DESC = new LinkedHashMap<>();
    static {
        HUD_BUILTIN.put("PvP", List.of(new P("hud_fps", "Top Left", 4, 4), new P("hud_cps", "Top Left", 4, 22), new P("hud_keystrokes", "Bottom Left", 4, -4),
                new P("hud_armor", "Bottom Right", -4, -40), new P("hud_effects", "Top Right", -4, 4), new P("hud_target_info", "Center", 70, 30),
                new P("hud_combo", "Center", 0, -40), new P("hud_cooldowns", "Bottom Center", 100, -26), new P("hud_vitals", "Bottom Center", 0, -40)));
        HUD_DESC.put("PvP", "FPS, CPS, keystrokes, armor, effects, target info, combo, cooldowns");
        HUD_BUILTIN.put("Survival", List.of(new P("hud_coords", "Top Left", 4, 4), new P("hud_direction", "Top Left", 4, 20), new P("hud_biome", "Top Left", 4, 46),
                new P("hud_clock", "Top Left", 4, 62), new P("hud_minimap", "Top Right", -4, 4), new P("hud_armor", "Bottom Right", -4, -40),
                new P("hud_effects", "Center Right", -4, 0), new P("hud_items", "Bottom Right", -4, -4), new P("hud_block_inspector", "Top Center", 0, 4), new P("hud_death", "Bottom Left", 4, -4)));
        HUD_DESC.put("Survival", "Coordinates, direction, biome, clock & weather, minimap, armor, block inspector, last death");
        HUD_BUILTIN.put("Minimal", List.of(new P("hud_fps", "Top Left", 4, 4), new P("hud_coords", "Top Left", 4, 20), new P("hud_effects", "Top Right", -4, 4)));
        HUD_DESC.put("Minimal", "Just FPS, coordinates and effects");
        HUD_BUILTIN.put("Streamer", List.of(new P("hud_logo", "Top Left", 4, 4), new P("hud_fps", "Top Right", -4, 4), new P("hud_keystrokes", "Bottom Left", 4, -4),
                new P("hud_cps", "Bottom Left", 4, -60), new P("hud_server", "Top Right", -4, 22), new P("hud_clock", "Top Right", -4, 50)));
        HUD_DESC.put("Streamer", "Logo, FPS, keystrokes, CPS, server info and clock");
    }

    /** Elements of a preset for the preview: id -> {anchorIndex, ox, oy}. */
    public static List<String[]> previewOf(String name) {
        List<String[]> out = new ArrayList<>();
        if (HUD_BUILTIN.containsKey(name)) {
            for (P p : HUD_BUILTIN.get(name)) out.add(new String[]{p.id, p.anchor, String.valueOf(p.ox), String.valueOf(p.oy)});
            return out;
        }
        JsonObject all = DataStore.read("hud_presets");
        if (!all.has(name)) return out;
        JsonObject mods = all.getAsJsonObject(name).getAsJsonObject("elements");
        for (String id : mods.keySet()) {
            JsonObject o = mods.getAsJsonObject(id);
            if (!o.has("enabled") || !o.get("enabled").getAsBoolean()) continue;
            JsonObject s = o.getAsJsonObject("settings");
            String anchor = s != null && s.has("anchor") ? s.get("anchor").getAsString() : "Free";
            String px = s != null && s.has("pos_x") ? s.get("pos_x").getAsString() : "0";
            String py = s != null && s.has("pos_y") ? s.get("pos_y").getAsString() : "0";
            String ox = s != null && s.has("off_x") ? s.get("off_x").getAsString() : "0";
            String oy = s != null && s.has("off_y") ? s.get("off_y").getAsString() : "0";
            out.add(anchor.equals("Free") ? new String[]{id, "Free", px, py} : new String[]{id, anchor, ox, oy});
        }
        return out;
    }

    public static List<String> hudPresetNames() {
        List<String> out = new ArrayList<>(HUD_BUILTIN.keySet());
        out.addAll(DataStore.read("hud_presets").keySet());
        return out;
    }

    public static boolean isBuiltinHud(String n) { return HUD_BUILTIN.containsKey(n); }

    public static void applyHud(String name) {
        int sw = net.minecraft.client.MinecraftClient.getInstance().getWindow().getScaledWidth();
        int sh = net.minecraft.client.MinecraftClient.getInstance().getWindow().getScaledHeight();
        if (HUD_BUILTIN.containsKey(name)) {
            HudEditorModule.INSTANCE.groups.clear();
            Set<String> ids = new HashSet<>();
            for (P p : HUD_BUILTIN.get(name)) ids.add(p.id);
            for (HudElement e : HudModules.all()) {
                if (e.id().startsWith("hud_widget")) continue;
                e.setEnabled(ids.contains(e.id()));
            }
            for (P p : HUD_BUILTIN.get(name)) {
                if (!(ModuleManager.byId(p.id) instanceof HudElement e)) continue;
                e.anchor.set(p.anchor);
                e.offX.set((double) p.ox); e.offY.set((double) p.oy);
            }
        } else {
            JsonObject all = DataStore.read("hud_presets");
            if (!all.has(name)) return;
            JsonObject pr = all.getAsJsonObject(name);
            JsonObject mods = pr.getAsJsonObject("elements");
            for (HudElement e : HudModules.all()) {
                JsonElement j = mods.get(e.id());
                if (j != null && j.isJsonObject()) e.fromJson(j.getAsJsonObject()); else e.setEnabled(false);
            }
            if (pr.has("editor")) HudEditorModule.INSTANCE.fromJson(pr.getAsJsonObject("editor"));
        }
        ConfigManager.markDirty();
        Notifications.push("HUD preset", name + " applied - adjust it in the HUD editor", Notifications.Kind.SUCCESS, "Configs");
    }

    public static void saveHud(String name) {
        name = ConfigManager.sanitize(name);
        JsonObject all = DataStore.read("hud_presets");
        JsonObject pr = new JsonObject();
        JsonObject mods = new JsonObject();
        for (HudElement e : HudModules.all()) mods.add(e.id(), e.toJson());
        pr.add("elements", mods);
        pr.add("editor", HudEditorModule.INSTANCE.toJson());
        all.add(name, pr);
        DataStore.write("hud_presets", all);
        Notifications.push("HUD preset saved", name, Notifications.Kind.SUCCESS, "Configs");
    }

    public static void deleteHud(String name) {
        JsonObject all = DataStore.read("hud_presets");
        all.remove(name);
        DataStore.write("hud_presets", all);
    }

    // ================================================================== module profiles

    private static final EnumSet<Category> MANAGED = EnumSet.of(Category.COMBAT_VISUALS, Category.PLAYER, Category.WORLD, Category.ANIMATIONS,
            Category.PARTICLES, Category.MISC, Category.UTILITY, Category.COSMETICS);

    public static boolean managed(Module m) { return MANAGED.contains(m.category()) && m.toggleable(); }

    public static final Map<String, List<String>> SETS_BUILTIN = new LinkedHashMap<>();
    public static final Map<String, String> SETS_DESC = new LinkedHashMap<>();
    static {
        SETS_BUILTIN.put("PvP", List.of("target_esp", "hit_effects", "hitboxes", "attack_range", "crosshair", "damage_numbers", "crit_effects",
                "low_health", "damage_direction", "projectile_warning", "totem_pop", "kill_sounds", "hurt_cam", "swing", "fullbright", "block_highlight", "trajectories"));
        SETS_DESC.put("PvP", "Combat indicators: target ESP, hitboxes, crits, damage numbers, warnings");
        SETS_BUILTIN.put("Survival", List.of("fullbright", "block_highlight", "durability_alerts", "death_recovery", "world_markers", "item_effects", "fishing_assistant",
                "hud_loot", "tooltips", "container_preview", "trajectories", "tnt_timer", "world_border", "time_changer"));
        SETS_DESC.put("Survival", "Helpers: markers, death point, durability, fishing, tooltips, container preview");
        SETS_BUILTIN.put("Minimal", List.of("fullbright", "block_highlight"));
        SETS_DESC.put("Minimal", "Almost vanilla: only fullbright and block highlight");
        SETS_BUILTIN.put("Cinematic", List.of("atmosphere", "ambient", "motion_blur", "trails", "cosmetics", "item_physics", "block_break_fx", "portal_fx", "environment"));
        SETS_DESC.put("Cinematic", "Pretty visuals: atmosphere, particles, motion blur, cosmetics, item physics");
    }

    public static List<String> moduleSetNames() {
        List<String> out = new ArrayList<>(SETS_BUILTIN.keySet());
        out.addAll(DataStore.read("module_sets").keySet());
        return out;
    }

    public static boolean isBuiltinSet(String n) { return SETS_BUILTIN.containsKey(n); }

    public static Set<String> setContents(String name) {
        if (SETS_BUILTIN.containsKey(name)) return new LinkedHashSet<>(SETS_BUILTIN.get(name));
        Set<String> out = new LinkedHashSet<>();
        JsonObject all = DataStore.read("module_sets");
        if (all.has(name)) for (JsonElement e : all.getAsJsonArray(name)) out.add(e.getAsString());
        return out;
    }

    public static String activeSet = "";

    public static void applySet(String name) {
        Set<String> on = setContents(name);
        for (Module m : ModuleManager.all()) if (managed(m)) m.setEnabled(on.contains(m.id()));
        activeSet = name;
        ConfigManager.markDirty();
        Notifications.push("Module profile", name + " (" + on.size() + " modules)", Notifications.Kind.SUCCESS, "Configs");
    }

    public static void saveSet(String name) {
        name = ConfigManager.sanitize(name);
        JsonObject all = DataStore.read("module_sets");
        var arr = new com.google.gson.JsonArray();
        for (Module m : ModuleManager.all()) if (managed(m) && m.isEnabled()) arr.add(m.id());
        all.add(name, arr);
        DataStore.write("module_sets", all);
        activeSet = name;
        Notifications.push("Module profile saved", name + " (" + arr.size() + " modules)", Notifications.Kind.SUCCESS, "Configs");
    }

    public static void deleteSet(String name) {
        JsonObject all = DataStore.read("module_sets");
        all.remove(name);
        DataStore.write("module_sets", all);
    }

    /** Cycles to the next module profile (keybind / radial menu). */
    public static void nextSet() {
        List<String> names = moduleSetNames();
        int i = names.indexOf(activeSet);
        applySet(names.get((i + 1) % names.size()));
    }
}
