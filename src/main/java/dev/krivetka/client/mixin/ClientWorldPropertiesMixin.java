package dev.krivetka.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.krivetka.client.module.world.TimeChangerModule;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientWorld.Properties.class)
public abstract class ClientWorldPropertiesMixin {
    @ModifyReturnValue(method = "getTimeOfDay", at = @At("RETURN"))
    private long krivetka$time(long original) {
        TimeChangerModule m = TimeChangerModule.INSTANCE;
        return m != null && m.isEnabled() ? m.timeOfDay(original) : original;
    }
}
