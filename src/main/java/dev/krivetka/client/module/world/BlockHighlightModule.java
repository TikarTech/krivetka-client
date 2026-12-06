package dev.krivetka.client.module.world;

import dev.krivetka.client.mixin.InteractionManagerAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

/** Block Highlight: replaces the black block outline with a themed outline / fill, smooth movement and mining progress. */
public final class BlockHighlightModule extends Module implements WorldFx.Renderer {
    public static BlockHighlightModule INSTANCE;
    public final ModeSetting style = mode("style", "Style", "Look of the block highlight", "Both", "Outline", "Fill", "Both", "Glow", "Neon", "Corners", "Gradient");
    public final ActionSetting gallery = action("gallery", "Style gallery...", "Pick block and item highlight styles with previews", BlockHighlightModule::openGallery);
    public final BoolSetting items = bool("items", "Inventory item highlight", "Custom highlight of the hovered inventory slot", true);
    public final ModeSetting itemStyle = mode("item_style", "Item highlight style", "Look of the hovered slot", "Glow", "Glow", "Outline", "Fill", "Underline", "Vanilla").visibleWhen(items::on);
    public final ModeSetting colorMode = mode("color_mode", "Colours", "", "Theme", FxColor.MODES);
    public final ColorSetting color = color("color", "Custom colour", "", 0xFFFF7AB6).visibleWhen(() -> colorMode.is("Custom"));
    public final NumberSetting width = num("width", "Outline width", "", 2, 1, 6, 0.5, " px").visibleWhen(() -> !style.is("Fill") && !style.is("Gradient"));
    public final NumberSetting fillAlpha = num("fill_alpha", "Fill opacity", "", 22, 5, 80, 1, "%").visibleWhen(() -> !style.is("Outline") && !style.is("Corners"));
    public final BoolSetting smooth = bool("smooth", "Smooth movement", "The box glides between blocks", true);
    public final BoolSetting pulse = bool("pulse", "Pulse", "Gently pulsing opacity", false);
    public final BoolSetting progress = bool("progress", "Mining progress", "The fill grows while you break the block", true);
    public final BoolSetting throughWalls = bool("through_walls", "Visible through blocks", "", false);
    private Box shown;

    public BlockHighlightModule() {
        super("block_highlight", "Block Highlight", "Custom outline and fill for the block you are looking at", Category.WORLD, false);
        INSTANCE = this;
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((ctx, state) -> !isEnabled());
    }

