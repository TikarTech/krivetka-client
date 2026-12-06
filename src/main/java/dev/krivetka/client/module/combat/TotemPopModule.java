package dev.krivetka.client.module.combat;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.Projection;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxParticles;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;

/** Totem Pop Visuals: burst, floating counter and notification when someone uses a Totem of Undying (status 35). */
public final class TotemPopModule extends Module implements GameEvents.Listener, Overlays.Overlay {
    private final ModeSetting style = mode("style", "Particles", "Burst look", "Stars", "Stars", "Sparks", "Orbs", "Hearts", "Mixed");
    private final NumberSetting count = num("count", "Amount", "Particles per pop", 40, 0, 120, 5);
    private final ModeSetting colorMode = mode("color_mode", "Color", "Colour scheme", "Custom", FxColor.MODES);
    private final ColorSetting custom = color("color", "Custom color", "Used with the Custom scheme", 0xFFFFD23F).visibleWhen(() -> colorMode.is("Custom"));
    private final BoolSetting label = bool("label", "Floating counter", "Show \"-1 totem (x3)\" above the player", true);
    private final BoolSetting notify = bool("notify", "Notification", "Send a notification for each pop", true);
    private final BoolSetting self = bool("self", "Include me", "Also react to your own totems", true);
    private final BoolSetting hideVanilla = bool("hide_vanilla", "Hide vanilla particles", "Remove the default totem particles", false);
    public static TotemPopModule INSTANCE;
    private record Pop(int entity, String text, long time) {}
    private final List<Pop> pops = new ArrayList<>();

    public TotemPopModule() { super("totem_pop", "Totem Pop Visuals", "Effects and counter when a totem is used", Category.COMBAT_VISUALS, false); INSTANCE = this; }

    private final BoolSetting hideFloating = bool("hide_floating", "Hide totem animation", "Remove the big totem that flies over the screen when yours pops", false);
    public boolean hidesFloating() { return isEnabled() && hideFloating.on(); }
    public boolean hidesVanilla() { return isEnabled() && hideVanilla.on(); }

    @Override public void onTotemPop(LivingEntity e, int n) {
        if (e == MinecraftClient.getInstance().player && !self.on()) return;
        if (count.i() > 0) FxParticles.burst(e.getX(), e.getY() + e.getHeight() / 2, e.getZ(), count.i(), style.get(), 0.35f, 0.14f, 30, true, true,
                i -> FxColor.get(colorMode.get(), custom.argb(), i / (float) count.i()));
        String name = e.getName().getString();
        pops.add(new Pop(e.getId(), "-1 \u2742 x" + n, System.currentTimeMillis()));
        if (notify.on()) Notifications.push("Totem pop", name + " used a totem (" + n + (n == 1 ? " time)" : " times)"), Notifications.Kind.WARNING, "Combat");
    }

    @Override public void onWorldJoin() { pops.clear(); }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        if (!label.on()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.currentTimeMillis();
        pops.removeIf(p -> now - p.time > 2500);
        for (Pop p : pops) {
            var e = mc.world.getEntityById(p.entity);
            if (e == null) continue;
            float t = (now - p.time) / 2500f;
            float[] s = Projection.project(e.getLerpedPos(td).add(0, e.getHeight() + 0.5 + t * 0.6, 0));
            if (s == null) continue;
            int a = Math.round(255 * Math.min(1, (1 - t) * 3));
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(s[0], s[1]);
            float sc = 1.3f + (t < 0.1f ? (0.1f - t) * 6 : 0);
            ctx.getMatrices().scale(sc, sc);
            Render2D.text(ctx, p.text, -Render2D.width(p.text) / 2, -4, ColorUtil.withAlpha(FxColor.get(colorMode.get(), custom.argb(), 0), a), true);
            ctx.getMatrices().popMatrix();
        }
    }
}
