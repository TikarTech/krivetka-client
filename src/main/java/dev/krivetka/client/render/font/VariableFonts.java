package dev.krivetka.client.render.font;

import org.lwjgl.CLongBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FreeType;

/** Weight axis for variable fonts (Noto Sans) through FreeType's variation API. */
final class VariableFonts {
    private VariableFonts() {}

    static void setWeight(FT_Face face, int weight) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            CLongBuffer coords = stack.mallocCLong(1);
            coords.put(0, (long) weight << 16); // 16.16 fixed point
            int err = FreeType.FT_Set_Var_Design_Coordinates(face, coords);
            if (err != 0) dev.krivetka.client.KrivetkaClient.LOG.warn("Variable font weight not applied (FreeType error {})", err);
        } catch (Throwable t) {
            dev.krivetka.client.KrivetkaClient.LOG.warn("Variable font weight unsupported: {}", t.toString());
        }
    }
}
