package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The SR2-shaped fruit trees (FruitTreeSaplingBlock.TreeShape, sizes measured from SR2's tree meshes): a trunk you can
 * see under a crown that is wider than the old 3 x 3 blob, never taller than a garden clears (6 above the sapling,
 * GardenDomeBlock clears 7 above the soil), no leaf floating loose.
 */
class FruitTreeShapeTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everySpeciesHasTrunkCrownAndFits() {
        for (FruitTreeSaplingBlock.TreeShape shape : FruitTreeSaplingBlock.TreeShape.values()) {
            if (shape == FruitTreeSaplingBlock.TreeShape.KOOKADOBA) continue;
            for (long seed = 0; seed < 20; seed++) {
                var plan = FruitTreeSaplingBlock.planTree(shape, BlockPos.ZERO, RandomSource.create(seed));
                int minX = 99, maxX = -99, minZ = 99, maxZ = -99, top = 0, under = 99;
                for (BlockPos p : plan.leaves()) {
                    minX = Math.min(minX, p.getX()); maxX = Math.max(maxX, p.getX());
                    minZ = Math.min(minZ, p.getZ()); maxZ = Math.max(maxZ, p.getZ());
                    top = Math.max(top, p.getY()); under = Math.min(under, p.getY());
                }
                if (seed == 0) System.out.println(render(shape, plan));
                String tag = shape + " seed " + seed;
                assertTrue(plan.leaves().size() >= 30, tag + ": crown too small, " + plan.leaves().size());
                assertTrue(top <= 6, tag + ": taller than a garden clears, top " + top);
                assertTrue(maxX - minX + 1 >= 4 && maxZ - minZ + 1 >= 4, tag + ": crown narrower than SR2's (4+ wide)");
                assertTrue(minX >= -3 && maxX <= 3 && minZ >= -3 && maxZ <= 3, tag + ": crown wider than a 7 x 7 bed");
                assertTrue(under >= 2, tag + ": crown reaches the ground, underside " + under);
                // the trunk shows: nothing but wood in the column right over the sapling below the crown
                for (int y = 0; y < 2; y++) assertTrue(!plan.leaves().contains(new BlockPos(0, y, 0)), tag + ": leaves on the trunk");
            }
        }
    }

    /**
     * User 2026-12-18 「所有果樹的樹根沒有連著」: every lying log on the trunk's ground level is a root beside the trunk's foot
     * (so it gets the root model, which starts inside the trunk), and every species but Kookadoba has at least one.
     */
    /** Every upright log stands on wood (or the ground) and has wood or leaves on top: no trunk ends bare under the crown. */
    @Test
    void trunkReachesTheCrown() {
        for (FruitTreeSaplingBlock.TreeShape shape : FruitTreeSaplingBlock.TreeShape.values()) {
            if (shape.wood.isEmpty()) continue;
            for (int i = 0; i < 20; i++) {
                BlockPos origin = new BlockPos(i * 37 - 300, 64, i * 53 - 500);
                var plan = FruitTreeSaplingBlock.planTree(shape, origin, RandomSource.create(i));
                for (var e : plan.wood().entrySet()) {
                    BlockPos w = e.getKey();
                    if (e.getValue() != net.minecraft.core.Direction.Axis.Y || plan.roots().containsKey(w)) continue;
                    BlockPos up = w.above(), down = w.below();
                    assertTrue(plan.wood().containsKey(up) || plan.leaves().contains(up),
                            shape + ": the log at " + w.subtract(origin) + " ends bare (nothing on top)");
                    assertTrue(w.getY() == origin.getY() || plan.wood().containsKey(down) || plan.leaves().contains(down),
                            shape + ": the log at " + w.subtract(origin) + " floats (nothing under it)");
                }
            }
        }
    }

    @Test
    void everyRootTouchesTheTrunk() {
        int turned = 0, trees = 0;
        for (FruitTreeSaplingBlock.TreeShape shape : FruitTreeSaplingBlock.TreeShape.values()) {
            if (shape == FruitTreeSaplingBlock.TreeShape.KOOKADOBA) continue;
            for (int i = 0; i < 20; i++) {
                BlockPos origin = new BlockPos(i * 37, 64, i * -53);
                var plan = FruitTreeSaplingBlock.planTree(shape, origin, RandomSource.create(i));
                String tag = shape + " at " + origin;
                // no lying log on the ground but the planned roots (the old cross is gone)
                for (var e : plan.wood().entrySet())
                    if (e.getKey().getY() == origin.getY() && e.getValue() != net.minecraft.core.Direction.Axis.Y)
                        assertTrue(plan.roots().containsKey(e.getKey()), tag + ": lying log at " + e.getKey() + " is not a root");
                assertTrue(plan.roots().size() >= 2 && plan.roots().size() <= 4, tag + ": " + plan.roots().size() + " roots");
                for (var e : plan.roots().entrySet()) {
                    BlockPos trunk = e.getKey().relative(e.getValue().heading().side().getOpposite());
                    assertTrue(trunk.equals(origin) && plan.wood().get(trunk) == net.minecraft.core.Direction.Axis.Y,
                            tag + ": root at " + e.getKey() + " is not beside the trunk's foot");
                    if (e.getValue().heading().ordinal() % 4 != 2) turned++;   // not straight out
                }
                // no two roots within 67.5 degrees (their flat parts would overlap in one plane and flicker)
                var list = new java.util.ArrayList<>(plan.roots().values());
                for (int a = 0; a < list.size(); a++) for (int b = a + 1; b < list.size(); b++) {
                    int d = Math.floorMod(list.get(a).heading().compass() - list.get(b).heading().compass(), 16);
                    assertTrue(Math.min(d, 16 - d) >= FruitTreeSaplingBlock.MIN_ROOT_GAP, tag + ": two roots too close together");
                }
                // the same tree every time it is planned there
                assertTrue(plan.roots().equals(FruitTreeSaplingBlock.planRoots(shape, origin)), tag + ": roots differ between plans");
                trees++;
            }
        }
        assertTrue(turned > trees, "roots should mostly point off the four straight sides, " + turned + " turned in " + trees + " trees");
    }

    private static String render(FruitTreeSaplingBlock.TreeShape shape, FruitTreeSaplingBlock.Plan plan) {
        StringBuilder sb = new StringBuilder("== " + shape + "\n");
        for (int y = 6; y >= 0; y--) {
            sb.append("y").append(y).append(' ');
            for (int z = -3; z <= 3; z++) {
                for (int x = -3; x <= 3; x++) {
                    BlockPos p = new BlockPos(x, y, z);
                    sb.append(plan.wood().containsKey(p) ? '#' : plan.leaves().contains(p) ? 'o' : '.');
                }
                sb.append(' ');
            }
            sb.append('\n');
        }
        return sb.toString();
    }
}
