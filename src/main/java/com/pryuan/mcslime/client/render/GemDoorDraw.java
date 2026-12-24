package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.block.GemDoorMove;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndLightGetter;

/**
 * Draws the parts of a round gem door (docs/art_spec_v7/labyrinth/build_gem_doors.py): turned round the stone's middle,
 * let down into the floor and cut off there. The light is painted into the pictures, so every normal points straight up.
 */
final class GemDoorDraw {
    private GemDoorDraw() {}

    /** The light on a door at a place in px, from the middle cell's left edge as one looks at it and from the floor. */
    interface Lamp {
        int light(float x, float y);

        /** How much of its colour is left there: walls standing close by darken a corner. */
        default float shade(float x, float y) { return 1.0F; }
    }

    /**
     * The smooth light that a wall in the door's place would have on one side, corners' shadows included, so that a door looks like the wall round
     * it: values for the corners of its cells, row by row from the floor and from the left as one looks at it, even in between.
     */
    record WallLight(int size, int[] lights, float[] shades) implements Lamp {
        /** @param foot the cell in the middle of the door's lowest row */
        static WallLight before(BlockAndLightGetter level, BlockPos foot, Direction face, int size) {
            int wide = size + 2, n = size + 1;
            int[] cells = new int[wide * wide];                 // the cells before the door and one more all round; -1: a solid block
            Direction right = face.getCounterClockWise();
            for (int j = 0; j < wide; j++) for (int i = 0; i < wide; i++) {
                BlockPos p = foot.relative(face).relative(right, i - wide / 2).above(j - 1);
                cells[j * wide + i] = level.getBlockState(p).isSolidRender() ? -1 : LightCoordsUtil.getLightCoords(level, p);
            }
            int[] lights = new int[n * n];
            float[] shades = new float[n * n];
            for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
                int block = 0, sky = 0, open = 0;
                for (int c : new int[]{cells[j * wide + i], cells[j * wide + i + 1], cells[(j + 1) * wide + i], cells[(j + 1) * wide + i + 1]}) {
                    if (c == -1) continue;
                    block += LightCoordsUtil.smoothBlock(c);
                    sky += LightCoordsUtil.smoothSky(c);
                    open++;
                }
                lights[j * n + i] = open == 0 ? 0 : LightCoordsUtil.smoothPack(block / open, sky / open);
                shades[j * n + i] = 0.2F + 0.2F * open;         // as blocks have it: a solid one lets a fifth through
            }
            return new WallLight(size, lights, shades);
        }

        @Override
        public int light(float x, float y) {
            float block = 0.0F, sky = 0.0F;
            for (int k = 0; k < 4; k++) {
                float much = weight(x, y, k);
                block += much * LightCoordsUtil.smoothBlock(lights[corner(x, y, k)]);
                sky += much * LightCoordsUtil.smoothSky(lights[corner(x, y, k)]);
            }
            return LightCoordsUtil.smoothPack(Math.round(block), Math.round(sky));
        }

        @Override
        public float shade(float x, float y) {
            float sum = 0.0F;
            for (int k = 0; k < 4; k++) sum += weight(x, y, k) * shades[corner(x, y, k)];
            return sum;
        }

        private float across(float x) { return Mth.clamp((x - 8.0F) / 16.0F + size / 2.0F, 0.0F, size); }

        private float up(float y) { return Mth.clamp(y / 16.0F, 0.0F, size); }

        /** The cell's corner {@code k}: 0 lower left, 1 lower right, 2 and 3 over them. */
        private int corner(float x, float y, int k) {
            return (Math.min((int) up(y), size - 1) + (k >> 1)) * (size + 1) + Math.min((int) across(x), size - 1) + (k & 1);
        }

        private float weight(float x, float y, int k) {
            float a = across(x), b = up(y);
            a -= Math.min((int) a, size - 1);
            b -= Math.min((int) b, size - 1);
            return ((k & 1) == 0 ? 1.0F - a : a) * (k < 2 ? 1.0F - b : b);
        }
    }

    /** @param lights the light of each row of blocks, from the floor up */
    static void part(PartModel model, PoseStack.Pose pose, VertexConsumer vc, int size, float turn, float down, int colour, int[] lights, int glow) {
        part(model, pose, vc, size, turn, down, colour, (x, y) -> lights[Mth.clamp((int) (y / 16.0F), 0, lights.length - 1)], glow);
    }

    /**
     * @param size 5 or 3 blocks
     * @param turn degrees to the right, as seen from the side drawn
     * @param down px it has gone into the floor
     * @param glow at least this much block light, 0 .. 15; what glows lies in no shadow
     */
    static void part(PartModel model, PoseStack.Pose pose, VertexConsumer vc, int size, float turn, float down, int colour, Lamp lamp, int glow) {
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
                        int light = lamp.light(p[0], p[1]), own = glow > 0 ? colour : ARGB.scaleRGB(colour, lamp.shade(p[0], p[1]));
                        vc.addVertex(pose, p[0] / 16.0F, p[1] / 16.0F, p[2] / 16.0F).setColor(own).setUv(p[3], p[4]).setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(glow > 0 ? LightCoordsUtil.lightCoordsWithEmission(light, glow) : light).setNormal(pose, 0.0F, 1.0F, 0.0F);
                    }
                }
            });
        }
    }
}
