package dev.krivetka.client.mixin;

import dev.krivetka.client.render.font.FontReplacer;
import net.minecraft.client.font.FontManager;
import net.minecraft.client.font.FontStorage;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FontManager.class)
public abstract class FontManagerMixin {
    /** Serves the replacement storage for minecraft:default when the Custom Font module is on. */
    @Inject(method = "getStorageInternal", at = @At("HEAD"), cancellable = true)
    private void krivetka$replaceDefault(Identifier id, CallbackInfoReturnable<FontStorage> cir) {
        FontStorage s = FontReplacer.storageFor((FontManager) (Object) this, id);
        if (s == null) s = dev.krivetka.client.render.font.UiFonts.storageFor((FontManager) (Object) this, id);
        if (s != null) cir.setReturnValue(s);
    }

    /** Vanilla fonts are about to be closed and rebuilt: drop our storage that references them. */
    @Inject(method = "reload(Lnet/minecraft/client/font/FontManager$ProviderIndex;Lnet/minecraft/util/profiler/Profiler;)V", at = @At("HEAD"))
    private void krivetka$reload(CallbackInfo ci) { FontReplacer.invalidate(); dev.krivetka.client.render.font.UiFonts.invalidate(); }

    @Inject(method = "setActiveFilters", at = @At("TAIL"))
    private void krivetka$filters(CallbackInfo ci) { FontReplacer.invalidate(); dev.krivetka.client.render.font.UiFonts.invalidate(); }
}
