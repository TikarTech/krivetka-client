package dev.krivetka.client.mixin;

import dev.krivetka.client.module.integration.DynamicLightsModule;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dynamic Lights: raise the packed block light of terrain near moving light sources. */
@Mixin(WorldRenderer.class)
public abstract class DynamicLightsMixin {
    @Inject(method = "getLightmapCoordinates(Lnet/minecraft/client/render/WorldRenderer$BrightnessGetter;Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;)I", at = @At("RETURN"), cancellable = true)
    private static void krivetka$dynamicLight(WorldRenderer.BrightnessGetter getter, BlockRenderView world, BlockState state, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (!DynamicLightsModule.active()) return;
        int dyn = DynamicLightsModule.level(pos);
        if (dyn <= 0) return;
        int v = cir.getReturnValue();
        int block = (v >> 4) & 0xF;
        if (dyn > block) cir.setReturnValue((v & 0xFFFF0000) | (dyn << 4));
    }
}
