package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * SR2 fruit tree sapling. It grows into the species' SR2 tree (shapes measured from SR2's own tree meshes,
 * sr2_resource/Assets/Actor/Resource/Mesh/tree*01_LOD0.glb, 1 m = 1 block): a trunk with a root flare that forks
 * into branches, inside a big rounded crown held clear of the ground. Kookadoba stays a low rosette bush.
 */
public class FruitTreeSaplingBlock extends Block implements BonemealableBlock {
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 12.0, 14.0);

    /**
     * One wood block of a tree: offset from the sapling and its log axis ('y' upright, 'x'/'z' lying: roots and
     * branches).
     */
    public record Wood(int dx, int dy, int dz, char axis) {}

    /**
     * A crown lobe: an ellipsoid centred at (cx, cy, cz) + 0.5 from the sapling's block corner (so 0, 4, 0 is the
     * middle of the block four above the sapling; an SR2 crown from b to t metres up has cy = (b + t) / 2 - 0.5), radii rx, ry, rz; {@code power} 2 is round, higher is boxier (the
     * Cuberry's square crown); no leaves below {@code floor} (a dome's flat underside).
     */
    public record Lobe(double cx, double cy, double cz, double rx, double ry, double rz, double power, int floor) {}

    private static Wood y(int dx, int dy, int dz) { return new Wood(dx, dy, dz, 'y'); }
    private static Wood x(int dx, int dy, int dz) { return new Wood(dx, dy, dz, 'x'); }
    private static Wood z(int dx, int dy, int dz) { return new Wood(dx, dy, dz, 'z'); }

    /**
     * Per-species trees. SR2 sizes (grown tree, metres: height / trunk / crown underside..top / crown width x by z):
     * Pogo 5.5 / 3.0 / 2.2..5.5 / 4.0 x 4.4, Mango 5.5 / 3.3 / 2.8..5.5 / 4.7 x 6.2, Cuberry 5.6 / 3.7 / 2.1..5.6 /
     * 4.2 x 4.5, Pear 5.8 / 3.0 / 2.4..5.8 / 4.5 x 4.7, Lemon 5.9 / 3.1 / 2.5..5.9 / 4.5 x 4.7, Cherry 5.9 / 3.1 /
     * 2.4..5.9 / 4.7 x 4.5, Pomegranite 7.2 / 4.7 / 3.2..7.2 / 5.5 x 5.7 (scaled by 0.83 to top out at 6 here: a garden
     * clears 7 above its soil). Radii are SR2's half-widths + 0.3 so the edge cells fill out.
     */
    public enum TreeShape {
        // a fat, bulging trunk with two roots; a round ball of a crown with two branches in it
        POGOFRUIT(List.of(y(0, 0, 0), y(0, 1, 0), y(0, 2, 0), y(0, 3, 0), x(1, 0, 0), z(0, 0, -1), x(-1, 3, 0), x(1, 3, 0)),
                List.of(new Lobe(0, 3.35, 0, 2.3, 1.95, 2.5, 2, 2))),
        // a slender trunk straight up into a wide, flat umbrella crown off to one side, where a limb leans out north and
        // branches fan from it (the trunk once stepped north a block under the crown and its top stood bare: 2026-12-18)
        MINT_MANGO(List.of(y(0, 0, 0), y(0, 1, 0), y(0, 2, 0), y(0, 3, 0), z(0, 3, -1), x(1, 0, 0), x(-1, 4, -1), x(1, 4, -1), z(0, 4, -2)),
                List.of(new Lobe(0, 3.65, -0.5, 2.6, 1.65, 2.8, 2, 3))),
        // a branchy trunk forking into two upright limbs; a boxy crown
        CUBERRY(List.of(y(0, 0, 0), y(0, 1, 0), y(0, 2, 0), y(0, 3, 0), z(0, 0, 1), x(-1, 3, 0), x(1, 3, 0), y(-1, 4, 0), y(1, 4, 0)),
                List.of(new Lobe(0, 3.35, 0, 2.4, 2.05, 2.5, 3.5, 2))),
        // a short, thick trunk forking crosswise; a wide dome with a flat underside
        PHASE_LEMON(List.of(y(0, 0, 0), y(0, 1, 0), y(0, 2, 0), x(-1, 0, 0), x(1, 0, 0), y(0, 3, 0), x(-1, 3, 0), x(1, 3, 0), z(0, 3, 1), z(0, 3, -1)),
                List.of(new Lobe(0, 3.7, 0, 2.55, 2.0, 2.65, 2, 3))),
        // a tall straight trunk; a two-tier crown: a wide skirt and a dome on top
        POMEGRANITE(List.of(y(0, 0, 0), y(0, 1, 0), y(0, 2, 0), y(0, 3, 0), y(0, 4, 0), x(-1, 0, 0), x(1, 0, 0), x(-1, 3, 0), z(0, 3, 1)),
                List.of(new Lobe(0, 3.1, 0, 2.9, 1.0, 2.9, 2, 3), new Lobe(0, 4.5, 0, 2.1, 1.7, 2.1, 2, 4))),
        // a stumpy trunk with a four-way root flare; a round dome with a flat underside
        PRICKLE_PEAR(List.of(y(0, 0, 0), y(0, 1, 0), y(0, 2, 0), y(0, 3, 0), x(-1, 0, 0), x(1, 0, 0), z(0, 0, -1), z(0, 0, 1), x(1, 3, 0), z(0, 3, -1)),
                List.of(new Lobe(0, 3.6, 0, 2.55, 2.0, 2.65, 2, 2))),
        // a short trunk splitting into a Y of two limbs; a round crown
        POLARICHERRY(List.of(y(0, 0, 0), y(0, 1, 0), y(0, 2, 0), z(0, 0, 1), y(-1, 3, 0), y(1, 3, 0), y(-1, 4, 0), y(1, 4, 0)),
                List.of(new Lobe(0, 3.65, 0, 2.65, 2.05, 2.55, 2, 2))),
        // SR1 Ogden's Wilds Kookadoba: a rosette plant straight from the ground (no wood, no crown)
        KOOKADOBA(List.of(), List.of());

        public final List<Wood> wood;
        public final List<Lobe> crown;

        TreeShape(List<Wood> wood, List<Lobe> crown) {
            this.wood = wood;
            this.crown = crown;
        }
    }

    private final Supplier<? extends Block> logBlock;
    private final Supplier<FruitingLeavesBlock> leavesBlock;
    private final TreeShape shape;
    @Nullable
    private final Supplier<HangingFruitBlock> hangingFruit;

    public FruitTreeSaplingBlock(
            Supplier<? extends Block> logBlock,
            Supplier<FruitingLeavesBlock> leavesBlock,
            TreeShape shape,
            @Nullable Supplier<HangingFruitBlock> hangingFruit,
            Properties properties) {
        super(properties.noCollision().randomTicks().instabreak());
        this.logBlock = logBlock;
        this.leavesBlock = leavesBlock;
        this.shape = shape;
        this.hangingFruit = hangingFruit;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    public boolean isBush() {
        return this.shape == TreeShape.KOOKADOBA;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (below.getBlock() instanceof NutrientSoilBlock) {
            return isBush() || !hasAnotherFruitTreeInGarden(level, pos);
        }
        return below.is(BlockTags.DIRT) || below.is(Blocks.FARMLAND) || below.is(Blocks.SAND) || below.is(Blocks.RED_SAND);
    }

    /**
     * Each connected Nutrient Soil garden plot can hold at most ONE fruit tree (sapling or grown trunk).
     * Bushes (like Kookadoba) are exempt from the single-tree limit.
     */
    public static boolean hasAnotherFruitTreeInGarden(LevelReader level, BlockPos ignorePos) {
        BlockPos startSoil = ignorePos.below();
        if (!(level.getBlockState(startSoil).getBlock() instanceof NutrientSoilBlock)) {
            return false;
        }
        Set<BlockPos> visited = new HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        visited.add(startSoil);
        queue.add(startSoil);
        int limit = 100;
        while (!queue.isEmpty() && visited.size() <= limit) {
            BlockPos soil = queue.poll();
            BlockPos above = soil.above();
            if (!above.equals(ignorePos)) {
                Block aboveBlock = level.getBlockState(above).getBlock();
                if ((aboveBlock instanceof FruitTreeSaplingBlock sap && !sap.isBush())
                        || (aboveBlock instanceof FruitTreeLogBlock && aboveBlock != com.pryuan.mcslime.registry.McSlimeBlocks.KOOKADOBA_LOG.get())) {
                    return true;
                }
            }
            BlockPos[] neighbors = {soil.north(), soil.south(), soil.east(), soil.west()};
            for (BlockPos n : neighbors) {
                if (!visited.contains(n) && level.getBlockState(n).getBlock() instanceof NutrientSoilBlock) {
                    visited.add(n);
                    queue.add(n);
                }
            }
        }
        return false;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) == 0) {
            growTree(level, pos, random, wild(level, pos));
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return random.nextFloat() < 0.7F;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        growTree(level, pos, random, wild(level, pos));
    }

    /** A garden's tree stands on Nutrient Soil: its crown stays when the trunk is cut, as before. Any other loses it ({@link LeafFall}). */
    private static boolean wild(LevelReader level, BlockPos pos) {
        return !(level.getBlockState(pos.below()).getBlock() instanceof NutrientSoilBlock);
    }

    /** A tree set up by a building, the Labyrinth or a showcase: its leaves stay for good. */
    public void growTree(WorldGenLevel level, BlockPos origin, RandomSource random) {
        growTree(level, origin, random, false);
    }

    /** {@code falls}: the leaves go once the trunk is cut ({@link LeafFall}). */
    public void growTree(WorldGenLevel level, BlockPos origin, RandomSource random, boolean falls) {
        FruitingLeavesBlock leaves = leavesBlock.get();
        if (this.shape == TreeShape.KOOKADOBA) {
            // Pineapple-like tropical rosette plant growing straight from the ground
            int initialAge = 2 + random.nextInt(2);
            level.setBlock(origin, leaves.defaultBlockState().setValue(FruitingLeavesBlock.AGE, initialAge), 3);
            return;
        }
        Plan plan = planTree(shape, origin, random);
        Block log = logBlock.get();
        // the ground a root is laid on where the ground dips: the trunk's own ground (a Labyrinth zone's soil there, never
        // overworld dirt); none when that is not a plain full block (a garden's Nutrient Soil, anything with a block entity)
        BlockState trunkGround = level.getBlockState(origin.below());
        BlockState ground = trunkGround.isFaceSturdy(level, origin.below(), net.minecraft.core.Direction.UP)
                && !(trunkGround.getBlock() instanceof NutrientSoilBlock) && !trunkGround.hasBlockEntity() ? trunkGround : null;
        for (var e : plan.wood().entrySet()) {
            BlockPos p = e.getKey();
            if (!p.equals(origin) && !(level.isEmptyBlock(p) || level.getBlockState(p).canBeReplaced())) continue;
            BlockState st = log.defaultBlockState();
            if (st.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS))
                st = st.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, e.getValue());
            RootSpec root = plan.roots().get(p);
            if (root != null && st.hasProperty(FruitTreeLogBlock.ROOT)) {
                st = st.setValue(FruitTreeLogBlock.ROOT, root.heading()).setValue(FruitTreeLogBlock.LONG, root.longRoot());
                // a root lies on the ground: where the ground under it (its own cell, and where its tip runs in) dips
                // away, it is filled with the tree's own ground
                for (BlockPos under : java.util.List.of(p.below(), root.tipCell(origin).below())) {
                    if (under.equals(origin.below())) continue;
                    BlockState was = level.getBlockState(under);
                    // only air or a plant / snow layer gives way: never water, lava, a block entity or anything built
                    if (ground != null && (was.isAir() || was.canBeReplaced() && was.getFluidState().isEmpty() && !was.hasBlockEntity()))
                        level.setBlock(under, ground, 3);
                }
            }
            level.setBlock(p, st, 3);
        }
        // fruiting leaves: only the crown's underside and its outer sides carry blossoms and fruit (the underside most),
        // the same rule the leaves grow by (FruitingLeavesBlock.canCarryFruit)
        for (BlockPos p : plan.leaves()) {
            if (!(level.isEmptyBlock(p) || level.getBlockState(p).canBeReplaced())) continue;
            boolean exposedBelow = !plan.leaves().contains(p.below());
            int initialAge;
            if (carriesFruit(plan, p) && (exposedBelow || random.nextFloat() < 0.4F)) {
                int roll = random.nextInt(4);
                initialAge = (roll == 0) ? 1 : (roll == 1 ? 2 : 3);
            } else {
                initialAge = 0;
            }
            level.setBlock(p, leaves.defaultBlockState().setValue(FruitingLeavesBlock.AGE, initialAge).setValue(LeafFall.FALLS, falls), 3);
        }
    }

    /** True where a planned leaf has no wood or leaf of its own tree below it or on one of its four sides. */
    public static boolean carriesFruit(Plan plan, BlockPos p) {
        if (free(plan, p.below())) return true;
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (free(plan, p.relative(side))) return true;
        }
        return false;
    }

    private static boolean free(Plan plan, BlockPos p) {
        return !plan.leaves().contains(p) && !plan.wood().containsKey(p);
    }

    /** One root: its heading and length (FruitTreeLogBlock.ROOT / LONG). */
    public record RootSpec(FruitTreeLogBlock.Root heading, boolean longRoot) {
        /** The cell the root's tip runs into the ground at, beside the trunk at {@code origin}. */
        public BlockPos tipCell(BlockPos origin) {
            double[] a = heading.along();
            double reach = longRoot ? 1.85 : 1.3;
            return BlockPos.containing(origin.getX() + 0.5 + a[0] * reach, origin.getY(), origin.getZ() + 0.5 + a[1] * reach);
        }
    }

    /**
     * Each species' roots (user 2026-12-18: 「根加長加粗」「也可以不用這麼十字」): 2 to 4, on different sides of the trunk,
     * each turned its own way and long or short, all fixed by where the tree stands (the same tree every time). Prickle
     * Pear and Pomegranite spread more and longer roots, Phase Lemon and Mint Mango fewer, slender ones.
     */
    /** The fewest 22.5 degree steps between two roots of one tree. */
    public static final int MIN_ROOT_GAP = 3;

    public static java.util.Map<BlockPos, RootSpec> planRoots(TreeShape shape, BlockPos origin) {
        java.util.Map<BlockPos, RootSpec> roots = new java.util.LinkedHashMap<>();
        if (shape == TreeShape.KOOKADOBA) return roots;
        RandomSource rng = RandomSource.create(origin.asLong() * 31L + shape.ordinal() * 0x9E3779B97F4A7C15L);
        int min = 2, max = 4, longOdds = 2;
        switch (shape) {
            case PRICKLE_PEAR, POMEGRANITE -> { min = 3; longOdds = 4; }
            case PHASE_LEMON, MINT_MANGO -> { max = 3; longOdds = 3; }
            default -> { }
        }
        int count = min + rng.nextInt(max - min + 1);
        java.util.List<Integer> sides = new java.util.ArrayList<>(java.util.List.of(0, 1, 2, 3));
        for (int i = 3; i > 0; i--) java.util.Collections.swap(sides, i, rng.nextInt(i + 1));
        // two roots point at least 67.5 degrees apart: their flat parts never overlap and their tilted feet are never
        // parallel, so no two faces share a plane (user 2026-12-18: 「不要讓方塊會有閃爍的問題」)
        java.util.List<Integer> taken = new java.util.ArrayList<>();
        for (int side : sides) {
            if (roots.size() >= count) break;
            int b0 = rng.nextInt(4);
            for (int j = 0; j < 4; j++) {
                FruitTreeLogBlock.Root h = FruitTreeLogBlock.Root.heading(side * 4 + (b0 + j) % 4);
                boolean clear = true;
                for (int c : taken) clear &= MIN_ROOT_GAP <= Math.min(Math.floorMod(h.compass() - c, 16), Math.floorMod(c - h.compass(), 16));
                if (!clear) continue;
                taken.add(h.compass());
                roots.put(origin.relative(h.side()), new RootSpec(h, rng.nextInt(longOdds) != 0));
                break;
            }
        }
        return roots;
    }

    /** Where a tree's wood (with each block's axis) and leaves go, before anything is placed. */
    public record Plan(java.util.Map<BlockPos, net.minecraft.core.Direction.Axis> wood, Set<BlockPos> leaves,
                       java.util.Map<BlockPos, RootSpec> roots) {}

    /**
     * Lays out one tree: the wood, then every lobe's ellipsoid of leaves (its edge roughened a little so no two
     * trees are the same), and keeps only leaves joined through other leaves to the wood (no stray floating leaf).
     */
    public static Plan planTree(TreeShape shape, BlockPos origin, RandomSource random) {
        java.util.Map<BlockPos, net.minecraft.core.Direction.Axis> wood = new java.util.LinkedHashMap<>();
        for (Wood w : shape.wood) {
            if (w.dy() == 0 && w.axis() != 'y') continue;   // the old cross of lying logs: roots are planned below instead
            wood.put(origin.offset(w.dx(), w.dy(), w.dz()), w.axis() == 'x' ? net.minecraft.core.Direction.Axis.X
                    : w.axis() == 'z' ? net.minecraft.core.Direction.Axis.Z : net.minecraft.core.Direction.Axis.Y);
        }
        java.util.Map<BlockPos, RootSpec> roots = planRoots(shape, origin);
        for (var e : roots.entrySet())
            wood.put(e.getKey(), e.getValue().heading().side().getAxis());
        Set<BlockPos> raw = new HashSet<>();
        for (Lobe l : shape.crown) {
            int r = (int) Math.ceil(Math.max(l.rx(), l.rz())) + 1;
            for (int dy = l.floor(); dy <= 6; dy++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                double ux = Math.abs(dx + 0.5 - (l.cx() + 0.5)) / l.rx(), uy = Math.abs(dy + 0.5 - (l.cy() + 0.5)) / l.ry(),
                        uz = Math.abs(dz + 0.5 - (l.cz() + 0.5)) / l.rz();
                double e = Math.pow(ux, l.power()) + Math.pow(uy, l.power()) + Math.pow(uz, l.power());
                if (e < 1 + 0.28 * (random.nextFloat() - 0.5)) {
                    BlockPos p = origin.offset(dx, dy, dz);
                    if (!wood.containsKey(p)) raw.add(p);
                }
            }
        }
        Set<BlockPos> kept = new HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        for (BlockPos w : wood.keySet()) for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            BlockPos n = w.relative(d);
            if (raw.contains(n) && kept.add(n)) queue.add(n);
        }
        while (!queue.isEmpty()) {
            BlockPos c = queue.poll();
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                BlockPos n = c.relative(d);
                if (raw.contains(n) && kept.add(n)) queue.add(n);
            }
        }
        return new Plan(wood, kept, roots);
    }
}
