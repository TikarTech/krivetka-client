package dev.krivetka.client.gui.tools;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.keybind.KeybindManager;
import dev.krivetka.client.module.render.ReplayCameraModule;
import dev.krivetka.client.util.Render2D;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Replay Camera recordings: play, rename, delete, settings. */
public final class ReplayScreen extends KitScreen {
    private static final SimpleDateFormat DATE = new SimpleDateFormat("dd.MM HH:mm", Locale.ROOT);
    public ReplayScreen(Screen parent) { super("Replay Camera", parent); prefW = 500; prefH = 300; }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        ReplayCameraModule m = ReplayCameraModule.INSTANCE;
        subtitle = "Record: " + KeybindManager.keyName(m.recordKey.key()) + "  \u2022  Play last: " + KeybindManager.keyName(m.playKey.key());
        int x = px + 10, y = py + 32, lw = pw - 200;
        boolean inWorld = client.world != null;
        if (m.recording()) button(ctx, mx, my, x, y, 110, 16, "\u25A0 Stop (" + m.recordedTicks() / 20 + " s)", 2, m::stopRecording);
        else button(ctx, mx, my, x, y, 110, 16, "\u25CF Record", inWorld ? 0 : 3, () -> { if (client.world != null) { if (!m.isEnabled()) m.setEnabled(true); m.startRecording(); close(); } });
        if (m.playing()) button(ctx, mx, my, x + 116, y, 90, 16, "Stop playback", 2, m::stopPlayback);
        if (!inWorld) Render2D.text(ctx, "Join a world to record or play.", x + 212, y + 4, Theme.TEXT_FAINT, false);
        int top = y + 22;
        var recs = ReplayCameraModule.recordings();
        int ry = beginScroll(ctx, "recs", px + 8, top, lw, py + ph - 12 - top);
        if (recs.isEmpty()) { paragraph(ctx, "No recordings yet. Press Record (or the record key in game), move around, then stop. The camera path can then be replayed smoothly - great for cinematic shots.", px + 14, ry + 4, lw - 16, Theme.TEXT_FAINT); ry += 40; }
        for (var r : new java.util.ArrayList<>(recs)) {
            if (rowVisible(ry, 24)) {
                Render2D.roundRect(ctx, px + 10, ry, lw - 6, 22, 5, Theme.SURFACE_2);
                Render2D.text(ctx, Render2D.ellipsis(r.name(), lw - 150), px + 16, ry + 3, Theme.TEXT, false);
                Render2D.text(ctx, String.format(Locale.ROOT, "%.1f s  \u2022  %s", r.frames().size() / 20.0, DATE.format(new Date(r.created()))), px + 16, ry + 12, Theme.TEXT_FAINT, false);
                button(ctx, mx, my, px + lw - 82, ry + 3, 46, 16, "\u25B6 Play", 0, () -> { if (client.world != null) { if (!m.isEnabled()) m.setEnabled(true); m.play(r); close(); } });
                button(ctx, mx, my, px + lw - 32, ry + 3, 22, 16, "\u2716", 2, () -> confirm("Delete recording?", r.name(), "Delete", () -> { recs.remove(r); ReplayCameraModule.save(); }));
            }
            ry += 24;
        }
        endScroll(ctx, ry);
        int sx = px + pw - 184;
        Render2D.roundRect(ctx, sx, top, 174, py + ph - 12 - top, 5, Theme.SURFACE_2);
        int sy = beginScroll(ctx, "rset", sx + 2, top + 2, 170, py + ph - 16 - top);
        sy = settingRows(ctx, mx, my, m, sx + 6, sy + 2, 160);
        endScroll(ctx, sy);
    }
}
