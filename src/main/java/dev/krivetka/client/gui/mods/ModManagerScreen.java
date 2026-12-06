package dev.krivetka.client.gui.mods;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.mods.ModCatalog;
import dev.krivetka.client.mods.ModInstaller;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.FileDialogs;
import dev.krivetka.client.util.ImageFiles;
import dev.krivetka.client.util.Render2D;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.Util;

/** KRIVETKA Mod Manager: catalog, official page, download detection, validation and installation. */
public final class ModManagerScreen extends KitScreen {
    private static String tab = "catalog";
    private static String query = "", category = "all";
    private static List<ModCatalog.Entry> results = new ArrayList<>();
    private static boolean offline;
    private static CompletableFuture<List<ModCatalog.Entry>> pending;
    private static String lastSearch = null;

    private ModCatalog.Entry selected;
    // install flow
    private enum Stage { IDLE, WAITING, CHECKING, REPORT, DONE }
    private Stage stage = Stage.IDLE;
    private long waitStart;
    private final Map<Path, Long> seenSizes = new HashMap<>();
    private long lastPoll;
    private ModInstaller.Report report;
    private String status = "", statusErr = "";
    private Path folder;

    public ModManagerScreen(Screen parent) { super("KRIVETKA Mod Manager", parent); prefW = 560; prefH = 330; }

    @Override protected void init() {
        super.init();
        folder = ModInstaller.target();
        if (lastSearch == null) runSearch();
    }

