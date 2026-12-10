package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * 陽光樹液資源點（SR2 resourceNodeOreSunSap）：貼在樹幹側面的一圈琥珀團，充能時上面長出一顆蛋形的樹液。
 *
 * <p>SR2 的陽光樹液長在雪崖區紅樹、棕櫚樹，以及灰色迷宮溫室棕櫚樹的樹幹上，白天慢慢長出來
 * （{@link com.pryuan.mcslime.world.SunSapHandler}）。{@link #FACING} 是離開樹幹的方向；樹幹在背面，樹幹不見了節點就掉下來。
 * 採收、充能、掉落和其他資源點一樣（{@link ResourceNodeBlock}），只是只有一格、沒有副格。
 * 模型：docs/art_spec_v7/models/rebuild_sun_sap_node.py（朝上建好，blockstate 用 x=90 轉到四個方向）。
 */
public class SunSapNodeBlock extends ResourceNodeBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** 外框：樹液蛋 14 px 粗、離樹幹 16 px（照朝向轉）。 */
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            SHAPES.put(d, switch (d) {
                case NORTH -> Block.box(2, 1, 0, 14, 15, 16);
                case SOUTH -> Block.box(2, 1, 0, 14, 15, 16);
                case EAST -> Block.box(0, 1, 2, 16, 15, 14);
                default -> Block.box(0, 1, 2, 16, 15, 14);
            });
        }
    }

    public SunSapNodeBlock(Properties properties) {
        super(NodeKind.SAP, properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(RESOURCE, NodeResource.SUN_SAP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    /** 能不能貼在 pos 上、朝 facing：背後（樹幹那一面）要是完整的實心面。 */
    public static boolean canAttach(LevelReader level, BlockPos pos, Direction facing) {
        BlockPos back = pos.relative(facing.getOpposite());
        return level.getBlockState(back).isFaceSturdy(level, back, facing);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        for (Direction d : ctx.getNearestLookingDirections()) {
            if (!d.getAxis().isHorizontal()) continue;
            Direction facing = d.getOpposite();
            if (canAttach(ctx.getLevel(), ctx.getClickedPos(), facing)) {
                return defaultBlockState().setValue(FACING, facing).setValue(RESOURCE, NodeResource.SUN_SAP);
            }
        }
        return null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canAttach(level, pos, state.getValue(FACING));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (dir == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbourState, random);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rng) {
        if (!state.getValue(CHARGED)) return;
        Direction f = state.getValue(FACING);
        double out = 0.25 + rng.nextDouble() * 0.6;   // 離樹幹的距離
        double x = pos.getX() + 0.5 + f.getStepX() * (out - 0.5) + (f.getStepX() == 0 ? (rng.nextDouble() - 0.5) * 0.7 : 0);
        double z = pos.getZ() + 0.5 + f.getStepZ() * (out - 0.5) + (f.getStepZ() == 0 ? (rng.nextDouble() - 0.5) * 0.7 : 0);
        if (rng.nextInt(3) == 0) {   // 琥珀的閃光
            level.addParticle(ParticleTypes.WAX_ON, x, pos.getY() + 0.2 + rng.nextDouble() * 0.7, z, 0, 0, 0);
        }
        if (rng.nextInt(8) == 0) {   // 偶爾從樹液底下滴一滴
            level.addParticle(ParticleTypes.DRIPPING_HONEY, x, pos.getY() + 0.1, z, 0, 0, 0);
        }
    }
}
