package dev.krivetka.client.mixin;

import dev.krivetka.client.module.integration.EntityCullingModule;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Entity Culling: veto rendering of entities hidden behind blocks. */
@Mixin(EntityRenderManager.class)
public abstract class EntityCullingMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private void krivetka$cull(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        EntityCullingModule m = EntityCullingModule.INSTANCE;
        if (m == null || !m.isEnabled()) return;
        if (m.hide(entity, x, y, z)) cir.setReturnValue(false);
    }
}
