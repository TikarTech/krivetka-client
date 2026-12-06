package dev.krivetka.client.module.render;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.TridentItem;
import net.minecraft.item.SpyglassItem;

/** Per-situation FOV control with smoothing. Replaces the vanilla dynamic-FOV result while enabled. */
public final class CameraControllerModule extends Module {
    public static CameraControllerModule INSTANCE;
    public final NumberSetting base = num("base", "Base FOV offset", "Added to your FOV setting at all times", 0, -30, 30, 1, "°");
    public final BoolSetting vanilla = bool("vanilla", "Keep vanilla effects", "Keep vanilla speed/slowness FOV changes in addition to the values below", false);
    public final NumberSetting sprint = num("sprint", "Sprint", "FOV change while sprinting", 8, -30, 40, 1, "°");
    public final NumberSetting fly = num("fly", "Flying / elytra", "FOV change while flying or gliding", 12, -30, 40, 1, "°");
    public final NumberSetting aim = num("aim", "Aiming bow / trident", "FOV change while drawing a bow, crossbow or trident", -12, -40, 20, 1, "°");
    public final NumberSetting use = num("use", "Using items", "FOV change while eating, drinking or blocking", 0, -30, 30, 1, "°");
    public final NumberSetting underwater = num("underwater", "Underwater", "FOV change while submerged", 0, -30, 30, 1, "°");
    public final BoolSetting smooth = bool("smooth", "Smoothing", "Ease FOV transitions", true);
    public final NumberSetting speed = num("speed", "Smoothing speed", "Higher = faster transitions", 8, 1, 30, 1).visibleWhen(smooth::on);
    public final NumberSetting min = num("min", "Minimum FOV", "Lower clamp", 30, 10, 110, 1, "°");
    public final NumberSetting max = num("max", "Maximum FOV", "Upper clamp", 130, 60, 170, 1, "°");

    private float current = Float.NaN;
    private long last = System.nanoTime();

    public CameraControllerModule() {
        super("camera_controller", "Camera Controller", "FOV per sprint, flight, aiming and item use with smoothing", Category.ANIMATIONS, false);
        INSTANCE = this;
    }

    public static float applyFov(float f) {
        CameraControllerModule m = INSTANCE;
        if (m == null || !m.isEnabled()) { if (m != null) m.current = Float.NaN; return f; }
        return m.compute(f);
    }

    private float compute(float vanillaFov) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        float option = mc.options.getFov().getValue();
        float target = (vanilla.on() ? vanillaFov : option) + base.f();
        if (p != null) {
            if (p.isSprinting()) target += sprint.f();
            if (p.getAbilities().flying || p.isGliding()) target += fly.f();
            if (p.isSubmergedInWater()) target += underwater.f();
            if (p.isUsingItem()) {
                ItemStack s = p.getActiveItem();
                boolean aiming = s.getItem() instanceof BowItem || s.getItem() instanceof CrossbowItem || s.getItem() instanceof TridentItem;
                if (aiming) {
                    float pull = s.getItem() instanceof BowItem ? Math.min(1f, p.getItemUseTime() / 20f) : 1f;
                    target += aim.f() * pull;
                } else if (!(s.getItem() instanceof SpyglassItem)) target += use.f();
            }
        }
        target = Math.max(min.f(), Math.min(max.f(), target));
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        if (!smooth.on() || Float.isNaN(current)) current = target;
        else current += (target - current) * (1f - (float) Math.exp(-speed.f() * dt));
        return current;
    }
}
