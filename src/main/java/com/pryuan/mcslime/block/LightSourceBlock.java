package com.pryuan.mcslime.block;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.BlockGetter;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Unmineable ancient radiant beam emitter powering Labyrinth gate & reflection puzzles.
 * 兩格高的立式發射器（使用者 2026-12-09：「光源改站立」；SR2 energyBeamEmitter）：鏡片在上半格，
 * 光束從上半格射出，和投射器的鏡盤、光球的靶心同高。
 *
 * <p>平常照它面向的那一邊。程式也可以指定它照哪一格（{@link LightSourceBlockEntity#setAim}），那時第一段光不限八個方向，也比較遠。
 */
public class LightSourceBlock extends Block implements EntityBlock, TallPrismaDevice {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public LightSourceBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.GOLD)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .lightLevel(s -> 14));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return TallPrismaDevice.hasRoomAbove(ctx) ? defaultBlockState().setValue(FACING, ctx.getHorizontalDirection()) : null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) TallPrismaDevice.ensureUpper(level, pos);
    }

    @Override
    public VoxelShape upperShape(BlockState lower) {
        return PrismaShapes.LIGHT_SOURCE_UPPER.get(lower.getValue(FACING));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LightSourceBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.LIGHT_SOURCE.get()
                ? (l, p, s, be) -> LightSourceBlockEntity.serverTick(l, p, s, (LightSourceBlockEntity) be)
                : null;
    }

    public static class LightSourceBlockEntity extends BlockEntity {
        public LightSourceBlockEntity(BlockPos pos, BlockState state) {
            super(McSlimeBlockEntities.LIGHT_SOURCE.get(), pos, state);
        }

        /** The block it is told to shine at, from its own: it is moved along with it. None for all but a few. */
        private @Nullable BlockPos aim;

        /**
         * Tells it which block to shine at, up to {@link RadiantBeamNetwork#MAX_AIMED_LENGTH} from its lens: the one the beam is to meet, the upper
         * half of a device. With null, or one farther off, it shines the way it faces.
         */
        public void setAim(@Nullable BlockPos at) {
            aim = at == null ? null : at.subtract(worldPosition);
            setChanged();
        }

        public @Nullable BlockPos aim() { return aim == null ? null : worldPosition.offset(aim); }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            out.storeNullable("Aim", BlockPos.CODEC, aim);
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            aim = in.read("Aim", BlockPos.CODEC).orElse(null);
        }

        public static void serverTick(Level level, BlockPos pos, BlockState state, LightSourceBlockEntity be) {
            if (!(level instanceof ServerLevel sl)) return;
            if ((sl.getGameTime() + pos.asLong()) % 5L != 0L) return;
            Direction dir = state.hasProperty(FACING) ? state.getValue(FACING) : Direction.NORTH;
            // 結構生成時不會呼叫 onPlace：上方空著就補上半格。鏡片在上半格，光束從那裡射出；
            // 上方被別的方塊佔住（舊存檔、結構）時退回下格，謎題照常運作。
            TallPrismaDevice.ensureUpper(sl, pos);
            BlockPos emitter = sl.getBlockState(pos.above()).getBlock() instanceof PrismaUpperBlock ? pos.above() : pos;
            BlockPos aim = be.aim();
            if (aim == null || !RadiantBeamNetwork.canAim(emitter, aim)) {
                RadiantBeamNetwork.traceAndCharge(sl, emitter, dir, 5);
                return;
            }
            RadiantBeamNetwork.keepLoaded(sl, emitter, aim);
            RadiantBeamNetwork.traceAimed(sl, emitter, aim, 5);
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            RadiantBeamNetwork.clearSource(level, worldPosition);
            RadiantBeamNetwork.clearSource(level, worldPosition.above());
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return PrismaShapes.LIGHT_SOURCE.get(state.getValue(FACING));
    }
}
