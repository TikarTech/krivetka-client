package dev.krivetka.client.module.hud;

import dev.krivetka.client.net.ServerStats;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;

/**
 * Network Diagnostics. Shows only values the client can measure: ping and its jitter, packets per second,
 * estimated TPS and how long the server has been silent. Packet loss cannot be measured over TCP and is not shown.
 */
public final class NetworkElement extends TextElement {
    private final BoolSetting ping = bool("ping", "Ping", "Latency from the player list", true);
    private final BoolSetting jitter = bool("jitter", "Jitter", "Variation of the ping over the last minute", true);
    private final BoolSetting packets = bool("packets", "Packets", "Packets received / sent per second", true);
    private final BoolSetting tps = bool("tps", "TPS", "Estimated server TPS", true);
    private final BoolSetting stall = bool("stall", "Lag warning", "Show when the server stopped sending time updates", true);
    private final int[] samples = new int[30];
    private int sampleCount, sampleIdx;
    private long lastSample;

    public NetworkElement() { super("hud_network", "Network", "Network diagnostics: ping, jitter, packets, TPS", false, 1.0, 0.4); }

    @Override protected boolean compute(MinecraftClient mc) {
        var nh = mc.getNetworkHandler();
        if (nh == null) return false;
        var conn = nh.getConnection();
        int p = ServerStats.ping();
        long now = System.currentTimeMillis();
        if (now - lastSample > 2000 && p >= 0) { lastSample = now; samples[sampleIdx] = p; sampleIdx = (sampleIdx + 1) % samples.length; sampleCount = Math.min(samples.length, sampleCount + 1); }
        int i = 0;
        if (ping.on()) set(i++, "Ping", conn.isLocal() ? "local" : p < 0 ? "?" : p + " ms");
        if (jitter.on() && !conn.isLocal()) set(i++, "Jitter", sampleCount < 3 ? "..." : String.format("%.0f ms", jitter()));
        if (packets.on()) set(i++, "Packets", String.format("%.0f in / %.0f out", conn.getAveragePacketsReceived(), conn.getAveragePacketsSent()));
        if (tps.on()) { double t = ServerStats.tps(); set(i++, "TPS", t < 0 ? "..." : String.format("%.1f", t)); }
        if (stall.on() && ServerStats.lastTimePacket > 0) {
            long silent = now - ServerStats.lastTimePacket;
            if (silent > 2500) set(i++, "Server", String.format("no response %.1fs", silent / 1000.0));
        }
        return i > 0;
    }

    private double jitter() {
        double mean = 0; for (int k = 0; k < sampleCount; k++) mean += samples[k]; mean /= sampleCount;
        double v = 0; for (int k = 0; k < sampleCount; k++) v += (samples[k] - mean) * (samples[k] - mean);
        return Math.sqrt(v / sampleCount);
    }

    @Override protected void sample() {
        int i = 0;
        if (ping.on()) set(i++, "Ping", "48 ms");
        if (jitter.on()) set(i++, "Jitter", "6 ms");
        if (packets.on()) set(i++, "Packets", "62 in / 21 out");
        if (tps.on()) set(i++, "TPS", "20.0");
    }
}
