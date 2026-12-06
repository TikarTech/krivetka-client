package dev.krivetka.client.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.util.math.Vec3d;

/** Remembers where the last damage to the local player came from (fed by the LivingEntity mixin, works on servers too). */
public final class DamageTracker {
    private DamageTracker() {}

    public static volatile long time;
    public static double distance = -1;
    public static Vec3d sourcePos;
    public static String sourceName = "";
    public static int attackerId = -1;
    public static int count;

    public static void onDamaged(DamageSource source) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        Entity attacker = source.getAttacker() != null ? source.getAttacker() : source.getSource();
        Vec3d pos = attacker != null ? attacker.getEntityPos() : source.getPosition();
        if (attacker != null) {
            sourceName = attacker.getName().getString();
            attackerId = attacker.getId();
        } else {
            String t = source.getName();
            sourceName = t == null ? "?" : Character.toUpperCase(t.charAt(0)) + t.substring(1).replace('_', ' ');
            attackerId = -1;
        }
        sourcePos = pos;
        distance = pos == null ? -1 : pos.distanceTo(mc.player.getEntityPos());
        time = System.currentTimeMillis();
        count++;
    }

    /** Current distance to the attacker if it is still loaded, else the distance at the moment of the hit. */
    public static double liveDistance() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null && mc.player != null && attackerId >= 0) {
            Entity e = mc.world.getEntityById(attackerId);
            if (e != null && e.isAlive()) return e.distanceTo(mc.player);
        }
        return distance;
    }

    // ---- outgoing: the entity you attacked last (independent of Target ESP being enabled)
    private static Entity attacked;
    private static long attackedAt;

    public static void onAttack(Entity e) { attacked = e; attackedAt = System.currentTimeMillis(); }

    /** Last attacked entity if it is still valid and was hit within the given time. */
    public static Entity lastAttacked(long maxAgeMs) {
        Entity e = attacked;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (e == null || e.isRemoved() || mc.world == null || e.getEntityWorld() != mc.world || System.currentTimeMillis() - attackedAt > maxAgeMs) return null;
        return e;
    }

    public static void reset() { time = 0; distance = -1; sourcePos = null; sourceName = ""; attackerId = -1; }
}
