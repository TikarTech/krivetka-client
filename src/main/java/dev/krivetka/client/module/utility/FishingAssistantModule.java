package dev.krivetka.client.module.utility;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.mixin.FishingBobberAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.Projection;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.sound.Sounds;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;

/** Fishing Assistant: bite alert (sound + on-screen), wait timer and a catch log. It never reels in for you. */
public final class FishingAssistantModule extends Module implements Overlays.Overlay, GameEvents.Listener {
    public final BoolSetting sound = bool("sound", "Bite sound", "Loud ding when a fish bites", true);
    public final BoolSetting screen = bool("screen", "Bite alert", "Big alert on the screen and above the bobber", true);
    public final BoolSetting stats = bool("stats", "Catch log", "Show session catches and wait time", true);
    public int catches;
    public final Map<String, Integer> caught = new LinkedHashMap<>();
    private boolean bite;
    private long biteAt, castAt, lastReel;

    public FishingAssistantModule() { super("fishing_assistant", "Fishing Assistant", "Bite alerts, timer and catch log (no auto-fishing)", Category.UTILITY, false); }

    private FishingBobberEntity hook() { var p = MinecraftClient.getInstance().player; return p == null ? null : p.fishHook; }

    @Override public void onTick() {
        FishingBobberEntity h = hook();
        if (h == null) {
            if (bite) lastReel = System.currentTimeMillis();
            bite = false; castAt = 0;
            return;
        }
        if (castAt == 0) castAt = System.currentTimeMillis();
        boolean now = h.getDataTracker().get(FishingBobberAccessor.krivetka$caughtFish());
        if (now && !bite) {
            biteAt = System.currentTimeMillis();
            if (sound.on()) Sounds.alert(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 2f);
        }
        bite = now;
    }

    @Override public void onPickup(ItemStack stack, int count) {
        if (System.currentTimeMillis() - lastReel > 3000) return;
        catches++;
        caught.merge(stack.getName().getString(), count, Integer::sum);
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        FishingBobberEntity h = hook();
        if (h != null && bite && screen.on()) {
            float pulse = (float) Math.abs(Math.sin((System.currentTimeMillis() - biteAt) / 120.0));
            String t = "Fish on! Reel in!";
            int w = Render2D.width(t) * 2 + 16;
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(sw / 2f, sh / 2f - 40);
            Render2D.roundRect(ctx, -w / 2f, -4, w, 22, 6, ColorUtil.withAlpha(0x0A2A3A, 200));
            ctx.getMatrices().scale(2, 2);
            Render2D.centeredText(ctx, t, 0, 1, ColorUtil.lerp(0xFF5CE1FF, 0xFFFFFFFF, pulse), true);
            ctx.getMatrices().popMatrix();
            var p = h.getLerpedPos(td).add(0, 0.6, 0);
            float[] s = Projection.project(p.x, p.y, p.z);
            if (s != null) { Render2D.circle(ctx, s[0], s[1], 4 + pulse * 3, ColorUtil.withAlpha(0x5CE1FF, 200)); Render2D.centeredText(ctx, "!", Math.round(s[0]), Math.round(s[1]) - 3, 0xFF0A2A3A, false); }
        }
        if (stats.on() && (h != null || catches > 0) && MinecraftClient.getInstance().player.getMainHandStack().isOf(net.minecraft.item.Items.FISHING_ROD)) {
            int x = 6, y = sh / 2 + 30;
            String line = "Catches: " + catches + (h != null && castAt > 0 ? "   Waiting: " + (System.currentTimeMillis() - castAt) / 1000 + " s" : "");
            Render2D.roundRect(ctx, x - 3, y - 3, Render2D.width(line) + 6, 13 + Math.min(4, caught.size()) * 10, 4, 0x90000000);
            Render2D.text(ctx, line, x, y, 0xFF5CE1FF, false);
            int i = 0;
            for (var e : caught.entrySet()) { if (i++ >= 4) break; y += 10; Render2D.text(ctx, e.getValue() + "x " + e.getKey(), x, y, 0xFFDDDDDD, false); }
        }
    }
}
