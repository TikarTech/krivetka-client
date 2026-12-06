package dev.krivetka.client.mixin;

import java.util.Map;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.RenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiRenderer.class)
public interface GuiRendererAccessor {
    @Accessor("vertexConsumers") VertexConsumerProvider.Immediate krivetka$vertexConsumers();
    @Accessor("commandQueue") OrderedRenderCommandQueue krivetka$commandQueue();
    @Accessor("dispatcher") RenderDispatcher krivetka$dispatcher();
    @Accessor("specialElementRenderers") Map<Class<?>, SpecialGuiElementRenderer<?>> krivetka$special();
}
