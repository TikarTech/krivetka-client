package dev.krivetka.client.module.integration;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.BoolSetting;
import dev.krivetka.client.setting.NumberSetting;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;

/**
 * Dynamic Lights - own lightweight take on the LambDynamicLights idea: torches, lanterns, glowstone, lava buckets and
 * burning entities light up the terrain around them while held / dropped. Works with the vanilla (and Fabric Indigo)
 * chunk renderer by raising the block light returned by WorldRenderer.getLightmapCoordinates; affected chunk sections
 * are re-meshed only when a light source moves into another block.
 */
public final class DynamicLightsModule extends Module {
    public static DynamicLightsModule INSTANCE;
    public final BoolSetting self = bool("self", "My held items", "Light from the items in your hands", true);
    public final BoolSetting players = bool("players", "Other players", "Light from items other players hold", true);
    public final BoolSetting mobs = bool("mobs", "Mobs", "Light from items mobs hold (zombies with torches...)", true);
    public final BoolSetting items = bool("items", "Dropped items", "Dropped torches, lanterns, glowstone ... glow", true);
    public final BoolSetting burning = bool("burning", "Burning entities", "Entities on fire light up their surroundings", true);
    public final NumberSetting strength = num("strength", "Strength", "Multiplier for the light radius", 1.0, 0.4, 1.0, 0.05);
    public final NumberSetting range = num("range", "Range", "Light sources farther than this from you are ignored", 48, 16, 128, 4, " blocks");
    public final NumberSetting rate = num("rate", "Update every", "Ticks between light updates (higher = cheaper)", 2, 1, 10, 1, " ticks");
    public final NumberSetting maxSources = num("max_sources", "Max sources", "Most light sources handled at once", 32, 4, 96, 4);

    /** Packed x,y,z,level quads, replaced atomically; read from chunk builder threads. */
    private static volatile float[] sources = new float[0];
    private Set<Long> lastCells = new HashSet<>();
    private int tickCounter;
    public static int rebuilds, lastSourceCount;

    public DynamicLightsModule() {
        super("dynamic_lights", "Dynamic Lights", "Held torches, lanterns, lava and burning mobs light up the world (LambDynamicLights-like, own implementation)", Category.WORLD, false);
        INSTANCE = this;
    }

    public static boolean active() { return sources.length > 0; }

    /** Light level an item gives when held or dropped (0 = none). */
    public static int luminance(ItemStack s) {
        if (s == null || s.isEmpty()) return 0;
        if (s.isOf(Items.LAVA_BUCKET)) return 15;
        if (s.isOf(Items.BLAZE_ROD) || s.isOf(Items.NETHER_STAR)) return 10;
        if (s.isOf(Items.GLOWSTONE_DUST) || s.isOf(Items.BLAZE_POWDER) || s.isOf(Items.SPECTRAL_ARROW)) return 8;
        if (s.isOf(Items.GLOW_INK_SAC) || s.isOf(Items.GLOW_BERRIES) || s.isOf(Items.EXPERIENCE_BOTTLE)) return 7;
        if (s.isOf(Items.MAGMA_CREAM) || s.isOf(Items.PRISMARINE_CRYSTALS) || s.isOf(Items.AMETHYST_SHARD)) return 5;
        if (s.getItem() instanceof BlockItem bi) {
            try { return bi.getBlock().getDefaultState().getLuminance(); } catch (Throwable t) { return 0; }
        }
        return 0;
    }

    /** Dynamic block light at a position (0..15). Called from chunk meshing threads. */
    public static int level(BlockPos pos) {
        float[] s = sources;
        if (s.length == 0) return 0;
        double px = pos.getX() + 0.5, py = pos.getY() + 0.5, pz = pos.getZ() + 0.5;
        float best = 0;
        for (int i = 0; i + 3 < s.length; i += 4) {
            double dx = px - s[i], dy = py - s[i + 1], dz = pz - s[i + 2];
            double d2 = dx * dx + dy * dy + dz * dz;
            float lv = s[i + 3];
            if (d2 >= lv * lv) continue;
            float v = lv - (float) Math.sqrt(d2);
            if (v > best) best = v;
        }
        return Math.min(15, (int) best);
    }

    @Override protected void onDisable() { clearAll(); }

    private void clearAll() {
        sources = new float[0];
        rerender(lastCells, new HashSet<>());
        lastCells = new HashSet<>();
        lastSourceCount = 0;
    }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || dev.krivetka.client.ClientControl.destructed()) { if (sources.length > 0) clearAll(); return; }
        if (++tickCounter % rate.i() != 0) return;
        double r2 = range.get() * range.get();
        float mul = (float) (double) strength.get();
        int cap = maxSources.i();
        float[] buf = new float[cap * 4];
        int n = 0;
        Set<Long> cells = new HashSet<>();
        for (Entity e : mc.world.getEntities()) {
            if (n >= cap) break;
            if (e.squaredDistanceTo(mc.player) > r2) continue;
            int lum = 0;
            if (e instanceof LivingEntity le) {
                boolean me = e == mc.player;
                boolean allowed = me ? self.on() : (e instanceof PlayerEntity ? players.on() : mobs.on());
                if (allowed) lum = Math.max(luminance(le.getMainHandStack()), luminance(le.getOffHandStack()));
                if (me && mc.options.getPerspective().isFirstPerson() && le.isSpectator()) lum = 0;
            } else if (e instanceof ItemEntity ie && items.on()) {
                lum = luminance(ie.getStack());
            }
            if (burning.on() && e.isOnFire()) lum = 15;
            if (lum <= 0) continue;
            float lv = lum * mul;
            double y = e instanceof LivingEntity ? e.getY() + e.getHeight() * 0.6 : e.getY() + 0.3;
            buf[n * 4] = (float) e.getX(); buf[n * 4 + 1] = (float) y; buf[n * 4 + 2] = (float) e.getZ(); buf[n * 4 + 3] = lv;
            n++;
            cells.add(BlockPos.asLong((int) Math.floor(e.getX()), (int) Math.floor(y), (int) Math.floor(e.getZ())) * 16 + Math.min(15, (int) lv));
        }
        float[] next = java.util.Arrays.copyOf(buf, n * 4);
        sources = next;
        lastSourceCount = n;
        if (!cells.equals(lastCells)) { rerender(lastCells, cells); lastCells = cells; }
    }

    /** Re-mesh sections around every source cell that appeared or disappeared. */
    private static void rerender(Set<Long> old, Set<Long> now) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.worldRenderer == null) return;
        Set<Long> changed = new HashSet<>();
        for (Long c : old) if (!now.contains(c)) changed.add(c);
        for (Long c : now) if (!old.contains(c)) changed.add(c);
        for (Long c : changed) {
            int lv = (int) (c & 15);
            BlockPos p = BlockPos.fromLong(c >> 4);
            int r = Math.max(1, lv);
            mc.worldRenderer.scheduleBlockRenders(p.getX() - r, p.getY() - r, p.getZ() - r, p.getX() + r, p.getY() + r, p.getZ() + r);
            rebuilds++;
        }
    }
}
