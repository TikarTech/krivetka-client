package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.*;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

/** Block Inspector: information about the block (or entity) under the crosshair. */
public final class BlockInspectorElement extends TextElement {
    private final BoolSetting id = bool("id", "Block ID", "Show the registry id", true);
    private final BoolSetting pos = bool("pos", "Position", "Block coordinates", true);
    private final BoolSetting props = bool("props", "Properties", "Block state properties (up to 4)", true);
    private final BoolSetting hardness = bool("hardness", "Hardness & tool", "Hardness, blast resistance and whether a tool is required", true);
    private final BoolSetting light = bool("light", "Light", "Block and sky light at the face", false);
    private final BoolSetting entities = bool("entities", "Entities", "Inspect entities too", true);
    private final NumberSetting range = num("range", "Range", "Max distance", 20, 4, 64, 1, " m");

    public BlockInspectorElement() { super("hud_block_inspector", "Block Inspector", "Details of the block you are looking at", false, 0.5, 0.05); }

    @Override protected boolean compute(MinecraftClient mc) {
        var cam = mc.getCameraEntity();
        if (cam == null) return false;
        HitResult hr = mc.crosshairTarget;
        if (hr == null || hr.getType() == HitResult.Type.MISS || hr.getType() == HitResult.Type.BLOCK) hr = cam.raycast(range.get(), 1f, false);
        if (entities.on() && mc.crosshairTarget instanceof EntityHitResult eh) {
            var e = eh.getEntity();
            int i = 0;
            set(i++, "Entity", e.getName().getString());
            if (id.on()) set(i++, "ID", Registries.ENTITY_TYPE.getId(e.getType()).toString());
            if (e instanceof net.minecraft.entity.LivingEntity le) set(i++, "Health", String.format("%.1f / %.0f", le.getHealth(), le.getMaxHealth()));
            if (pos.on()) set(i, "Pos", String.format("%.1f %.1f %.1f", e.getX(), e.getY(), e.getZ()));
            return true;
        }
        if (!(hr instanceof BlockHitResult bh) || hr.getType() != HitResult.Type.BLOCK) return false;
        BlockPos bp = bh.getBlockPos();
        BlockState st = mc.world.getBlockState(bp);
        if (st.isAir()) return false;
        int i = 0;
        set(i++, "Block", st.getBlock().getName().getString());
        if (id.on()) set(i++, "ID", Registries.BLOCK.getId(st.getBlock()).toString());
        if (pos.on()) set(i++, "Pos", bp.getX() + " " + bp.getY() + " " + bp.getZ());
        if (hardness.on()) {
            float hd = st.getHardness(mc.world, bp);
            set(i++, "Hardness", (hd < 0 ? "unbreakable" : String.format("%.1f", hd)) + "  Blast " + String.format("%.0f", st.getBlock().getBlastResistance()));
            boolean tool = st.isToolRequired();
            boolean can = mc.player != null && (!tool || mc.player.getMainHandStack().isSuitableFor(st));
            set(i++, "Tool", tool ? (can ? "required - held tool works" : "required - held tool won't drop it") : "not required");
        }
        if (light.on()) {
            BlockPos lp = bp.offset(bh.getSide());
            set(i++, "Light", "block " + mc.world.getLightLevel(net.minecraft.world.LightType.BLOCK, lp) + "  sky " + mc.world.getLightLevel(net.minecraft.world.LightType.SKY, lp));
        }
        if (props.on()) {
            int n = 0;
            for (Property<?> p : st.getProperties()) {
                if (n++ >= 4 || i >= 8) break;
                set(i++, p.getName(), String.valueOf(st.get(p)));
            }
        }
        return true;
    }

    @Override protected void sample() {
        set(0, "Block", "Oak Log"); set(1, "ID", "minecraft:oak_log"); set(2, "Pos", "12 64 -30"); set(3, "Hardness", "2.0  Blast 2"); set(4, "axis", "y");
    }
}