    @Override public void renderWorld(float td) {
        MinecraftClient mc = MinecraftClient.getInstance();
        HitResult hr = mc.crosshairTarget;
        if (!(hr instanceof BlockHitResult bh) || hr.getType() != HitResult.Type.BLOCK || mc.world == null || mc.options.hudHidden) { shown = null; return; }
        BlockPos pos = bh.getBlockPos();
        var st = mc.world.getBlockState(pos);
        var shape = st.getOutlineShape(mc.world, pos);
        if (shape.isEmpty()) { shown = null; return; }
        Box target = shape.getBoundingBox().offset(pos).expand(0.002);
        if (shown == null || !smooth.on()) shown = target;
        else {
            double k = 0.35;
            shown = new Box(lerp(shown.minX, target.minX, k), lerp(shown.minY, target.minY, k), lerp(shown.minZ, target.minZ, k),
                    lerp(shown.maxX, target.maxX, k), lerp(shown.maxY, target.maxY, k), lerp(shown.maxZ, target.maxZ, k));
        }
        int c = FxColor.get(colorMode.get(), color.argb(), 0) | 0xFF000000;
        float pa = pulse.on() ? (float) (0.65 + 0.35 * Math.sin(System.currentTimeMillis() / 250.0)) : 1f;
        float prog = 0;
        if (progress.on() && mc.interactionManager != null && mc.interactionManager.isBreakingBlock()) {
            var acc = (InteractionManagerAccessor) mc.interactionManager;
            if (pos.equals(acc.krivetka$pos())) prog = acc.krivetka$progress();
        }
        int c2 = FxColor.get(colorMode.get(), color.argb(), 0.5f) | 0xFF000000;
        String stl = style.get();
        if (stl.equals("Glow") || stl.equals("Neon")) {
            var g = FxDraw.begin("white", true, throughWalls.on());
            for (int i = 1; i <= 3; i++) FxDraw.box(g, shown.expand(0.004 * i), width.f() * 0.006f * (1 + i * 1.6f), ColorUtil.withAlpha(stl.equals("Neon") && i == 2 ? c2 : c, (int) (70 / i * pa)));
            FxDraw.box(g, shown, width.f() * 0.006f, ColorUtil.withAlpha(ColorUtil.lerp(c, 0xFFFFFFFF, 0.4f), (int) (255 * pa)));
            if (stl.equals("Neon")) FxDraw.boxFill(g, shown, ColorUtil.withAlpha(c2, (int) (fillAlpha.get() * 1.2 * pa)));
            FxDraw.end();
            if (prog > 0) { var f = FxDraw.begin("white", false, throughWalls.on()); FxDraw.boxFill(f, scaled(shown, prog), ColorUtil.withAlpha(c, 80)); FxDraw.end(); }
            return;
        }
        if (stl.equals("Corners")) {
            var g = FxDraw.begin("white", true, throughWalls.on());
            corners(g, shown, width.f() * 0.007f, ColorUtil.withAlpha(c, (int) (240 * pa)));
            if (prog > 0) FxDraw.boxFill(g, scaled(shown, prog), ColorUtil.withAlpha(c, 70));
            FxDraw.end();
            return;
        }
        if (stl.equals("Gradient")) {
            var g = FxDraw.begin("white", false, throughWalls.on());
            int fa = (int) (fillAlpha.get() * 2.55 * pa * 1.6);
            gradientBox(g, shown, ColorUtil.withAlpha(c, Math.min(255, fa)), ColorUtil.withAlpha(c2, 0));
            if (prog > 0) FxDraw.boxFill(g, scaled(shown, prog), ColorUtil.withAlpha(c2, 90));
            FxDraw.end();
            return;
        }
        var vc = FxDraw.begin("white", true, throughWalls.on());
        if (!style.is("Outline")) {
            int fa = (int) (fillAlpha.get() * 2.55 * pa);
            FxDraw.boxFill(vc, shown, ColorUtil.withAlpha(c, fa));
            if (prog > 0) {
                Box b = shown;
                double cx = (b.minX + b.maxX) / 2, cy = (b.minY + b.maxY) / 2, cz = (b.minZ + b.maxZ) / 2;
                double s = prog;
                Box inner = new Box(cx + (b.minX - cx) * s, cy + (b.minY - cy) * s, cz + (b.minZ - cz) * s, cx + (b.maxX - cx) * s, cy + (b.maxY - cy) * s, cz + (b.maxZ - cz) * s);
                FxDraw.boxFill(vc, inner, ColorUtil.withAlpha(ColorUtil.lerp(c, 0xFFFFFFFF, 0.3f), 90));
            }
        }
        if (!style.is("Fill")) FxDraw.box(vc, shown, width.f() * 0.006f, ColorUtil.withAlpha(c, (int) (230 * pa)));
        FxDraw.end();
    }
    private static double lerp(double a, double b, double k) { return a + (b - a) * k; }

    private static Box scaled(Box b, double s) {
        double cx = (b.minX + b.maxX) / 2, cy = (b.minY + b.maxY) / 2, cz = (b.minZ + b.maxZ) / 2;
        return new Box(cx + (b.minX - cx) * s, cy + (b.minY - cy) * s, cz + (b.minZ - cz) * s, cx + (b.maxX - cx) * s, cy + (b.maxY - cy) * s, cz + (b.maxZ - cz) * s);
    }

