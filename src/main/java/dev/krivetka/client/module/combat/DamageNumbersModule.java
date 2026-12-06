package dev.krivetka.client.module.combat;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.Projection;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/** Floating numbers for real health losses of entities (from synced health), coloured by size and crits. */
public final class DamageNumbersModule extends Module implements GameEvents.Listener, Overlays.Overlay {
    private final BoolSetting onlyMine = bool("only_mine", "Only my hits", "Show only damage you dealt", true);
    private final BoolSetting selfDamage = bool("self", "My damage taken", "Also show numbers when you lose health (third person)", false);
    private final ModeSetting format = mode("format", "Format", "Number style", "Health", "Health", "Hearts");
    private final NumberSetting scale = num("scale", "Size", "Text size", 1.2, 0.6, 3, 0.1, "x");
    private final NumberSetting duration = num("duration", "Duration", "How long numbers stay", 1.2, 0.4, 3, 0.1, " s");
    private final ColorSetting normal = color("normal", "Color", "Normal hit colour", 0xFFFFD84A);
    private final ColorSetting critColor = color("crit_color", "Critical colour", "Colour for critical hits", 0xFFFF5A3C);
    private final ColorSetting bigColor = color("big_color", "Big hit colour", "Colour for hits of 6+ health", 0xFFFF2E63);
    private final BoolSetting shadow = bool("shadow", "Shadow", "Text shadow", true);

    private record Num(double x, double y, double z, String text, int color, long born, float dx) {}
    private final List<Num> nums = new ArrayList<>();
    private long lastCrit; private int lastCritId;

    public DamageNumbersModule() { super("damage_numbers", "Damage Numbers", "Floating numbers showing the damage dealt", Category.COMBAT_VISUALS, false); }

    @Override public void onCrit(Entity target) { lastCrit = System.currentTimeMillis(); lastCritId = target.getId(); }

    @Override public void onHealthLoss(LivingEntity e, float amount, boolean byMe) {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean self = e == mc.player;
        if (self ? !selfDamage.on() : (onlyMine.on() && !byMe)) return;
        if (amount < 0.05f) return;
        boolean crit = e.getId() == lastCritId && System.currentTimeMillis() - lastCrit < 400;
        String t = format.is("Hearts") ? String.format("%.1f\u2764", amount / 2f) : (amount >= 10 ? String.valueOf(Math.round(amount)) : String.format("%.1f", amount));
        if (crit) t += "!";
        int c = crit ? critColor.argb() : amount >= 6 ? bigColor.argb() : normal.argb();
        nums.add(new Num(e.getX(), e.getY() + e.getHeight() + 0.2, e.getZ(), t, c, System.currentTimeMillis(), (float) (Math.random() - 0.5) * 0.6f));
        if (nums.size() > 60) nums.remove(0);
    }

    @Override protected void onDisable() { nums.clear(); }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        long now = System.currentTimeMillis();
        long life = (long) (duration.get() * 1000);
        Iterator<Num> it = nums.iterator();
        while (it.hasNext()) {
            Num n = it.next();
            float t = (now - n.born) / (float) life;
            if (t >= 1) { it.remove(); continue; }
            float[] p = Projection.project(n.x + n.dx * t, n.y + t * 0.9, n.z);
            if (p == null) continue;
            float dist = Math.max(1f, p[2]);
            float s = scale.f() * Math.max(0.5f, Math.min(1.6f, 6f / dist)) * (t < 0.12f ? 0.6f + t / 0.12f * 0.5f : 1.1f - Math.min(0.1f, (t - 0.12f)));
            int a = Math.round(255 * (t > 0.7f ? (1 - t) / 0.3f : 1));
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(p[0], p[1]);
            ctx.getMatrices().scale(s, s);
            Render2D.text(ctx, n.text, -Render2D.width(n.text) / 2, -4, ColorUtil.withAlpha(n.color, a), shadow.on());
            ctx.getMatrices().popMatrix();
        }
    }
}
