package dev.krivetka.client.module.hud;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.scoreboard.*;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.text.Text;

/** Custom Scoreboard: replaces the vanilla sidebar with a styled, movable panel (data is the server's sidebar). */
public final class ScoreboardElement extends HudElement {
    public static ScoreboardElement INSTANCE;
    private final BoolSetting numbers = bool("numbers", "Show score numbers", "The red numbers on the right", false);
    private final BoolSetting accentTitle = bool("accent_title", "Accent title bar", "Accent strip under the title", true);
    private final NumberSetting maxLines = num("max_lines", "Max lines", "", 15, 3, 15, 1);
    private final BoolSetting hideVanillaOnly = bool("hide_only", "Hide sidebar completely", "Hide the scoreboard instead of restyling it", false);
    private Text title;
    private final List<Text[]> rows = new ArrayList<>();

    public ScoreboardElement() { super("hud_scoreboard", "Custom Scoreboard", "Restyled, movable sidebar scoreboard", false, 1.0, 0.45); INSTANCE = this; }

    /** Vanilla sidebar must not be drawn. */
    public boolean replacesVanilla() { return isEnabled(); }

    @Override public void update() {
        rows.clear(); title = null;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || hideVanillaOnly.on()) return;
        Scoreboard sb = mc.world.getScoreboard();
        ScoreboardObjective obj = null;
        Team t = sb.getScoreHolderTeam(mc.player.getNameForScoreboard());
        if (t != null) { ScoreboardDisplaySlot slot = ScoreboardDisplaySlot.fromFormatting(t.getColor()); if (slot != null) obj = sb.getObjectiveForSlot(slot); }
        if (obj == null) obj = sb.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (obj == null) return;
        title = obj.getDisplayName();
        List<ScoreboardEntry> list = new ArrayList<>();
        for (ScoreboardEntry e : sb.getScoreboardEntries(obj)) if (!e.hidden()) list.add(e);
        list.sort(Comparator.comparingInt(ScoreboardEntry::value).reversed().thenComparing(ScoreboardEntry::owner, String.CASE_INSENSITIVE_ORDER));
        var fmt = obj.getNumberFormatOr(StyledNumberFormat.RED);
        for (int i = 0; i < Math.min(maxLines.i(), list.size()); i++) {
            ScoreboardEntry e = list.get(i);
            Text name = Team.decorateName(sb.getScoreHolderTeam(e.owner()), e.name());
            rows.add(new Text[]{name, e.formatted(fmt)});
        }
    }

    @Override protected boolean hasContent(boolean preview) { return title != null || preview && !hideVanillaOnly.on(); }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        var tr = MinecraftClient.getInstance().textRenderer;
        Text ttl = title; List<Text[]> list = rows;
        if (ttl == null) {
            ttl = Text.literal("KRIVETKA SMP").formatted(net.minecraft.util.Formatting.GOLD, net.minecraft.util.Formatting.BOLD);
            list = List.of(new Text[]{Text.literal("Kills: 12"), Text.literal("3")}, new Text[]{Text.literal("Coins: 840"), Text.literal("2")}, new Text[]{Text.literal("play.example.net").formatted(net.minecraft.util.Formatting.YELLOW), Text.literal("1")});
        }
        int maxW = tr.getWidth(ttl);
        for (Text[] r : list) maxW = Math.max(maxW, tr.getWidth(r[0]) + (numbers.on() ? tr.getWidth(r[1]) + 8 : 0));
        w = maxW + 12;
        int y = 4;
        ctx.drawText(tr, ttl, (w - tr.getWidth(ttl)) / 2, y, 0xFFFFFFFF, textShadow.on());
        y += 11;
        if (accentTitle.on()) { Render2D.roundGradientH(ctx, 6, y, w - 12, 1, 0, Theme.accent(), Theme.accent2()); }
        y += 3;
        for (Text[] r : list) {
            ctx.drawText(tr, r[0], 6, y, text(), textShadow.on());
            if (numbers.on()) ctx.drawText(tr, r[1], w - 6 - tr.getWidth(r[1]), y, 0xFFFF5555, textShadow.on());
            y += 10;
        }
        h = y + 3;
    }
}
