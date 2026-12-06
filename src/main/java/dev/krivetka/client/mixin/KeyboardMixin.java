package dev.krivetka.client.mixin;

import dev.krivetka.client.keybind.KeybindManager;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public abstract class KeyboardMixin {
    @Shadow @Final private MinecraftClient client;

    /** Feeds raw key events to the module keybind system before vanilla handles them. */
    @Inject(method = "onKey", at = @At("HEAD"))
    private void krivetka$onKey(long window, int action, KeyInput input, CallbackInfo ci) {
        if (client.getWindow() != null && window == client.getWindow().getHandle())
            KeybindManager.onKey(client, input.key(), action);
    }
}
