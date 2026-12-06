package dev.krivetka.client.mixin;

import dev.krivetka.client.module.ui.VanillaGuiModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.SliderWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SliderWidget.class)
public abstract class SliderWidgetMixin {
    @Shadow protected double value;
    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void krivetka$slider(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        if (VanillaGuiModule.drawSlider(ctx, (SliderWidget) (Object) this, value)) ci.cancel();
    }
}
