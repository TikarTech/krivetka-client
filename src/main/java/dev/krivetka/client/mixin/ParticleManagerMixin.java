package dev.krivetka.client.mixin;

import dev.krivetka.client.module.particles.ParticlesModule;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {
    @Unique private static final java.util.Random KRIVETKA_RNG = new java.util.Random();
    @Unique private boolean krivetka$duplicating;

    @Shadow public abstract Particle addParticle(ParticleEffect parameters, double x, double y, double z, double vx, double vy, double vz);

    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void krivetka$style(Particle particle, CallbackInfo ci) {
        ParticlesModule m = ParticlesModule.INSTANCE;
        if (m == null || !m.isEnabled() || particle == null) return;
        double d = m.density.get();
        if (d < 1.0 && KRIVETKA_RNG.nextDouble() >= d) { ci.cancel(); return; }
        if (m.size.get() != 1.0) particle.scale(m.size.f());
        if (m.tint.on() && particle instanceof BillboardParticle bp) {
            int c = m.currentColor();
            bp.setColor(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f);
        }
    }

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("RETURN"))
    private void krivetka$multiply(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz, CallbackInfoReturnable<Particle> cir) {
        ParticlesModule m = ParticlesModule.INSTANCE;
        if (krivetka$duplicating || m == null || !m.isEnabled() || m.density.get() <= 1.0 || cir.getReturnValue() == null) return;
        double extra = m.density.get() - 1.0;
        int n = (int) extra + (KRIVETKA_RNG.nextDouble() < extra - (int) extra ? 1 : 0);
        krivetka$duplicating = true;
        try {
            for (int i = 0; i < n; i++) addParticle(effect, x + (KRIVETKA_RNG.nextDouble() - .5) * .2, y + (KRIVETKA_RNG.nextDouble() - .5) * .2, z + (KRIVETKA_RNG.nextDouble() - .5) * .2, vx, vy, vz);
        } finally { krivetka$duplicating = false; }
    }

    @Inject(method = "addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;I)V", at = @At("HEAD"), cancellable = true)
    private void krivetka$totemEmitter(net.minecraft.entity.Entity e, net.minecraft.particle.ParticleEffect p, int max, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        var t = dev.krivetka.client.module.combat.TotemPopModule.INSTANCE;
        if (t != null && t.hidesVanilla() && p.getType() == net.minecraft.particle.ParticleTypes.TOTEM_OF_UNDYING) ci.cancel();
    }
}
