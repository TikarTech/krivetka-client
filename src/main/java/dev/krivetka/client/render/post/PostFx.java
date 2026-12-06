package dev.krivetka.client.render.post;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.render.MotionBlurModule;
import dev.krivetka.client.module.ui.HudEditorModule;
import dev.krivetka.client.render.KPipelines;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Screen-space effects that run after the world is rendered and before the GUI:
 *  - motion blur: the previous accumulated frame is blended over the new one (exponential trail);
 *  - HUD backdrop blur: a downscaled, gaussian-blurred copy of the scene sampled by frosted HUD panels.
 */
public final class PostFx {
    private PostFx() {}

    private static final Matrix4f IDENT = new Matrix4f();
    private static final Vector3f ZERO = new Vector3f();

    // ---- backdrop blur
    private static GpuTexture blurA, blurB;
    private static GpuTextureView blurAView, blurBView;
    private static int bw, bh;
    private static float down = 2f;
    private static boolean blurWanted;
    private static long frame, capturedFrame = -1;
    /** Blur captures performed (tests). */
    public static long blurCaptures;

    // ---- motion blur
    private static GpuTexture accum;
    private static GpuTextureView accumView;
    private static int aw, ah;
    private static boolean accumValid;
    private static long lastNanos;
    private static float lastYaw, lastPitch;
    /** Frames where the motion blur overlay was drawn / last overlay alpha (tests). */
    public static long motionFrames;
    public static float lastMotionAlpha;

    private static boolean failedBlur, failedMotion;

    public static void fail(Throwable t) { if (!failedBlur || !failedMotion) KrivetkaClient.LOG.error("PostFx failed, disabled", t); failedBlur = true; failedMotion = true; }

    public static void requestBlur() { blurWanted = true; }
    /** Blurred scene of the current frame, or null if not captured. */
    public static GpuTextureView blurView() { return capturedFrame == frame && blurAView != null && !blurAView.isClosed() ? blurAView : null; }
    public static float downscale() { return down; }

    /** Captures the blur from the current frame buffer right now (HUD drawn above menus). */
    public static void captureNow(Framebuffer fb) {
        if (failedBlur || fb == null || fb.getColorAttachmentView() == null) return;
        try { captureBlur(fb); }
        catch (Throwable t) { failedBlur = true; KrivetkaClient.LOG.error("HUD blur failed, disabled for this session", t); }
    }

