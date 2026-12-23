package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthWideArchCornerBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The quarter of a round arch goes down whole in the corner that was clicked, is solid along the arch, turns with a building and breaks whole. */
final class WideArchGameTests {
    private WideArchGameTests() {}

    static void corner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 190, 0)), at = c.above(3);
        LabyrinthWideArchCornerBlock arch = McSlimeBlocks.LABYRINTH_PALE_WIDE_ARCH_CORNER.get();
        int n = 0;
        for (Direction look : Direction.Plane.HORIZONTAL) for (boolean right : new boolean[]{false, true}) {
            Direction wall = right ? look.getClockWise() : look.getCounterClockWise(), in = wall.getOpposite();
            SkyLampGameTests.arena(level, c);
            level.setBlock(at.relative(wall), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(at.below(), Blocks.STONE.defaultBlockState(), 3);
            SkyLampGameTests.use(helper, arch, at.relative(wall), in, look.toYRot());
            if (!SkyLampGameTests.found(level, c, arch).isEmpty()) { helper.fail("it should not go down where the cell under the corner is taken"); return; }
            level.setBlock(at.below(), Blocks.AIR.defaultBlockState(), 3);
            SkyLampGameTests.use(helper, arch, at.relative(wall), in, look.toYRot());
            Map<BlockPos, BlockState> is = SkyLampGameTests.found(level, c, arch);
            if (!is.equals(arch.cells(at, in))) { helper.fail("looking " + look + " with the wall " + wall + " it became " + is); return; }

            Vec3 inwards = new Vec3(in.getStepX(), 0, in.getStepZ());
            Vec3 middle = Vec3.atBottomCenterOf(at).add(inwards.scale(2.5)).add(0, -2, 0);     // 3 blocks from the wall's side and from the top
            for (int a : new int[]{25, 45, 65}) for (double far : new double[]{2.8, 3.14}) {
                Vec3 p = middle.subtract(inwards.scale(far * Math.sin(Math.toRadians(a)))).add(0, far * Math.cos(Math.toRadians(a)), 0);
                BlockPos cell = BlockPos.containing(p);
                boolean solid = is.containsKey(cell) && is.get(cell).getCollisionShape(level, cell).toAabbs().stream().anyMatch(b -> b.contains(p.subtract(Vec3.atLowerCornerOf(cell))));
                if (solid != far > 3) { helper.fail(in + ": " + (solid ? "" : "not ") + "solid " + far + " blocks from the arch's middle, " + a + " degrees from its top"); return; }
            }
            for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                Map<BlockPos, BlockState> to = new HashMap<>();
                is.forEach((p, s) -> {
                    BlockPos d = p.subtract(at);
                    to.put(new BlockPos(m == Mirror.FRONT_BACK ? -d.getX() : d.getX(), d.getY(), m == Mirror.LEFT_RIGHT ? -d.getZ() : d.getZ()).rotate(r), s.mirror(m).rotate(r));
                });
                Direction now = to.get(BlockPos.ZERO).getValue(LabyrinthWideArchCornerBlock.FACING);
                if (!to.equals(arch.cells(BlockPos.ZERO, now)) || new Vec3(now.getStepX(), 0, now.getStepZ()).dot(SkyLampGameTests.turned(inwards, m, r)) < 0.999) {
                    helper.fail(in + " falls apart when it is " + m + " and " + r + ": " + to);
                    return;
                }
            }
            BlockPos hit = List.copyOf(is.keySet()).get(n++ % is.size());
            arch.playerWillDestroy(level, hit, level.getBlockState(hit), helper.makeMockPlayer(GameType.CREATIVE));
            level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
            if (!SkyLampGameTests.found(level, c, arch).isEmpty()) { helper.fail("it should go whole when it is broken"); return; }
        }
        SkyLampGameTests.arena(level, c);
        helper.succeed();
    }
}
