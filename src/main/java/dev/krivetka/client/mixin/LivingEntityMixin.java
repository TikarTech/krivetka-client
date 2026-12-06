package dev.krivetka.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.krivetka.client.module.animation.SwingModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.krivetka.client.module.fx.JumpCircleModule;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyReturnValue(method = "getHandSwingDuration", at = @At("RETURN"))
    private int krivetka$swing(int original) {
        SwingModule m = SwingModule.INSTANCE;
        if (m == null || !m.isEnabled()) return original;
        if ((Object) this != MinecraftClient.getInstance().player) return original;
        // Keep haste/mining fatigue scaling relative to vanilla's 6 ticks.
        return m.swingTicks(original);
    }

    @Inject(method = "onDamaged", at = @At("HEAD"))
    private void krivetka$damaged(net.minecraft.entity.damage.DamageSource source, CallbackInfo ci) {
        if ((Object) this == MinecraftClient.getInstance().player) { dev.krivetka.client.combat.DamageTracker.onDamaged(source); dev.krivetka.client.events.GameEvents.selfDamaged(source); }
    }

    @Inject(method = "jump", at = @At("TAIL"))
    private void krivetka$jump(CallbackInfo ci) {
        JumpCircleModule m = JumpCircleModule.INSTANCE;
        if (m != null && m.isEnabled() && (Object) this == MinecraftClient.getInstance().player) m.onJump((LivingEntity) (Object) this);
    }
}
