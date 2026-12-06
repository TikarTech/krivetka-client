package dev.krivetka.client.module.ui;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.mixin.HandledScreenAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.RenderTickCounter;

/**
 * Open/close animations for inventories (any container screen), chat and the tab list.
 * Purely visual: input handling is untouched, so screens stay fully usable mid-animation.
 */
public final class UiAnimationsModule extends Module {
    public static UiAnimationsModule INSTANCE;
    public final NumberSetting speed = num("speed", "Speed", "Animation speed multiplier", 1.0, 0.3, 3.0, 0.1, "x");
    public final BoolSetting inventory = bool("inventory", "Inventory", "Animate inventory and container screens", true);
    public final ModeSetting invStyle = mode("inventory_style", "Inventory style", "How containers appear", "Scale", "Scale", "Slide", "Pop");
    public final BoolSetting closing = bool("closing", "Close animation", "Play a short reverse animation when an inventory or chat closes", true);
    public final BoolSetting chat = bool("chat", "Chat", "Slide the chat input up when opening chat", true);
    public final BoolSetting tab = bool("tab_list", "Tab list", "Slide and fade the player list", true);

    /** Counters used by tests. */
    public static long openFrames, closeFrames, tabFrames;

    private Screen opening;
    private long openStart;
    private Screen closingScreen;
    private long closeStart;
    private boolean pushed;
    private float tabP;
    private long tabLast;
    private boolean tabShownThisFrame;

    public UiAnimationsModule() {
        super("ui_animations", "UI Animations", "Smooth open/close animations for inventory, chat and the tab list", Category.INTERFACE, true);
        INSTANCE = this;
    }

    public static boolean active() { return INSTANCE != null && INSTANCE.isEnabled(); }

    private long dur(int base) { return Math.max(30, Math.round(base / speed.get())); }

    private static float easeOut(float t) { float u = 1 - t; return 1 - u * u * u; }
    private static float easeBack(float t) { float c = 1.7f; float u = t - 1; return 1 + (c + 1) * u * u * u + c * u * u; }

    private boolean animates(Screen s) {
        return (s instanceof HandledScreen<?> && inventory.on()) || (s instanceof ChatScreen && chat.on());
    }

    // ------------------------------------------------------------------ screen switching

    /** Called from MinecraftClient.setScreen before the switch. */
    public static void onSetScreen(Screen old, Screen next) {
        UiAnimationsModule m = INSTANCE;
        if (m == null || !m.isEnabled()) return;
        long now = System.currentTimeMillis();
        if (next != null && m.animates(next)) { m.opening = next; m.openStart = now; }
        if (next == null && old != null && m.closing.on() && m.animates(old)) {
            m.closingScreen = old; m.closeStart = now;
        } else if (next != null) {
            m.closingScreen = null;
        }
    }

    /** Open progress 0..1 for the given screen (1 when not animating). */
    public float openProgress(Screen s) {
        if (s != opening) return 1f;
        long d = s instanceof ChatScreen ? dur(160) : dur(200);
        float t = Math.min(1f, (System.currentTimeMillis() - openStart) / (float) d);
        if (t >= 1f) opening = null;
        return t;
    }

    // ------------------------------------------------------------------ open animation (Screen.renderWithTooltip)

    public static void preScreen(Screen s, DrawContext ctx) {
        UiAnimationsModule m = INSTANCE;
        if (m == null || !m.isEnabled() || !m.animates(s)) return;
        float t = m.openProgress(s);
        if (t >= 1f) return;
        ctx.getMatrices().pushMatrix();
        m.pushed = true;
        openFrames++;
        m.applyTransform(s, ctx, t, true);
    }

    public static void postScreen(Screen s, DrawContext ctx) {
        UiAnimationsModule m = INSTANCE;
        if (m == null || !m.pushed) return;
        m.pushed = false;
        ctx.getMatrices().popMatrix();
    }

