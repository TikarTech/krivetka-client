package dev.krivetka.client.module.player;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.LivingEntity;

/** Entity outlines using the vanilla outline (glowing) render pass. */
public final class EspModule extends Module {
    public static EspModule INSTANCE;
    public final BoolSetting players = bool("players", "Players", "Outline other players", true);
    public final BoolSetting hostile = bool("hostile", "Hostile mobs", "Outline hostile mobs", true);
    public final BoolSetting passive = bool("passive", "Passive mobs", "Outline animals and other mobs", false);
    public final BoolSetting items = bool("items", "Items", "Outline dropped items", false);
    public final ColorSetting playerColor = color("player_color", "Player color", "Outline color for players", 0xFFFF7A59);
    public final ColorSetting hostileColor = color("hostile_color", "Hostile color", "Outline color for hostile mobs", 0xFFFF3B5C);
    public final ColorSetting passiveColor = color("passive_color", "Passive color", "Outline color for passive mobs", 0xFF5CE1A0);
    public final ColorSetting itemColor = color("item_color", "Item color", "Outline color for items", 0xFFFFD25C);
    public final NumberSetting range = num("range", "Range", "Maximum distance in blocks", 64, 8, 256, 1, " m");
    public final BoolSetting multiplayer = bool("multiplayer", "Allow on servers", "Off by default. Only enable on servers whose rules allow entity outlines.", false);

    public EspModule() {
        super("esp", "Entity Outlines", "Highlights entities with a colored outline", Category.COMBAT_VISUALS, false);
        INSTANCE = this;
    }

    public static boolean allowedHere() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.isInSingleplayer() || INSTANCE.multiplayer.on();
    }

    /** @return ARGB outline color, or 0 if the entity should not be outlined. */
    public int colorFor(Entity e, double sqDist) {
        if (!isEnabled() || !allowedHere()) return 0;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (e == mc.player || e == mc.getCameraEntity()) return 0;
        double r = range.get();
        if (sqDist > r * r) return 0;
        if (e instanceof PlayerEntity) return players.on() ? playerColor.argb() | 0xFF000000 : 0;
        if (e instanceof Monster) return hostile.on() ? hostileColor.argb() | 0xFF000000 : 0;
        if (e instanceof LivingEntity) return passive.on() ? passiveColor.argb() | 0xFF000000 : 0;
        if (e instanceof ItemEntity) return items.on() ? itemColor.argb() | 0xFF000000 : 0;
        return 0;
    }
}
