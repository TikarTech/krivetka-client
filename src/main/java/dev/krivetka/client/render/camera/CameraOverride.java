package dev.krivetka.client.render.camera;

import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Detached client camera used by Photo Mode (free camera) and Replay Camera (path playback).
 * The player entity is not moved: input goes to the camera, the server never sees camera movement.
 */
public final class CameraOverride {
    private CameraOverride() {}

    public enum Mode { NONE, FREE, PATH }
    public record Frame(double x, double y, double z, float yaw, float pitch) {}

    private static Mode mode = Mode.NONE;
    private static double x, y, z, px, py, pz;
    private static float yaw, pitch, pyaw, ppitch;
    private static float fovOverride = -1;
    // free cam
    public static double speed = 0.5;
    private static double vx, vy, vz;
    public static double smoothing = 0.6;
    // path
    private static List<Frame> path;
    private static double pathPos, pathSpeed = 1;
    private static boolean pathLoop;
    private static Runnable onPathEnd;
    // orbit around a point while playing a path (cinematic)
    public static double orbit;

    public static boolean active() { return mode != Mode.NONE; }
    public static boolean free() { return mode == Mode.FREE; }
    public static Mode mode() { return mode; }

    public static void startFree() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        var c = mc.gameRenderer.getCamera();
        Vec3d p = c.getCameraPos();
        x = px = p.x; y = py = p.y; z = pz = p.z;
        yaw = pyaw = c.getYaw(); pitch = ppitch = c.getPitch();
        vx = vy = vz = 0;
        mode = Mode.FREE;
    }

    public static void startPath(List<Frame> frames, double speedMul, boolean loop, Runnable end) {
        if (frames == null || frames.size() < 2) return;
        path = frames; pathPos = 0; pathSpeed = speedMul; pathLoop = loop; onPathEnd = end;
        Frame f = frames.get(0);
        x = px = f.x; y = py = f.y; z = pz = f.z; yaw = pyaw = f.yaw; pitch = ppitch = f.pitch;
        mode = Mode.PATH;
    }

    public static void stop() { mode = Mode.NONE; path = null; fovOverride = -1; }
    public static void setFov(float f) { fovOverride = f; }
    public static float fov(float vanilla) { return active() && fovOverride > 0 ? fovOverride : vanilla; }
    public static double pathProgress() { return path == null ? 0 : pathPos / Math.max(1, path.size() - 1); }

    /** Mouse look while free. */
    public static void look(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = MathHelper.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
    }

    /** Called every client tick. forward/strafe/up in -1..1 (free mode). */
    public static void tick(float forward, float strafe, float up, boolean fast) {
        px = x; py = y; pz = z; pyaw = yaw; ppitch = pitch;
        if (mode == Mode.FREE) {
            double sp = speed * (fast ? 2.5 : 1);
            double rad = Math.toRadians(yaw);
            double fx = -Math.sin(rad), fz = Math.cos(rad);
            double tx = (fx * forward + fz * -strafe * -1 * -1) , tz = (fz * forward - fx * strafe);
            // strafe to the right is +x in camera space: right = (-fz, fx)
            tx = fx * forward - fz * strafe; tz = fz * forward + fx * strafe;
            double ax = tx * sp, ay = up * sp, az = tz * sp;
            double k = Math.max(0.05, 1 - smoothing);
            vx += (ax - vx) * k; vy += (ay - vy) * k; vz += (az - vz) * k;
            x += vx; y += vy; z += vz;
        } else if (mode == Mode.PATH && path != null) {
            pathPos += pathSpeed;
            if (pathPos >= path.size() - 1) {
                if (pathLoop) pathPos = 0;
                else { Runnable r = onPathEnd; stop(); if (r != null) r.run(); return; }
            }
            int i = (int) pathPos; double t = pathPos - i;
            Frame a = path.get(i), b = path.get(Math.min(path.size() - 1, i + 1));
            x = MathHelper.lerp(t, a.x, b.x); y = MathHelper.lerp(t, a.y, b.y); z = MathHelper.lerp(t, a.z, b.z);
            yaw = a.yaw + MathHelper.wrapDegrees(b.yaw - a.yaw) * (float) t;
            pitch = MathHelper.lerp((float) t, a.pitch, b.pitch);
            if (orbit > 0) {
                double ang = Math.toRadians((System.currentTimeMillis() / 40.0) % 360);
                x += Math.cos(ang) * orbit; z += Math.sin(ang) * orbit; y += orbit * 0.4;
                yaw = (float) Math.toDegrees(Math.atan2(-(a.x - x), a.z - z));
                pitch = 20;
            }
        }
    }

    public static double ix(float td) { return MathHelper.lerp(td, px, x); }
    public static double iy(float td) { return MathHelper.lerp(td, py, y); }
    public static double iz(float td) { return MathHelper.lerp(td, pz, z); }
    public static float iyaw(float td) { return pyaw + MathHelper.wrapDegrees(yaw - pyaw) * td; }
    public static float ipitch(float td) { return MathHelper.lerp(td, ppitch, pitch); }
}
