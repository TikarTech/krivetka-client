package dev.krivetka.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.krivetka.client.module.world.FullbrightModule;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(LightmapTextureManager.class)
public abstract class LightmapTextureManagerMixin {
    @ModifyExpressionValue(method = "update",
            slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/GameOptions;getGamma()Lnet/minecraft/client/option/SimpleOption;")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;", ordinal = 0))
    private Object krivetka$gamma(Object original) {
        FullbrightModule m = FullbrightModule.INSTANCE;
        return m != null && m.isEnabled() ? Double.valueOf(m.gamma()) : original;
    }
}
