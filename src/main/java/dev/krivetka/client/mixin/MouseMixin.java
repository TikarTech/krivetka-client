package dev.krivetka.client.mixin;

import dev.krivetka.client.module.animation.ZoomModule;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(Mouse.class)
public abstract class MouseMixin {
    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void krivetka$zoomScroll(long window, double h, double v, CallbackInfo ci) {
        ZoomModule z = ZoomModule.INSTANCE;
        if (z != null && z.onScroll(v)) ci.cancel();
    }

    @ModifyArgs(method = "updateMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"))
    private void krivetka$zoomSensitivity(Args args) {
        if (dev.krivetka.client.render.camera.CameraOverride.free()) {
            dev.krivetka.client.render.camera.CameraOverride.look((double) args.get(0), (double) args.get(1));
            args.set(0, 0.0); args.set(1, 0.0);
            return;
        }
        ZoomModule z = ZoomModule.INSTANCE;
        if (z == null) return;
        double f = z.sensitivityFactor();
        if (f == 1) return;
        args.set(0, (double) args.get(0) * f);
        args.set(1, (double) args.get(1) * f);
    }

    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void krivetka$clicks(long window, net.minecraft.client.input.MouseInput input, int action, CallbackInfo ci) {
        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        if (action == org.lwjgl.glfw.GLFW.GLFW_PRESS && mc.currentScreen == null && mc.player != null) dev.krivetka.client.util.InputStats.click(input.button());
    }

    @Inject(method = "scaleX", at = @At("RETURN"), cancellable = true)
    private static void krivetka$uiScaleX(net.minecraft.client.util.Window w, double x, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Double> cir) {
        float f = dev.krivetka.client.gui.UiScale.current();
        if (f != 1f) cir.setReturnValue(cir.getReturnValue() / f);
    }
    @Inject(method = "scaleY", at = @At("RETURN"), cancellable = true)
    private static void krivetka$uiScaleY(net.minecraft.client.util.Window w, double y, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Double> cir) {
        float f = dev.krivetka.client.gui.UiScale.current();
        if (f != 1f) cir.setReturnValue(cir.getReturnValue() / f);
    }
}
