package dev.krivetka.client.module;

import dev.krivetka.client.module.animation.*;
import dev.krivetka.client.module.fx.*;
import dev.krivetka.client.module.hud.*;
import dev.krivetka.client.module.item.*;
import dev.krivetka.client.module.particles.*;
import dev.krivetka.client.module.player.*;
import dev.krivetka.client.module.ui.*;
import dev.krivetka.client.module.world.*;
import java.util.*;

public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<>();
    private static final Map<String, Module> BY_ID = new HashMap<>();
    private static final Map<Class<?>, Module> BY_CLASS = new HashMap<>();

    private ModuleManager() {}

    public static void init() {
        // Combat visuals / player visuals
        register(new EspModule());
        register(new NametagsModule());
        register(new HitEffectsModule());
        register(new TargetEspModule());
        register(new NoHurtCamModule());
        register(new dev.krivetka.client.module.player.AutoSwapModule());
        register(new dev.krivetka.client.module.player.TotemSelectorModule());
        register(new dev.krivetka.client.module.fx.HitboxesModule());
        register(new dev.krivetka.client.module.fx.AttackRangeModule());
        // Player effects
        register(new JumpCircleModule());
        register(new TrailsModule());
        register(new ChinaHatModule());
        // World
        register(new FullbrightModule());
        register(new FogModule());
        register(new AtmosphereModule());
        register(new TimeChangerModule());
        register(new WeatherModule());
        register(new CloudsModule());
        // Particles
        register(new ParticlesModule());
        register(new AmbientModule());
        // Animations
        register(new HandViewModule());
        register(new SwingModule());
        register(new CameraBobModule());
        register(new ZoomModule());
        register(new dev.krivetka.client.module.render.MotionBlurModule());
        register(new dev.krivetka.client.module.ui.UiAnimationsModule());
        // Item visuals (Misc)
        register(new GlintModule());
        // HUD
        register(new dev.krivetka.client.module.combat.CrosshairModule());
        register(new dev.krivetka.client.module.combat.DamageNumbersModule());
        register(new dev.krivetka.client.module.combat.CritEffectsModule());
        register(new dev.krivetka.client.module.combat.TotemPopModule());
        register(new dev.krivetka.client.module.combat.LowHealthModule());
        register(new dev.krivetka.client.module.combat.DamageDirectionModule());
        register(new dev.krivetka.client.module.combat.ProjectileWarningModule());
        register(new dev.krivetka.client.module.combat.KillSoundsModule());
        register(new dev.krivetka.client.module.combat.TargetTrackerModule());
        register(new dev.krivetka.client.module.combat.TntTimerModule());
        register(new dev.krivetka.client.module.combat.TrajectoryModule());
        register(new dev.krivetka.client.module.world.DeathRecoveryModule());
        register(new dev.krivetka.client.module.world.WorldMarkersModule());
        register(new dev.krivetka.client.module.fx.CosmeticsModule());
        register(new dev.krivetka.client.module.render.CameraControllerModule());
        register(new dev.krivetka.client.module.render.PhotoModeModule());
        register(new dev.krivetka.client.module.render.ReplayCameraModule());
        register(new dev.krivetka.client.module.chat.ChatModule());
        register(new dev.krivetka.client.module.ui.PerformanceModule());
        register(new dev.krivetka.client.module.ui.SoundsModule());
        register(new dev.krivetka.client.module.ui.ConfigToolsModule());
        register(new dev.krivetka.client.module.ui.QuickSettingsModule());
        register(new dev.krivetka.client.module.fx.ItemPhysicsModule());
        register(new dev.krivetka.client.module.world.UnderwaterVisionModule());
        register(new dev.krivetka.client.module.ui.VanillaGuiModule());
        register(new dev.krivetka.client.module.ui.LoadingScreenModule());
        register(new dev.krivetka.client.module.ui.BossBarModule());
        register(new dev.krivetka.client.module.ui.TabModule());
        register(new dev.krivetka.client.module.world.SkyboxModule());
        register(new dev.krivetka.client.module.world.PortalFxModule());
        register(new dev.krivetka.client.module.world.BlockHighlightModule());
        register(new dev.krivetka.client.module.world.WorldBorderModule());
        register(new dev.krivetka.client.module.world.EnvironmentModule());
        register(new dev.krivetka.client.module.fx.BlockBreakFxModule());
        register(new dev.krivetka.client.module.fx.ItemEffectsModule());
        register(new dev.krivetka.client.module.utility.DurabilityAlertsModule());
        register(new dev.krivetka.client.module.utility.FishingAssistantModule());
        register(new dev.krivetka.client.module.fx.ChatBubblesModule());
        register(new dev.krivetka.client.module.inventory.ItemOverlayModule());
        register(new dev.krivetka.client.module.inventory.ContainerPreviewModule());
        register(new dev.krivetka.client.module.inventory.TooltipsModule());
        register(new dev.krivetka.client.module.inventory.InventoryOrganizerModule());
        register(new dev.krivetka.client.module.utility.RadialMenuModule());
        register(new dev.krivetka.client.module.chat.CommandAssistantModule());
        register(new dev.krivetka.client.module.inventory.TradeAssistantModule());
//EXTRA
        HudModules.registerAll(ModuleManager::register);
        // Interface
        register(new ThemeModule());
        register(new dev.krivetka.client.module.ui.UiFontsModule());
        // ---- 2.2
        register(new dev.krivetka.client.module.ui.HudBlurModule());
        register(new dev.krivetka.client.module.ui.CustomHotbarModule());
        register(new dev.krivetka.client.module.world.WeatherFxModule());
        register(new dev.krivetka.client.module.item.HeldItemVisualsModule());
        register(new dev.krivetka.client.module.integration.FoodInfoModule());
        register(new dev.krivetka.client.module.fx.ImpactFxModule());
        register(new dev.krivetka.client.module.utility.FakePlayerModule());
        register(new dev.krivetka.client.module.integration.DynamicLightsModule());
        register(new dev.krivetka.client.module.integration.EntityCullingModule());
        register(new dev.krivetka.client.module.animation.BetterAnimationsModule());
        register(new dev.krivetka.client.module.integration.ItemBrowserModule());
        register(new dev.krivetka.client.module.world.AutumnModule());
        register(new dev.krivetka.client.module.animation.HoldMyItemsModule());

        register(new ClickGuiModule());
        register(new HudEditorModule());
        register(new MainMenuModule());
        register(new NotificationsModule());
        register(new dev.krivetka.client.module.ui.FontModule());
        register(new dev.krivetka.client.module.ui.PauseMenuModule());
        register(new dev.krivetka.client.module.ui.InventoryWatermarkModule());
    }

    public static void register(Module m) {
        if (BY_ID.containsKey(m.id())) throw new IllegalStateException("Duplicate module id " + m.id());
        m.captureDefaults();
        MODULES.add(m); BY_ID.put(m.id(), m); BY_CLASS.put(m.getClass(), m);
    }

    public static List<Module> all() { return Collections.unmodifiableList(MODULES); }
    public static Module byId(String id) { return BY_ID.get(id); }
    @SuppressWarnings("unchecked")
    public static <T extends Module> T get(Class<T> c) { return (T) BY_CLASS.get(c); }

    public static List<Module> inCategory(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : MODULES) if (m.category() == c) out.add(m);
        return out;
    }

    public static void tick() {
        for (int i = 0; i < MODULES.size(); i++) {
            Module m = MODULES.get(i);
            if (m.isEnabled()) {
                try { m.onTick(); } catch (Throwable t) { dev.krivetka.client.KrivetkaClient.LOG.error("Tick failed in {}", m.id(), t); m.setEnabled(false); }
            }
        }
    }
}
