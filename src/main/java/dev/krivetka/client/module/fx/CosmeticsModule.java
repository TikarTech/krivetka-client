package dev.krivetka.client.module.fx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.config.DataStore;
import dev.krivetka.client.cosmetic.*;
import dev.krivetka.client.cosmetic.CosmeticDef.Cat;
import dev.krivetka.client.cosmetic.CosmeticDef.Ev;
import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.render.camera.CameraOverride;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.FileDialogs;
import dev.krivetka.client.util.ImageFiles;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * KRIVETKA cosmetic system 2.1: a loadout of catalog cosmetics (wings, auras, trails, pets, capes ...) drawn by this
 * client. Purely visual and client side: other players only see them if they run a compatible client-side component;
 * the optional "mirror" mode just draws your own look on other players locally.
 */
public final class CosmeticsModule extends Module implements WorldFx.Renderer, GameEvents.Listener {
    public static CosmeticsModule INSTANCE;
    public static final String[] OTHERS = {"Off", "Mirror mine (local)"};

    public final TextSetting state = text("state_json", "State", "Loadout, favourites and remembered settings", "", 200_000).visibleWhen(() -> false);
    public final BoolSetting lite = bool("lite", "Lite mode", "Fewer particles and segments for weak PCs; far players always use lite", false);
    public final BoolSetting hideOwn = bool("hide_own", "Hide my cosmetics", "Do not draw cosmetics on yourself (settings are kept)", false);
    public final BoolSetting fpEffects = bool("fp_effects", "Effects in first person", "Show your trails, pets, jump / hit effects while in first person", true);
    public final ModeSetting others = mode("others_mode", "Other players", "Mirror draws YOUR look on other players, only on your screen", "Off", OTHERS);
    public final NumberSetting range = num("others_range", "Render distance", "Cosmetics on players farther than this are not drawn", 48, 8, 128, 4, " m");
    public final NumberSetting maxParticles = num("max_particles", "Particle limit", "Maximum cosmetic particles alive at once", 1200, 200, 4000, 100);
    public final TextSetting capeImage = text("cape_image", "Cape image", "64x32 cape texture (PNG) for the Custom Image Cape", "", 512);
    public final ActionSetting pickCape = action("cape_pick", "Choose cape image...", "Use your own cape texture (Minecraft cape layout, 64x32)", () ->
            FileDialogs.openFile("Cape image", null, ImageFiles.PATTERNS, "Images", p -> {
                String err = ImageFiles.check(p);
                if (err != null) { Notifications.error("Cape not loaded", err); return; }
                capeImage.set(p.toAbsolutePath().toString());
                CosmeticDef d = Catalog.get("cape_custom");
                if (d != null) { loadout().add(d, d.freshParams()); save(); }
                ConfigManager.markDirty();
            }));
    public final BoolSetting capeElytra = bool("cape_elytra", "Elytra uses cape", "Show the cape design on your elytra", true);

    private Loadout active = new Loadout();
    private final Set<String> fav = new LinkedHashSet<>();
    private final Map<String, CosParams> mem = new HashMap<>();
    private boolean parsed;

    /** Studio preview override for your cape (texture name, "custom" or "none"); null = use loadout. */
    public static String previewCape;

    private final WorldCanvas canvas = new WorldCanvas();
    private final Ctx ctx = new Ctx();
    private final Map<UUID, Wearer> wearers = new HashMap<>();
    private Object lastWorld;
    /** Cosmetic ids whose renderer threw (tests / diagnostics). */
    public static final Set<String> FAILED = new LinkedHashSet<>();
    public static int lastDrawnWearers, lastEvents;

    private static final class Wearer {
        final Frame frame = new Frame();
        final Map<String, Ctx.State> states = new HashMap<>();
        final ArrayDeque<Vec3d> history = new ArrayDeque<>();
        boolean ground = true, swinging, present;
        Vec3d last = Vec3d.ZERO;
        Loadout loadout;
        Wearer(UUID id) { frame.key = id; frame.phase = (Math.abs(id.hashCode()) % 1000) / 37f; }
    }

    public CosmeticsModule() {
        super("cosmetics", "Cosmetics", "200+ wings, auras, trails, pets, capes and more (client-side visuals)", Category.COSMETICS, false);
        INSTANCE = this;
    }

