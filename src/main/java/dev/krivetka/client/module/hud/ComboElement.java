package dev.krivetka.client.module.hud;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.stats.SessionStats;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;

/** Combo Counter: consecutive hits that actually dealt damage, reset when you take damage or after a timeout. */
public final class ComboElement extends HudElement implements GameEvents.Listener {
    private final NumberSetting timeout = num("timeout", "Reset after", "Combo ends if you don't hit for this long", 2.5, 1, 6, 0.5, " s");
    private final BoolSetting resetOnHurt = bool("reset_on_hurt", "Reset when hit", "Taking damage ends the combo", true);
    private final BoolSetting showBest = bool("best", "Show best", "Best combo this session", true);
    private final BoolSetting pop = bool("pop", "Pop animation", "Scale the number on every hit", true);
    private int combo;
    private long lastHit;

    public ComboElement() { super("hud_combo", "Combo Counter", "Consecutive hits on your target", false, 0.5, 0.62); }

    @Override public void onHealthLoss(LivingEntity e, float amount, boolean byMe) {
        if (!byMe) return;
        long now = System.currentTimeMillis();
        if (now - lastHit > timeout.get() * 1000) combo = 0;
        combo++; lastHit = now;
        if (combo > SessionStats.bestCombo) SessionStats.bestCombo = combo;
    }
    @Override public void onSelfDamaged(DamageSource source, float amount) { if (resetOnHurt.on()) combo = 0; }
    @Override public void onSelfDeath() { combo = 0; }

    @Override public void update() {
        if (combo > 0 && System.currentTimeMillis() - lastHit > timeout.get() * 1000) combo = 0;
    }

    @Override protected boolean hasContent(boolean preview) { return preview || combo > 0; }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        int c = preview && combo == 0 ? 7 : combo;
        String num = c + "";
        String lbl = c == 1 ? "hit" : "hits";
        float age = (System.currentTimeMillis() - lastHit) / 150f;
        float s = pop.on() && !preview ? 1f + 0.35f * Math.max(0, 1 - age) : 1f;
        int nw = Render2D.boldWidth(num);
        w = Math.max(50, Math.round(nw * 2) + Render2D.width(lbl) + 12);
        h = showBest.on() ? 30 : 22;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(4 + nw, 11);
        ctx.getMatrices().scale(2f * s, 2f * s);
        Render2D.boldText(ctx, num, -nw / 2, -4, label());
        ctx.getMatrices().popMatrix();
        Render2D.text(ctx, lbl, 8 + nw * 2, 8, text(), textShadow.on());
        if (showBest.on()) Render2D.text(ctx, "best " + Math.max(SessionStats.bestCombo, preview ? 12 : 0), 4, 21, dev.krivetka.client.util.ColorUtil.withAlpha(text(), 150), textShadow.on());
    }
}
