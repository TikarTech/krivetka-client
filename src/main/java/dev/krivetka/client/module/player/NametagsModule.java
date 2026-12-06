package dev.krivetka.client.module.player;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;

/** Extends vanilla name labels with distance and health information. */
public final class NametagsModule extends Module {
    public static NametagsModule INSTANCE;
    public final BoolSetting players = bool("players", "Players", "Show tags for players", true);
    public final BoolSetting mobs = bool("mobs", "Mobs", "Show tags for mobs", false);
    public final BoolSetting showName = bool("name", "Name", "Show entity name", true);
    public final BoolSetting showDistance = bool("distance", "Distance", "Show distance in blocks", true);
    public final ModeSetting health = mode("health", "Health", "Health display style", "Bar + Number", "Off", "Number", "Bar", "Bar + Number", "Hearts");
    public final NumberSetting barLength = num("bar_length", "Bar length", "Number of segments in the health bar", 10, 4, 20, 1);
    public final ColorSetting nameColor = color("name_color", "Name color", "Color of the name text", 0xFFFFFFFF);
    public final ColorSetting highColor = color("high_color", "Healthy color", "Bar color at full health", 0xFF5CE1A0);
    public final ColorSetting lowColor = color("low_color", "Low color", "Bar color at low health", 0xFFFF3B5C);
    public final NumberSetting range = num("range", "Range", "Maximum distance", 48, 8, 128, 1, " m");

    public NametagsModule() {
        super("nametags", "Nametags", "Shows names, distance and health above entities", Category.PLAYER, false);
        INSTANCE = this;
    }

    public boolean applies(Entity e, double sqDist) {
        if (!isEnabled() || !(e instanceof LivingEntity)) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (e == mc.player || e == mc.getCameraEntity() || e.isInvisibleTo(mc.player)) return false;
        double r = range.get();
        if (sqDist > r * r) return false;
        return e instanceof PlayerEntity ? players.on() : mobs.on();
    }

    public Text build(Entity e, double sqDist) {
        LivingEntity le = (LivingEntity) e;
        MutableText out = Text.empty();
        boolean any = false;
        if (showName.on()) {
            out.append(e.getDisplayName().copy().styled(s -> s.withColor(TextColor.fromRgb(nameColor.rgb()))));
            any = true;
        }
        float hp = le.getHealth(), max = Math.max(1f, le.getMaxHealth());
        float ratio = Math.max(0, Math.min(1, hp / max));
        int hpColor = dev.krivetka.client.util.ColorUtil.lerp(lowColor.argb(), highColor.argb(), ratio) & 0xFFFFFF;
        String style = health.get();
        if (!style.equals("Off")) {
            if (any) out.append(Text.literal("  "));
            if (style.startsWith("Bar")) {
                int len = barLength.i();
                int filled = Math.round(ratio * len);
                out.append(Text.literal("|".repeat(filled)).styled(s -> s.withColor(hpColor)));
                out.append(Text.literal("|".repeat(len - filled)).styled(s -> s.withColor(0x555555)));
                if (style.equals("Bar + Number")) out.append(Text.literal(" " + fmt(hp)).styled(s -> s.withColor(hpColor)));
            } else if (style.equals("Hearts")) {
                out.append(Text.literal("\u2764 " + fmt(hp / 2f)).styled(s -> s.withColor(hpColor)));
            } else {
                out.append(Text.literal(fmt(hp) + " HP").styled(s -> s.withColor(hpColor)));
            }
            any = true;
        }
        if (showDistance.on()) {
            if (any) out.append(Text.literal("  "));
            out.append(Text.literal(String.format(java.util.Locale.ROOT, "%.0fm", Math.sqrt(sqDist))).styled(s -> s.withColor(0xAAAAAA)));
        }
        return out;
    }

    private static String fmt(float f) { return String.format(java.util.Locale.ROOT, "%.1f", f); }

    public static boolean isHostile(Entity e) { return e instanceof Monster; }
}