    /** Render thread: world (and hand) finished, GUI not drawn yet. */
    public static void afterWorld() {
        frame++;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) { accumValid = false; return; }
        Framebuffer fb = mc.getFramebuffer();
        if (fb == null || fb.getColorAttachmentView() == null) return;
        if (!failedMotion) {
            try { motion(mc, fb); }
            catch (Throwable t) { failedMotion = true; KrivetkaClient.LOG.error("Motion blur failed, disabled for this session", t); }
        }
        if (!failedGrade) {
            try { grade(fb); }
            catch (Throwable t) { failedGrade = true; KrivetkaClient.LOG.error("Colour filter failed, disabled for this session", t); }
        }
        boolean want = blurWanted;
        blurWanted = false;
        if (want && !failedBlur) {
            try { captureBlur(fb); }
            catch (Throwable t) { failedBlur = true; KrivetkaClient.LOG.error("HUD blur failed, disabled for this session", t); }
        }
    }

    private static void pass(String label, GpuTextureView target, GpuTextureView src, RenderPipeline pipeline, float x, float y, float z, int mode) {
        GpuBufferSlice u = RenderSystem.getDynamicUniforms().write(IDENT, new Vector4f(x, y, z, mode), ZERO, IDENT);
        try (RenderPass p = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "krivetka " + label, target, OptionalInt.empty())) {
            p.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(p);
            p.setUniform("DynamicTransforms", u);
            p.bindTexture("InSampler", src, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            p.draw(0, 3);
        }
    }

    private static GpuTexture tex(String name, int w, int h) {
        return RenderSystem.getDevice().createTexture(() -> "krivetka " + name,
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC,
                TextureFormat.RGBA8, w, h, 1, 1);
    }

    private static void captureBlur(Framebuffer fb) {
        var cfg = dev.krivetka.client.module.ui.HudBlurModule.INSTANCE;
        down = cfg == null ? 2f : switch (cfg.quality.get()) { case "Low" -> 4f; case "High" -> 1.5f; default -> 2f; };
        int fw = fb.getColorAttachment().getWidth(0), fh = fb.getColorAttachment().getHeight(0);
        int w = Math.max(1, Math.round(fw / down)), h = Math.max(1, Math.round(fh / down));
        down = fw / (float) w;
        if (blurA == null || bw != w || bh != h || blurA.isClosed()) {
            closeBlur();
            blurA = tex("hud blur a", w, h); blurB = tex("hud blur b", w, h);
            blurAView = RenderSystem.getDevice().createTextureView(blurA);
            blurBView = RenderSystem.getDevice().createTextureView(blurB);
            bw = w; bh = h;
        }
        float radius = cfg == null ? 8 : cfg.radius.f();
        // radius is in screen pixels; convert to blur-texture pixels
        float r = Math.max(1f, radius * 1.5f / down);
        pass("blur copy", blurAView, fb.getColorAttachmentView(), KPipelines.POST_COPY, 0, 0, 0, 0);
        int iterations = r > 8 ? 2 : 1;
        float rr = iterations == 2 ? r / 1.41f : r;
        for (int i = 0; i < iterations; i++) {
            pass("blur h", blurBView, blurAView, KPipelines.POST_COPY, 1, 0, rr, 1);
            pass("blur v", blurAView, blurBView, KPipelines.POST_COPY, 0, 1, rr, 1);
        }
        capturedFrame = frame;
        blurCaptures++;
    }

    private static void motion(MinecraftClient mc, Framebuffer fb) {
        MotionBlurModule m = MotionBlurModule.INSTANCE;
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0.016f : Math.min(0.25f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        var cam = mc.gameRenderer.getCamera();
        float yaw = cam.getYaw(), pitch = cam.getPitch();
        float dYaw = Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(yaw - lastYaw)), dPitch = Math.abs(pitch - lastPitch);
        lastYaw = yaw; lastPitch = pitch;
        if (m == null || !m.isEnabled() || !dev.krivetka.client.module.ui.PerformanceModule.allowMotionBlur()) { accumValid = false; closeAccum(); return; }
        int fw = fb.getColorAttachment().getWidth(0), fh = fb.getColorAttachment().getHeight(0);
        int q = switch (m.quality.get()) { case "Low" -> 4; case "Medium" -> 2; default -> 1; };
        int w = Math.max(1, fw / q), h = Math.max(1, fh / q);
        if (accum == null || aw != w || ah != h || accum.isClosed()) {
            closeAccum();
            accum = tex("motion accum", w, h);
            accumView = RenderSystem.getDevice().createTextureView(accum);
            aw = w; ah = h; accumValid = false;
        }
        float tau = Math.max(0.01f, m.duration.f() / 1000f);
        float a = (float) Math.exp(-dt / tau) * (m.strength.f() / 100f) * 0.95f;
        if (m.cameraOnly.on()) {
            float speed = (dYaw + dPitch) / Math.max(dt, 1e-4f); // degrees per second
            a *= Math.min(1f, speed / 90f);
        }
        lastMotionAlpha = a;
        if (accumValid && a > 0.01f) {
            pass("motion overlay", fb.getColorAttachmentView(), accumView, KPipelines.POST_BLEND, 0, 0, a, 2);
            motionFrames++;
        }
        pass("motion store", accumView, fb.getColorAttachmentView(), KPipelines.POST_COPY, 0, 0, 0, 0);
        accumValid = true;
    }

    private static boolean failedGrade;
    private static GpuTexture gradeTex;
    private static GpuTextureView gradeView;
    private static int gw, gh;
    public static long gradeFrames;
    /** Filter requested for this frame: {filter, strength, vignette}; filter 0 = none. */
    public static float[] gradeRequest() {
        var pm = dev.krivetka.client.module.render.PhotoModeModule.INSTANCE;
        return pm == null ? null : pm.grade();
    }

    private static void grade(Framebuffer fb) {
        float[] g = gradeRequest();
        if (g == null || (g[0] < 0.5f && g[2] < 0.01f)) return;
        int fw = fb.getColorAttachment().getWidth(0), fh = fb.getColorAttachment().getHeight(0);
        if (gradeTex == null || gw != fw || gh != fh || gradeTex.isClosed()) {
            if (gradeView != null) gradeView.close();
            if (gradeTex != null) gradeTex.close();
            gradeTex = tex("grade", fw, fh);
            gradeView = RenderSystem.getDevice().createTextureView(gradeTex);
            gw = fw; gh = fh;
        }
        pass("grade copy", gradeView, fb.getColorAttachmentView(), KPipelines.POST_COPY, 0, 0, 0, 0);
        pass("grade", fb.getColorAttachmentView(), gradeView, KPipelines.POST_COPY, g[0], g[1], g[2], 3);
        gradeFrames++;
    }

    private static void closeBlur() {
        if (blurAView != null) blurAView.close();
        if (blurBView != null) blurBView.close();
        if (blurA != null) blurA.close();
        if (blurB != null) blurB.close();
        blurA = blurB = null; blurAView = blurBView = null;
    }

    private static void closeAccum() {
        if (accumView != null) accumView.close();
        if (accum != null) accum.close();
        accum = null; accumView = null;
    }
}
