package dev.krivetka.client.module.fx;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;

/** Item Physics: dropped items lie flat on the ground instead of floating and spinning. */
public final class ItemPhysicsModule extends Module {
    public static ItemPhysicsModule INSTANCE;
    public ItemPhysicsModule() { super("item_physics", "Item Physics", "Dropped items lie on the ground instead of bobbing and spinning", Category.WORLD, false); INSTANCE = this; }
    public static boolean active() { return INSTANCE != null && INSTANCE.isEnabled(); }
}
