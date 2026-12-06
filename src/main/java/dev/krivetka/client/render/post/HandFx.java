package dev.krivetka.client.render.post;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.item.HeldItemVisualsModule;
import dev.krivetka.client.render.KPipelines;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Held item / hand visuals. The frame is copied right before the first-person hand pass and again after it; the
 * difference is the hand + item mask, which a shader turns into transparency, metal, glow or a cosmic texture.
 */
public final class HandFx {
    private HandFx() {}
    private static GpuTexture before, after;
    private static GpuTextureView beforeV, afterV;
    private static int w, h;
    private static boolean armed, failed;
    public static long frames;
    private static final long START = System.nanoTime();

    private static GpuTexture tex(String n, int w, int h) {
        return RenderSystem.getDevice().createTexture(() -> "krivetka " + n,
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC,
                TextureFormat.RGBA8, w, h, 1, 1);
    }

    private static void copy(GpuTextureView dst, GpuTextureView src) {
        GpuBufferSlice u = RenderSystem.getDynamicUniforms().write(new Matrix4f(), new Vector4f(0, 0, 0, 0), new Vector3f(), new Matrix4f());
        try (RenderPass p = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "krivetka hand copy", dst, OptionalInt.empty())) {
            p.setPipeline(KPipelines.POST_COPY);
            RenderSystem.bindDefaultUniforms(p);
            p.setUniform("DynamicTransforms", u);
            p.bindTexture("InSampler", src, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            p.draw(0, 3);
        }
    }

    public static void beforeHand() {
        armed = false;
        if (failed) return;
        HeldItemVisualsModule m = HeldItemVisualsModule.INSTANCE;
        if (m == null || !m.isEnabled() || dev.krivetka.client.ClientControl.destructed() || m.currentMode() == 0) return;
        try {
            Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
            int fw = fb.getColorAttachment().getWidth(0), fh = fb.getColorAttachment().getHeight(0);
            if (before == null || before.isClosed() || fw != w || fh != h) {
                close();
                before = tex("hand before", fw, fh); after = tex("hand after", fw, fh);
                beforeV = RenderSystem.getDevice().createTextureView(before);
                afterV = RenderSystem.getDevice().createTextureView(after);
                w = fw; h = fh;
            }
            copy(beforeV, fb.getColorAttachmentView());
            armed = true;
        } catch (Throwable t) { failed = true; KrivetkaClient.LOG.error("Held item visuals failed, disabled", t); }
    }

    public static void afterHand() {
        if (!armed || failed) return;
        armed = false;
        HeldItemVisualsModule m = HeldItemVisualsModule.INSTANCE;
        try {
            Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
            copy(afterV, fb.getColorAttachmentView());
            int mode = m.currentMode();
            float t = (float) (((System.nanoTime() - START) / 1e9) % 3600);
            int gc = m.glowColor.argb();
            int c1 = m.cosmic1.argb(), c2 = m.cosmic2.argb();
            float scale = Math.max(1f, fw(fb) / 854f);
            Matrix4f tm = new Matrix4f(
                    m.metal.f() / 100f, m.brightness.f() / 100f, m.glowRadius.f() * scale, m.cosmicSpeed.f(),
                    r(c1), g(c1), b(c1), m.stars.f() / 100f,
                    r(c2), g(c2), b(c2), 0,
                    1f / w, 1f / h, 0, 0);
            GpuBufferSlice u = RenderSystem.getDynamicUniforms().write(new Matrix4f(), new Vector4f(mode, m.currentOpacity(), m.glowIntensity.f() / 100f, t),
                    new Vector3f(r(gc), g(gc), b(gc)), tm);
            try (RenderPass p = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "krivetka hand fx", fb.getColorAttachmentView(), OptionalInt.empty())) {
                p.setPipeline(KPipelines.POST_HAND);
                RenderSystem.bindDefaultUniforms(p);
                p.setUniform("DynamicTransforms", u);
                p.bindTexture("InSampler", beforeV, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                p.bindTexture("HandSampler", afterV, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                p.draw(0, 3);
            }
            frames++;
        } catch (Throwable t) { failed = true; KrivetkaClient.LOG.error("Held item visuals failed, disabled", t); }
    }

    private static int fw(Framebuffer fb) { return fb.getColorAttachment().getWidth(0); }
    private static float r(int c) { return ((c >> 16) & 255) / 255f; }
    private static float g(int c) { return ((c >> 8) & 255) / 255f; }
    private static float b(int c) { return (c & 255) / 255f; }

    private static void close() {
        if (beforeV != null) beforeV.close();
        if (afterV != null) afterV.close();
        if (before != null) before.close();
        if (after != null) after.close();
        before = after = null; beforeV = afterV = null;
    }
}
