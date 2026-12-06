package dev.krivetka.client.module.hud;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.gui.DrawContext;

/** Client branding: customizable client name with gradient / rainbow / solid colouring. */
public final class ClientNameElement extends HudElement {
    private final TextSetting title = text("title", "Name", "Text to show", "KRIVETKA", 32);
    private final TextSetting subtitle = text("subtitle", "Suffix", "Second word (empty = none)", "CLIENT", 32);
    private final BoolSetting version = bool("version", "Show version", "Append the client version", true);
    private final ModeSetting style = mode("style", "Color style", "How the name is coloured", "Gradient", "Gradient", "Rainbow", "Accent", "Custom");
    private final ColorSetting custom = color("custom", "Custom color", "", 0xFFFFFFFF).visibleWhen(() -> style.is("Custom"));
    private final BoolSetting animated = bool("animated", "Animated", "Moving gradient", true).visibleWhen(() -> !style.is("Accent") && !style.is("Custom"));
    private final BoolSetting bold = bool("bold", "Bold name", "Use the bold client font for the name", true);

    public ClientNameElement() { super("hud_client_name", "Client Name", "Client branding text", false, 0.0, 0.02); }

    private int colorAt(int i, int n) {
        float t = n <= 1 ? 0 : i / (float) (n - 1);
        float time = animated.on() ? (System.currentTimeMillis() % 4000L) / 4000f : 0;
        return switch (style.get()) {
            case "Rainbow" -> ColorUtil.fromHsv((t * 0.6f + time) % 1f, 0.6f, 1f, 255);
            case "Accent" -> Theme.accent();
            case "Custom" -> custom.argb() | 0xFF000000;
            default -> {
                float k = (float) (0.5 + 0.5 * Math.sin((t + time) * Math.PI * 2));
                yield ColorUtil.lerp(Theme.accent(), Theme.accent2(), animated.on() ? k : t);
            }
        };
    }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        String name = title.get().isEmpty() ? "KRIVETKA" : title.get();
        int x = 5, y = 5;
        int n = name.codePointCount(0, name.length());
        int i = 0;
        for (int off = 0; off < name.length(); ) {
            int cp = name.codePointAt(off);
            String ch = new String(Character.toChars(cp));
            off += Character.charCount(cp);
            int c = colorAt(i++, n);
            if (bold.on()) { Render2D.boldText(ctx, ch, x, y, c); x += Render2D.boldWidth(ch) + (Render2D.customFont() ? 1 : 0); }
            else { Render2D.text(ctx, ch, x, y, c, textShadow.on()); x += Render2D.width(ch); }
        }
        String sub = subtitle.get();
        if (!sub.isEmpty()) { Render2D.text(ctx, " " + sub, x, y, text(), textShadow.on()); x += Render2D.width(" " + sub); }
        if (version.on()) {
            String v = " " + KrivetkaClient.version();
            Render2D.text(ctx, v, x, y, Theme.TEXT_DIM, textShadow.on());
            x += Render2D.width(v);
        }
        w = x + 5; h = 18;
    }
}
