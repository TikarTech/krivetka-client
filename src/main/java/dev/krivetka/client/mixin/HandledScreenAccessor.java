package dev.krivetka.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("x") int krivetka$x();
    @Accessor("y") int krivetka$y();
    @Accessor("backgroundWidth") int krivetka$bgW();
    @Accessor("backgroundHeight") int krivetka$bgH();
    @Invoker("drawBackground") void krivetka$drawBackground(DrawContext ctx, float delta, int mx, int my);
}
