package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.Placeholders;
import net.minecraft.client.MinecraftClient;

/** Widget Studio slot: a user-made text widget with {placeholders}. Up to 4 lines separated by "|". */
public final class WidgetElement extends TextElement {
    public final TextSetting title;
    public final TextSetting template;
    public final int slot;
    private static final String[] DEFAULTS = {"FPS {fps} | Ping {ping} ms", "XYZ {x} {y} {z}", "{name} | {time}", "TPS {tps} | {players} online",
            "Kills {kills} | Deaths {deaths}", "Biome {biome}", "Speed {speed} b/s", "Day {day} {gametime}"};

    public WidgetElement(int slot) {
        super("hud_widget_" + slot, "Widget " + slot, "Custom text widget made in Widget Studio", false, 0.0, 0.3);
        this.slot = slot;
        title = text("title", "Name", "Name shown in Widget Studio and the HUD editor", "Widget " + slot, 32);
        template = text("template", "Text", "Text with {placeholders}; use | for a new line", DEFAULTS[(slot - 1) % DEFAULTS.length], 240);
    }

    @Override public String name() { return title.get().isBlank() ? super.name() : title.get(); }

    private void fill(boolean sampleMode) {
        String[] parts = template.get().split("\\|", 4);
        for (int i = 0; i < parts.length; i++) {
            String line = parts[i].trim();
            set(i, "", sampleMode && MinecraftClient.getInstance().player == null ? line : Placeholders.apply(line));
        }
    }
    @Override protected boolean compute(MinecraftClient mc) { fill(false); return true; }
    @Override protected void sample() { fill(true); }
}
