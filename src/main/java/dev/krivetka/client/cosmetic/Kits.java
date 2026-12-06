package dev.krivetka.client.cosmetic;

import static dev.krivetka.client.cosmetic.CosParams.*;

/** Ready-made kits: hand-picked combinations that work well together. */
final class Kits {
    private Kits() {}

    static void register() {
        Catalog.kit("angel", "Angel", "White wings, a holy halo and soft light", false, HOLY, "wings_angel", "halo_classic", "aura_holy", "jump_ring", "cape_frost");
        Catalog.kit("demon", "Demon", "Bat wings, horns and shadow flames", false, null, "wings_demon", "head_horns", "aura_shadow", "magic_soulflames", "hit_slash", "cape_crimson");
        Catalog.kit("frost", "Frost Queen", "Ice wings, frozen crown and snowfall", false, ICE, "wings_frost", "head_crown", "aura_frost", "amb_snowcloud", "hand_frost", "cape_frost");
        Catalog.kit("inferno", "Inferno", "Phoenix wings, flame aura and a fire trail", false, FIRE, "wings_phoenix", "aura_flame", "trail_fire", "move_sprintflames", "hand_flame", "cape_anim_flame");
        Catalog.kit("ocean", "Ocean", "Bubbles, jellyfish and water ripples", false, OCEAN, "pet_jelly", "aura_bubbles", "move_ripples", "jump_splash", "rings_helix", "cape_ocean");
        Catalog.kit("forest", "Forest Spirit", "Leaf wings, flower crown and fireflies", false, NATURE, "wings_leaf", "head_flowers", "amb_fireflies", "amb_leaves", "trail_footprints", "cape_emerald");
        Catalog.kit("cyber", "Cyber", "Mech wings, visor, drone and pixel trail", false, NEON, "wings_mech", "face_visor", "pet_drone", "trail_pixel", "hit_pixel", "cape_neon");
        Catalog.kit("arcane", "Arcane Mage", "Wizard hat, magic book, rune belt and magic circle", false, VOID, "head_wizard", "pet_book", "rings_runebelt", "magic_circle", "hand_enchant", "jump_runes", "cape_galaxy");
        Catalog.kit("royal", "Royal", "Crown, golden aura and a royal cape", false, GOLD, "head_crown", "aura_midas", "rings_saturn", "sym_crown", "cape_royal");
        Catalog.kit("party", "Party", "Party hat, confetti, music notes and hearts", false, null, "head_party", "amb_confetti", "trail_music", "jump_hearts", "hit_hearts", "pet_duck");
        Catalog.kit("galaxy", "Galaxy", "Void wings, starfield and a black hole", false, VOID, "wings_void", "aura_starfield", "magic_blackhole", "trail_stars", "pet_planet", "cape_anim_galaxy");
        Catalog.kit("sakura", "Sakura", "Butterfly wings, falling petals and pink hearts", false, ROSE, "wings_butterfly", "amb_sakura", "amb_butterflies", "trail_hearts", "pet_fairy", "cape_sakura");
        // KRIVETKA exclusive kits
        Catalog.kit("kr_classic", "KRIVETKA Classic", "The signature look: ember wings, KRIVETKA halo and cape", true, KRIVETKA, "wings_ember", "halo_krivetka", "aura_ember", "trail_redtide", "cape_krivetka");
        Catalog.kit("kr_lord", "Shrimp Lord", "Shrimp hat, golden idol, Krevetych and a shrimp storm", true, null, "head_shrimphat", "kr_idol", "pet_shrimp", "kr_storm", "hit_shrimp", "cape_shrimp");
        Catalog.kit("kr_tide", "Red Tide", "Coral wings, red tide waves and shrimp rain", true, KRIVETKA, "wings_coral", "kr_redtide", "amb_shrimpbubbles", "spawn_shrimprain", "jump_splash", "cape_anim_krivetka");
        Catalog.kit("kr_plasma", "Plasma Krill", "Plasma crown, krill galaxy and plasma aura", true, null, "kr_plasmacrown", "kr_galaxy", "aura_plasma", "rings_krill", "trail_krill", "wings_shrimp", "cape_krivetka_neon");
        Catalog.kit("kr_ascend", "Ember Ascension", "Rise in a pillar of orange-red fire", true, KRIVETKA, "kr_ascension", "wings_ember", "head_antennae", "move_contrails", "cape_anim_krivetka");
    }
}
