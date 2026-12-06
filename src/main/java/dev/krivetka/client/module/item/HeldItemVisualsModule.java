package dev.krivetka.client.module.item;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;

/** Held Item Visuals: normal / transparent / semi-transparent / metallic / glow / cosmic for hands, items and weapons. */
public final class HeldItemVisualsModule extends Module {
    public static HeldItemVisualsModule INSTANCE;
    public static final String[] MODES = {"Normal", "Transparent", "Semi-transparent", "Metallic", "Glow", "Cosmic"};
    public final ModeSetting hands = mode("hands", "Empty hands", "Look of your bare hands", "Normal", MODES);
    public final ModeSetting items = mode("items", "Items & blocks", "Look of held items and blocks", "Normal", MODES);
    public final ModeSetting weapons = mode("weapons", "Weapons & tools", "Look of swords, axes, bows, tridents, maces and tools", "Glow", MODES);
    public final ActionSetting gallery = action("gallery", "Preview styles...", "Open the style gallery", HeldItemVisualsModule::openGallery);
    public final NumberSetting opacity = num("opacity", "Opacity", "Opacity for the Transparent style", 25, 0, 100, 5, "%");
    public final NumberSetting semiOpacity = num("semi_opacity", "Semi-transparent opacity", "Opacity for the Semi-transparent style", 60, 10, 100, 5, "%");
    public final NumberSetting brightness = num("brightness", "Brightness", "Brightness of the hand and item", 100, 30, 250, 5, "%");
    public final NumberSetting glowIntensity = num("glow_intensity", "Glow intensity", "Strength of the glow", 70, 0, 200, 5, "%");
    public final NumberSetting glowRadius = num("glow_radius", "Glow size", "Radius of the glow", 7, 2, 20, 1, " px");
    public final ColorSetting glowColor = color("glow_color", "Glow colour", "Colour of the glow", 0xFFFF7A59);
    public final NumberSetting metal = num("metal", "Metal intensity", "How strong the metallic effect is", 75, 0, 100, 5, "%");
    public final ColorSetting cosmic1 = color("cosmic1", "Cosmic colour 1", "Nebula colour of the Cosmic style", 0xFF7A4CFF);
    public final ColorSetting cosmic2 = color("cosmic2", "Cosmic colour 2", "Second nebula colour", 0xFF3FD8FF);
    public final NumberSetting stars = num("stars", "Stars", "Amount of stars in the Cosmic style", 50, 0, 100, 5, "%");
    public final NumberSetting cosmicSpeed = num("cosmic_speed", "Cosmic speed", "Animation speed of the nebula", 1, 0, 4, 0.1, "x");

    public HeldItemVisualsModule() {
        super("held_item_visuals", "Held Item Visuals", "Transparent, metallic, glowing or cosmic hands and held items", Category.ANIMATIONS, false);
        INSTANCE = this;
    }

    public static boolean weapon(ItemStack s) {
        if (s.isEmpty()) return false;
        return s.isIn(ItemTags.SWORDS) || s.isIn(ItemTags.AXES) || s.isIn(ItemTags.PICKAXES) || s.isIn(ItemTags.SHOVELS) || s.isIn(ItemTags.HOES)
                || s.contains(DataComponentTypes.WEAPON) || s.contains(DataComponentTypes.TOOL) || s.getItem() instanceof net.minecraft.item.BowItem
                || s.getItem() instanceof net.minecraft.item.CrossbowItem || s.getItem() instanceof net.minecraft.item.TridentItem || s.getItem() instanceof net.minecraft.item.MaceItem;
    }

    public ModeSetting currentSetting() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return hands;
        ItemStack s = mc.player.getMainHandStack();
        if (s.isEmpty()) s = mc.player.getOffHandStack();
        if (s.isEmpty()) return hands;
        return weapon(s) ? weapons : items;
    }

    /** 0 normal, 1 transparent, 2 semi, 3 metallic, 4 glow, 5 cosmic. */
    public int currentMode() {
        String m = currentSetting().get();
        for (int i = 0; i < MODES.length; i++) if (MODES[i].equals(m)) return i;
        return 0;
    }

    public float currentOpacity() {
        return switch (currentMode()) { case 1 -> opacity.f() / 100f; case 2 -> semiOpacity.f() / 100f; default -> 1f; };
    }

    public static void openGallery() {
        HeldItemVisualsModule m = INSTANCE;
        var mc = MinecraftClient.getInstance();
        dev.krivetka.client.gui.kit.GalleryScreen.open(new dev.krivetka.client.gui.kit.GalleryScreen("Held item styles", mc.currentScreen,
                java.util.List.of(MODES), () -> m.currentSetting().get(), o -> m.currentSetting().set(o),
                (ctx, o, x, y, w, h) -> preview(ctx, o, x, y, w, h), m, null, "applies to: " + m.currentSetting().name() + " (what you hold now)"));
    }

    /** 2D mock-up of the style (in-game it is a real shader on the first-person view). */
    private static void preview(net.minecraft.client.gui.DrawContext ctx, String o, int x, int y, int w, int h) {
        HeldItemVisualsModule m = INSTANCE;
        dev.krivetka.client.render.ProcBg.draw(ctx, x, y, w, h, 13, 0xFF4A6A8A, 0xFF6A8A5A, 0xFF1A2230, 0, -0.5f, 0, 0.7f);
        int cx = x + w * 2 / 3, cy = y + h / 2;
        var mat = ctx.getMatrices(); mat.pushMatrix(); mat.translate(cx, cy); mat.rotate(-0.6f);
        int bw = Math.max(10, w / 7), bh = h;
        int base = 0xFFE0B49A;
        int a = switch (o) { case "Transparent" -> Math.round(m.opacity.f() * 2.55f); case "Semi-transparent" -> Math.round(m.semiOpacity.f() * 2.55f); default -> 255; };
        if (o.equals("Glow") || o.equals("Cosmic")) dev.krivetka.client.util.Render2D.glow(ctx, -bw / 2f, -bh / 2f, bw, bh, 3, m.glowRadius.f(), dev.krivetka.client.util.ColorUtil.withAlpha(o.equals("Cosmic") ? m.cosmic2.argb() : m.glowColor.argb(), Math.round(1.8f * m.glowIntensity.f())));
        if (o.equals("Cosmic")) dev.krivetka.client.render.ProcBg.draw(ctx, -bw / 2, -bh / 2, bw, bh, 4, m.cosmic1.argb() | 0xFF000000, m.cosmic2.argb(), 0xFF05040C, 0.5f, 0, 0, 1.2f);
        else if (o.equals("Metallic")) dev.krivetka.client.util.Render2D.roundGradientH(ctx, -bw / 2f, -bh / 2f, bw, bh, 3, 0xFF5A6070, 0xFFF2F4F8);
        else dev.krivetka.client.util.Render2D.roundRect(ctx, -bw / 2f, -bh / 2f, bw, bh, 3, dev.krivetka.client.util.ColorUtil.withAlpha(base, a));
        mat.popMatrix();
    }
}
