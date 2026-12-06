package dev.krivetka.client.module.hud;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Item cooldowns (ender pearl, chorus fruit, shield, wind charge ...) and the attack cooldown. */
public final class CooldownsElement extends HudElement {
    private final BoolSetting attack = bool("attack", "Attack cooldown", "Show weapon charge", true);
    private final BoolSetting seconds = bool("seconds", "Show percent", "Show remaining percent next to the bar", true);
    private final NumberSetting barW = num("bar_width", "Bar width", "", 50, 24, 100, 2, " px");
    private final List<ItemStack> cooling = new ArrayList<>();
    private final Map<String, Float> progress = new HashMap<>();
    private float attackProgress = 1;

    public CooldownsElement() { super("hud_cooldowns", "Cooldowns", "Item cooldowns and attack charge", false, 0.5, 0.75); }

    @Override public void update() {
        cooling.clear();
        var p = MinecraftClient.getInstance().player;
        if (p == null) return;
        var cm = p.getItemCooldownManager();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < p.getInventory().size(); i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (s.isEmpty() || !cm.isCoolingDown(s)) continue;
            String g = String.valueOf(cm.getGroup(s));
            if (seen.add(g)) cooling.add(s);
        }
        attackProgress = p.getAttackCooldownProgress(0);
    }

    @Override protected boolean hasContent(boolean preview) { return preview || !cooling.isEmpty() || (attack.on() && attackProgress < 0.99f); }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        var p = MinecraftClient.getInstance().player;
        float td = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true);
        List<ItemStack> list = new ArrayList<>(cooling);
        List<Float> prog = new ArrayList<>();
        for (ItemStack s : list) prog.add(p == null ? 0 : p.getItemCooldownManager().getCooldownProgress(s, td));
        boolean showAttack = attack.on() && (attackProgress < 0.99f || preview && list.isEmpty());
        if (preview && list.isEmpty()) { list.add(new ItemStack(Items.ENDER_PEARL)); prog.add(0.6f); list.add(new ItemStack(Items.SHIELD)); prog.add(0.25f); }
        int y = 3, bw = barW.i();
        int rowW = 20 + bw + (seconds.on() ? 26 : 0);
        for (int i = 0; i < list.size(); i++) {
            ctx.drawItem(list.get(i), 3, y);
            bar(ctx, 22, y + 6, bw, prog.get(i));
            if (seconds.on()) Render2D.text(ctx, Math.round(prog.get(i) * 100) + "%", 26 + bw, y + 4, text(), textShadow.on());
            y += 18;
        }
        if (showAttack) {
            float a = p == null ? 0.7f : p.getAttackCooldownProgress(td);
            Render2D.text(ctx, "\u2694", 7, y + 2, label(), textShadow.on());
            bar(ctx, 22, y + 4, bw, 1 - a);
            if (seconds.on()) Render2D.text(ctx, Math.round(a * 100) + "%", 26 + bw, y + 2, text(), textShadow.on());
            y += 14;
        }
        w = rowW + 6; h = y + 1;
    }

    private void bar(DrawContext ctx, int x, int y, int bw, float remaining) {
        Render2D.roundRect(ctx, x, y, bw, 4, 2, 0x50FFFFFF);
        int fw = Math.round(bw * (1 - remaining));
        if (fw > 0) Render2D.roundGradientH(ctx, x, y, fw, 4, 2, Theme.accent(), Theme.accent2());
    }
}
