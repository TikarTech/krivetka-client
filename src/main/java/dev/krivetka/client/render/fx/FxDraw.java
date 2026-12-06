package dev.krivetka.client.render.fx;

import dev.krivetka.client.render.KPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Low-level world drawing: camera-relative textured quads with per-vertex colour.
 * Usage per frame: {@link #setup}, then begin(texture) → emit quads → end().
 */
public final class FxDraw {
    private FxDraw() {}

    private static VertexConsumerProvider consumers;
    private static Matrix4f mat;
    private static Quaternionf camRot;
    private static Vec3d cam;
    private static RenderLayer layer;
    private static final Vector3f TMP = new Vector3f();
    /** Quads emitted this frame (diagnostics / tests). */
    public static int quadsThisFrame, quadsLastFrame;

    static void setup(VertexConsumerProvider c, Matrix4f m, Quaternionf rot, Vec3d camPos) {
        consumers = c; mat = m; camRot = rot; cam = camPos;
        quadsLastFrame = quadsThisFrame; quadsThisFrame = 0;
    }

    public static Vec3d cam() { return cam; }
    public static Quaternionf camRotation() { return camRot; }
    public static boolean ready() { return consumers != null && mat != null; }

    /** Begin a layer for any texture identifier (cosmetic canvases). */
    public static VertexConsumer begin(net.minecraft.util.Identifier texture, boolean additive) {
        if (layer != null) end();
        layer = KPipelines.fxTex(texture, additive);
        return consumers.getBuffer(layer);
    }

    /** Begin any prepared render layer. */
    public static VertexConsumer beginLayer(RenderLayer l) {
        if (layer != null) end();
        layer = l;
        return consumers.getBuffer(layer);
    }

    /** Skybox vertex (see shaders/core/ksky.vsh for the packing). */
    public static void skyVertex(VertexConsumer vc, float x, float y, float z, int color, float u, float v, int style, int c2, int lo, int hi, float op, float br, float hz) {
        vc.vertex(mat, x, y, z).color(color).texture(u, v).overlay(style, (short) c2).light(lo, hi).normal(op, Math.max(-1, Math.min(1, br)), hz);
        quadsThisFrame++;
    }

    /** Raw camera-relative vertex. */
    public static void vertex(VertexConsumer vc, float x, float y, float z, float u, float vv, int color) { vc.vertex(mat, x, y, z).texture(u, vv).color(color); }
    public static void countQuads(int n) { quadsThisFrame += n; }

    public static VertexConsumer begin(String texture, boolean additive) {
        layer = KPipelines.fx(texture, additive);
        return consumers.getBuffer(layer);
    }

    public static VertexConsumer begin(String texture, boolean additive, boolean xray) {
        if (layer != null) end();
        layer = KPipelines.fx(texture, additive, xray);
        return consumers.getBuffer(layer);
    }

    /** Axis-aligned box outline made of camera-facing lines. */
    public static void box(VertexConsumer vc, net.minecraft.util.math.Box b, float w, int color) {
        double x0 = b.minX, y0 = b.minY, z0 = b.minZ, x1 = b.maxX, y1 = b.maxY, z1 = b.maxZ;
        double[][] e = {{x0,y0,z0,x1,y0,z0},{x0,y0,z1,x1,y0,z1},{x0,y1,z0,x1,y1,z0},{x0,y1,z1,x1,y1,z1},
                {x0,y0,z0,x0,y0,z1},{x1,y0,z0,x1,y0,z1},{x0,y1,z0,x0,y1,z1},{x1,y1,z0,x1,y1,z1},
                {x0,y0,z0,x0,y1,z0},{x1,y0,z0,x1,y1,z0},{x0,y0,z1,x0,y1,z1},{x1,y0,z1,x1,y1,z1}};
        for (double[] l : e) line(vc, new Vec3d(l[0], l[1], l[2]), new Vec3d(l[3], l[4], l[5]), w, color, color);
    }

    /** Filled box faces. */
    public static void boxFill(VertexConsumer vc, net.minecraft.util.math.Box b, int color) {
        double x0 = b.minX, y0 = b.minY, z0 = b.minZ, x1 = b.maxX, y1 = b.maxY, z1 = b.maxZ;
        quad(vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, color, color, color, color, 0, 1);
        quad(vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, color, color, color, color, 0, 1);
        quad(vc, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, color, color, color, color, 0, 1);
        quad(vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, color, color, color, color, 0, 1);
        quad(vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, color, color, color, color, 0, 1);
        quad(vc, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, color, color, color, color, 0, 1);
    }

    public static void end() {
        if (consumers instanceof VertexConsumerProvider.Immediate imm && layer != null) imm.draw(layer);
        layer = null;
    }

    private static void v(VertexConsumer vc, float x, float y, float z, float u, float vv, int color) {
        vc.vertex(mat, x, y, z).texture(u, vv).color(color);
    }

    /** Camera-facing sprite. size = half extent in blocks, rot = roll in radians. */
    public static void billboard(VertexConsumer vc, double wx, double wy, double wz, float size, float rot, int color) {
        if ((color >>> 24) == 0 || size <= 0) return;
        float x = (float) (wx - cam.x), y = (float) (wy - cam.y), z = (float) (wz - cam.z);
        float c = (float) Math.cos(rot), s = (float) Math.sin(rot);
        corner(vc, x, y, z, 1, -1, c, s, size, 1, 1, color);
        corner(vc, x, y, z, 1, 1, c, s, size, 1, 0, color);
        corner(vc, x, y, z, -1, 1, c, s, size, 0, 0, color);
        corner(vc, x, y, z, -1, -1, c, s, size, 0, 1, color);
        quadsThisFrame++;
    }

    private static void corner(VertexConsumer vc, float x, float y, float z, float cx, float cy, float c, float s, float size, float u, float vv, int color) {
        TMP.set(cx * c - cy * s, cx * s + cy * c, 0).mul(size).rotate(camRot).add(x, y, z);
        v(vc, TMP.x, TMP.y, TMP.z, u, vv, color);
    }

    /** Horizontal (ground-aligned) sprite centred at the point, radius r, rotated around Y. */
    public static void flat(VertexConsumer vc, double wx, double wy, double wz, float r, float rot, int color) {
        if ((color >>> 24) == 0 || r <= 0) return;
        float x = (float) (wx - cam.x), y = (float) (wy - cam.y), z = (float) (wz - cam.z);
        float c = (float) Math.cos(rot) * r, s = (float) Math.sin(rot) * r;
        // corners (-1,-1) (1,-1) (1,1) (-1,1) rotated
        v(vc, x + (-c + s), y, z + (-s - c), 0, 0, color);
        v(vc, x + (c + s), y, z + (s - c), 1, 0, color);
        v(vc, x + (c - s), y, z + (s + c), 1, 1, color);
        v(vc, x + (-c - s), y, z + (-s + c), 0, 1, color);
        quadsThisFrame++;
    }

    /** Arbitrary quad in world coordinates with per-vertex colours and v-coordinates (u = 0..1 along a→b). */
    public static void quad(VertexConsumer vc, double ax, double ay, double az, double bx, double by, double bz,
                            double cx, double cy, double cz, double dx, double dy, double dz,
                            int ca, int cb, int cc, int cd, float u0, float u1) {
        if (((ca | cb | cc | cd) >>> 24) == 0) return;
        v(vc, (float) (ax - cam.x), (float) (ay - cam.y), (float) (az - cam.z), u0, 0, ca);
        v(vc, (float) (bx - cam.x), (float) (by - cam.y), (float) (bz - cam.z), u1, 0, cb);
        v(vc, (float) (cx - cam.x), (float) (cy - cam.y), (float) (cz - cam.z), u1, 1, cc);
        v(vc, (float) (dx - cam.x), (float) (dy - cam.y), (float) (dz - cam.z), u0, 1, cd);
        quadsThisFrame++;
    }

    /** Camera-facing line segment of half-width w (for glowing lines). */
    public static void line(VertexConsumer vc, Vec3d a, Vec3d b, float w, int ca, int cb) {
        double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
        // perpendicular = dir × (point - camera)
        double tx = (a.x + b.x) / 2 - cam.x, ty = (a.y + b.y) / 2 - cam.y, tz = (a.z + b.z) / 2 - cam.z;
        double px = dy * tz - dz * ty, py = dz * tx - dx * tz, pz = dx * ty - dy * tx;
        double len = Math.sqrt(px * px + py * py + pz * pz);
        if (len < 1e-6) return;
        px = px / len * w; py = py / len * w; pz = pz / len * w;
        quad(vc, a.x - px, a.y - py, a.z - pz, b.x - px, b.y - py, b.z - pz, b.x + px, b.y + py, b.z + pz, a.x + px, a.y + py, a.z + pz,
                ca, cb, cb, ca, 0, 1);
    }

    /**
     * Horizontal ring band made of segments (texture v runs inner→outer edge), so colours can flow around it.
     * colorAt receives 0..1 around the ring.
     */
    public static void ringBand(VertexConsumer vc, double x, double y, double z, float radius, float halfWidth, int segments, float rot,
                                java.util.function.IntUnaryOperator colorAt) {
        float rIn = Math.max(0, radius - halfWidth), rOut = radius + halfWidth;
        int prev = colorAt.applyAsInt(0);
        for (int i = 0; i < segments; i++) {
            double a0 = rot + i * Math.PI * 2 / segments, a1 = rot + (i + 1) * Math.PI * 2 / segments;
            int next = colorAt.applyAsInt((int) Math.round((i + 1) * 1000.0 / segments));
            double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);
            quad(vc, x + c0 * rIn, y, z + s0 * rIn, x + c1 * rIn, y, z + s1 * rIn, x + c1 * rOut, y, z + s1 * rOut, x + c0 * rOut, y, z + s0 * rOut,
                    prev, next, next, prev, 0, 1);
            prev = next;
        }
    }

    /** Vertical cylinder band (wall) from y0 to y1 around a point; colours top/bottom per segment. */
    public static void wall(VertexConsumer vc, double x, double y0, double y1, double z, float radius, int segments, float rot,
                            java.util.function.IntUnaryOperator colorAt, float bottomAlpha) {
        int prev = colorAt.applyAsInt(0);
        for (int i = 0; i < segments; i++) {
            double a0 = rot + i * Math.PI * 2 / segments, a1 = rot + (i + 1) * Math.PI * 2 / segments;
            int next = colorAt.applyAsInt((int) Math.round((i + 1) * 1000.0 / segments));
            double c0 = Math.cos(a0) * radius, s0 = Math.sin(a0) * radius, c1 = Math.cos(a1) * radius, s1 = Math.sin(a1) * radius;
            quad(vc, x + c0, y0, z + s0, x + c1, y0, z + s1, x + c1, y1, z + s1, x + c0, y1, z + s0,
                    prev, next, dev.krivetka.client.util.ColorUtil.mulAlpha(next, bottomAlpha), dev.krivetka.client.util.ColorUtil.mulAlpha(prev, bottomAlpha), 0, 1);
            prev = next;
        }
    }
}
