package dev.krivetka.client.net;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

/**
 * Server-side measurements the client can really make: TPS is estimated from how far the server clock
 * advances between world-time packets (sent every second). Ping is the latency from the player list.
 */
public final class ServerStats {
    private ServerStats() {}

    private static long lastGameTime = -1, lastNanos;
    private static final double[] SAMPLES = new double[6];
    private static int count, idx;
    public static long lastTimePacket;

    public static void onWorldTime(long gameTime) {
        long now = System.nanoTime();
        if (lastGameTime >= 0 && gameTime > lastGameTime) {
            double sec = (now - lastNanos) / 1e9;
            if (sec > 0.2 && sec < 15) {
                double tps = Math.min(20, (gameTime - lastGameTime) / sec);
                SAMPLES[idx] = tps; idx = (idx + 1) % SAMPLES.length; count = Math.min(SAMPLES.length, count + 1);
            }
        }
        lastGameTime = gameTime; lastNanos = now; lastTimePacket = System.currentTimeMillis();
    }

    public static void reset() { lastGameTime = -1; count = 0; idx = 0; }

    /** Estimated TPS, or -1 when there is not enough data (e.g. right after joining). */
    public static double tps() {
        if (count < 2 || System.currentTimeMillis() - lastTimePacket > 10_000) return -1;
        double s = 0; for (int i = 0; i < count; i++) s += SAMPLES[i];
        return s / count;
    }

    public static int ping() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null || mc.player == null) return -1;
        PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return e == null ? -1 : e.getLatency();
    }

    public static int players() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.getNetworkHandler() == null ? 0 : mc.getNetworkHandler().getListedPlayerListEntries().size();
    }

    public static String address() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.isInSingleplayer()) return "Singleplayer";
        var info = mc.getCurrentServerEntry();
        return info == null ? "Unknown" : info.address;
    }

    public static String brand() {
        MinecraftClient mc = MinecraftClient.getInstance();
        try { return mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getBrand(); } catch (Throwable t) { return null; }
    }
}
