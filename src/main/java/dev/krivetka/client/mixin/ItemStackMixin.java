package dev.krivetka.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.krivetka.client.module.item.GlintModule;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @ModifyReturnValue(method = "hasGlint", at = @At("RETURN"))
    private boolean krivetka$glint(boolean original) {
        GlintModule m = GlintModule.INSTANCE;
        if (m == null) return original;
        Boolean o = m.override();
        return o == null ? original : o;
    }
}
