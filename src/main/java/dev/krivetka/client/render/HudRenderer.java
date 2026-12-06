package dev.krivetka.client.render;

import dev.krivetka.client.gui.hud.HudEditorScreen;
import dev.krivetka.client.module.hud.HudModules;
import dev.krivetka.client.notification.Notifications;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

public final class HudRenderer {
    private HudRenderer() {}


    public static void render(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (dev.krivetka.client.ClientControl.destructed()) return;
        dev.krivetka.client.gui.Theme.refresh();
        if (mc.options.hudHidden) return;
        boolean editing = mc.currentScreen instanceof HudEditorScreen;
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        if (!editing) Overlays.render(ctx, tick.getTickProgress(true));
        if (!editing && !mc.getDebugHud().shouldShowDebugHud() && !dev.krivetka.client.module.ui.HudBlurModule.overlayActive()) HudModules.renderAll(ctx, sw, sh, false);
        dev.krivetka.client.module.ui.UiAnimationsModule.renderClosing(ctx, tick);
        if (mc.currentScreen == null) Notifications.render(ctx, sw, sh);
    }
}
