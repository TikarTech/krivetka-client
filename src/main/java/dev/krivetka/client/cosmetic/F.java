package dev.krivetka.client.cosmetic;

import java.util.function.Consumer;
import net.minecraft.util.math.Vec3d;

/** Small adapters to write cosmetic renderers as lambdas. */
final class F {
    private F() {}
    interface On { void on(Ctx x, CosmeticDef.Ev e, Vec3d at); }

    static CosmeticDef.Fx draw(Consumer<Ctx> d) { return of(d, null, null); }
    static CosmeticDef.Fx tick(Consumer<Ctx> t) { return of(null, t, null); }
    static CosmeticDef.Fx of(Consumer<Ctx> d, Consumer<Ctx> t) { return of(d, t, null); }
    static CosmeticDef.Fx ev(On e) { return of(null, null, e); }
    static CosmeticDef.Fx of(Consumer<Ctx> d, Consumer<Ctx> t, On e) {
        return new CosmeticDef.Fx() {
            @Override public void draw(Ctx x) { if (d != null) d.accept(x); }
            @Override public void tick(Ctx x) { if (t != null) t.accept(x); }
            @Override public void event(Ctx x, CosmeticDef.Ev ev, Vec3d at) { if (e != null) e.on(x, ev, at); }
        };
    }
    static CosmeticDef.Fx both(CosmeticDef.Fx a, CosmeticDef.Fx b) {
        return new CosmeticDef.Fx() {
            @Override public void draw(Ctx x) { a.draw(x); b.draw(x); }
            @Override public void tick(Ctx x) { a.tick(x); b.tick(x); }
            @Override public void event(Ctx x, CosmeticDef.Ev ev, Vec3d at) { a.event(x, ev, at); b.event(x, ev, at); }
        };
    }

    static final Vec3d X = new Vec3d(1, 0, 0), Y = Canvas.UP, Z = new Vec3d(0, 0, 1);

    /** Rotate v around unit axis k by angle a (Rodrigues). */
    static Vec3d rot(Vec3d v, Vec3d k, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return v.multiply(c).add(k.crossProduct(v).multiply(s)).add(k.multiply(k.dotProduct(v) * (1 - c)));
    }
}
