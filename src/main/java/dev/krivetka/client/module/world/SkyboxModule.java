package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.state.SkyRenderState;

/** Skybox Customizer: sky colour, stars, sun / moon visibility and an optional aurora. */
public final class SkyboxModule extends Module implements WorldFx.Renderer {
    public static SkyboxModule INSTANCE;
    public final ModeSetting skyMode = mode("sky_mode", "Sky colour", "Vanilla, a fixed colour, the theme accent or a slow rainbow", "Custom", "Vanilla", "Custom", "Theme", "Rainbow");
    public final ColorSetting skyColor = color("sky_color", "Colour", "", 0xFF2B1B4A).visibleWhen(() -> skyMode.is("Custom"));
    public final NumberSetting mix = num("mix", "Strength", "How strongly the colour replaces the vanilla sky", 80, 0, 100, 5, "%").visibleWhen(() -> !skyMode.is("Vanilla"));
    public final BoolSetting dayNight = bool("day_night", "Follow day / night", "Darken the custom colour at night", true).visibleWhen(() -> !skyMode.is("Vanilla"));
    public final NumberSetting stars = num("stars", "Stars", "Star brightness (100% = vanilla night)", 100, 0, 300, 10, "%");
    public final BoolSetting alwaysStars = bool("always_stars", "Stars during the day", "", false);
    public final BoolSetting sun = bool("sun", "Sun", "", true);
    public final BoolSetting moon = bool("moon", "Moon", "", true);
    public final ModeSetting sunset = mode("sunset", "Sunrise / sunset glow", "", "Vanilla", "Vanilla", "Accent", "Off");
    public final BoolSetting aurora = bool("aurora", "Aurora", "Glowing ribbons high in the sky (Overworld)", false);
    public final ModeSetting auroraColor = mode("aurora_color", "Aurora colours", "", "Theme", FxColor.MODES).visibleWhen(aurora::on);
    public final ColorSetting auroraCustom = color("aurora_custom", "Aurora custom colour", "", 0xFF5CFFB0).visibleWhen(() -> aurora.on() && auroraColor.is("Custom"));

    public static final String[] SKIES = {"None", "Aurora", "Nebula", "Galaxy", "End Beams", "Caustics", "Sunset Clouds", "Deep Space", "Pink Dream"};
    static final int[][] SKY_COLORS = {{0, 0}, {0xFF3DFFB0, 0xFF7A5CFF}, {0xFFFF5FA2, 0xFF4C7BFF}, {0xFF9FB6FF, 0xFFFFB37A}, {0xFFB45CFF, 0xFF5CE1FF},
            {0xFF9CF6FF, 0xFF0A5C8A}, {0xFFFF8A4A, 0xFF5A3A8A}, {0xFF7A9CFF, 0xFFE0A070}, {0xFFFFB8D8, 0xFF9CC8FF}};
    static final int[] SKY_PREVIEW = {0, 3, 4, 5, 10, 7, 13, 12, 13};
    public final ModeSetting sky = mode("sky", "Skybox", "Animated shader sky drawn over the vanilla sky", "None", SKIES);
    public final ActionSetting skyGallery = action("sky_gallery", "Skybox gallery...", "Choose a skybox with previews", SkyboxModule::openGallery);
    public final BoolSetting skyStyleColors = bool("sky_style_colors", "Skybox style colours", "Use the recommended colours of the skybox", true).visibleWhen(() -> !sky.is("None"));
    public final ColorSetting skyC1 = color("sky_c1", "Skybox colour 1", "Main colour of the skybox", 0xFF3DFFB0).visibleWhen(() -> !sky.is("None") && !skyStyleColors.on());
    public final ColorSetting skyC2 = color("sky_c2", "Skybox colour 2", "Second colour of the skybox", 0xFF7A5CFF).visibleWhen(() -> !sky.is("None") && !skyStyleColors.on());
    public final NumberSetting skyOpacity = num("sky_opacity", "Skybox opacity", "Opacity over the vanilla sky", 100, 10, 100, 5, "%").visibleWhen(() -> !sky.is("None"));
    public final NumberSetting skyBright = num("sky_bright", "Skybox brightness", "Brightness of the skybox", 50, 0, 100, 5, "%").visibleWhen(() -> !sky.is("None"));
    public final NumberSetting skyHorizon = num("sky_horizon", "Horizon blend", "Fade the skybox near the horizon so distant fog blends in (0 = off)", 30, 0, 100, 5, "%").visibleWhen(() -> !sky.is("None"));
    public final ModeSetting skyWhen = mode("sky_when", "Show skybox", "When the skybox is visible", "Always", "Always", "Night only", "Day only").visibleWhen(() -> !sky.is("None"));

