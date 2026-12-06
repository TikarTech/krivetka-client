package dev.krivetka.client.cosmetic;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.render.KPipelines;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * GUI canvas: projects cosmetics (model space, player at the origin facing the viewer at yaw 0) onto the screen with the
 * same transform the inventory-style entity preview uses, depth-sorts the quads and splits them into "behind" / "in front
 * of" the player model. Also simulates a small demo (walking, jumps, hits) so previews show animated effects.
 */
public final class GuiCanvas extends Canvas {
    private static final class GQ {
        final float[] xyuv = new float[16]; final int[] col = new int[4];
        String tex; boolean add; float depth;
    }

    private final List<GQ> buf = new ArrayList<>();
    private final Map<String, Ctx.State> states = new HashMap<>();
    private final Ctx ctx = new Ctx();
    public final Frame frame = new Frame();
    private Quaternionf rot = new Quaternionf();
    private Quaternionf inv = new Quaternionf();
    private float cx, cy, scale;
    private Vec3d focus = Vec3d.ZERO, right = new Vec3d(-1, 0, 0), up = UP, viewDir = new Vec3d(0, 0, 1);
    private final long t0 = System.nanoTime();
    private double tickAcc, lastNow = -1;
    private float frac;
    public boolean demoMove, demoSwing;
    public float mannequinAlpha = 1f;
    public long lastUsed;

    public GuiCanvas() { particleCap = 400; frame.gui = true; frame.self = true; frame.key = this; }

    @Override public double now() { return (System.nanoTime() - t0) / 1e9; }
    @Override public boolean gui() { return true; }
    @Override public Vec3d view(Vec3d at) { return viewDir; }
    @Override public Vec3d camRight() { return right; }
    @Override public Vec3d camUp() { return up; }

    public Quaternionf rotation() { return new Quaternionf(rot); }

    /** Projection: centre (screen), pixels per block, yaw / tilt in radians, model-space point that maps to the centre. */
    public void setup(float cx, float cy, float scale, float yaw, float tilt, Vec3d focus) {
        this.cx = cx; this.cy = cy; this.scale = scale; this.focus = focus;
        rot = new Quaternionf().rotateZ((float) Math.PI).rotateX(tilt).rotateY(yaw);
        inv = new Quaternionf(rot).conjugate();
        right = v(inv.transform(new Vector3f(1, 0, 0)));
        up = v(inv.transform(new Vector3f(0, -1, 0)));
        viewDir = v(inv.transform(new Vector3f(0, 0, 1)));
    }
    private static Vec3d v(Vector3f f) { return new Vec3d(f.x, f.y, f.z); }

    /** Translation vector for DrawContext.addEntity so the real model lines up with the projection. */
    public Vector3f entityTranslation() {
        Vector3f t = rot.transform(new Vector3f((float) focus.x, (float) focus.y, (float) focus.z));
        return t.negate();
    }

    @Override public void quad(String tex, boolean add, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int ca, int cb, int cc, int cd, float u0, float v0, float u1, float v1) {
        if (((ca | cb | cc | cd) >>> 24) == 0) return;
        GQ q = new GQ();
        q.tex = tex; q.add = add;
        float dz = put(q, 0, a, u0, v0) + put(q, 1, b, u1, v0) + put(q, 2, c, u1, v1) + put(q, 3, d, u0, v1);
        q.depth = dz / 4;
        q.col[0] = ca; q.col[1] = cb; q.col[2] = cc; q.col[3] = cd;
        buf.add(q);
        quads++;
    }

    private final Vector3f tmp = new Vector3f();
    private float put(GQ q, int i, Vec3d p, float u, float v) {
        tmp.set((float) (p.x - focus.x), (float) (p.y - focus.y), (float) (p.z - focus.z));
        rot.transform(tmp);
        q.xyuv[i * 4] = cx + tmp.x * scale; q.xyuv[i * 4 + 1] = cy + tmp.y * scale; q.xyuv[i * 4 + 2] = u; q.xyuv[i * 4 + 3] = v;
        return tmp.z;
    }

    // ------------------------------------------------------------------ demo simulation + drawing

