package dev.krivetka.client.cosmetic;

import java.util.ArrayList;
import java.util.List;

/** One catalog entry. Rendering is done by {@link #fx}; everything else is metadata for the studio, conflicts and sync. */
public final class CosmeticDef {
    public enum Cat {
        WINGS("Wings", "\u2766"), AURAS("Auras", "\u2742"), RINGS("Rings & spheres", "\u25CE"), PARTICLES("Particles", "\u2735"),
        TRAILS("Trails", "\u27BF"), MOVEMENT("Movement", "\u27A4"), JUMP("Jump & landing", "\u21E7"), SPAWN("Spawn & despawn", "\u2726"),
        HIT("Hit effects", "\u2694"), HAND("Weapon & item", "\u2692"), HEAD("Head accessories", "\u265B"), FACE("Masks & decor", "\u263A"),
        CAPES("Capes", "\u2691"), HALOS("Halos & symbols", "\u25EF"), MAGIC("Magic & energy", "\u269B"), PETS("Companions", "\u2618"),
        KRIVETKA("KRIVETKA exclusive", "\u2605");
        public final String title, icon;
        Cat(String t, String i) { title = t; icon = i; }
    }

    public enum Rarity {
        COMMON("Common", 0xFFB8C0CC), RARE("Rare", 0xFF4FA8FF), EPIC("Epic", 0xFFB46CFF), LEGENDARY("Legendary", 0xFFFFC23D), KRIVETKA("KRIVETKA", 0xFFFF5A3C);
        public final String title; public final int color;
        Rarity(String t, int c) { title = t; color = c; }
    }

    public enum Ev { JUMP, LAND, SPAWN, DESPAWN, HIT }

    /** Renderer. draw: every frame; tick: 20 times per second (spawn particles); event: jump / land / spawn / hit ... */
    public interface Fx {
        default void draw(Ctx x) {}
        default void tick(Ctx x) {}
        default void event(Ctx x, Ev e, net.minecraft.util.math.Vec3d at) {}
    }

    // parameter flags (which sliders the studio shows)
    public static final int P_SIZE = 1, P_SPEED = 2, P_INT = 4, P_OPACITY = 8, P_DIST = 16, P_OFFSET = 32, P_ROT = 64, P_RATE = 128, P_GLOW = 256, P_COLOR = 512;
    public static final int P_BASE = P_SIZE | P_SPEED | P_INT | P_OPACITY | P_OFFSET | P_GLOW | P_COLOR;

    public final String id, name;
    public final Cat cat;
    public String desc = "";
    public Rarity rarity = Rarity.COMMON;
    public boolean exclusive;
    /** Exclusive slot: two cosmetics with the same slot cannot be worn together (the newer replaces the older). */
    public String slot;
    /** Soft zone: several cosmetics in one zone are allowed but the studio warns that they may overlap. */
    public String zone;
    public String[] parts = {};
    public final List<CosParams.Variant> variants = new ArrayList<>();
    public int uses = P_BASE;
    public final CosParams defaults = new CosParams();
    public Fx fx = new Fx() {};
    /** Cape texture base name (capes only); animated capes have frames base_0..base_(frames-1). */
    public String cape;
    public int capeFrames;
    /** Preview hints: what the thumbnail focuses on and what the demo simulates. */
    public float focusY = 0.9f, focusZoom = 1f;
    public boolean demoMove, demoHit, demoJump, demoSpawn;
    /** Approximate cost (particles / quads) used for the performance hint. */
    public int cost = 1;
    public String[] tags = {};

    CosmeticDef(String id, String name, Cat cat) { this.id = id; this.name = name; this.cat = cat; }

    // ---- builder
    public CosmeticDef desc(String d) { desc = d; return this; }
    public CosmeticDef rarity(Rarity r) { rarity = r; return this; }
    public CosmeticDef krivetka() { exclusive = true; rarity = Rarity.KRIVETKA; return this; }
    public CosmeticDef slot(String s) { slot = s; return this; }
    public CosmeticDef zone(String z) { zone = z; return this; }
    public CosmeticDef parts(String... p) { parts = p; return this; }
    public CosmeticDef uses(int u) { uses = u; return this; }
    public CosmeticDef plus(int u) { uses |= u; return this; }
    public CosmeticDef colors(int c1, int c2) { defaults.c1 = c1; defaults.c2 = c2; return this; }
    public CosmeticDef palette(String p) { defaults.palette = p; return this; }
    public CosmeticDef variants(CosParams.Variant... v) { for (var x : v) variants.add(x); return this; }
    public CosmeticDef size(float s) { defaults.size = s; return this; }
    public CosmeticDef speed(float s) { defaults.speed = s; return this; }
    public CosmeticDef glow(boolean g) { defaults.glow = g; return this; }
    public CosmeticDef fx(Fx f) { fx = f; return this; }
    public CosmeticDef focus(float y, float zoom) { focusY = y; focusZoom = zoom; return this; }
    public CosmeticDef move() { demoMove = true; return this; }
    public CosmeticDef hit() { demoHit = true; return this; }
    public CosmeticDef jump() { demoJump = true; return this; }
    public CosmeticDef spawnFx() { demoSpawn = true; return this; }
    public CosmeticDef cost(int c) { cost = c; return this; }
    public CosmeticDef tags(String... t) { tags = t; return this; }

    public CosParams freshParams() {
        CosParams p = defaults.copy();
        p.sanitize();
        return p;
    }

    /** All variants including the original colours. */
    public List<CosParams.Variant> allVariants() {
        List<CosParams.Variant> out = new ArrayList<>();
        out.add(new CosParams.Variant("Original", defaults.c1, defaults.c2, defaults.palette));
        out.addAll(variants);
        return out;
    }

    public boolean matches(String q) {
        if (q == null || q.isBlank()) return true;
        String s = q.toLowerCase(java.util.Locale.ROOT).trim();
        if (name.toLowerCase(java.util.Locale.ROOT).contains(s) || id.contains(s) || cat.title.toLowerCase(java.util.Locale.ROOT).contains(s)
                || desc.toLowerCase(java.util.Locale.ROOT).contains(s) || rarity.title.toLowerCase(java.util.Locale.ROOT).contains(s)) return true;
        for (String t : tags) if (t.contains(s)) return true;
        return false;
    }
}
