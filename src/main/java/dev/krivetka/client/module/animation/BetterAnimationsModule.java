package dev.krivetka.client.module.animation;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.integration.DynamicLightsModule;
import dev.krivetka.client.setting.BoolSetting;
import dev.krivetka.client.setting.NumberSetting;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;

/**
 * Better Animations - NotEnoughAnimations-like third-person poses (own implementation): the arm lifts food to the
 * mouth with a chewing bob, bottles are tipped up while drinking, light sources are held up in front, and maps /
 * compasses are held in front of the chest. Visual only, applied after vanilla posed the model.
 */
public final class BetterAnimationsModule extends Module {
    public static BetterAnimationsModule INSTANCE;
    public final BoolSetting eat = bool("eat", "Eating", "Lift food to the mouth with a chewing bob", true);
    public final BoolSetting drink = bool("drink", "Drinking", "Tip potions, milk and bottles up to the mouth", true);
    public final BoolSetting torch = bool("torch", "Hold lights up", "Hold torches and lanterns up in front", true);
    public final BoolSetting maps = bool("maps", "Maps and compasses", "Hold maps, compasses and clocks in front of the chest", true);
    public final NumberSetting intensity = num("intensity", "Intensity", "How far the arms move into the new pose", 1.0, 0.3, 1.0, 0.05);
    public static int applied;

    public BetterAnimationsModule() {
        super("better_animations", "Better Animations", "Third-person eating, drinking, torch and map poses (NotEnoughAnimations-like, own implementation)", Category.ANIMATIONS, false);
        INSTANCE = this;
    }

    public static void apply(BipedEntityRenderState s, ModelPart head, ModelPart rightArm, ModelPart leftArm) {
        BetterAnimationsModule m = INSTANCE;
        if (m == null || !m.isEnabled() || dev.krivetka.client.ClientControl.destructed()) return;
        float k = (float) (double) m.intensity.get();
        boolean usingRight = s.isUsingItem && s.activeHand != null && ((s.activeHand == Hand.MAIN_HAND) == (s.mainArm == Arm.RIGHT));
        for (int side = 0; side < 2; side++) {
            boolean right = side == 0;
            ModelPart arm = right ? rightArm : leftArm;
            ItemStack st = right ? s.rightHandItem : s.leftHandItem;
            if (st == null || st.isEmpty()) continue;
            float sign = right ? -1f : 1f;
            boolean using = s.isUsingItem && usingRight == right;
            if (using) {
                UseAction a = st.getUseAction();
                if (a == UseAction.EAT && m.eat.on()) {
                    float bob = MathHelper.sin(s.itemUseTime * 1.9f) * 0.10f;
                    pose(arm, head.pitch * 0.5f - 1.55f + bob, sign * 0.55f, sign * -0.1f, k);
                    applied++;
                    continue;
                }
                if (a == UseAction.DRINK && m.drink.on()) {
                    float tip = MathHelper.clamp(s.itemUseTime / 10f, 0f, 1f);
                    pose(arm, head.pitch * 0.6f - 1.45f - 0.35f * tip, sign * 0.45f, 0f, k);
                    applied++;
                    continue;
                }
            }
            if (s.handSwingProgress > 0f || using) continue;
            if (m.torch.on() && DynamicLightsModule.luminance(st) >= 10) {
                pose(arm, arm.pitch * 0.4f - 0.95f, sign * 0.12f, arm.roll, k);
                applied++;
            } else if (m.maps.on() && (st.isOf(net.minecraft.item.Items.FILLED_MAP) || st.isOf(net.minecraft.item.Items.COMPASS) || st.isOf(net.minecraft.item.Items.RECOVERY_COMPASS) || st.isOf(net.minecraft.item.Items.CLOCK))) {
                pose(arm, head.pitch * 0.3f - 0.85f, sign * 0.35f, 0f, k);
                applied++;
            }
        }
    }

    private static void pose(ModelPart arm, float pitch, float yaw, float roll, float k) {
        arm.pitch = MathHelper.lerp(k, arm.pitch, pitch);
        arm.yaw = MathHelper.lerp(k, arm.yaw, yaw);
        arm.roll = MathHelper.lerp(k, arm.roll, roll);
    }
}
