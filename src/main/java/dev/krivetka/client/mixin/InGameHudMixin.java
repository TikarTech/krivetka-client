package dev.krivetka.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.krivetka.client.module.ui.UiAnimationsModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Shadow @Final private PlayerListHud playerListHud;
    @Unique private boolean krivetka$tabShown;

    @WrapOperation(method = "renderPlayerList", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/PlayerListHud;render(Lnet/minecraft/client/gui/DrawContext;ILnet/minecraft/scoreboard/Scoreboard;Lnet/minecraft/scoreboard/ScoreboardObjective;)V"))
    private void krivetka$tab(PlayerListHud hud, DrawContext ctx, int sw, Scoreboard sb, ScoreboardObjective obj, Operation<Void> op) {
        krivetka$tabShown = true;
        if (dev.krivetka.client.module.ui.TabModule.active()) {
            UiAnimationsModule am = UiAnimationsModule.INSTANCE;
            boolean anim = am != null && am.isEnabled() && am.tab.on();
            float p = anim ? am.tabProgress(true) : 1f;
            if (anim && p < 1f) am.beginTab(ctx, p, sw);
            try { dev.krivetka.client.module.ui.TabModule.INSTANCE.render(ctx, sw, sb, obj, (PlayerListHudAccessor) hud); } finally { if (anim && p < 1f) am.endTab(ctx); }
            return;
        }
        UiAnimationsModule m = UiAnimationsModule.INSTANCE;
        if (m == null || !m.isEnabled() || !m.tab.on()) { op.call(hud, ctx, sw, sb, obj); return; }
        float p = m.tabProgress(true);
        if (p >= 1f) { op.call(hud, ctx, sw, sb, obj); return; }
        m.beginTab(ctx, p, sw);
        try { op.call(hud, ctx, sw, sb, obj); } finally { m.endTab(ctx); }
    }

    /** Fade-out: keep drawing the list for a moment after the key is released. */
    @Inject(method = "renderPlayerList", at = @At("TAIL"))
    private void krivetka$tabOut(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci) {
        boolean shown = krivetka$tabShown;
        krivetka$tabShown = false;
        if (shown) return;
        UiAnimationsModule m = UiAnimationsModule.INSTANCE;
        if (m == null || !m.isEnabled() || !m.tab.on()) return;
        float p = m.tabProgress(false);
        if (p <= 0f) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        Scoreboard sb = mc.world.getScoreboard();
        ScoreboardObjective obj = sb.getObjectiveForSlot(ScoreboardDisplaySlot.LIST);
        ctx.createNewRootLayer();
        m.beginTab(ctx, p, ctx.getScaledWindowWidth());
        try {
            if (dev.krivetka.client.module.ui.TabModule.active()) dev.krivetka.client.module.ui.TabModule.INSTANCE.render(ctx, ctx.getScaledWindowWidth(), sb, obj, (PlayerListHudAccessor) playerListHud);
            else playerListHud.render(ctx, ctx.getScaledWindowWidth(), sb, obj);
        } finally { m.endTab(ctx); }
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void krivetka$hotbar(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci) {
        if (dev.krivetka.client.module.ui.CustomHotbarModule.active() && dev.krivetka.client.module.ui.CustomHotbarModule.INSTANCE.render(ctx)) ci.cancel();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void krivetka$crosshair(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci) {
        if (dev.krivetka.client.module.combat.CrosshairModule.replace(ctx)) ci.cancel();
    }

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", at = @At("HEAD"), cancellable = true)
    private void krivetka$scoreboard(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci) {
        var e = dev.krivetka.client.module.hud.ScoreboardElement.INSTANCE;
        if (e != null && e.replacesVanilla()) ci.cancel();
    }

    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void krivetka$effects(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci) {
        if (dev.krivetka.client.module.hud.EffectsElement.hidesVanilla()) ci.cancel();
    }

    @Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true)
    private void krivetka$portal(DrawContext ctx, float strength, CallbackInfo ci) {
        if (dev.krivetka.client.module.world.PortalFxModule.replace(ctx, strength)) ci.cancel();
    }

    @Inject(method = "renderBossBarHud", at = @At("HEAD"), cancellable = true)
    private void krivetka$bossbar(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci) {
        if (dev.krivetka.client.module.ui.BossBarModule.replace(ctx)) ci.cancel();
    }
}
