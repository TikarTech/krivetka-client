package dev.krivetka.client.mixin;

import dev.krivetka.client.module.ui.LoadingScreenModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LevelLoadingScreen.class, MessageScreen.class})
public abstract class LoadingScreensMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void krivetka$bg(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        Screen s = (Screen) (Object) this;
        if (LoadingScreenModule.drawBackground(ctx, s)) ci.cancel();
    }
}
