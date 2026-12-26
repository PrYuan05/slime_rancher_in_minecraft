package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The trims' collision boxes are filled in straight away; each must be what joining its small boxes one by one gave. */
class LabyrinthCopperTrimShapesTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** as it was made before 2026-12-27 */
    private static VoxelShape joined(long solid) {
        VoxelShape out = Shapes.empty();
        for (int y = 0; y < 4; y++) for (int z = 0; z < 4; z++) for (int x = 0, from = -1; x <= 4; x++) {
            boolean on = x < 4 && (solid >>> (x + 4 * z + 16 * y) & 1) != 0;
            if (on && from < 0) from = x;
            if (!on && from >= 0) {
                out = Shapes.or(out, Block.box(from * 4, y * 4, z * 4, x * 4, y * 4 + 4, z * 4 + 4));
                from = -1;
            }
        }
        return out;
    }

    @Test
    void everyShapeIsWhatItWas() {
        List<String> bad = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (int i = 0; i < LabyrinthCopperTrimBlock.PARTS; i++) {
            long solid = LabyrinthCopperTrimBlock.solid(i);
            if (!seen.add(solid)) continue;
            VoxelShape was = joined(solid), is = LabyrinthCopperTrimBlock.shape(solid);
            boolean same = was.isEmpty() == is.isEmpty() && !Shapes.joinIsNotEmpty(was, is, BooleanOp.NOT_SAME) && Block.isShapeFullBlock(was) == Block.isShapeFullBlock(is);
            if (same && !was.isEmpty()) same = was.bounds().equals(is.bounds());        // whether water can wash it away hangs on its size
            for (Direction d : Direction.values()) same = same && !Shapes.joinIsNotEmpty(was.getFaceShape(d), is.getFaceShape(d), BooleanOp.NOT_SAME) && Block.isFaceFull(was, d) == Block.isFaceFull(is, d);
            if (!same) bad.add("part " + i + " " + Long.toHexString(solid));
        }
        assertTrue(seen.size() > 20000, "only " + seen.size() + " shapes looked at");
        assertTrue(bad.isEmpty(), bad.size() + " shapes are not what they were: " + bad.stream().limit(10).toList());
    }

    @Test
    void oneSmallCubeIsWhereItsBitSays() {
        for (int i = 0; i < 64; i++) {
            int x = i % 4, z = i / 4 % 4, y = i / 16;
            assertEquals(Block.box(x * 4, y * 4, z * 4, x * 4 + 4, y * 4 + 4, z * 4 + 4).bounds(), LabyrinthCopperTrimBlock.shape(1L << i).bounds(), "bit " + i);
        }
        assertSame(Shapes.block(), LabyrinthCopperTrimBlock.shape(-1L));
        assertTrue(LabyrinthCopperTrimBlock.shape(0L).isEmpty());
    }
}
