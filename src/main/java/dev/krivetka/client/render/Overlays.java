package dev.krivetka.client.render;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** 2D overlays drawn on the HUD layer for world-anchored things (labels, numbers, arrows, vignettes). */
public final class Overlays {
    private Overlays() {}
    public interface Overlay { void renderOverlay(DrawContext ctx, float tickDelta, int sw, int sh); }
    private static final Set<String> FAILED = new HashSet<>();

    public static void render(DrawContext ctx, float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        Projection.update();
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        for (Module m : ModuleManager.all()) {
            if (!m.isEnabled() || !(m instanceof Overlay o)) continue;
            try { o.renderOverlay(ctx, td, sw, sh); }
            catch (Throwable t) { if (FAILED.add(m.id())) KrivetkaClient.LOG.error("Overlay {} failed", m.id(), t); }
        }
    }
}
