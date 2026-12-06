package dev.krivetka.client.render.gui;

import dev.krivetka.client.render.KPipelines;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

/**
 * One SDF shape. The quad covers [qx0,qy0]-[qx1,qy1]; the shape is a rounded box centred at (cx,cy).
 * Colours are per corner (top-left, top-right, bottom-right, bottom-left) so gradients come for free.
 */
public record RoundRectState(Matrix3x2f pose, float qx0, float qy0, float qx1, float qy1,
                             float cx, float cy, float hw, float hh, float radius, int mode, float param,
                             int cTL, int cTR, int cBR, int cBL,
                             ScreenRect scissorArea, ScreenRect bounds) implements SimpleGuiElementRenderState {

    @Override public void setupVertices(VertexConsumer vc) {
        int r4 = Math.round(radius * 4), m = mode * 8192 + Math.min(8191, Math.round(param * 4));
        int w4 = Math.round(hw * 4), h4 = Math.round(hh * 4);
        put(vc, qx0, qy0, cTL, r4, m, w4, h4);
        put(vc, qx0, qy1, cBL, r4, m, w4, h4);
        put(vc, qx1, qy1, cBR, r4, m, w4, h4);
        put(vc, qx1, qy0, cTR, r4, m, w4, h4);
    }

    private void put(VertexConsumer vc, float x, float y, int color, int r4, int m, int w4, int h4) {
        vc.vertex(pose, x, y).color(color).texture(x - cx, y - cy).overlay(r4, m).light(w4, h4).normal(0, 0, 1);
    }

    @Override public RenderPipeline pipeline() { return KPipelines.ROUNDED; }
    @Override public TextureSetup textureSetup() { return TextureSetup.empty(); }
}
