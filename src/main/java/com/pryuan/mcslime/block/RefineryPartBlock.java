package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Structural component block for the 3x3x3 Multiblock Refinery (refinery_casing / refinery_base).
 * Transforms seamlessly into Partner's 3D SR2 spherical Refinery when formed:
 * - NONE: normal cube block (unformed)
 * - HIDDEN: invisible part whose geometry is rendered by the center CORE model
 * - CORE: center hearth block hosting the 3x3x3 3D spherical Refinery body model
 * - CHIMNEY: top-center block hosting the 3 glowing chimneys (extending to y=3.5)
 */
public class RefineryPartBlock extends Block implements SneakClickBlock {
    public enum FormedVisual implements StringRepresentable {
        NONE("none"),
        HIDDEN("hidden"),
        CORE("core"),
        CHIMNEY("chimney");

        private final String id;

        FormedVisual(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<FormedVisual> VISUAL = EnumProperty.create("visual", FormedVisual.class);

    public RefineryPartBlock(Properties properties) {
        super(properties.strength(3.5F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(VISUAL, FormedVisual.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, VISUAL);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(VISUAL) == FormedVisual.HIDDEN ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(VISUAL) == FormedVisual.NONE ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(VISUAL) == FormedVisual.NONE ? super.getShadeBrightness(state, level, pos) : 1.0F;
    }

    /** Formed, daylight reaches the refinery's body, as it does the other ranch machines. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return state.getValue(VISUAL) != FormedVisual.NONE || super.propagatesSkylightDown(state);
    }

    @Override
    public boolean answersSneaking(ItemStack stack) {
        return RefineryBlock.takes(stack);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(VISUAL) != FormedVisual.NONE) {
            BlockPos terminal = RefineryBlock.findNearbyFormedTerminal(level, pos);
            if (terminal != null) {
                BlockState tState = level.getBlockState(terminal);
                return ((RefineryBlock) tState.getBlock()).useItemOn(stack, tState, level, terminal, player, hand, hit);
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(VISUAL) != FormedVisual.NONE) {
            BlockPos terminal = RefineryBlock.findNearbyFormedTerminal(level, pos);
            if (terminal != null) {
                BlockState tState = level.getBlockState(terminal);
                return ((RefineryBlock) tState.getBlock()).useWithoutItem(tState, level, terminal, player, hit);
            }
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (level instanceof Level world && !world.isClientSide()) {
            RefineryBlock.unformNearbyTerminals(world, pos);
        }
    }
}
