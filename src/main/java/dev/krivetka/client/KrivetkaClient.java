package dev.krivetka.client;

import dev.krivetka.client.account.AccountManager;
import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.gui.widget.KButton;
import dev.krivetka.client.keybind.KeybindManager;
import dev.krivetka.client.mixin.DisconnectedScreenAccessor;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.hud.HudModules;
import dev.krivetka.client.module.player.HitEffectsModule;
import dev.krivetka.client.module.ui.MainMenuModule;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.render.HudRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class KrivetkaClient implements ClientModInitializer {
    public static final String MOD_ID = "krivetka";
    public static final Logger LOG = LoggerFactory.getLogger("KRIVETKA");
    private static String version = "dev";

    public static String version() { return version; }

    @Override
    public void onInitializeClient() {
        version = FabricLoader.getInstance().getModContainer(MOD_ID).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("dev");
        LOG.info("KRIVETKA CLIENT {} initializing", version);
        ModuleManager.init();
        ConfigManager.init();
        ClientControl.init();
        LOG.info("Loaded {} modules, config '{}'", ModuleManager.all().size(), ConfigManager.active());

        dev.krivetka.client.render.fx.WorldFx.init();
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "hud"), HudRenderer::render);

        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            AccountManager.init();
            try { dev.krivetka.client.config.SettingsSync.auto(); } catch (Throwable t) { LOG.warn("Settings sync failed", t); }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            ConfigManager.saveNow();
            dev.krivetka.client.stats.SessionStats.saveLifetime();
            try { dev.krivetka.client.config.SettingsSync.auto(); } catch (Throwable ignored) { }
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> mc.execute(() -> {
            dev.krivetka.client.net.ServerStats.reset();
            dev.krivetka.client.module.world.FullbrightModule.onJoin();
            var entry = mc.getCurrentServerEntry();
            if (entry != null && !mc.isInSingleplayer()) {
                MainMenuModule.INSTANCE.lastServerAddress.set(entry.address);
                MainMenuModule.INSTANCE.lastServerName.set(entry.name);
                ConfigManager.markDirty();
            }
            dev.krivetka.client.sound.MenuMusic.tick(mc);
        }));
        dev.krivetka.client.module.chat.ChatModule.registerEvents();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            KeybindManager.tick(mc);
            ModuleManager.tick();
            HudModules.tick();
            ConfigManager.tick();
            dev.krivetka.client.events.GameEvents.tick();
            dev.krivetka.client.stats.SessionStats.tick();
            dev.krivetka.client.config.ConfigBackup.tick();
            dev.krivetka.client.sound.MenuMusic.tick(mc);
            dev.krivetka.client.module.ui.FontModule.pollStatic();
            dev.krivetka.client.module.ui.UiFontsModule.pollStatic();
            ClientControl.tick(mc);
            dev.krivetka.client.module.ModulePreview.tick();
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!world.isClient()) return ActionResult.PASS;
            if (dev.krivetka.client.module.utility.FakePlayerModule.isFake(entity)) {
                // client-only training dummy: handled locally, FAIL cancels the attack so no packet is sent
                if (player instanceof net.minecraft.client.network.ClientPlayerEntity me) dev.krivetka.client.module.utility.FakePlayerModule.INSTANCE.attack(me, entity);
                return ActionResult.FAIL;
            }
            attackHooks(entity);
            return ActionResult.PASS;
        });

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?> hs)
                ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> dev.krivetka.client.module.ui.InventoryWatermarkModule.render(hs, ctx));
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> Notifications.render(ctx, s.width, s.height));
            if (screen instanceof TitleScreen && !(screen instanceof KrivetkaTitleScreen) && !ClientControl.destructed()) {
                Screens.getButtons(screen).add(new KButton(4, 4, 96, 16, "KRIVETKA menu", KButton.Style.SECONDARY, () -> {
                    MainMenuModule.INSTANCE.setEnabled(true);
                    ConfigManager.markDirty();
                    client.setScreen(new KrivetkaTitleScreen());
                }));
            }
            if (screen instanceof DisconnectedScreen ds && AccountManager.usingOffline() && needsOfficialAuth(ds)) {
                Notifications.warn("Official account required", "This server does not allow offline profiles.");
            }
        });
    }

    private static boolean needsOfficialAuth(DisconnectedScreen ds) {
        try {
            var reason = ((DisconnectedScreenAccessor) ds).krivetka$getInfo().reason();
            if (reason.getContent() instanceof TranslatableTextContent t) {
                String k = t.getKey();
                if (k.contains("unverified_username") || k.contains("invalidSession") || k.contains("authservers") || k.contains("notPremium")) return true;
            }
            String s = reason.getString().toLowerCase(java.util.Locale.ROOT);
            return s.contains("verify username") || s.contains("invalid session") || s.contains("not authenticated");
        } catch (Throwable t) {
            return false;
        }
    }

    /** Client-side reactions to your attack (shared by real targets and the Fake Player). */
    public static void attackHooks(net.minecraft.entity.Entity entity) {
        dev.krivetka.client.combat.DamageTracker.onAttack(entity);
        dev.krivetka.client.events.GameEvents.attack(entity);
        if (HitEffectsModule.INSTANCE.isEnabled()) HitEffectsModule.INSTANCE.onHit(entity);
        if (dev.krivetka.client.module.fx.TargetEspModule.INSTANCE.isEnabled()) dev.krivetka.client.module.fx.TargetEspModule.INSTANCE.onAttack(entity);
    }
}
