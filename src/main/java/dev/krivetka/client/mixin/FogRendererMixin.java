package dev.krivetka.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.krivetka.client.module.world.AtmosphereModule;
import dev.krivetka.client.module.world.FogModule;
import net.minecraft.client.render.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    private static final String APPLY = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V";

    @ModifyVariable(method = APPLY, at = @At("HEAD"), argsOnly = true, ordinal = 0) private float krivetka$f0(float v) { return scale(v, false); }
    @ModifyVariable(method = APPLY, at = @At("HEAD"), argsOnly = true, ordinal = 1) private float krivetka$f1(float v) { return scale(v, false); }
    @ModifyVariable(method = APPLY, at = @At("HEAD"), argsOnly = true, ordinal = 2) private float krivetka$f2(float v) { return scale(v, false); }
    @ModifyVariable(method = APPLY, at = @At("HEAD"), argsOnly = true, ordinal = 3) private float krivetka$f3(float v) { return scale(v, false); }
    @ModifyVariable(method = APPLY, at = @At("HEAD"), argsOnly = true, ordinal = 4) private float krivetka$f4(float v) { return scale(v, true); }
    @ModifyVariable(method = APPLY, at = @At("HEAD"), argsOnly = true, ordinal = 5) private float krivetka$f5(float v) { return scale(v, true); }

    private static float scale(float v, boolean sky) {
        v *= dev.krivetka.client.module.world.UnderwaterVisionModule.fogMul();
        FogModule m = FogModule.INSTANCE;
        if (m == null || !m.isEnabled() || (sky && !m.sky.on())) return v;
        return v * m.distance.f();
    }

    @ModifyReturnValue(method = "getFogColor", at = @At("RETURN"))
    private Vector4f krivetka$tint(Vector4f c) {
        AtmosphereModule a = AtmosphereModule.INSTANCE;
        if (a == null || !a.isEnabled() || c == null) return c;
        float sat = a.saturation.f() / 100f;
        float grey = c.x * 0.299f + c.y * 0.587f + c.z * 0.114f;
        float r = grey + (c.x - grey) * sat, g = grey + (c.y - grey) * sat, b = grey + (c.z - grey) * sat;
        int t = a.tint.argb();
        float k = a.strength.f() / 100f;
        r += (((t >> 16) & 255) / 255f - r) * k;
        g += (((t >> 8) & 255) / 255f - g) * k;
        b += ((t & 255) / 255f - b) * k;
        c.set(clamp(r), clamp(g), clamp(b), c.w);
        return c;
    }
    private static float clamp(float f) { return Math.max(0f, Math.min(1f, f)); }
}
