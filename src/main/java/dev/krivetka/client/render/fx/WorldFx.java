package dev.krivetka.client.render.fx;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;

import java.util.HashSet;
import java.util.Set;

/** Hooks the custom effect renderers into world rendering and drives the particle engine. */
public final class WorldFx {
    private WorldFx() {}

    /** Implemented by modules that draw in the world. Called only while the module is enabled. */
    public interface Renderer { void renderWorld(float tickDelta); }

    private static final Set<String> FAILED = new HashSet<>();
    /** Frames rendered (tests). */
    public static long frames;
    public static int failures() { return FAILED.size(); }

    public static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(WorldFx::render);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.world == null) { FxParticles.clear(); return; }
            if (!mc.isPaused()) FxParticles.tick(mc.world);
        });
    }

    private static void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        Camera cam = mc.gameRenderer.getCamera();
        FxDraw.setup(ctx.consumers(), ctx.matrices().peek().getPositionMatrix(), cam.getRotation(), cam.getCameraPos());
        float td = mc.getRenderTickCounter().getTickProgress(true);
        frames++;
        for (Module m : ModuleManager.all()) {
            if (m.isEnabled() && m instanceof Renderer r) {
                try { r.renderWorld(td); }
                catch (Throwable t) {
                    FxDraw.end();
                    if (FAILED.add(m.id())) KrivetkaClient.LOG.error("World effect {} failed", m.id(), t);
                }
            }
        }
        try { FxParticles.render(td); }
        catch (Throwable t) { FxDraw.end(); if (FAILED.add("particles")) KrivetkaClient.LOG.error("Particle render failed", t); }
    }
}
