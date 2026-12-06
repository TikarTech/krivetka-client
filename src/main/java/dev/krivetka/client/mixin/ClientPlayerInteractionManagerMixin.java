package dev.krivetka.client.mixin;

import dev.krivetka.client.events.GameEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
    @Unique private BlockState krivetka$breaking;

    @Inject(method = "breakBlock", at = @At("HEAD"))
    private void krivetka$breakHead(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        krivetka$breaking = mc.world == null ? null : mc.world.getBlockState(pos);
    }

    @Inject(method = "breakBlock", at = @At("RETURN"))
    private void krivetka$breakReturn(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && krivetka$breaking != null && !krivetka$breaking.isAir()) GameEvents.blockBroken(pos.toImmutable(), krivetka$breaking);
        krivetka$breaking = null;
    }
}
