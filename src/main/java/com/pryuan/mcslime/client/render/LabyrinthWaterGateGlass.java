package com.pryuan.mcslime.client.render;

import net.minecraft.resources.Identifier;

/**
 * The SR2 water gate's two glass panes: each is one element (part models {@code labyrinth_water_gate_<pane>_glass},
 * docs/art_spec_v7/labyrinth/gen_water_gate.py write_glass) on one whole connected-glass texture under
 * {@code textures/misc/} (256x512 / 256x256, one texel a game pixel), its outline cut by alpha.
 * <p>These textures are not in the block atlas: no block or item model draws the glass (the gate's block model is
 * empty, its item shows the brass only). {@link LabyrinthWaterGateRenderer} binds them itself, as
 * {@code RenderTypes.entityTranslucent(texture)} through {@code PartModel}, which reads only the part model's
 * elements and UVs. LabyrinthWaterGateGlassTest checks the paths, the models and that no other model uses them.
 */
public final class LabyrinthWaterGateGlass {
    public static final String[] PANES = {"upper", "lower"};
    public static final Identifier UPPER = texture("upper");
    public static final Identifier LOWER = texture("lower");

    private LabyrinthWaterGateGlass() {}

    /** The texture the renderer binds for one pane ("upper" or "lower"). */
    public static Identifier texture(String pane) {
        return Identifier.fromNamespaceAndPath("mcslime", "textures/misc/labyrinth_water_gate_glass_" + pane + ".png");
    }

    /** The part model the renderer draws for one pane. */
    public static String partModel(String pane) {
        return "labyrinth_water_gate_" + pane + "_glass";
    }
}