    public int[] skyColors() {
        int i = java.util.Arrays.asList(SKIES).indexOf(sky.get());
        if (skyStyleColors.on() && i > 0) return SKY_COLORS[i];
        return new int[]{skyC1.argb() | 0xFF000000, skyC2.argb() | 0xFF000000};
    }

    public static void openGallery() {
        SkyboxModule m = INSTANCE;
        var mc = MinecraftClient.getInstance();
        dev.krivetka.client.gui.kit.GalleryScreen.open(new dev.krivetka.client.gui.kit.GalleryScreen("Skyboxes", mc.currentScreen, java.util.List.of(SKIES), m.sky::get,
                o -> { m.sky.set(o); if (!o.equals("None") && !m.isEnabled()) m.setEnabled(true); },
                (ctx, o, x, y, w, h) -> {
                    int i = java.util.Arrays.asList(SKIES).indexOf(o);
                    if (i <= 0) { ctx.fillGradient(x, y, x + w, y + h, 0xFF78A8FF, 0xFFC8DCFF); dev.krivetka.client.util.Render2D.centeredText(ctx, "Vanilla", x + w / 2, y + h / 2 - 4, 0xFF20304A, false); return; }
                    int[] c = SKY_COLORS[i];
                    dev.krivetka.client.render.ProcBg.draw(ctx, x, y, w, h, SKY_PREVIEW[i], c[0], c[1], 0xFF03040A, -0.3f, 0, 0, 1f);
                    ctx.fill(x, y + h - h / 5, x + w, y + h, 0xFF14201A);
                }, m, null, "shader skies — previews are approximate, the real sky is a 3D shader"));
    }

    /** Draws the shader skybox around the camera. */
    private void renderSky(MinecraftClient mc) {
        int idx = java.util.Arrays.asList(SKIES).indexOf(sky.get());
        if (idx <= 0) return;
        float night = Math.min(1f, mc.world.getAmbientDarkness() / 8f);
        float vis = switch (skyWhen.get()) { case "Night only" -> night; case "Day only" -> 1 - night; default -> 1f; };
        if (vis < 0.02f) return;
        float far = mc.options.getClampedViewDistance() * 16f;
        float R = Math.max(96f, Math.min(far * 1.6f + 48f, 900f));
        int[] c = skyColors();
        int c2 = (((c[1] >> 19) & 31) << 11) | (((c[1] >> 10) & 63) << 5) | ((c[1] >> 3) & 31);
        long ticks = (System.currentTimeMillis() / 50L) % (32768L * 32768L);
        int lo = (int) (ticks & 32767), hi = (int) ((ticks >> 15) & 32767);
        float op = (skyOpacity.f() / 100f * vis) * 2 - 1, br = skyBright.f() / 50f - 1, hz = skyHorizon.f() / 100f;
        var vc = FxDraw.beginLayer(dev.krivetka.client.render.KPipelines.SKY_LAYER);
        float[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int f = 0; f < 6; f++) {
            for (float[] q : uv) {
                float a = q[0] * 2 - 1, b = q[1] * 2 - 1;
                float x, y, z;
                switch (f) {
                    case 0 -> { x = 1; y = b; z = a; }
                    case 1 -> { x = -1; y = b; z = -a; }
                    case 2 -> { x = a; y = 1; z = b; }
                    case 3 -> { x = a; y = -1; z = -b; }
                    case 4 -> { x = -a; y = b; z = 1; }
                    default -> { x = a; y = b; z = -1; }
                }
                FxDraw.skyVertex(vc, x * R, y * R, z * R, c[0], f * 2 + q[0], q[1], idx - 1, c2, lo, hi, op, br, hz);
            }
        }
        FxDraw.end();
    }

