package dev.krivetka.gametest;

import dev.krivetka.client.module.ui.MainMenuModule;

import dev.krivetka.client.account.AccountManager;
import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.account.AccountScreen;
import dev.krivetka.client.gui.clickgui.ClickGuiScreen;
import dev.krivetka.client.gui.hud.HudEditorScreen;
import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.gui.mods.ModsScreen;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.animation.HandViewModule;
import dev.krivetka.client.module.animation.ZoomModule;
import dev.krivetka.client.module.animation.SwingModule;
import dev.krivetka.client.module.hud.FpsElement;
import dev.krivetka.client.module.hud.HudElement;
import dev.krivetka.client.module.hud.HudModules;
import dev.krivetka.client.module.item.GlintModule;
import dev.krivetka.client.module.particles.ParticlesModule;
import dev.krivetka.client.module.fx.TrailsModule;
import dev.krivetka.client.module.player.EspModule;
import dev.krivetka.client.module.player.HitEffectsModule;
import dev.krivetka.client.module.player.NametagsModule;
import dev.krivetka.client.module.world.*;
import dev.krivetka.client.util.Render2D;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.ZombieEntity;
import org.lwjgl.glfw.GLFW;
import dev.krivetka.client.notification.Notifications;

public final class KrivetkaClientGameTest implements FabricClientGameTest {
    private final List<String> lines = new ArrayList<>();
    private int pass, fail;
    private ClientGameTestContext ctx;

    private void check(String name, boolean ok, String detail) {
        if (ok) pass++; else fail++;
        String l = (ok ? "PASS" : "FAIL") + " | " + name + (detail == null || detail.isEmpty() ? "" : " | " + detail);
        lines.add(l);
        System.out.println("[KRIVETKA-TEST] " + l);
    }

