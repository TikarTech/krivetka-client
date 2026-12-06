package dev.krivetka.client.module.combat;

import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.Projection;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

/** Target Tracker: keeps your last attacked target marked, with an off-screen pointer, distance and health. */
public final class TargetTrackerModule extends Module implements GameEvents.Listener, Overlays.Overlay {
    private final NumberSetting timeout = num("timeout", "Forget after", "Stop tracking after this long without hitting", 15, 3, 60, 1, " s");
    private final BoolSetting players = bool("players_only", "Players only", "Track only players", false);
    private final BoolSetting health = bool("health", "Health bar", "Show the target's health", true);
    private final BoolSetting pointer = bool("pointer", "Off-screen pointer", "Arrow at the screen edge when the target is not visible", true);
    private final BoolSetting notifyLost = bool("notify_lost", "Notify when lost", "Notification when the target dies or leaves", false);
    private final ColorSetting color = color("color", "Color", "Marker colour (0 = accent)", 0xFFFF4D6A);
    private int targetId = -1;
    private long lastHit;
    private String lastName = "";

    public TargetTrackerModule() { super("target_tracker", "Target Tracker", "Tracks the player or mob you are fighting", Category.COMBAT_VISUALS, false); }

    public LivingEntity target() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (targetId < 0 || mc.world == null) return null;
        Entity e = mc.world.getEntityById(targetId);
        return e instanceof LivingEntity le && le.isAlive() ? le : null;
    }

    @Override public void onAttack(Entity t) {
        if (!(t instanceof LivingEntity) || players.on() && !(t instanceof net.minecraft.entity.player.PlayerEntity)) return;
        targetId = t.getId(); lastHit = System.currentTimeMillis(); lastName = t.getName().getString();
    }
    @Override public void onKill(LivingEntity e) { if (e.getId() == targetId) { lost("killed"); } }
    @Override public void onWorldJoin() { targetId = -1; }

    private void lost(String why) {
        if (notifyLost.on() && targetId >= 0) Notifications.push("Target " + why, lastName, Notifications.Kind.INFO, "Combat");
        targetId = -1;
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        if (targetId < 0) return;
        if (System.currentTimeMillis() - lastHit > timeout.get() * 1000) { lost("forgotten"); return; }
        LivingEntity t = target();
        if (t == null) { lost("lost"); return; }
        MinecraftClient mc = MinecraftClient.getInstance();
        int col = (color.argb() & 0xFFFFFF) == 0 ? Theme.accent() : color.argb();
        Vec3d pos = t.getLerpedPos(td).add(0, t.getHeight() / 2, 0);
        float[] p = Projection.project(pos.x, pos.y, pos.z);
        String dist = String.format("%.1fm", mc.player.distanceTo(t));
        boolean on = p != null && p[0] > 0 && p[0] < sw && p[1] > 0 && p[1] < sh;
        if (on) {
            float[] top = Projection.project(pos.x, pos.y + t.getHeight() / 2 + 0.1, pos.z);
            float[] bot = Projection.project(pos.x, pos.y - t.getHeight() / 2, pos.z);
            float hh = top != null && bot != null ? Math.abs(bot[1] - top[1]) : 30;
            float hw = Math.max(6, hh * 0.35f);
            float cx = p[0], cy = p[1];
            int c4 = 6;
            corner(ctx, cx - hw, cy - hh / 2, c4, c4, col); corner(ctx, cx + hw, cy - hh / 2, -c4, c4, col);
            corner(ctx, cx - hw, cy + hh / 2, c4, -c4, col); corner(ctx, cx + hw, cy + hh / 2, -c4, -c4, col);
            Render2D.centeredText(ctx, dist, Math.round(cx), Math.round(cy + hh / 2 + 3), col, true);
            if (health.on()) {
                float r = Math.max(0, Math.min(1, t.getHealth() / t.getMaxHealth()));
                int bx = Math.round(cx - hw), by = Math.round(cy - hh / 2 - 5), bw = Math.round(hw * 2);
                ctx.fill(bx, by, bx + bw, by + 2, 0x90000000);
                ctx.fill(bx, by, bx + Math.round(bw * r), by + 2, ColorUtil.lerp(0xFFFF3B5C, 0xFF5CE1A0, r));
            }
        } else if (pointer.on()) {
            float ang = Projection.angleTo(pos.x, pos.y, pos.z);
            float r = Math.min(sw, sh) / 2f - 30;
            float x = sw / 2f + (float) Math.sin(ang) * r, y = sh / 2f - (float) Math.cos(ang) * r;
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x, y);
            ctx.getMatrices().rotate(ang);
            for (int i = 0; i < 6; i++) Render2D.roundRect(ctx, -6 + i, -6 + i * 2, 12 - i * 2, 2, 0, col);
            ctx.getMatrices().popMatrix();
            Render2D.centeredText(ctx, t.getName().getString() + " " + dist, Math.round(x), Math.round(y) + 9, col, true);
        }
    }

    private static void corner(DrawContext ctx, float x, float y, int dx, int dy, int col) {
        Render2D.roundRect(ctx, Math.min(x, x + dx), y - 0.5f, Math.abs(dx), 1.5f, 0, col);
        Render2D.roundRect(ctx, x - 0.5f, Math.min(y, y + dy), 1.5f, Math.abs(dy), 0, col);
    }
}
