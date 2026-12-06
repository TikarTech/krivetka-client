package dev.krivetka.client.module.animation;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.RotationAxis;

/**
 * First-person swing animation, fully replacing vanilla's swingArm(). Every style is a set of keyframe poses
 * interpolated with a C1-continuous cubic spline (no jerks at keyframes), with eased timing, adjustable
 * speed and intensity. Visual only: attack timing on the server is not affected.
 */
public final class SwingModule extends Module {
    public static SwingModule INSTANCE;
    public static final String[] STYLES = {"Smooth", "Slash", "Stab", "Chop", "Spin", "Wave", "Vanilla"};
    public final ModeSetting mode = mode("mode", "Animation", "Swing style", "Smooth", STYLES);
    public final NumberSetting strength = num("strength", "Intensity", "How far the hand moves", 1, 0.2, 2, 0.05, "x");
    public final NumberSetting speed = num("speed", "Speed", "Swing speed (1x = vanilla length)", 0.8, 0.3, 2.5, 0.05, "x");
    public final NumberSetting smoothness = num("smoothness", "Smoothness", "Eases the start and end of the motion", 70, 0, 100, 5, "%");
    public final BoolSetting onlyWeapons = bool("only_weapons", "Only weapons", "Use the custom animation only for swords, axes, maces and tridents", false);

    /** Item being rendered (set by the HeldItemRenderer mixin). */
    public static ItemStack currentStack = ItemStack.EMPTY;
    /** Custom swings applied (tests). */
    public int applied;

    public SwingModule() {
        super("swing", "Swing Animation", "Smooth custom hand swing with speed and intensity (visual only)", Category.ANIMATIONS, false);
        INSTANCE = this;
    }

    public boolean overrides(ItemStack stack) {
        if (!isEnabled() || mode.is("Vanilla")) return false;
        if (!onlyWeapons.on()) return true;
        return stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES) || stack.isOf(Items.MACE) || stack.isOf(Items.TRIDENT);
    }

    /** Swing length in ticks for the local player (vanilla: 6). */
    public int swingTicks(int vanilla) { return Math.max(2, Math.round(vanilla / speed.f())); }

    // keyframes: time, tx, ty, tz, rx, ry, rz  (translation in hand units, rotations in degrees)
    private static final float[][][] KEYS = {
            /* Smooth */ {{0, 0, 0, 0, 0, 0, 0}, {0.22f, -0.16f, 0.07f, -0.10f, -48, 18, -16}, {0.48f, -0.12f, 0.02f, -0.16f, -66, 8, -10}, {1, 0, 0, 0, 0, 0, 0}},
            /* Slash  */ {{0, 0, 0, 0, 0, 0, 0}, {0.18f, 0.08f, 0.05f, -0.04f, -18, 32, 8}, {0.5f, -0.26f, -0.02f, -0.14f, -34, -42, -26}, {1, 0, 0, 0, 0, 0, 0}},
            /* Stab   */ {{0, 0, 0, 0, 0, 0, 0}, {0.28f, -0.04f, 0.03f, -0.46f, -14, 0, 0}, {0.55f, -0.03f, 0.02f, -0.40f, -10, 0, 0}, {1, 0, 0, 0, 0, 0, 0}},
            /* Chop   */ {{0, 0, 0, 0, 0, 0, 0}, {0.25f, -0.04f, 0.18f, -0.02f, 32, 0, -6}, {0.55f, -0.08f, -0.10f, -0.14f, -86, 6, -12}, {1, 0, 0, 0, 0, 0, 0}},
            /* Spin   */ {{0, 0, 0, 0, 0, 0, 0}, {0.45f, 0, 0.06f, -0.12f, -200, 0, 0}, {0.85f, 0, 0.02f, -0.05f, -360, 0, 0}, {1, 0, 0, 0, -360, 0, 0}},
            /* Wave   */ {{0, 0, 0, 0, 0, 0, 0}, {0.33f, -0.10f, 0.04f, -0.06f, -20, 10, -30}, {0.66f, 0.05f, 0.03f, -0.06f, -14, -6, 20}, {1, 0, 0, 0, 0, 0, 0}},
    };

    private final float[] pose = new float[6];

    /** Samples the style at time t with a cubic Hermite spline (Catmull-Rom tangents). */
    static void sample(float[][] keys, float t, float[] out) {
        int n = keys.length;
        int i = 0;
        while (i < n - 2 && t > keys[i + 1][0]) i++;
        float t0 = keys[i][0], t1 = keys[i + 1][0];
        float u = t1 > t0 ? Math.max(0, Math.min(1, (t - t0) / (t1 - t0))) : 0;
        float u2 = u * u, u3 = u2 * u;
        float h00 = 2 * u3 - 3 * u2 + 1, h10 = u3 - 2 * u2 + u, h01 = -2 * u3 + 3 * u2, h11 = u3 - u2;
        float dt = t1 - t0;
        for (int c = 0; c < 6; c++) {
            float p0 = keys[i][c + 1], p1 = keys[i + 1][c + 1];
            float m0 = i > 0 ? (p1 - keys[i - 1][c + 1]) / (t1 - keys[i - 1][0]) * dt : 0;
            float m1 = i + 2 < n ? (keys[i + 2][c + 1] - p0) / (keys[i + 2][0] - t0) * dt : 0;
            out[c] = h00 * p0 + h10 * m0 + h01 * p1 + h11 * m1;
        }
    }

    private static float ease(float p, float amount) {
        float e = (float) (0.5 - 0.5 * Math.cos(Math.PI * p)); // ease-in-out sine
        // keep some "snap" at the start so hits feel responsive: blend with ease-out
        float o = 1 - (1 - p) * (1 - p);
        float curve = 0.5f * e + 0.5f * o;
        return p + (curve - p) * amount;
    }

    /** Replaces vanilla swingArm(): p = swing progress 0..1, i = arm sign (+1 right, -1 left). */
    public void apply(MatrixStack m, float p, int i) {
        applied++;
        int style = Math.max(0, mode.index());
        if (style >= KEYS.length) return;
        float t = ease(Math.max(0, Math.min(1, p)), smoothness.f() / 100f);
        sample(KEYS[style], t, pose);
        float k = strength.f();
        float rk = style == 4 ? 1f : k; // the spin always completes a full turn
        m.translate(i * pose[0] * k, pose[1] * k, pose[2] * k);
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * (45 + pose[4] * k)));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * pose[5] * k));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pose[3] * rk));
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * -45));
    }
}
