package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * 開關台（portal_switch，材質 session 2026-12-11）：SR2 去程傳送門的啟動開關——圓形古石台上立著一面圓鏡，鏡面朝向放置的玩家。
 * 用在去程（Rainbow Fields 到 Ember、到 Starlight）；回程捷徑是 Gordo 爆掉後傳送台直接出現，不用開關。
 * <p>這個類別只管外觀與啟動的表現：{@link #activate} 把 {@code active} 設成 true 並播 SR2 的開關音效，client 端看到
 * {@code active} 由 false 變 true 時播 1.5 秒的動畫（{@code PortalSwitchRenderer}）。要連到哪個傳送台、要什麼條件，
 * 由 {@link PortalSwitchFlow#press} 決定；點下半格或上半格都會走到那裡。
 * <p>柱座、立方體和圓鈕是一整組，會升降（{@link Lift}，2026-12-25）。預設一直站著；結構可以放 {@code lift=down}，讓它先藏在關著的
 * 蓋子下面，之後由 {@link #rise}、紅石訊號，或方塊實體的 {@code RiseOn}（一個進度旗標）叫它升起。藏著和移動中都按不到、不擋路。
 * 迷宮那一種（{@code labyrinth_portal_switch}）按下後會自己沉下去，跟 SR2 一樣；主世界這一種一直站著。
 * <p>模型：models/block/portal_switch/（docs/art_spec_v7/labyrinth/build_rising_switch.py）。移動中的那一組由 {@code PortalSwitchRenderer} 畫。
 */
public class PortalSwitchBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final EnumProperty<Lift> LIFT = EnumProperty.create("lift", Lift.class);

    /** Where the head is: standing, on its way, or down under the shut lids. */
    public enum Lift implements StringRepresentable {
        UP("up"), RISING("rising"), SINKING("sinking"), DOWN("down");

        private final String name;

        Lift(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public boolean moves() {
            return this == RISING || this == SINKING;
        }
    }

    /**
     * 一比一（SR2 場景縮放 0.3703）：石座只高出地面一點、寬約 3 格，不擋人；這一格是頸和頸圈，
     * 中央的白石立方體在上面那格的 {@link PortalSwitchTopBlock}。
     */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 4, 16), Block.box(3, 4, 3, 13, 16, 13));
    /** What one can still point at when the head is not up. Nothing stops anybody there. */
    private static final VoxelShape LIDS = Block.box(0, 0, 0, 16, 1, 16);

    private final boolean sinksWhenPressed;

    public PortalSwitchBlock(BlockBehaviour.Properties properties) {
        this(properties, false);
    }

    public PortalSwitchBlock(BlockBehaviour.Properties properties, boolean sinksWhenPressed) {
        super(properties
                .mapColor(MapColor.STONE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .lightLevel(s -> s.getValue(LIFT) == Lift.DOWN ? 0 : s.getValue(ACTIVE) ? 10 : 2)
                .noOcclusion());
        this.sinksWhenPressed = sinksWhenPressed;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(ACTIVE, false).setValue(LIFT, Lift.UP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE, LIFT);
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
        return state.getValue(LIFT) == Lift.UP ? SHAPE : LIDS;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(LIFT) == Lift.UP ? SHAPE : Shapes.empty();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PortalSwitchBlockEntity(pos, state);
    }

    @Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return net.minecraft.world.level.block.RenderShape.MODEL;   // PortalSwitchRenderer adds the light, and the head while it moves
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        super.onPlace(state, level, pos, old, movedByPiston);
        if (!(level instanceof ServerLevel sl)) return;
        if (state.getValue(LIFT) == Lift.UP) PortalSwitchTopBlock.ensure(sl, pos);
        else PortalSwitchTopBlock.clear(sl, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (level instanceof ServerLevel sl && level.hasNeighborSignal(pos)) rise(sl, pos);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        PortalSwitchTopBlock.clear(level, pos);
    }

    /** The block entity keeps the time of the movement. Structures place the switch without onPlace: it puts the top part in as well. */
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.@Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (type != com.pryuan.mcslime.registry.McSlimeBlockEntities.PORTAL_SWITCH.get()) return null;
        if (level.isClientSide()) return state.getValue(LIFT) == Lift.RISING ? (lvl, pos, st, be) -> ((PortalSwitchBlockEntity) be).liftWhoStandsThere() : null;
        return (lvl, pos, st, be) -> ((PortalSwitchBlockEntity) be).serverTick((ServerLevel) lvl);
    }

    /**
     * A click on the button lands here through {@link PortalSwitchTopBlock}, past {@link PortalSwitchFlow}'s own listener, which knows
     * this lower half only: it has to press the switch as that does, or it would light and unlock nothing.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(ACTIVE) || state.getValue(LIFT) != Lift.UP) return InteractionResult.PASS;
        if (level instanceof ServerLevel sl) PortalSwitchFlow.press(sl, pos);
        return InteractionResult.SUCCESS;
    }

    /** Switches it on: the lit state, and SR2's switch sound. Returns false when it was on already. */
    public static boolean activate(ServerLevel level, BlockPos pos) {
        return activate(level, pos, McSlimeSounds.PORTAL_SWITCH_ACTIVATE.get());
    }

    /** The same with another sound: a plain Labyrinth switch, which opens gates, has its own. */
    public static boolean activate(ServerLevel level, BlockPos pos, net.minecraft.sounds.SoundEvent sound) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PortalSwitchBlock block) || state.getValue(ACTIVE)) return false;
        level.setBlock(pos, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
        level.playSound(null, pos.above(), sound, SoundSource.BLOCKS, 1.0F, 1.0F);
        if (block.sinksWhenPressed && level.getBlockEntity(pos) instanceof PortalSwitchBlockEntity be) be.pressed(level);
        return true;
    }

    /** Makes a hidden switch come up. Returns false when it is not hidden, or was pressed already. */
    public static boolean rise(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof PortalSwitchBlock && state.getValue(LIFT) == Lift.DOWN && !state.getValue(ACTIVE) && move(level, pos, Lift.RISING);
    }

    /** Makes a standing switch go down. Returns false when it is not standing. */
    public static boolean sink(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof PortalSwitchBlock && state.getValue(LIFT) == Lift.UP && move(level, pos, Lift.SINKING);
    }

    private static boolean move(ServerLevel level, BlockPos pos, Lift way) {
        if (!(level.getBlockEntity(pos) instanceof PortalSwitchBlockEntity be)) return false;
        be.begin(level, way);
        return true;
    }

    /** {@link PortalSwitchFlow} presses whatever switch is clicked: a click on one that is not up must not reach it. */
    @EventBusSubscriber(modid = McSlimeMod.MODID)
    static final class HiddenClicks {
        private HiddenClicks() {}

        @SubscribeEvent(priority = EventPriority.HIGH)
        static void onUse(PlayerInteractEvent.RightClickBlock event) {
            BlockState state = event.getLevel().getBlockState(event.getPos());
            if (!(state.getBlock() instanceof PortalSwitchBlock) || state.getValue(LIFT) == Lift.UP) return;
            if (event.getEntity().isSecondaryUseActive() && !event.getItemStack().isEmpty()) return;   // placing against it, as there
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.PASS);
        }
    }
}
