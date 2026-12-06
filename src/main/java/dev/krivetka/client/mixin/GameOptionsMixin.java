package dev.krivetka.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.krivetka.client.gui.KrivetkaScreen;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.world.CloudsModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameOptions.class)
public abstract class GameOptionsMixin {
    @ModifyReturnValue(method = "getCloudRenderModeValue", at = @At("RETURN"))
    private CloudRenderMode krivetka$clouds(CloudRenderMode original) {
        CloudsModule m = CloudsModule.INSTANCE;
        return m != null && m.isEnabled() ? m.renderMode() : original;
    }

    /** Client menus use the theme blur strength instead of the vanilla accessibility option. */
    @ModifyReturnValue(method = "getMenuBackgroundBlurrinessValue", at = @At("RETURN"))
    private int krivetka$blur(int original) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || !(mc.currentScreen instanceof KrivetkaScreen)) return original;
        return Theme.blur() ? Theme.blurStrength() : 0;
    }
}
