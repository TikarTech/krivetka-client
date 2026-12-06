package dev.krivetka.client.module.item;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.ModeSetting;

public final class GlintModule extends Module {
    public static GlintModule INSTANCE;
    public final ModeSetting mode = mode("mode", "Glint", "Enchantment glint behavior", "Hidden", "Hidden", "All items");
    public GlintModule() {
        super("glint", "Item Glint", "Hide the enchantment shimmer or show it on every item", Category.MISC, false);
        INSTANCE = this;
    }
    public Boolean override() {
        if (!isEnabled()) return null;
        return mode.is("All items");
    }
}