    /**
     * Simulates and draws the given loadout. entity = real player render state (or null for the built-in mannequin).
     * Must be called with the preview rectangle scissored.
     */
    public void render(DrawContext dc, List<Loadout.Entry> entries, EntityRenderState entity, float entityScale, int x1, int y1, int x2, int y2) {
        lastUsed = System.currentTimeMillis();
        lastQuads = quads; quads = 0;
        buf.clear();
        double now = now();
        boolean move = demoMove, swing = demoSwing;
        for (Loadout.Entry e : entries) { if (e.def.demoMove) move = true; if (e.def.demoHit || e.def.cat == CosmeticDef.Cat.HAND) swing = true; }
        // frame
        Frame f = frame;
        f.pos = Vec3d.ZERO; f.setBody(180); f.sneak = false; f.glide = false; f.swim = false; f.setHead(180, 0);
        f.moving = move; f.sprint = move; f.speed = move ? 0.22 : 0; f.ground = true; f.item = true; f.mannequin = entity == null;
        double sp = now % 1.6;
        f.swing = swing && sp < 0.3 ? (float) (sp / 0.3) : 0;
        if (move) {
            List<Vec3d> h = new ArrayList<>(32);
            for (int k = 0; k < 30; k++) h.add(new Vec3d(Math.sin(now * 2.2 - k * 0.35) * 0.12, 0, 0.0 + k * 0.22));
            f.history = h;
        } else f.history = List.of();
        // ticks
        if (lastNow < 0) lastNow = now;
        tickAcc += Math.min(0.5, now - lastNow) * 20;
        lastNow = now;
        int steps = 0;
        while (tickAcc >= 1 && steps < 6) {
            tickAcc -= 1; steps++;
            for (Loadout.Entry e : entries) {
                if (!e.visible) continue;
                Ctx x = bind(e, now);
                try {
                    x.d.fx.tick(x);
                    autoEvents(x, now);
                } catch (Throwable t) { report(e, t); }
            }
            tickParticles(move ? new Vec3d(0, 0, 0.22) : null);
        }
        if (steps >= 6) tickAcc = 0;
        frac = (float) Math.min(1, tickAcc);
        for (Loadout.Entry e : entries) {
            if (!e.visible) continue;
            Ctx x = bind(e, now);
            try { x.d.fx.draw(x); } catch (Throwable t) { report(e, t); }
        }
        renderPulses();
        renderParticles(frac);
        if (entity == null) mannequin(f);
        flush(dc, entity, entityScale, x1, y1, x2, y2);
    }

    private static final java.util.Set<String> REPORTED = new java.util.HashSet<>();
    private static void report(Loadout.Entry e, Throwable t) { if (REPORTED.add(e.def.id)) KrivetkaClient.LOG.error("Cosmetic preview {} failed", e.def.id, t); }

    private Ctx bind(Loadout.Entry e, double now) {
        Ctx x = ctx;
        x.c = this; x.f = frame; x.p = e.params; x.d = e.def; x.time = now; x.lite = lite;
        x.s = states.computeIfAbsent(e.def.id, k -> new Ctx.State());
        return x;
    }

    private void autoEvents(Ctx x, double now) {
        CosmeticDef d = x.d;
        if (!(d.demoJump || d.demoSpawn || d.demoHit)) return;
        if (x.s.nextAuto == 0) x.s.nextAuto = now + 0.3;
        if (now < x.s.nextAuto) return;
        if (d.demoJump) {
            if (x.s.counter % 2 == 0) { d.fx.event(x, CosmeticDef.Ev.JUMP, frame.at(0, 0.02, 0)); x.s.nextAuto = now + 0.55; }
            else { d.fx.event(x, CosmeticDef.Ev.LAND, frame.at(0, 0.02, 0)); x.s.nextAuto = now + 1.4; }
        } else if (d.demoSpawn) {
            d.fx.event(x, x.s.counter % 2 == 0 ? CosmeticDef.Ev.SPAWN : CosmeticDef.Ev.DESPAWN, frame.at(0, 0, 0));
            x.s.nextAuto = now + 1.7;
        } else {
            d.fx.event(x, CosmeticDef.Ev.HIT, frame.at(0, 1.15, 0.9));
            x.s.nextAuto = now + 1.6;
        }
        x.s.counter++;
    }

