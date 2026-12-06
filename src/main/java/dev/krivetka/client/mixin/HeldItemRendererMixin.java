package dev.krivetka.client.mixin;

import dev.krivetka.client.module.animation.HandViewModule;
import dev.krivetka.client.module.animation.HoldMyItemsModule;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.krivetka.client.module.animation.SwingModule;
import net.minecraft.util.Arm;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    private static final String TARGET = "renderFirstPersonItem";

    @Inject(method = TARGET, at = @At("HEAD"))
    private void krivetka$push(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress,
                               ItemStack item, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.push();
        SwingModule.currentStack = item;
        HandViewModule m = HandViewModule.INSTANCE;
        if (m != null && m.isEnabled()) {
            boolean off = hand == Hand.OFF_HAND;
            float x = m.x.f() * (off && m.mirrorOffhand.on() ? -1 : 1);
            matrices.translate(x, m.y.f(), m.z.f());
            float s = m.scale.f();
            if (s != 1f) matrices.scale(s, s, s);
        }
        HoldMyItemsModule h = HoldMyItemsModule.INSTANCE;
        if (h != null && h.isEnabled()) h.apply(matrices, player, hand, tickProgress, swingProgress);
    }

    @Inject(method = TARGET, at = @At("RETURN"))
    private void krivetka$pop(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress,
                              ItemStack item, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        matrices.pop();
    }

    @ModifyVariable(method = TARGET, at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float krivetka$equip(float equipProgress) {
        HandViewModule m = HandViewModule.INSTANCE;
        if (m != null && m.isEnabled() && m.noEquip.on()) return 0f;
        HoldMyItemsModule h = HoldMyItemsModule.INSTANCE;
        return h != null && h.isEnabled() ? h.ease(equipProgress) : equipProgress;
    }

    @Inject(method = "swingArm", at = @At("HEAD"), cancellable = true)
    private void krivetka$swing(float swingProgress, MatrixStack matrices, int armSign, Arm arm, CallbackInfo ci) {
        SwingModule m = SwingModule.INSTANCE;
        if (m == null || !m.overrides(SwingModule.currentStack)) return;
        m.apply(matrices, swingProgress, armSign);
        ci.cancel();
    }
}
