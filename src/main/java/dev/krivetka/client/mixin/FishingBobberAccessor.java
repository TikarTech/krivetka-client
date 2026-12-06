package dev.krivetka.client.mixin;

import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.projectile.FishingBobberEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FishingBobberEntity.class)
public interface FishingBobberAccessor {
    @Accessor("CAUGHT_FISH") static TrackedData<Boolean> krivetka$caughtFish() { throw new AssertionError(); }
}