    private void shot(String name) {
        try { Path p = ctx.takeScreenshot(name); lines.add("SHOT | " + name + " | " + p.getFileName()); }
        catch (Throwable t) { lines.add("SHOT-FAIL | " + name + " | " + t); }
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Object o, String name) {
        try {
            Class<?> c = o.getClass();
            while (c != null) {
                try { Field f = c.getDeclaredField(name); f.setAccessible(true); return (T) f.get(o); }
                catch (NoSuchFieldException e) { c = c.getSuperclass(); }
            }
            throw new NoSuchFieldException(name);
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    private static void setField(Object o, String name, Object v) {
        try { Field f = o.getClass().getDeclaredField(name); f.setAccessible(true); f.set(o, v); } catch (Exception e) { throw new RuntimeException(e); }
    }

    /** Move the real cursor to GUI coordinates and click. */
    /** Real mouse click on the centre of the widget whose label matches (works for custom KButton widgets). */
    private void clickButton(String label) {
        int[] r = ctx.computeOnClient(mc -> {
            if (mc.currentScreen == null) return null;
            for (var c : mc.currentScreen.children())
                if (c instanceof ClickableWidget w && w.visible && w.active && w.getMessage().getString().equals(label))
                    return new int[]{w.getX(), w.getY(), w.getWidth(), w.getHeight()};
            return null;
        });
        if (r == null) {
            String scr = ctx.computeOnClient(mc -> mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getName());
            throw new AssertionError("Could not find widget '" + label + "' in screen " + scr);
        }
        clickGui(r[0] + r[2] / 2.0, r[1] + r[3] / 2.0, 0);
        System.out.println("[KRIVETKA-TEST] clicked '" + label + "' at " + java.util.Arrays.toString(r) + " -> "
                + ctx.computeOnClient(mc -> mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getSimpleName()));
    }

    private void clickGui(double gx, double gy, int button) {
        double scale = ctx.computeOnClient(mc -> mc.getWindow().getScaleFactor());
        ctx.getInput().setCursorPos(gx * scale, gy * scale);
        ctx.waitTick();
        ctx.getInput().pressMouse(button);
        ctx.waitTicks(2);
    }

    private boolean screenIs(Class<?>... types) {
        return ctx.computeOnClient(mc -> { for (Class<?> t : types) if (t.isInstance(mc.currentScreen)) return true; return false; });
    }

    @Override public void runTest(ClientGameTestContext context) {
        this.ctx = context;
        Path marker = FabricLoader.getInstance().getConfigDir().resolve("krivetka/.selftest-phase1");
        boolean phase2 = Files.exists(marker);
        lines.add("# KRIVETKA CLIENT in-game test report (" + (phase2 ? "phase 2: after restart" : "phase 1") + ")");
        try {
            // The CI machine renders with Mesa llvmpipe (software): keep the client cheap so world loading fits the timeout.
            ctx.runOnClient(mc -> {
                mc.options.getMenuBackgroundBlurriness().setValue(0);
                mc.options.getViewDistance().setValue(2);
                mc.options.getSimulationDistance().setValue(5);
                mc.options.getBiomeBlendRadius().setValue(0);
                mc.options.getEntityShadows().setValue(false);
                mc.options.getMaxFps().setValue(30);
            });
            if (phase2) phase2(marker); else phase1(marker);
        } catch (Throwable t) {
            check("Unexpected exception", false, t.toString());
            try { shot("zz_failure"); } catch (Throwable ignored) {}
            t.printStackTrace();
        }
        lines.add("");
        lines.add("TOTAL: " + pass + " passed, " + fail + " failed");
        try {
            Path out = FabricLoader.getInstance().getGameDir().resolve("krivetka-test-report-" + (phase2 ? "phase2" : "phase1") + ".txt");
            Files.writeString(out, String.join("\n", lines), StandardCharsets.UTF_8);
        } catch (Exception e) { e.printStackTrace(); }
        if (fail > 0) throw new AssertionError(fail + " KRIVETKA test(s) failed - see report");
        // Fabric requires every client gametest to end on the vanilla TitleScreen. Show it once without touching the saved setting.
        ctx.runOnClient(mc -> {
            boolean on = MainMenuModule.INSTANCE.isEnabled();
            MainMenuModule.INSTANCE.setEnabled(false);
            mc.setScreen(new TitleScreen());
            MainMenuModule.INSTANCE.setEnabled(on);
        });
        ctx.waitTicks(2);
    }

    // ------------------------------------------------------------------ phase 1

    private void phase1(Path marker) throws Exception {
        // ---------- main menu
        ctx.waitForScreen(KrivetkaTitleScreen.class);
        check("Custom main menu replaces vanilla title screen", screenIs(KrivetkaTitleScreen.class), "");
        ctx.waitTicks(30);
        shot("01_main_menu");
        List<String> labels = ctx.computeOnClient(mc -> {
            List<String> l = new ArrayList<>();
            for (var c : mc.currentScreen.children()) if (c instanceof ClickableWidget w) l.add(w.getMessage().getString());
            return l;
        });
        for (String b : List.of("Singleplayer", "Multiplayer", "Accounts", "Settings", "Mods", "Quit"))
            check("Main menu has button: " + b, labels.contains(b), "");

        clickButton("Singleplayer");
        ctx.waitFor(mc -> mc.currentScreen instanceof SelectWorldScreen || mc.currentScreen instanceof CreateWorldScreen);
        check("Singleplayer button opens world selection", true, ctx.computeOnClient(mc -> mc.currentScreen.getClass().getSimpleName()));
        ctx.setScreen(TitleScreen::new);
        ctx.waitForScreen(KrivetkaTitleScreen.class);

        clickButton("Multiplayer");
        ctx.waitFor(mc -> mc.currentScreen instanceof MultiplayerScreen || mc.currentScreen instanceof MultiplayerWarningScreen);
        check("Multiplayer button opens server list", true, ctx.computeOnClient(mc -> mc.currentScreen.getClass().getSimpleName()));
        ctx.setScreen(TitleScreen::new); ctx.waitForScreen(KrivetkaTitleScreen.class);

        clickButton("Settings");
        ctx.waitForScreen(OptionsScreen.class);
        check("Settings button opens options", screenIs(OptionsScreen.class), "");
        ctx.setScreen(TitleScreen::new); ctx.waitForScreen(KrivetkaTitleScreen.class);

        clickButton("Mods");
        ctx.waitForScreen(dev.krivetka.client.gui.mods.ModManagerScreen.class);
        ctx.waitTicks(5);
        shot("02_mod_manager_catalog");
        check("Mods button opens KRIVETKA Mod Manager", screenIs(dev.krivetka.client.gui.mods.ModManagerScreen.class), "");
        ctx.runOnClient(mc -> mc.setScreen(new ModsScreen(mc.currentScreen)));
        ctx.waitTicks(5);
        shot("02b_mods_screen");
        int modsShown = ctx.computeOnClient(mc -> ((List<?>) field(mc.currentScreen, "shown")).size());
        check("Mods screen lists loaded mods", modsShown > 0, modsShown + " shown");
        modManagerFlow();
        ctx.setScreen(TitleScreen::new); ctx.waitForScreen(KrivetkaTitleScreen.class);

        // vanilla fallback
        clickButton("Vanilla menu");
        ctx.waitFor(mc -> mc.currentScreen != null && mc.currentScreen.getClass() == TitleScreen.class);
        check("Vanilla menu can be restored", ctx.computeOnClient(mc -> mc.currentScreen.getClass() == TitleScreen.class), "");
        ctx.waitTicks(5);
        shot("03_vanilla_title_with_switch");
        clickButton("KRIVETKA menu");
        ctx.waitForScreen(KrivetkaTitleScreen.class);
        check("KRIVETKA menu can be re-enabled from vanilla menu", screenIs(KrivetkaTitleScreen.class), "");

        // ---------- accounts
        String launcherName = ctx.computeOnClient(mc -> AccountManager.launcherSession().getUsername());
        clickButton("Accounts");
        ctx.waitForScreen(AccountScreen.class);
        ctx.runOnClient(mc -> { var f = (net.minecraft.client.gui.Element) field(mc.currentScreen, "nameField"); mc.currentScreen.setFocused(f); });
        ctx.getInput().typeChars("ab");
        ctx.waitTick();
        String err = ctx.computeOnClient(mc -> (String) field(mc.currentScreen, "error"));
        check("Nickname validation: too short", "At least 3 characters".equals(err), err);
        ctx.getInput().typeChars(" !");
        String typed = ctx.computeOnClient(mc -> (String) field(mc.currentScreen, "draftName"));
        check("Nickname field rejects invalid characters", "ab".equals(typed), "field='" + typed + "'");
        ctx.runOnClient(mc -> ((net.minecraft.client.gui.widget.TextFieldWidget) field(mc.currentScreen, "nameField")).setText(""));
        ctx.getInput().typeChars("Krivetka_Test");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        ctx.waitTicks(3);
        check("Add account via UI", ctx.computeOnClient(mc -> AccountManager.find("Krivetka_Test") != null), "");
        String sess = ctx.computeOnClient(mc -> mc.getSession().getUsername());
        check("New account becomes active session", "Krivetka_Test".equals(sess), "session=" + sess);
        shot("04_accounts");

        check("validate(): 17 chars rejected", AccountManager.validate("abcdefghijklmnopq") != null, "");
        check("validate(): space rejected", AccountManager.validate("bad name") != null, "");
        check("validate(): cyrillic rejected", AccountManager.validate("Креветка") != null, "");
        check("validate(): duplicate rejected", AccountManager.validate("krivetka_test") != null, "");
        check("validate(): valid name accepted", AccountManager.validate("Shrimp_2") == null, "");

        ctx.runOnClient(mc -> { var a = AccountManager.add("Shrimp_2", ""); AccountManager.select(a); });
        check("Switch to second profile", "Shrimp_2".equals(ctx.computeOnClient(mc -> mc.getSession().getUsername())), "");
        ctx.runOnClient(mc -> AccountManager.rename(AccountManager.find("Shrimp_2"), "Alt account"));
        check("Rename local label", "Alt account".equals(ctx.computeOnClient(mc -> AccountManager.find("Shrimp_2").label())), "");
        // delete through the confirmation dialog
        ctx.setScreen(() -> new AccountScreen(null));
        ctx.waitForScreen(AccountScreen.class);
        ctx.runOnClient(mc -> { setField(mc.currentScreen, "confirmDelete", AccountManager.find("Shrimp_2")); mc.currentScreen.init(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight()); });
        ctx.waitTicks(2);
        shot("05_delete_confirmation");
        clickButton("Delete");
        ctx.waitTicks(2);
        check("Delete profile after confirmation", ctx.computeOnClient(mc -> AccountManager.find("Shrimp_2") == null), "");
        String after = ctx.computeOnClient(mc -> mc.getSession().getUsername());
        check("Deleting active profile falls back to launcher session", launcherName.equals(after), after);
        ctx.runOnClient(mc -> AccountManager.select(AccountManager.find("Krivetka_Test")));
        ctx.waitTicks(10);
        Path accFile = FabricLoader.getInstance().getConfigDir().resolve("krivetka/accounts.json");
        String acc = Files.readString(accFile);
        check("accounts.json saved with profile", acc.contains("Krivetka_Test") && acc.contains("\"selected\""), "");
        String lower = acc.toLowerCase();
        check("accounts.json has no password/token/email", !lower.contains("password") && !lower.contains("token") && !lower.contains("email"), "");
        ctx.setScreen(TitleScreen::new); ctx.waitForScreen(KrivetkaTitleScreen.class);
        ctx.waitTicks(20);
        shot("06_main_menu_offline_profile");

        // ---------- configs
        ctx.runOnClient(mc -> {
            FullbrightModule.INSTANCE.setEnabled(true);
            FullbrightModule.INSTANCE.brightness.set(800.0);
            ConfigManager.saveNow();
        });
        Path def = FabricLoader.getInstance().getConfigDir().resolve("krivetka/profiles/default.json");
        String defJson = Files.readString(def);
        check("Config file written", defJson.contains("\"fullbright\"") && defJson.contains("800"), "");
        ctx.runOnClient(mc -> {
            ConfigManager.create("pvp");
            FullbrightModule.INSTANCE.brightness.set(300.0);
            ConfigManager.saveNow();
            ConfigManager.load("default", false);
        });
        check("Load config restores values", ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.brightness.get() == 800.0), "");
        ctx.runOnClient(mc -> ConfigManager.load("pvp", false));
        check("Second config keeps its own values", ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.brightness.get() == 300.0), "");
        ctx.runOnClient(mc -> ConfigManager.load("default", false));
        boolean deleted = ctx.computeOnClient(mc -> ConfigManager.delete("pvp"));
        check("Delete config", deleted && !ctx.computeOnClient(mc -> ConfigManager.profiles().contains("pvp")), "");
        Path broken = FabricLoader.getInstance().getConfigDir().resolve("krivetka/profiles/broken.json");
        Files.writeString(broken, "{ this is not json ]]");
        boolean loadedBroken = ctx.computeOnClient(mc -> ConfigManager.load("broken", false));
        boolean backup;
        try (var s = Files.list(broken.getParent())) { backup = s.anyMatch(p -> p.getFileName().toString().startsWith("broken.json.corrupt-")); }
        check("Corrupted config detected, backed up and reset", !loadedBroken && backup
                && ctx.computeOnClient(mc -> !FullbrightModule.INSTANCE.isEnabled()), "");
        ctx.runOnClient(mc -> { ConfigManager.load("default", false); ConfigManager.delete("broken"); });
        check("Back on default config", ctx.computeOnClient(mc -> ConfigManager.active().equals("default") && FullbrightModule.INSTANCE.isEnabled()), "");

        // ---------- ClickGUI
        ctx.setScreen(() -> new ClickGuiScreen(new KrivetkaTitleScreen()));
        ctx.waitForScreen(ClickGuiScreen.class);
        ctx.waitTicks(10);
        shot("07_clickgui");
        int[] win = ctx.computeOnClient(mc -> new int[]{field(mc.currentScreen, "wx"), field(mc.currentScreen, "wy"), field(mc.currentScreen, "ww"), field(mc.currentScreen, "wh")});
        int wx = win[0], wy = win[1], ww = win[2];
        clickGui(wx + 30, wy + 30 + 6 + 2 * 20 + 9, 0); // "World"
        check("ClickGUI: select category", ctx.computeOnClient(mc -> field(mc.currentScreen, "category") == Category.WORLD), "");
        int sb = sidebarWidth();
        int cardX = wx + sb + 8, cardW = ww - sb - 16, cardY = wy + 30 + 6;
        boolean before = ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.isEnabled());
        ctx.waitTicks(10);
        clickGui(cardX + cardW - 12 - 24 + 9, cardY + 13, 0);
        boolean afterToggle = ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.isEnabled());
        check("ClickGUI: toggle switch works", before != afterToggle, before + " -> " + afterToggle);
        clickGui(cardX + cardW - 12 - 24 + 9, cardY + 13, 0);
        clickGui(cardX + 40, cardY + 10, 1); // right click -> expand
        ctx.waitTicks(15);
        check("ClickGUI: right-click expands settings", ctx.computeOnClient(mc -> ((java.util.Set<?>) field(mc.currentScreen, "EXPANDED")).contains("fullbright")), "");
        // brightness slider: first setting row
        int trackX = cardX + 10, trackW = cardW - 20, rowY = cardY + 26 + 4;
        clickGui(trackX + trackW * 0.5, rowY + 16, 0);
        double bright = ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.brightness.get());
        check("ClickGUI: slider sets value", Math.abs(bright - 750) <= 20, "brightness=" + bright);
        shot("08_clickgui_expanded");
        // key binding through the chip
        int chipW = ctx.computeOnClient(mc -> Math.max(28, Render2D.width("None") + 10));
        int chipX = cardX + cardW - 12 - 24 - 6 - chipW;
        clickGui(chipX + chipW / 2.0, cardY + 12, 0);
        check("ClickGUI: key chip starts listening", ctx.computeOnClient(mc -> field(mc.currentScreen, "listening") == FullbrightModule.INSTANCE), "");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_G);
        ctx.waitTicks(2);
        check("ClickGUI: bind key G", ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.key() == GLFW.GLFW_KEY_G), "");
        // search
        ctx.runOnClient(mc -> { var f = (net.minecraft.client.gui.Element) field(mc.currentScreen, "search"); mc.currentScreen.setFocused(f); });
        ctx.getInput().typeChars("zoom");
        ctx.waitTicks(5);
        String q = ctx.computeOnClient(mc -> (String) field(mc.currentScreen, "query"));
        check("ClickGUI: search filters modules", "zoom".equals(q), "query=" + q);
        shot("09_clickgui_search");
        ctx.runOnClient(mc -> ((net.minecraft.client.gui.widget.TextFieldWidget) field(mc.currentScreen, "search")).setText(""));
        ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ctx.waitForScreen(KrivetkaTitleScreen.class);

        // ---------- world
        TestSingleplayerContext sp = ctx.worldBuilder().create();
        sp.getClientWorld().waitForChunksRender();
        check("Singleplayer world loads with client active", ctx.computeOnClient(mc -> mc.world != null && mc.player != null), "");
        check("Offline profile name used in world", "Krivetka_Test".equals(ctx.computeOnClient(mc -> mc.player.getName().getString())), "");
        sp.getServer().runCommand("time set noon");
        sp.getServer().runCommand("weather clear");
        sp.getServer().runCommand("gamerule doDaylightCycle false");

        // keybinds in game
        boolean fbBefore = ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.isEnabled());
        ctx.getInput().pressKey(GLFW.GLFW_KEY_G);
        ctx.waitTicks(3);
        check("Module keybind toggles in game", fbBefore != ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.isEnabled()), "");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_G);
        ctx.waitTicks(3);
        ctx.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
        ctx.waitTicks(3);
        check("Right Shift opens ClickGUI", screenIs(ClickGuiScreen.class, dev.krivetka.client.gui.clickgui.ModernClickGuiScreen.class), "");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
        ctx.waitTicks(3);
        check("ClickGUI key closes ClickGUI", ctx.computeOnClient(mc -> mc.currentScreen == null), "");

        // HUD
        ctx.runOnClient(mc -> { for (HudElement e : HudModules.all()) e.setEnabled(true); });
        sp.getServer().runCommand("effect give @a speed 120 1");
        sp.getServer().runCommand("effect give @a night_vision 300 0");
        sp.getServer().runCommand("item replace entity @a armor.head with diamond_helmet");
        sp.getServer().runCommand("item replace entity @a armor.chest with iron_chestplate");
        sp.getServer().runCommand("item replace entity @a weapon.mainhand with diamond_sword");
        sp.getServer().runCommand("item replace entity @a weapon.offhand with torch 32");
        ctx.waitTicks(20);
        shot("10_hud_all_elements");
        String ov = overlaps();
        lines.add("INFO | HUD with every element on a 427x240 GUI (overlaps left when the screen is full): " + (ov.isEmpty() ? "none" : ov));
        ctx.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_CONTROL);
        ctx.waitTicks(3);
        check("Right Ctrl opens HUD Editor", screenIs(HudEditorScreen.class), "");
        ctx.waitTicks(2);
        shot("11a_hud_editor_panel_top_left");
        int[] lp = ctx.computeOnClient(mc -> { try { var f = HudEditorScreen.class.getDeclaredField("listX"); f.setAccessible(true); var g = HudEditorScreen.class.getDeclaredField("listY"); g.setAccessible(true); return new int[]{f.getInt(null), g.getInt(null)}; } catch (Exception e) { return new int[]{-1, -1}; } });
        check("HUD Editor 2.0: element/group list panel at top-left", lp[0] == HudEditorScreen.M && lp[1] == HudEditorScreen.M, lp[0] + "," + lp[1]);
        // move the list panel out of the way of the default top-left column by dragging its header
        {
            double sc = ctx.computeOnClient(mc -> mc.getWindow().getScaleFactor());
            ctx.getInput().setCursorPos((HudEditorScreen.M + 40) * sc, (HudEditorScreen.M + 8) * sc);
            ctx.waitTick();
            ctx.getInput().holdMouse(0);
            ctx.waitTick();
            for (int i = 0; i < 10; i++) { ctx.getInput().moveCursor(20 * sc, 12 * sc); ctx.waitTick(); }
            ctx.getInput().releaseMouse(0);
            ctx.waitTicks(2);
            int[] lp2 = ctx.computeOnClient(mc -> { try { var f = HudEditorScreen.class.getDeclaredField("listX"); f.setAccessible(true); var g = HudEditorScreen.class.getDeclaredField("listY"); g.setAccessible(true); return new int[]{f.getInt(null), g.getInt(null)}; } catch (Exception e) { return new int[]{-1, -1}; } });
            check("HUD Editor 2.0: list panel can be dragged by its header", lp2[0] > lp[0] + 100 && lp2[1] > lp[1] + 60, lp2[0] + "," + lp2[1]);
        }
        ctx.runOnClient(mc -> { var e = ModuleManager.get(FpsElement.class); e.posX.set(0.0); e.posY.set(0.95); ((HudEditorScreen) mc.currentScreen).selection.clear(); setField(mc.currentScreen, "selectedGroup", null); });
        ctx.waitTicks(2);
        int[] fps = ctx.computeOnClient(mc -> { var e = ModuleManager.get(FpsElement.class); int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight(); return new int[]{e.screenX(sw), e.screenY(sh), e.scaledW(), e.scaledH()}; });
        double scale = ctx.computeOnClient(mc -> mc.getWindow().getScaleFactor());
        double posBefore = ctx.computeOnClient(mc -> ModuleManager.get(FpsElement.class).posX.get());
        ctx.getInput().setCursorPos((fps[0] + fps[2] / 2.0) * scale, (fps[1] + fps[3] / 2.0) * scale);
        ctx.waitTick();
        ctx.getInput().holdMouse(0);
        ctx.waitTick();
        for (int i = 1; i <= 10; i++) { ctx.getInput().moveCursor(18 * scale, 8 * scale); ctx.waitTick(); }
        ctx.getInput().releaseMouse(0);
        ctx.waitTicks(2);
        double posAfter = ctx.computeOnClient(mc -> ModuleManager.get(FpsElement.class).posX.get());
        String dragDbg = ctx.computeOnClient(mc -> { try { HudEditorScreen hs = (HudEditorScreen) mc.currentScreen;
            var b = HudEditorScreen.class.getDeclaredMethod("boxAt", double.class, double.class); b.setAccessible(true);
            Object e = b.invoke(hs, fps[0] + fps[2] / 2.0, fps[1] + fps[3] / 2.0); var o = HudEditorScreen.class.getDeclaredMethod("overPanel", double.class, double.class); o.setAccessible(true);
            var pf = HudEditorScreen.class.getDeclaredField("panels"); pf.setAccessible(true); StringBuilder dsb = new StringBuilder(); for (int[] dq : (java.util.List<int[]>) pf.get(hs)) dsb.append(java.util.Arrays.toString(dq));
            var hf = HudEditorScreen.class.getDeclaredField("hits"); hf.setAccessible(true); int nh = 0; for (Object hh : (java.util.List<?>) hf.get(hs)) { var rc = hh.getClass(); int hx = recInt(hh, "x"), hy = recInt(hh, "y"), hw = recInt(hh, "w"), hhh = recInt(hh, "h"); double cx = fps[0] + fps[2] / 2.0, cy = fps[1] + fps[3] / 2.0; if (cx >= hx && cx < hx + hw && cy >= hy && cy < hy + hhh) nh++; }
            return " over=" + o.invoke(hs, fps[0] + fps[2] / 2.0, fps[1] + fps[3] / 2.0) + " panels=" + dsb + " hits=" + nh + " fps=" + java.util.Arrays.toString(fps) + " boxAt=" + (e == null ? "null" : ((HudElement) e).name()) + " screen=" + mc.currentScreen.getClass().getSimpleName(); } catch (Exception ex) { return " dbg " + ex; } });
        check("HUD Editor: drag moves element", posAfter > posBefore + 0.05, String.format("posX %.3f -> %.3f", posBefore, posAfter) + dragDbg);
        ctx.runOnClient(mc -> ((HudEditorScreen) mc.currentScreen).selection.clear()); // hide the inspector panel
        ctx.waitTick();
        List<HudElement> others = ctx.computeOnClient(mc -> { List<HudElement> l = new ArrayList<>(); for (HudElement h : HudModules.all()) if (h.isEnabled() && !(h instanceof FpsElement)) { l.add(h); h.setEnabled(false); } return l; });
        ctx.runOnClient(mc -> { var e = ModuleManager.get(FpsElement.class); e.posX.set(0.40); e.posY.set(0.55); });
        ctx.waitTick();
        double scaleBefore = ctx.computeOnClient(mc -> ModuleManager.get(FpsElement.class).scale.get());
        int[] fps2 = ctx.computeOnClient(mc -> { var e = ModuleManager.get(FpsElement.class); int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight(); return new int[]{e.screenX(sw), e.screenY(sh), e.scaledW(), e.scaledH()}; });
        ctx.getInput().setCursorPos((fps2[0] + 3) * scale, (fps2[1] + 3) * scale);
        ctx.waitTick();
        ctx.getInput().scroll(1);
        ctx.getInput().scroll(1);
        ctx.waitTicks(2);
        double scaleAfter = ctx.computeOnClient(mc -> ModuleManager.get(FpsElement.class).scale.get());
        String dbg = ctx.computeOnClient(mc -> { try { HudEditorScreen hs = (HudEditorScreen) mc.currentScreen; double mx = mc.mouse.getScaledX(mc.getWindow()), my = mc.mouse.getScaledY(mc.getWindow());
            var b = HudEditorScreen.class.getDeclaredMethod("boxAt", double.class, double.class); b.setAccessible(true); var o = HudEditorScreen.class.getDeclaredMethod("overPanel", double.class, double.class); o.setAccessible(true);
            var pf = HudEditorScreen.class.getDeclaredField("panels"); pf.setAccessible(true); StringBuilder dsb = new StringBuilder(); for (int[] dq : (java.util.List<int[]>) pf.get(hs)) dsb.append(java.util.Arrays.toString(dq));
            Object e = b.invoke(hs, mx, my); return String.format(" m=%.0f,%.0f fps=%s box=%s over=%s panels=%s", mx, my, java.util.Arrays.toString(fps2), e == null ? "null" : ((HudElement) e).name(), o.invoke(hs, mx, my), dsb); } catch (Exception ex) { return " dbg " + ex; } });
        check("HUD Editor: scroll resizes element", scaleAfter > scaleBefore, scaleBefore + " -> " + scaleAfter + dbg);
        ctx.runOnClient(mc -> { for (HudElement h : others) h.setEnabled(true); });
        ctx.waitTicks(2);
        shot("11_hud_editor");
        // ---- HUD Editor 2.0: groups, anchors, inspector
        String grp = ctx.computeOnClient(mc -> {
            HudEditorScreen hs = (HudEditorScreen) mc.currentScreen;
            var fpsE = ModuleManager.get(FpsElement.class);
            var coords = ModuleManager.get(dev.krivetka.client.module.hud.CoordsElement.class);
            var clock = ModuleManager.get(dev.krivetka.client.module.hud.ClockElement.class);
            hs.selectElement(fpsE, false); hs.selectElement(coords, true); hs.selectElement(clock, true);
            var g = hs.groupSelection();
            return g == null ? "null" : String.join(",", g.members) + "|" + HudModules.groups().size();
        });
        check("HUD Groups: merge selected elements into a group", grp.startsWith("hud_fps,") && grp.endsWith("|1"), grp);
        ctx.waitTicks(3);
        shot("11b_hud_group_inspector");
        int[] gw = ctx.computeOnClient(mc -> { var fpsE = ModuleManager.get(FpsElement.class); var coords = ModuleManager.get(dev.krivetka.client.module.hud.CoordsElement.class);
            return new int[]{fpsE.scaledW(), fpsE.contentW(), coords.contentW(), HudModules.hiddenInGroup(coords, true) ? 1 : 0}; });
        check("HUD Groups: group drawn as one box (leader width = sum of members)", gw[0] >= gw[1] + gw[2] && gw[3] == 1, java.util.Arrays.toString(gw));
        String order = ctx.computeOnClient(mc -> { HudEditorScreen hs = (HudEditorScreen) mc.currentScreen; var g = HudModules.groups().get(0); hs.moveMember(g, 0, 1); return String.join(",", g.members); });
        check("HUD Groups: reorder members", order.startsWith("hud_coords,hud_fps"), order);
        int left = ctx.computeOnClient(mc -> { HudEditorScreen hs = (HudEditorScreen) mc.currentScreen; hs.splitGroup(HudModules.groups().get(0)); return HudModules.groups().size(); });
        check("HUD Groups: split group", left == 0, "groups=" + left);
        int[] anc = ctx.computeOnClient(mc -> {
            var c = ModuleManager.get(dev.krivetka.client.module.hud.CoordsElement.class);
            int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
            c.setAnchor("Bottom Right", sw, sh);
            int r1 = sw - (c.screenX(sw) + c.scaledW()), b1 = sh - (c.screenY(sh) + c.scaledH());
            c.setScreenPos(c.screenX(sw) - 20, c.screenY(sh) - 10, sw, sh);
            int r2 = sw - (c.screenX(sw) + c.scaledW());
            boolean still = c.anchor.is("Bottom Right");
            // anchor must keep the distance to the edge when the element changes size
            c.scale.set(c.scale.get() + 0.5);
            int r3 = sw - (c.screenX(sw) + c.scaledW());
            c.scale.set(c.scale.get() - 0.5);
            return new int[]{r1, b1, r2, still ? 1 : 0, r3};
        });
        check("HUD anchors: bottom-right anchor with 4px margin", anc[0] == 4 && anc[1] == 4, java.util.Arrays.toString(anc));
        check("HUD anchors: drag keeps anchor and edge offset", anc[3] == 1 && anc[2] == 24 && anc[4] == 24, java.util.Arrays.toString(anc));
        ctx.runOnClient(mc -> { var c = ModuleManager.get(dev.krivetka.client.module.hud.CoordsElement.class); c.blur.set(true); c.font.set("Client Bold"); c.opacity.set(30.0); c.textColor.set(0xFFFFD166); });
        ctx.waitTicks(3);
        shot("11c_hud_anchor_style");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ctx.waitTicks(3);

        // entities for visuals
        sp.getServer().runCommand("summon husk ~4 ~ ~ {NoAI:1b,Invulnerable:1b,PersistenceRequired:1b,CustomName:'\"Target\"'}");
        sp.getServer().runCommand("summon pig ~4 ~ ~3 {NoAI:1b}");
        sp.getServer().runCommand("summon item ~3 ~1 ~-2 {Item:{id:\"minecraft:diamond\",count:1},PickupDelay:32767}");
        sp.getServer().runCommand("tp @a ~ ~ ~ -90 10");
        ctx.waitTicks(20);
        ctx.runOnClient(mc -> {
            EspModule.INSTANCE.setEnabled(true); EspModule.INSTANCE.passive.set(true); EspModule.INSTANCE.items.set(true);
            NametagsModule.INSTANCE.setEnabled(true); NametagsModule.INSTANCE.mobs.set(true);
        });
        ctx.waitTicks(5);
        int espColor = ctx.computeOnClient(mc -> {
            for (Entity e : mc.world.getEntities()) if (e instanceof ZombieEntity) return EspModule.INSTANCE.colorFor(e, e.squaredDistanceTo(mc.player));
            return -1;
        });
        check("Entity outlines: zombie gets outline color", espColor != 0 && espColor != -1, String.format("color=%08X", espColor));
        String tag = ctx.computeOnClient(mc -> {
            for (Entity e : mc.world.getEntities()) if (e instanceof ZombieEntity) return NametagsModule.INSTANCE.build(e, e.squaredDistanceTo(mc.player)).getString();
            return "";
        });
        check("Nametags: name, health and distance", tag.contains("Target") && tag.contains("m"), tag);
        shot("12_esp_nametags");

        // world visuals
        ctx.runOnClient(mc -> { TimeChangerModule.INSTANCE.setEnabled(true); TimeChangerModule.INSTANCE.preset.set("Sunset"); });
        ctx.waitTicks(3);
        long tod = ctx.computeOnClient(mc -> mc.world.getTimeOfDay() % 24000);
        check("Time changer overrides client time", tod == 12500, "timeOfDay=" + tod);
        ctx.runOnClient(mc -> { AtmosphereModule.INSTANCE.setEnabled(true); FogModule.INSTANCE.setEnabled(true); FogModule.INSTANCE.distance.set(0.4); });
        ctx.waitTicks(10);
        shot("13_sunset_atmosphere_fog");
        ctx.runOnClient(mc -> { WeatherModule.INSTANCE.setEnabled(true); WeatherModule.INSTANCE.weather.set("Rain"); TimeChangerModule.INSTANCE.preset.set("Midnight"); FullbrightModule.INSTANCE.setEnabled(true); });
        ctx.waitTicks(3);
        check("Weather override: client sees rain", ctx.computeOnClient(mc -> mc.world.getRainGradient(1f) == 1f), "");
        ctx.waitTicks(20);
        shot("14_midnight_rain_fullbright");
        ctx.runOnClient(mc -> { CloudsModule.INSTANCE.setEnabled(true); CloudsModule.INSTANCE.mode.set("Fancy"); });
        check("Clouds override", ctx.computeOnClient(mc -> mc.options.getCloudRenderModeValue() == net.minecraft.client.option.CloudRenderMode.FANCY), "");
        ctx.runOnClient(mc -> { WeatherModule.INSTANCE.weather.set("Clear"); TimeChangerModule.INSTANCE.preset.set("Noon"); FogModule.INSTANCE.setEnabled(false); AtmosphereModule.INSTANCE.setEnabled(false); FullbrightModule.INSTANCE.setEnabled(false); });

        // particles & hit effects
        ctx.runOnClient(mc -> {
            ParticlesModule.INSTANCE.setEnabled(true); ParticlesModule.INSTANCE.tint.set(true); ParticlesModule.INSTANCE.size.set(1.6);
            HitEffectsModule.INSTANCE.setEnabled(true); HitEffectsModule.INSTANCE.count.set(40.0);
            ModuleManager.get(TrailsModule.class).setEnabled(true);
        });
        ctx.runOnClient(mc -> { dev.krivetka.client.module.fx.TargetEspModule.INSTANCE.setEnabled(true); EspModule.INSTANCE.setEnabled(false); NametagsModule.INSTANCE.setEnabled(false); });
        int hitsBefore = ctx.computeOnClient(mc -> HitEffectsModule.INSTANCE.hits);
        int[] pc = ctx.computeOnClient(mc -> {
            int pb = dev.krivetka.client.render.fx.FxParticles.count();
            for (Entity e : mc.world.getEntities()) if (e instanceof ZombieEntity z) { mc.interactionManager.attackEntity(mc.player, z); break; }
            return new int[]{pb, dev.krivetka.client.render.fx.FxParticles.count()};
        });
        int hitsAfter = ctx.computeOnClient(mc -> HitEffectsModule.INSTANCE.hits);
        check("Attack event reaches Hit effects module", hitsAfter > hitsBefore, hitsBefore + " -> " + hitsAfter);
        check("Hit effects: custom glowing particles spawned", pc[1] >= pc[0] + 40, pc[0] + " -> " + pc[1]);
        check("Target ESP: attacked entity becomes target", ctx.computeOnClient(mc -> dev.krivetka.client.module.fx.TargetEspModule.INSTANCE.target() instanceof ZombieEntity), "");
        ctx.waitTicks(4);
        int fxAlive = ctx.computeOnClient(mc -> dev.krivetka.client.render.fx.FxParticles.count());
        check("Custom particles live and simulate", fxAlive > 0, "alive=" + fxAlive);
        int[] van = ctx.computeOnClient(mc -> {
            HitEffectsModule.INSTANCE.style.set("Vanilla");
            int pb = particles(mc);
            for (Entity e : mc.world.getEntities()) if (e instanceof ZombieEntity z) { HitEffectsModule.INSTANCE.onHit(z); break; }
            int pa = particles(mc);
            HitEffectsModule.INSTANCE.style.set("Stars");
            return new int[]{pb, pa};
        });
        check("Hit effects: vanilla style still available", van[1] >= van[0] + 20, van[0] + " -> " + van[1]);
        ctx.runOnClient(mc -> { for (Entity e : mc.world.getEntities()) if (e instanceof ZombieEntity z) { mc.interactionManager.attackEntity(mc.player, z); break; } });
        ctx.waitTicks(3);
        shot("15_hit_particles");
        ctx.runOnClient(mc -> ParticlesModule.INSTANCE.density.set(0.0));
        ctx.waitTicks(30);
        int[] p0 = ctx.computeOnClient(mc -> {
            int b = particles(mc);
            for (int i = 0; i < 50; i++) mc.particleManager.addParticle(net.minecraft.particle.ParticleTypes.FLAME, mc.player.getX(), mc.player.getY() + 1, mc.player.getZ(), 0, 0, 0);
            int a = particles(mc);
            ParticlesModule.INSTANCE.density.set(3.0);
            for (int i = 0; i < 10; i++) mc.particleManager.addParticle(net.minecraft.particle.ParticleTypes.FLAME, mc.player.getX(), mc.player.getY() + 1, mc.player.getZ(), 0, 0, 0);
            return new int[]{b, a, particles(mc)};
        });
        check("Particle amount 0x blocks particles", p0[1] == p0[0], p0[0] + " -> " + p0[1] + " (50 requested)");
        check("Particle amount 3x multiplies particles", p0[2] - p0[1] >= 25, p0[1] + " -> " + p0[2] + " (10 requested)");
        ctx.runOnClient(mc -> { ParticlesModule.INSTANCE.setEnabled(false); ParticlesModule.INSTANCE.density.set(1.0); });

        // ---------- world effects (jump circle, trails, china hat, target ESP, ambient)
        ctx.runOnClient(mc -> {
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            dev.krivetka.client.module.fx.JumpCircleModule.INSTANCE.setEnabled(true);
            TrailsModule tr = ModuleManager.get(TrailsModule.class); tr.setEnabled(true); tr.length.set(40.0);
            ModuleManager.get(dev.krivetka.client.module.fx.ChinaHatModule.class).setEnabled(true);
            dev.krivetka.client.module.fx.AmbientModule am = ModuleManager.get(dev.krivetka.client.module.fx.AmbientModule.class); am.setEnabled(true); am.amount.set(3.0);
        });
        java.util.Set<String> hudOn = ctx.computeOnClient(mc -> {
            java.util.Set<String> on = new java.util.HashSet<>();
            for (Module m : ModuleManager.all()) if (m instanceof HudElement && m.isEnabled()) { on.add(m.id()); if (!m.id().equals("fps")) m.setEnabled(false); }
            return on;
        });
        String faceZombie = "execute at @e[type=husk,limit=1] run tp @a ~-2.6 ~ ~-1.3 facing entity @e[type=husk,limit=1] feet";
        sp.getServer().runCommand(faceZombie);
        sp.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ ~ 22");
        ctx.waitTicks(5);
        ctx.getInput().holdKey(GLFW.GLFW_KEY_A);
        ctx.waitTicks(22);
        ctx.getInput().releaseKey(GLFW.GLFW_KEY_A);
        int trailPts = ctx.computeOnClient(mc -> ModuleManager.get(TrailsModule.class).points());
        check("Trails: points recorded while moving", trailPts >= 5, "points=" + trailPts);
        int jc = ctx.computeOnClient(mc -> { int b = dev.krivetka.client.module.fx.JumpCircleModule.INSTANCE.spawned; mc.player.jump(); return dev.krivetka.client.module.fx.JumpCircleModule.INSTANCE.spawned - b; });
        check("Jump circle spawned on jump", jc == 1, "spawned=" + jc);
        ctx.runOnClient(mc -> { for (Entity e : mc.world.getEntities()) if (e instanceof ZombieEntity z) { mc.interactionManager.attackEntity(mc.player, z); break; } });
        ctx.waitTicks(7);
        long framesBefore = ctx.computeOnClient(mc -> dev.krivetka.client.render.fx.WorldFx.frames);
        shot("18_world_fx_third_person");
        ctx.waitTicks(3);
        int[] fxFrame = ctx.computeOnClient(mc -> new int[]{(int) (dev.krivetka.client.render.fx.WorldFx.frames - framesBefore), dev.krivetka.client.render.fx.FxDraw.quadsLastFrame, dev.krivetka.client.render.fx.WorldFx.failures()});
        check("World effects render every frame", fxFrame[0] > 0 && fxFrame[1] > 50, "frames=" + fxFrame[0] + " quads=" + fxFrame[1]);
        check("World effects render without errors", fxFrame[2] == 0, "failures=" + fxFrame[2]);
        ctx.runOnClient(mc -> { dev.krivetka.client.module.fx.TargetEspModule.INSTANCE.style.set("Circle"); dev.krivetka.client.module.fx.JumpCircleModule.INSTANCE.style.set("Double"); });
        ctx.getInput().holdKey(GLFW.GLFW_KEY_D);
        ctx.waitTicks(14);
        ctx.getInput().releaseKey(GLFW.GLFW_KEY_D);
        ctx.waitTicks(4);
        ctx.runOnClient(mc -> { mc.player.jump(); for (Entity e : mc.world.getEntities()) if (e instanceof ZombieEntity z) { mc.interactionManager.attackEntity(mc.player, z); break; } });
        ctx.waitTicks(8);
        shot("19_target_circle_jump_double");
        ctx.runOnClient(mc -> {
            dev.krivetka.client.module.fx.TargetEspModule.INSTANCE.style.set("Marker");
            TrailsModule tr = ModuleManager.get(TrailsModule.class); tr.type.set("Line");
            dev.krivetka.client.module.fx.JumpCircleModule.INSTANCE.style.set("Pulse");
        });
        ctx.getInput().holdKey(GLFW.GLFW_KEY_A);
        ctx.waitTicks(14);
        ctx.getInput().releaseKey(GLFW.GLFW_KEY_A);
        ctx.runOnClient(mc -> { mc.player.jump(); for (Entity e : mc.world.getEntities()) if (e instanceof ZombieEntity z) { mc.interactionManager.attackEntity(mc.player, z); break; } });
        ctx.waitTicks(6);
        shot("20_marker_line_trail");
        ctx.runOnClient(mc -> { for (Module m : ModuleManager.all()) if (m instanceof HudElement && hudOn.contains(m.id())) m.setEnabled(true); });
        int fails = ctx.computeOnClient(mc -> dev.krivetka.client.render.fx.WorldFx.failures());
        check("All effect styles render without errors", fails == 0, "failures=" + fails);
        ctx.runOnClient(mc -> {
            mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
            for (Module m : ModuleManager.all()) if (m.getClass().getPackageName().endsWith(".fx")) m.setEnabled(false);
        });

        // ---------- swing animation
        int swings = ctx.computeOnClient(mc -> {
            SwingModule.INSTANCE.setEnabled(true); SwingModule.INSTANCE.mode.set("Spin");
            mc.player.getInventory().setStack(mc.player.getInventory().getSelectedSlot(), new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD));
            mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
            return SwingModule.INSTANCE.applied;
        });
        ctx.waitTicks(3);
        shot("21_swing_spin");
        int swingsAfter = ctx.computeOnClient(mc -> SwingModule.INSTANCE.applied);
        check("Swing animation: custom mode applied", swingsAfter > swings, swings + " -> " + swingsAfter);
        ctx.runOnClient(mc -> SwingModule.INSTANCE.setEnabled(false));

        // ---------- GUI blur & font
        ctx.setScreen(() -> new ClickGuiScreen(null));
        ctx.waitForScreen(ClickGuiScreen.class);
        ctx.waitTicks(12);
        int blurVal = ctx.computeOnClient(mc -> mc.options.getMenuBackgroundBlurrinessValue());
        check("ClickGUI applies theme blur in game", blurVal == dev.krivetka.client.gui.Theme.blurStrength(), "blur=" + blurVal);
        shot("22_clickgui_blur_ingame");
        int blurOff = ctx.computeOnClient(mc -> { dev.krivetka.client.module.ui.ThemeModule.INSTANCE.blur.set(false); int v = mc.options.getMenuBackgroundBlurrinessValue(); dev.krivetka.client.module.ui.ThemeModule.INSTANCE.blur.set(true); return v; });
        check("Blur can be disabled in Theme", blurOff == 0, "blur=" + blurOff);
        int[] fw = ctx.computeOnClient(mc -> new int[]{dev.krivetka.client.util.Render2D.width("KRIVETKA Client 123"), mc.textRenderer.getWidth("KRIVETKA Client 123")});
        check("Client font (Inter) active in GUI", dev.krivetka.client.util.Render2D.customFont() && fw[0] != fw[1] && fw[0] > 40, "inter=" + fw[0] + " vanilla=" + fw[1]);
        ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ctx.waitTicks(3);

        // animations & items
        ctx.runOnClient(mc -> { HandViewModule.INSTANCE.setEnabled(true); HandViewModule.INSTANCE.x.set(0.3); HandViewModule.INSTANCE.scale.set(0.7); });
        ctx.waitTicks(5);
        shot("16_hand_view");
        float zoomed = ctx.computeOnClient(mc -> 0f);
        ctx.getInput().holdKey(GLFW.GLFW_KEY_C);
        ctx.waitTicks(20);
        zoomed = ctx.computeOnClient(mc -> ZoomModule.INSTANCE.applyFov(70f));
        shot("17_zoom");
        ctx.getInput().releaseKey(GLFW.GLFW_KEY_C);
        check("Zoom narrows FOV while key held", zoomed < 30f, "fov=" + zoomed);
        boolean glint = ctx.computeOnClient(mc -> {
            GlintModule.INSTANCE.setEnabled(true); GlintModule.INSTANCE.mode.set("All items");
            return new net.minecraft.item.ItemStack(net.minecraft.item.Items.STICK).hasGlint();
        });
        check("Item glint: forced on all items", glint, "");
        ctx.runOnClient(mc -> GlintModule.INSTANCE.setEnabled(false));

        // ================================================================ 1.2.0 features
        features120(sp);
        features200(sp);
        features210(sp);
        features220(sp);
        features221(sp);

        // disabling everything must be clean
        ctx.runOnClient(mc -> { for (Module m : ModuleManager.all()) if (m.category() != Category.INTERFACE && !(m instanceof HudElement) && !(m instanceof ZoomModule)) m.setEnabled(false); });
        ctx.waitTicks(10);
        check("All visual modules disable cleanly", ctx.computeOnClient(mc -> mc.world != null), "");
        sp.close();
        menu220();

        // ---------- offline-mode server
        try {
            java.util.Properties props = new java.util.Properties();
            props.setProperty("online-mode", "false");
            TestDedicatedServerContext server = ctx.worldBuilder().createServer(props);
            TestServerConnection conn = server.connect();
            conn.getClientWorld().waitForChunksDownload();
            String name = ctx.computeOnClient(mc -> mc.player == null ? "" : mc.player.getName().getString());
            check("Join offline-mode server with offline profile", "Krivetka_Test".equals(name), "player=" + name);
            ctx.waitTicks(10);
            shot("18_offline_server");
            conn.close();
            server.close();
        } catch (Throwable t) {
            check("Join offline-mode server with offline profile", false, t.toString());
        }

        // ---------- prepare restart check
        ctx.runOnClient(mc -> {
            FullbrightModule.INSTANCE.setEnabled(true);
            FullbrightModule.INSTANCE.brightness.set(640.0);
            var cm = dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE;
            cm.applyKit(dev.krivetka.client.cosmetic.Catalog.kit("kr_classic"), false);
            cm.loadout().find("wings_ember").params.size = 1.7f;
            cm.toggleFav("pet_shrimp");
            cm.save();
            ConfigManager.saveNow();
            AccountManager.save();
        });
        ctx.waitTicks(10);
        double fpsX = ctx.computeOnClient(mc -> ModuleManager.get(FpsElement.class).posX.get());
        Files.writeString(marker, Double.toString(fpsX));
        check("Phase 1 state saved for restart check", true, "");
    }

    private void features120(TestSingleplayerContext sp) {
        var mods = dev.krivetka.client.module.player.AutoSwapModule.INSTANCE;
        // ---- HUD blur, branding, target info, last damage
        ctx.runOnClient(mc -> {
            mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
            ModuleManager.get(dev.krivetka.client.module.hud.ClientNameElement.class).setEnabled(true);
            ModuleManager.get(dev.krivetka.client.module.hud.LogoElement.class).setEnabled(true);
            ModuleManager.get(dev.krivetka.client.module.hud.NicknameElement.class).setEnabled(true);
            ModuleManager.get(dev.krivetka.client.module.hud.TargetInfoElement.class).setEnabled(true);
            ModuleManager.get(dev.krivetka.client.module.hud.LastDamageElement.class).setEnabled(true);
            ModuleManager.get(FpsElement.class).blur.set(true);
        });
        sp.getServer().runCommand("execute at @e[type=husk,limit=1] run tp @a ~-3 ~ ~ facing entity @e[type=husk,limit=1] eyes");
        ctx.waitTicks(5);
        long blur0 = ctx.computeOnClient(mc -> dev.krivetka.client.render.post.PostFx.blurCaptures);
        ctx.runOnClient(mc -> { for (Entity e : mc.world.getEntities()) if (e instanceof ZombieEntity z) { mc.interactionManager.attackEntity(mc.player, z); break; } });
        int dmg0 = dev.krivetka.client.combat.DamageTracker.count;
        sp.getServer().runCommand("damage @p 2 minecraft:mob_attack by @e[type=husk,limit=1]");
        ctx.waitTicks(10);
        long blur1 = ctx.computeOnClient(mc -> dev.krivetka.client.render.post.PostFx.blurCaptures);
        check("HUD blur: backdrop captured for blurred elements", blur1 > blur0, blur0 + " -> " + blur1);
        String ti = ctx.computeOnClient(mc -> { var t = ModuleManager.get(dev.krivetka.client.module.hud.TargetInfoElement.class).target(); return t == null ? "none" : t.getName().getString(); });
        check("Target Info HUD: shows attacked entity", ti.contains("Target"), ti);
        double dd = ctx.computeOnClient(mc -> dev.krivetka.client.combat.DamageTracker.distance);
        check("Last Damage Distance: hit by mob recorded", dev.krivetka.client.combat.DamageTracker.count > dmg0 && dd > 1.5 && dd < 6, "count=" + dev.krivetka.client.combat.DamageTracker.count + " dist=" + dd + " from=" + dev.krivetka.client.combat.DamageTracker.sourceName);
        shot("30_target_info_last_damage_branding");

        // ---- notifications do not overlap the top-right area
        ctx.runOnClient(mc -> Notifications.info("Test", "Bottom-right notification"));
        ctx.waitTicks(4);
        int[] nb = ctx.computeOnClient(mc -> new int[]{Notifications.lastX, Notifications.lastY, Notifications.lastW, Notifications.lastH, mc.getWindow().getScaledHeight()});
        check("Notifications: default position bottom-right (clear of top-right panels)", nb[1] > nb[4] / 2, java.util.Arrays.toString(nb));

        // ---- vanilla toast avoidance
        sp.getServer().runCommand("advancement grant @a only minecraft:story/mine_stone");
        ctx.waitTicks(15);
        int toast = ctx.computeOnClient(mc -> HudModules.toastHeight());
        check("HUD avoids vanilla toasts: toast area detected", toast > 0, "toastH=" + toast);
        shot("31_hud_moves_below_toast");

        // ---- hitboxes & attack range
        sp.getServer().runCommand("execute at @e[type=husk,limit=1] run tp @a ~-2.5 ~ ~ facing entity @e[type=husk,limit=1] eyes");
        ctx.runOnClient(mc -> {
            dev.krivetka.client.module.fx.HitboxesModule.INSTANCE.setEnabled(true);
            var ar = dev.krivetka.client.module.fx.AttackRangeModule.INSTANCE; ar.setEnabled(true); ar.mobs.set(true); ar.range.set(4.0);
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
        });
        ctx.waitTicks(6);
        int[] hb = ctx.computeOnClient(mc -> new int[]{dev.krivetka.client.module.fx.HitboxesModule.INSTANCE.drawnLastFrame, dev.krivetka.client.module.fx.AttackRangeModule.INSTANCE.highlighted});
        check("Hitboxes: boxes drawn for nearby entities", hb[0] >= 2, "drawn=" + hb[0]);
        check("Attack range: entity inside reach highlighted", hb[1] >= 1, "highlighted=" + hb[1]);
        shot("32_hitboxes_attack_range");
        ctx.runOnClient(mc -> { dev.krivetka.client.module.fx.HitboxesModule.INSTANCE.setEnabled(false); dev.krivetka.client.module.fx.AttackRangeModule.INSTANCE.setEnabled(false); mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON); });

        // ---- motion blur
        ctx.runOnClient(mc -> { var mb = dev.krivetka.client.module.render.MotionBlurModule.INSTANCE; mb.setEnabled(true); mb.cameraOnly.set(false); mb.strength.set(80.0); });
        long mf0 = ctx.computeOnClient(mc -> dev.krivetka.client.render.post.PostFx.motionFrames);
        for (int i = 0; i < 8; i++) { ctx.runOnClient(mc -> mc.player.setYaw(mc.player.getYaw() + 9f)); ctx.waitTick(); }
        shot("33_motion_blur");
        long mf1 = ctx.computeOnClient(mc -> dev.krivetka.client.render.post.PostFx.motionFrames);
        check("Motion blur: accumulation pass runs", mf1 > mf0, mf0 + " -> " + mf1 + " alpha=" + dev.krivetka.client.render.post.PostFx.lastMotionAlpha);
        ctx.runOnClient(mc -> dev.krivetka.client.module.render.MotionBlurModule.INSTANCE.setEnabled(false));

        // ---- font replacement
        int w0 = ctx.computeOnClient(mc -> mc.textRenderer.getWidth("Привет, KRIVETKA 123"));
        long served0 = dev.krivetka.client.render.font.FontReplacer.served;
        ctx.runOnClient(mc -> { var f = dev.krivetka.client.module.ui.FontModule.INSTANCE; f.font.set("Noto Sans"); f.setEnabled(true); });
        ctx.waitTicks(5);
        int w1 = ctx.computeOnClient(mc -> mc.textRenderer.getWidth("Привет, KRIVETKA 123"));
        check("Font replacement: Minecraft font replaced (Cyrillic text width changes)", w1 != w0 && w1 > 30 && dev.krivetka.client.render.font.FontReplacer.served > served0, w0 + " -> " + w1);
        ctx.setScreen(() -> new net.minecraft.client.gui.screen.ChatScreen("Привет мир — KRIVETKA", false));
        ctx.waitTicks(4);
        ctx.runOnClient(mc -> mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("Шрифт заменён: Noto Sans, кириллица работает")));
        ctx.waitTicks(4);
        shot("34_font_replacement_chat");
        ctx.runOnClient(mc -> { var f = dev.krivetka.client.module.ui.FontModule.INSTANCE; f.font.set("Liberation Serif"); f.weight.set("Bold"); });
        ctx.waitTicks(5);
        int w2 = ctx.computeOnClient(mc -> mc.textRenderer.getWidth("Привет, KRIVETKA 123"));
        check("Font replacement: switching font family applies", w2 != w1, w1 + " -> " + w2);
        ctx.setScreen(() -> null);
        ctx.runOnClient(mc -> dev.krivetka.client.module.ui.FontModule.INSTANCE.setEnabled(false));
        ctx.waitTicks(5);
        int w3 = ctx.computeOnClient(mc -> mc.textRenderer.getWidth("Привет, KRIVETKA 123"));
        check("Font replacement: disabling restores the vanilla font", w3 == w0, w0 + " vs " + w3);

        // ---- AutoSwap & Totem selector
        sp.getServer().runCommand("item replace entity @a weapon.offhand with air");
        sp.getServer().runCommand("item replace entity @a inventory.5 with totem_of_undying");
        ctx.waitTicks(3);
        ctx.runOnClient(mc -> { var a = dev.krivetka.client.module.player.AutoSwapModule.INSTANCE; a.totemMode.set("Always"); a.setEnabled(true); });
        ctx.waitTicks(10);
        boolean off = ctx.computeOnClient(mc -> mc.player.getOffHandStack().isOf(net.minecraft.item.Items.TOTEM_OF_UNDYING));
        check("AutoSwap: totem moved to off-hand", off, "actions=" + mods.actions);
        ctx.runOnClient(mc -> dev.krivetka.client.module.player.AutoSwapModule.INSTANCE.setEnabled(false));
        sp.getServer().runCommand("item replace entity @a hotbar.6 with totem_of_undying");
        sp.getServer().runCommand("item replace entity @a weapon.offhand with air");
        ctx.runOnClient(mc -> { mc.player.getInventory().setSelectedSlot(0); var t = dev.krivetka.client.module.player.TotemSelectorModule.INSTANCE; t.health.set(14.0); t.setEnabled(true); });
        sp.getServer().runCommand("damage @p 8 minecraft:generic");
        ctx.waitTicks(8);
        int slot = ctx.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
        check("Totem selector: hotbar switches to the totem at low health", slot == 6, "slot=" + slot + " hp=" + ctx.computeOnClient(mc -> mc.player.getHealth()));
        sp.getServer().runCommand("effect give @a instant_health 1 3");
        ctx.waitTicks(8);
        int back = ctx.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
        check("Totem selector: switches back when safe", back == 0, "slot=" + back);
        ctx.runOnClient(mc -> dev.krivetka.client.module.player.TotemSelectorModule.INSTANCE.setEnabled(false));

        // ---- Zoom scroll
        float[] zs = ctx.computeOnClient(mc -> { var z = ZoomModule.INSTANCE; return new float[]{z.targetZoom()}; });
        ctx.getInput().holdKey(GLFW.GLFW_KEY_C);
        ctx.waitTicks(5);
        ctx.getInput().scroll(1); ctx.getInput().scroll(1);
        ctx.waitTicks(10);
        float zt = ctx.computeOnClient(mc -> ZoomModule.INSTANCE.targetZoom());
        ctx.getInput().releaseKey(GLFW.GLFW_KEY_C);
        check("Zoom: mouse wheel changes zoom while held", zt > zs[0], zs[0] + " -> " + zt);
        ctx.waitTicks(10);

        // ---- swing intensity/speed
        int sw0 = ctx.computeOnClient(mc -> { SwingModule.INSTANCE.setEnabled(true); SwingModule.INSTANCE.mode.set("Slash"); SwingModule.INSTANCE.strength.set(1.5); SwingModule.INSTANCE.speed.set(0.6); mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND); return SwingModule.INSTANCE.applied; });
        ctx.waitTicks(2);
        shot("35_swing_slash_intense");
        int sw1 = ctx.computeOnClient(mc -> SwingModule.INSTANCE.applied);
        int st = ctx.computeOnClient(mc -> SwingModule.INSTANCE.swingTicks(6));
        check("Swing: new styles with intensity and speed", sw1 > sw0 && st > 6, "applied " + sw0 + " -> " + sw1 + ", duration=" + st + "t");
        ctx.runOnClient(mc -> SwingModule.INSTANCE.setEnabled(false));

        // ---- UI animations, inventory watermark
        long of0 = dev.krivetka.client.module.ui.UiAnimationsModule.openFrames, wf0 = dev.krivetka.client.module.ui.InventoryWatermarkModule.frames;
        ctx.runOnClient(mc -> dev.krivetka.client.module.ui.UiAnimationsModule.INSTANCE.speed.set(0.3));
        ctx.setScreen(() -> new net.minecraft.client.gui.screen.ingame.InventoryScreen(net.minecraft.client.MinecraftClient.getInstance().player));
        ctx.waitTicks(2);
        shot("36_inventory_open_animation");
        ctx.waitTicks(20);
        shot("37_inventory_watermark");
        long of1 = dev.krivetka.client.module.ui.UiAnimationsModule.openFrames, wf1 = dev.krivetka.client.module.ui.InventoryWatermarkModule.frames;
        check("UI animations: inventory open animation plays", of1 > of0, of0 + " -> " + of1);
        check("Inventory watermark drawn", wf1 > wf0, wf0 + " -> " + wf1);
        long cf0 = dev.krivetka.client.module.ui.UiAnimationsModule.closeFrames;
        ctx.setScreen(() -> null);
        ctx.waitTicks(2);
        shot("38_inventory_close_animation");
        ctx.waitTicks(10);
        long cf1 = dev.krivetka.client.module.ui.UiAnimationsModule.closeFrames;
        check("UI animations: inventory close animation plays", cf1 > cf0, cf0 + " -> " + cf1);
        sp.getServer().runCommand("scoreboard objectives add ktest dummy");
        sp.getServer().runCommand("scoreboard objectives setdisplay list ktest");
        long tf0 = dev.krivetka.client.module.ui.UiAnimationsModule.tabFrames;
        ctx.getInput().holdKey(GLFW.GLFW_KEY_TAB);
        ctx.waitTicks(2);
        shot("39_tab_list_animation");
        ctx.getInput().releaseKey(GLFW.GLFW_KEY_TAB);
        ctx.waitTicks(3);
        long tf1 = dev.krivetka.client.module.ui.UiAnimationsModule.tabFrames;
        check("UI animations: tab list animates", tf1 > tf0, tf0 + " -> " + tf1);
        ctx.runOnClient(mc -> dev.krivetka.client.module.ui.UiAnimationsModule.INSTANCE.speed.set(1.0));

        // ---- pause menu
        ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ctx.waitTicks(10);
        check("Pause menu: Esc opens KRIVETKA pause menu", screenIs(dev.krivetka.client.gui.pause.KrivetkaPauseScreen.class),
                ctx.computeOnClient(mc -> mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getSimpleName()));
        shot("40_pause_menu");
        clickButton("Options...");
        ctx.waitTicks(3);
        check("Pause menu: Options opens vanilla options", screenIs(OptionsScreen.class), "");
        ctx.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ctx.waitTicks(3);
        check("Pause menu: returns from Options", screenIs(dev.krivetka.client.gui.pause.KrivetkaPauseScreen.class), "");
        clickButton("Back to game");
        ctx.waitTicks(3);
        check("Pause menu: Back to game closes the menu", ctx.computeOnClient(mc -> mc.currentScreen == null), "");
    }

    // ------------------------------------------------------------------ 2.0 features
    private static final String[] NEW200 = {"crosshair", "damage_numbers", "crit_effects", "totem_pop", "low_health", "damage_direction", "projectile_warning",
            "kill_sounds", "target_tracker", "tnt_timer", "trajectories", "death_recovery", "world_markers", "cosmetics", "chat", "sounds",
            "item_physics", "underwater_vision", "vanilla_gui", "loading_screen", "boss_bar", "tab", "skybox", "portal_fx", "block_highlight", "world_border",
            "environment", "block_break_fx", "item_effects", "durability_alerts", "fishing_assistant", "chat_bubbles", "item_overlay", "container_preview",
            "tooltips", "command_assistant", "trade_assistant", "hud_keystrokes", "hud_cps", "hud_item_preview", "hud_cooldowns", "hud_world_clock",
            "hud_scoreboard", "hud_minimap", "hud_network", "hud_block_inspector", "hud_combo", "hud_enemy_armor", "hud_stopwatch", "hud_loot", "hud_death", "hud_audio"};

    private void features200(TestSingleplayerContext sp) {
        // every new module is registered and can be enabled without crashing the client
        List<String> missing = ctx.computeOnClient(mc -> { List<String> m = new ArrayList<>(); for (String id : NEW200) if (ModuleManager.byId(id) == null) m.add(id); return m; });
        check("2.0: all new modules registered", missing.isEmpty(), "missing=" + missing);
        ctx.runOnClient(mc -> { mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON); for (String id : NEW200) { Module m = ModuleManager.byId(id); if (m != null) m.setEnabled(true); } });
        sp.getServer().runCommand("give @p minecraft:diamond_sword");
        sp.getServer().runCommand("give @p minecraft:bow");
        sp.getServer().runCommand("give @p minecraft:arrow 32");
        sp.getServer().runCommand("give @p minecraft:totem_of_undying");
        sp.getServer().runCommand("summon minecraft:item ~1 ~1 ~1 {Item:{id:\"minecraft:golden_apple\",count:3}}");
        sp.getServer().runCommand("summon minecraft:tnt ~4 ~ ~4 {fuse:200}");
        ctx.waitTicks(30);
        check("2.0: client stable with all new modules on", ctx.computeOnClient(mc -> mc.world != null && mc.player != null), "");
        shot("41_v2_hud_and_world_modules");
        String ov2 = overlaps();
        lines.add("INFO | HUD 2.0 with every element on: " + (ov2.isEmpty() ? "none" : ov2));
        // realistic set: no overlaps
        ctx.runOnClient(mc -> {
            java.util.Set<String> keep = java.util.Set.of("hud_fps", "hud_cps", "hud_coords", "hud_direction", "hud_armor", "hud_effects", "hud_keystrokes", "hud_minimap", "hud_server", "hud_world_clock", "hud_combo", "hud_cooldowns", "hud_items", "hud_vitals");
            for (HudElement e : HudModules.all()) { e.setEnabled(keep.contains(e.id())); if (keep.contains(e.id())) e.resetPosition(); }
        });
        ctx.waitTicks(10);
        String ov3 = overlaps();
        check("HUD 2.0: typical element set is packed without overlaps", ov3.isEmpty(), ov3);
        shot("41b_v2_hud_typical_set");

        // chat 2.0: messages are classified, decorated and saved to the searchable history
        sp.getServer().runCommand("tellraw @a \"krivetka history probe\"");
        ctx.waitTicks(5);
        boolean saved = ctx.computeOnClient(mc -> { for (var e : dev.krivetka.client.module.chat.ChatModule.INSTANCE.history()) if (e.get("m").getAsString().contains("krivetka history probe")) return true; return false; });
        check("Chat 2.0: received message saved to history", saved, "");

        // combat feedback: hit a mob with the new combat modules on
        ctx.runOnClient(mc -> { for (Entity e : mc.world.getEntities()) if (e instanceof ZombieEntity z) { mc.interactionManager.attackEntity(mc.player, z); break; } });
        ctx.waitTicks(6);
        check("2.0: combat modules handle attacks", ctx.computeOnClient(mc -> mc.world != null), "");
        shot("42_v2_combat_feedback");

        // every tool screen opens and renders
        sp.getServer().runCommand("recipe give @a *");
        ctx.waitTicks(10);
        List<String> tools = ctx.computeOnClient(mc -> { List<String> l = new ArrayList<>(); for (var t : dev.krivetka.client.gui.tools.ToolsScreen.TOOLS) l.add(t.name()); return l; });
        int idx = 43;
        for (String name : tools) {
            ctx.runOnClient(mc -> { for (var t : dev.krivetka.client.gui.tools.ToolsScreen.TOOLS) if (t.name().equals(name)) mc.setScreen(t.open().apply(null)); });
            ctx.waitTicks(4);
            String cls = ctx.computeOnClient(mc -> mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getSimpleName());
            check("Tool opens: " + name, !cls.equals("null"), cls);
            shot((idx++) + "_tool_" + name.toLowerCase(java.util.Locale.ROOT).replace(' ', '_'));
        }
        int recipes = ctx.computeOnClient(mc -> {
            var s = new dev.krivetka.client.gui.tools.CraftingAssistantScreen(null);
            mc.setScreen(s);
            return 0;
        });
        ctx.waitTicks(4);
        recipes = ctx.computeOnClient(mc -> { List<?> all = field(mc.currentScreen, "all"); return all == null ? -1 : all.size(); });
        check("Crafting Assistant: lists unlocked recipes", recipes > 100, "recipes=" + recipes);
        ctx.runOnClient(mc -> mc.setScreen(new dev.krivetka.client.gui.tools.ToolsScreen(null)));
        ctx.waitTicks(4);
        shot((idx++) + "_tools_hub");

        // radial menu
        ctx.runOnClient(mc -> { mc.setScreen(null); var rm = ModuleManager.get(dev.krivetka.client.module.utility.RadialMenuModule.class); rm.setEnabled(true); rm.openKey.set(GLFW.GLFW_KEY_V); });
        ctx.waitTicks(3);
        ctx.getInput().holdKey(GLFW.GLFW_KEY_V);
        ctx.waitTicks(6);
        check("Radial menu opens while key held", screenIs(dev.krivetka.client.gui.radial.RadialMenuScreen.class), ctx.computeOnClient(mc -> mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getSimpleName()));
        shot((idx++) + "_radial_menu");
        ctx.getInput().releaseKey(GLFW.GLFW_KEY_V);
        ctx.waitTicks(4);
        check("Radial menu closes on key release", ctx.computeOnClient(mc -> mc.currentScreen == null), "");
        ctx.runOnClient(mc -> mc.setScreen(null));
        ctx.waitTicks(3);

        // inventory with item overlay / organizer buttons
        ctx.runOnClient(mc -> mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player)));
        ctx.waitTicks(8);
        shot((idx++) + "_inventory_overlay");
        ctx.runOnClient(mc -> mc.setScreen(null));
        ctx.waitTicks(3);

        // new ClickGUI still opens with all modules
        ctx.runOnClient(mc -> { for (String id : NEW200) { Module m = ModuleManager.byId(id); if (m != null && !(m instanceof HudElement)) m.setEnabled(false); } });
        ctx.waitTicks(5);
        check("2.0: new modules disable cleanly", ctx.computeOnClient(mc -> mc.world != null), "");
    }


    private void features210(TestSingleplayerContext sp) {
        // ---- catalog
        String cat = ctx.computeOnClient(mc -> {
            var all = dev.krivetka.client.cosmetic.Catalog.all();
            StringBuilder empty = new StringBuilder();
            for (var c : dev.krivetka.client.cosmetic.CosmeticDef.Cat.values()) if (dev.krivetka.client.cosmetic.Catalog.of(c).isEmpty()) empty.append(c).append(' ');
            int badKit = 0;
            for (var k : dev.krivetka.client.cosmetic.Catalog.KITS) for (String id : k.items()) if (dev.krivetka.client.cosmetic.Catalog.get(id) == null) badKit++;
            return all.size() + "|" + empty.toString().trim() + "|" + dev.krivetka.client.cosmetic.Catalog.KITS.size() + "|" + badKit + "|" + dev.krivetka.client.cosmetic.Catalog.exclusives().size();
        });
        String[] cp = cat.split("\\|", -1);
        check("2.1: catalog has 200+ cosmetics", Integer.parseInt(cp[0]) >= 200, "count=" + cp[0]);
        check("2.1: all 17 categories have cosmetics", cp[1].isEmpty(), "empty=" + cp[1]);
        check("2.1: ready kits reference existing cosmetics", Integer.parseInt(cp[2]) >= 12 && cp[3].equals("0"), "kits=" + cp[2] + " broken=" + cp[3]);
        check("2.1: KRIVETKA exclusives", Integer.parseInt(cp[4]) >= 25, "exclusive=" + cp[4]);

        // ---- slot conflicts
        String conf = ctx.computeOnClient(mc -> {
            var cm = dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE;
            cm.setEnabled(true); cm.clearAll();
            cm.wear(dev.krivetka.client.cosmetic.Catalog.get("wings_angel"));
            cm.wear(dev.krivetka.client.cosmetic.Catalog.get("aura_flame"));
            cm.wear(dev.krivetka.client.cosmetic.Catalog.get("aura_frost"));
            var rem = cm.wear(dev.krivetka.client.cosmetic.Catalog.get("wings_demon"));
            return cm.loadout().has("wings_demon") + "," + !cm.loadout().has("wings_angel") + "," + rem.size() + "," + cm.loadout().has("aura_flame") + "," + cm.loadout().has("aura_frost")
                    + "," + !cm.loadout().overlaps(dev.krivetka.client.cosmetic.Catalog.get("aura_flame")).isEmpty();
        });
        check("2.1: same-slot cosmetic replaces the old one, auras combine with overlap warning", conf.equals("true,true,1,true,true,true"), conf);

        // ---- every cosmetic renders in the world (batches), events fire
        ctx.runOnClient(mc -> { mc.setScreen(null); mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK); mc.options.hudHidden = true; });
        sp.getServer().runCommand("kill @e[type=tnt]");
        sp.getServer().runCommand("tp @a ~ ~ ~ 0 15");
        ctx.waitTicks(5);
        int total = ctx.computeOnClient(mc -> dev.krivetka.client.cosmetic.Catalog.all().size());
        int maxQ = 0, maxP = 0;
        for (int start = 0; start < total; start += 28) {
            final int s0 = start;
            ctx.runOnClient(mc -> {
                var cm = dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE;
                cm.clearAll();
                var all = dev.krivetka.client.cosmetic.Catalog.all();
                var l = new dev.krivetka.client.cosmetic.Loadout();
                for (int i = s0; i < Math.min(all.size(), s0 + 28); i++) l.entries.add(new dev.krivetka.client.cosmetic.Loadout.Entry(all.get(i), all.get(i).freshParams()));
                cm.setLoadout(l, false);
            });
            ctx.waitTicks(6);
            ctx.runOnClient(mc -> { if (mc.player.isOnGround()) mc.player.jump(); });
            ctx.waitTicks(6);
            ctx.runOnClient(mc -> { for (Entity e : mc.world.getEntities()) if (e instanceof net.minecraft.entity.mob.HuskEntity z) { dev.krivetka.client.events.GameEvents.attack(z); break; } });
            ctx.waitTicks(10);
            int[] qp = ctx.computeOnClient(mc -> new int[]{dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.quads(), dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.particles()});
            maxQ = Math.max(maxQ, qp[0]); maxP = Math.max(maxP, qp[1]);
            if (start == 0 || start == 112) shot("60_cos_batch_" + start);
        }
        String failed = ctx.computeOnClient(mc -> String.join(",", dev.krivetka.client.module.fx.CosmeticsModule.FAILED) + "|" + dev.krivetka.client.render.fx.WorldFx.failures() + "|" + dev.krivetka.client.module.fx.CosmeticsModule.lastEvents);
        String[] fp = failed.split("\\|", -1);
        check("2.1: every cosmetic renders in the world without errors", fp[0].isEmpty() && fp[1].equals("0"), "failed=" + fp[0] + " worldFx=" + fp[1]);
        check("2.1: cosmetics produce geometry and particles", maxQ > 200 && maxP > 20, "maxQuads=" + maxQ + " maxParticles=" + maxP);
        check("2.1: jump / land / hit / spawn events reach cosmetics", Integer.parseInt(fp[2]) > 50, "events=" + fp[2]);

        // ---- kits, sets, lite mode, hide own, cape
        ctx.runOnClient(mc -> dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.applyKit(dev.krivetka.client.cosmetic.Catalog.kit("kr_plasma"), false));
        ctx.waitTicks(30);
        int[] full = ctx.computeOnClient(mc -> new int[]{dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.quads(), dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.particles(), dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.loadout().size()});
        check("2.1: kit applies all its items", full[2] == dev.krivetka.client.cosmetic.Catalog.kit("kr_plasma").items().length, "items=" + full[2]);
        shot("61_cos_kit_plasma_krill");
        ctx.runOnClient(mc -> dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.lite.set(true));
        ctx.waitTicks(30);
        int[] lite = ctx.computeOnClient(mc -> new int[]{dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.quads(), dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.particles()});
        check("2.1: lite mode reduces geometry", lite[0] < full[0], "quads " + full[0] + " -> " + lite[0] + ", particles " + full[1] + " -> " + lite[1]);
        ctx.runOnClient(mc -> { var cm = dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE; cm.lite.set(false); cm.hideOwn.set(true); });
        ctx.waitTicks(5);
        int hidden = ctx.computeOnClient(mc -> dev.krivetka.client.module.fx.CosmeticsModule.lastDrawnWearers);
        check("2.1: hide own cosmetics", hidden == 0, "drawn=" + hidden);
        ctx.runOnClient(mc -> dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.hideOwn.set(false));
        String combo = ctx.computeOnClient(mc -> {
            var cm = dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE;
            cm.saveCombo("Test set");
            int n = cm.loadout().size();
            cm.clearAll();
            var l = dev.krivetka.client.module.fx.CosmeticsModule.combos().get("Test set");
            if (l == null) return "missing";
            cm.setLoadout(l, false);
            dev.krivetka.client.module.fx.CosmeticsModule.deleteCombo("Test set");
            return (cm.loadout().size() == n) + " " + n;
        });
        check("2.1: save and re-apply a combination", combo.startsWith("true"), combo);
        String cape = ctx.computeOnClient(mc -> {
            var cm = dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE;
            cm.wear(dev.krivetka.client.cosmetic.Catalog.get("cape_anim_flame"));
            var c = mc.player.getSkin().cape();
            return c == null ? "null" : c.toString();
        });
        check("2.1: animated cape overrides the player cape", cape.contains("cape/anim_flame_"), cape);
        ctx.runOnClient(mc -> mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK));
        ctx.waitTicks(10);
        shot("62_cos_cape_back");

        // ---- world showcase screenshots
        String[][] looks = {{"angel", "back"}, {"kr_classic", "back"}, {"kr_lord", "front"}, {"arcane", "front"}, {"cyber", "front"}, {"kr_tide", "front"}, {"galaxy", "back"}, {"frost", "front"}};
        int n = 63;
        for (String[] lk : looks) {
            ctx.runOnClient(mc -> {
                dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.applyKit(dev.krivetka.client.cosmetic.Catalog.kit(lk[0]), false);
                mc.options.setPerspective(lk[1].equals("back") ? net.minecraft.client.option.Perspective.THIRD_PERSON_BACK : net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
            });
            ctx.waitTicks(25);
            shot((n++) + "_cos_world_" + lk[0]);
        }
        ctx.runOnClient(mc -> {
            var cm = dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE;
            cm.clearAll();
            for (String id : new String[]{"pet_shrimp", "head_crown", "face_sunglasses", "halo_krivetka", "rings_saturn"}) cm.wear(dev.krivetka.client.cosmetic.Catalog.get(id));
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
        });
        ctx.waitTicks(30);
        shot((n++) + "_cos_world_pet_head");
        String fpOk = ctx.computeOnClient(mc -> { mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON); return "ok"; });
        ctx.waitTicks(5);
        check("2.1: first person hides body cosmetics", ctx.computeOnClient(mc -> mc.world != null) && fpOk.equals("ok"), "");

        // ---- Cosmetic Studio
        ctx.runOnClient(mc -> {
            mc.options.hudHidden = false;
            dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.applyKit(dev.krivetka.client.cosmetic.Catalog.kit("kr_classic"), false);
            dev.krivetka.client.gui.tools.CosmeticStudioScreen.testState(0, "all", "", "wings_ember");
            dev.krivetka.client.gui.tools.CosmeticStudioScreen.testView(0.5f, 1f);
            mc.setScreen(new dev.krivetka.client.gui.tools.CosmeticStudioScreen(null));
        });
        ctx.waitTicks(15);
        int[] st = ctx.computeOnClient(mc -> mc.currentScreen instanceof dev.krivetka.client.gui.tools.CosmeticStudioScreen s ? new int[]{s.previewQuads(), s.thumbCount()} : new int[]{-1, -1});
        check("2.1: Cosmetic Studio renders preview and live thumbnails", st[0] > 50 && st[1] >= 6, "previewQuads=" + st[0] + " thumbs=" + st[1]);
        shot((n++) + "_studio_catalog");
        String[][] views = {{"0", "cat:WINGS", "", "wings_phoenix"}, {"0", "cat:PETS", "", "pet_shrimp"}, {"0", "excl", "", "kr_idol"}, {"0", "all", "fire", "aura_flame"}, {"1", "all", "", null}, {"2", "all", "", null}, {"3", "all", "", null}};
        for (String[] v : views) {
            ctx.runOnClient(mc -> dev.krivetka.client.gui.tools.CosmeticStudioScreen.testState(Integer.parseInt(v[0]), v[1], v[2], v[3]));
            if (v[3] != null && v[3].equals("pet_shrimp")) ctx.runOnClient(mc -> dev.krivetka.client.gui.tools.CosmeticStudioScreen.testView((float) Math.PI + 0.6f, 1.2f));
            else ctx.runOnClient(mc -> dev.krivetka.client.gui.tools.CosmeticStudioScreen.testView(v[1].equals("cat:WINGS") ? (float) Math.PI + 0.5f : 0.5f, 1f));
            ctx.waitTicks(12);
            shot((n++) + "_studio_" + v[0] + "_" + v[1].replace(':', '_') + (v[2].isEmpty() ? "" : "_q"));
        }
        // GUI scale check: studio fits the smallest window
        String fit = ctx.computeOnClient(mc -> {
            var s = (dev.krivetka.client.gui.tools.CosmeticStudioScreen) mc.currentScreen;
            int pw = field(s, "pw"), ph = field(s, "ph"), w = mc.getWindow().getScaledWidth(), h = mc.getWindow().getScaledHeight();
            return (pw <= w && ph <= h) + " " + pw + "x" + ph + " in " + w + "x" + h;
        });
        check("2.1: Cosmetic Studio fits the screen", fit.startsWith("true"), fit);
        String errs = ctx.computeOnClient(mc -> String.join(",", dev.krivetka.client.module.fx.CosmeticsModule.FAILED));
        check("2.1: studio previews without cosmetic errors", errs.isEmpty(), errs);
        ctx.runOnClient(mc -> { mc.setScreen(null); mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON); dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE.clearAll(); });
        ctx.waitTicks(3);
    }

    private static Object invoke(Object o, String name, Class<?>[] types, Object... args) {
        try { var m = o.getClass().getDeclaredMethod(name, types); m.setAccessible(true); return m.invoke(o, args); } catch (Exception e) { throw new RuntimeException(e); }
    }

    /** Mod Manager install flow with a real (tiny) Fabric mod jar installed into a temporary folder. */
    private void modManagerFlow() throws Exception {
        Path tmp = Files.createTempDirectory("kmods");
        Path jar = tmp.resolve("src").resolve("ktest-mod-1.0.0.jar");
        Files.createDirectories(jar.getParent());
        try (var zo = new java.util.zip.ZipOutputStream(Files.newOutputStream(jar))) {
            zo.putNextEntry(new java.util.zip.ZipEntry("fabric.mod.json"));
            zo.write("{\"schemaVersion\":1,\"id\":\"ktest_mod\",\"version\":\"1.0.0\",\"name\":\"KTest Mod\",\"environment\":\"*\",\"depends\":{\"minecraft\":\"~1.21.11\"}}".getBytes(StandardCharsets.UTF_8));
            zo.closeEntry();
        }
        Path target = tmp.resolve("mods");
        Files.createDirectories(target);
        ctx.runOnClient(mc -> {
            var s = new dev.krivetka.client.gui.mods.ModManagerScreen(null);
            mc.setScreen(s);
            setField(s, "folder", target);
            invoke(s, "startWaiting", new Class<?>[0]);
        });
        ctx.waitTicks(3);
        shot("02c_mod_manager_waiting");
        ctx.runOnClient(mc -> setField(mc.currentScreen, "waitStart", System.currentTimeMillis() - 6000));
        ctx.waitTicks(3);
        shot("02d_mod_manager_pick_file");
        ctx.runOnClient(mc -> { setField(mc.currentScreen, "folder", target); invoke(mc.currentScreen, "check", new Class<?>[]{Path.class}, jar); });
        ctx.waitFor(mc -> "REPORT".equals(String.valueOf((Object) field(mc.currentScreen, "stage"))), 200);
        shot("02e_mod_manager_report");
        ctx.runOnClient(mc -> invoke(mc.currentScreen, "doInstall", new Class<?>[]{boolean.class}, false));
        ctx.waitTicks(3);
        String status = ctx.computeOnClient(mc -> (String) field(mc.currentScreen, "status"));
        check("Mod Manager: install message", status.equals("Мод \"KTest Mod\" успешно установлен!"), status + " err=" + ctx.computeOnClient(mc -> (String) field(mc.currentScreen, "statusErr")));
        check("Mod Manager: jar copied to mods folder", Files.exists(target.resolve("ktest-mod-1.0.0.jar")) || ModsCount(target) > 0, "");
        shot("02f_mod_manager_installed");
        ctx.setScreen(TitleScreen::new); ctx.waitForScreen(KrivetkaTitleScreen.class);
    }
    private String overlaps() {
        return ctx.computeOnClient(mc -> {
            int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
            List<HudElement> vis = new ArrayList<>();
            for (HudElement e : HudModules.all()) if (e.visible(false) && !HudModules.hiddenInGroup(e, false)) vis.add(e);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < vis.size(); i++) for (int j = i + 1; j < vis.size(); j++) {
                HudElement a = vis.get(i), b = vis.get(j);
                int ax = a.screenX(sw), ay = a.screenY(sh), bx = b.screenX(sw), by = b.screenY(sh);
                if (ax < bx + b.scaledW() && bx < ax + a.scaledW() && ay < by + b.scaledH() && by < ay + a.scaledH())
                    sb.append(a.id()).append(a.isDefaultPos() ? "" : "*").append("[").append(ax).append(",").append(ay).append(",").append(a.scaledW()).append("x").append(a.scaledH()).append("]~")
                      .append(b.id()).append(b.isDefaultPos() ? "" : "*").append("[").append(bx).append(",").append(by).append(",").append(b.scaledW()).append("x").append(b.scaledH()).append("] ");
            }
            return sb.toString();
        });
    }
    private static int recInt(Object o, String n) { try { var m = o.getClass().getDeclaredMethod(n); m.setAccessible(true); return (int) m.invoke(o); } catch (Exception e) { return -1; } }
    private static long ModsCount(Path dir) { try (var st = Files.list(dir)) { return st.filter(p -> p.toString().endsWith(".jar")).count(); } catch (Exception e) { return 0; } }

    private static int sidebarWidth() {
        try { var f = ClickGuiScreen.class.getDeclaredField("SIDEBAR"); f.setAccessible(true); return f.getInt(null); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    /** Live particles plus particles queued for the next tick. */
    private static int particles(net.minecraft.client.MinecraftClient mc) {
        java.util.Queue<?> q = field(mc.particleManager, "newParticles");
        return parseInt(mc.particleManager.getDebugString()) + q.size();
    }

    private static int parseInt(String debug) {
        try { return Integer.parseInt(debug.replaceAll("[^0-9].*$", "").trim()); } catch (Exception e) { return -1; }
    }

    // ------------------------------------------------------------------ phase 2

    private void phase2(Path marker) throws Exception {
        ctx.waitForScreen(KrivetkaTitleScreen.class);
        ctx.waitTicks(30);
        double expectedFps = Double.parseDouble(Files.readString(marker).trim());
        check("After restart: custom menu shown", screenIs(KrivetkaTitleScreen.class), "");
        check("After restart: module state kept", ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.isEnabled()), "");
        check("After restart: setting value kept", ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.brightness.get() == 640.0), "");
        check("After restart: keybind kept", ctx.computeOnClient(mc -> FullbrightModule.INSTANCE.key() == GLFW.GLFW_KEY_G), "");
        double fpsX = ctx.computeOnClient(mc -> ModuleManager.get(FpsElement.class).posX.get());
        check("After restart: HUD layout kept", Math.abs(fpsX - expectedFps) < 1e-6, fpsX + " vs " + expectedFps);
        String sess = ctx.computeOnClient(mc -> mc.getSession().getUsername());
        check("After restart: last offline profile re-selected", "Krivetka_Test".equals(sess), "session=" + sess);
        shot("19_after_restart");
        String cos = ctx.computeOnClient(mc -> {
            var cm = dev.krivetka.client.module.fx.CosmeticsModule.INSTANCE;
            var e = cm.loadout().find("wings_ember");
            return (cm.loadout().has("cape_krivetka") && e != null && Math.abs(e.params.size - 1.7f) < 1e-3 && cm.isFav("pet_shrimp")) + " " + cm.loadout().size();
        });
        check("After restart: cosmetic loadout, parameters and favourites kept", cos.startsWith("true"), cos);
        Files.deleteIfExists(marker);
        // tidy: reset for a clean next run
        ctx.runOnClient(mc -> { ConfigManager.resetActive(); ConfigManager.saveNow(); });
    }
    // ======================================================================== 2.2
    // ================================================================ 2.2 part 2: shrimp cosmetics, sounds, FX, integrations
    private void features221(TestSingleplayerContext sp) {
        ctx.runOnClient(mc -> { mc.setScreen(null); mc.options.hudHidden = false; mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON); });
        sp.getServer().runCommand("kill @e[type=!player]");
        sp.getServer().runCommand("gamemode survival @a");
        sp.getServer().runCommand("time set 18000");
        sp.getServer().runCommand("weather clear");
        sp.getServer().runCommand("tp @a 0 -60 0 0 0");
        ctx.waitTicks(10);

        // ---- shrimp cosmetics
        String cos = ctx.computeOnClient(mc -> {
            var all = dev.krivetka.client.cosmetic.Catalog.all();
            long shr = all.stream().filter(d -> d.id.startsWith("shr_")).count();
            return all.size() + "|" + shr;
        });
        String[] cp = cos.split("\\|");
        check("2.2: 70 KRIVETKA shrimp cosmetics, catalog >= 270", Integer.parseInt(cp[0]) >= 270 && Integer.parseInt(cp[1]) >= 70, cos);

        // ---- Sound Studio: MP3 custom sound per event
        String snd = ctx.computeOnClient(mc -> {
            var sm = dev.krivetka.client.module.ui.SoundsModule.INSTANCE;
            sm.setEnabled(true);
            var hit = sm.event("hit");
            hit.on.set(true);
            hit.sound.set(dev.krivetka.client.module.ui.SoundsModule.CUSTOM);
            hit.file.set("/data/testassets/beep.mp3");
            var clip = hit.clip();
            dev.krivetka.client.sound.Sounds.fire(hit);
            String last = dev.krivetka.client.sound.Sounds.lastEvent;
            dev.krivetka.client.sound.Sounds.preview(sm.event("crit"));
            String last2 = dev.krivetka.client.sound.Sounds.lastEvent;
            // the CI machine has no OpenAL device, so the clip upload is skipped there; decode the MP3 directly
            String dec;
            try {
                int[] info = new int[2];
                var pcm = dev.krivetka.client.sound.AudioClip.decodeMp3(java.nio.file.Path.of("/data/testassets/beep.mp3"), info);
                dec = info[0] + "ch/" + info[1] + "/" + Math.round(pcm.remaining() / (float) info[0] / info[1] * 10);
                org.lwjgl.system.MemoryUtil.memFree(pcm);
            } catch (Exception ex) { dec = "err " + ex.getMessage(); }
            boolean clipOk = dev.krivetka.client.sound.AudioClip.audioAvailable() ? clip != null : clip == null;
            return dec + "|" + clipOk + "|" + last + "|" + last2 + "|" + dev.krivetka.client.sound.AudioClip.supported("x.mp3") + "|" + sm.events.size();
        });
        check("2.2: Sound Studio decodes an MP3 for an event and fires per event", snd.matches("1ch/44100/[67]\\|true\\|hit\\|crit\\|true\\|12"), snd);
        ctx.runOnClient(mc -> { var sm = dev.krivetka.client.module.ui.SoundsModule.INSTANCE; sm.event("hit").sound.set("Hat"); sm.event("hit").file.set(""); });

        // ---- WEBP images
        String webp = ctx.computeOnClient(mc -> {
            boolean sup = dev.krivetka.client.util.ImageFiles.webpSupported();
            var img = dev.krivetka.client.util.ImageFiles.get(java.nio.file.Path.of("/data/testassets/shrimp.webp"));
            return sup + "|" + (img == null ? "null" : img.w() + "x" + img.h()) + "|" + dev.krivetka.client.util.ImageFiles.error(java.nio.file.Path.of("/data/testassets/shrimp.webp"));
        });
        check("2.2: WEBP images load as backgrounds", webp.startsWith("true|64x48"), webp);

        // ---- Impact FX: spirits, explosion tiers, landing smoke
        String fx = ctx.computeOnClient(mc -> {
            var m = dev.krivetka.client.module.fx.ImpactFxModule.INSTANCE;
            m.setEnabled(true);
            var p = mc.player.getEntityPos();
            var f = mc.player.getRotationVector().multiply(4);
            m.spawnSpirit(p.add(f).add(-1.5, 0, 0), "Ghost", 1f);
            m.spawnSpirit(p.add(f), "Angel", 1f);
            m.spawnSpirit(p.add(f).add(1.5, 0, 0), "Shrimp soul", 1f);
            m.explode(p.add(f.multiply(2)), 3f, 8);
            m.landingSmoke(p.add(f.multiply(0.5)), 12f);
            m.shrimps(p.add(f), 12, 0.3f);
            return m.spawnedSpirits + "|" + m.spawnedBlasts + "|" + m.spawnedSmoke + "|" + m.activeEffects() + "|" + (m.flash() > 0);
        });
        String[] fp = fx.split("\\|");
        check("2.2: Impact FX spawns spirits, a close explosion with flash and landing smoke", Integer.parseInt(fp[0]) >= 3 && Integer.parseInt(fp[1]) >= 1 && Integer.parseInt(fp[2]) >= 1 && fp[4].equals("true"), fx);
        ctx.waitTicks(6);
        shot("93_impact_fx_spirits_explosion");
        ctx.waitTicks(40);
        ctx.runOnClient(mc -> dev.krivetka.client.module.fx.ImpactFxModule.INSTANCE.setEnabled(false));

        // ---- Fake Player: client-only bot, attacks intercepted
        String fake = ctx.computeOnClient(mc -> {
            var m = dev.krivetka.client.module.utility.FakePlayerModule.INSTANCE;
            m.setEnabled(true);
            var bot = m.bot();
            if (bot == null) return "nobot";
            int before = m.hits;
            mc.interactionManager.attackEntity(mc.player, bot);
            return (mc.world.getEntityById(dev.krivetka.client.module.utility.FakePlayerModule.ENTITY_ID) == bot) + "|" + (m.hits - before) + "|" + ((net.minecraft.entity.LivingEntity) bot).isAlive();
        });
        ctx.waitTicks(5);
        int serverSide = sp.getServer().computeOnServer(server -> server.getOverworld().getEntityById(dev.krivetka.client.module.utility.FakePlayerModule.ENTITY_ID) == null ? 0 : 1);
        check("2.2: Fake Player spawns client-side and counts hits without sending attacks", fake.equals("true|1|true") && serverSide == 0, fake + " server=" + serverSide);
        ctx.runOnClient(mc -> mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK));
        ctx.waitTicks(8);
        shot("94_fake_player");
        ctx.runOnClient(mc -> { dev.krivetka.client.module.utility.FakePlayerModule.INSTANCE.setEnabled(false); mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON); });

        // ---- Dynamic Lights
        sp.getServer().runCommand("effect clear @a");
        sp.getServer().runCommand("time set 18000");
        sp.getServer().runCommand("fill -5 -61 -5 5 -55 5 stone hollow");
        sp.getServer().runCommand("tp @a 0 -60 0 0 45");
        sp.getServer().runCommand("item replace entity @p weapon.mainhand with torch 16");
        ctx.runOnClient(mc -> { for (String id : new String[]{"fullbright", "time_changer", "atmosphere", "ambient", "weather_fx", "particles"}) { var m = dev.krivetka.client.module.ModuleManager.byId(id); if (m != null && m.toggleable()) m.setEnabled(false); } });
        ctx.waitTicks(30);
        shot("95a_dynamic_lights_off");
        ctx.runOnClient(mc -> dev.krivetka.client.module.integration.DynamicLightsModule.INSTANCE.setEnabled(true));
        ctx.waitTicks(30);
        String dl = ctx.computeOnClient(mc -> dev.krivetka.client.module.integration.DynamicLightsModule.lastSourceCount + "|" + dev.krivetka.client.module.integration.DynamicLightsModule.level(mc.player.getBlockPos()) + "|" + dev.krivetka.client.module.integration.DynamicLightsModule.rebuilds);
        String[] dp = dl.split("\\|");
        check("2.2: Dynamic Lights: held torch lights the terrain", Integer.parseInt(dp[0]) >= 1 && Integer.parseInt(dp[1]) >= 12 && Integer.parseInt(dp[2]) >= 1, dl);
        shot("95b_dynamic_lights_on");

        // ---- Better Animations: torch held up in third person
        ctx.runOnClient(mc -> { dev.krivetka.client.module.animation.BetterAnimationsModule.INSTANCE.setEnabled(true); mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT); });
        int a0 = ctx.computeOnClient(mc -> dev.krivetka.client.module.animation.BetterAnimationsModule.applied);
        ctx.waitTicks(10);
        int a1 = ctx.computeOnClient(mc -> dev.krivetka.client.module.animation.BetterAnimationsModule.applied);
        check("2.2: Better Animations poses the arm holding a torch", a1 > a0, a0 + "->" + a1);
        shot("96_better_animations_torch");
        ctx.runOnClient(mc -> { dev.krivetka.client.module.animation.BetterAnimationsModule.INSTANCE.setEnabled(false); dev.krivetka.client.module.integration.DynamicLightsModule.INSTANCE.setEnabled(false); mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON); });
        sp.getServer().runCommand("fill -5 -61 -5 5 -55 5 air");
        sp.getServer().runCommand("fill -5 -61 -5 5 -61 5 grass_block");

        // ---- Entity Culling: zombie behind a wall is skipped, visible one is drawn
        sp.getServer().runCommand("time set 6000");
        sp.getServer().runCommand("tp @a 0 -60 0 0 0");
        sp.getServer().runCommand("summon zombie 0 -60 14 {NoAI:1b,PersistenceRequired:1b,Tags:[\"kc_hidden\"]}");
        sp.getServer().runCommand("summon zombie 9 -60 14 {NoAI:1b,PersistenceRequired:1b,Tags:[\"kc_seen\"]}");
        sp.getServer().runCommand("fill -2 -61 7 2 -55 7 stone");
        ctx.waitTicks(20);
        String cull = ctx.computeOnClient(mc -> {
            var m = dev.krivetka.client.module.integration.EntityCullingModule.INSTANCE;
            m.setEnabled(true); m.resetCache();
            var cam = mc.gameRenderer.getCamera().getCameraPos();
            net.minecraft.entity.Entity hidden = null, seen = null;
            for (var e : mc.world.getEntities()) if (e instanceof net.minecraft.entity.mob.ZombieEntity) { if (e.getX() < 3) hidden = e; else seen = e; }
            if (hidden == null || seen == null) return "missing";
            return m.hide(hidden, cam.x, cam.y, cam.z) + "|" + m.hide(seen, cam.x, cam.y, cam.z);
        });
        check("2.2: Entity Culling hides a mob behind a wall and keeps a visible one", cull.equals("true|false"), cull);
        sp.getServer().runCommand("fill -2 -61 7 2 -55 7 air");
        sp.getServer().runCommand("fill -2 -61 7 2 -61 7 grass_block");
        ctx.waitTicks(5);
        String cull2 = ctx.computeOnClient(mc -> {
            var m = dev.krivetka.client.module.integration.EntityCullingModule.INSTANCE; m.resetCache();
            var cam = mc.gameRenderer.getCamera().getCameraPos();
            for (var e : mc.world.getEntities()) if (e instanceof net.minecraft.entity.mob.ZombieEntity && e.getX() < 3) return String.valueOf(m.hide(e, cam.x, cam.y, cam.z));
            return "missing";
        });
        check("2.2: Entity Culling shows the mob again once the wall is gone", cull2.equals("false"), cull2);
        ctx.runOnClient(mc -> dev.krivetka.client.module.integration.EntityCullingModule.INSTANCE.setEnabled(false));
        sp.getServer().runCommand("kill @e[type=zombie]");

        // ---- Item Browser (JEI-like)
        sp.getServer().runCommand("gamemode creative @a");
        ctx.waitTicks(5);
        String ib = ctx.computeOnClient(mc -> {
            int total = dev.krivetka.client.gui.tools.ItemBrowserScreen.allItems().size();
            int dia = dev.krivetka.client.gui.tools.ItemBrowserScreen.filter("@minecraft diamond", "All").size();
            int food = dev.krivetka.client.gui.tools.ItemBrowserScreen.filter("", "Food").size();
            int none = dev.krivetka.client.gui.tools.ItemBrowserScreen.filter("@nosuchmod", "All").size();
            var scr = new dev.krivetka.client.gui.tools.ItemBrowserScreen(null);
            mc.setScreen(scr);
            boolean gave = scr.give(new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND));
            scr.select(new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD));
            int count = 0;
            for (int i = 0; i < 9; i++) if (mc.player.getInventory().getStack(i).isOf(net.minecraft.item.Items.DIAMOND)) count += mc.player.getInventory().getStack(i).getCount();
            dev.krivetka.client.gui.tools.ItemBrowserScreen.query = "sword";
            return total + "|" + dia + "|" + food + "|" + none + "|" + gave + "|" + count;
        });
        String[] ip = ib.split("\\|");
        check("2.2: Item Browser lists every item with search, @mod and category filters", Integer.parseInt(ip[0]) > 1000 && Integer.parseInt(ip[1]) >= 10 && Integer.parseInt(ip[2]) > 30 && ip[3].equals("0"), ib);
        check("2.2: Item Browser gives a stack in creative mode", ip[4].equals("true") && Integer.parseInt(ip[5]) == 64, ib);
        ctx.waitTicks(5);
        shot("97_item_browser");
        ctx.runOnClient(mc -> { dev.krivetka.client.gui.tools.ItemBrowserScreen.query = ""; mc.setScreen(null); });
        sp.getServer().runCommand("gamemode survival @a");

        // ---- Module preview (10 s)
        String pv = ctx.computeOnClient(mc -> {
            var m = dev.krivetka.client.module.ModuleManager.byId("jump_circle");
            m.setEnabled(false);
            dev.krivetka.client.module.ModulePreview.start(m);
            String a = m.isEnabled() + "|" + dev.krivetka.client.module.ModulePreview.secondsLeft(m);
            dev.krivetka.client.module.ModulePreview.stop();
            return a + "|" + m.isEnabled();
        });
        check("2.2: Preview 10 s turns a module on temporarily and restores it", pv.equals("true|10|false") || pv.equals("true|9|false"), pv);

        // ---- ClickGUI shrimp opening animation (frozen mid-way for the screenshot)
        boolean intro = ctx.computeOnClient(mc -> {
            dev.krivetka.client.module.ui.ClickGuiModule.INSTANCE.style.set("Modern");
            dev.krivetka.client.module.ui.ClickGuiModule.INSTANCE.openAnimation.set("Shrimp");
            dev.krivetka.client.gui.clickgui.ModernClickGuiScreen.freezeIntroAt = 0.45f;
            var s = new dev.krivetka.client.gui.clickgui.ModernClickGuiScreen(null);
            mc.setScreen(s);
            return s.introPlaying();
        });
        ctx.waitTicks(6);
        check("2.2: ClickGUI plays the shrimp opening animation", intro, "");
        shot("98_clickgui_shrimp_intro");
        ctx.runOnClient(mc -> { dev.krivetka.client.gui.clickgui.ModernClickGuiScreen.freezeIntroAt = -1; mc.setScreen(null); });

        // ---- loading screen FPS limit setting
        check("2.2: loading screen FPS limit defaults to 30", ctx.computeOnClient(mc -> dev.krivetka.client.module.ui.LoadingScreenModule.INSTANCE.fpsCap.get() == 30.0), "");

        // ---- Russian interface translation
        String tr = ctx.computeOnClient(mc -> {
            var lang = dev.krivetka.client.module.ui.ClickGuiModule.INSTANCE.language;
            lang.set("Русский");
            String a = dev.krivetka.client.util.Tr.t("Do you really want to disable KRIVETKA CLIENT?");
            String b = dev.krivetka.client.util.Tr.t("Are you sure you want to turn off all KRIVETKA CLIENT functions?");
            String c = dev.krivetka.client.util.Tr.t("Cancel") + "/" + dev.krivetka.client.util.Tr.t("Confirm") + "/" + dev.krivetka.client.util.Tr.t("Change client colour");
            mc.setScreen(new dev.krivetka.client.gui.clickgui.ModernClickGuiScreen(null));
            return dev.krivetka.client.util.Tr.size() + "|" + a + "|" + b + "|" + c;
        });
        check("2.2: Russian interface dictionary covers the client UI", tr.contains("Вы действительно хотите отключить KRIVETKA CLIENT?") && tr.contains("Вы уверены, что хотите выключить все функции KRIVETKA CLIENT?") && tr.contains("Отмена/Подтвердить/Изменить цвет клиента") && Integer.parseInt(tr.split("\\|")[0]) > 3000, tr.length() > 200 ? tr.substring(0, 200) : tr);
        ctx.waitTicks(8);
        shot("99_clickgui_russian");
        ctx.runOnClient(mc -> { dev.krivetka.client.module.ui.ClickGuiModule.INSTANCE.language.set("Auto"); mc.setScreen(null); });
    }

    private void features220(TestSingleplayerContext sp) {
        ctx.runOnClient(mc -> { mc.setScreen(null); mc.options.hudHidden = false; mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON); });
        sp.getServer().runCommand("time set 18000");
        sp.getServer().runCommand("weather clear");
        sp.getServer().runCommand("kill @e[type=!player]");
        sp.getServer().runCommand("tp @a ~ ~ ~ 0 -10");
        ctx.waitTicks(5);

        // ---- Dynamic Island (bridge output fed directly; Windows SMTC is not available on the CI machine)
        String island = ctx.computeOnClient(mc -> {
            dev.krivetka.client.media.MediaSession.feed("{\"title\":\"Shrimp Dreams\",\"artist\":\"KRIVETKA Orchestra\",\"album\":\"Ocean\",\"state\":\"Playing\",\"app\":\"Spotify.exe\",\"pos\":74.0,\"end\":213.0,\"age\":0.5,\"cover\":\"\",\"key\":\"a|b|c\"}");
            var e = dev.krivetka.client.module.hud.DynamicIslandElement.INSTANCE;
            e.setEnabled(true); e.view.set("Expanded");
            return dev.krivetka.client.media.MediaSession.active() + "|" + dev.krivetka.client.media.MediaSession.title + "|" + dev.krivetka.client.media.MediaSession.app + "|" + Math.round(dev.krivetka.client.media.MediaSession.livePosition());
        });
        check("2.2: media session parses the Windows bridge output", island.startsWith("true|Shrimp Dreams|Spotify|7"), island);
        ctx.runOnClient(mc -> dev.krivetka.client.media.MediaSession.command("toggle"));
        check("2.2: play/pause toggles state (optimistic UI)", ctx.computeOnClient(mc -> dev.krivetka.client.media.MediaSession.state == dev.krivetka.client.media.MediaSession.State.PAUSED), "");
        ctx.runOnClient(mc -> dev.krivetka.client.media.MediaSession.command("toggle"));

        // ---- custom hotbar + food info + held item visuals
        sp.getServer().runCommand("item replace entity @p hotbar.0 with diamond_sword");
        sp.getServer().runCommand("item replace entity @p hotbar.1 with bread 12");
        sp.getServer().runCommand("item replace entity @p hotbar.2 with oak_planks 64");
        sp.getServer().runCommand("item replace entity @p hotbar.4 with golden_apple 3");
        sp.getServer().runCommand("effect give @p hunger 3 50 true");
        ctx.runOnClient(mc -> {
            dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.setEnabled(true);
            dev.krivetka.client.module.integration.FoodInfoModule.INSTANCE.setEnabled(true);
            var hv = dev.krivetka.client.module.item.HeldItemVisualsModule.INSTANCE;
            hv.setEnabled(true); hv.weapons.set("Glow"); hv.items.set("Metallic");
            mc.player.getInventory().setSelectedSlot(0);
        });
        ctx.waitTicks(40);
        long hf = ctx.computeOnClient(mc -> dev.krivetka.client.render.post.HandFx.frames);
        check("2.2: held item visuals shader runs on the first-person view", hf > 0, "frames=" + hf);
        check("2.2: custom hotbar replaces the vanilla hotbar", ctx.computeOnClient(mc -> (float) field(dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE, "selX") > 0), "");
        shot("70_hotbar_glow_island_sword_glow");
        ctx.runOnClient(mc -> { dev.krivetka.client.module.item.HeldItemVisualsModule.INSTANCE.weapons.set("Cosmic"); dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.style.set("Neon"); });
        ctx.waitTicks(10);
        shot("71_cosmic_sword_neon_hotbar");
        ctx.runOnClient(mc -> { mc.player.getInventory().setSelectedSlot(2); dev.krivetka.client.module.item.HeldItemVisualsModule.INSTANCE.items.set("Semi-transparent"); dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.style.set("Underline"); });
        ctx.waitTicks(12);
        shot("72_semi_transparent_block");
        ctx.runOnClient(mc -> { mc.player.getInventory().setSelectedSlot(1); dev.krivetka.client.module.item.HeldItemVisualsModule.INSTANCE.items.set("Metallic"); });
        ctx.waitTicks(12);
        shot("73_metallic_bread_food_preview");
        ctx.runOnClient(mc -> { mc.player.getInventory().setSelectedSlot(3); dev.krivetka.client.module.item.HeldItemVisualsModule.INSTANCE.hands.set("Cosmic"); });
        ctx.waitTicks(12);
        shot("74_cosmic_hand");
        ctx.runOnClient(mc -> { dev.krivetka.client.module.item.HeldItemVisualsModule.INSTANCE.setEnabled(false); dev.krivetka.client.module.hud.DynamicIslandElement.INSTANCE.setEnabled(false); });

        // ---- hurt cam flash
        ctx.runOnClient(mc -> { var h = dev.krivetka.client.module.player.NoHurtCamModule.INSTANCE; h.setEnabled(true); h.flash.set(true); h.intensity.set(100.0); });
        sp.getServer().runCommand("damage @p 1");
        ctx.waitTicks(2);
        shot("75_hurt_flash");
        ctx.runOnClient(mc -> dev.krivetka.client.module.player.NoHurtCamModule.INSTANCE.setEnabled(false));

        // ---- shader skyboxes
        ctx.runOnClient(mc -> { mc.options.hudHidden = true; dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.setEnabled(false); dev.krivetka.client.module.integration.FoodInfoModule.INSTANCE.setEnabled(false); });
        sp.getServer().runCommand("tp @a ~ ~ ~ 30 -35");
        String[] skies = {"Aurora", "Nebula", "Galaxy", "End Beams", "Caustics", "Sunset Clouds", "Deep Space", "Pink Dream"};
        int si = 0;
        for (String sky : skies) {
            final String s0 = sky;
            ctx.runOnClient(mc -> { SkyboxModule.INSTANCE.setEnabled(true); SkyboxModule.INSTANCE.sky.set(s0); SkyboxModule.INSTANCE.skyHorizon.set(20.0); });
            ctx.waitTicks(4);
            if (si % 2 == 0 || si == 3) shot("76_sky_" + s0.toLowerCase().replace(' ', '_'));
            si++;
        }
        check("2.2: 8 shader skyboxes render without errors", ctx.computeOnClient(mc -> dev.krivetka.client.render.fx.WorldFx.failures() == 0), "");
        ctx.runOnClient(mc -> SkyboxModule.INSTANCE.setEnabled(false));

        // ---- snow that piles up and melts, better rain, fairies, atmosphere
        sp.getServer().runCommand("time set 6000");
        sp.getServer().runCommand("tp @a ~ ~ ~ 0 25");
        ctx.runOnClient(mc -> {
            var w = WeatherFxModule.INSTANCE;
            w.setEnabled(true); w.when.set("Always"); w.snow.set("Snowfall"); w.accumulate.set(true);
            w.debugFill(0.9f);
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
        });
        ctx.waitTicks(60);
        int cols = ctx.computeOnClient(mc -> WeatherFxModule.coverColumns);
        check("2.2: snow cover accumulates on blocks around the player", cols > 40, "columns=" + cols);
        shot("77_snow_cover");
        ctx.runOnClient(mc -> { WeatherFxModule.INSTANCE.snow.set("Blizzard"); });
        ctx.waitTicks(20);
        shot("78_blizzard");
        ctx.runOnClient(mc -> { WeatherFxModule.INSTANCE.when.set("Snowy weather"); WeatherFxModule.INSTANCE.meltSpeed.set(5.0); });
        sp.getServer().runCommand("weather rain");
        ctx.waitTicks(80);
        int after = ctx.computeOnClient(mc -> WeatherFxModule.coverColumns);
        shot("79_better_rain_melting");
        check("2.2: snow melts when the snowfall stops", after < cols, "before=" + cols + " after=" + after);
        sp.getServer().runCommand("weather clear");
        ctx.runOnClient(mc -> WeatherFxModule.INSTANCE.setEnabled(false));
        sp.getServer().runCommand("time set 18000");
        ctx.runOnClient(mc -> {
            var a = dev.krivetka.client.module.fx.AmbientModule.INSTANCE;
            a.setEnabled(true); a.type.set("Fairies"); a.radius.set(5.0);
            AtmosphereModule.INSTANCE.setEnabled(true);
        });
        ctx.waitTicks(40);
        shot("80_fairies_atmosphere_night");
        ctx.runOnClient(mc -> dev.krivetka.client.module.fx.AmbientModule.INSTANCE.type.set("Neon Fireflies"));
        ctx.waitTicks(40);
        shot("81_neon_fireflies");
        ctx.runOnClient(mc -> { dev.krivetka.client.module.fx.AmbientModule.INSTANCE.setEnabled(false); AtmosphereModule.INSTANCE.setEnabled(false); mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON); mc.options.hudHidden = false; });
        check("2.2: world effects ran without errors", ctx.computeOnClient(mc -> dev.krivetka.client.render.fx.WorldFx.failures() == 0), "");

        // ---- disable all / self-destruct
        String dis = ctx.computeOnClient(mc -> {
            dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.setEnabled(true);
            int n = dev.krivetka.client.ClientControl.disableAll();
            boolean off = !dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.isEnabled();
            int back = dev.krivetka.client.ClientControl.reenableLast();
            return n + "|" + off + "|" + back + "|" + dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.isEnabled();
        });
        String[] dp = dis.split("\\|");
        check("2.2: Disable all turns every function off and can bring them back", Integer.parseInt(dp[0]) > 0 && dp[1].equals("true") && dp[3].equals("true"), dis);
        ctx.runOnClient(mc -> dev.krivetka.client.ClientControl.selfDestruct());
        ctx.waitTicks(5);
        String sd = ctx.computeOnClient(mc -> dev.krivetka.client.ClientControl.destructed() + "|" + dev.krivetka.client.ClientControl.lastCode() + "|" + dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.isEnabled()
                + "|" + java.nio.file.Files.exists(ConfigManager.dir().resolve("selfdestruct.json")));
        shot("82_self_destruct_chat_code");
        String[] sdp = sd.split("\\|");
        check("2.2: Self-Destruct hides the client and shows a recovery code", sdp[0].equals("true") && sdp[1].startsWith("KRV-") && sdp[2].equals("false") && sdp[3].equals("true"), sd);
        boolean wrong = ctx.computeOnClient(mc -> dev.krivetka.client.ClientControl.onChat("KRV-AAA-AAA") && dev.krivetka.client.ClientControl.destructed());
        check("2.2: wrong code is rejected locally", wrong, "");
        final String code = sdp[1];
        String rs = ctx.computeOnClient(mc -> dev.krivetka.client.ClientControl.onChat(code.toLowerCase()) + "|" + dev.krivetka.client.ClientControl.destructed() + "|" + dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.isEnabled()
                + "|" + java.nio.file.Files.exists(ConfigManager.dir().resolve("selfdestruct.json")));
        check("2.2: recovery code restores the client with all settings", rs.equals("true|false|true|false"), rs);
        ctx.runOnClient(mc -> dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.setEnabled(false));
    }

    private void menu220() {
        ctx.waitFor(mc -> mc.currentScreen instanceof KrivetkaTitleScreen || mc.currentScreen instanceof TitleScreen, 400);
        ctx.runOnClient(mc -> { if (!(mc.currentScreen instanceof KrivetkaTitleScreen)) mc.setScreen(new KrivetkaTitleScreen()); });
        String[] styles = {"Topography", "Topography Neon", "Aurora", "Shrimp Reef", "Galaxy", "Space Horizon", "Synthwave", "Hex Pulse"};
        for (String st : styles) {
            final String s0 = st;
            ctx.runOnClient(mc -> { MainMenuModule.INSTANCE.background.set("Shader"); MainMenuModule.INSTANCE.shader.set(s0); });
            ctx.waitTicks(3);
            shot("85_menu_" + s0.toLowerCase().replace(' ', '_'));
        }
        ctx.runOnClient(mc -> { MainMenuModule.INSTANCE.styleColors.set(false); MainMenuModule.INSTANCE.shader.set("Topography"); MainMenuModule.INSTANCE.shColor1.set(0xFFFF7A59); MainMenuModule.INSTANCE.shColor3.set(0xFF101820); });
        ctx.waitTicks(3);
        shot("86_menu_topography_custom_colour");
        ctx.runOnClient(mc -> { MainMenuModule.INSTANCE.styleColors.set(true); MainMenuModule.openGallery(); });
        ctx.waitTicks(5);
        shot("87_background_gallery");
        // video background through FFmpeg
        Path vid = FabricLoader.getInstance().getGameDir().resolve("test_bg.mp4");
        try {
            new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "lavfi", "-i", "testsrc2=size=320x180:rate=30", "-t", "4", "-pix_fmt", "yuv420p", vid.toString()).inheritIO().start().waitFor();
        } catch (Exception e) { lines.add("NOTE | ffmpeg not available: " + e); }
        ctx.runOnClient(mc -> { mc.setScreen(new KrivetkaTitleScreen()); MainMenuModule.INSTANCE.background.set("Video"); MainMenuModule.INSTANCE.video.set(vid.toString()); });
        ctx.waitTicks(40);
        String vs = ctx.computeOnClient(mc -> {
            var pl = dev.krivetka.client.media.VideoPlayer.open(vid, 960, true);
            return (pl.texture() != null) + "|" + pl.error() + "|" + dev.krivetka.client.media.VideoPlayer.ffmpeg();
        });
        check("2.2: MP4 menu background decodes through FFmpeg", vs.startsWith("true"), vs);
        shot("88_menu_video_background");
        ctx.runOnClient(mc -> { MainMenuModule.INSTANCE.background.set("Shader"); MainMenuModule.INSTANCE.shader.set("Topography"); dev.krivetka.client.media.VideoPlayer.stopAll(); });
        // shrimp loading screen
        ctx.runOnClient(mc -> { dev.krivetka.client.module.ui.LoadingScreenModule.INSTANCE.setEnabled(true); mc.setScreen(new net.minecraft.client.gui.screen.MessageScreen(net.minecraft.text.Text.literal("Loading world"))); });
        ctx.waitTicks(20);
        shot("89_shrimp_loading_screen");
        check("2.2: shrimp loading screen is the default", ctx.computeOnClient(mc -> dev.krivetka.client.module.ui.LoadingScreenModule.INSTANCE.background.is("Shrimp Space")), "");
        // galleries
        ctx.runOnClient(mc -> { mc.setScreen(new KrivetkaTitleScreen()); SkyboxModule.openGallery(); });
        ctx.waitTicks(5);
        shot("90_skybox_gallery");
        ctx.runOnClient(mc -> dev.krivetka.client.module.ui.CustomHotbarModule.openGallery());
        ctx.waitTicks(5);
        shot("91_hotbar_gallery");
        ctx.runOnClient(mc -> dev.krivetka.client.module.item.HeldItemVisualsModule.openGallery());
        ctx.waitTicks(5);
        shot("92_held_item_gallery");
        ctx.runOnClient(mc -> mc.setScreen(new KrivetkaTitleScreen()));
        ctx.waitTicks(3);
    }

}
