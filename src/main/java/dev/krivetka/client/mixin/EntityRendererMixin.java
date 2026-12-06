package dev.krivetka.client.mixin;

import dev.krivetka.client.module.player.EspModule;
import dev.krivetka.client.module.player.NametagsModule;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAttachmentType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {
    @Inject(method = "updateRenderState", at = @At("TAIL"))
    private void krivetka$visuals(T entity, S state, float tickProgress, CallbackInfo ci) {
        EspModule esp = EspModule.INSTANCE;
        if (esp != null && esp.isEnabled()) {
            int c = esp.colorFor(entity, state.squaredDistanceToCamera);
            if (c != 0) state.outlineColor = c;
        }
        dev.krivetka.client.module.fx.AttackRangeModule ar = dev.krivetka.client.module.fx.AttackRangeModule.INSTANCE;
        if (ar != null && ar.isEnabled()) {
            int c = ar.outlineFor(entity);
            if (c != 0) state.outlineColor = c;
        }
        NametagsModule tags = NametagsModule.INSTANCE;
        if (tags != null && tags.applies(entity, state.squaredDistanceToCamera)) {
            state.displayName = tags.build(entity, state.squaredDistanceToCamera);
            if (state.nameLabelPos == null) {
                state.nameLabelPos = entity.getAttachments().getPointNullable(EntityAttachmentType.NAME_TAG, 0, entity.getLerpedYaw(tickProgress));
            }
        }
    }
}
