package com.pryuan.mcslime.world.archkit;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The four approval samples of the architecture spec, built side by side on a flattened test ground:
 * 1 portal seat + arch gate (ruin), 2 weathered arch bridge over a ravine (ruin),
 * 3 tall gilded labyrinth arcade (labyrinth), 4 mini glass ecodome (labyrinth).
 */
public final class ArchSamples {
    private ArchSamples() {}

    /** First air layer above the test ground. */
    public static final int G = 170;
    public static final int X0 = 1995, X1 = 2225, Z0 = 1995, Z1 = 2075;
    public static final int PORTAL_X = 2030, BRIDGE_X = 2090, CORRIDOR_X = 2145, DOME_X = 2200, ROW_Z = 2040;

    public static void build(ServerLevel level) {
        ArchSink.LevelSink s = new ArchSink.LevelSink(level);
        BlockState air = Blocks.AIR.defaultBlockState(), stone = Blocks.STONE.defaultBlockState(),
                dirt = Blocks.DIRT.defaultBlockState(), grass = Blocks.GRASS_BLOCK.defaultBlockState(), water = Blocks.WATER.defaultBlockState();
        // flat test ground, with a winding ravine for the bridge
        for (int x = X0; x <= X1; x++)
            for (int z = Z0; z <= Z1; z++) {
                double bank = 13 + 1.6 * Math.sin(z * 0.19) + 0.8 * Math.sin(z * 0.53 + 1.3);
                if (Math.abs(z - ROW_Z) <= 7) bank = Math.max(bank, 13.0);
                boolean ravine = Math.abs(x - BRIDGE_X - (Math.abs(z - ROW_Z) <= 7 ? 0 : 1.2 * Math.sin(z * 0.11))) < bank;
                for (int y = G - 18; y <= G + 40; y++) {
                    BlockState st;
                    if (y >= G) st = air;
                    else if (ravine && y >= G - 10) st = y <= G - 8 ? water : air;
                    else if (ravine && y == G - 11) st = Blocks.GRAVEL.defaultBlockState();
                    else st = y == G - 1 ? grass : y >= G - 4 ? dirt : stone;
                    s.set(x, y, z, st);
                }
            }
        ArchKit.Palette ruin = ArchKit.ruin(), laby = ArchKit.labyrinth();
        // 1: portal seat with the arch gate behind it, four pillars (two broken) on the paving ring
        ArchKit.portalPlinth(s, PORTAL_X, G, ROW_Z, ruin, 11);
        ArchKit.archGate(new ArchKit.Frame(s, PORTAL_X, G, ROW_Z - 16, Direction.SOUTH), ruin, 12);
        int[][] pil = {{8, 8, 13, 0}, {-8, 8, 12, 1}, {8, -8, 13, 1}, {-8, -8, 13, 0}};
        for (int[] q : pil) ArchKit.pillar(s, PORTAL_X + q[0], G, ROW_Z + q[1], q[2], ruin, q[3] == 1, 13 + q[0] * 7L + q[1]);
        // 2: weathered bridge across the ravine
        ArchKit.ruinBridge(new ArchKit.Frame(s, BRIDGE_X, G, ROW_Z, Direction.SOUTH), ruin, 21);
        // 3: labyrinth arcade, entrance at the north end, running south
        ArchKit.corridor(new ArchKit.Frame(s, CORRIDOR_X, G, ROW_Z - 25, Direction.NORTH), laby, 4, 31);
        // 4: ecodome
        ArchKit.ecodome(s, DOME_X, G, ROW_Z, laby, 41);
        s.finish();
    }
}