    private void applyTransform(Screen s, DrawContext ctx, float t, boolean open) {
        var mx = ctx.getMatrices();
        if (s instanceof ChatScreen) {
            float e = easeOut(t);
            mx.translate(0, (1 - e) * 16f);
            return;
        }
        float cx = s.width / 2f, cy = s.height / 2f;
        switch (invStyle.get()) {
            case "Slide" -> mx.translate(0, (1 - easeOut(t)) * s.height * 0.18f);
            case "Pop" -> {
                float k = open ? 0.8f + 0.2f * easeBack(t) : 0.8f + 0.2f * easeOut(t);
                mx.translate(cx, cy); mx.scale(k, k); mx.translate(-cx, -cy);
            }
            default -> {
                float k = 0.86f + 0.14f * easeOut(t);
                mx.translate(cx, cy); mx.scale(k, k); mx.translate(-cx, -cy);
            }
        }
    }

    /** Background dim alpha (0..1) for the in-game background of the screen being drawn. */
    public float backgroundAlpha(Screen s) {
        if (s == closingScreen) return 1f - closeT();
        if (!animates(s) || s != opening) return 1f;
        return easeOut(Math.min(1f, (System.currentTimeMillis() - openStart) / (float) dur(200)));
    }

    private float closeT() {
        long d = closingScreen instanceof ChatScreen ? dur(120) : dur(150);
        return Math.min(1f, (System.currentTimeMillis() - closeStart) / (float) d);
    }

    // ------------------------------------------------------------------ close animation (drawn on the HUD)

    public static void renderClosing(DrawContext ctx, RenderTickCounter tick) {
        UiAnimationsModule m = INSTANCE;
        if (m == null || m.closingScreen == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!m.isEnabled() || mc.currentScreen != null || mc.player == null) { m.closingScreen = null; return; }
        float t = m.closeT();
        if (t >= 1f) { m.closingScreen = null; return; }
        Screen s = m.closingScreen;
        closeFrames++;
        var mx = ctx.getMatrices();
        mx.pushMatrix();
        try {
            if (s instanceof ChatScreen) {
                // Only the input bar animates; chat history is drawn by the vanilla HUD.
                float e = easeOut(t);
                int y = s.height - 14;
                mx.translate(0, e * 16f);
                ctx.fill(2, y, s.width - 2, y + 12, (Math.round(0x80 * (1 - e)) << 24));
            } else if (s instanceof HandledScreen<?> hs) {
                float p = 1f - t;
                m.applyTransform(s, ctx, p, false);
                HandledScreenAccessor acc = (HandledScreenAccessor) hs;
                float delta = tick.getTickProgress(false);
                // Draw the container body only (no tooltips, no hover): background texture, slots and labels.
                acc.krivetka$drawBackground(ctx, delta, -10000, -10000);
                hs.renderMain(ctx, -10000, -10000, delta);
            }
        } catch (Throwable e) {
            KrivetkaClient.LOG.warn("Close animation failed for {}, skipping", s.getClass().getSimpleName(), e);
            m.closingScreen = null;
        } finally {
            mx.popMatrix();
        }
    }

    // ------------------------------------------------------------------ tab list

    /** Progress of the tab list (0 hidden .. 1 shown), advanced once per frame. */
    public float tabProgress(boolean shown) {
        long now = System.nanoTime();
        float dt = tabLast == 0 ? 0 : Math.min(0.1f, (now - tabLast) / 1e9f);
        tabLast = now;
        float step = dt * 1000f / dur(shown ? 160 : 120);
        tabP = shown ? Math.min(1f, tabP + step) : Math.max(0f, tabP - step);
        return tabP;
    }

    public void beginTab(DrawContext ctx, float p, int sw) {
        tabFrames++;
        var mx = ctx.getMatrices();
        mx.pushMatrix();
        float e = easeOut(p);
        float k = 0.9f + 0.1f * e;
        mx.translate(sw / 2f, 0);
        mx.scale(k, k);
        mx.translate(-sw / 2f, -(1 - e) * 14f);
    }

    public void endTab(DrawContext ctx) { ctx.getMatrices().popMatrix(); }

    public static boolean isClosing() { return INSTANCE != null && INSTANCE.closingScreen != null; }
    public static boolean tabAnimating() { return INSTANCE != null && INSTANCE.tabP > 0 && INSTANCE.tabP < 1; }
}
