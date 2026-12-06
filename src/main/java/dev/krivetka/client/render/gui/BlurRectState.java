package dev.krivetka.client.render.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.krivetka.client.render.KPipelines;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

/** Rounded panel filled with the blurred scene behind it; colour tints the blur (alpha = mask opacity). */
public record BlurRectState(Matrix3x2f pose, float qx0, float qy0, float qx1, float qy1,
                            float cx, float cy, float hw, float hh, float radius, float downscale, int color,
                            TextureSetup textureSetup, ScreenRect scissorArea, ScreenRect bounds) implements SimpleGuiElementRenderState {

    @Override public void setupVertices(VertexConsumer vc) {
        int r4 = Math.round(radius * 4), m = Math.min(8191, Math.round(downscale * 4));
        int w4 = Math.round(hw * 4), h4 = Math.round(hh * 4);
        put(vc, qx0, qy0, r4, m, w4, h4);
        put(vc, qx0, qy1, r4, m, w4, h4);
        put(vc, qx1, qy1, r4, m, w4, h4);
        put(vc, qx1, qy0, r4, m, w4, h4);
    }

    private void put(VertexConsumer vc, float x, float y, int r4, int m, int w4, int h4) {
        vc.vertex(pose, x, y).color(color).texture(x - cx, y - cy).overlay(r4, m).light(w4, h4).normal(0, 0, 1);
    }

    @Override public RenderPipeline pipeline() { return KPipelines.ROUNDED_BLUR; }
}
