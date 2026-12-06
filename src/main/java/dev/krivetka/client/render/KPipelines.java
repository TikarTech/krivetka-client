package dev.krivetka.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.krivetka.client.KrivetkaClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Custom render pipelines: SDF rounded shapes for the GUI and glow sprites for world effects. */
public final class KPipelines {
    private KPipelines() {}

    private static Identifier id(String p) { return Identifier.of(KrivetkaClient.MOD_ID, p); }

    /** Anti-aliased rounded rectangles, outlines and soft shadows (signed distance field). */
    public static final RenderPipeline ROUNDED = RenderPipeline.builder()
            .withLocation(id("pipeline/rounded"))
            .withVertexShader(id("core/rounded"))
            .withFragmentShader(id("core/rounded"))
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
            .build();

    /** Rounded frosted-glass panel sampling the blurred scene snapshot (HUD blur). */
    public static final RenderPipeline ROUNDED_BLUR = RenderPipeline.builder()
            .withLocation(id("pipeline/rounded_blur"))
            .withVertexShader(id("core/rounded"))
            .withFragmentShader(id("core/rounded_blur"))
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
            .build();

    /** Procedural animated backgrounds (topography, aurora, nebula, caustics...) - pure GLSL, no textures. */
    public static final RenderPipeline PROCBG = RenderPipeline.builder()
            .withLocation(id("pipeline/procbg"))
            .withVertexShader(id("core/procbg"))
            .withFragmentShader(id("core/procbg"))
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
            .build();

    private static RenderPipeline post(String name, BlendFunction blend) {
        var b = RenderPipeline.builder()
                .withLocation(id("pipeline/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(id("core/kpost"))
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withSampler("InSampler")
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withColorWrite(true, false)
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES);
        if (blend == null) b.withoutBlend(); else b.withBlend(blend);
        return b.build();
    }

    /** First-person hand / held item effects: compares the frame before and after the hand pass. */
    public static final RenderPipeline POST_HAND = RenderPipeline.builder()
            .withLocation(id("pipeline/post_hand"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(id("core/khand"))
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withSampler("InSampler")
            .withSampler("HandSampler")
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withColorWrite(true, false)
            .withoutBlend()
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .build();

    /** Procedural shader skyboxes drawn on a camera-centred cube (aurora, nebula, galaxy, end beams, caustics...). */
    public static final RenderPipeline SKY = RenderPipeline.builder()
            .withLocation(id("pipeline/ksky"))
            .withVertexShader(id("core/ksky"))
            .withFragmentShader(id("core/ksky"))
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
            .build();
    public static final RenderLayer SKY_LAYER = RenderLayer.of("krivetka_sky", RenderSetup.builder(SKY).translucent().build());

    /** Fullscreen copy / separable blur (no blending). */
    public static final RenderPipeline POST_COPY = post("post_copy", null);
    /** Fullscreen overlay with alpha (motion blur accumulation). */
    public static final RenderPipeline POST_BLEND = post("post_blend", BlendFunction.TRANSLUCENT);

    private static RenderPipeline sprite(String name, BlendFunction blend) { return sprite(name, blend, false); }
    private static RenderPipeline sprite(String name, BlendFunction blend, boolean xray) {
        var b = RenderPipeline.builder();
        if (xray) b.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST);
        return b
                .withLocation(id("pipeline/" + name))
                .withVertexShader("core/position_tex_color")
                .withFragmentShader("core/position_tex_color")
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withSampler("Sampler0")
                .withBlend(blend)
                .withDepthWrite(false)
                .withCull(false)
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                .build();
    }

    /** Additive glow (src alpha, one): bright, bloom-like. */
    public static final RenderPipeline GLOW_ADD = sprite("glow_add", BlendFunction.LIGHTNING);
    /** Normal alpha blending. */
    public static final RenderPipeline GLOW_ALPHA = sprite("glow_alpha", BlendFunction.TRANSLUCENT);
    /** Variants without depth test: visible through walls (markers, outlines, warnings). */
    public static final RenderPipeline XRAY_ADD = sprite("xray_add", BlendFunction.LIGHTNING, true);
    public static final RenderPipeline XRAY_ALPHA = sprite("xray_alpha", BlendFunction.TRANSLUCENT, true);

    public static RenderLayer fx(String texture, boolean additive, boolean xray) {
        if (!xray) return fx(texture, additive);
        return LAYERS.computeIfAbsent(texture + (additive ? "+x" : "-x"), k -> RenderLayer.of("krivetka_fxx_" + texture + (additive ? "_add" : "_alpha"),
                RenderSetup.builder(additive ? XRAY_ADD : XRAY_ALPHA)
                        .texture("Sampler0", id("textures/fx/" + texture + ".png"))
                        .translucent()
                        .build()));
    }

    private static final Map<String, RenderLayer> LAYERS = new HashMap<>();

    /** Render layer for any texture identifier (e.g. cape textures drawn by cosmetics). */
    public static RenderLayer fxTex(Identifier tex, boolean additive) {
        return LAYERS.computeIfAbsent(tex + (additive ? "+t" : "-t"), k -> RenderLayer.of("krivetka_fxt_" + tex.getPath().replaceAll("[^a-z0-9_]", "_") + (additive ? "_add" : "_alpha"),
                RenderSetup.builder(additive ? GLOW_ADD : GLOW_ALPHA).texture("Sampler0", tex).translucent().build()));
    }

    /** GUI variants of the glow sprites (2D, no depth): cosmetic previews and thumbnails. */
    private static RenderPipeline guiSprite(String name, BlendFunction blend) {
        return RenderPipeline.builder()
                .withLocation(id("pipeline/" + name))
                .withVertexShader("core/position_tex_color")
                .withFragmentShader("core/position_tex_color")
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withSampler("Sampler0")
                .withBlend(blend)
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withCull(false)
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                .build();
    }
    public static final RenderPipeline GUI_FX_ADD = guiSprite("gui_fx_add", BlendFunction.LIGHTNING);
    public static final RenderPipeline GUI_FX_ALPHA = guiSprite("gui_fx_alpha", BlendFunction.TRANSLUCENT);

    /** Render layer for an fx texture (textures/fx/&lt;name&gt;.png). */
    public static RenderLayer fx(String texture, boolean additive) {
        return LAYERS.computeIfAbsent(texture + (additive ? "+" : "-"), k -> RenderLayer.of("krivetka_fx_" + texture + (additive ? "_add" : "_alpha"),
                RenderSetup.builder(additive ? GLOW_ADD : GLOW_ALPHA)
                        .texture("Sampler0", id("textures/fx/" + texture + ".png"))
                        .translucent()
                        .build()));
    }
}