    // ================================================================== state
    public Loadout loadout() { parse(); return active; }
    public Set<String> favourites() { parse(); return fav; }
    public boolean isFav(String id) { return favourites().contains(id); }
    public void toggleFav(String id) { parse(); if (!fav.remove(id)) fav.add(id); save(); }

    private void parse() {
        if (parsed) return;
        parsed = true;
        active = new Loadout(); fav.clear(); mem.clear();
        String s = state.get();
        if (s == null || s.isBlank()) return;
        try {
            JsonObject o = JsonParser.parseString(s).getAsJsonObject();
            active = Loadout.fromJson(o.get("active"));
            if (o.has("fav") && o.get("fav").isJsonArray()) for (JsonElement e : o.getAsJsonArray("fav")) if (Catalog.get(e.getAsString()) != null) fav.add(e.getAsString());
            if (o.has("mem") && o.get("mem").isJsonObject()) for (var e : o.getAsJsonObject("mem").entrySet()) {
                CosmeticDef d = Catalog.get(e.getKey());
                if (d != null && e.getValue().isJsonObject()) mem.put(d.id, d.freshParams().read(e.getValue().getAsJsonObject()));
            }
        } catch (Exception ex) { KrivetkaClient.LOG.warn("Cosmetics state unreadable, starting fresh", ex); }
    }

    /** Persists the loadout (call after every change). */
    public void save() {
        parse();
        JsonObject o = new JsonObject();
        o.add("active", active.toJson());
        JsonArray f = new JsonArray(); fav.forEach(f::add); o.add("fav", f);
        JsonObject m = new JsonObject();
        for (var e : mem.entrySet()) m.add(e.getKey(), e.getValue().toJson());
        o.add("mem", m);
        state.set(o.toString());
        ConfigManager.markDirty();
    }

    /** Parameters to use when adding: remembered user tweaks or defaults. */
    public CosParams paramsFor(CosmeticDef d) { parse(); CosParams p = mem.get(d.id); return p != null ? p.copy() : d.freshParams(); }

    /** Wear a cosmetic; returns the entries it replaced (same slot). */
    public List<Loadout.Entry> wear(CosmeticDef d) {
        parse();
        List<Loadout.Entry> rem = active.add(d, paramsFor(d));
        for (Loadout.Entry e : rem) mem.put(e.def.id, e.params.copy());
        if (!isEnabled()) setEnabled(true);
        save();
        return rem;
    }
    public void takeOff(String id) {
        parse();
        Loadout.Entry e = active.find(id);
        if (e != null) mem.put(id, e.params.copy());
        active.remove(id);
        save();
    }
    public void toggle(CosmeticDef d) { if (loadout().has(d.id)) takeOff(d.id); else wear(d); }
    public void clearAll() { parse(); for (Loadout.Entry e : active.entries) mem.put(e.def.id, e.params.copy()); active.entries.clear(); save(); }

    public void setLoadout(Loadout l, boolean merge) {
        parse();
        if (!merge) { for (Loadout.Entry e : active.entries) mem.put(e.def.id, e.params.copy()); active = new Loadout(); }
        for (Loadout.Entry e : l.entries) { active.remove(e.def.id); active.add(e.def, e.params.copy()); Loadout.Entry n = active.find(e.def.id); if (n != null) n.visible = e.visible; }
        if (!isEnabled()) setEnabled(true);
        save();
    }
    public void applyKit(Catalog.Kit k, boolean merge) { setLoadout(Catalog.loadout(k), merge); }

    // ---- user combos: config/krivetka/data/cosmetic_combos.json
    public static Map<String, Loadout> combos() {
        Map<String, Loadout> out = new LinkedHashMap<>();
        JsonObject o = DataStore.read("cosmetic_combos");
        for (var e : o.entrySet()) out.put(e.getKey(), Loadout.fromJson(e.getValue()));
        return out;
    }
    public void saveCombo(String name) {
        JsonObject o = DataStore.read("cosmetic_combos");
        o.add(name, loadout().toJson());
        DataStore.writeNow("cosmetic_combos", o);
    }
    public static void deleteCombo(String name) { JsonObject o = DataStore.read("cosmetic_combos"); o.remove(name); DataStore.writeNow("cosmetic_combos", o); }

