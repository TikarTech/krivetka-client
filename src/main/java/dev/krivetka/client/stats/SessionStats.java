package dev.krivetka.client.stats;

import com.google.gson.JsonObject;
import dev.krivetka.client.config.DataStore;
import dev.krivetka.client.events.GameEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Session and lifetime statistics shown on the KRIVETKA Profile card. Only counts what the client really observed. */
public final class SessionStats {
    private SessionStats() {}

    public static long sessionStart = System.currentTimeMillis(), worldStart;
    public static int playerKills, mobKills, deaths, blocksBroken, itemsPicked, totemsPopped, crits, hits, jumps;
    public static double damageDealt, damageTaken, distance;
    public static int bestCombo;
    private static Vec3d lastPos;
    private static int saveTimer;

    public static final GameEvents.Listener LISTENER = new GameEvents.Listener() {
        @Override public void onAttack(Entity target) { hits++; }
        @Override public void onHealthLoss(LivingEntity e, float amount, boolean byMe) { if (byMe) damageDealt += amount; }
        @Override public void onKill(LivingEntity e) { if (e instanceof PlayerEntity) playerKills++; else mobKills++; }
        @Override public void onSelfDeath() { deaths++; }
        @Override public void onTotemPop(LivingEntity e, int count) { if (e == MinecraftClient.getInstance().player) totemsPopped++; }
        @Override public void onBlockBroken(BlockPos pos, BlockState state) { blocksBroken++; }
        @Override public void onPickup(ItemStack stack, int count) { itemsPicked += count; }
        @Override public void onCrit(Entity target) { crits++; }
        @Override public void onWorldJoin() { worldStart = System.currentTimeMillis(); lastPos = null; }
    };

    public static void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) { lastPos = null; return; }
        Vec3d p = mc.player.getEntityPos();
        if (lastPos != null) {
            double d = p.distanceTo(lastPos);
            if (d < 10) distance += d; // ignore teleports
        }
        lastPos = p;
        if (++saveTimer >= 20 * 60) { saveTimer = 0; saveLifetime(); }
    }

    public static long playMillis() { return System.currentTimeMillis() - sessionStart; }

    /** Lifetime totals = stored totals + this session. */
    public static JsonObject lifetime() {
        JsonObject o = DataStore.read("stats_lifetime");
        JsonObject out = new JsonObject();
        out.addProperty("kills", get(o, "kills") + playerKills + mobKills - get(o, "_s_kills"));
        out.addProperty("deaths", get(o, "deaths") + deaths - get(o, "_s_deaths"));
        out.addProperty("blocks", get(o, "blocks") + blocksBroken - get(o, "_s_blocks"));
        out.addProperty("playtime", get(o, "playtime") + playMillis() / 1000 - get(o, "_s_playtime"));
        return out;
    }

    private static long get(JsonObject o, String k) { try { return o.has(k) ? o.get(k).getAsLong() : 0; } catch (Exception e) { return 0; } }

    /** Persists lifetime counters (session deltas since the last save are added). */
    public static void saveLifetime() {
        JsonObject o = DataStore.read("stats_lifetime");
        long sk = get(o, "_s_kills"), sd = get(o, "_s_deaths"), sb = get(o, "_s_blocks"), sp = get(o, "_s_playtime");
        String session = String.valueOf(sessionStart);
        if (!o.has("_session") || !o.get("_session").getAsString().equals(session)) { sk = sd = sb = sp = 0; }
        long kills = playerKills + mobKills, play = playMillis() / 1000;
        o.addProperty("kills", get(o, "kills") + kills - sk);
        o.addProperty("deaths", get(o, "deaths") + deaths - sd);
        o.addProperty("blocks", get(o, "blocks") + blocksBroken - sb);
        o.addProperty("playtime", get(o, "playtime") + play - sp);
        o.addProperty("_session", session);
        o.addProperty("_s_kills", kills); o.addProperty("_s_deaths", deaths); o.addProperty("_s_blocks", blocksBroken); o.addProperty("_s_playtime", play);
        DataStore.write("stats_lifetime", o);
    }

    public static String duration(long ms) {
        long s = ms / 1000, h = s / 3600, m = (s % 3600) / 60;
        return h > 0 ? h + "h " + m + "m" : m + "m " + (s % 60) + "s";
    }
}