    /** Built-in neutral player model (used in thumbnails and when no world is loaded). */
    private void mannequin(Frame f) {
        if (mannequinAlpha <= 0) return;
        int a = Math.round(255 * mannequinAlpha);
        int skin = (a << 24) | 0x7F8799, shirt = (a << 24) | 0x4C5568, legs = (a << 24) | 0x394052, head = (a << 24) | 0x9AA2B2;
        Vec3d X = f.r, Y = f.u, Z = f.f;
        box(f.at(0, 1.125, 0), X.multiply(0.25), Y.multiply(0.375), Z.multiply(0.125), shirt);
        double sw = Math.sin(now() * 4) * (demoMove ? 0.5 : 0.06);
        for (int s = -1; s <= 1; s += 2) {
            double aa = sw * s;
            Vec3d armDir = Y.multiply(-Math.cos(aa)).add(Z.multiply(Math.sin(aa))), armZ = Y.multiply(Math.sin(aa)).add(Z.multiply(Math.cos(aa)));
            Vec3d sh = f.at(s * 0.375, 1.375, 0);
            box(sh.add(armDir.multiply(0.3125)), X.multiply(0.125), armDir.multiply(0.375), armZ.multiply(0.125), skin);
            double la = -sw * s;
            Vec3d legDir = Y.multiply(-Math.cos(la)).add(Z.multiply(Math.sin(la))), legZ = Y.multiply(Math.sin(la)).add(Z.multiply(Math.cos(la)));
            Vec3d hip = f.at(s * 0.125, 0.75, 0);
            box(hip.add(legDir.multiply(0.375)), X.multiply(0.125), legDir.multiply(0.375), legZ.multiply(0.125), legs);
        }
        box(f.head(0, 0.25, 0), f.hr.multiply(0.25), f.hu.multiply(0.25), f.hf.multiply(0.25), head);
        // face hint
        Vec3d fc = f.head(0, 0.22, 0.252);
        if (facing(fc, f.hf)) {
            int eye = (a << 24) | 0x2A2F3A;
            plane("white", false, f.head(-0.125, 0.22, 0.253), f.hr.multiply(0.04), f.hu.multiply(0.03), eye);
            plane("white", false, f.head(0.125, 0.22, 0.253), f.hr.multiply(0.04), f.hu.multiply(0.03), eye);
        }
    }

    private void flush(DrawContext dc, EntityRenderState entity, float entityScale, int x1, int y1, int x2, int y2) {
        buf.sort((p, q) -> Float.compare(q.depth, p.depth));
        if (entity == null) { emit(dc, 0, buf.size()); return; }
        int split = 0;
        while (split < buf.size() && buf.get(split).depth > 0) split++;
        emit(dc, 0, split);
        dc.createNewRootLayer();
        Quaternionf cam = new Quaternionf().rotateX(0);
        dc.addEntity(entity, entityScale, entityTranslation(), new Quaternionf(rot), cam, x1, y1, x2, y2);
        dc.createNewRootLayer();
        emit(dc, split, buf.size());
    }

    private void emit(DrawContext dc, int from, int to) {
        if (from >= to) return;
        Matrix3x2f pose = new Matrix3x2f(dc.getMatrices());
        ScreenRect scissor = dc.scissorStack.peekLast();
        int i = from;
        while (i < to) {
            GQ first = buf.get(i);
            int j = i;
            while (j < to && buf.get(j).add == first.add && buf.get(j).tex.equals(first.tex) && j - i < 4000) j++;
            int n = j - i;
            float[] xyuv = new float[n * 16];
            int[] cols = new int[n * 4];
            float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            for (int k = 0; k < n; k++) {
                GQ q = buf.get(i + k);
                System.arraycopy(q.xyuv, 0, xyuv, k * 16, 16);
                System.arraycopy(q.col, 0, cols, k * 4, 4);
                for (int v = 0; v < 4; v++) {
                    float x = q.xyuv[v * 4], y = q.xyuv[v * 4 + 1];
                    if (x < minX) minX = x; if (x > maxX) maxX = x; if (y < minY) minY = y; if (y > maxY) maxY = y;
                }
            }
            TextureSetup ts = texture(first.tex);
            if (ts != null && maxX > minX - 1) {
                int bx = (int) Math.floor(minX), by = (int) Math.floor(minY);
                ScreenRect bounds = new ScreenRect(bx, by, Math.max(1, (int) Math.ceil(maxX) - bx), Math.max(1, (int) Math.ceil(maxY) - by)).transformEachVertex(pose);
                if (scissor != null) bounds = scissor.intersection(bounds);
                if (bounds != null)
                    dc.state.addSimpleElement(new GuiFxState(pose, xyuv, cols, n * 4, first.add ? KPipelines.GUI_FX_ADD : KPipelines.GUI_FX_ALPHA, ts, scissor, bounds));
            }
            i = j;
        }
    }

    private static TextureSetup texture(String tex) {
        Identifier id = tex.startsWith("cape:") ? Identifier.of(KrivetkaClient.MOD_ID, "textures/cape/" + tex.substring(5) + ".png")
                : Identifier.of(KrivetkaClient.MOD_ID, "textures/fx/" + tex + ".png");
        try {
            AbstractTexture t = MinecraftClient.getInstance().getTextureManager().getTexture(id);
            return TextureSetup.of(t.getGlTextureView(), t.getSampler());
        } catch (Throwable e) { return null; }
    }
}
