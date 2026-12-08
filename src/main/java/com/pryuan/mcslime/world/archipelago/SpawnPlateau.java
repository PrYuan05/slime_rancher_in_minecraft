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
 * floor, boulder rim, gaps, portal niches) comes from Rainbow Fields' kit; this puts the progression guide beacon on
 * its 5 x 5 round stone base north of the spawn point and the five portal pads (rim gaps and niches, route A M2) on
 * the plateau, once, when the server starts.
 */
public final class SpawnPlateau {
    /** Guide beacon column (x, z): 24 blocks north of the spawn point, inside the rim. */
    public static final int BEACON_X = 0, BEACON_Z = -24;

    private SpawnPlateau() {}

    public static void onServerStarted(ServerStartedEvent event) {
        ServerLevel level = event.getServer().overworld();
        if (!ArchipelagoTerrain.isBound()) return;
        placeGuideBeacon(level);
        placePortalPads(level);
        // Gordo shortcuts: a far pad appears outside the cave when its Gordo bursts (and on start for ones already open)
        com.pryuan.mcslime.progression.LinkNodeManager.addUnlockListener((lvl, flag) -> placeShortcuts(lvl.getServer().overworld(), flag));
        for (PortalNetwork.ShortcutSite site : PortalNetwork.SHORTCUT_SITES) {
            if (com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, site.pad().unlockFlag())) placeShortcuts(level, site.pad().unlockFlag());
        }
    }

    // ------------------------------------------------------------------ portal pads (route A M2, blueprint 3.3)

    /** Pad centres on the plateau: rim-gap pads stand just outside the boulder rim, niche pads on the niche floors. */
    static final double GAP_PAD_R = 48;

    /** Where a player stands on a plateau pad (the block above its centre), or null for any other link id. */
    public static BlockPos padSpot(String linkId) {
        double[] gaps = com.pryuan.mcslime.world.terrain.TerrainKits.RainbowFields.GAP_ANGLES;
        double[] niches = com.pryuan.mcslime.world.terrain.TerrainKits.RainbowFields.NICHES;
        double a, r;
        int i = PortalNetwork.PLATEAU_PADS.stream().map(PortalNetwork.Pad::linkId).toList().indexOf(linkId);
        if (i < 0) return null;
        if (i < 2) {
            a = gaps[i];
            r = GAP_PAD_R;
        } else {
            a = niches[i - 2];
            r = com.pryuan.mcslime.world.terrain.TerrainKits.RainbowFields.NICHE_R;
        }
        return new BlockPos((int) Math.round(Math.cos(a) * r), ArchipelagoTopology.CONSERVATORY_PLATEAU_Y + 1, (int) Math.round(Math.sin(a) * r));
    }

    /** Builds the five plateau pads (two rim gaps, three niches) unless they are already there. */
    public static void placePortalPads(ServerLevel level) {
        for (PortalNetwork.Pad pad : PortalNetwork.PLATEAU_PADS) {
            BlockPos spot = padSpot(pad.linkId());
            buildPad(level, spot.getX(), spot.getZ(), pad, pad.fallback());
        }
    }

    /** Builds the far pad of every Gordo shortcut opened by {@code flag}. */
    static void placeShortcuts(ServerLevel level, String flag) {
        for (PortalNetwork.ShortcutSite site : PortalNetwork.SHORTCUT_SITES) {
            if (!site.pad().unlockFlag().equals(flag) && !com.pryuan.mcslime.progression.ProgressionSavedData.normalizeId(site.pad().unlockFlag())
                    .equals(com.pryuan.mcslime.progression.ProgressionSavedData.normalizeId(flag))) continue;
            BlockPos back = padSpot(site.pad().targetLinkId());
            buildPad(level, site.x(), site.z(), site.pad(), back == null ? BlockPos.ZERO : back);
        }
    }

    /**
     * A 5 x 5 round stone base (corners off) on the ground at (x, z) with a 3 x 3 story portal in its middle, all
     * configured as {@code pad}; the space above is cleared. Does nothing when the pad is already built.
     * Returns the spot a player stands on, or null.
     */
    public static BlockPos buildPad(ServerLevel level, int x, int z, PortalNetwork.Pad pad, BlockPos fallback) {
        level.getChunk(x >> 4, z >> 4);
        int top = groundTop(level, x, z);
        BlockPos c = new BlockPos(x, top, z);
        if (level.getBlockState(c).is(McSlimeBlocks.STORY_PORTAL.get())) return c.above();
        BlockState stone = McSlimeBlocks.SR2_SOFT_ROCK_LIGHT.get().defaultBlockState();
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz > 6) continue;
                BlockPos p = c.offset(dx, 0, dz);
                boolean centre = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                level.setBlock(p, centre ? McSlimeBlocks.STORY_PORTAL.get().defaultBlockState() : stone, Block.UPDATE_ALL);
                level.setBlock(p.below(), stone, Block.UPDATE_CLIENTS);
                for (int dy = 1; dy <= 4; dy++) {
                    if (!level.getBlockState(p.above(dy)).isAir()) level.setBlock(p.above(dy), air, Block.UPDATE_CLIENTS);
                }
                if (centre && level.getBlockEntity(p) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity be) {
                    be.configure(pad.linkId(), pad.unlockFlag(), pad.targetLinkId(), "minecraft:overworld", fallback);
                }
            }
        }
        com.pryuan.mcslime.progression.LinkNodeManager.registerAnchor(level, pad.linkId(),
                net.minecraft.core.GlobalPos.of(level.dimension(), c.above()));
        McSlimeMod.LOGGER.info("[SpawnPlateau] portal pad {} at {}", pad.linkId(), c.toShortString());
        return c.above();
    }

    /** Top solid (or liquid) block of a column, scanning the blocks themselves (the kit can leave heightmaps low). */
    static int groundTop(ServerLevel level, int x, int z) {
        int y = Math.min(level.getMaxY(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 24);
        for (; y > level.getMinY(); y--) {
            var st = level.getBlockState(new BlockPos(x, y, z));
            if (st.isSolidRender() || !st.getFluidState().isEmpty() || st.is(McSlimeBlocks.STORY_PORTAL.get())) return y;
        }
        return ArchipelagoTopology.SEA_LEVEL;
    }

    /** Places the beacon on a round stone base unless it is already there. Returns the beacon position or null. */
    public static BlockPos placeGuideBeacon(ServerLevel level) {
        level.getChunk(BEACON_X >> 4, BEACON_Z >> 4);
        // scan the column itself: the archipelago kit sculpts after the chunk's heightmaps are built, so they can
        // sit a few blocks under the real ground; start well above the plateau and stop at the first solid block
        int top = Math.min(level.getMaxY(), Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BEACON_X, BEACON_Z) + 24,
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
