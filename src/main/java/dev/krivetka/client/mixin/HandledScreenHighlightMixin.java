package dev.krivetka.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom hovered-slot highlight (Block Highlight module, "Inventory item highlight"). */
@Mixin(HandledScreen.class)
public abstract class HandledScreenHighlightMixin {
    @Shadow protected Slot focusedSlot;

    @Inject(method = "drawSlotHighlightBack", at = @At("HEAD"), cancellable = true)
    private void krivetka$back(DrawContext ctx, CallbackInfo ci) {
        if (focusedSlot != null && focusedSlot.isEnabled() && dev.krivetka.client.module.world.BlockHighlightModule.slotHighlight(ctx, focusedSlot.x, focusedSlot.y, false)) ci.cancel();
    }

    @Inject(method = "drawSlotHighlightFront", at = @At("HEAD"), cancellable = true)
    private void krivetka$front(DrawContext ctx, CallbackInfo ci) {
        if (focusedSlot != null && focusedSlot.isEnabled() && dev.krivetka.client.module.world.BlockHighlightModule.slotHighlight(ctx, focusedSlot.x, focusedSlot.y, true)) ci.cancel();
    }
}
