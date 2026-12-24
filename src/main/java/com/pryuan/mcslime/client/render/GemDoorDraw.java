package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.block.GemDoorMove;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * Draws the parts of a round gem door (docs/art_spec_v7/labyrinth/build_gem_doors.py): turned round the stone's middle,
 * let down into the floor and cut off there. The light is painted into the pictures, so every normal points straight up.
 */
final class GemDoorDraw {
    private GemDoorDraw() {}

    /**
     * @param size   5 or 3 blocks
     * @param turn   degrees to the right, as seen from the side drawn
     * @param down   px it has gone into the floor
     * @param lights the light of each row of blocks, from the floor up
     * @param glow   at least this much block light, 0 .. 15
     */
    static void part(PartModel model, PoseStack.Pose pose, VertexConsumer vc, int size, float turn, float down, int colour, int[] lights, int glow) {
        float middle = GemDoorMove.middle(size), c = Mth.cos(turn * Mth.DEG_TO_RAD), s = Mth.sin(turn * Mth.DEG_TO_RAD);
        List<float[]> face = new ArrayList<>(4);
        for (PartModel.Box b : model.boxes()) {
            PartModel.corners(b, (x, y, z, u, v) -> {
                float dx = x - 8.0F, dy = y - middle;
                face.add(new float[]{8.0F + c * dx + s * dy, middle - s * dx + c * dy - down, z, u, v});
                if (face.size() < 4) return;
                List<float[]> cut = LabyrinthCopperGateRenderer.cut(face, 0.0F);
                face.clear();
                for (int i = 1; i + 1 < cut.size(); i += 2) {
                    for (float[] p : List.of(cut.getFirst(), cut.get(i), cut.get(i + 1), cut.get(Math.min(i + 2, cut.size() - 1)))) {
                        int light = lights[Mth.clamp((int) (p[1] / 16.0F), 0, lights.length - 1)];
                        vc.addVertex(pose, p[0] / 16.0F, p[1] / 16.0F, p[2] / 16.0F).setColor(colour).setUv(p[3], p[4]).setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(glow > 0 ? LightCoordsUtil.lightCoordsWithEmission(light, glow) : light).setNormal(pose, 0.0F, 1.0F, 0.0F);
                    }
                }
            });
        }
    }
}
