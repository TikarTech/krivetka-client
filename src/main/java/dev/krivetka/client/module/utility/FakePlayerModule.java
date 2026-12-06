package dev.krivetka.client.module.utility;

import com.mojang.authlib.GameProfile;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.*;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Fake Player (2.2): a client-only training dummy that looks like a real player. It exists only in your client (the server never
 * hears about it), has infinite health, and your hits on it are intercepted locally - so you can test hit effects, damage numbers,
 * target HUD, cosmetics and crosshair settings anywhere.
 */
public final class FakePlayerModule extends Module {
    public static FakePlayerModule INSTANCE;
    public static final int ENTITY_ID = -424_242;
    public final TextSetting name = text("name", "Name", "Nickname shown above the bot", "KrivetkaBot", 16);
    public final BoolSetting copySkin = bool("copy_skin", "Use my skin", "The bot wears your skin", true);
    public final BoolSetting copyArmor = bool("copy_armor", "Copy my armour and items", "", true);
    public final ModeSetting behaviour = mode("behaviour", "Behaviour", "", "Look at me", "Stand", "Look at me", "Spin", "Walk in circles", "Strafe", "Mirror me");
    public final NumberSetting distance = num("distance", "Spawn distance", "How far in front of you the bot appears", 3, 1.5, 8, 0.5, " blocks");
    public final BoolSetting hurtSound = bool("hurt_sound", "Hurt sound", "", true);
    public final BoolSetting knockback = bool("knockback", "Knockback", "The bot slides back a little when hit (visual only)", true);
    public final ActionSetting respawn = action("respawn", "Respawn in front of me", "", this::respawn);
    public final ActionSetting resetStats = action("reset_stats", "Reset hit statistics", "", () -> { hits = 0; totalDamage = 0; bestHit = 0; });

    private Bot bot;
    private Vec3d home = Vec3d.ZERO, push = Vec3d.ZERO;
    private int healTimer, age;
    public int hits;
    public float totalDamage, bestHit;

    /** The bot entity: skin copied from you on request. */
    static final class Bot extends OtherClientPlayerEntity {
        Bot(ClientWorld w, GameProfile p) { super(w, p); }
        @Override public SkinTextures getSkin() {
            ClientPlayerEntity me = MinecraftClient.getInstance().player;
            if (INSTANCE != null && INSTANCE.copySkin.on() && me != null) return me.getSkin();
            return super.getSkin();
        }
        @Override public void tickMovement() { }
        @Override public boolean isInvulnerable() { return true; }
    }

    public FakePlayerModule() {
        super("fake_player", "Fake Player", "A client-only training dummy with infinite health - hits on it never reach the server", Category.UTILITY, false);
        INSTANCE = this;
    }

    public static boolean isFake(Entity e) { return e instanceof Bot; }
    public Entity bot() { return bot; }

    @Override protected void onEnable() { respawn(); }
    @Override protected void onDisable() { despawn(); }

