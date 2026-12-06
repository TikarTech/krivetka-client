package dev.krivetka.client.module.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

public final class BiomeElement extends TextElement {
    private String cachedId = "";
    private String cachedName = "";
    public BiomeElement() { super("hud_biome", "Biome", "Biome you are standing in", false, 0.0, 0.22); }
    @Override protected boolean compute(MinecraftClient mc) {
        var entry = mc.world.getBiome(mc.player.getBlockPos());
        String id = entry.getKey().map(k -> k.getValue().toString()).orElse("unknown");
        if (!id.equals(cachedId)) {
            cachedId = id;
            var key = entry.getKey();
            cachedName = key.isPresent() ? Text.translatable("biome." + key.get().getValue().getNamespace() + "." + key.get().getValue().getPath()).getString() : "Unknown";
        }
        set(0, "Biome", cachedName);
        return true;
    }
    @Override protected void sample() { set(0, "Biome", "Cherry Grove"); }
}
