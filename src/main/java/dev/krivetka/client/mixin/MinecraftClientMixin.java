package dev.krivetka.client.mixin;

import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.module.ui.MainMenuModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.screen.GameMenuScreen;
import dev.krivetka.client.gui.pause.KrivetkaPauseScreen;
import dev.krivetka.client.module.ui.PauseMenuModule;
import dev.krivetka.client.module.ui.UiAnimationsModule;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    /** Replace the vanilla title screen with the KRIVETKA menu when enabled. */
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen krivetka$replaceTitle(Screen screen) {
        if (dev.krivetka.client.ClientControl.destructed()) return screen;
        if (screen != null && screen.getClass() == TitleScreen.class
                && MainMenuModule.INSTANCE != null && MainMenuModule.INSTANCE.isEnabled()) {
            return new KrivetkaTitleScreen();
        }
        if (screen != null && screen.getClass() == GameMenuScreen.class && ((GameMenuScreen) screen).shouldShowMenu()
                && PauseMenuModule.INSTANCE != null && PauseMenuModule.INSTANCE.isEnabled()) {
            return new KrivetkaPauseScreen();
        }
        return screen;
    }

    @Shadow public Screen currentScreen;

    @Inject(method = "setScreen", at = @At("HEAD"))
    private void krivetka$screenAnim(Screen screen, CallbackInfo ci) {
        UiAnimationsModule.onSetScreen(currentScreen, screen);
    }
}