    private void despawn() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (bot != null && mc.world != null && mc.world.getEntityById(ENTITY_ID) == bot) mc.world.removeEntity(ENTITY_ID, Entity.RemovalReason.DISCARDED);
        bot = null;
    }

    public void respawn() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        despawn();
        String n = name.get().isBlank() ? "KrivetkaBot" : name.get().trim();
        Bot b = new Bot(mc.world, new GameProfile(UUID.nameUUIDFromBytes(("krivetka-bot:" + n).getBytes()), n));
        b.setId(ENTITY_ID);
        Vec3d look = Vec3d.fromPolar(0, mc.player.getYaw());
        home = mc.player.getEntityPos().add(look.multiply(distance.get()));
        b.refreshPositionAndAngles(home.x, home.y, home.z, mc.player.getYaw() + 180, 0);
        b.setHeadYaw(mc.player.getYaw() + 180); b.bodyYaw = b.headYaw;
        b.setHealth(b.getMaxHealth());
        copyGear(b, mc.player);
        mc.world.addEntity(b);
        bot = b; age = 0; push = Vec3d.ZERO;
    }

    private void copyGear(Bot b, ClientPlayerEntity me) {
        for (EquipmentSlot s : EquipmentSlot.values()) b.equipStack(s, copyArmor.on() ? me.getEquippedStack(s).copy() : net.minecraft.item.ItemStack.EMPTY);
    }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) { bot = null; return; }
        if (bot == null || mc.world.getEntityById(ENTITY_ID) != bot) { respawn(); if (bot == null) return; }
        age++;
        Bot b = bot;
        b.lastX = b.getX(); b.lastY = b.getY(); b.lastZ = b.getZ();
        b.lastYaw = b.getYaw(); b.lastHeadYaw = b.headYaw; b.lastBodyYaw = b.bodyYaw; b.lastPitch = b.getPitch();
        b.age++;
        if (b.hurtTime > 0) b.hurtTime--;
        if (healTimer > 0 && --healTimer == 0) b.setHealth(b.getMaxHealth());
        if (age % 20 == 0 && copyArmor.on()) copyGear(b, mc.player);
        Vec3d target = home;
        float yaw = b.getYaw(), pitch = 0;
        Vec3d toMe = mc.player.getEyePos().subtract(b.getEyePos());
        float faceYaw = (float) (MathHelper.atan2(toMe.z, toMe.x) * 180 / Math.PI) - 90;
        float facePitch = (float) -(MathHelper.atan2(toMe.y, Math.sqrt(toMe.x * toMe.x + toMe.z * toMe.z)) * 180 / Math.PI);
        switch (behaviour.get()) {
            case "Look at me" -> { yaw = faceYaw; pitch = facePitch; }
            case "Spin" -> yaw = b.getYaw() + 18;
            case "Walk in circles" -> { double a = age * 0.05; target = home.add(Math.cos(a) * 2, 0, Math.sin(a) * 2); yaw = (float) (a * 180 / Math.PI) + 180; }
            case "Strafe" -> { target = home.add(Vec3d.fromPolar(0, faceYaw + 90).multiply(Math.sin(age * 0.08) * 2)); yaw = faceYaw; pitch = facePitch; }
            case "Mirror me" -> { yaw = faceYaw; pitch = mc.player.getPitch(); b.setSneaking(mc.player.isSneaking()); }
            default -> { }
        }
        push = push.multiply(0.75);
        home = home.add(push);
        target = target.add(push);
        double gy = groundY(mc.world, target);
        b.setPosition(target.x, gy, target.z);
        b.setYaw(yaw); b.setPitch(pitch); b.setHeadYaw(yaw);
        b.bodyYaw = b.bodyYaw + MathHelper.wrapDegrees(yaw - b.bodyYaw) * 0.3f;
        if (b.getEntityPos().squaredDistanceTo(mc.player.getEntityPos()) > 64 * 64) respawn();
    }

    private static double groundY(ClientWorld w, Vec3d p) {
        net.minecraft.util.math.BlockPos.Mutable m = new net.minecraft.util.math.BlockPos.Mutable(MathHelper.floor(p.x), MathHelper.floor(p.y + 1.5), MathHelper.floor(p.z));
        for (int i = 0; i < 8; i++) {
            if (!w.getBlockState(m.down()).getCollisionShape(w, m.down()).isEmpty() && w.getBlockState(m).getCollisionShape(w, m).isEmpty()) {
                var sh = w.getBlockState(m.down()).getCollisionShape(w, m.down());
                return m.getY() - 1 + sh.getMax(net.minecraft.util.math.Direction.Axis.Y);
            }
            m.move(0, -1, 0);
        }
        return p.y;
    }

    private int lastAttackAge = -1;

    /** Full local attack: client hooks (hit effects, damage tracker, target ESP ...) + simulated damage. De-duplicated per tick. */
    public void attack(ClientPlayerEntity me, Entity target) {
        if (lastAttackAge == me.age) return;
        lastAttackAge = me.age;
        dev.krivetka.client.KrivetkaClient.attackHooks(target);
        onHit(me);
    }

    /** Called from the attack mixin instead of sending an attack packet. Returns the simulated damage. */
    public float onHit(ClientPlayerEntity me) {
        Bot b = bot;
        if (b == null) return 0;
        float cd = me.getAttackCooldownProgress(0.5f);
        float base = (float) me.getAttributeValue(EntityAttributes.ATTACK_DAMAGE);
        boolean crit = cd > 0.9f && me.fallDistance > 0 && !me.isOnGround() && !me.isClimbing() && !me.isTouchingWater() && !me.hasVehicle();
        float dmg = base * (0.2f + cd * cd * 0.8f) * (crit ? 1.5f : 1f);
        hits++; totalDamage += dmg; bestHit = Math.max(bestHit, dmg);
        b.setHealth(Math.max(1, b.getMaxHealth() - dmg));
        healTimer = 12;
        b.hurtTime = 10; b.maxHurtTime = 10;
        b.animateDamage(me.getYaw());
        if (crit) dev.krivetka.client.events.GameEvents.crit(b);
        if (knockback.on()) push = push.add(Vec3d.fromPolar(0, me.getYaw()).multiply(0.4 * Math.max(0.3, cd)));
        if (hurtSound.on()) MinecraftClient.getInstance().getSoundManager().play(net.minecraft.client.sound.PositionedSoundInstance.ui(SoundEvents.ENTITY_PLAYER_HURT, 1f, 0.6f));
        me.resetTicksSinceLastAttack();
        return dmg;
    }

    public void showStats() { Notifications.info("Fake Player", String.format("%d hits, %.1f total damage, best hit %.1f", hits, totalDamage, bestHit)); }
}
