package com.pryuan.mcslime.block;

import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * SR2's Grey Labyrinth Portal (docs/reference/slime_rancher_wiki/Gadgets/grey_labyrinth_portal): a player-built one-way
 * teleporter, crafted at the Refinery once its blueprint is learned. It can stand anywhere outside the Grey Labyrinth;
 * standing on it for 1.5 s (the route A dwell rule, like the home portal) sends the player alone to the platform beside
 * bridge 4 in the Impossible Sky. As in SR2 only one may exist per player: placing another takes the old one up and
 * hands it back.
 *
 * <p>Model: SR2's one-way telepad ({@code mesh_telepadOneWay}) with the destination screen behind it, at the side
 * opposite {@link #FACING}; the spinning ring and warp sphere are {@code PlayerTeleporterRenderer}'s.
 */
public class GreyLabyrinthPortalBlock extends Block implements EntityBlock {
    /** The side the pad's open front faces (toward whoever placed it); the screen stands on the opposite side. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 3, 16));

    public GreyLabyrinthPortalBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_LIGHT_GRAY)
                .strength(2.0F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion()
                .lightLevel(s -> 8));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Refused inside the Grey Labyrinth (SR2: it can be placed anywhere that is not inside it). */
    /** SR2: anywhere but inside the Grey Labyrinth. */
    public static boolean placeableIn(net.minecraft.resources.ResourceKey<Level> dimension) {
        return !LabyrinthDimension.LEVEL.equals(dimension);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (!placeableIn(ctx.getLevel().dimension())) {
            if (ctx.getPlayer() instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.translatable("message.mcslime.grey_labyrinth_portal.not_here"));
            }
            return null;
        }
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GreyLabyrinthPortalBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.GREY_LABYRINTH_PORTAL.get()
                ? (l, p, s, be) -> GreyLabyrinthPortalBlockEntity.serverTick((ServerLevel) l, p, (GreyLabyrinthPortalBlockEntity) be)
                : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel sl && placer instanceof ServerPlayer sp
                && sl.getBlockEntity(pos) instanceof GreyLabyrinthPortalBlockEntity be) {
            be.setOwner(sp.getUUID());
            GreyLabyrinthPortalBlockEntity.Placed.get(sl).place(sl, sp, GlobalPos.of(sl.dimension(), pos));
        }
    }
}
