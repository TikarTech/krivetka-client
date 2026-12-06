package dev.krivetka.client.module.integration;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

/** Item Browser: opens the JEI-like item list by its key (unbound by default) or from Tools. */
public final class ItemBrowserModule extends Module {
    public static ItemBrowserModule INSTANCE;
    public final dev.krivetka.client.setting.ActionSetting open = action("open", "Open Item Browser", "Every item with search, @mod filter, details and recipes",
        () -> MinecraftClient.getInstance().setScreen(new dev.krivetka.client.gui.tools.ItemBrowserScreen(MinecraftClient.getInstance().currentScreen)));

    public ItemBrowserModule() {
        super("item_browser", "Item Browser", "JEI / REI-like list of every item with search and details (own implementation)", Category.UTILITY, true);
        INSTANCE = this;
    }
    @Override public boolean toggleable() { return false; }
    @Override public Supplier<Screen> keyScreen() { return () -> new dev.krivetka.client.gui.tools.ItemBrowserScreen(null); }
}