    // ---- 2.0 migration
    @Override public void fromJson(JsonObject o) {
        super.fromJson(o);
        parsed = false;
        if (o == null || !o.has("settings") || !o.get("settings").isJsonObject()) return;
        JsonObject s = o.getAsJsonObject("settings");
        if (state.get().isBlank() && (s.has("wings_on") || s.has("cape_style") || s.has("halo_on"))) migrate(s);
    }

    private void migrate(JsonObject s) {
        parse();
        Loadout l = new Loadout();
        int col = s.has("color") ? s.get("color").getAsInt() : 0;
        boolean custom = s.has("color_mode") && "Custom".equals(s.get("color_mode").getAsString());
        java.util.function.BiConsumer<String, java.util.function.Consumer<CosParams>> add = (id, tweak) -> {
            CosmeticDef d = Catalog.get(id);
            if (d == null) return;
            CosParams p = d.freshParams();
            if (custom && col != 0) { p.c1 = col; p.palette = "Solid"; }
            if (tweak != null) tweak.accept(p);
            p.sanitize();
            l.add(d, p);
        };
        if (on(s, "wings_on")) add.accept("wings_angel", p -> { p.size = num(s, "wings_size", 1); p.speed = num(s, "wings_speed", 1); p.opacity = num(s, "wings_opacity", 85) / 100f; if (s.has("wings_glow")) p.glow = s.get("wings_glow").getAsBoolean(); });
        if (on(s, "halo_on")) add.accept("halo_classic", p -> p.size = num(s, "halo_size", 0.32f) / 0.32f);
        if (on(s, "aura_on")) {
            String st = s.has("aura_style") ? s.get("aura_style").getAsString() : "Stars";
            String id = switch (st) { case "Sparks" -> "amb_embers"; case "Hearts" -> "aura_love"; case "Snow" -> "aura_frost"; case "Bloom" -> "aura_holy"; case "Orbs" -> "aura_pulse"; default -> "aura_sparkle"; };
            add.accept(id, p -> p.rate = num(s, "aura_rate", 1));
        }
        if (on(s, "orbit_on")) add.accept("rings_orbs", p -> { p.distance = num(s, "orbit_radius", 0.8f) / 0.8f; p.speed = num(s, "orbit_speed", 1); });
        if (on(s, "rings_on")) add.accept("rings_spin", p -> p.speed = num(s, "rings_speed", 1));
        if (s.has("cape_style")) {
            String c = s.get("cape_style").getAsString();
            if (c.equals("Custom image")) add.accept("cape_custom", null);
            else if (!c.equals("None")) add.accept("cape_" + c, null);
        }
        if (s.has("others") && s.get("others").getAsBoolean()) others.set(OTHERS[1]);
        active = l;
        save();
        KrivetkaClient.LOG.info("Migrated 2.0 cosmetics to the 2.1 catalog ({} items)", l.size());
    }
    private static boolean on(JsonObject s, String k) { try { return s.has(k) && s.get(k).getAsBoolean(); } catch (Exception e) { return false; } }
    private static float num(JsonObject s, String k, float d) { try { return s.has(k) ? s.get(k).getAsFloat() : d; } catch (Exception e) { return d; } }

    // ================================================================== who wears what
    /** Loadout drawn on a player or null. */
    public Loadout loadoutFor(PlayerEntity p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (p == mc.player || (mc.player != null && p.getUuid().equals(mc.player.getUuid()))) return hideOwn.on() ? null : loadout();
        if (others.is(OTHERS[1])) return loadout();
        return null;
    }

    private boolean firstPersonSelf(PlayerEntity p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return p == mc.player && mc.options.getPerspective().isFirstPerson() && !CameraOverride.active();
    }
    private static boolean fpAllowed(CosmeticDef d) {
        return switch (d.cat) { case TRAILS, MOVEMENT, JUMP, SPAWN, HIT, PARTICLES, PETS -> true; default -> d.id.equals("kr_redtide") || d.id.equals("kr_galaxy"); };
    }

