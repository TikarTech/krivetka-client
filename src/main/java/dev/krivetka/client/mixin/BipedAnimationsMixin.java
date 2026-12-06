package dev.krivetka.client.mixin;

import dev.krivetka.client.module.animation.BetterAnimationsModule;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Better Animations: extra third-person arm poses after vanilla posed the model. */
@Mixin(BipedEntityModel.class)
public abstract class BipedAnimationsMixin {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;

    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
    private void krivetka$animations(BipedEntityRenderState state, CallbackInfo ci) {
        BetterAnimationsModule.apply(state, head, rightArm, leftArm);
    }
}
