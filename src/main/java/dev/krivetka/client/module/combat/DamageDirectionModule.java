package dev.krivetka.client.module.combat;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Damage Direction: arcs around the crosshair pointing to where damage came from. */
public final class DamageDirectionModule extends Module implements GameEvents.Listener, Overlays.Overlay {
    private final NumberSetting radius = num("radius", "Radius", "Distance from the crosshair", 40, 15, 120, 1, " px");
    private final NumberSetting duration = num("duration", "Duration", "How long indicators stay", 1.5, 0.5, 4, 0.1, " s");
    private final ColorSetting color = color("color", "Color", "Indicator colour", 0xFFFF3B4E);
    private final NumberSetting length = num("length", "Size", "Arc length", 40, 15, 90, 5, "°");
    private final BoolSetting follow = bool("follow", "Follow attacker", "Keep pointing at the attacker while it moves", true);
    private record Hit(Vec3d pos, net.minecraft.entity.Entity attacker, long time, float amount) {}
    private final List<Hit> hits = new ArrayList<>();

    public DamageDirectionModule() { super("damage_direction", "Damage Direction", "Shows where damage came from", Category.COMBAT_VISUALS, false); }

    @Override public void onSelfDamaged(DamageSource s, float amount) {
        Vec3d p = s.getPosition();
        var att = s.getAttacker() != null ? s.getAttacker() : s.getSource();
        if (p == null && att != null) p = att.getEntityPos();
        if (p == null) return; // fall, fire, starvation... no direction
        hits.add(new Hit(p, att, System.currentTimeMillis(), amount));
        if (hits.size() > 8) hits.remove(0);
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.currentTimeMillis(), life = (long) (duration.get() * 1000);
        hits.removeIf(h -> now - h.time > life);
        for (Hit h : hits) {
            Vec3d p = follow.on() && h.attacker != null && h.attacker.isAlive() ? h.attacker.getLerpedPos(td) : h.pos;
            double dx = p.x - mc.player.getX(), dz = p.z - mc.player.getZ();
            float yawTo = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float rel = MathHelper.wrapDegrees(yawTo - mc.player.getYaw(td));
            float t = (now - h.time) / (float) life;
            int a = Math.round(220 * (1 - t * t));
            int segs = 9;
            float r = radius.f();
            for (int i = 0; i < segs; i++) {
                float ang = (float) Math.toRadians(rel + (i - segs / 2f + 0.5f) * length.f() / segs);
                float x = sw / 2f + (float) Math.sin(ang) * r, y = sh / 2f - (float) Math.cos(ang) * r;
                float edge = 1f - Math.abs(i - (segs - 1) / 2f) / (segs / 2f);
                ctx.getMatrices().pushMatrix();
                ctx.getMatrices().translate(x, y);
                ctx.getMatrices().rotate(ang);
                Render2D.roundRect(ctx, -2.5f, -1.5f, 5f, 3f + Math.min(3, h.amount / 3), 1, ColorUtil.withAlpha(color.argb(), Math.round(a * (0.35f + 0.65f * edge))));
                ctx.getMatrices().popMatrix();
            }
        }
    }
}
