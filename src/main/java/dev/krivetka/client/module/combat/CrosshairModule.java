package dev.krivetka.client.module.combat;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.FileDialogs;
import dev.krivetka.client.util.ImageFiles;
import dev.krivetka.client.util.Render2D;
import java.nio.file.Path;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;

/** Crosshair Editor: replaces the vanilla crosshair with a configurable one (shapes, outline, animation, image). */
public final class CrosshairModule extends Module implements dev.krivetka.client.events.GameEvents.Listener {
    public static CrosshairModule INSTANCE;
    public static final String[] SHAPES = {"Cross", "Plus Dot", "Dot", "Circle", "Circle Dot", "T-Shape", "X", "Square", "Chevron", "Image"};
    public final ModeSetting shape = mode("shape", "Shape", "Crosshair shape", "Cross", SHAPES);
    public final NumberSetting size = num("size", "Length", "Length of the lines / radius", 5, 1, 20, 0.5, " px");
    public final NumberSetting gap = num("gap", "Gap", "Space in the middle", 2, 0, 12, 0.5, " px");
    public final NumberSetting thickness = num("thickness", "Thickness", "Line thickness", 1, 0.5, 5, 0.5, " px");
    public final ColorSetting color = colorA("color", "Color", "Crosshair colour", 0xFFFFFFFF);
    public final BoolSetting useAccent = bool("use_accent", "Accent color", "Use the theme accent instead of the colour", false);
    public final BoolSetting dot = bool("dot", "Center dot", "Draw a dot in the middle", false);
    public final NumberSetting dotSize = num("dot_size", "Dot size", "Size of the centre dot", 1, 0.5, 4, 0.5, " px").visibleWhen(dot::on);
    public final BoolSetting outline = bool("outline", "Outline", "Dark outline around every part", true);
    public final NumberSetting outlineW = num("outline_w", "Outline width", "Outline thickness", 0.5, 0.5, 2, 0.5, " px").visibleWhen(outline::on);
    public final ColorSetting outlineColor = colorA("outline_color", "Outline color", "Outline colour", 0xC0000000).visibleWhen(outline::on);
    public final BoolSetting targetColor = bool("target_color", "Target color", "Change colour when aiming at a living entity", true);
    public final ColorSetting targetCol = colorA("target_col", "Target colour", "Colour while aiming at an entity", 0xFFFF4D6A).visibleWhen(targetColor::on);
    public final ModeSetting animation = mode("animation", "Animation", "Movement of the crosshair", "Dynamic", "None", "Dynamic", "Pulse", "Rotate", "Hit");
    public final NumberSetting animStrength = num("anim_strength", "Animation strength", "Amount of spread/pulse", 50, 0, 100, 5, "%").visibleWhen(() -> !animation.is("None"));
    public final BoolSetting cooldown = bool("cooldown", "Attack cooldown", "Show the attack cooldown under the crosshair", true);
    public final BoolSetting thirdPerson = bool("third_person", "Show in third person", "Draw the crosshair in third-person view", false);
    public final NumberSetting rotation = num("rotation", "Rotation", "Static rotation", 0, 0, 90, 5, "°");
    public final TextSetting image = text("image", "Image file", "PNG/JPG/BMP/TGA/GIF used by the Image shape", "", 512).visibleWhen(() -> shape.is("Image"));
    public final NumberSetting imageSize = num("image_size", "Image size", "Displayed size of the image", 16, 4, 64, 1, " px").visibleWhen(() -> shape.is("Image"));
    public final ActionSetting pickImage = action("pick_image", "Choose image...", "Select an image file", () ->
            FileDialogs.openFile("Crosshair image", null, ImageFiles.PATTERNS, "Images", p -> {
                String err = ImageFiles.check(p);
                if (err != null) { Notifications.error("Crosshair image", err); return; }
                image.set(p.toAbsolutePath().toString()); shape.set("Image"); ConfigManager.markDirty();
            }));

    private float spread, hitPulse;
    private long last = System.nanoTime();

    public CrosshairModule() {
        super("crosshair", "Crosshair", "Custom crosshair: shapes, outline, colours, animation and images. Edit it in Tools > Crosshair Editor", Category.HUD, false);
        INSTANCE = this;
    }

    @Override public java.util.function.Supplier<net.minecraft.client.gui.screen.Screen> keyScreen() { return null; }

    public void onHit() { hitPulse = 1f; }
    @Override public void onAttack(net.minecraft.entity.Entity target) { onHit(); }

