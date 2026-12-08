package com.pryuan.mcslime.world.archipelago;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Route A spawn plateau: the empty 48 x 48 build ground that replaced the Conservatory. The terrain itself (flat
 * floor, boulder rim, gaps, portal niches) comes from Rainbow Fields' kit; this only puts the progression guide
 * beacon on its 5 x 5 round stone base north of the spawn point, once, when the server starts.
 */
public final class SpawnPlateau {
    /** Guide beacon column (x, z): 24 blocks north of the spawn point, inside the rim. */
    public static final int BEACON_X = 0, BEACON_Z = -24;

    private SpawnPlateau() {}

    public static void onServerStarted(ServerStartedEvent event) {
        ServerLevel level = event.getServer().overworld();
        if (!ArchipelagoTerrain.isBound()) return;
        placeGuideBeacon(level);
    }

    /** Places the beacon on a round stone base unless it is already there. Returns the beacon position or null. */
    public static BlockPos placeGuideBeacon(ServerLevel level) {
        level.getChunk(BEACON_X >> 4, BEACON_Z >> 4);
        // scan the column itself: the archipelago kit sculpts after the chunk's heightmaps are built, so they can
        // sit a few blocks under the real ground; start well above the plateau and stop at the first solid block
        int top = Math.min(level.getMaxY(), Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BEACON_X, BEACON_Z),
                ArchipelagoTopology.CONSERVATORY_PLATEAU_Y + 24));
        BlockPos ground = new BlockPos(BEACON_X, top, BEACON_Z);
        while (top > level.getMinY()) {
            var st = level.getBlockState(ground);
            if (st.is(McSlimeBlocks.GUIDE_BEACON.get())) return ground;
            if (st.isSolidRender()) break;   // plants, short grass and air above it are passed over
            ground = new BlockPos(BEACON_X, --top, BEACON_Z);
        }
        if (Math.abs(top - ArchipelagoTopology.CONSERVATORY_PLATEAU_Y) > 3) {
            McSlimeMod.LOGGER.warn("[SpawnPlateau] no plateau at ({}, {}): top {} -- guide beacon not placed", BEACON_X, BEACON_Z, top);
            return null;
        }
        clearPlateau(level, top);
        BlockState stone = McSlimeBlocks.SR2_SOFT_ROCK_LIGHT.get().defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz > 6) continue;   // 5 x 5 with the corners rounded off
                BlockPos p = ground.offset(dx, 0, dz);
                level.setBlock(p, stone, Block.UPDATE_CLIENTS);
                for (int dy = 1; dy <= 4; dy++) {
                    if (!level.getBlockState(p.above(dy)).isAir()) level.setBlock(p.above(dy), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        BlockPos beacon = ground.above();
        level.setBlock(beacon, McSlimeBlocks.GUIDE_BEACON.get().defaultBlockState(), Block.UPDATE_ALL);
        McSlimeMod.LOGGER.info("[SpawnPlateau] guide beacon placed at {}", beacon);
        return beacon;
    }

    /** Radius of the open build floor that is cleared once (inside the boulder rim, whose inner face is near 35). */
    public static final int CLEAR_RADIUS = 33;

    /**
     * One-time clean-up of the plateau floor when the beacon is first placed (a new world, so nothing of the player's
     * is there yet): the flora biome modifiers (wild fruit trees, slime carrots) and any pond know nothing about the
     * plateau, so trees, crops and fluids inside the rim are removed and the floor is made rainbow grass on soil
     * again. Short grass is kept. Blocks change without neighbour updates, so no leaf decay or fluid flow cascades.
     */
    private static void clearPlateau(ServerLevel level, int top) {
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        BlockState grass = McSlimeBlocks.RAINBOW_GRASS_BLOCK.get().defaultBlockState();
        BlockState soil = McSlimeBlocks.SR2_SOIL.get().defaultBlockState();
        int cleared = 0;
        for (int dx = -CLEAR_RADIUS; dx <= CLEAR_RADIUS; dx++) {
            for (int dz = -CLEAR_RADIUS; dz <= CLEAR_RADIUS; dz++) {
                if (dx * dx + dz * dz > CLEAR_RADIUS * CLEAR_RADIUS) continue;
                int x = BEACON_X + dx, z = BEACON_Z + 24 + dz;   // centred on the plateau (the spawn point), not the beacon
                for (int y = top + 1; y <= top + 28; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir() || st.is(McSlimeBlocks.GUIDE_BEACON.get())) continue;
                    if (y == top + 1 && st.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS)) continue;
                    if (y == top + 1 && st.is(McSlimeBlocks.RAINBOW_SHORT_GRASS.get())) continue;
                    level.setBlock(p, air, flags);
                    cleared++;
                }
                // the floor: ponds, tree roots (dirt) and stray blocks become grass on soil again
                for (int y = top - 4; y <= top; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState st = level.getBlockState(p);
                    boolean wrong = !st.getFluidState().isEmpty() || st.isAir() || (y == top && !st.is(grass.getBlock())
                            && !st.is(McSlimeBlocks.SR2_SOFT_ROCK_LIGHT.get()) && !st.is(McSlimeBlocks.SR2_SOFT_ROCK.get()));
                    if (wrong) {
                        level.setBlock(p, y == top ? grass : soil, flags);
                        cleared++;
                    }
                }
            }
        }
        McSlimeMod.LOGGER.info("[SpawnPlateau] plateau floor cleared ({} blocks)", cleared);
    }
}
