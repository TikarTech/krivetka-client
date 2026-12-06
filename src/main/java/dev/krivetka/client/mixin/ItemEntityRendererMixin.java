package dev.krivetka.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.krivetka.client.module.fx.ItemPhysicsModule;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
    private static final String RENDER = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V";

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"))
    private void krivetka$bob(MatrixStack ms, float x, float y, float z, Operation<Void> op, ItemEntityRenderState state, MatrixStack m2, OrderedRenderCommandQueue q, CameraRenderState cam) {
        if (!ItemPhysicsModule.active()) { op.call(ms, x, y, z); return; }
        var box = state.itemRenderState.getModelBoundingBox();
        boolean flat = box.getLengthZ() < 0.2;
        float ny = flat ? (float) (box.getLengthZ() / 2 + 0.01) : (float) (-box.minY + 0.005);
        op.call(ms, x, ny, z);
    }

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V"))
    private void krivetka$spin(MatrixStack ms, Quaternionfc q, Operation<Void> op, ItemEntityRenderState state, MatrixStack m2, OrderedRenderCommandQueue queue, CameraRenderState cam) {
        if (!ItemPhysicsModule.active()) { op.call(ms, q); return; }
        var box = state.itemRenderState.getModelBoundingBox();
        boolean flat = box.getLengthZ() < 0.2;
        Quaternionf r = new Quaternionf().rotationY(state.uniqueOffset * 2.1f);
        if (flat) r.rotateX((float) (Math.PI / 2));
        op.call(ms, r);
    }
}
