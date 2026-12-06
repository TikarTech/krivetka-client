package dev.krivetka.client.mixin;

import dev.krivetka.client.module.ui.UiAnimationsModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {
    /* The transform wraps only Screen.render: Fabric draws HUD layers inside renderBackground (deferred subtitles),
       and tooltips (drawDeferredElements) must stay at the real mouse position. */
    @Inject(method = "renderWithTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;render(Lnet/minecraft/client/gui/DrawContext;IIF)V"))
    private void krivetka$animPre(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        UiAnimationsModule.preScreen((Screen) (Object) this, ctx);
    }

    @Inject(method = "renderWithTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawDeferredElements()V"))
    private void krivetka$animPost(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        UiAnimationsModule.postScreen((Screen) (Object) this, ctx);
    }

    /** Draws the in-game dim with an identity transform (so a scaling open animation never exposes edges) and fades it. */
    @Inject(method = "renderInGameBackground", at = @At("HEAD"), cancellable = true)
    private void krivetka$background(DrawContext ctx, CallbackInfo ci) {
        UiAnimationsModule m = UiAnimationsModule.INSTANCE;
        if (m == null || !m.isEnabled()) return;
        Screen s = (Screen) (Object) this;
        float a = m.backgroundAlpha(s);
        var mx = ctx.getMatrices();
        mx.pushMatrix();
        mx.identity();
        int top = Math.round(0xC0 * a), bottom = Math.round(0xD0 * a);
        ctx.fillGradient(0, 0, s.width, s.height, (top << 24) | 0x101010, (bottom << 24) | 0x101010);
        mx.popMatrix();
        ci.cancel();
    }

    // ---- interface scale (Theme > Menu scale) for KRIVETKA screens
    @ModifyVariable(method = "init(II)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int krivetka$initW(int w) { float f = dev.krivetka.client.gui.UiScale.factor((Screen) (Object) this); return f == 1f ? w : Math.round(w / f); }
    @ModifyVariable(method = "init(II)V", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int krivetka$initH(int h) { float f = dev.krivetka.client.gui.UiScale.factor((Screen) (Object) this); return f == 1f ? h : Math.round(h / f); }
    @ModifyVariable(method = "resize", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int krivetka$resizeW(int w) { float f = dev.krivetka.client.gui.UiScale.factor((Screen) (Object) this); return f == 1f ? w : Math.round(w / f); }
    @ModifyVariable(method = "resize", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int krivetka$resizeH(int h) { float f = dev.krivetka.client.gui.UiScale.factor((Screen) (Object) this); return f == 1f ? h : Math.round(h / f); }

    @Inject(method = "renderWithTooltip", at = @At("HEAD"))
    private void krivetka$scalePush(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        float f = dev.krivetka.client.gui.UiScale.factor((Screen) (Object) this);
        ctx.getMatrices().pushMatrix();
        if (f != 1f) ctx.getMatrices().scale(f, f);
    }
    @Inject(method = "renderWithTooltip", at = @At("RETURN"))
    private void krivetka$scalePop(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        ctx.getMatrices().popMatrix();
    }

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void krivetka$menuBackground(DrawContext ctx, int mx, int my, float delta, CallbackInfo ci) {
        Screen s = (Screen) (Object) this;
        if (dev.krivetka.client.module.ui.LoadingScreenModule.drawBackground(ctx, s) || dev.krivetka.client.module.ui.VanillaGuiModule.drawBackground(ctx, s)) ci.cancel();
    }
}
