package dev.krivetka.client.module.animation;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;

/** First-person hand/item position, scale and equip animation. */
public final class HandViewModule extends Module {
    public static HandViewModule INSTANCE;
    public final NumberSetting x = num("x", "Offset X", "Horizontal offset", 0, -1, 1, 0.01);
    public final NumberSetting y = num("y", "Offset Y", "Vertical offset", 0, -1, 1, 0.01);
    public final NumberSetting z = num("z", "Offset Z", "Depth offset", 0, -1, 1, 0.01);
    public final NumberSetting scale = num("scale", "Item scale", "Size of held items", 1, 0.3, 2, 0.05, "x");
    public final BoolSetting noEquip = bool("no_equip", "Disable equip animation", "Removes the item lowering when switching", false);
    public final BoolSetting mirrorOffhand = bool("mirror_offhand", "Mirror offhand", "Mirror X offset for the offhand", true);
    public HandViewModule() {
        super("hand_view", "Hand View", "Customizes first-person hand and item placement", Category.ANIMATIONS, false);
        INSTANCE = this;
    }
}
