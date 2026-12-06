package dev.krivetka.client.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;

/** World → GUI-space projection for 2D overlays (damage numbers, markers, bubbles, timers). */
public final class Projection {
    private Projection() {}

    /** Last FOV returned by GameRenderer.getFov (degrees), captured by a mixin. */
    public static float fov = 70f;
    private static final Matrix4f VIEW = new Matrix4f(), PROJ = new Matrix4f(), MVP = new Matrix4f();
    private static Vec3d camPos = Vec3d.ZERO;
    private static final Vector4f V = new Vector4f();

    /** Call once per HUD frame before projecting. */
    public static void update() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera cam = mc.gameRenderer.getCamera();
        camPos = cam.getCameraPos();
        VIEW.identity().rotation(new Quaternionf(cam.getRotation()).conjugate());
        PROJ.set(mc.gameRenderer.getBasicProjectionMatrix(fov));
        PROJ.mul(VIEW, MVP);
    }

    /** Returns {x, y, depth} in scaled GUI pixels, or null if behind the camera. */
    public static float[] project(double x, double y, double z) {
        MinecraftClient mc = MinecraftClient.getInstance();
        V.set((float) (x - camPos.x), (float) (y - camPos.y), (float) (z - camPos.z), 1f);
        MVP.transform(V);
        if (V.w <= 0.05f) return null;
        float nx = V.x / V.w, ny = V.y / V.w;
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        return new float[]{(nx + 1) * 0.5f * sw, (1 - ny) * 0.5f * sh, V.w};
    }

    public static float[] project(Vec3d p) { return project(p.x, p.y, p.z); }

    /** Screen-space direction angle (radians, 0 = up, clockwise) from the crosshair toward a world point. */
    public static float angleTo(double x, double y, double z) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera cam = mc.gameRenderer.getCamera();
        double dx = x - cam.getCameraPos().x, dz = z - cam.getCameraPos().z;
        double yawTo = Math.toDegrees(Math.atan2(-dx, dz));
        double rel = net.minecraft.util.math.MathHelper.wrapDegrees(yawTo - cam.getYaw());
        return (float) Math.toRadians(rel);
    }

    public static Vec3d camPos() { return camPos; }
}
