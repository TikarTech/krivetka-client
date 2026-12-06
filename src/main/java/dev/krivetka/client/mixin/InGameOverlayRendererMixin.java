package dev.krivetka.client.mixin;

import dev.krivetka.client.module.world.UnderwaterVisionModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
public abstract class InGameOverlayRendererMixin {
    @Inject(method = "renderUnderwaterOverlay", at = @At("HEAD"), cancellable = true)
    private static void krivetka$water(MinecraftClient mc, MatrixStack m, VertexConsumerProvider v, CallbackInfo ci) {
        if (UnderwaterVisionModule.hideOverlay()) ci.cancel();
    }
    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
    private static void krivetka$fire(MatrixStack m, VertexConsumerProvider v, Sprite s, CallbackInfo ci) {
        if (UnderwaterVisionModule.hideFire()) ci.cancel();
    }
}
