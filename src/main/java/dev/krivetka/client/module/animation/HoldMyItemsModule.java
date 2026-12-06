package dev.krivetka.client.module.animation;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/**
 * HMI (Hold My Items style): smooth hand and held item animations in first person.
 * The items lag behind the camera, sway while walking, tilt when sprinting, react to jumps and
 * the item swap is eased. Applied from {@code HeldItemRendererMixin}.
 */
public final class HoldMyItemsModule extends Module {
    public static HoldMyItemsModule INSTANCE;

    public final NumberSetting sway = num("sway", "Camera sway", "How much the item lags behind camera rotation", 1.0, 0, 3, 0.1, "x");
    public final NumberSetting smooth = num("smooth", "Smoothness", "How soft the movement is (higher = slower, floatier)", 1.0, 0.3, 3, 0.1, "x");
    public final NumberSetting bob = num("bob", "Walk sway", "Item movement while walking", 1.0, 0, 3, 0.1, "x");
    public final BoolSetting sprintTilt = bool("sprint_tilt", "Sprint pose", "Lowers and tilts the item while sprinting", true);
    public final BoolSetting jumpReact = bool("jump", "Jump reaction", "Item lifts and drops with jumping and falling", true);
    public final BoolSetting easeEquip = bool("ease_equip", "Smooth item swap", "Eases the item raise and lower when switching", true);
    public final BoolSetting swingFlow = bool("swing_flow", "Swing flow", "Adds a flowing roll to attack swings", true);
    public final BoolSetting mirrorOffhand = bool("mirror_offhand", "Mirror offhand", "Offhand moves mirrored to the main hand", true);

    // smoothed state, shared by both hands and updated once per frame
    private long lastNs;
    private float lagYaw, lagPitch, dYaw, dPitch;
    private double phase, walkAmt, lift, sprintAmt;
    private boolean init;

    public HoldMyItemsModule() {
        super("hmi", "HMI", "Smooth hand and held item animations", Category.ANIMATIONS, false);
        INSTANCE = this;
    }

    private void update(AbstractClientPlayerEntity p, float td) {
        long now = System.nanoTime();
        if (init && now - lastNs < 2_000_000L) return;          // second hand in the same frame
        double dt = init ? Math.min(0.1, (now - lastNs) / 1e9) : 0.016;
        lastNs = now;
        float yaw = p.getYaw(td), pitch = p.getPitch(td);
        if (!init) { lagYaw = yaw; lagPitch = pitch; init = true; }
        float rate = (float) (1 - Math.exp(-dt * 14.0 / smooth.f()));
        float ey = MathHelper.wrapDegrees(yaw - lagYaw), ep = pitch - lagPitch;
        lagYaw += ey * rate; lagPitch += ep * rate;
        dYaw = MathHelper.wrapDegrees(yaw - lagYaw);
        dPitch = pitch - lagPitch;

        Vec3d v = p.getVelocity();
        double hs = Math.sqrt(v.x * v.x + v.z * v.z);
        double moving = p.isOnGround() ? Math.min(1.0, hs * 6.0) : 0;
        double a = 1 - Math.exp(-dt * 8.0);
        walkAmt += (moving - walkAmt) * a;
        phase += hs * 20.0 * dt * (p.isSprinting() ? 1.35 : 1.0) * 2.4;
        double targetLift = jumpReact.on() ? MathHelper.clamp(v.y, -0.8, 0.6) : 0;
        lift += (targetLift - lift) * (1 - Math.exp(-dt * 10.0 / smooth.f()));
        sprintAmt += ((sprintTilt.on() && p.isSprinting() ? 1.0 : 0.0) - sprintAmt) * (1 - Math.exp(-dt * 7.0));
    }

    /** Called at the start of the first person item render; matrices are already pushed by the mixin. */
    public void apply(MatrixStack m, AbstractClientPlayerEntity p, Hand hand, float td, float swing) {
        update(p, td);
        boolean off = hand == Hand.OFF_HAND;
        float side = off && mirrorOffhand.on() ? -1f : 1f;
        float s = sway.f();
        // camera inertia: the item swings against the turning direction
        m.translate(dYaw * 0.0035f * s, -dPitch * 0.0030f * s, 0);
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(dYaw * 0.55f * s));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-dPitch * 0.45f * s));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(dYaw * 0.25f * s * side));

        // walking sway
        float b = bob.f();
        if (b > 0 && walkAmt > 0.001) {
            double sx = Math.cos(phase) * 0.018 * walkAmt * b * side;
            double sy = -Math.abs(Math.sin(phase)) * 0.02 * walkAmt * b;
            m.translate(sx, sy, 0);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) (Math.cos(phase) * 1.6 * walkAmt * b * side)));
        }
        // sprint pose
        if (sprintAmt > 0.001) {
            m.translate(0.03 * sprintAmt * side, -0.07 * sprintAmt, -0.04 * sprintAmt);
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) (14 * sprintAmt)));
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) (-8 * sprintAmt * side)));
        }
        // jump / fall
        if (Math.abs(lift) > 0.001) m.translate(0, -lift * 0.07, 0);
        // flowing swing roll
        if (swingFlow.on() && swing > 0) {
            float k = MathHelper.sin(swing * (float) Math.PI);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-12f * k * side));
        }
    }

    /** Eases the raise/lower of the item (smoothstep). */
    public float ease(float equipProgress) {
        if (!easeEquip.on()) return equipProgress;
        float t = MathHelper.clamp(equipProgress, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    @Override protected void onDisable() { init = false; }
}
