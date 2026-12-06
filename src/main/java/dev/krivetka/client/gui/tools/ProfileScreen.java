package dev.krivetka.client.gui.tools;

import com.google.gson.JsonObject;
import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.account.AccountManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.ui.ThemeModule;
import dev.krivetka.client.stats.SessionStats;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.DefaultSkinHelper;

/** KRIVETKA Profile card: nickname, logo, current theme and session / lifetime statistics observed by the client. */
public final class ProfileScreen extends KitScreen {
    public ProfileScreen(Screen parent) { super("Profile", parent); prefW = 420; prefH = 270; }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        int x = px + 12, y = py + 36, w = pw - 24;
        // card
        int ch = 64;
        Render2D.roundGradientH(ctx, x, y, w, ch, Theme.radius(), ColorUtil.withAlpha(Theme.accent(), 90), ColorUtil.withAlpha(Theme.accent2(), 40));
        if (Theme.glow()) Render2D.glow(ctx, x, y, w, ch, Theme.radius(), 6, Theme.accentGlowA(50));
        String name = client.getSession().getUsername();
        var uuid = client.getSession().getUuidOrNull();
        var skin = client.player != null ? client.player.getSkin() : DefaultSkinHelper.getSkinTextures(uuid == null ? net.minecraft.util.Uuids.getOfflinePlayerUuid(name) : uuid);
        PlayerSkinDrawer.draw(ctx, skin, x + 10, y + 10, 44);
        Render2D.boldText(ctx, name, x + 64, y + 12, 0xFFFFFFFF);
        Render2D.text(ctx, AccountManager.usingOffline() ? "Offline profile" : "Launcher account", x + 64, y + 25, Theme.TEXT_DIM, false);
        String theme = ThemeModule.INSTANCE.accent.argb() == ThemeModule.BRAND_ACCENT ? "KRIVETKA brand theme" : "Custom theme " + ColorUtil.hex(Theme.accent()).substring(3);
        Render2D.roundRect(ctx, x + 64, y + 38, 8, 8, 2, Theme.accent());
        Render2D.roundRect(ctx, x + 74, y + 38, 8, 8, 2, Theme.accent2());
        Render2D.text(ctx, theme, x + 86, y + 38, Theme.TEXT_DIM, false);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, KrivetkaTitleScreen.SHRIMP, x + w - 40, y + 8, 0, 0, 30, 30, 64, 64, 64, 64, 0xFFFFFFFF);
        Paint.logo(ctx, x + w - 8 - Paint.logoWidth(0.8f), y + ch - 14, 0.8f, 1f);
        y += ch + 10;
        int on = 0; for (var m : ModuleManager.all()) if (m.isEnabled() && m.toggleable()) on++;
        String[][] session = {
                {"Session", SessionStats.duration(SessionStats.playMillis())},
                {"Kills", String.valueOf(SessionStats.playerKills + SessionStats.mobKills) + "  (" + SessionStats.playerKills + " players)"},
                {"Deaths", String.valueOf(SessionStats.deaths)},
                {"Hits / crits", SessionStats.hits + " / " + SessionStats.crits},
                {"Damage dealt", String.format("%.1f \u2764", SessionStats.damageDealt / 2)},
                {"Damage taken", String.format("%.1f \u2764", SessionStats.damageTaken / 2)},
                {"Best combo", String.valueOf(SessionStats.bestCombo)},
                {"Totems popped", String.valueOf(SessionStats.totemsPopped)},
                {"Blocks broken", String.valueOf(SessionStats.blocksBroken)},
                {"Items picked up", String.valueOf(SessionStats.itemsPicked)},
                {"Distance", String.format("%.0f m", SessionStats.distance)},
                {"Modules on", on + " / " + ModuleManager.all().size()},
        };
        JsonObject life = SessionStats.lifetime();
        String[][] lifetime = {
                {"Play time", SessionStats.duration(life.get("playtime").getAsLong() * 1000)},
                {"Kills", life.get("kills").getAsString()},
                {"Deaths", life.get("deaths").getAsString()},
                {"Blocks", life.get("blocks").getAsString()},
                {"Client", "KRIVETKA " + KrivetkaClient.version()},
        };
        int colW = (w - 10) / 2;
        y = caption(ctx, "This session", x, y);
        int sy = y;
        for (int i = 0; i < session.length; i++) {
            int cx = x + (i % 2) * (colW / 2 + 0), cy = sy + (i / 2) * 12;
            cx = x + (i % 2) * (colW / 2);
            Render2D.text(ctx, session[i][0], cx, cy, Theme.TEXT_FAINT, false);
            Render2D.text(ctx, Render2D.ellipsis(session[i][1], colW / 2 - 6 - Render2D.width(session[i][0])), cx + Render2D.width(session[i][0]) + 5, cy, Theme.TEXT, false);
        }
        int lx = x + colW + 10;
        caption(ctx, "All time", lx, sy - 16);
        for (int i = 0; i < lifetime.length; i++) {
            Render2D.text(ctx, lifetime[i][0], lx, sy + i * 12, Theme.TEXT_FAINT, false);
            Render2D.text(ctx, lifetime[i][1], lx + 70, sy + i * 12, Theme.TEXT, false);
        }
        int by = py + ph - 26;
        button(ctx, mx, my, x, by, 90, 16, "Accounts", 1, () -> client.setScreen(new dev.krivetka.client.gui.account.AccountScreen(this)));
        button(ctx, mx, my, x + 94, by, 90, 16, "Theme Studio", 1, () -> client.setScreen(new dev.krivetka.client.gui.theme.ThemeStudioScreen(this)));
        button(ctx, mx, my, x + 188, by, 100, 16, "Cosmetic Studio", 1, () -> client.setScreen(new CosmeticStudioScreen(this)));
        hint = "";
    }
}
