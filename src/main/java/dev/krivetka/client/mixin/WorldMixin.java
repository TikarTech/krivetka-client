package dev.krivetka.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.krivetka.client.module.world.WeatherModule;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(World.class)
public abstract class WorldMixin {
    @ModifyReturnValue(method = "getRainGradient", at = @At("RETURN"))
    private float krivetka$rain(float original) {
        WeatherModule m = WeatherModule.INSTANCE;
        return m != null && m.isEnabled() && ((World) (Object) this).isClient() ? m.rain() : original;
    }
    @ModifyReturnValue(method = "getThunderGradient", at = @At("RETURN"))
    private float krivetka$thunder(float original) {
        WeatherModule m = WeatherModule.INSTANCE;
        return m != null && m.isEnabled() && ((World) (Object) this).isClient() ? m.thunder() : original;
    }
}
