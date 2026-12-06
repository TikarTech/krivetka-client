package dev.krivetka.client.cosmetic;

import java.util.List;
import net.minecraft.util.math.Vec3d;

/** Body / head reference frame of a wearer in canvas space (world for the game, model space for previews). */
public final class Frame {
    public Vec3d pos = Vec3d.ZERO;
    /** Body axes: forward (chest direction), right, up (tilted when gliding / swimming). */
    public Vec3d f = new Vec3d(0, 0, -1), r = new Vec3d(1, 0, 0), u = Canvas.UP;
    /** Head axes and pivot (neck). */
    public Vec3d hf = new Vec3d(0, 0, -1), hr = new Vec3d(1, 0, 0), hu = Canvas.UP, headPivot = new Vec3d(0, 1.5, 0);
    public double height = 1.8, speed, vy;
    public boolean sneak, glide, fly, swim, ground = true, moving, sprint, item, self, gui, water;
    public float swing;
    /** Positions at the feet, newest first (≈ one per tick). */
    public List<Vec3d> history = List.of();
    public Object key;
    public float phase;
    /** Preview without a real player model: cosmetics such as capes draw themselves. */
    public boolean mannequin;

    public Vec3d at(double x, double y, double z) {
        return new Vec3d(pos.x + r.x * x + u.x * y + f.x * z, pos.y + r.y * x + u.y * y + f.y * z, pos.z + r.z * x + u.z * y + f.z * z);
    }
    public Vec3d dir(double x, double y, double z) {
        return new Vec3d(r.x * x + u.x * y + f.x * z, r.y * x + u.y * y + f.y * z, r.z * x + u.z * y + f.z * z);
    }
    public Vec3d head(double x, double y, double z) {
        return new Vec3d(headPivot.x + hr.x * x + hu.x * y + hf.x * z, headPivot.y + hr.y * x + hu.y * y + hf.y * z, headPivot.z + hr.z * x + hu.z * y + hf.z * z);
    }
    public Vec3d hdir(double x, double y, double z) {
        return new Vec3d(hr.x * x + hu.x * y + hf.x * z, hr.y * x + hu.y * y + hf.y * z, hr.z * x + hu.z * y + hf.z * z);
    }
    /** Upper back (wings, capes, backpacks). */
    public Vec3d back(double y) { return at(0, y, -0.15); }
    public Vec3d center() { return at(0, 0.95, 0); }

    /** Main hand position (approximate arm animation incl. attack swing). */
    public Vec3d hand() {
        double sw = Math.sin(Math.sqrt(Math.max(0, swing)) * Math.PI);
        double ang = sw * 1.25 + (item ? 0.25 : 0.05);
        double sy = sneak ? 1.12 : 1.38;
        return at(0.37 + sw * -0.12, sy - Math.cos(ang) * 0.62, Math.sin(ang) * 0.62);
    }
    /** Tip of the held item (sword tip). */
    public Vec3d itemTip() {
        double sw = Math.sin(Math.sqrt(Math.max(0, swing)) * Math.PI);
        Vec3d h = hand();
        return h.add(dir(-0.05 - sw * 0.2, 0.12 + sw * 0.3, 0.55 - sw * 0.1));
    }

    public void setBody(double bodyYawDeg) {
        double b = Math.toRadians(bodyYawDeg);
        f = new Vec3d(-Math.sin(b), 0, Math.cos(b)); r = new Vec3d(-Math.cos(b), 0, -Math.sin(b)); u = Canvas.UP;
    }

    /** Horizontal pose (gliding / swimming / crawling): body axis follows the look direction. */
    public void setHorizontal(double yawDeg, double pitchDeg) {
        double y = Math.toRadians(yawDeg), p = Math.toRadians(pitchDeg);
        Vec3d look = new Vec3d(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
        r = new Vec3d(-Math.cos(y), 0, -Math.sin(y));
        u = look;
        f = u.crossProduct(r).normalize();
        pos = pos.add(0, 0.3, 0).subtract(u.multiply(0.9));
    }

    public void setHead(double headYawDeg, double pitchDeg) {
        double h = Math.toRadians(headYawDeg), p = Math.toRadians(pitchDeg);
        Vec3d hd = new Vec3d(-Math.sin(h), 0, Math.cos(h));
        hr = new Vec3d(-Math.cos(h), 0, -Math.sin(h));
        if (glide || swim) { hf = u; hu = f.negate(); headPivot = at(0, 1.5, 0); return; }
        hf = hd.multiply(Math.cos(p)).add(0, -Math.sin(p), 0);
        hu = hd.multiply(Math.sin(p)).add(0, Math.cos(p), 0);
        headPivot = sneak ? at(0, 1.23, 0.05) : at(0, 1.5, 0);
    }
}
