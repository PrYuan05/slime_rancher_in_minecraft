package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.GemDoorMove;
import com.pryuan.mcslime.block.GemDoorWall;
import com.pryuan.mcslime.block.PlortDoorBlock;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The plort door's stone takes the colour of the rock round its doorway (the user: "讓你的牆變成可以更具四周顏色改變
 * (稍微深一點)"): the average colour of the blocks framing the opening (each block's texture averaged once), a little
 * darker. Returned as a multiplier for the slab's stone, scaled so the slab ends up about that colour times 0.87; the
 * crystal and the glowing lines are not tinted.
 */
public final class DoorRockTint {
    private static final Map<String, int[]> TEXTURE_MEAN = new ConcurrentHashMap<>();
    private static final float DARKER = 0.87F;
    /** The slab stone's own mean colour (its painted seal region), measured once. */
    private static volatile float[] slabMean;

    private DoorRockTint() {}

    /** {r, g, b} multipliers in 0.25 .. 1 for the door's stone; white when nothing round it has a colour. */
    public static float[] of(PlortDoorBlockEntity be) {
        return times(rock(be), DARKER, slab());
    }

    /** The mean colour of the picture of a round door's edge (docs/art_spec_v7/labyrinth/build_gem_doors.py). */
    private static final float[] FRAME = {0.671F, 0.663F, 0.685F};

    /** The mean colour of the picture of a round door's turning stone, and how bright that is drawn where nothing round it has a colour. */
    private static final float[] STONE = {0.517F, 0.493F, 0.588F};
    private static final float OWN = 0.92F;
    /** How bright the rock's colour is drawn on the frame and on the turning stone (the wall next to them: 0.8). Reckoned in before the limit of 1, so that light rock keeps its hue. */
    private static final float FRAME_AS_ROCK = 0.84F, STONE_AS_ROCK = 0.713F;

    /** How many numbers {@link #round} gives. */
    public static final int ROUND = 12;

    /**
     * For a round door that faces north or south, first its side towards +z / +x and then the other: {r, g, b} multipliers of the hole's edge, which
     * is as light as the wall round it, then those of the turning stone. The user (2026-12-24): every door's colour follows its surroundings, so
     * the stone is grey-violet beside grey-violet stone and dark in a dark cave.
     */
    public static float[] round(PlortDoorBlockEntity be) {
        BlockState state = be.getBlockState();
        Direction front = !state.hasProperty(PlortDoorBlock.AXIS) || state.getValue(PlortDoorBlock.AXIS) == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        float[] out = new float[ROUND];
        for (int side = 0; side < 2; side++) {
            float[] rock = wall(be, side == 0 ? front : front.getOpposite());
            System.arraycopy(framing(rock), 0, out, 6 * side, 3);
            System.arraycopy(turning(rock), 0, out, 6 * side + 3, 3);
        }
        return out;
    }

    /** The mean colour of the wall that a round door shows on this side ({@link GemDoorWall}). */
    private static float @Nullable [] wall(PlortDoorBlockEntity be, Direction face) {
        Level level = be.getLevel();
        if (level == null) return null;
        int size = be.height(), half = size / 2;
        Direction along = face.getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
        float[] sum = new float[3];
        double much = 0.0;
        for (int j = 0; j < size; j++) for (int i = -half; i <= half; i++) {
            double area = 0.0;
            for (double[] b : GemDoorMove.wall(size, i, j)) area += (b[2] - b[0]) * (b[3] - b[1]);
            if (area == 0.0) continue;
            BlockPos cell = be.getBlockPos().relative(along, i).above(j);
            for (int way = -1; way <= 1; way += 2) {                                          // the middle column: half of it like either side
                if (i * way < 0) continue;
                int[] c = mean(GemDoorWall.beside(level, cell, face, size, i, j, way), level, cell);
                if (c == null) continue;
                double part = i == 0 ? area / 2.0 : area;
                for (int k = 0; k < 3; k++) sum[k] += (float) (part * c[k] / 255.0);
                much += part;
            }
        }
        return much == 0.0 ? null : new float[]{(float) (sum[0] / much), (float) (sum[1] / much), (float) (sum[2] / much)};
    }

