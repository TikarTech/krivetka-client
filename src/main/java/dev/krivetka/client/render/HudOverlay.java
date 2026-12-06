package dev.krivetka.client.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.mixin.GuiRendererAccessor;
import dev.krivetka.client.module.hud.HudModules;
import dev.krivetka.client.module.ui.HudBlurModule;
import dev.krivetka.client.render.post.PostFx;
import java.util.ArrayList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;

/**
 * Second GUI pass that draws HUD elements above the open screen. It runs after the vanilla GUI pass, so the
 * frame buffer already contains the menu: the blur captured here shows the inventory / chest / menu behind
 * each element instead of the world. Uses its own GuiRenderer (own vertex buffers) to stay independent.
 */
public final class HudOverlay {
    private HudOverlay() {}
    private static GuiRenderState state;
    private static GuiRenderer renderer;
    private static boolean failed;
    public static long frames;

    public static void afterGui(GuiRenderer main, GpuBufferSlice fog) {
        if (failed || !HudBlurModule.overlayActive()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        try {
            if (renderer == null) {
                GuiRendererAccessor a = (GuiRendererAccessor) main;
                state = new GuiRenderState();
                renderer = new GuiRenderer(state, a.krivetka$vertexConsumers(), a.krivetka$commandQueue(), a.krivetka$dispatcher(), new ArrayList<>(a.krivetka$special().values()));
            }
            PostFx.captureNow(mc.getFramebuffer());
            DrawContext ctx = new DrawContext(mc, state, -1, -1);
            int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
            HudModules.renderAll(ctx, sw, sh, false);
            renderer.render(fog);
            renderer.incrementFrame();
            frames++;
        } catch (Throwable t) {
            failed = true;
            KrivetkaClient.LOG.error("HUD over menus failed, disabled for this session", t);
        }
    }
}