    /** Called from the InGameHud mixin. Returns true when the vanilla crosshair should be skipped. */
    public static boolean replace(DrawContext ctx) {
        CrosshairModule m = INSTANCE;
        if (m == null || !m.isEnabled()) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getDebugHud().shouldShowDebugHud() && !mc.player.hasReducedDebugInfo()) return false;
        if (!mc.options.getPerspective().isFirstPerson() && !m.thirdPerson.on()) return true;
        if (dev.krivetka.client.render.camera.CameraOverride.active()) return true;
        m.draw(ctx, ctx.getScaledWindowWidth() / 2f, ctx.getScaledWindowHeight() / 2f, 1f, false);
        return true;
    }

    /** Draws the crosshair centred at (cx, cy). Used by the HUD and the editor preview. */
    public void draw(DrawContext ctx, float cx, float cy, float zoom, boolean preview) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        float str = animStrength.f() / 100f;
        float targetSpread = 0;
        if (!preview && mc.player != null) {
            double v = mc.player.getVelocity().horizontalLength();
            if (animation.is("Dynamic")) targetSpread = (float) Math.min(6, v * 25) * str + (mc.player.isOnGround() ? 0 : 2 * str);
        } else if (preview && animation.is("Dynamic")) targetSpread = (float) (1.5 + 1.5 * Math.sin(System.currentTimeMillis() / 500.0)) * str;
        spread += (targetSpread - spread) * (1 - (float) Math.exp(-12 * dt));
        hitPulse = Math.max(0, hitPulse - dt * 4);
        float extra = spread;
        if (animation.is("Pulse")) extra += (float) (Math.sin(System.currentTimeMillis() / 250.0) * 0.5 + 0.5) * 2 * str;
        if (animation.is("Hit")) extra += hitPulse * 4 * str;
        float rot = rotation.f();
        if (animation.is("Rotate")) rot += (System.currentTimeMillis() % 3600) / 10f * str;

        int col = useAccent.on() ? Theme.accent() : color.argb();
        if (targetColor.on() && !preview && mc.crosshairTarget instanceof EntityHitResult eh && eh.getEntity() instanceof LivingEntity) col = targetCol.argb();
        int oc = outlineColor.argb();
        float ow = outline.on() ? outlineW.f() : 0;
        float s = size.f(), g = gap.f() + extra, t = thickness.f();

        var mat = ctx.getMatrices();
        mat.pushMatrix();
        mat.translate(cx, cy);
        if (zoom != 1f) mat.scale(zoom, zoom);
        if (rot != 0) mat.rotate((float) Math.toRadians(rot));
        switch (shape.get()) {
            case "Dot" -> dotAt(ctx, 0, 0, Math.max(t, s / 3f), col, oc, ow);
            case "Circle", "Circle Dot" -> {
                float r = g + s / 2f;
                if (ow > 0) Render2D.ring(ctx, 0, 0, r + 0f, t + ow * 2, oc);
                Render2D.ring(ctx, 0, 0, r, t, col);
                if (shape.is("Circle Dot")) dotAt(ctx, 0, 0, Math.max(1, t), col, oc, ow);
            }
            case "Square" -> {
                float h = g + s / 2f;
                bar(ctx, -h, -h, h * 2, t, col, oc, ow); bar(ctx, -h, h - t, h * 2, t, col, oc, ow);
                bar(ctx, -h, -h, t, h * 2, col, oc, ow); bar(ctx, h - t, -h, t, h * 2, col, oc, ow);
            }
            case "X" -> { mat.rotate((float) Math.toRadians(45)); cross(ctx, s, g, t, col, oc, ow, true); }
            case "T-Shape" -> cross(ctx, s, g, t, col, oc, ow, false);
            case "Chevron" -> {
                mat.pushMatrix(); mat.rotate((float) Math.toRadians(45));
                bar(ctx, 0, 0, s, t, col, oc, ow); bar(ctx, 0, 0, t, s, col, oc, ow);
                mat.popMatrix();
            }
            case "Image" -> {
                ImageFiles.Img img = image.get().isBlank() ? null : ImageFiles.get(Path.of(image.get()));
                if (img != null) {
                    int is = imageSize.i();
                    float k = Math.min(is / (float) img.w(), is / (float) img.h());
                    int dw = Math.max(1, Math.round(img.w() * k)), dh = Math.max(1, Math.round(img.h() * k));
                    ctx.drawTexture(RenderPipelines.GUI_TEXTURED, img.id(), -dw / 2, -dh / 2, 0, 0, dw, dh, img.w(), img.h(), img.w(), img.h(), useAccent.on() || targetColor.on() && col != color.argb() ? col : 0xFFFFFFFF);
                } else cross(ctx, s, g, t, col, oc, ow, true);
            }
            default -> { cross(ctx, s, g, t, col, oc, ow, true); if (shape.is("Plus Dot")) dotAt(ctx, 0, 0, Math.max(1, t), col, oc, ow); }
        }
        if (dot.on() && !shape.is("Dot")) dotAt(ctx, 0, 0, dotSize.f(), col, oc, ow);
        mat.popMatrix();
        if (cooldown.on() && !preview && mc.player != null) {
            float cd = mc.player.getAttackCooldownProgress(0f);
            if (cd < 1f) {
                int bw = 16, y = Math.round(cy + Math.max(8, s + g + 4));
                ctx.fill(Math.round(cx - bw / 2f), y, Math.round(cx + bw / 2f), y + 2, 0x80000000);
                ctx.fill(Math.round(cx - bw / 2f), y, Math.round(cx - bw / 2f + bw * cd), y + 2, ColorUtil.withAlpha(col, 230));
            }
        }
    }

    private static void cross(DrawContext ctx, float s, float g, float t, int col, int oc, float ow, boolean top) {
        float h = t / 2f;
        if (top) bar(ctx, -h, -g - s, t, s, col, oc, ow);
        bar(ctx, -h, g, t, s, col, oc, ow);
        bar(ctx, -g - s, -h, s, t, col, oc, ow);
        bar(ctx, g, -h, s, t, col, oc, ow);
    }

    private static void bar(DrawContext ctx, float x, float y, float w, float h, int col, int oc, float ow) {
        if (ow > 0) Render2D.roundRect(ctx, x - ow, y - ow, w + ow * 2, h + ow * 2, 0, oc);
        Render2D.roundRect(ctx, x, y, w, h, 0, col);
    }

    private static void dotAt(DrawContext ctx, float x, float y, float r, int col, int oc, float ow) {
        if (ow > 0) Render2D.roundRect(ctx, x - r / 2f - ow, y - r / 2f - ow, r + ow * 2, r + ow * 2, 0, oc);
        Render2D.roundRect(ctx, x - r / 2f, y - r / 2f, r, r, 0, col);
    }
}
