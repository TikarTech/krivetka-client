package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class VitalsElement extends HudElement {
    private final ColorSetting healthColor = color("health_color", "Health color", "Health bar color", 0xFFFF4D5E);
    private final ColorSetting hungerColor = color("hunger_color", "Hunger color", "Hunger bar color", 0xFFFFB347);
    private final ColorSetting absorbColor = color("absorb_color", "Absorption color", "Absorption bar color", 0xFFFFD25C);
    private final NumberSetting barWidth = num("bar_width", "Bar width", "Width of the bars", 90, 40, 200, 1, " px");
    private float hp = 20, maxHp = 20, absorb = 0; private int food = 20; private float sat = 5;
    private final dev.krivetka.client.util.Anim hpAnim = new dev.krivetka.client.util.Anim(1);
    private final dev.krivetka.client.util.Anim foodAnim = new dev.krivetka.client.util.Anim(1);

    public VitalsElement() { super("hud_vitals", "Health & Hunger", "Health, absorption and hunger bars", false, 0.5, 0.8); }

    @Override public void update() {
        var p = MinecraftClient.getInstance().player;
        if (p == null) return;
        hp = p.getHealth(); maxHp = Math.max(1, p.getMaxHealth()); absorb = p.getAbsorptionAmount();
        food = p.getHungerManager().getFoodLevel(); sat = p.getHungerManager().getSaturationLevel();
    }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        int bw = barWidth.i();
        float hpR = hpAnim.update(Math.min(1, hp / maxHp), 10), foodR = foodAnim.update(food / 20f, 10);
        bar(ctx, 4, 4, bw, "\u2764 " + fmt(hp) + (absorb > 0 ? " +" + fmt(absorb) : ""), hpR, healthColor.argb(), absorb > 0 ? Math.min(1, absorb / maxHp) : 0);
        bar(ctx, 4, 20, bw, "\u2615 " + food + "  (" + fmt(sat) + ")", foodR, hungerColor.argb(), 0);
        w = bw + 8; h = 36;
    }

    private void bar(DrawContext ctx, int x, int y, int bw, String label, float ratio, int color, float extra) {
        Render2D.text(ctx, label, x, y, text(), textShadow.on());
        int by = y + 10;
        Render2D.roundRect(ctx, x, by, bw, 4, 2, 0x66000000);
        Render2D.roundRect(ctx, x, by, Math.round(bw * ratio), 4, 2, color | 0xFF000000);
        if (extra > 0) Render2D.roundRect(ctx, x, by, Math.round(bw * extra), 2, 1, absorbColor.argb() | 0xFF000000);
    }

    private static String fmt(float f) { return f == Math.floor(f) ? Integer.toString((int) f) : String.format(java.util.Locale.ROOT, "%.1f", f); }
}
