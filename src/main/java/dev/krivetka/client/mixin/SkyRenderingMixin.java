package dev.krivetka.client.mixin;

import dev.krivetka.client.module.world.SkyboxModule;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRendering.class)
public abstract class SkyRenderingMixin {
    @Inject(method = "updateRenderState", at = @At("TAIL"))
    private void krivetka$state(ClientWorld world, float td, Camera cam, SkyRenderState st, CallbackInfo ci) { SkyboxModule.modify(st); }

    @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
    private void krivetka$sun(float a, MatrixStack m, CallbackInfo ci) { if (SkyboxModule.hideSun()) ci.cancel(); }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void krivetka$moon(MoonPhase p, float a, MatrixStack m, CallbackInfo ci) { if (SkyboxModule.hideMoon()) ci.cancel(); }
}
