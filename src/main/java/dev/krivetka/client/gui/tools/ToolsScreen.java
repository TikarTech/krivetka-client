package dev.krivetka.client.gui.tools;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Hub with every KRIVETKA tool screen. */
public final class ToolsScreen extends KitScreen {
    public record Tool(String icon, String name, String desc, boolean needsWorld, Function<Screen, Screen> open) {}
    public static final List<Tool> TOOLS = new ArrayList<>();
    static {
        TOOLS.add(new Tool("\u2726", "Theme Studio", "Accent colours, panels, effects, backgrounds, saved themes", false, dev.krivetka.client.gui.theme.ThemeStudioScreen::new));
        TOOLS.add(new Tool("\u2699", "Config Manager", "Profiles, import/export, backups, sync", false, dev.krivetka.client.gui.config.ConfigScreen::new));
        TOOLS.add(new Tool("K", "Keybind Manager", "All binds in one place with conflict checks", false, KeybindsScreen::new));
        TOOLS.add(new Tool("\u2709", "Notification Center", "History of all notifications", false, NotificationCenterScreen::new));
        TOOLS.add(new Tool("\u26A1", "Quick Settings", "Small panel with your most used toggles", false, QuickSettingsScreen::new));
        TOOLS.add(new Tool("\u263A", "Profile", "Your profile card and statistics", false, ProfileScreen::new));
        TOOLS.add(new Tool("\u271A", "Crosshair Editor", "Shapes, colours, outline, animation, custom image", false, CrosshairEditorScreen::new));
        TOOLS.add(new Tool("\u25A3", "HUD Editor", "Move, group and style HUD elements", true, dev.krivetka.client.gui.hud.HudEditorScreen::new));
        TOOLS.add(new Tool("\u270E", "Widget Studio", "Build your own HUD widgets from placeholders", false, WidgetStudioScreen::new));
        TOOLS.add(new Tool("\u2605", "Cosmetic Studio", "Capes, wings, auras, halos and sets", false, CosmeticStudioScreen::new));
        TOOLS.add(new Tool("\u25A9", "Screenshots", "Browse, open, copy and delete screenshots", false, ScreenshotsScreen::new));
        TOOLS.add(new Tool("\u2691", "World Markers", "Waypoints for the current world", true, WaypointsScreen::new));
        TOOLS.add(new Tool("A", "Fonts", "Import TTF/OTF fonts with Cyrillic check", false, FontsScreen::new));
        TOOLS.add(new Tool("\u25B6", "Replay Camera", "Record and replay camera paths", true, ReplayScreen::new));
        TOOLS.add(new Tool("\u25CE", "Radial Menu", "Edit the sectors of the radial quick menu", false, dev.krivetka.client.gui.radial.RadialEditorScreen::new));
        TOOLS.add(new Tool("\u2692", "Crafting Assistant", "Search your recipes and see what is missing", true, CraftingAssistantScreen::new));
        TOOLS.add(new Tool("\u25A6", "Item Browser", "Every item with search, @mod filter, details and recipes", false, ItemBrowserScreen::new));
        TOOLS.add(new Tool("\u2630", "Chat History", "Search everything you received in chat", false, ChatHistoryScreen::new));
        TOOLS.add(new Tool("\u2B07", "Mod Manager", "Find, check and install Fabric mods", false, dev.krivetka.client.gui.mods.ModManagerScreen::new));
    }

    private String query = "";

    public ToolsScreen(Screen parent) { super("Tools", parent); prefW = 520; prefH = 320; }

    /** Opens a tool by (part of) its name, e.g. "screenshots", "waypoints". */
    public static void open(String key, Screen parent) {
        MinecraftClient mc = MinecraftClient.getInstance();
        String k = key.toLowerCase(java.util.Locale.ROOT).replace(" ", "");
        if (k.equals("waypoints") || k.equals("markers")) k = "worldmarkers";
        for (Tool t : TOOLS) {
            String n = t.name().toLowerCase(java.util.Locale.ROOT).replace(" ", "");
            if (n.equals(k) || n.startsWith(k)) {
                if (t.needsWorld() && mc.world == null) return;
                Screen s = t.open().apply(parent);
                mc.send(() -> mc.setScreen(s));
                return;
            }
        }
    }

    public static void open() { MinecraftClient mc = MinecraftClient.getInstance(); mc.send(() -> mc.setScreen(new ToolsScreen(mc.currentScreen))); }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        subtitle = TOOLS.size() + " tools";
        field(ctx, mx, my, "q", px + pw - 170, py + 8, 160, 16, query, "Search tools", true, v -> query = v);
        int cols = Math.max(2, (pw - 20) / 165);
        int tw = (pw - 20 - (cols - 1) * 6) / cols, th = 44;
        int top = py + 34;
        int y0 = beginScroll(ctx, "tools", px + 8, top, pw - 16, py + ph - 10 - top);
        int i = 0;
        String q = query.toLowerCase(Locale.ROOT);
        boolean inWorld = client.world != null;
        for (Tool t : TOOLS) {
            if (!q.isBlank() && !(t.name + " " + t.desc).toLowerCase(Locale.ROOT).contains(q)) continue;
            int x = px + 10 + (i % cols) * (tw + 6), y = y0 + (i / cols) * (th + 6);
            i++;
            if (!rowVisible(y, th)) continue;
            boolean avail = !t.needsWorld || inWorld;
            boolean hov = avail && Render2D.hovered(mx, my, x, y, tw, th);
            Render2D.roundRect(ctx, x, y, tw, th, Theme.radius(), hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
            if (hov) Render2D.roundOutline(ctx, x, y, tw, th, Theme.radius(), 1f, ColorUtil.withAlpha(Theme.accent(), 160));
            Render2D.roundRect(ctx, x + 6, y + 8, 26, 26, 6, ColorUtil.withAlpha(Theme.accent(), avail ? 70 : 25));
            Render2D.centeredText(ctx, t.icon, x + 19, y + 17, avail ? 0xFFFFFFFF : Theme.TEXT_FAINT, false);
            Render2D.text(ctx, Render2D.ellipsis(t.name, tw - 44), x + 38, y + 8, avail ? Theme.TEXT : Theme.TEXT_FAINT, false);
            List<String> lines = wrap(avail ? t.desc : "Join a world to use this tool", tw - 44);
            for (int l = 0; l < Math.min(2, lines.size()); l++) Render2D.text(ctx, lines.get(l), x + 38, y + 19 + l * 10, Theme.TEXT_FAINT, false);
            if (avail) region(x, y, tw, th, b -> client.setScreen(t.open.apply(this)));
        }
        endScroll(ctx, y0 + ((i + cols - 1) / cols) * (th + 6));
    }
}