    /** The frame's multipliers beside rock of this colour (0 .. 1), or beside nothing. */
    static float[] framing(float @Nullable [] rock) {
        return rock == null ? new float[]{FRAME_AS_ROCK, FRAME_AS_ROCK, FRAME_AS_ROCK} : times(rock, FRAME_AS_ROCK, FRAME);
    }

    /** The turning stone's multipliers beside rock of this colour (0 .. 1), or beside nothing. */
    static float[] turning(float @Nullable [] rock) {
        return rock == null ? new float[]{OWN, OWN, OWN} : times(rock, STONE_AS_ROCK, STONE);
    }

    private static float[] times(float[] rock, float much, float[] own) {
        float[] out = {1, 1, 1};
        for (int i = 0; rock != null && i < 3; i++) out[i] = Math.max(0.25F, Math.min(1.0F, rock[i] * much / own[i]));
        return out;
    }

    /** The mean colour of the stones framing the opening; where there are none, of whatever else is there; null when nothing has a colour. */
    private static float @Nullable [] rock(PlortDoorBlockEntity be) {
        float[] stones = beside(be, true);
        return stones != null ? stones : beside(be, false);
    }

    private static float @Nullable [] beside(PlortDoorBlockEntity be, boolean onlyRock) {
        Level level = be.getLevel();
        if (level == null) return null;
        BlockState st = be.getBlockState();
        boolean alongX = !st.hasProperty(PlortDoorBlock.AXIS) || st.getValue(PlortDoorBlock.AXIS) == Direction.Axis.X;
        int half = (be.width() - 1) / 2, h = be.height();
        BlockPos o = be.getBlockPos();
        long r = 0, g = 0, b = 0, n = 0;
        for (int a = -half - 2; a <= half + 2; a++) for (int j = 0; j <= h + 1; j++) {
            if (Math.abs(a) <= half && j < h) continue;   // the opening itself
            BlockPos p = alongX ? o.offset(a, j, 0) : o.offset(0, j, a);
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !s.getFluidState().isEmpty() || onlyRock && !PlortDoorBlockEntity.isRock(s)) continue;
            int[] c = mean(s, level, p);
            if (c == null) continue;
            r += c[0];
            g += c[1];
            b += c[2];
            n++;
        }
        return n == 0 ? null : new float[]{r / (float) n / 255.0F, g / (float) n / 255.0F, b / (float) n / 255.0F};
    }

    private static int[] mean(BlockState s, Level level, BlockPos p) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(s.getBlock());
        int[] c = TEXTURE_MEAN.computeIfAbsent(id.toString(), k -> {
            int[] m = textureMean(Identifier.fromNamespaceAndPath(id.getNamespace(), "textures/block/" + id.getPath() + ".png"));
            return m != null ? m : new int[]{-1, -1, -1};
        });
        if (c[0] >= 0) return c;
        int col = s.getMapColor(level, p).col;   // no texture of the same name: its map colour
        return col == 0 ? null : new int[]{(col >> 16) & 255, (col >> 8) & 255, col & 255};
    }

    private static float[] slab() {
        float[] m = slabMean;
        if (m == null) {
            int[] c = textureMean(PlortDoorRenderer.TEX);
            m = c == null ? new float[]{0.6F, 0.6F, 0.6F} : new float[]{Math.max(0.1F, c[0] / 255.0F), Math.max(0.1F, c[1] / 255.0F), Math.max(0.1F, c[2] / 255.0F)};
            slabMean = m;
        }
        return m;
    }

    /** The mean colour of a texture's opaque pixels (its first frame's square for an animated strip). */
    private static int[] textureMean(Identifier tex) {
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(tex);
            if (res.isEmpty()) return null;
            java.awt.image.BufferedImage img;
            try (var in = res.get().open()) {
                img = javax.imageio.ImageIO.read(in);
            }
            if (img == null) return null;
            int w = img.getWidth(), hgt = Math.min(img.getHeight(), w);
            long r = 0, g = 0, b = 0, n = 0;
            for (int y = 0; y < hgt; y++) for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                if ((argb >>> 24) < 128) continue;
                r += (argb >> 16) & 255;
                g += (argb >> 8) & 255;
                b += argb & 255;
                n++;
            }
            return n == 0 ? null : new int[]{(int) (r / n), (int) (g / n), (int) (b / n)};
        } catch (Exception e) {
            McSlimeMod.LOGGER.debug("No colour for {}: {}", tex, e.toString());
            return null;
        }
    }
}
