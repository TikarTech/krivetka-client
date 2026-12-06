package dev.krivetka.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.krivetka.client.module.animation.CameraBobModule;
import dev.krivetka.client.module.animation.ZoomModule;
import dev.krivetka.client.module.player.NoHurtCamModule;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.krivetka.client.render.post.PostFx;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @ModifyArg(method = "bobView", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"), index = 0)
    private float krivetka$bobX(float v) { return v * bob(); }
    @ModifyArg(method = "bobView", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"), index = 1)
    private float krivetka$bobY(float v) { return v * bob(); }
    @ModifyArg(method = "bobView", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/RotationAxis;rotationDegrees(F)Lorg/joml/Quaternionf;"), index = 0)
    private float krivetka$bobTilt(float v) {
        CameraBobModule m = CameraBobModule.INSTANCE;
        return m != null && m.isEnabled() ? v * m.tilt.f() / 100f : v;
    }
    private static float bob() {
        CameraBobModule m = CameraBobModule.INSTANCE;
        return m != null && m.isEnabled() ? m.intensity.f() / 100f : 1f;
    }

    @ModifyArg(method = "tiltViewWhenHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/RotationAxis;rotationDegrees(F)Lorg/joml/Quaternionf;"), index = 0)
    private float krivetka$hurt(float v) {
        NoHurtCamModule m = NoHurtCamModule.INSTANCE;
        return m != null && m.isEnabled() ? m.apply(v) : v;
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void krivetka$zoom(net.minecraft.client.render.Camera camera, float tickDelta, boolean changingFov, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> cir) {
        float f = cir.getReturnValueF();
        if (changingFov) f = dev.krivetka.client.module.render.CameraControllerModule.applyFov(f);
        ZoomModule z = ZoomModule.INSTANCE;
        if (z != null) f = z.applyFov(f);
        if (changingFov) { f = dev.krivetka.client.render.camera.CameraOverride.fov(f); dev.krivetka.client.render.Projection.fov = f; }
        cir.setReturnValue(f);
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/fog/FogRenderer;rotate()V"))
    private void krivetka$afterWorld(net.minecraft.client.render.RenderTickCounter tick, boolean tickWorld, CallbackInfo ci) {
        try { PostFx.afterWorld(); } catch (Throwable t) { PostFx.fail(t); }
    }

    @Inject(method = "renderWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;renderHand(FZLorg/joml/Matrix4f;)V"))
    private void krivetka$handBefore(net.minecraft.client.render.RenderTickCounter tick, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        dev.krivetka.client.render.post.HandFx.beforeHand();
    }

    @Inject(method = "renderWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;draw()V", shift = At.Shift.AFTER))
    private void krivetka$handAfter(net.minecraft.client.render.RenderTickCounter tick, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        dev.krivetka.client.render.post.HandFx.afterHand();
    }

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void krivetka$hand(float td, boolean b, org.joml.Matrix4f m, CallbackInfo ci) {
        if (dev.krivetka.client.render.camera.CameraOverride.active()) ci.cancel();
    }

    @Inject(method = "showFloatingItem", at = @At("HEAD"), cancellable = true)
    private void krivetka$floatingTotem(net.minecraft.item.ItemStack stack, CallbackInfo ci) {
        var t = dev.krivetka.client.module.combat.TotemPopModule.INSTANCE;
        if (t != null && t.hidesFloating() && stack.isOf(net.minecraft.item.Items.TOTEM_OF_UNDYING)) ci.cancel();
    }

    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
    private void krivetka$hudOverMenus(net.minecraft.client.gui.render.GuiRenderer gui, com.mojang.blaze3d.buffers.GpuBufferSlice fog, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> op) {
        op.call(gui, fog);
        dev.krivetka.client.render.HudOverlay.afterGui(gui, fog);
    }
}
