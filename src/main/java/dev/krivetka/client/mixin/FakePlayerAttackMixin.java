package dev.krivetka.client.mixin;

import dev.krivetka.client.module.utility.FakePlayerModule;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hits and interactions with the client-only Fake Player never produce packets: they are handled locally. */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class FakePlayerAttackMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"), cancellable = true)
    private void krivetka$fakeAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (!FakePlayerModule.isFake(target)) return;
        ci.cancel();
        if (player instanceof ClientPlayerEntity me && FakePlayerModule.INSTANCE != null) FakePlayerModule.INSTANCE.attack(me, target);
    }

    @Inject(method = "interactEntity", at = @At("HEAD"), cancellable = true)
    private void krivetka$fakeInteract(PlayerEntity player, Entity target, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (FakePlayerModule.isFake(target)) cir.setReturnValue(ActionResult.PASS);
    }

    @Inject(method = "interactEntityAtLocation", at = @At("HEAD"), cancellable = true)
    private void krivetka$fakeInteractAt(PlayerEntity player, Entity target, net.minecraft.util.hit.EntityHitResult hit, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (FakePlayerModule.isFake(target)) cir.setReturnValue(ActionResult.PASS);
    }
}
