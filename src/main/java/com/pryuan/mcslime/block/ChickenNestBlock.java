package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * 雞窩：SR2 野雞群旁邊的乾草窩（nestChicken01 與 branches／candied／rocks／seaweed／shells 幾種），2 × 2 格的淺碗。
 * 世界生成的雞群一定帶一個窩（{@code ChickenNestFeature}、迷宮的雞群點）；挖起來掉自己（保留 {@link #STYLE}），
 * 可以放回去當牧場裝飾。
 *
 * <p>{@link #PART} 是這格在 2 × 2 裡的位置（0 西北、1 東北、2 西南、3 東南），整個窩的模型在西北格（元素伸到 32 px，
 * 同 {@link LabyrinthBounceBloomBlock}），另外三格只有形狀。任何一格不見了，其他格跟著消失（只有被挖的那格掉落）。
 */
public class ChickenNestBlock extends Block {
    public enum Style implements StringRepresentable {
        GRASS, BRANCH, CANDIED, ROCK, SEAWEED, SHELL;

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
    public static final EnumProperty<Style> STYLE = EnumProperty.create("style", Style.class);
    /** 外框到碗緣（6 px）；碰撞只到 4 px，雞和玩家可以站進碗裡。 */
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 6.0, 16.0);
    private static final VoxelShape COLLISION = Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0);

    public ChickenNestBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(STYLE, Style.GRASS));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, STYLE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /** 手放：點的那格是西北格，另外三格要能放（可取代、下面是實心）。 */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos p = ctx.getClickedPos();
        for (int i = 0; i < 4; i++) {
            BlockPos q = p.offset(i % 2, 0, i / 2);
            if ((i > 0 && !level.getBlockState(q).canBeReplaced(ctx)) || !canSurvive(defaultBlockState(), level, q)) return null;
        }
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        for (int i = 1; i < 4; i++) level.setBlock(pos.offset(i % 2, 0, i / 2), state.setValue(PART, i), Block.UPDATE_ALL);
    }

    /**
     * 掉落只看西北格（loot table 的 part=0 條件）：挖任何一格，其他三格經由 {@link #updateShape} 變空氣，西北格那時掉一個窩，
     * 總共剛好一個。創造模式挖的話先把四格安靜地拆掉（不掉落），同原版床、門的做法。
     */
    @Override
    protected java.util.List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        return state.getValue(PART) == 0 ? super.getDrops(state, params) : java.util.List.of();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops()) {
            BlockPos nw = pos.offset(-(state.getValue(PART) % 2), 0, -(state.getValue(PART) / 2));
            for (int i = 0; i < 4; i++) {
                BlockPos q = nw.offset(i % 2, 0, i / 2);
                if (!q.equals(pos) && level.getBlockState(q).is(this))
                    level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** 這格往 {@code dir} 的鄰格應該是同一個窩的哪一格（-1：那一邊在窩外面）。 */
    private static int partnerPart(int part, Direction dir) {
        int x = part % 2, z = part / 2;
        return switch (dir) {
            case EAST -> x == 0 ? part + 1 : -1;
            case WEST -> x == 1 ? part - 1 : -1;
            case SOUTH -> z == 0 ? part + 2 : -1;
            case NORTH -> z == 1 ? part - 2 : -1;
            default -> -1;
        };
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (dir == Direction.DOWN && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        int want = partnerPart(state.getValue(PART), dir);
        if (want >= 0 && !(neighbourState.is(this) && neighbourState.getValue(PART) == want))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbourState, random);
    }

    /** 世界生成：以 {@code nw} 為西北格放一整個窩（只放方塊、不更新鄰格）。 */
    public void placeNest(LevelAccessor level, BlockPos nw, Style style) {
        for (int i = 0; i < 4; i++)
            level.setBlock(nw.offset(i % 2, 0, i / 2), defaultBlockState().setValue(PART, i).setValue(STYLE, style), Block.UPDATE_CLIENTS);
    }

    /** 以 {@code nw} 為西北格放得下一個窩嗎：四格是空氣、可取代的植物或地毯（苔蘚地毯），下面是實心地面且同一個高度。 */
    public static boolean fits(LevelReader level, BlockPos nw) {
        for (int i = 0; i < 4; i++) {
            BlockPos q = nw.offset(i % 2, 0, i / 2);
            BlockState here = level.getBlockState(q);
            if (!(here.isAir() || here.canBeReplaced() || here.getBlock() instanceof net.minecraft.world.level.block.CarpetBlock)
                    || !level.getFluidState(q).isEmpty()) return false;
            if (!level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP)) return false;
            if (!level.getBlockState(q.above()).isAir() && !level.getBlockState(q.above()).canBeReplaced()) return false;
        }
        return true;
    }
}
