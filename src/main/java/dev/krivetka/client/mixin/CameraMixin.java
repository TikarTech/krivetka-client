package dev.krivetka.client.mixin;

import dev.krivetka.client.render.camera.CameraOverride;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean thirdPerson;
    @Shadow protected abstract void setPos(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void krivetka$override(World area, Entity focused, boolean thirdPerson, boolean inverseView, float td, CallbackInfo ci) {
        if (!CameraOverride.active()) return;
        setRotation(CameraOverride.iyaw(td), CameraOverride.ipitch(td));
        setPos(CameraOverride.ix(td), CameraOverride.iy(td), CameraOverride.iz(td));
        this.thirdPerson = true; // render the player model
    }
}
