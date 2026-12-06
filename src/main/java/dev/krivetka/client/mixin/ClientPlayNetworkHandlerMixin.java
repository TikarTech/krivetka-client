package dev.krivetka.client.mixin;

import dev.krivetka.client.events.GameEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.network.packet.s2c.play.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turns packets the client really receives into client events (handlers run on the main thread here). */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onEntityAnimation", at = @At("TAIL"))
    private void krivetka$anim(EntityAnimationS2CPacket p, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        if (p.getAnimationId() == EntityAnimationS2CPacket.CRIT || p.getAnimationId() == EntityAnimationS2CPacket.ENCHANTED_HIT) {
            Entity e = mc.world.getEntityById(p.getEntityId());
            if (e != null && p.getAnimationId() == EntityAnimationS2CPacket.CRIT && GameEvents.attackedRecently(e, 600)) GameEvents.crit(e);
        }
    }

    @Inject(method = "onEntityStatus", at = @At("TAIL"))
    private void krivetka$status(EntityStatusS2CPacket p, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || p.getStatus() != 35) return;
        if (p.getEntity(mc.world) instanceof LivingEntity le) GameEvents.totemPop(le);
    }

    @Inject(method = "onExplosion", at = @At("TAIL"))
    private void krivetka$explosion(ExplosionS2CPacket p, CallbackInfo ci) {
        if (MinecraftClient.getInstance().isOnThread()) GameEvents.explosion(p.center(), p.radius());
    }

    @Inject(method = "onItemPickupAnimation", at = @At("HEAD"))
    private void krivetka$pickup(ItemPickupAnimationS2CPacket p, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || !mc.isOnThread()) return;
        if (p.getCollectorEntityId() != mc.player.getId()) return;
        if (mc.world.getEntityById(p.getEntityId()) instanceof ItemEntity ie) GameEvents.pickup(ie.getStack().copy(), p.getStackAmount());
    }

    @Inject(method = "onWorldTimeUpdate", at = @At("TAIL"))
    private void krivetka$time(WorldTimeUpdateS2CPacket p, CallbackInfo ci) {
        dev.krivetka.client.net.ServerStats.onWorldTime(p.time());
    }

    /** Self-Destruct recovery code: consumed locally, never sent to the server. */
    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void krivetka$recoveryCode(String message, CallbackInfo ci) {
        if (dev.krivetka.client.ClientControl.onChat(message)) ci.cancel();
    }
}
