package dev.krivetka.client.render.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.krivetka.client.render.KPipelines;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

/** Full-rectangle procedural GLSL background (see shaders/core/procbg.fsh). */
public record ProcBgState(Matrix3x2f pose, float x0, float y0, float x1, float y1, int style, float time,
                          int c1, int c2, int c3, float scale, float speed, float line, float intensity,
                          ScreenRect scissorArea, ScreenRect bounds) implements SimpleGuiElementRenderState {

    static int rgb565(int c) { return (((c >> 19) & 31) << 11) | (((c >> 10) & 63) << 5) | ((c >> 3) & 31); }

    @Override public void setupVertices(VertexConsumer vc) {
        float h = Math.max(1, y1 - y0), cx = (x0 + x1) / 2f;
        int b = (short) rgb565(c3), s2 = (short) rgb565(c2), in = Math.round(Math.min(30, intensity) * 1000);
        put(vc, x0, y0, cx, h, b, s2, in);
        put(vc, x0, y1, cx, h, b, s2, in);
        put(vc, x1, y1, cx, h, b, s2, in);
        put(vc, x1, y0, cx, h, b, s2, in);
    }

    private void put(VertexConsumer vc, float x, float y, float cx, float h, int b, int s2, int in) {
        Vector2f v = pose.transformPosition(new Vector2f(x, y));
        vc.vertex(v.x, v.y, time).color(c1).texture((x - cx) / h + 0.889f, (y - y0) / h).overlay(style, b).light(s2, in)
                .normal(Math.max(-1, Math.min(1, scale)), Math.max(-1, Math.min(1, speed)), Math.max(-1, Math.min(1, line)));
    }

    @Override public RenderPipeline pipeline() { return KPipelines.PROCBG; }
    @Override public TextureSetup textureSetup() { return TextureSetup.empty(); }
}