    // ================================================================== cape
    /** Cape override for the skin of a player (called from a mixin). */
    public static SkinTextures skin(PlayerEntity p, SkinTextures base) {
        CosmeticsModule m = INSTANCE;
        if (m == null || !m.isEnabled() || base == null) return base;
        MinecraftClient mc = MinecraftClient.getInstance();
        String tex = null;
        int frames = 0;
        float speed = 1;
        boolean self = mc.player != null && p.getUuid().equals(mc.player.getUuid());
        if (self && previewCape != null) {
            if (previewCape.equals("none")) return base;
            CosmeticDef d = Catalog.get("cape_" + previewCape);
            tex = d != null && d.cape != null ? d.cape : previewCape;
            frames = d != null ? d.capeFrames : 0;
        } else {
            Loadout l = m.loadoutFor(p);
            if (l == null) return base;
            for (Loadout.Entry e : l.entries) {
                if (e.visible && e.def.cape != null) { tex = e.def.cape; frames = e.def.capeFrames; speed = e.params.speed; break; }
            }
        }
        if (tex == null) return base;
        Identifier id;
        if (tex.equals("custom")) {
            if (!self) return base;
            ImageFiles.Img img = m.capeImage.get().isBlank() ? null : ImageFiles.get(Path.of(m.capeImage.get()));
            if (img == null) return base;
            id = img.id();
        } else {
            if (frames > 0) tex = tex + "_" + (int) ((System.currentTimeMillis() / 1000.0 * 8 * speed) % frames);
            id = Identifier.of(KrivetkaClient.MOD_ID, "textures/cape/" + tex + ".png");
        }
        AssetInfo.TextureAssetInfo t = new AssetInfo.TextureAssetInfo(id, id);
        return new SkinTextures(base.body(), t, m.capeElytra.on() ? t : base.elytra(), base.model(), base.secure());
    }

    // ================================================================== frame
    private void buildFrame(Wearer w, PlayerEntity p, float td) {
        Frame fr = w.frame;
        fr.pos = p.getLerpedPos(td);
        float by = MathHelper.lerpAngleDegrees(td, p.lastBodyYaw, p.bodyYaw);
        float hy = MathHelper.lerpAngleDegrees(td, p.lastHeadYaw, p.headYaw);
        float pitch = p.getLerpedPitch(td);
        fr.sneak = p.isInSneakingPose();
        fr.glide = p.isGliding();
        fr.swim = p.isInSwimmingPose();
        fr.fly = p.getAbilities().flying;
        fr.ground = p.isOnGround();
        fr.water = p.isTouchingWater();
        Vec3d v = p.getVelocity();
        Vec3d moved = p.getEntityPos().subtract(p.lastX, p.lastY, p.lastZ);
        fr.speed = Math.sqrt(moved.x * moved.x + moved.z * moved.z) * 20;
        fr.vy = v.y;
        fr.moving = fr.speed > 0.6;
        fr.sprint = p.isSprinting();
        fr.item = !p.getMainHandStack().isEmpty();
        fr.swing = MathHelper.lerp(td, p.lastHandSwingProgress, p.handSwingProgress);
        fr.self = p == MinecraftClient.getInstance().player;
        fr.gui = false; fr.mannequin = false;
        fr.height = p.getHeight();
        fr.setBody(by);
        if (fr.glide || fr.swim) fr.setHorizontal(p.getYaw(td), pitch);
        fr.setHead(hy, pitch);
        fr.history = new ArrayList<>(w.history);
    }

    private void fill(Wearer w, Loadout.Entry e, boolean liteW) {
        ctx.c = canvas; ctx.f = w.frame; ctx.p = e.params; ctx.d = e.def;
        ctx.s = w.states.computeIfAbsent(e.def.id, k -> new Ctx.State());
        ctx.time = canvas.now(); ctx.lite = liteW;
    }

    private boolean usable(PlayerEntity p, MinecraftClient mc) {
        if (p.isSpectator()) return false;
        if (p.isInvisible() && p != mc.player) return false;
        return p == mc.player || p.squaredDistanceTo(mc.player) <= range.get() * range.get();
    }

    private void event(Wearer w, Ev ev, Vec3d at) {
        if (w.loadout == null) return;
        boolean fp = false;
        for (Loadout.Entry e : w.loadout.entries) {
            if (!e.visible) continue;
            fill(w, e, lite.on());
            try { e.def.fx.event(ctx, ev, at); lastEvents++; }
            catch (Throwable t) { if (FAILED.add(e.def.id)) KrivetkaClient.LOG.error("Cosmetic {} event failed", e.def.id, t); }
        }
    }

