package dev.krivetka.client.mixin;

import dev.krivetka.client.module.inventory.ItemOverlayModule;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DrawContext.class)
public abstract class DrawContextMixin {
    @Inject(method = "drawItemBar", at = @At("HEAD"), cancellable = true)
    private void krivetka$bar(ItemStack stack, int x, int y, CallbackInfo ci) {
        if (ItemOverlayModule.drawBar((DrawContext) (Object) this, stack, x, y)) ci.cancel();
    }
    @Inject(method = "drawStackCount", at = @At("HEAD"), cancellable = true)
    private void krivetka$count(TextRenderer tr, ItemStack stack, int x, int y, String override, CallbackInfo ci) {
        if (ItemOverlayModule.drawCount((DrawContext) (Object) this, tr, stack, x, y, override)) ci.cancel();
    }
    @Inject(method = "drawCooldownProgress", at = @At("HEAD"), cancellable = true)
    private void krivetka$cooldown(ItemStack stack, int x, int y, CallbackInfo ci) {
        if (ItemOverlayModule.drawCooldown((DrawContext) (Object) this, stack, x, y)) ci.cancel();
    }
}