    private static void corners(net.minecraft.client.render.VertexConsumer vc, Box b, float w, int c) {
        double lx = (b.maxX - b.minX) * 0.25, ly = (b.maxY - b.minY) * 0.25, lz = (b.maxZ - b.minZ) * 0.25;
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? b.minX : b.maxX, y = (i & 2) == 0 ? b.minY : b.maxY, z = (i & 4) == 0 ? b.minZ : b.maxZ;
            double sx = (i & 1) == 0 ? 1 : -1, sy = (i & 2) == 0 ? 1 : -1, sz = (i & 4) == 0 ? 1 : -1;
            var p = new net.minecraft.util.math.Vec3d(x, y, z);
            FxDraw.line(vc, p, p.add(sx * lx, 0, 0), w, c, c);
            FxDraw.line(vc, p, p.add(0, sy * ly, 0), w, c, c);
            FxDraw.line(vc, p, p.add(0, 0, sz * lz), w, c, c);
        }
    }

    private static void gradientBox(net.minecraft.client.render.VertexConsumer vc, Box b, int bottom, int top) {
        double x0 = b.minX, y0 = b.minY, z0 = b.minZ, x1 = b.maxX, y1 = b.maxY, z1 = b.maxZ;
        FxDraw.quad(vc, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, bottom, bottom, top, top, 0, 1);
        FxDraw.quad(vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, bottom, bottom, top, top, 0, 1);
        FxDraw.quad(vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, bottom, bottom, top, top, 0, 1);
        FxDraw.quad(vc, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, bottom, bottom, top, top, 0, 1);
        FxDraw.quad(vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, bottom, bottom, bottom, bottom, 0, 1);
    }

    /** Inventory slot highlight (replaces the vanilla white square). Returns true when drawn. */
    public static boolean slotHighlight(net.minecraft.client.gui.DrawContext ctx, int x, int y, boolean front) {
        BlockHighlightModule m = INSTANCE;
        if (m == null || !m.isEnabled() || !m.items.on() || m.itemStyle.is("Vanilla") || dev.krivetka.client.ClientControl.destructed()) return false;
        if (front) return true;
        int c = FxColor.get(m.colorMode.get(), m.color.argb(), 0) | 0xFF000000;
        switch (m.itemStyle.get()) {
            case "Outline" -> dev.krivetka.client.util.Render2D.roundOutline(ctx, x - 1, y - 1, 18, 18, 3, 1.2f, c);
            case "Fill" -> dev.krivetka.client.util.Render2D.roundRect(ctx, x - 1, y - 1, 18, 18, 3, ColorUtil.withAlpha(c, 110));
            case "Underline" -> { dev.krivetka.client.util.Render2D.roundRect(ctx, x, y, 16, 16, 2, 0x30FFFFFF); dev.krivetka.client.util.Render2D.roundRect(ctx, x + 2, y + 15, 12, 2, 1, c); }
            default -> {
                dev.krivetka.client.util.Render2D.glow(ctx, x - 1, y - 1, 18, 18, 3, 5, ColorUtil.withAlpha(c, 170));
                dev.krivetka.client.util.Render2D.roundRect(ctx, x - 1, y - 1, 18, 18, 3, ColorUtil.withAlpha(c, 60));
                dev.krivetka.client.util.Render2D.roundOutline(ctx, x - 1, y - 1, 18, 18, 3, 1, ColorUtil.withAlpha(c, 230));
            }
        }
        return true;
    }

    public static void openGallery() {
        BlockHighlightModule m = INSTANCE;
        var mc = MinecraftClient.getInstance();
        java.util.List<String> opts = java.util.List.of("Outline", "Fill", "Both", "Glow", "Neon", "Corners", "Gradient");
        dev.krivetka.client.gui.kit.GalleryScreen.open(new dev.krivetka.client.gui.kit.GalleryScreen("Block highlight styles", mc.currentScreen, opts, m.style::get, m.style::set,
                (ctx, o, x, y, w, h) -> {
                    ctx.fill(x, y, x + w, y + h, 0xFF1C2430);
                    int s = Math.min(w, h) / 2, cx = x + w / 2, cy = y + h / 2;
                    int c = FxColor.get(m.colorMode.get(), m.color.argb(), 0) | 0xFF000000, c2 = FxColor.get(m.colorMode.get(), m.color.argb(), 0.5f) | 0xFF000000;
                    // isometric-ish cube
                    ctx.fill(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2, 0xFF6B8F4E);
                    ctx.fill(cx - s / 2, cy - s / 2, cx + s / 2, cy - s / 3, 0xFF7FAA5C);
                    int bx = cx - s / 2 - 1, by = cy - s / 2 - 1, bs = s + 2;
                    switch (o) {
                        case "Fill" -> ctx.fill(bx, by, bx + bs, by + bs, ColorUtil.withAlpha(c, 70));
                        case "Glow" -> { dev.krivetka.client.util.Render2D.glow(ctx, bx, by, bs, bs, 0, 6, ColorUtil.withAlpha(c, 200)); ctx.drawStrokedRectangle(bx, by, bs, bs, c); }
                        case "Neon" -> { dev.krivetka.client.util.Render2D.glowGradient(ctx, bx, by, bs, bs, 0, 7, c, c2); ctx.fill(bx, by, bx + bs, by + bs, ColorUtil.withAlpha(c2, 50)); ctx.drawStrokedRectangle(bx, by, bs, bs, 0xFFFFFFFF); }
                        case "Corners" -> { int l = bs / 4; for (int i = 0; i < 4; i++) { int qx = (i & 1) == 0 ? bx : bx + bs - 1, qy = (i & 2) == 0 ? by : by + bs - 1, sx = (i & 1) == 0 ? 1 : -1, sy = (i & 2) == 0 ? 1 : -1;
                            ctx.fill(Math.min(qx, qx + sx * l), qy, Math.max(qx, qx + sx * l) + 1, qy + 1, c); ctx.fill(qx, Math.min(qy, qy + sy * l), qx + 1, Math.max(qy, qy + sy * l) + 1, c); } }
                        case "Gradient" -> ctx.fillGradient(bx, by, bx + bs, by + bs, ColorUtil.withAlpha(c2, 0), ColorUtil.withAlpha(c, 150));
                        case "Both" -> { ctx.fill(bx, by, bx + bs, by + bs, ColorUtil.withAlpha(c, 60)); ctx.drawStrokedRectangle(bx, by, bs, bs, c); }
                        default -> ctx.drawStrokedRectangle(bx, by, bs, bs, c);
                    }
                }, m, null, "block outline styles and inventory slot highlight"));
    }
}
