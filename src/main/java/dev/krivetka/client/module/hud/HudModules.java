package dev.krivetka.client.module.hud;

import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ui.HudEditorModule;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class HudModules {
    private static final List<HudElement> ELEMENTS = new ArrayList<>();
    private HudModules() {}

    public static void registerAll(Consumer<Module> reg) {
        add(reg, new FpsElement());
        add(reg, new CoordsElement());
        add(reg, new DirectionElement());
        add(reg, new SpeedElement());
        add(reg, new BiomeElement());
        add(reg, new ServerElement());
        add(reg, new NicknameElement());
        add(reg, new ClockElement());
        add(reg, new ArmorElement());
        add(reg, new HeldItemsElement());
        add(reg, new EffectsElement());
        add(reg, new VitalsElement());
        add(reg, new TargetInfoElement());
        add(reg, new LastDamageElement());
        add(reg, new ClientNameElement());
        add(reg, new LogoElement());
        add(reg, new KeystrokesElement());
        add(reg, new CpsElement());
        add(reg, new ItemPreviewElement());
        add(reg, new CooldownsElement());
        add(reg, new WorldClockElement());
        add(reg, new DynamicIslandElement());
        add(reg, new ScoreboardElement());
        add(reg, new MinimapElement());
        add(reg, new NetworkElement());
        add(reg, new BlockInspectorElement());
        add(reg, new ComboElement());
        add(reg, new EnemyArmorElement());
        add(reg, new StopwatchElement());
        add(reg, new LootElement());
        add(reg, new DeathElement());
        add(reg, new AudioVisualizerElement());
        for (int i = 1; i <= 8; i++) add(reg, new WidgetElement(i));
    }

    private static void add(Consumer<Module> reg, HudElement e) { ELEMENTS.add(e); reg.accept(e); }
    public static List<HudElement> all() { return Collections.unmodifiableList(ELEMENTS); }

    public static List<HudGroup> groups() {
        return HudEditorModule.INSTANCE == null ? List.of() : HudEditorModule.INSTANCE.groups;
    }

    /** The group containing the element, or null. */
    public static HudGroup groupOf(HudElement e) {
        for (HudGroup g : groups()) if (g.members.contains(e.id())) return g;
        return null;
    }

    /** True if the element is drawn as a non-leading member of an active group (so it has no own box). */
    public static boolean hiddenInGroup(HudElement e, boolean preview) {
        HudGroup g = groupOf(e);
        if (g == null) return false;
        HudElement lead = g.leader(preview);
        return lead != null && lead != e;
    }

    /**
     * Packs elements that are still at their default spot so they never overlap: the top-left / top-right
     * columns stack downwards and wrap into a new column before reaching the hotbar or a moved element;
     * other default elements are nudged to the nearest free spot. Moved elements are never touched.
     */
    private static long lastSig;

    public static void layoutDefaults(boolean preview) {
        for (HudElement e : ELEMENTS) {
            HudGroup g = groupOf(e);
            if (g == null || g.leader(preview) != e) { e.groupW = 0; e.groupH = 0; }
        }
        var win = MinecraftClient.getInstance().getWindow();
        int sw = win.getScaledWidth(), sh = win.getScaledHeight();
        int toastH = !preview && HudEditorModule.INSTANCE != null && HudEditorModule.INSTANCE.avoidToasts.on() ? toastHeight() : 0;
        List<int[]> placed = new ArrayList<>();
        List<HudElement> overflow = new ArrayList<>();
        List<HudElement> pending = new ArrayList<>();
        long sig = 31L * sw + sh;
        sig = sig * 31 + toastH;
        sig = sig * 31 + (preview ? 1 : 0);
        for (HudElement e : ELEMENTS) {
            if (!e.isEnabled() || !e.hasContent(preview) || hiddenInGroup(e, preview)) continue;
            if (e.isDefaultPos()) { pending.add(e); sig = sig * 31 + e.id().hashCode(); }
            else {
                int[] r = {e.screenX(sw), e.screenY(sh), e.scaledW(), e.scaledH()};
                placed.add(r);
                sig = sig * 31 + java.util.Arrays.hashCode(r);
            }
        }
        // Sizes only grow between full re-layouts, so content that changes width with its position cannot make the layout flicker.
        boolean changed = sig != lastSig;
        for (HudElement e : pending) {
            int w = e.scaledW(), h = e.scaledH();
            if (changed || e.packW <= 0) { e.packW = w; e.packH = h; changed |= e.autoX < 0; }
            else if (w > e.packW || h > e.packH) { e.packW = Math.max(e.packW, w); e.packH = Math.max(e.packH, h); changed = true; }
        }
        if (!changed) return;
        lastSig = sig;
        for (HudElement e : ELEMENTS) { e.autoX = -1; e.autoY = -1; }
        if (toastH > 0) placed.add(new int[]{sw - 162, 0, 162, toastH}); // vanilla toasts are an obstacle for packed elements
        placed.add(new int[]{sw / 2 - 91, sh - 39, 182, 39}); // vanilla hotbar, hearts and hunger
        int bottom = sh - 42; // keep the stacked columns above the hotbar / chat line
        for (int col = 1; col <= 2; col++) {
            List<HudElement> list = new ArrayList<>();
            for (HudElement e : pending) if (e.column() == col) list.add(e);
            list.sort(java.util.Comparator.comparingDouble(e -> e.defY));
            int x = 0, y = 2, colW = 0;
            for (HudElement e : list) {
                int w = e.packW, h = e.packH;
                for (int guard = 0; guard < 400; guard++) {
                    int rx = col == 1 ? x : sw - x - w;
                    if (y + h > bottom && y > 2) { x += colW + 4; y = 2; colW = 0; continue; }
                    if (x + w > sw / 2) break; // no room left in this half: handled by the free-spot search below
                    int[] hit = hit(placed, rx, y, w, h);
                    if (hit == null) break;
                    y = hit[1] + hit[3] + 2;
                }
                int rx = col == 1 ? x : sw - x - w;
                if (x + w > sw / 2 || hit(placed, rx, y, w, h) != null) { overflow.add(e); continue; }
                e.autoX = Math.max(0, rx); e.autoY = y;
                placed.add(new int[]{e.autoX, y, w, h});
                y += h + 2; colW = Math.max(colW, w);
            }
        }
        List<HudElement> free = new ArrayList<>();
        for (HudElement e : pending) if (e.column() == 0) free.add(e);
        free.addAll(overflow);
        for (HudElement e : free) {
            int w = e.packW, h = e.packH, nx = e.naturalX(sw), ny = e.naturalY(sh);
            int bx = nx, by = ny;
            if (hit(placed, nx, ny, w, h) != null) {
                boolean found = false;
                // nearest free spot: rings of growing distance around the natural position (4 px grid)
                outer:
                for (int d = 4; d < Math.max(sw, sh); d += 4) {
                    for (int k = -d; k <= d && !found; k += 4) {
                        int[][] tries = {{nx + k, ny - d}, {nx + k, ny + d}, {nx - d, ny + k}, {nx + d, ny + k}};
                        for (int[] t : tries) {
                            if (t[0] < 0 || t[1] < 0 || t[0] + w > sw || t[1] + h > sh) continue;
                            if (hit(placed, t[0], t[1], w, h) == null) { bx = t[0]; by = t[1]; found = true; break outer; }
                        }
                    }
                }
                if (!found) { // screen is full: take the spot with the least overlap
                    long best = Long.MAX_VALUE;
                    for (int ty = 0; ty + h <= sh; ty += 6) for (int tx = 0; tx + w <= sw; tx += 6) {
                        long ov = 0;
                        for (int[] r : placed) {
                            int ox = Math.min(tx + w, r[0] + r[2]) - Math.max(tx, r[0]), oy = Math.min(ty + h, r[1] + r[3]) - Math.max(ty, r[1]);
                            if (ox > 0 && oy > 0) ov += (long) ox * oy;
                        }
                        ov = ov * 4 + Math.abs(tx - nx) + Math.abs(ty - ny);
                        if (ov < best) { best = ov; bx = tx; by = ty; }
                    }
                }
            }
            e.autoX = bx; e.autoY = by;
            placed.add(new int[]{bx, by, w, h});
        }
    }

    private static int[] hit(List<int[]> rects, int x, int y, int w, int h) {
        for (int[] r : rects) if (r[0] < x + w + 1 && r[0] + r[2] + 1 > x && r[1] < y + h + 1 && r[1] + r[3] + 1 > y) return r;
        return null;
    }

    /** Height covered by vanilla toasts (advancements, recipes, tutorials) at the top-right, in GUI px. */
    public static int toastHeight() {
        try {
            var tm = MinecraftClient.getInstance().getToastManager();
            int max = 0;
            for (Object o : tm.visibleEntries) {
                var e = (net.minecraft.client.toast.ToastManager.Entry<?>) o;
                max = Math.max(max, (e.topIndex + e.requiredSpaceCount) * 32);
            }
            return max;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** Renders all HUD elements and groups. */
    public static void renderAll(DrawContext ctx, int sw, int sh, boolean preview) {
        layoutDefaults(preview);
        int toast = !preview && HudEditorModule.INSTANCE != null && HudEditorModule.INSTANCE.avoidToasts.on() ? toastHeight() : 0;
        for (HudElement e : ELEMENTS) {
            if (!e.isEnabled()) continue;
            HudGroup g = groupOf(e);
            if (g != null) {
                HudElement lead = g.leader(preview);
                if (lead == e) { g.render(ctx, sw, sh, preview, toastShift(e, sw, toast), 0); continue; }
                if (lead != null) continue;
            }
            e.render(ctx, sw, sh, preview, toastShift(e, sw, toast), 0);
        }
    }

    /**
     * Horizontal shift that moves an element out of the vanilla toast column (top-right, 160 px wide).
     * Shifting sideways (instead of down) never pushes it into the elements below it.
     */
    private static int toastShift(HudElement e, int sw, int toastH) {
        if (toastH <= 0 || (e.autoX >= 0 && e.isDefaultPos())) return 0;
        int x = e.screenX(sw), y = e.screenY(MinecraftClient.getInstance().getWindow().getScaledHeight());
        int right = x + e.scaledW();
        if (right <= sw - 162 || y >= toastH) return 0;
        int target = sw - 164 - e.scaledW();
        return Math.max(-x, target - x);
    }

    /** True if a visible in-game HUD box intersects the rectangle (used to place notifications). */
    public static boolean occupied(int x, int y, int w, int h, int sw, int sh) {
        for (HudElement e : ELEMENTS) {
            if (!e.visible(false) || hiddenInGroup(e, false)) continue;
            int ex = e.screenX(sw), ey = e.screenY(sh), ew = e.scaledW(), eh = e.scaledH();
            if (ex < x + w && ex + ew > x && ey < y + h && ey + eh > y) return true;
        }
        return false;
    }

    public static void tick() {
        for (HudElement e : ELEMENTS) if (e.isEnabled()) {
            try { e.update(); } catch (Throwable t) { dev.krivetka.client.KrivetkaClient.LOG.warn("HUD update failed: {}", e.id(), t); }
        }
    }
}
