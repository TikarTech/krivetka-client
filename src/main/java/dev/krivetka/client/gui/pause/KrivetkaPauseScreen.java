package dev.krivetka.client.gui.pause;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.gui.KrivetkaScreen;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.clickgui.ClickGuiScreen;
import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.gui.widget.KButton;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.module.ui.PauseMenuModule;
import dev.krivetka.client.util.Anim;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.OpenToLanScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.multiplayer.SocialInteractionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** KRIVETKA pause menu. Replaces {@link GameMenuScreen} when it would show its menu (not for F3+Esc). */
public class KrivetkaPauseScreen extends Screen implements KrivetkaScreen {
    private final List<KButton> rows = new ArrayList<>();
    private final Anim fade = new Anim(0);
    private long openedAt;
    private int panelX, panelY, panelW, panelH;
    private KButton exitButton;

    public KrivetkaPauseScreen() { super(Text.translatable("menu.game")); }

    @Override protected void init() {
        rows.clear();
        openedAt = System.currentTimeMillis();
        PauseMenuModule m = PauseMenuModule.INSTANCE;
        if (m == null || !m.animations.on()) fade.set(1);
        boolean sp = client.isInSingleplayer();
        boolean lan = client.isIntegratedServerRunning() && client.getServer() != null && !client.getServer().isRemote();

        int bw = Math.min(200, Math.max(150, width / 3)), bh = 20, gap = 4;
        int count = 6 + (lan ? 1 : 0) + (!sp ? 1 : 0);
        int total = count * bh + (count - 1) * gap + 8;
        if (60 + total > height - 12) { bh = 16; gap = 3; total = count * bh + (count - 1) * gap + 8; }
        panelW = bw + 24;
        panelH = total + 58;
        boolean center = m != null && "Center".equals(m.layout.get());
        panelX = center ? width / 2 - panelW / 2 : Math.max(12, Math.min(40, width / 16));
        panelY = Math.max(6, height / 2 - panelH / 2);
        int x = panelX + 12;
        int y = panelY + 50;

        y = row("Back to game", KButton.Style.PRIMARY, x, y, bw, bh, gap, () -> { client.setScreen(null); client.mouse.lockCursor(); });
        // Two half-width buttons
        int hw = (bw - gap) / 2;
        KButton adv = addDrawableChild(new KButton(x, y, hw, bh, "Advancements", KButton.Style.SECONDARY,
                () -> client.setScreen(new AdvancementsScreen(client.player.networkHandler.getAdvancementHandler(), this))));
        KButton st = addDrawableChild(new KButton(x + hw + gap, y, bw - hw - gap, bh, "Statistics", KButton.Style.SECONDARY,
                () -> client.setScreen(new StatsScreen(this, client.player.getStatHandler()))));
        rows.add(adv); rows.add(st);
        y += bh + gap;
        y = row("Options...", KButton.Style.SECONDARY, x, y, bw, bh, gap, () -> client.setScreen(new OptionsScreen(this, client.options)));
        y = row("Client settings", KButton.Style.SECONDARY, x, y, bw, bh, gap, () -> client.setScreen(dev.krivetka.client.module.ui.ClickGuiModule.create(this)));
        if (lan) y = row("Open to LAN", KButton.Style.SECONDARY, x, y, bw, bh, gap, () -> client.setScreen(new OpenToLanScreen(this)));
        if (!sp) y = row("Player Reporting", KButton.Style.SECONDARY, x, y, bw, bh, gap, () -> client.setScreen(new SocialInteractionsScreen(this)));
        y += 4;
        String exitLabel = ScreenTexts.returnToMenuOrDisconnect(sp).getString();
        exitButton = new KButton(x, y, bw, bh, exitLabel, KButton.Style.DANGER, this::exitWorld);
        addDrawableChild(exitButton); rows.add(exitButton);
        y += bh + gap;
        row("Quit game", KButton.Style.GHOST, x, y, bw, bh, gap, () -> {
            exitWorld();
            client.scheduleStop();
        });
    }

    private int row(String label, KButton.Style style, int x, int y, int w, int h, int gap, Runnable r) {
        KButton b = addDrawableChild(new KButton(x, y, w, h, label, style, r));
        rows.add(b);
        return y + h + gap;
    }

    private void exitWorld() {
        if (exitButton != null) exitButton.active = false;
        client.getAbuseReportContext().tryShowDraftScreen(client, this, () -> {
            client.disconnect(ClientWorld.QUITTING_MULTIPLAYER_TEXT);
        }, true);
    }

