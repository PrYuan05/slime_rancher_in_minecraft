package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.terrain.TreeShapes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 野外樹的樹苗：長成和野外一樣的樹（{@link TreeShapes}），葉子砍了樹會自己掉。樹幹的每一格都要有空位才長，不會蓋掉任何東西；
 * 樹葉只長在空的地方。
 */
public class OutdoorSaplingBlock extends VegetationBlock implements BonemealableBlock {
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 12, 14);
    private final TreeShapes.Kind kind;

    public OutdoorSaplingBlock(TreeShapes.Kind kind, Properties properties) {
        super(properties.noCollision().randomTicks().instabreak());
        this.kind = kind;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState below, BlockGetter level, BlockPos pos) {
        return below.is(BlockTags.DIRT) || below.is(BlockTags.SAND) || below.is(Blocks.FARMLAND) || below.is(Blocks.SNOW_BLOCK) || below.is(McSlimeBlocks.SS_GOLDEN_SAND.get());
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getMaxLocalRawBrightness(pos.above()) >= 9 && random.nextInt(14) == 0) grow(level, pos, random);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return random.nextFloat() < 0.25F;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        grow(level, pos, random);
    }

    /** 長成一棵樹；哪一種樹形都放不下就什麼都不做。 */
    public boolean grow(ServerLevel level, BlockPos foot, RandomSource random) {
        if (!free(level, foot.above())) return false;   // 頭頂被擋住就不長；斜樹幹（盆栽樹）本來會從旁邊繞過去
        int first = random.nextInt(kind.count()), facing = kind.turns() ? random.nextInt(4) : 0;
        for (int i = 0; i < kind.count(); i++) {
            List<int[]> cells = TreeShapes.grown(kind, (first + i) % kind.count(), facing);
            if (!fits(level, foot, cells)) continue;
            BlockState leaf = leaf(level.getBlockState(foot.below()), (first + i) % kind.count()).setValue(LeafFall.FALLS, true);
            for (int[] c : cells) {
                BlockPos p = foot.offset(c[0], c[1], c[2]);
                if (!p.equals(foot) && !free(level, p)) continue;
                level.setBlock(p, c[3] == TreeShapes.LEAF ? leaf : c[3] == TreeShapes.CORE ? McSlimeBlocks.SS_MANGROVE_WOOD.get().defaultBlockState()
                        : McSlimeBlocks.outdoorTree(TreeShapes.code(kind, facing, c[3])), Block.UPDATE_CLIENTS);
            }
            return true;
        }
        return false;
    }

    /** 樹腳那一層以下碰到地面沒關係，上面的樹幹全部要有空位。 */
    private static boolean fits(ServerLevel level, BlockPos foot, List<int[]> cells) {
        for (int[] c : cells) {
            BlockPos p = foot.offset(c[0], c[1], c[2]);
            if (level.isOutsideBuildHeight(p) || !level.isLoaded(p)) return false;
            if (c[1] > 0 && c[3] != TreeShapes.LEAF && !free(level, p)) return false;
        }
        return true;
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        BlockState st = level.getBlockState(p);
        return st.isAir() || st.canBeReplaced() && st.getFluidState().isEmpty() && !st.hasBlockEntity();
    }

    /** 和野外同一種葉子。星光海岸看腳下的草：藍色那邊長藍葉，其他地方長粉葉。 */
    private BlockState leaf(BlockState ground, int shape) {
        return (switch (kind) {
            case RF_BONSAI -> McSlimeBlocks.RF_BONSAI_LEAVES;
            case RF_CYPRESS -> McSlimeBlocks.RF_CYPRESS_LEAVES;
            case EV_AMBER -> McSlimeBlocks.EMBER_CYPRESS_LEAVES;
            case EV_CHARWOOD -> McSlimeBlocks.EMBER_RED_SHRUB;
            case CRIMSON_SPRUCE -> McSlimeBlocks.CRIMSON_SPRUCE_LEAVES;
            case REDWOOD -> shape < 2 ? McSlimeBlocks.PB_SPIRE_LEAVES : McSlimeBlocks.PB_FROST_SHRUB;
            case AURORA_PINE -> McSlimeBlocks.AURORA_PINE_LEAVES;
            default -> ground.is(McSlimeBlocks.STARLIGHT_BLUE_GRASS.get()) ? McSlimeBlocks.STARLIGHT_BLUE_LEAVES : McSlimeBlocks.STARLIGHT_PINK_LEAVES;
        }).get().defaultBlockState();
    }
}
