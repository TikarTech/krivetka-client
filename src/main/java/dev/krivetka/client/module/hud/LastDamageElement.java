package dev.krivetka.client.module.hud;

import dev.krivetka.client.combat.DamageTracker;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;

/** Distance to the source of the last damage you took (attacker, shooter or block/explosion position). */
public final class LastDamageElement extends HudElement {
    private final NumberSetting showFor = num("show_for", "Show for", "Seconds to show after taking damage (0 = always)", 6, 0, 60, 1, " s");
    private final BoolSetting live = bool("live", "Live distance", "Keep updating while the attacker is loaded", true);
    private final BoolSetting showName = bool("show_name", "Show source", "Show who or what damaged you", true);
    private final BoolSetting fade = bool("fade", "Fade out", "Fade the element out at the end", true);
    private double dist;
    private String name = "";
    private long since = Long.MAX_VALUE;

    public LastDamageElement() { super("hud_last_damage", "Last Damage Distance", "Distance to whatever damaged you last", false, 0.5, 0.4); }

    @Override public void update() {
        if (DamageTracker.time == 0) { since = Long.MAX_VALUE; return; }
        since = System.currentTimeMillis() - DamageTracker.time;
        dist = live.on() ? DamageTracker.liveDistance() : DamageTracker.distance;
        name = DamageTracker.sourceName;
    }

    private boolean active() { return since != Long.MAX_VALUE && (showFor.get() <= 0 || since < showFor.get() * 1000); }

    @Override protected boolean hasContent(boolean preview) { return preview || active(); }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        boolean sample = preview && !active();
        double d = sample ? 7.4 : dist;
        String n = sample ? "Skeleton" : name;
        float a = 1f;
        if (!sample && fade.on() && showFor.get() > 0) {
            long left = (long) (showFor.get() * 1000) - since;
            a = Math.max(0.15f, Math.min(1f, left / 600f));
        }
        String label = "Damage";
        String value = d < 0 ? "?" : String.format(Locale.ROOT, "%.1f m", d);
        int x = 5;
        int c = ColorUtil.mulAlpha(label(), a), t = ColorUtil.mulAlpha(text(), a);
        Render2D.text(ctx, label, x, 4, c, textShadow.on());
        x += Render2D.width(label) + 4;
        Render2D.text(ctx, value, x, 4, t, textShadow.on());
        x += Render2D.width(value);
        if (showName.on() && !n.isEmpty()) {
            String s = "  " + n;
            Render2D.text(ctx, s, x, 4, ColorUtil.mulAlpha(Theme.TEXT_DIM, a), textShadow.on());
            x += Render2D.width(s);
        }
        w = x + 5; h = 17;
    }
}