    @Override public boolean shouldPause() { return true; }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        PauseMenuModule m = PauseMenuModule.INSTANCE;
        float p = fade.update(1, 9f);
        float dim = (m == null ? 0.55f : m.dim.f() / 100f) * p;
        KrivetkaScreen.backdrop(ctx, width, height, dim);
        // accent glow behind the panel
        int gx = panelX + panelW / 2, gy = panelY + panelH / 3;
        for (int i = 0; i < 6; i++) {
            int r = 40 + i * 22;
            Render2D.roundRect(ctx, gx - r, gy - r, r * 2, r * 2, 10, ColorUtil.withAlpha(Theme.accent(), Math.round(4 * p)));
        }
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        PauseMenuModule m = PauseMenuModule.INSTANCE;
        boolean anim = m == null || m.animations.on();
        float p = fade.get();
        long since = System.currentTimeMillis() - openedAt;
        float pe = anim ? 1 - (float) Math.pow(1 - Math.min(1f, since / 260f), 3) : 1f;

        int px = panelX - Math.round((1 - pe) * 24);
        long st0 = Render2D.pushStyle(-1, pe);
        if (Theme.shadows()) Render2D.shadow(ctx, px, panelY, panelW, panelH, Theme.radius(), 10, pe);
        Paint.panel(ctx, px, panelY, panelW, panelH);
        int iconSize = 18;
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, KrivetkaTitleScreen.SHRIMP, px + 12, panelY + 10, 0, 0, iconSize, iconSize, 64, 64, 64, 64, ColorUtil.mulAlpha(Theme.accent(), pe));
        Paint.logo(ctx, px + 12 + iconSize + 7, panelY + 11, 1.6f, pe);
        Render2D.text(ctx, "Game paused", px + 12 + iconSize + 7, panelY + 28, Theme.TEXT_DIM, false);
        ctx.fill(px + 12, panelY + 42, px + panelW - 12, panelY + 43, ColorUtil.withAlpha(Theme.TEXT_FAINT, 60));
        Render2D.restoreStyle(st0);

        for (int i = 0; i < rows.size(); i++) {
            float local = anim ? Math.max(0, Math.min(1, (since - 40 - i * 35L) / 260f)) : 1f;
            float e = 1 - (1 - local) * (1 - local) * (1 - local);
            rows.get(i).setRenderOffset(-Math.round((1 - e) * 20) - Math.round((1 - pe) * 24));
        }
        super.render(ctx, mx, my, delta);

        if (m == null || m.infoCard.on()) drawInfo(ctx, pe);
        Render2D.text(ctx, "KRIVETKA CLIENT " + KrivetkaClient.version(), 6, height - 12, ColorUtil.mulAlpha(Theme.TEXT_FAINT, p), false);
    }

    private void drawInfo(DrawContext ctx, float pe) {
        if (client.player == null) return;
        List<String[]> lines = new ArrayList<>();
        String where;
        if (client.isInSingleplayer() && client.getServer() != null) where = client.getServer().getSaveProperties().getLevelName();
        else if (client.getCurrentServerEntry() != null) where = client.getCurrentServerEntry().address;
        else where = "Multiplayer";
        lines.add(new String[]{client.isInSingleplayer() ? "World" : "Server", where});
        lines.add(new String[]{"Player", client.getSession().getUsername()});
        lines.add(new String[]{"FPS", String.valueOf(client.getCurrentFps())});
        var pos = client.player.getBlockPos();
        lines.add(new String[]{"XYZ", pos.getX() + " " + pos.getY() + " " + pos.getZ()});
        if (!client.isInSingleplayer() && client.getNetworkHandler() != null) {
            var e = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (e != null) lines.add(new String[]{"Ping", e.getLatency() + " ms"});
        }
        int lw = 0, vw = 0;
        for (String[] l : lines) { lw = Math.max(lw, Render2D.width(l[0])); vw = Math.max(vw, Render2D.width(l[1])); }
        int w = Math.min(width / 3, lw + vw + 26), h = lines.size() * 12 + 22;
        boolean center = PauseMenuModule.INSTANCE != null && "Center".equals(PauseMenuModule.INSTANCE.layout.get());
        int x = width - w - 12 + Math.round((1 - pe) * 24);
        int y = center ? 12 : height - h - 12;
        if (x < panelX + panelW + 8 && y < panelY + panelH && y + h > panelY) return; // no room
        long st0 = Render2D.pushStyle(-1, pe);
        Paint.panel(ctx, x, y, w, h);
        Render2D.text(ctx, "Session", x + 8, y + 6, Theme.accent(), false);
        int ly = y + 18;
        for (String[] l : lines) {
            Render2D.text(ctx, l[0], x + 8, ly, Theme.TEXT_FAINT, false);
            Render2D.text(ctx, Render2D.ellipsis(l[1], w - lw - 22), x + lw + 16, ly, Theme.TEXT, false);
            ly += 12;
        }
        Render2D.restoreStyle(st0);
    }
}
