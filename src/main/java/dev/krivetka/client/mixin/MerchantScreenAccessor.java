package dev.krivetka.client.mixin;

import net.minecraft.client.gui.screen.ingame.MerchantScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MerchantScreen.class)
public interface MerchantScreenAccessor {
    @Accessor("selectedIndex") int krivetka$selected();
    @Accessor("selectedIndex") void krivetka$setSelected(int i);
    @Accessor("indexStartOffset") void krivetka$setOffset(int i);
    @Invoker("syncRecipeIndex") void krivetka$sync();
}
