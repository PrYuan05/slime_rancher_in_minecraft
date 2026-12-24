package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PlortDoorBlock;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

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

    /** The mean colour of the picture of a round door's frame (docs/art_spec_v7/labyrinth/build_gem_doors.py). */
    private static final float[] FRAME = {0.650F, 0.647F, 0.668F};

    /** As {@link #of}, for the frame of a round door: as light as the rock round it. */
    public static float[] frame(PlortDoorBlockEntity be) {
        return times(rock(be), 1.0F, FRAME);
    }

    private static float[] times(float[] rock, float much, float[] own) {
        float[] out = {1, 1, 1};
        for (int i = 0; rock != null && i < 3; i++) out[i] = Math.max(0.25F, Math.min(1.0F, rock[i] * much / own[i]));
        return out;
    }

    /** The mean colour of the blocks framing the opening, or null when none has one. */
    private static float[] rock(PlortDoorBlockEntity be) {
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
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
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
