package dev.krivetka.client.mixin;

import dev.krivetka.client.module.chat.ChatModule;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Text krivetka$decorate(Text t) {
        if (!ChatModule.on()) return t;
        try { return ChatModule.INSTANCE.decorate(t); } catch (Throwable e) { return t; }
    }

    @Inject(method = "addVisibleMessage", at = @At("HEAD"), cancellable = true)
    private void krivetka$tabFilter(ChatHudLine line, CallbackInfo ci) {
        if (!ChatModule.accepts(line.content())) ci.cancel();
    }

    @ModifyConstant(method = {"addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V", "addVisibleMessage"}, constant = @Constant(intValue = 100), require = 0)
    private int krivetka$history(int v) { return ChatModule.on() && ChatModule.INSTANCE.longHistory.on() ? 1000 : v; }
}
