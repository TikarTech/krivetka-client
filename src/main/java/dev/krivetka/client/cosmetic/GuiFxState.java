package dev.krivetka.client.cosmetic;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

/** A batch of projected cosmetic quads (x, y, u, v per vertex + colours) drawn as one GUI element. */
public record GuiFxState(Matrix3x2f pose, float[] xyuv, int[] colors, int vertices, RenderPipeline pipeline, TextureSetup textureSetup,
                         ScreenRect scissorArea, ScreenRect bounds) implements SimpleGuiElementRenderState {
    @Override public void setupVertices(VertexConsumer vc) {
        for (int i = 0; i < vertices; i++) {
            int k = i * 4;
            vc.vertex(pose, xyuv[k], xyuv[k + 1]).texture(xyuv[k + 2], xyuv[k + 3]).color(colors[i]);
        }
    }
}
