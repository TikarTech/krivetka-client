package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Large animated preview of the held item. */
public final class ItemPreviewElement extends HudElement {
    private final ModeSetting animation = mode("animation", "Animation", "Flip = rotates around the vertical axis, Spin = turns in the screen plane", "Flip", "Flip", "Spin", "Float", "None");
    private final NumberSetting speed = num("speed", "Speed", "Rotation speed", 1, 0.2, 4, 0.1, "x");
    private final NumberSetting size = num("size", "Item size", "", 2, 1, 4, 0.25, "x");
    private final BoolSetting name = bool("name", "Item name", "Show the item name below", true);
    private final BoolSetting offhand = bool("offhand", "Off hand when main is empty", "", true);

    public ItemPreviewElement() { super("hud_item_preview", "Item Preview", "Rotating preview of the item in your hand", false, 1.0, 0.55); }

    private ItemStack stack(boolean preview) {
        var p = MinecraftClient.getInstance().player;
        ItemStack s = p == null ? ItemStack.EMPTY : p.getMainHandStack();
        if (s.isEmpty() && p != null && offhand.on()) s = p.getOffHandStack();
        if (s.isEmpty() && preview) s = new ItemStack(Items.DIAMOND_SWORD);
        return s;
    }

    @Override protected boolean hasContent(boolean preview) { return !stack(preview).isEmpty(); }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        ItemStack s = stack(preview);
        float sz = size.f();
        int box = Math.round(16 * sz) + 8;
        String n = name.on() ? Render2D.ellipsis(s.getName().getString(), 120) : null;
        w = Math.max(box, n == null ? 0 : Render2D.width(n) + 8);
        h = box + (n == null ? 0 : 11);
        double t = System.currentTimeMillis() / 1000.0 * speed.get();
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(w / 2f, box / 2f);
        switch (animation.get()) {
            case "Flip" -> { float c = (float) Math.cos(t * 2); m.scale(Math.abs(c) < 0.06f ? 0.06f * Math.signum(c == 0 ? 1 : c) : c, 1); }
            case "Spin" -> m.rotate((float) (t * 2));
            case "Float" -> m.translate(0, (float) Math.sin(t * 3) * 2);
            default -> { }
        }
        m.scale(sz, sz);
        ctx.drawItem(s, -8, -8);
        m.popMatrix();
        if (n != null) Render2D.text(ctx, n, (w - Render2D.width(n)) / 2, box, text(), textShadow.on());
    }
}
