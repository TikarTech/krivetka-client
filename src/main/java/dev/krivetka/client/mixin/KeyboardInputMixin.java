package dev.krivetka.client.mixin;

import dev.krivetka.client.render.camera.CameraOverride;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a detached camera is active the player stands still; movement keys fly the camera instead. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void krivetka$freecam(CallbackInfo ci) {
        if (!CameraOverride.active()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        PlayerInput in = this.playerInput;
        float f = (in.forward() ? 1 : 0) - (in.backward() ? 1 : 0);
        float s = (in.right() ? 1 : 0) - (in.left() ? 1 : 0);
        float u = (in.jump() ? 1 : 0) - (in.sneak() ? 1 : 0);
        CameraOverride.tick(f, s, u, in.sprint() || mc.options.sprintKey.isPressed());
        this.playerInput = PlayerInput.DEFAULT;
        this.movementVector = Vec2f.ZERO;
    }
}