    // ================================================================== tick
    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) { wearers.clear(); canvas.clearParticles(); return; }
        if (mc.world != lastWorld) { lastWorld = mc.world; wearers.clear(); canvas.clearParticles(); }
        if (mc.isPaused()) return;
        canvas.lite = lite.on();
        canvas.particleCap = maxParticles.i();
        Set<UUID> seen = new HashSet<>();
        for (PlayerEntity p : mc.world.getPlayers()) {
            Loadout l = loadoutFor(p);
            if (l == null || l.isEmpty() || !usable(p, mc)) continue;
            UUID id = p.getUuid();
            seen.add(id);
            Wearer w = wearers.get(id);
            boolean fresh = w == null;
            if (fresh) { w = new Wearer(id); wearers.put(id, w); }
            w.loadout = l;
            w.present = true;
            w.history.addFirst(p.getEntityPos());
            while (w.history.size() > 40) w.history.removeLast();
            buildFrame(w, p, 1f);
            boolean liteW = lite.on() || p.squaredDistanceTo(mc.player) > 24 * 24;
            boolean fpSelf = firstPersonSelf(p);
            if (fresh) event(w, Ev.SPAWN, w.frame.pos);
            else {
                if (w.ground && !w.frame.ground && w.frame.vy > 0.05) event(w, Ev.JUMP, w.frame.pos);
                if (!w.ground && w.frame.ground) event(w, Ev.LAND, w.frame.pos);
                if (p != mc.player) {
                    boolean sw = p.handSwinging && p.handSwingTicks <= 1;
                    if (sw && !w.swinging) event(w, Ev.HIT, w.frame.itemTip());
                    w.swinging = p.handSwinging;
                }
            }
            w.ground = w.frame.ground;
            w.last = w.frame.pos;
            for (Loadout.Entry e : l.entries) {
                if (!e.visible || (fpSelf && !(fpEffects.on() && fpAllowed(e.def)))) continue;
                fill(w, e, liteW);
                try { e.def.fx.tick(ctx); }
                catch (Throwable t) { if (FAILED.add(e.def.id)) KrivetkaClient.LOG.error("Cosmetic {} tick failed", e.def.id, t); }
            }
        }
        for (Iterator<Map.Entry<UUID, Wearer>> it = wearers.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Wearer> en = it.next();
            if (seen.contains(en.getKey())) continue;
            Wearer w = en.getValue();
            if (w.present) event(w, Ev.DESPAWN, w.last);
            it.remove();
        }
        canvas.tick();
    }

    @Override public void onAttack(Entity target) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        Wearer w = wearers.get(mc.player.getUuid());
        if (w == null) return;
        event(w, Ev.HIT, target.getBoundingBox().getCenter());
    }

    // ================================================================== render
    @Override public void renderWorld(float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        canvas.begin(td);
        canvas.lite = lite.on();
        int drawn = 0;
        try {
            for (PlayerEntity p : mc.world.getPlayers()) {
                Wearer w = wearers.get(p.getUuid());
                if (w == null || w.loadout == null || !usable(p, mc)) continue;
                Loadout l = loadoutFor(p);
                if (l == null) continue;
                w.loadout = l;
                buildFrame(w, p, td);
                boolean fpSelf = firstPersonSelf(p);
                boolean liteW = lite.on() || p.squaredDistanceTo(mc.player) > 24 * 24;
                drawn++;
                for (Loadout.Entry e : l.entries) {
                    if (!e.visible || (fpSelf && !(fpEffects.on() && fpAllowed(e.def)))) continue;
                    fill(w, e, liteW);
                    try { e.def.fx.draw(ctx); }
                    catch (Throwable t) { if (FAILED.add(e.def.id)) KrivetkaClient.LOG.error("Cosmetic {} failed", e.def.id, t); }
                }
            }
        } finally {
            canvas.end();
        }
        lastDrawnWearers = drawn;
    }

    // ================================================================== diagnostics
    public int quads() { return canvas.lastQuads; }
    public int particles() { return canvas.particleCount(); }
    public int wearerCount() { return wearers.size(); }

    @Override protected void onDisable() { wearers.clear(); canvas.clearParticles(); }

    /** Quick stats for the studio. */
    public String stats() {
        return loadout().size() + " worn \u2022 cost " + loadout().cost() + " \u2022 " + canvas.lastQuads + " quads \u2022 " + canvas.particleCount() + " particles";
    }

    public static List<CosmeticDef> catalog(Cat c) { return c == null ? Catalog.all() : Catalog.of(c); }
}
