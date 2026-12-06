package dev.krivetka.client.mixin;

import dev.krivetka.client.module.ui.VanillaGuiModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PressableWidget.class)
public abstract class PressableWidgetMixin {
    @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true)
    private void krivetka$button(DrawContext ctx, CallbackInfo ci) {
        if (VanillaGuiModule.drawButton(ctx, (ClickableWidget) (Object) this)) ci.cancel();
    }
}
