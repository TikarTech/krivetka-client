package dev.krivetka.client.cosmetic;

import dev.krivetka.client.cosmetic.CosmeticDef.Cat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The cosmetic catalog: every cosmetic definition plus ready-made kits. */
public final class Catalog {
    private Catalog() {}
    private static final Map<String, CosmeticDef> BY_ID = new LinkedHashMap<>();
    private static final List<CosmeticDef> ALL = new ArrayList<>();
    public static final List<Kit> KITS = new ArrayList<>();
    private static boolean loaded;

    /** A ready-made kit: list of cosmetic ids with optional colour variant names. */
    public record Kit(String id, String name, String desc, boolean krivetka, String[] items, CosParams.Variant colors) {}

    static CosmeticDef def(String id, String name, Cat cat) {
        CosmeticDef d = new CosmeticDef(id, name, cat);
        if (BY_ID.put(id, d) != null) throw new IllegalStateException("Duplicate cosmetic id " + id);
        ALL.add(d);
        return d;
    }

    static void kit(String id, String name, String desc, boolean krivetka, CosParams.Variant colors, String... items) {
        KITS.add(new Kit(id, name, desc, krivetka, items, colors));
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        CatWings.register();
        CatAura.register();
        CatMotion.register();
        CatWear.register();
        CatPets.register();
        CatShrimp.register();
        Kits.register();
    }

    public static List<CosmeticDef> all() { load(); return Collections.unmodifiableList(ALL); }
    public static CosmeticDef get(String id) { load(); return id == null ? null : BY_ID.get(id); }
    public static List<CosmeticDef> of(Cat c) { load(); List<CosmeticDef> o = new ArrayList<>(); for (CosmeticDef d : ALL) if (d.cat == c) o.add(d); return o; }
    public static List<CosmeticDef> exclusives() { load(); List<CosmeticDef> o = new ArrayList<>(); for (CosmeticDef d : ALL) if (d.exclusive) o.add(d); return o; }
    public static Kit kit(String id) { load(); for (Kit k : KITS) if (k.id.equals(id)) return k; return null; }

    /** Builds a loadout from a kit (colour variant applied to every item unless null). */
    public static Loadout loadout(Kit k) {
        Loadout l = new Loadout();
        for (String id : k.items) {
            CosmeticDef d = get(id);
            if (d == null) continue;
            CosParams p = d.freshParams();
            if (k.colors != null && (d.uses & CosmeticDef.P_COLOR) != 0 && d.cape == null) { p.c1 = k.colors.c1(); p.c2 = k.colors.c2(); p.palette = k.colors.palette(); }
            l.add(d, p);
        }
        return l;
    }
}
