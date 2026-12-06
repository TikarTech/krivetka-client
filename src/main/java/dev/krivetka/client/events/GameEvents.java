package dev.krivetka.client.events;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import java.util.*;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

/**
 * Client-side game event hub. Detects events from data the client really has (synced health, entity statuses,
 * pickup packets, own actions) and forwards them to enabled modules implementing {@link Listener}.
 */
public final class GameEvents {
    private GameEvents() {}

    public interface Listener {
        default void onAttack(Entity target) {}
        /** A living entity's synced health went down (amount = health lost). */
        default void onHealthLoss(LivingEntity e, float amount, boolean byMe) {}
        /** An entity you attacked recently died. */
        default void onKill(LivingEntity e) {}
        /** Any nearby living entity died (not only your kills). */
        default void onEntityDeath(LivingEntity e, boolean byMe) {}
        default void onExplosion(net.minecraft.util.math.Vec3d center, float radius) {}
        default void onSelfDeath() {}
        default void onSelfDamaged(DamageSource source, float amount) {}
        default void onTotemPop(LivingEntity e, int count) {}
        default void onBlockBroken(BlockPos pos, BlockState state) {}
        default void onPickup(ItemStack stack, int count) {}
        default void onCrit(Entity target) {}
        default void onChat(UUID sender, String senderName, String message) {}
        default void onWorldJoin() {}
    }

    private static final Map<Integer, Float> HEALTH = new HashMap<>();
    private static final Map<Integer, Long> ATTACKED = new HashMap<>();
    private static final Set<Integer> DEAD = new HashSet<>();
    public static final Map<UUID, Integer> TOTEM_POPS = new HashMap<>();
    private static boolean wasDead;
    private static float selfHealth = -1;
    private static Object lastWorld;

    private static void each(java.util.function.Consumer<Listener> c) {
        List<Module> all = ModuleManager.all();
        for (int i = 0; i < all.size(); i++) {
            Module m = all.get(i);
            if (m instanceof Listener l && m.isEnabled()) {
                try { c.accept(l); } catch (Throwable t) { KrivetkaClient.LOG.warn("Event handler failed in {}", m.id(), t); }
            }
        }
        try { c.accept(dev.krivetka.client.stats.SessionStats.LISTENER); } catch (Throwable ignored) { }
    }

    public static void attack(Entity target) {
        ATTACKED.put(target.getId(), System.currentTimeMillis());
        each(l -> l.onAttack(target));
    }

    public static boolean attackedRecently(Entity e, long ms) {
        Long t = ATTACKED.get(e.getId());
        return t != null && System.currentTimeMillis() - t < ms;
    }

    public static void explosion(net.minecraft.util.math.Vec3d c, float r) { each(l -> l.onExplosion(c, r)); }
    public static void crit(Entity target) { each(l -> l.onCrit(target)); }

    public static void totemPop(LivingEntity e) {
        int n = TOTEM_POPS.merge(e.getUuid(), 1, Integer::sum);
        each(l -> l.onTotemPop(e, n));
    }

    public static void blockBroken(BlockPos pos, BlockState state) { each(l -> l.onBlockBroken(pos, state)); }
    public static void pickup(ItemStack stack, int count) { each(l -> l.onPickup(stack, count)); }
    public static void chat(UUID sender, String name, String msg) { each(l -> l.onChat(sender, name, msg)); }
    public static void selfDamaged(DamageSource s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float amt = mc.player == null || selfHealth < 0 ? 0 : Math.max(0, selfHealth - mc.player.getHealth());
        each(l -> l.onSelfDamaged(s, amt));
    }

    public static void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) { HEALTH.clear(); ATTACKED.clear(); DEAD.clear(); lastWorld = null; return; }
        if (lastWorld != mc.world) {
            lastWorld = mc.world; HEALTH.clear(); DEAD.clear(); TOTEM_POPS.clear(); wasDead = false;
            each(Listener::onWorldJoin);
        }
        long now = System.currentTimeMillis();
        ATTACKED.values().removeIf(t -> now - t > 10_000);
        double r2 = 64 * 64;
        Set<Integer> seen = new HashSet<>();
        for (Entity en : mc.world.getEntities()) {
            if (!(en instanceof LivingEntity e) || e.squaredDistanceTo(mc.player) > r2) continue;
            int id = e.getId();
            seen.add(id);
            float hp = e.getHealth();
            Float prev = HEALTH.put(id, hp);
            if (prev != null && hp < prev - 0.01f && e != mc.player) {
                float lost = prev - hp;
                boolean mine = attackedRecently(e, 1500);
                each(l -> l.onHealthLoss(e, lost, mine));
            }
            boolean dead = e.isDead() || hp <= 0;
            if (dead && e != mc.player && DEAD.add(id)) {
                boolean mine = attackedRecently(e, 4000);
                each(l -> l.onEntityDeath(e, mine));
                if (mine) each(l -> l.onKill(e));
            }
        }
        HEALTH.keySet().retainAll(seen);
        DEAD.retainAll(seen);
        boolean dead = mc.player.isDead() || mc.player.getHealth() <= 0;
        if (dead && !wasDead) each(Listener::onSelfDeath);
        wasDead = dead;
        if (selfHealth > 0 && !dead && mc.player.getHealth() < selfHealth - 0.01f) dev.krivetka.client.stats.SessionStats.damageTaken += selfHealth - mc.player.getHealth();
        selfHealth = mc.player.getHealth();
    }
}