    private void runSearch() {
        lastSearch = query + "|" + category;
        pending = ModCatalog.search(query, category);
        pending.thenAccept(r -> client.execute(() -> {
            results = r;
            offline = !r.isEmpty() && r.get(0).offline();
            if (r.isEmpty()) offline = false;
        }));
    }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        subtitle = folder == null ? "Папка модов не определена" : "Папка: " + Render2D.ellipsis(folder.toString(), 260);
        int x = px + 10, y = py + 32;
        chip(ctx, mx, my, x, y, 70, 16, "Каталог", tab.equals("catalog"), () -> tab = "catalog");
        chip(ctx, mx, my, x + 74, y, 96, 16, "Установленные", tab.equals("installed"), () -> tab = "installed");
        button(ctx, mx, my, px + pw - 236, y, 112, 16, "Установить из файла", 1, this::pickFile);
        button(ctx, mx, my, px + pw - 120, y, 110, 16, folder == null ? "Выбрать папку" : "Открыть папку", folder == null ? 0 : 3, () -> {
            if (folder == null) chooseFolder(); else Util.getOperatingSystem().open(folder);
        });
        if (tab.equals("installed")) installed(ctx, mx, my, y + 22);
        else catalog(ctx, mx, my, y + 22);
        pollDownloads();
    }

    // ---------------- catalog

    private void catalog(DrawContext ctx, int mx, int my, int y) {
        int listW = 220;
        field(ctx, mx, my, "q", px + 10, y, listW, 16, query, "Поиск модов", false, v -> { query = v; runSearch(); });
        int cy = y + 20, cx = px + 10;
        for (String c : ModCatalog.CATEGORIES) {
            String l = ModCatalog.CATEGORY_RU.getOrDefault(c, c);
            int bw = Render2D.width(l) + 8;
            if (cx + bw > px + 10 + listW) { cx = px + 10; cy += 15; if (cy > y + 50) break; }
            chip(ctx, mx, my, cx, cy, bw, 13, l, category.equals(c), () -> { category = c; runSearch(); resetScroll("cat"); });
            cx += bw + 2;
        }
        int top = cy + 18, h = py + ph - 12 - top;
        boolean loading = pending != null && !pending.isDone();
        if (offline) { Render2D.text(ctx, "Каталог офлайн: встроенный список", px + 12, top - 1, Theme.WARNING, false); top += 10; h -= 10; }
        int ry = beginScroll(ctx, "cat", px + 8, top, listW + 4, h);
        if (loading && results.isEmpty()) { Render2D.text(ctx, "Загрузка каталога...", px + 14, ry + 6, Theme.TEXT_DIM, false); ry += 20; }
        else if (results.isEmpty()) { Render2D.text(ctx, "Ничего не найдено", px + 14, ry + 6, Theme.TEXT_FAINT, false); ry += 20; }
        for (ModCatalog.Entry e : results) {
            int rh = 30;
            if (rowVisible(ry, rh)) {
                boolean sel = selected != null && selected.slug().equals(e.slug());
                boolean hov = Render2D.hovered(mx, my, px + 10, ry, listW, rh - 2);
                Render2D.roundRect(ctx, px + 10, ry, listW, rh - 2, 5, sel ? ColorUtil.withAlpha(Theme.accent(), 60) : hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
                icon(ctx, e, px + 14, ry + 3, 22);
                Render2D.text(ctx, Render2D.ellipsis(e.name(), listW - 40), px + 40, ry + 4, Theme.TEXT, false);
                Render2D.text(ctx, Render2D.ellipsis(e.author() + (e.downloads() > 0 ? "  \u2022  " + fmt(e.downloads()) : ""), listW - 40), px + 40, ry + 15, Theme.TEXT_FAINT, false);
                region(px + 10, ry, listW, rh - 2, b -> select(e));
            }
            ry += rh;
        }
        endScroll(ctx, ry);
        detail(ctx, mx, my, px + listW + 22, y, pw - listW - 32, py + ph - 12 - y);
    }

    private void select(ModCatalog.Entry e) {
        selected = e;
        if (stage != Stage.REPORT && stage != Stage.CHECKING) { stage = Stage.IDLE; status = ""; statusErr = ""; }
        ModCatalog.versions(e.slug());
    }

    private void icon(DrawContext ctx, ModCatalog.Entry e, int x, int y, int s) {
        Path p = ModCatalog.icon(e);
        ImageFiles.Img img = p == null ? null : ImageFiles.get(p);
        if (img != null) { ctx.drawTexture(RenderPipelines.GUI_TEXTURED, img.id(), x, y, 0, 0, s, s, img.w(), img.h(), img.w(), img.h(), 0xFFFFFFFF); return; }
        int col = ColorUtil.fromHsv((Math.abs(e.slug().hashCode()) % 360) / 360f, 0.55f, 0.75f, 255);
        Render2D.roundRect(ctx, x, y, s, s, 5, col);
        Render2D.centeredText(ctx, e.name().isEmpty() ? "?" : e.name().substring(0, 1).toUpperCase(Locale.ROOT), x + s / 2, y + s / 2 - 4, 0xFFFFFFFF, true);
    }

    private void detail(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        Render2D.roundRect(ctx, x, y, w, h, 6, Theme.SURFACE_2);
        int cx = x + 10, cy = y + 10;
        if (selected == null && stage == Stage.IDLE) {
            paragraph(ctx, "Выберите мод слева. Кнопка \"Открыть страницу\" откроет официальную страницу мода; скачанный файл будет найден автоматически в папке Загрузки, либо его можно указать вручную.", cx, cy, w - 20, Theme.TEXT_DIM);
            return;
        }
        if (selected != null) {
            icon(ctx, selected, cx, cy, 32);
            Render2D.boldText(ctx, Render2D.ellipsis(selected.name(), w - 60), cx + 40, cy + 2, Theme.TEXT);
            Render2D.text(ctx, "Автор: " + selected.author(), cx + 40, cy + 14, Theme.TEXT_DIM, false);
            Render2D.text(ctx, Render2D.ellipsis(String.join(", ", selected.categories().stream().map(c -> ModCatalog.CATEGORY_RU.getOrDefault(c, c)).toList()), w - 60), cx + 40, cy + 24, Theme.TEXT_FAINT, false);
            cy += 40;
            cy = paragraph(ctx, selected.description(), cx, cy, w - 20, Theme.TEXT);
            cy += 4;
            CompletableFuture<ModCatalog.VersionInfo> vf = ModCatalog.versions(selected.slug());
            if (!vf.isDone()) { Render2D.text(ctx, "Проверка версий...", cx, cy, Theme.TEXT_FAINT, false); cy += 11; }
            else {
                ModCatalog.VersionInfo v = vf.join();
                if (v.error() != null) { cy = paragraph(ctx, v.error(), cx, cy, w - 20, selected.offline() ? Theme.TEXT_FAINT : Theme.WARNING); }
                else {
                    Render2D.text(ctx, "Версия: " + v.version() + "   Загрузчик: " + String.join(", ", v.loaders()), cx, cy, Theme.TEXT_DIM, false); cy += 11;
                    Render2D.text(ctx, Render2D.ellipsis("Minecraft: " + String.join(", ", v.gameVersions()), w - 20), cx, cy, Theme.TEXT_DIM, false); cy += 11;
                    List<String> req = new ArrayList<>(), opt = new ArrayList<>();
                    for (ModCatalog.Dep d : v.deps()) (d.type().equals("required") ? req : opt).add(d.name());
                    cy = paragraph(ctx, "Зависимости: " + (req.isEmpty() ? "нет" : String.join(", ", req)) + (opt.isEmpty() ? "" : "   (необязательные: " + String.join(", ", opt) + ")"), cx, cy, w - 20, req.isEmpty() ? Theme.TEXT_DIM : Theme.WARNING);
                }
            }
            cy += 6;
            if (stage == Stage.IDLE || stage == Stage.DONE) {
                button(ctx, mx, my, cx, cy, 120, 18, "Открыть страницу", 0, () -> {
                    Util.getOperatingSystem().open(selected.page());
                    startWaiting();
                });
                cy += 24;
            }
        }
        flow(ctx, mx, my, cx, cy, w - 20);
    }

    // ---------------- install flow

    private void startWaiting() {
        stage = Stage.WAITING; waitStart = System.currentTimeMillis(); seenSizes.clear(); report = null; status = ""; statusErr = "";
    }

    private void flow(DrawContext ctx, int mx, int my, int x, int y, int w) {
        switch (stage) {
            case WAITING -> {
                long el = System.currentTimeMillis() - waitStart;
                Render2D.text(ctx, "Ожидание файла...", x, y, Theme.accent(), false);
                Render2D.circle(ctx, x + Render2D.width("Ожидание файла...") + 8, y + 4, 2f + (float) Math.abs(Math.sin(el / 300.0)) * 1.5f, Theme.accent());
                y = paragraph(ctx, "Скачайте мод на открывшейся странице - файл .jar будет найден автоматически", x, y + 11, w, Theme.TEXT_FAINT) + 4;
                if (el >= 5000) {
                    button(ctx, mx, my, x, y, 120, 18, "Указать файл мода", 0, this::pickFile);
                    ghostButton(ctx, mx, my, x + 126, y, 60, 18, "Отмена", () -> stage = Stage.IDLE);
                }
            }
            case CHECKING -> Render2D.text(ctx, "Проверка файла...", x, y, Theme.TEXT_DIM, false);
            case REPORT -> {
                ModInstaller.Report r = report;
                Render2D.text(ctx, Render2D.ellipsis("Файл: " + r.file.getFileName(), w), x, y, Theme.TEXT, false); y += 11;
                if (!r.name.isBlank()) { Render2D.text(ctx, Render2D.ellipsis("Мод: " + r.name, w), x, y, Theme.TEXT_DIM, false); y += 11; }
                for (String s : r.errors) y = paragraph(ctx, "\u2716 " + s, x, y, w, Theme.DANGER);
                for (String s : r.warnings) y = paragraph(ctx, "\u26A0 " + s, x, y, w, Theme.WARNING);
                for (String s : r.info) { Render2D.text(ctx, Render2D.ellipsis("\u2714 " + s, w), x, y, Theme.SUCCESS, false); y += 10; }
                if (r.existing != null) y = paragraph(ctx, "В папке уже есть этот мод: " + r.existing.getFileName() + (r.existingVersion == null ? "" : " (" + r.existingVersion + ")"), x, y, w, Theme.WARNING);
                y += 4;
                if (r.ok()) {
                    button(ctx, mx, my, x, y, 90, 18, r.existing != null ? "Заменить" : "Установить", 0, () -> {
                        if (folder == null) { chooseFolder(); return; }
                        if (r.existing != null) confirm("Заменить мод?", "Старый файл " + r.existing.getFileName() + " будет перемещён в config/krivetka/mod_backups, новый установлен в папку модов.", "Заменить", () -> doInstall(true));
                        else doInstall(false);
                    });
                    ghostButton(ctx, mx, my, x + 96, y, 70, 18, "Отмена", () -> stage = Stage.IDLE);
                } else {
                    button(ctx, mx, my, x, y, 120, 18, "Указать другой файл", 1, this::pickFile);
                    ghostButton(ctx, mx, my, x + 126, y, 60, 18, "Закрыть", () -> stage = Stage.IDLE);
                }
            }
            case DONE -> {
                y = paragraph(ctx, status, x, y, w, Theme.SUCCESS);
                paragraph(ctx, "Перезапустите игру, чтобы мод загрузился.", x, y + 1, w, Theme.TEXT_DIM);
            }
            default -> { }
        }
        if (!statusErr.isEmpty()) paragraph(ctx, statusErr, x, py + ph - 26, w, Theme.DANGER);
    }

    private void pickFile() {
        Path dl = downloadDirs().stream().findFirst().orElse(null);
        FileDialogs.openFile("Указать файл мода", dl, new String[]{"*.jar"}, "Мод Fabric (*.jar)", this::check);
    }

    private void chooseFolder() {
        FileDialogs.selectFolder("Папка модов Fabric", FabricLoader.getInstance().getGameDir(), p -> {
            ModInstaller.setUserFolder(p); folder = p;
            if (report != null) check(report.file);
        });
    }

    private void check(Path file) {
        if (file == null) return;
        stage = Stage.CHECKING; statusErr = "";
        Path f = folder;
        CompletableFuture.supplyAsync(() -> ModInstaller.validate(file, f)).thenAccept(r -> client.execute(() -> { report = r; stage = Stage.REPORT; }));
    }

    private void doInstall(boolean replace) {
        ModInstaller.Report r = report;
        String err = ModInstaller.install(r, folder, replace);
        if (err != null) { statusErr = "Ошибка установки: " + err; Notifications.error("Mod Manager", err); return; }
        status = "Мод \"" + (r.name.isBlank() ? r.id : r.name) + "\" успешно установлен!";
        Notifications.success("Mod Manager", status);
        stage = Stage.DONE; statusErr = "";
    }

    private static List<Path> downloadDirs() {
        List<Path> out = new ArrayList<>();
        Path home = Path.of(System.getProperty("user.home"));
        for (String n : new String[]{"Downloads", "Загрузки", "download", "Desktop"}) {
            try { Path p = home.resolve(n); if (Files.isDirectory(p)) out.add(p); } catch (Exception ignored) {} // name not representable in the OS charset
        }
        try { String xdg = System.getenv("XDG_DOWNLOAD_DIR"); if (xdg != null && Files.isDirectory(Path.of(xdg))) out.add(0, Path.of(xdg)); } catch (Exception ignored) {}
        return out;
    }

    /** Auto-detect: a new .jar in a downloads folder whose size stopped changing. */
    private void pollDownloads() {
        if (stage != Stage.WAITING) return;
        long now = System.currentTimeMillis();
        if (now - lastPoll < 1000) return;
        lastPoll = now;
        for (Path dir : downloadDirs()) {
            for (Path p : ModInstaller.jars(dir)) {
                try {
                    if (Files.getLastModifiedTime(p).toMillis() < waitStart - 2000) continue;
                    if (Files.exists(p.resolveSibling(p.getFileName() + ".crdownload")) || Files.exists(p.resolveSibling(p.getFileName() + ".part"))) continue;
                    long size = Files.size(p);
                    Long prev = seenSizes.put(p, size);
                    if (prev != null && prev == size && size > 0) { Notifications.info("Mod Manager", "Найден файл: " + p.getFileName()); check(p); return; }
                } catch (Exception ignored) { }
            }
        }
    }

    // ---------------- installed

    private void installed(DrawContext ctx, int mx, int my, int y) {
        List<ModContainer> mods = new ArrayList<>(FabricLoader.getInstance().getAllMods());
        mods.removeIf(m -> m.getContainingMod().isPresent() || m.getMetadata().getType().equals("builtin"));
        mods.sort(Comparator.comparing(m -> m.getMetadata().getName().toLowerCase(Locale.ROOT)));
        field(ctx, mx, my, "iq", px + 10, y, 200, 16, query, "Поиск", true, v -> query = v);
        Set<String> loadedIds = new HashSet<>();
        for (ModContainer m : FabricLoader.getInstance().getAllMods()) loadedIds.add(m.getMetadata().getId());
        List<String[]> pendingRows = new ArrayList<>();
        for (Path p : ModInstaller.jars(folder)) {
            var meta = ModInstaller.readMeta(p);
            if (meta != null && meta.has("id") && !loadedIds.contains(meta.get("id").getAsString()))
                pendingRows.add(new String[]{meta.has("name") ? meta.get("name").getAsString() : meta.get("id").getAsString(), p.getFileName().toString()});
        }
        int top = y + 22;
        int ry = beginScroll(ctx, "inst", px + 8, top, pw - 16, py + ph - 12 - top);
        String q = query.toLowerCase(Locale.ROOT);
        for (String[] pr : pendingRows) {
            if (!q.isBlank() && !pr[0].toLowerCase(Locale.ROOT).contains(q)) continue;
            Render2D.roundRect(ctx, px + 10, ry, pw - 22, 22, 5, ColorUtil.withAlpha(Theme.accent(), 40));
            Render2D.text(ctx, pr[0], px + 16, ry + 7, Theme.TEXT, false);
            String t = "Загрузится после перезапуска  \u2022  " + pr[1];
            Render2D.text(ctx, Render2D.ellipsis(t, pw - 200), px + pw - 18 - Math.min(pw - 200, Render2D.width(t)), ry + 7, Theme.TEXT_DIM, false);
            ry += 24;
        }
        for (ModContainer m : mods) {
            var md = m.getMetadata();
            if (!q.isBlank() && !(md.getName() + " " + md.getId()).toLowerCase(Locale.ROOT).contains(q)) continue;
            if (rowVisible(ry, 22)) {
                Render2D.roundRect(ctx, px + 10, ry, pw - 22, 22, 5, Theme.SURFACE_2);
                Render2D.text(ctx, Render2D.ellipsis(md.getName(), 200), px + 16, ry + 3, Theme.TEXT, false);
                Render2D.text(ctx, Render2D.ellipsis(md.getId() + "  " + md.getVersion().getFriendlyString(), 200), px + 16, ry + 12, Theme.TEXT_FAINT, false);
                String a = md.getAuthors().isEmpty() ? "" : md.getAuthors().iterator().next().getName();
                Render2D.text(ctx, Render2D.ellipsis(md.getDescription().isBlank() ? a : md.getDescription(), pw - 250), px + 226, ry + 7, Theme.TEXT_DIM, false);
            }
            ry += 24;
        }
        endScroll(ctx, ry);
    }

    private static String fmt(long n) { return n >= 1_000_000 ? String.format(Locale.ROOT, "%.1fM", n / 1e6) : n >= 1000 ? (n / 1000) + "K" : n + ""; }
}
