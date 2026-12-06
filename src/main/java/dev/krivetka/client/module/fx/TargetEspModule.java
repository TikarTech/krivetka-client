package dev.krivetka.client.module.fx;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

/** Highlights the entity you are fighting: orbiting ghosts, a sliding circle or a spinning marker. */
public final class TargetEspModule extends Module implements WorldFx.Renderer {
    public static TargetEspModule INSTANCE;
    public final ModeSetting style = mode("style", "Style", "Target highlight look", "Ghosts", "Ghosts", "Circle", "Marker");
    public final NumberSetting speed = num("speed", "Speed", "Animation speed", 1, 0.2, 3, 0.05, "x");
    public final NumberSetting size = num("size", "Size", "Effect size", 1, 0.5, 2, 0.05, "x");
    public final NumberSetting timeout = num("timeout", "Timeout", "Forget the target after this many seconds without hits", 8, 2, 30, 1, " s");
    public final ModeSetting colorMode = mode("color_mode", "Color", "Colour scheme", "Theme", FxColor.MODES);
    public final ColorSetting custom = color("color", "Custom color", "Used with the Custom scheme", 0xFFFF4D6D).visibleWhen(() -> colorMode.is("Custom"));

    private Entity target;
    private long lastHit;
    private float appear;

    public TargetEspModule() {
        super("target_esp", "Target ESP", "Animated highlight on the entity you attack", Category.COMBAT_VISUALS, false);
        INSTANCE = this;
    }

    public Entity target() { return target; }

    public void onAttack(Entity e) {
        if (!(e instanceof LivingEntity)) return;
        if (e != target) appear = 0;
        target = e; lastHit = System.currentTimeMillis();
    }

    @Override protected void onDisable() { target = null; }

    @Override public void onTick() {
        if (target == null) return;
        if (target.isRemoved() || (target instanceof LivingEntity l && l.isDead())
                || System.currentTimeMillis() - lastHit > timeout.f() * 1000 || target.getEntityWorld() != MinecraftClient.getInstance().world) target = null;
    }

    private int col(float off, float a) { return ColorUtil.mulAlpha(FxColor.get(colorMode.get(), custom.argb(), off), a); }

    @Override public void renderWorld(float td) {
        Entity t = target;
        if (t == null) return;
        appear = Math.min(1, appear + 0.08f);
        float ap = 1 - (1 - appear) * (1 - appear);
        Vec3d p = t.getLerpedPos(td);
        float w = t.getWidth(), h = t.getHeight(), s = size.f();
        double time = System.currentTimeMillis() / 1000.0 * speed.f();
        float hurt = t instanceof LivingEntity l ? l.hurtTime / 10f : 0;
        pass(p, w, h, s, time, hurt, ap, false);
        pass(p, w, h, s, time, hurt, ap, true);
    }

    /** glow = additive halo pass, otherwise normal alpha pass (colours stay visible on a bright sky). */
    private void pass(Vec3d p, float w, float h, float s, double time, float hurt, float ap, boolean glow) {
        switch (style.get()) {
            case "Circle" -> {
                double k = 0.5 + 0.5 * Math.sin(time * 2.2);
                double y = p.y + h * k;
                double dir = Math.cos(time * 2.2) >= 0 ? -1 : 1; // the tail lags behind the movement
                float r = w * 0.8f * s;
                if (!glow) {
                    var vc = FxDraw.begin("white", false);
                    FxDraw.wall(vc, p.x, y, y + dir * 0.4 * s, p.z, r, 48, (float) time, pm -> col(pm / 1000f, 0.5f * ap), 0f);
                    FxDraw.end();
                }
                var rv = FxDraw.begin("trail", glow);
                FxDraw.ringBand(rv, p.x, y, p.z, r, (glow ? 0.12f : 0.045f) * s, 48, (float) time, pm -> col(pm / 1000f, (glow ? 0.6f : 1f) * ap));
                FxDraw.end();
            }
            case "Marker" -> {
                float sz = (0.35f + w * 0.3f) * s * (1 + hurt * 0.25f) * (0.6f + 0.4f * ap);
                double cy = p.y + h * 0.55;
                if (!glow) {
                    var vc = FxDraw.begin("marker", false);
                    FxDraw.billboard(vc, p.x, cy, p.z, sz, (float) (time * 1.5), col(0, ap));
                    FxDraw.billboard(vc, p.x, cy, p.z, sz * 0.7f, (float) (-time * 1.5 + Math.PI / 4), col(0.5f, 0.8f * ap));
                    FxDraw.end();
                } else {
                    var bv = FxDraw.begin("bloom", true);
                    FxDraw.billboard(bv, p.x, cy, p.z, sz * 1.4f, 0, col(0.25f, (0.35f + hurt * 0.4f) * ap));
                    FxDraw.end();
                }
            }
            default -> { // Ghosts: three glowing comets orbiting the target
                var vc = FxDraw.begin(glow ? "bloom" : "orb", glow);
                int chains = 3, len = 16;
                float r = (w * 0.75f + 0.25f) * s;
                for (int c = 0; c < chains; c++) {
                    for (int j = 0; j < len; j++) {
                        double tt = time * 2.4 - j * 0.06;
                        double ang = tt + c * Math.PI * 2 / chains;
                        double yy = p.y + h * (0.5 + 0.38 * Math.sin(tt * 1.3 + c * 2.1));
                        float fade = 1 - j / (float) len;
                        float size = 0.17f * s * (0.35f + 0.65f * fade) * (glow ? 2.2f : 1f);
                        FxDraw.billboard(vc, p.x + Math.cos(ang) * r, yy, p.z + Math.sin(ang) * r, size, 0,
                                col(c / (float) chains + j * 0.02f, fade * ap * (glow ? 0.45f : 0.95f)));
                    }
                }
                FxDraw.end();
            }
        }
    }
}
