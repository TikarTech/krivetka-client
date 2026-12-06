package dev.krivetka.client.module.fx;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.Projection;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;

/** Chat Bubbles: recent chat messages float above the speaker's head. */
public final class ChatBubblesModule extends Module implements GameEvents.Listener, Overlays.Overlay {
    public final NumberSetting duration = num("duration", "Duration", "", 6, 2, 20, 1, " s");
    public final NumberSetting maxWidth = num("max_width", "Max width", "", 140, 60, 260, 10, " px");
    public final NumberSetting range = num("range", "Range", "", 32, 8, 64, 4, " m");
    public final BoolSetting self = bool("self", "Show my bubbles", "Visible in third person", true);
    public final NumberSetting opacity = num("opacity", "Opacity", "", 80, 20, 100, 5, "%");
    private record Bubble(String text, long t) {}
    private final Map<UUID, Bubble> bubbles = new HashMap<>();

    public ChatBubblesModule() { super("chat_bubbles", "Chat Bubbles", "Chat messages above players' heads", Category.INTERFACE, false); }

    @Override public void onChat(UUID sender, String name, String message) { if (sender != null && !message.isBlank()) bubbles.put(sender, new Bubble(message.trim(), System.currentTimeMillis())); }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        if (bubbles.isEmpty()) return;
        var mc = MinecraftClient.getInstance();
        long now = System.currentTimeMillis(), life = (long) (duration.get() * 1000);
        bubbles.values().removeIf(b -> now - b.t > life);
        for (PlayerEntity p : mc.world.getPlayers()) {
            Bubble b = bubbles.get(p.getUuid());
            if (b == null) continue;
            if (p == mc.player && (!self.on() || mc.options.getPerspective().isFirstPerson())) continue;
            if (p.squaredDistanceTo(mc.player) > range.get() * range.get()) continue;
            var pos = p.getLerpedPos(td).add(0, p.getHeight() + 0.75, 0);
            float[] s = Projection.project(pos.x, pos.y, pos.z);
            if (s == null) continue;
            float age = (now - b.t) / (float) life;
            float a = Math.min(1f, Math.min(age * 8, (1 - age) * 5)) * opacity.f() / 100f;
            List<String> lines = KitScreen.wrap(b.text, maxWidth.i());
            if (lines.size() > 4) lines = lines.subList(0, 4);
            int w = 0; for (String l : lines) w = Math.max(w, Render2D.width(l));
            int h = lines.size() * 10 + 4;
            float sc = Math.max(0.5f, Math.min(1.2f, 10f / Math.max(1, s[2])));
            var m = ctx.getMatrices();
            m.pushMatrix();
            m.translate(s[0], s[1]);
            m.scale(sc, sc);
            Render2D.roundRect(ctx, -w / 2f - 4, -h, w + 8, h, 5, ColorUtil.mulAlpha(0xE0101018, a));
            Render2D.roundOutline(ctx, -w / 2f - 4, -h, w + 8, h, 5, 1, ColorUtil.mulAlpha(Theme.accent(), a * 0.7f));
            for (int i = 0; i < lines.size(); i++) Render2D.centeredText(ctx, lines.get(i), 0, -h + 3 + i * 10, ColorUtil.mulAlpha(0xFFFFFFFF, a), false);
            m.popMatrix();
        }
    }
}
