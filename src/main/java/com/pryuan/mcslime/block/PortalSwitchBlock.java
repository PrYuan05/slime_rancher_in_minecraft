package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * 開關台（portal_switch，材質 session 2026-12-11）：SR2 去程傳送門的啟動開關——圓形古石台上立著一面圓鏡，鏡面朝向放置的玩家。
 * 用在去程（Rainbow Fields 到 Ember、到 Starlight）；回程捷徑是 Gordo 爆掉後傳送台直接出現，不用開關。
 * <p>這個類別只管外觀與啟動的表現：{@link #activate} 把 {@code active} 設成 true 並播 SR2 的開關音效，client 端看到
 * {@code active} 由 false 變 true 時播 1.5 秒的動畫（{@code PortalSwitchRenderer}）。要連到哪個傳送台、要什麼條件，
 * 由地形的 portal_flow 接在 {@link #useWithoutItem} 或 {@link #activate} 後面。
 * <p>模型：models/block/portal_switch_{off,on}.json（docs/art_spec_v7/story/build_portal_switch.py，工法 H）。
 */
public class PortalSwitchBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    /**
     * 一比一（SR2 場景縮放 0.3703）：石座只高出地面一點、寬約 3 格，不擋人；這一格是頸和頸圈，
     * 中央的白石立方體在上面那格的 {@link PortalSwitchTopBlock}。
     */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 4, 16), Block.box(3, 4, 3, 13, 16, 13));

    public PortalSwitchBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.STONE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .lightLevel(s -> s.getValue(ACTIVE) ? 10 : 2)
                .noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    /** Placed by hand only with room for its top part ({@link PortalSwitchTopBlock}), which {@link #onPlace} puts in. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        return HandPlacement.stateIfFits(ctx, Map.of(
                pos, defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()),
                pos.above(), McSlimeBlocks.PORTAL_SWITCH_TOP.get().defaultBlockState()));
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PortalSwitchBlockEntity(pos, state);
    }

    @Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return net.minecraft.world.level.block.RenderShape.MODEL;   // the big-element block model; PortalSwitchRenderer adds the light
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        super.onPlace(state, level, pos, old, movedByPiston);
        if (!level.isClientSide()) PortalSwitchTopBlock.ensure(level, pos);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        PortalSwitchTopBlock.clear(level, pos);
    }

    /** Structures place the switch without onPlace: the block entity puts the top part in on its first server tick. */
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.@Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide() || type != com.pryuan.mcslime.registry.McSlimeBlockEntities.PORTAL_SWITCH.get()) return null;
        return (lvl, pos, st, be) -> {
            if (lvl.getGameTime() % 40L == (pos.asLong() & 31L)) PortalSwitchTopBlock.ensure(lvl, pos);
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(ACTIVE)) return InteractionResult.PASS;
        if (level instanceof ServerLevel sl) activate(sl, pos);
        return InteractionResult.SUCCESS;
    }

    /** Switches it on: the lit state, and SR2's switch sound. Returns false when it was on already. */
    public static boolean activate(ServerLevel level, BlockPos pos) {
        return activate(level, pos, McSlimeSounds.PORTAL_SWITCH_ACTIVATE.get());
    }

    /** The same with another sound: a plain Labyrinth switch, which opens gates, has its own. */
    public static boolean activate(ServerLevel level, BlockPos pos, net.minecraft.sounds.SoundEvent sound) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PortalSwitchBlock) || state.getValue(ACTIVE)) return false;
        level.setBlock(pos, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
        level.playSound(null, pos.above(), sound, SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }
}
