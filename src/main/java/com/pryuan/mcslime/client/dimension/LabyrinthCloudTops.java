package com.pryuan.mcslime.client.dimension;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthCloudBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import java.util.Arrays;
import java.util.function.IntPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where the Impossible Sky's cloud mounds stand, for the cloud slices' shader ({@link LabyrinthCloudLight}): a
 * {@link #SIZE} x {@link #SIZE} texture, one texel per block column around the camera, holding the top surface of the
 * column's cloud blocks (red channel, 0 = no cloud block in the scanned band). The slices draw only where a column's
 * mound reaches up to them, so they thicken the tops of the cloud mounds and the valleys between them stay clear.
 *
 * <p>Texel = world x / z wrapped to {@link #SIZE} (the texture repeats), so moving the camera only rescans the columns
 * that enter the window: nothing is redone per frame. A column whose chunk is not loaded yet stays pending and is
 * retried every {@link #RETRY_FRAMES} frames until it loads; at most {@link #BUDGET} columns are scanned a frame.
 */
public final class LabyrinthCloudTops {
    public static final Identifier TEXTURE = McSlimeMod.id("dynamic/labyrinth_cloud_tops");
    /** Texels per side; the window is the camera's block column -{@code SIZE/2} .. {@code SIZE/2 - 1}. */
    public static final int SIZE = 256;
    /** The scanned band: the sea's floor up to just over the highest slice (block y, inclusive). */
    public static final int SCAN_BOTTOM = LabyrinthLayout.CLOUD_MIN, SCAN_TOP = 37;
    /** A column counts as a mound only above the sea's flat floor (its top block over {@code CLOUD_MAX}). */
    public static final int MOUND_MIN_SURFACE = LabyrinthLayout.CLOUD_MAX + 2;
    /** The slices fade out between these horizontal distances from the camera, inside the window. */
    public static final float FADE_START = 110.0F, FADE_END = 126.0F;
    /** {@link #minTop} as the slice normal's z: {@code (minTop - TOP_BASE) / TOP_RANGE}, decoded with a round. */
    public static final int TOP_BASE = 24, TOP_RANGE = 16;
    static final int RETRY_FRAMES = 10;
    /** Columns scanned per frame at most (the first fill spreads over a few frames). */
    static final int BUDGET = 8192;
    private static final int UNSET = Integer.MIN_VALUE;
    /** Review aid with {@code MCSLIME_CLOUD_DEBUG=1}: logs the map's fill and writes it to cloud_tops.png. */
    private static final boolean DEBUG = "1".equals(System.getenv("MCSLIME_CLOUD_DEBUG"));

    private static DynamicTexture texture;
    private static final int[] heldX = new int[SIZE * SIZE], heldZ = new int[SIZE * SIZE];
    private static int centreX = UNSET, centreZ = UNSET, pending, frame;
    private static boolean overBudget;

    private LabyrinthCloudTops() {}

    /** The top surface (block y + 1) of the highest cloud block in the scanned band, or 0 if there is none. */
    public static int surfaceOf(IntPredicate cloudAtY) {
        for (int y = SCAN_TOP; y >= SCAN_BOTTOM; y--) if (cloudAtY.test(y)) return y + 1;
        return 0;
    }

    /**
     * The lowest column top that shows a slice at {@code sliceY}: the mound must reach to within a block under the
     * slice (top >= y - 1), and be a mound at all (over the flat floor), so the valleys get no slices.
     */
    public static int minTop(float sliceY) {
        return Math.max(MOUND_MIN_SURFACE, Mth.ceil(sliceY - 1.0F));
    }

    public static float encodeMinTop(int minTop) {
        return (minTop - TOP_BASE) / (float) TOP_RANGE;
    }

    /** As the shader reads it back from the normal's signed byte. */
    public static int decodeMinTop(float stored) {
        return Math.round(Math.round(stored * 127.0F) / 127.0F * TOP_RANGE) + TOP_BASE;
    }

    public static boolean shows(int surface, float sliceY) {
        return surface >= minTop(sliceY);
    }

    /** 1 near the camera, easing to 0 by {@link #FADE_END} (the window's edge), so nothing past it draws unmasked. */
    public static float edgeFade(float dx, float dz) {
        float d = Mth.sqrt(dx * dx + dz * dz);
        float t = Mth.clamp((d - FADE_START) / (FADE_END - FADE_START), 0.0F, 1.0F);
        return 1.0F - t * t * (3.0F - 2.0F * t);
    }

    static boolean isCloud(BlockState state) {
        return state.getBlock() instanceof LabyrinthCloudBlock || state.is(McSlimeBlocks.LABYRINTH_CLOUD.get());
    }

    /** Brings the texture up to date for a camera at (x, z): call once a frame before the slices are submitted. */
    public static void update(Level level, double camX, double camZ) {
        Minecraft mc = Minecraft.getInstance();
        if (texture == null) {
            texture = new DynamicTexture(() -> "mcslime labyrinth cloud tops", SIZE, SIZE, true);
            mc.getTextureManager().register(TEXTURE, texture);
            Arrays.fill(heldX, UNSET);
            Arrays.fill(heldZ, UNSET);
            centreX = UNSET;
        }
        int cx = Mth.floor(camX), cz = Mth.floor(camZ);
        boolean moved = cx != centreX || cz != centreZ;
        frame++;
        if (!moved && (pending == 0 || (!overBudget && frame % RETRY_FRAMES != 0))) return;
        centreX = cx;
        centreZ = cz;

        boolean changed = false;
        int left = 0, scanned = 0;
        overBudget = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = cx - SIZE / 2; x < cx + SIZE / 2; x++) {
            for (int z = cz - SIZE / 2; z < cz + SIZE / 2; z++) {
                int tx = x & (SIZE - 1), tz = z & (SIZE - 1), i = tz * SIZE + tx;
                if (heldX[i] == x && heldZ[i] == z) continue;
                // not level.hasChunk: on the client it is always true, and a missing chunk reads as air
                net.minecraft.world.level.chunk.ChunkAccess chunk = level.getChunkSource().getChunk(x >> 4, z >> 4,
                        net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
                if (chunk == null) {
                    left++;
                    if (heldX[i] != UNSET) {   // an old column from the far side: blank until this one loads
                        texture.getPixels().setPixel(tx, tz, 0);
                        heldX[i] = heldZ[i] = UNSET;
                        changed = true;
                    }
                    continue;
                }
                if (scanned++ >= BUDGET) {
                    left++;
                    overBudget = true;
                    continue;
                }
                final int fx = x, fz = z;
                int surface = surfaceOf(y -> isCloud(chunk.getBlockState(pos.set(fx, y, fz))));
                texture.getPixels().setPixel(tx, tz, ARGB.color(255, surface, 0, 0));
                heldX[i] = x;
                heldZ[i] = z;
                changed = true;
            }
        }
        pending = left;
        if (changed) texture.upload();
        if (DEBUG && changed) dump(cx, cz);
    }

    private static void dump(int cx, int cz) {
        int mounds = 0, floor = 0, none = 0;
        for (int i = 0; i < SIZE * SIZE; i++) {
            int top = (texture.getPixels().getPixel(i % SIZE, i / SIZE) >> 16) & 255;
            if (top >= MOUND_MIN_SURFACE) mounds++;
            else if (top > 0) floor++;
            else none++;
        }
        McSlimeMod.LOGGER.info("[cloud tops] centre {} {} pending {} mounds {} floor {} none {}", cx, cz, pending, mounds, floor, none);
        try {
            texture.getPixels().writeToFile(java.nio.file.Path.of("cloud_tops.png"));
        } catch (java.io.IOException ignored) {
        }
    }
}
