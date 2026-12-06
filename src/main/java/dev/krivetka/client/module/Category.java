package dev.krivetka.client.module;

public enum Category {
    COMBAT_VISUALS("Combat Visuals", "krivetka.category.combat_visuals"),
    PLAYER("Player", "krivetka.category.player"),
    WORLD("World", "krivetka.category.world"),
    HUD("HUD", "krivetka.category.hud"),
    ANIMATIONS("Animations", "krivetka.category.animations"),
    PARTICLES("Particles", "krivetka.category.particles"),
    UTILITY("Utility", "krivetka.category.utility"),
    COSMETICS("Cosmetics", "krivetka.category.cosmetics"),
    INTERFACE("Interface", "krivetka.category.interface"),
    MISC("Misc", "krivetka.category.misc");

    public final String fallback;
    public final String key;
    Category(String fallback, String key) { this.fallback = fallback; this.key = key; }
    public String display() { return dev.krivetka.client.util.Lang.t(key, fallback); }
}
