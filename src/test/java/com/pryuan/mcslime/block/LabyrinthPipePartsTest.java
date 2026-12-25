package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.block.LabyrinthPipeKitBlock.Kind;
import com.pryuan.mcslime.block.LabyrinthPipeThinElbowBlock.Ends;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The parts the round pipes had lacked: T joint, window and torn end (3 wide), bend and T (5 wide), bend (1 wide). */
class LabyrinthPipePartsTest {
    private static final BlockPos AT = new BlockPos(5, 70, -9);

    private static List<LabyrinthPipeKitBlock> parts() {
        return List.of(McSlimeBlocks.LABYRINTH_PIPE_MED_TEE.get(), McSlimeBlocks.LABYRINTH_PIPE_MED_WINDOW.get(), McSlimeBlocks.LABYRINTH_PIPE_MED_BURST.get(),
                McSlimeBlocks.LABYRINTH_PIPE_LARGE_ELBOW.get(), McSlimeBlocks.LABYRINTH_PIPE_LARGE_TEE.get());
    }

    private static Map<BlockPos, BlockState> cells(LabyrinthPipeKitBlock block, int turn) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        Kind kind = block.kind();
        for (int p = 0; p < kind.shape.parts(); p++) {
            out.put(AT.offset(LabyrinthPipeKitBlock.turned(turn, kind.cell(p))), block.defaultBlockState().setValue(kind.part, p).setValue(LabyrinthPipeKitBlock.TURN, turn));
        }
        return out;
    }

    /** However it lies, an opening has the straight pipe's own ring of cells, and each of them knows its middle. */
    @Test
    void everyOpeningIsAsWideAsThePipe() {
        for (LabyrinthPipeKitBlock block : parts()) {
            int half = LabyrinthPipeKitBlock.halfWidth(block), ring = 8 * half, openings = block == McSlimeBlocks.LABYRINTH_PIPE_MED_BURST.get() ? 1 : block.kind() == Kind.TEE || block.kind() == Kind.LARGE_TEE ? 3 : 2;
            for (int turn = 0; turn < 24; turn++) {
                Map<BlockPos, BlockState> cells = cells(block, turn);
                assertEquals(block.kind().shape.parts(), cells.size(), block + " has two cells in one place");
                Map<BlockPos, Integer> ends = new HashMap<>();
                cells.forEach((p, s) -> {
                    for (Direction d : Direction.values()) {
                        BlockPos mid = LabyrinthPipeKitBlock.openEnd(s, p, d);
                        if (mid == null) continue;
                        assertTrue(!cells.containsKey(mid), block + ": its opening is stopped up");
                        assertEquals(half, Math.max(Math.abs(p.getX() - mid.getX()), Math.max(Math.abs(p.getY() - mid.getY()), Math.abs(p.getZ() - mid.getZ()))));
                        ends.merge(mid.relative(d), 1, Integer::sum);
                    }
                });
                assertEquals(openings, ends.size(), block + ", turn " + turn);
                for (int n : ends.values()) assertEquals(ring, n, block + ", turn " + turn);
            }
        }
    }

    /** The wide pipe's end is found from each of its cells, all three ways; a thin pipe has none. */
    @Test
    void theStraightPipesEnds() {
        for (Direction.Axis axis : Direction.Axis.values()) {
            Direction along = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
            BlockPos mid = AT.offset(axis == Direction.Axis.X ? 0 : 2, axis == Direction.Axis.Y ? 0 : 2, axis == Direction.Axis.Z ? 0 : 2);
            for (int p = 0; p < 16; p++) {
                BlockState s = McSlimeBlocks.LABYRINTH_PIPE_LARGE.get().defaultBlockState().setValue(LabyrinthPipeLargeBlock.AXIS, axis).setValue(LabyrinthPipeLargeBlock.PART, p);
                BlockPos at = LabyrinthPipeLargeBlock.partPos(AT, axis, p);
                for (Direction d : Direction.values()) assertEquals(d.getAxis() == axis ? mid : null, LabyrinthPipeKitBlock.openEnd(s, at, d), axis + ", part " + p + ", " + d);
            }
            assertNull(LabyrinthPipeKitBlock.openEnd(McSlimeBlocks.LABYRINTH_PIPE_THIN.get().defaultBlockState(), AT, along));
        }
        assertEquals(1, LabyrinthPipeKitBlock.halfWidth(McSlimeBlocks.LABYRINTH_PIPE_MED.get()));
        assertEquals(2, LabyrinthPipeKitBlock.halfWidth(McSlimeBlocks.LABYRINTH_PIPE_LARGE.get()));
        assertEquals(2, LabyrinthPipeKitBlock.halfWidth(McSlimeBlocks.LABYRINTH_PIPE_LARGE_TEE.get()));
        assertEquals(0, LabyrinthPipeKitBlock.halfWidth(McSlimeBlocks.LABYRINTH_PIPE_THIN.get()));
    }

    /** Turned or mirrored with a building, a piece is still whole: its cells stand where the turned piece has them. */
    @Test
    void aPieceTurnsWithItsBuilding() {
        for (LabyrinthPipeKitBlock block : parts()) {
            for (int turn = 0; turn < 24; turn++) {
                for (int way = 0; way < 6; way++) {
                    int w = way;
                    Map<BlockPos, BlockState> moved = new HashMap<>();
                    cells(block, turn).forEach((p, s) -> {
                        Vec3i d = p.subtract(AT);
                        Vec3i to = switch (w) {
                            case 0 -> new Vec3i(-d.getZ(), d.getY(), d.getX());
                            case 1 -> new Vec3i(-d.getX(), d.getY(), -d.getZ());
                            case 2 -> new Vec3i(d.getZ(), d.getY(), -d.getX());
                            case 3 -> new Vec3i(-d.getX(), d.getY(), d.getZ());
                            case 4 -> new Vec3i(d.getX(), d.getY(), -d.getZ());
                            default -> d;
                        };
                        BlockState is = switch (w) {
                            case 0 -> block.rotate(s, Rotation.CLOCKWISE_90);
                            case 1 -> block.rotate(s, Rotation.CLOCKWISE_180);
                            case 2 -> block.rotate(s, Rotation.COUNTERCLOCKWISE_90);
                            case 3 -> block.mirror(s, Mirror.FRONT_BACK);
                            case 4 -> block.mirror(s, Mirror.LEFT_RIGHT);
                            default -> s;
                        };
                        moved.put(AT.offset(to), is);
                    });
                    int now = moved.values().iterator().next().getValue(LabyrinthPipeKitBlock.TURN);
                    assertEquals(cells(block, now), moved, block + ", turn " + turn + ", way " + way);
                }
            }
        }
    }

    /** The thin bend: twelve ways, each named once, and it turns with its building. */
    @Test
    void theThinBend() {
        Set<Ends> all = EnumSet.noneOf(Ends.class);
        for (Direction a : Direction.values()) for (Direction b : Direction.values()) if (a.getAxis() != b.getAxis()) all.add(Ends.of(a, b));
        assertEquals(12, all.size());
        LabyrinthPipeThinElbowBlock bend = McSlimeBlocks.LABYRINTH_PIPE_THIN_ELBOW.get();
        for (Ends e : Ends.values()) {
            BlockState s = bend.defaultBlockState().setValue(LabyrinthPipeThinElbowBlock.ENDS, e);
            for (Rotation r : Rotation.values()) assertEquals(Ends.of(r.rotate(e.first), r.rotate(e.second)), bend.rotate(s, r).getValue(LabyrinthPipeThinElbowBlock.ENDS));
            for (Mirror m : Mirror.values()) assertEquals(Ends.of(m.mirror(e.first), m.mirror(e.second)), bend.mirror(s, m).getValue(LabyrinthPipeThinElbowBlock.ENDS));
        }
    }
}
