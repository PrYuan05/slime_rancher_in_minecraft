package com.pryuan.mcslime.block;

import org.jspecify.annotations.Nullable;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.EntityBlock;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.LinkNodeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Unmineable Grey Labyrinth Harmonizer chime (gold, blue, red, violet, emerald).
 * Ringing all 5 Harmonizers triggers the Prisma Core Purification Battle.
 */
public class HarmonizerBlock extends Block implements EntityBlock, TallPrismaDevice {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private final String colorId;

    public HarmonizerBlock(String colorId, MapColor mapColor, BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(mapColor)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .lightLevel(s -> s.getValue(ACTIVE) ? 14 : 5));
        this.colorId = colorId;
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    public String getColorId() { return colorId; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        ring(sl, pos, state, player instanceof ServerPlayer sp ? sp : null);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return TallPrismaDevice.hasRoomAbove(ctx) ? defaultBlockState() : null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) TallPrismaDevice.ensureUpper(level, pos);
    }

    @Override
    public VoxelShape upperShape(BlockState lower) {
        return PrismaShapes.HARMONIZER_UPPER;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return PrismaShapes.HARMONIZER;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HarmonizerBlockEntity(pos, state);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int b0, int b1) {
        super.triggerEvent(state, level, pos, b0, b1);
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(b0, b1);
    }

    public void ring(ServerLevel sl, BlockPos pos, BlockState state, ServerPlayer actor) {
        if (!state.getValue(ACTIVE)) {
            sl.setBlock(pos, state.setValue(ACTIVE, true), 3);
        }
        LinkNodeManager.unlock(sl, PurificationBattleManager.harmonizerFlag(colorId));
        sl.blockEvent(pos, this, HarmonizerBlockEntity.EVENT_RING, 0);   // 用戶端：C 形環多轉一圈半（HarmonizerRenderer）
        sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0F, 1.15F);
        sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 18, 0.35, 0.45, 0.35, 0.05);
        if (actor != null && actor.connection != null && !actor.isFakePlayer()) {
            actor.sendOverlayMessage(Component.translatable("message.mcslime.harmonizer_rung", colorId));
        }
        PurificationBattleManager.tryActivateBattleIfReady(sl);
    }
}
