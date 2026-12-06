package dev.krivetka.client.module.player;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;

/** Selects the hotbar slot holding a Totem of Undying when you are in danger, and switches back afterwards. */
public final class TotemSelectorModule extends Module {
    public static TotemSelectorModule INSTANCE;
    public final BoolSetting allowServers = bool("allow_servers", "Allow on servers", "Off = singleplayer only. Automation may be against the rules of some servers", false);
    public final NumberSetting health = num("health", "Health threshold", "Select the totem at or below this health", 8, 1, 20, 1, " hp");
    public final BoolSetting falling = bool("falling", "Dangerous fall", "Also select the totem while falling from a height", true);
    public final NumberSetting fallDistance = num("fall_distance", "Fall distance", "Fall height that counts as dangerous", 12, 4, 60, 1, " m").visibleWhen(() -> falling.on());
    public final BoolSetting skipOffhand = bool("skip_offhand", "Skip if off-hand has one", "Do nothing when a totem is already in the off-hand", true);
    public final BoolSetting switchBack = bool("switch_back", "Switch back", "Return to the previous slot when the danger is over", true);

    private int previous = -1, chosen = -1;
    /** Times a totem slot was selected (tests). */
    public int selections;

    public TotemSelectorModule() {
        super("totem_selector", "Totem Slot Selector", "Selects the totem in your hotbar when health is low or you are falling", Category.PLAYER, false);
        INSTANCE = this;
    }

    public boolean allowedHere() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.isInSingleplayer() || allowServers.on();
    }

    @Override protected void onDisable() { previous = chosen = -1; }

    public boolean inDanger(ClientPlayerEntity p) {
        if (p.getHealth() + p.getAbsorptionAmount() <= health.f()) return true;
        return falling.on() && !p.isOnGround() && !p.isTouchingWater() && !p.isGliding() && p.fallDistance >= fallDistance.f();
    }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || !allowedHere() || !p.isAlive() || p.isSpectator()) return;
        var inv = p.getInventory();
        boolean danger = inDanger(p) && !(skipOffhand.on() && p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING));
        if (danger) {
            if (inv.getSelectedStack().isOf(Items.TOTEM_OF_UNDYING)) return;
            for (int i = 0; i < 9; i++) {
                if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) {
                    if (previous < 0) previous = inv.getSelectedSlot();
                    inv.setSelectedSlot(i);
                    chosen = i;
                    selections++;
                    return;
                }
            }
        } else if (previous >= 0) {
            if (switchBack.on() && inv.getSelectedSlot() == chosen) inv.setSelectedSlot(previous);
            previous = chosen = -1;
        }
    }
}
