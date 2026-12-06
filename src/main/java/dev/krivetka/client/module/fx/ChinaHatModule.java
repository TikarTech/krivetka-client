package dev.krivetka.client.module.fx;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Translucent gradient cone ("China hat") above the head. */
public final class ChinaHatModule extends Module implements WorldFx.Renderer {
    public final NumberSetting radius = num("radius", "Radius", "Hat radius", 0.65, 0.3, 1.2, 0.05, " b");
    public final NumberSetting height = num("height", "Height", "Cone height", 0.3, 0.1, 0.7, 0.05, " b");
    public final NumberSetting opacity = num("opacity", "Opacity", "Hat opacity", 55, 10, 100, 5, "%");
    public final ModeSetting colorMode = mode("color_mode", "Color", "Colour scheme", "Theme", FxColor.MODES);
    public final ColorSetting custom = color("color", "Custom color", "Used with the Custom scheme", 0xFF7AD7FF).visibleWhen(() -> colorMode.is("Custom"));
    public final BoolSetting outline = bool("outline", "Glowing rim", "Bright glowing edge", true);
    public final BoolSetting firstPerson = bool("first_person", "In first person", "Show your hat in first person", false);
    public final BoolSetting others = bool("others", "Other players", "Show on other players too", false);

    public ChinaHatModule() {
        super("china_hat", "China Hat", "Gradient cone hat above your head", Category.PLAYER, false);
    }

    @Override public void renderWorld(float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float op = opacity.f() / 100f, r = radius.f(), hh = height.f();
        double rot = System.currentTimeMillis() / 1000.0;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p != mc.player && !others.on()) continue;
            if (p == mc.player && !firstPerson.on() && mc.options.getPerspective().isFirstPerson()) continue;
            if (p.isInvisible()) continue;
            Vec3d pos = p.getLerpedPos(td);
            double by = pos.y + p.getHeight() + 0.04, ay = by + hh;
            int seg = 40;
            var vc = FxDraw.begin("white", false);
            for (int i = 0; i < seg; i++) {
                double a0 = rot + i * Math.PI * 2 / seg, a1 = rot + (i + 1) * Math.PI * 2 / seg;
                int c0 = ColorUtil.mulAlpha(FxColor.get(colorMode.get(), custom.argb(), i / (float) seg), op);
                int c1 = ColorUtil.mulAlpha(FxColor.get(colorMode.get(), custom.argb(), (i + 1) / (float) seg), op);
                int apex = ColorUtil.mulAlpha(ColorUtil.brighten(c0, 0.4f), op);
                FxDraw.quad(vc, pos.x, ay, pos.z, pos.x + Math.cos(a0) * r, by, pos.z + Math.sin(a0) * r,
                        pos.x + Math.cos(a1) * r, by, pos.z + Math.sin(a1) * r, pos.x, ay, pos.z, apex, c0, c1, apex, 0, 1);
            }
            FxDraw.end();
            if (outline.on()) {
                var gv = FxDraw.begin("trail", false);
                FxDraw.ringBand(gv, pos.x, by, pos.z, r, 0.035f, seg, (float) rot, pm -> FxColor.get(colorMode.get(), custom.argb(), pm / 1000f));
                FxDraw.end();
            }
        }
    }
}