    public SkyboxModule() { super("skybox", "Skybox", "Custom sky colour, stars, sun, moon and aurora", Category.WORLD, false); INSTANCE = this; }

    private int target() {
        return switch (skyMode.get()) {
            case "Theme" -> dev.krivetka.client.gui.Theme.accent();
            case "Rainbow" -> ColorUtil.fromHsv((System.currentTimeMillis() % 60000) / 60000f, 0.55f, 0.9f, 255);
            default -> skyColor.argb();
        };
    }

    public static void modify(SkyRenderState st) {
        SkyboxModule m = INSTANCE;
        if (m == null || !m.isEnabled()) return;
        if (!m.skyMode.is("Vanilla")) {
            int t = m.target();
            if (m.dayNight.on()) {
                var w = MinecraftClient.getInstance().world;
                float day = w == null ? 1 : Math.max(0.08f, Math.min(1f, 1f - w.getAmbientDarkness() / 11f));
                int r = (int) (((t >> 16) & 255) * day), g = (int) (((t >> 8) & 255) * day), b = (int) ((t & 255) * day);
                t = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
            st.skyColor = ColorUtil.lerp(st.skyColor | 0xFF000000, t | 0xFF000000, m.mix.f() / 100f);
        }
        float base = m.alwaysStars.on() ? Math.max(st.starBrightness, 0.5f) : st.starBrightness;
        st.starBrightness = Math.min(1f, base * m.stars.f() / 100f);
        if (m.sunset.is("Off")) st.sunriseAndSunsetColor = 0;
        else if (m.sunset.is("Accent") && (st.sunriseAndSunsetColor >>> 24) > 0) st.sunriseAndSunsetColor = ColorUtil.withAlpha(dev.krivetka.client.gui.Theme.accent(), st.sunriseAndSunsetColor >>> 24);
    }

    public static boolean hideSun() { return INSTANCE != null && INSTANCE.isEnabled() && !INSTANCE.sun.on(); }
    public static boolean hideMoon() { return INSTANCE != null && INSTANCE.isEnabled() && !INSTANCE.moon.on(); }

    @Override public void renderWorld(float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null && !sky.is("None")) renderSky(mc);
        if (!aurora.on()) return;
        if (mc.world == null || !mc.world.getDimension().hasSkyLight()) return;
        float night = Math.min(1f, mc.world.getAmbientDarkness() / 8f);
        if (night < 0.05f) return;
        var cam = FxDraw.cam();
        var vc = FxDraw.begin("ribbon", true);
        double t = System.currentTimeMillis() / 1000.0;
        for (int band = 0; band < 3; band++) {
            double y0 = cam.y + 70 + band * 10, y1 = y0 + 26;
            int segs = 48;
            for (int i = 0; i < segs; i++) {
                double a0 = i / (double) segs * Math.PI * 2, a1 = (i + 1) / (double) segs * Math.PI * 2;
                double r0 = 120 + 14 * Math.sin(a0 * 3 + t * 0.3 + band), r1 = 120 + 14 * Math.sin(a1 * 3 + t * 0.3 + band);
                int c0 = FxColor.get(auroraColor.get(), auroraCustom.argb(), (float) (i / (double) segs + band * 0.2));
                int c1 = FxColor.get(auroraColor.get(), auroraCustom.argb(), (float) ((i + 1) / (double) segs + band * 0.2));
                int al0 = (int) (night * 110 * (0.5 + 0.5 * Math.sin(a0 * 5 + t * 0.7 + band)));
                int al1 = (int) (night * 110 * (0.5 + 0.5 * Math.sin(a1 * 5 + t * 0.7 + band)));
                double x0 = cam.x + Math.cos(a0) * r0, z0 = cam.z + Math.sin(a0) * r0, x1 = cam.x + Math.cos(a1) * r1, z1 = cam.z + Math.sin(a1) * r1;
                FxDraw.quad(vc, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0,
                        ColorUtil.withAlpha(c0, al0), ColorUtil.withAlpha(c1, al1), ColorUtil.withAlpha(c1, 0), ColorUtil.withAlpha(c0, 0), 0f, 1f);
            }
        }
        FxDraw.end();
    }
}
