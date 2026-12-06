package dev.krivetka.client.module.hud;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.Anim;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.InputStats;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;

/** Keystrokes 2.0: WASD, jump, sneak and mouse buttons with press animation and CPS. */
public final class KeystrokesElement extends HudElement {
    private final ModeSetting layout = mode("layout", "Layout", "Which keys are shown", "Full", "Full", "WASD + Mouse", "WASD", "Mouse");
    private final NumberSetting keySize = num("key_size", "Key size", "Size of one key", 20, 14, 32, 1, " px");
    private final NumberSetting gap = num("gap", "Gap", "Space between keys", 2, 0, 6, 1, " px");
    private final ColorSetting keyColor = colorA("key_color", "Key colour", "Released key background", 0x8C0E0E14);
    private final BoolSetting accentPressed = bool("accent_pressed", "Accent when pressed", "Use the theme accent for pressed keys", true);
    private final ColorSetting pressedColor = colorA("pressed_color", "Pressed colour", "Pressed key background", 0xE6FFFFFF).visibleWhen(() -> !accentPressed.on());
    private final ModeSetting animation = mode("animation", "Animation", "Press animation", "Fade", "Fade", "Scale", "None");
    private final BoolSetting cps = bool("cps", "CPS on mouse keys", "Show clicks per second under LMB/RMB", true);
    private final BoolSetting keyNames = bool("key_names", "Real key names", "Show your actual bindings instead of W A S D", true);
    private final java.util.Map<String, Anim> anims = new java.util.HashMap<>();

    public KeystrokesElement() { super("hud_keystrokes", "Keystrokes", "Pressed movement keys and mouse buttons with CPS", false, 0.0, 0.62); background.set(false); }

    private float press(String id, boolean down) {
        Anim a = anims.computeIfAbsent(id, k -> new Anim(0));
        return animation.is("None") ? (down ? 1 : 0) : a.update(down ? 1 : 0, 22);
    }

    private String label(KeyBinding kb, String def) {
        if (!keyNames.on()) return def;
        String s = kb.getBoundKeyLocalizedText().getString();
        return s.length() > 5 ? s.substring(0, 5) : s;
    }

    private void key(DrawContext ctx, int x, int y, int w, int h, String id, String text, String sub, boolean down) {
        float p = press(id, down);
        int r = Math.min(radius.i(), Math.min(w, h) / 2);
        int on = accentPressed.on() ? ColorUtil.withAlpha(Theme.accent(), 230) : pressedColor.argb();
        int bg = ColorUtil.lerp(keyColor.argb(), on, p);
        var m = ctx.getMatrices();
        m.pushMatrix();
        if (animation.is("Scale")) { float s = 1 - 0.08f * p; m.translate(x + w / 2f, y + h / 2f); m.scale(s, s); m.translate(-(x + w / 2f), -(y + h / 2f)); }
        Render2D.roundRect(ctx, x, y, w, h, r, bg);
        if (border.on()) Render2D.roundOutline(ctx, x, y, w, h, r, 1, ColorUtil.withAlpha(Theme.accent(), 160));
        int tc = ColorUtil.lerp(text(), accentPressed.on() ? 0xFFFFFFFF : 0xFF101014, p);
        int ty = sub == null ? y + (h - 8) / 2 : y + h / 2 - 8;
        Render2D.text(ctx, text, x + (w - Render2D.width(text)) / 2, ty, tc, textShadow.on() && p < 0.5f);
        if (sub != null) Render2D.text(ctx, sub, x + (w - Render2D.width(sub)) / 2, ty + 9, ColorUtil.withAlpha(tc, 190), false);
        m.popMatrix();
    }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var o = mc.options;
        int k = keySize.i(), g = gap.i();
        boolean wasd = !layout.is("Mouse"), mouse = !layout.is("WASD"), full = layout.is("Full");
        int y = 0, totalW = k * 3 + g * 2;
        long t = System.currentTimeMillis();
        boolean demo = preview && mc.player == null;
        if (wasd) {
            key(ctx, k + g, y, k, k, "w", label(o.forwardKey, "W"), null, o.forwardKey.isPressed() || demo && (t / 400) % 4 == 0);
            y += k + g;
            key(ctx, 0, y, k, k, "a", label(o.leftKey, "A"), null, o.leftKey.isPressed());
            key(ctx, k + g, y, k, k, "s", label(o.backKey, "S"), null, o.backKey.isPressed());
            key(ctx, 2 * (k + g), y, k, k, "d", label(o.rightKey, "D"), null, o.rightKey.isPressed() || demo && (t / 400) % 4 == 2);
            y += k + g;
        }
        if (mouse) {
            int mw = (totalW - g) / 2, mh = cps.on() ? k + 4 : k;
            String l = cps.on() ? String.format("%.0f CPS", InputStats.cps(0, 1000)) : null;
            String r = cps.on() ? String.format("%.0f CPS", InputStats.cps(1, 1000)) : null;
            key(ctx, 0, y, mw, mh, "lmb", "LMB", l, o.attackKey.isPressed());
            key(ctx, mw + g, y, mw, mh, "rmb", "RMB", r, o.useKey.isPressed());
            y += mh + g;
        }
        if (full) {
            int hh = Math.max(10, k / 2 + 2);
            int sw = (totalW - g) * 2 / 3;
            key(ctx, 0, y, sw, hh, "space", "\u2014\u2014", null, o.jumpKey.isPressed());
            key(ctx, sw + g, y, totalW - sw - g, hh, "sneak", "\u21E7", null, o.sneakKey.isPressed());
            y += hh + g;
        }
        w = totalW; h = Math.max(1, y - g);
    }

    @Override void panel(DrawContext ctx, int x, int y, int pw, int ph) { if (background.on()) super.panel(ctx, x - 2, y - 2, pw + 4, ph + 4); }
}
