package com.pryuan.mcslime.block;

import org.jspecify.annotations.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.EntityBlock;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.phys.Vec3;

/**
 * Unmineable Grey Labyrinth Harmonizer (gold, blue, red, violet, emerald): a small bell in a yoke, its region's sign dark until it has been rung.
 * Each lights its line of energy conduits ({@link ConduitLines}). Once all 5 have rung, the Purification Battle
 * can be started with Gigi ({@link com.pryuan.mcslime.mechanic.nullifier.GigiTalk}); ringing the last one no longer does.
 */
public class HarmonizerBlock extends Block implements EntityBlock, TallPrismaDevice {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    /** The side its sign faces: the player's when placed by hand. South is how it stood before it could turn. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final int LOOK_AGAIN = 40;
    private final String colorId;

    public HarmonizerBlock(String colorId, MapColor mapColor, BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(mapColor)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .lightLevel(s -> s.getValue(ACTIVE) ? 14 : 0));
        this.colorId = colorId;
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(FACING, Direction.SOUTH));
    }

    public String getColorId() { return colorId; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, FACING);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        ring(sl, pos, state, player instanceof ServerPlayer sp ? sp : null);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return TallPrismaDevice.hasRoomAbove(ctx)
                ? defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()) : null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) TallPrismaDevice.ensureUpper(level, pos);
        if (state.getValue(ACTIVE) && !(oldState.is(this) && oldState.getValue(ACTIVE))) level.scheduleTick(pos, this, 1);
    }

    /**
     * Once after it was rung, set down as rung, or loaded with its chunk ({@link HarmonizerBlockEntity#onLoad}): its conduits agree with it.
     * That is also how the lines of a world where it had already been rung are lit. While a line runs on into a chunk that is not there yet,
     * it looks again every {@link #LOOK_AGAIN} ticks.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(ACTIVE)) {
            if (!ConduitLines.refreshBell(level, pos)) level.scheduleTick(pos, this, LOOK_AGAIN);
        } else if (LabyrinthDimension.isLabyrinth(level) && LinkNodeManager.isUnlocked(level, PurificationBattleManager.harmonizerFlag(colorId)))
            level.setBlock(pos, state.setValue(ACTIVE, true), 3);   // its colour had been rung before it was laid; comes back here
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        ConduitLines.refreshBell(level, pos);
    }

    @Override
    public VoxelShape upperShape(BlockState lower) {
        return PrismaShapes.HARMONIZER_UPPER.get(lower.getValue(FACING));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return PrismaShapes.HARMONIZER.get(state.getValue(FACING));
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
        boolean behind = actor != null && actor.position().subtract(Vec3.atBottomCenterOf(pos)).dot(state.getValue(FACING).getUnitVec3()) < 0;
        sl.blockEvent(pos, this, HarmonizerBlockEntity.EVENT_RING, behind ? 1 : 0);   // on the client it swings, away from whoever rang it first
        sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.HARMONIZER_ACTIVATE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 18, 0.35, 0.45, 0.35, 0.05);
        count(sl, colorId, getName(), actor);
        LabyrinthBells.rung(sl, colorId, pos);
    }

    /** Counts a colour as rung, whichever of its bells it was, and says how many have been. */
    static void count(ServerLevel sl, String colorId, Component name, @Nullable ServerPlayer actor) {
        boolean first = LinkNodeManager.unlock(sl, PurificationBattleManager.harmonizerFlag(colorId));
        int left = PurificationBattleManager.missingHarmonizers(ProgressionSavedData.get(sl)).size();
        if (first && left == 0) {
            for (ServerPlayer sp : sl.getServer().getPlayerList().getPlayers()) tell(sp, Component.translatable("message.mcslime.harmonizers_all_rung"));
        } else {
            tell(actor, Component.translatable("message.mcslime.harmonizer_rung", name, PurificationBattleManager.HARMONIZER_COLORS.size() - left,
                    PurificationBattleManager.HARMONIZER_COLORS.size()));
        }
    }

    private static void tell(@Nullable ServerPlayer sp, Component message) {
        if (sp != null && sp.connection != null && !sp.isFakePlayer()) sp.sendOverlayMessage(message);
    }
}
