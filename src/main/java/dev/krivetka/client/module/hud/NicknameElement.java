package dev.krivetka.client.module.hud;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;

/** Your nickname with skin head, custom label, alias (streamer mode), colour styles and ping. */
public final class NicknameElement extends HudElement {
    private final BoolSetting head = bool("head", "Skin head", "Show your skin face", true);
    private final TextSetting labelText = text("label_text", "Label", "Text before the name (empty = none)", "Player", 24);
    private final TextSetting alias = text("alias", "Alias", "Show this instead of the real name (streamer mode, empty = real name)", "", 24);
    private final ModeSetting nameStyle = mode("name_style", "Name color", "Colour of the name", "Text", "Text", "Accent", "Gradient", "Custom");
    private final ColorSetting custom = color("custom", "Custom color", "", 0xFFFFD25C).visibleWhen(() -> nameStyle.is("Custom"));
    private final BoolSetting ping = bool("ping", "Show ping", "Your latency on servers", false);
    private String name = "";
    private int latency = -1;

    public NicknameElement() { super("hud_nickname", "Nickname", "Current profile name", false, 0.0, 0.28); }

    @Override public void update() {
        MinecraftClient mc = MinecraftClient.getInstance();
        name = alias.get().isEmpty() ? mc.getSession().getUsername() : alias.get();
        latency = -1;
        if (mc.getNetworkHandler() != null && mc.player != null) {
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (e != null) latency = e.getLatency();
        }
    }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (name.isEmpty()) name = alias.get().isEmpty() ? mc.getSession().getUsername() : alias.get();
        int x = 5;
        if (head.on()) {
            try {
                var skin = mc.player != null ? mc.player.getSkin() : net.minecraft.client.util.DefaultSkinHelper.getSkinTextures(mc.getSession().getUuidOrNull() == null ? java.util.UUID.randomUUID() : mc.getSession().getUuidOrNull());
                PlayerSkinDrawer.draw(ctx, skin, x, 4, 9, ColorUtil.mulAlpha(0xFFFFFFFF, Render2D.alpha()));
            } catch (Throwable ignored) { }
            x += 12;
        }
        String lbl = labelText.get();
        if (!lbl.isEmpty()) { Render2D.text(ctx, lbl, x, 5, label(), textShadow.on()); x += Render2D.width(lbl) + 4; }
        int nc = switch (nameStyle.get()) {
            case "Accent" -> Theme.accent();
            case "Gradient" -> ColorUtil.lerp(Theme.accent(), Theme.accent2(), (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 600.0)));
            case "Custom" -> custom.argb() | 0xFF000000;
            default -> text();
        };
        Render2D.text(ctx, name, x, 5, nc, textShadow.on());
        x += Render2D.width(name);
        if (ping.on() && (latency >= 0 || preview)) {
            String p = "  " + Math.max(0, latency) + " ms";
            int pc = latency < 80 ? Theme.SUCCESS : latency < 200 ? 0xFFFFC24D : Theme.DANGER;
            Render2D.text(ctx, p, x, 5, pc, textShadow.on());
            x += Render2D.width(p);
        }
        w = x + 5; h = 17;
    }
}
