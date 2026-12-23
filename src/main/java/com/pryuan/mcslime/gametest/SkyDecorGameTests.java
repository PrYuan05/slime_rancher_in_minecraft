package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthBoulderBlock;
import com.pryuan.mcslime.block.LabyrinthIvyBlock;
import com.pryuan.mcslime.block.LabyrinthLampChainBlock;
import com.pryuan.mcslime.block.LabyrinthPendantBlock;
import com.pryuan.mcslime.block.LabyrinthPlantBlock;
import com.pryuan.mcslime.block.LabyrinthSkyEdgeBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.pryuan.mcslime.gametest.SkyLampGameTests.arena;
import static com.pryuan.mcslime.gametest.SkyLampGameTests.fill;
import static com.pryuan.mcslime.gametest.SkyLampGameTests.found;
import static com.pryuan.mcslime.gametest.SkyLampGameTests.turned;
import static com.pryuan.mcslime.gametest.SkyLampGameTests.use;

/** The sky buildings' ivy, plants, boulders, worn edges and copper pendants (textures/models, 2026-12-23). */
final class SkyDecorGameTests {
    private SkyDecorGameTests() {}

    /** Ivy hangs by its wall or by the ivy above, its lowest block is the tip, and it neither grows nor can be climbed. */
    static void ivy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 184, 0));
        for (LabyrinthIvyBlock ivy : List.of(McSlimeBlocks.LABYRINTH_IVY.get(), McSlimeBlocks.LABYRINTH_CRIMSON_IVY.get(), McSlimeBlocks.LABYRINTH_BLUE_IVY.get())) {
            if (ivy.defaultBlockState().isRandomlyTicking() || ivy.defaultBlockState().is(BlockTags.CLIMBABLE)) { helper.fail(ivy + " grows or can be climbed"); return; }
            for (Direction look : Direction.Plane.HORIZONTAL) {
                arena(level, c);
                fill(level, c.relative(look), c.relative(look).above(4), Blocks.STONE);
                for (int y = 4; y >= 1; y--) use(helper, ivy, c.relative(look).above(y), look.getOpposite(), look.toYRot());
                for (int y = 1; y <= 4; y++) {
                    BlockState s = level.getBlockState(c.above(y));
                    if (!s.is(ivy) || !s.getValue(VineBlock.getPropertyForFace(look)) || s.getValue(LabyrinthIvyBlock.TIP) != (y == 1)) { helper.fail("looking " + look + " the ivy " + y + " up is " + s); return; }
                }
                // the lowest goes: the next is the tip. A wall block goes: what hung by it alone still hangs by the ivy above
                level.setBlock(c.above(1), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(c.relative(look).above(3), Blocks.AIR.defaultBlockState(), 3);
                if (!level.getBlockState(c.above(2)).getValue(LabyrinthIvyBlock.TIP) || !level.getBlockState(c.above(3)).is(ivy)) { helper.fail("looking " + look + " a strand of ivy came apart"); return; }
                // nothing above it any more: it falls, but not what still has its wall
                level.setBlock(c.above(4), Blocks.AIR.defaultBlockState(), 3);
                if (!level.getBlockState(c.above(3)).isAir() || !level.getBlockState(c.above(2)).is(ivy)) { helper.fail("looking " + look + " ivy without a wall should fall, and only that"); return; }
                // a slab or stairs hold it as well as a full block
                level.setBlock(c.relative(look).above(2), Blocks.STONE_SLAB.defaultBlockState(), 3);
                if (!level.getBlockState(c.above(2)).is(ivy)) { helper.fail("ivy fell off a slab"); return; }
            }
        }
        arena(level, c);
        helper.succeed();
    }

    /** Plants and pebbles stand on what is solid, stop nobody and go with their ground. */
    static void plants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 196, 0));
        for (LabyrinthPlantBlock plant : List.of(McSlimeBlocks.LABYRINTH_BROAD_GRASS.get(), McSlimeBlocks.LABYRINTH_CRIMSON_BROAD_GRASS.get(), McSlimeBlocks.LABYRINTH_ROSETTE_FLOWER.get(),
                McSlimeBlocks.LABYRINTH_BUD_GRASS.get(), McSlimeBlocks.LABYRINTH_PLUME_GRASS.get(), McSlimeBlocks.LABYRINTH_BELL_FLOWER.get(), McSlimeBlocks.LABYRINTH_VIOLET_GRASS.get(),
                McSlimeBlocks.LABYRINTH_AMBER_POPPY.get(), McSlimeBlocks.LABYRINTH_VIOLET_PEBBLES.get())) {
            arena(level, c);
            use(helper, plant, c.below(), Direction.UP, 0);
            BlockState s = level.getBlockState(c);
            if (!s.is(plant) || !s.getCollisionShape(level, c).isEmpty() || s.getShape(level, c).isEmpty()) { helper.fail(plant + " on stone is " + s); return; }
            level.setBlock(c.below(), Blocks.AIR.defaultBlockState(), 3);
            if (!level.getBlockState(c).isAir()) { helper.fail(plant + " stays in the air"); return; }
        }
        arena(level, c);
        helper.succeed();
    }

    /** A boulder goes down whole, away from the player, or not at all, goes whole, and stays one stone when it is turned or mirrored. */
    static void boulders(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 208, 0));
        for (LabyrinthBoulderBlock block : List.of(McSlimeBlocks.LABYRINTH_VIOLET_BOULDER.get(), McSlimeBlocks.LABYRINTH_VIOLET_BOULDER_TALL.get(), McSlimeBlocks.LABYRINTH_VIOLET_BOULDER_WIDE.get(),
                McSlimeBlocks.LABYRINTH_VIOLET_BOULDER_GROUP.get())) {
            for (Direction look : Direction.Plane.HORIZONTAL) {
                arena(level, c);
                use(helper, block, c.below(), Direction.UP, look.toYRot());
                Map<BlockPos, BlockState> is = found(level, c, block);
                BlockState s = is.get(c);
                if (s == null || !is.equals(block.cells(block.firstOf(s, c), look))) { helper.fail(block + " looking " + look + " is " + is); return; }
                double volume = 0;
                for (Map.Entry<BlockPos, BlockState> e : is.entrySet()) {
                    BlockPos d = e.getKey().subtract(c);
                    if (d.getY() < 0 || d.getX() * look.getStepX() + d.getZ() * look.getStepZ() < 0) { helper.fail(block + " looking " + look + " comes towards the player: " + d); return; }
                    if (e.getValue().getCollisionShape(level, e.getKey()).isEmpty()) { helper.fail(e.getValue() + " is not solid"); return; }
                    volume += e.getValue().getCollisionShape(level, e.getKey()).toAabbs().stream().mapToDouble(b -> b.getXsize() * b.getYsize() * b.getZsize()).sum();
                }
                if (volume < 0.2 * is.size() || volume > 0.95 * is.size()) { helper.fail(block + " fills " + volume + " of its " + is.size() + " cells"); return; }
                for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                    Map<BlockPos, BlockState> to = new HashMap<>();
                    is.forEach((p, state) -> {
                        BlockPos d = p.subtract(c);
                        to.put(new BlockPos(m == Mirror.FRONT_BACK ? -d.getX() : d.getX(), d.getY(), m == Mirror.LEFT_RIGHT ? -d.getZ() : d.getZ()).rotate(r), state.mirror(m).rotate(r));
                    });
                    var one = to.entrySet().iterator().next();
                    Map<BlockPos, BlockState> whole = block.cells(block.firstOf(one.getValue(), one.getKey()), one.getValue().getValue(LabyrinthBoulderBlock.FACING));
                    // the wide one has corners that no stone reaches: mirrored they lie on the other side, so only the cells that both have must agree
                    if (!whole.entrySet().stream().allMatch(e -> !to.containsKey(e.getKey()) || to.get(e.getKey()) == e.getValue()) || m == Mirror.NONE && !to.equals(whole)) {
                        helper.fail(block + " looking " + look + " falls apart when it is " + m + " and " + r);
                        return;
                    }
                }
                BlockPos hit = List.copyOf(is.keySet()).get(look.get2DDataValue() * 7 % is.size());
                block.playerWillDestroy(level, hit, level.getBlockState(hit), helper.makeMockPlayer(GameType.CREATIVE));
                level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
                if (!found(level, c, block).isEmpty()) { helper.fail(block + " should go whole when it is broken"); return; }
                // one of its cells is taken: nothing goes down
                BlockPos taken = List.copyOf(is.keySet()).get(is.size() - 1);
                level.setBlock(taken, Blocks.STONE.defaultBlockState(), 3);
                if (use(helper, block, c.below(), Direction.UP, look.toYRot()) || !found(level, c, block).isEmpty()) { helper.fail(block + " went down where a block was in its way"); return; }
            }
        }
        arena(level, c);
        helper.succeed();
    }

    /** Light edges go to the clicked half, pendants face the player and turn with a building, the copper chain ends in its cap. */
    static void edgesAndPendants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 220, 0));
        Block edge = McSlimeBlocks.LABYRINTH_SKY_EDGE.get();
        for (Direction face : List.of(Direction.UP, Direction.DOWN)) {
            arena(level, c);
            level.setBlock(c.above(4), Blocks.STONE.defaultBlockState(), 3);
            BlockPos on = face == Direction.UP ? c.below() : c.above(4);
            use(helper, edge, on, face, 0);
            BlockState s = level.getBlockState(on.relative(face));
            if (!s.is(edge) || s.getValue(LabyrinthSkyEdgeBlock.HALF) != (face == Direction.UP ? Half.TOP : Half.BOTTOM)) { helper.fail("a worn edge clicked on " + face + " became " + s); return; }
        }
        for (LabyrinthPendantBlock pendant : List.of(McSlimeBlocks.LABYRINTH_COPPER_PENDANT_PLATE.get(), McSlimeBlocks.LABYRINTH_COPPER_PENDANT_KEYHOLE.get(), McSlimeBlocks.LABYRINTH_COPPER_PENDANT_RING.get(),
                McSlimeBlocks.LABYRINTH_COPPER_PENDANT_FLOWER.get(), McSlimeBlocks.LABYRINTH_COPPER_PENDANT_LOOP.get())) {
            for (int k = 0; k < 16; k++) {
                float yaw = 22.5F * k;
                arena(level, c);
                use(helper, pendant, c.below(), Direction.UP, yaw);
                BlockState s = level.getBlockState(c);
                Vec3 look = flat(k);
                if (!s.is(pendant) || Math.abs(flat(s.getValue(LabyrinthPendantBlock.ROTATION)).dot(look)) < 0.999) { helper.fail("looking " + yaw + " a pendant became " + s); return; }
                for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                    if (Math.abs(flat(s.mirror(m).rotate(r).getValue(LabyrinthPendantBlock.ROTATION)).dot(turned(look, m, r))) < 0.999) { helper.fail(s + " is askew when it is " + m + " and " + r); return; }
                }
            }
        }
        arena(level, c);
        LabyrinthLampChainBlock chain = McSlimeBlocks.LABYRINTH_COPPER_CHAIN.get();
        level.setBlock(c.above(6), Blocks.STONE.defaultBlockState(), 3);
        for (int y = 5; y >= 2; y--) use(helper, chain, c.above(y + 1), Direction.DOWN, 0);
        for (int y = 5; y >= 2; y--) {
            LabyrinthLampChainBlock.Piece want = y == 5 ? LabyrinthLampChainBlock.Piece.CAP : y % 2 == 0 ? LabyrinthLampChainBlock.Piece.ROD : LabyrinthLampChainBlock.Piece.JOINT;
            BlockState s = level.getBlockState(c.above(y));
            if (!s.is(chain) || s.getValue(LabyrinthLampChainBlock.PIECE) != want) { helper.fail("link " + (5 - y) + " of a copper chain is " + s); return; }
        }
        arena(level, c);
        helper.succeed();
    }

    /** Which way a flat thing turned 22.5 degrees {@code k} times from facing south looks. */
    private static Vec3 flat(int k) {
        double a = Math.toRadians(22.5 * k);
        return new Vec3(-Math.sin(a), 0, Math.cos(a));
    }
}
