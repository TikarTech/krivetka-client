package dev.krivetka.client.util;

import dev.krivetka.client.net.ServerStats;
import dev.krivetka.client.stats.SessionStats;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;

/** {placeholders} for Widget Studio text widgets. Values come from live client data only. */
public final class Placeholders {
    private Placeholders() {}
    public static final Map<String, String> HELP = new LinkedHashMap<>();
    private static final Map<String, Supplier<String>> VALUES = new LinkedHashMap<>();

    private static void def(String key, String help, Supplier<String> s) { HELP.put(key, help); VALUES.put(key, s); }
    private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

    static {
        def("fps", "Frames per second", () -> String.valueOf(mc().getCurrentFps()));
        def("ping", "Latency in ms", () -> { int p = ServerStats.ping(); return p < 0 ? "?" : String.valueOf(p); });
        def("tps", "Estimated server TPS", () -> { double t = ServerStats.tps(); return t < 0 ? "?" : String.format("%.1f", t); });
        def("players", "Players online", () -> String.valueOf(ServerStats.players()));
        def("server", "Server address", ServerStats::address);
        def("x", "Block X", () -> mc().player == null ? "?" : String.valueOf(mc().player.getBlockX()));
        def("y", "Block Y", () -> mc().player == null ? "?" : String.valueOf(mc().player.getBlockY()));
        def("z", "Block Z", () -> mc().player == null ? "?" : String.valueOf(mc().player.getBlockZ()));
        def("nx", "Nether X (overworld / 8)", () -> mc().player == null ? "?" : String.valueOf(netherScale(mc().player.getX())));
        def("nz", "Nether Z", () -> mc().player == null ? "?" : String.valueOf(netherScale(mc().player.getZ())));
        def("hp", "Health", () -> mc().player == null ? "?" : String.format("%.1f", mc().player.getHealth()));
        def("food", "Hunger", () -> mc().player == null ? "?" : String.valueOf(mc().player.getHungerManager().getFoodLevel()));
        def("armor", "Armor points", () -> mc().player == null ? "?" : String.valueOf(mc().player.getArmor()));
        def("speed", "Horizontal speed, blocks/s", () -> { var p = mc().player; if (p == null) return "?"; var v = p.getVelocity(); return String.format("%.1f", Math.sqrt(v.x * v.x + v.z * v.z) * 20); });
        def("biome", "Biome id", () -> { var p = mc().player; if (p == null || mc().world == null) return "?"; return mc().world.getBiome(p.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse("?"); });
        def("dim", "Dimension", () -> mc().world == null ? "?" : mc().world.getRegistryKey().getValue().getPath());
        def("day", "In-game day", () -> mc().world == null ? "?" : String.valueOf(mc().world.getTimeOfDay() / 24000 + 1));
        def("gametime", "In-game time", () -> { if (mc().world == null) return "?"; long t = ((mc().world.getTimeOfDay() % 24000) + 24000) % 24000; return String.format("%02d:%02d", (t / 1000 + 6) % 24, t % 1000 * 60 / 1000); });
        def("time", "Real time HH:mm", () -> LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        def("name", "Your nickname", () -> mc().getSession().getUsername());
        def("cps", "Left CPS", () -> String.valueOf(Math.round(InputStats.cps(0, 1000))));
        def("rcps", "Right CPS", () -> String.valueOf(Math.round(InputStats.cps(1, 1000))));
        def("kills", "Kills this session", () -> String.valueOf(SessionStats.playerKills + SessionStats.mobKills));
        def("deaths", "Deaths this session", () -> String.valueOf(SessionStats.deaths));
        def("session", "Session length", () -> SessionStats.duration(SessionStats.playMillis()));
        def("held", "Held item name", () -> mc().player == null ? "?" : mc().player.getMainHandStack().getName().getString());
        def("light", "Light level at your feet", () -> mc().player == null || mc().world == null ? "?" : String.valueOf(mc().world.getLightLevel(mc().player.getBlockPos())));
        def("entities", "Loaded entities", () -> mc().world == null ? "?" : String.valueOf(mc().world.getRegularEntityCount()));
    }

    private static long netherScale(double v) {
        var w = mc().world;
        boolean nether = w != null && w.getRegistryKey() == net.minecraft.world.World.NETHER;
        return Math.round(nether ? v * 8 : v / 8);
    }

    /** Replaces {key} tokens; unknown tokens are kept as typed. */
    public static String apply(String template) {
        if (template.indexOf('{') < 0) return template;
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < template.length()) {
            char c = template.charAt(i);
            int end = c == '{' ? template.indexOf('}', i) : -1;
            if (end > i) {
                String key = template.substring(i + 1, end).trim().toLowerCase(java.util.Locale.ROOT);
                Supplier<String> s = VALUES.get(key);
                if (s != null) {
                    String v;
                    try { v = s.get(); } catch (Throwable t) { v = "?"; }
                    out.append(v); i = end + 1; continue;
                }
            }
            out.append(c); i++;
        }
        return out.toString();
    }
}
