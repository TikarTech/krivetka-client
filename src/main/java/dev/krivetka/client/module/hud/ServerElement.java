package dev.krivetka.client.module.hud;

import dev.krivetka.client.net.ServerStats;
import dev.krivetka.client.setting.BoolSetting;
import net.minecraft.client.MinecraftClient;

/** Server Info HUD: address, ping, TPS (estimated from world-time packets), players, server brand. */
public final class ServerElement extends TextElement {
    private final BoolSetting ip = bool("ip", "Address", "Show the server address", true);
    private final BoolSetting ping = bool("ping", "Ping", "Show latency", true);
    private final BoolSetting tps = bool("tps", "TPS", "Server ticks per second, estimated from world-time updates", true);
    private final BoolSetting players = bool("players", "Players", "Show online player count", true);
    private final BoolSetting brand = bool("brand", "Server software", "Server brand reported by the server (e.g. Paper)", false);
    public ServerElement() { super("hud_server", "Server Info", "Server address, ping, TPS, players and brand", false, 1.0, 0.0); }
    @Override protected boolean compute(MinecraftClient mc) {
        int i = 0;
        if (ip.on()) set(i++, "Server", ServerStats.address());
        if (ping.on() && !mc.isInSingleplayer()) { int p = ServerStats.ping(); set(i++, "Ping", p < 0 ? "?" : p + " ms"); }
        if (tps.on()) { double t = ServerStats.tps(); set(i++, "TPS", t < 0 ? "..." : String.format("%.1f", t)); }
        if (players.on()) set(i++, "Players", Integer.toString(ServerStats.players()));
        if (brand.on()) { String b = ServerStats.brand(); set(i++, "Brand", b == null ? "?" : b); }
        return i > 0;
    }
    @Override protected void sample() {
        int i = 0;
        if (ip.on()) set(i++, "Server", "play.example.net");
        if (ping.on()) set(i++, "Ping", "42 ms");
        if (tps.on()) set(i++, "TPS", "19.8");
        if (players.on()) set(i++, "Players", "17");
        if (brand.on()) set(i++, "Brand", "Paper");
    }
}
