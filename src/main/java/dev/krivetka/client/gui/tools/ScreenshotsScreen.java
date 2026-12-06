package dev.krivetka.client.gui.tools;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.util.ImageFiles;
import dev.krivetka.client.util.Render2D;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Util;

/** Screenshot Manager: browse, open, rename, delete and copy the path of screenshots. */
public final class ScreenshotsScreen extends KitScreen {
    private List<Path> files = new ArrayList<>();
    private Path selected;
    private long lastScan;
    private String filter = "";
    private static final SimpleDateFormat DATE = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.ROOT);

    public ScreenshotsScreen(Screen parent) { super("Screenshots", parent); prefW = 520; prefH = 320; }

    public static Path dir() { return MinecraftClient.getInstance().runDirectory.toPath().resolve("screenshots"); }

    private void scan() {
        lastScan = System.currentTimeMillis();
        List<Path> out = new ArrayList<>();
        Path d = dir();
        if (Files.isDirectory(d)) {
            try (Stream<Path> s = Files.list(d)) {
                s.filter(p -> { String n = p.getFileName().toString().toLowerCase(Locale.ROOT); return Files.isRegularFile(p) && (n.endsWith(".png") || n.endsWith(".jpg")); }).forEach(out::add);
            } catch (Exception ignored) {}
        }
        out.sort(Comparator.comparingLong((Path p) -> { try { return Files.getLastModifiedTime(p).toMillis(); } catch (Exception e) { return 0L; } }).reversed());
        files = out;
        if (selected != null && !files.contains(selected)) selected = null;
    }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        if (System.currentTimeMillis() - lastScan > 3000) scan();
        subtitle = files.size() + " files  \u2022  F2 takes a screenshot in game";
        int x = px + 10, y = py + 32;
        field(ctx, mx, my, "filter", x, y, 150, 16, filter, "Search by name...", true, v -> filter = v);
        button(ctx, mx, my, x + 156, y, 90, 16, "Open folder", 3, () -> { try { Files.createDirectories(dir()); } catch (Exception ignored) {} Util.getOperatingSystem().open(dir()); });
        button(ctx, mx, my, x + 250, y, 60, 16, "Refresh", 3, this::scan);
        int listW = pw - 190, top = y + 22, h = py + ph - 12 - top;
        List<Path> shown = new ArrayList<>();
        for (Path p : files) if (filter.isBlank() || p.getFileName().toString().toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT))) shown.add(p);
        int cols = Math.max(1, (listW - 8) / 108), cw = (listW - 8) / cols, ch = cw * 9 / 16 + 14;
        int sy = beginScroll(ctx, "shots", px + 8, top, listW, h);
        if (shown.isEmpty()) Render2D.text(ctx, files.isEmpty() ? "No screenshots yet (press F2 in game)." : "Nothing matches the search.", px + 14, sy + 6, Theme.TEXT_FAINT, false);
        for (int i = 0; i < shown.size(); i++) {
            Path p = shown.get(i);
            int cx = px + 10 + (i % cols) * cw, cy = sy + (i / cols) * (ch + 4);
            if (!rowVisible(cy, ch)) continue;
            boolean sel = p.equals(selected);
            Render2D.roundRect(ctx, cx, cy, cw - 4, ch, 4, sel ? Theme.SURFACE_3 : Theme.SURFACE_2);
            if (sel) Render2D.roundOutline(ctx, cx, cy, cw - 4, ch, 4, 1, Theme.accent());
            int tw = cw - 10, th = ch - 18;
            ImageFiles.Img t = ImageFiles.thumb(p);
            if (t != null && t.id() != null) ctx.drawTexture(RenderPipelines.GUI_TEXTURED, t.id(), cx + 3, cy + 3, 0, 0, tw, th, t.w(), t.h(), t.w(), t.h());
            else Render2D.centeredText(ctx, t == null ? "..." : "!", cx + (cw - 4) / 2, cy + th / 2, Theme.TEXT_FAINT, false);
            Render2D.text(ctx, Render2D.ellipsis(p.getFileName().toString(), cw - 10), cx + 3, cy + ch - 11, Theme.TEXT_DIM, false);
            region(cx, cy, cw - 4, ch, b -> selected = p);
        }
        endScroll(ctx, sy + ((shown.size() + cols - 1) / cols) * (ch + 4));
        int ix = px + pw - 176, iw = 166, iy = top;
        Render2D.roundRect(ctx, ix, iy, iw, h, 5, Theme.SURFACE_2);
        if (selected == null) { paragraph(ctx, "Select a screenshot to see details and actions.", ix + 8, iy + 8, iw - 16, Theme.TEXT_FAINT); return; }
        Path p = selected;
        ImageFiles.Img t = ImageFiles.thumb(p);
        int ty = iy + 6;
        if (t != null && t.id() != null) { int th = (iw - 12) * t.h() / Math.max(1, t.w()); ctx.drawTexture(RenderPipelines.GUI_TEXTURED, t.id(), ix + 6, ty, 0, 0, iw - 12, th, t.w(), t.h(), t.w(), t.h()); ty += th + 6; }
        field(ctx, mx, my, "name:" + p, ix + 6, ty, iw - 12, 16, p.getFileName().toString().replaceFirst("\\.(png|jpg)$", ""), "Name", false, v -> rename(p, v));
        ty += 20;
        try {
            Render2D.text(ctx, DATE.format(new Date(Files.getLastModifiedTime(p).toMillis())), ix + 8, ty, Theme.TEXT_DIM, false);
            Render2D.text(ctx, String.format(Locale.ROOT, "%.1f KB", Files.size(p) / 1024.0), ix + 8, ty + 11, Theme.TEXT_FAINT, false);
        } catch (Exception ignored) {}
        ty += 26;
        button(ctx, mx, my, ix + 6, ty, iw - 12, 16, "Open", 0, () -> Util.getOperatingSystem().open(p));
        ty += 20;
        button(ctx, mx, my, ix + 6, ty, iw - 12, 16, "Copy path", 3, () -> { client.keyboard.setClipboard(p.toAbsolutePath().toString()); Notifications.info("Screenshots", "Path copied to clipboard"); });
        ty += 20;
        button(ctx, mx, my, ix + 6, ty, iw - 12, 16, "Delete", 2, () -> confirm("Delete screenshot?", p.getFileName().toString(), "Delete", () -> {
            try { ImageFiles.releaseThumb(p); Files.deleteIfExists(p); selected = null; scan(); Notifications.success("Screenshots", "Deleted"); }
            catch (Exception e) { Notifications.error("Screenshots", "Cannot delete: " + e.getMessage()); }
        }));
    }

    private void rename(Path p, String v) {
        String n = v.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
        if (n.isEmpty()) return;
        String ext = p.getFileName().toString().endsWith(".jpg") ? ".jpg" : ".png";
        Path target = p.resolveSibling(n + ext);
        if (target.equals(p)) return;
        if (Files.exists(target)) { Notifications.warn("Screenshots", "A file with this name already exists"); return; }
        try { ImageFiles.releaseThumb(p); Files.move(p, target); selected = target; scan(); Notifications.success("Screenshots", "Renamed to " + target.getFileName()); }
        catch (Exception e) { Notifications.error("Screenshots", "Cannot rename: " + e.getMessage()); }
    }

    @Override public void removed() { ImageFiles.releaseThumbs(); super.removed(); }
}
