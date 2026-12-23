package com.pryuan.mcslime.block;

import org.jspecify.annotations.Nullable;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.core.Direction;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.network.SyncDisruptionPayload;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Prisma Core's control console.
 * <ul>
 *   <li>Before the labyrinth is purified: starts the Purification Battle once all 5 Harmonizers have rung; until then it says which are missing.</li>
 *   <li>During a battle: says how far it is. It never starts one over.</li>
 *   <li>Afterwards: right-click toggles manual Prisma Disruption replay, sneak + right-click takes on the battle again.</li>
 * </ul>
 */
public class PrismaCoreConsoleBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public PrismaCoreConsoleBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .lightLevel(s -> 12));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** 螢幕朝向放置的玩家。 */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return PrismaShapes.CONSOLE.get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        toggleOrRestart(sl, pos, sp, player.isShiftKeyDown());
        return InteractionResult.SUCCESS;
    }

    /** What a press did. */
    public enum Press { HARMONIZERS_MISSING, BATTLE_STARTED, BATTLE_RUNNING, BATTLE_AGAIN, REPLAY_ON, REPLAY_OFF }

    public static Press toggleOrRestart(ServerLevel sl, BlockPos pos, ServerPlayer sp, boolean restartBattle) {
        return press(sl, pos, sp, restartBattle, ProgressionSavedData.get(sl));
    }

    /** {@code data}: the world's own progress; tests bring one of theirs. */
    public static Press press(ServerLevel sl, BlockPos pos, ServerPlayer sp, boolean restartBattle, ProgressionSavedData data) {
        if (data.isPurificationActive() && (restartBattle || !data.isLabyrinthStabilized())) {
            tell(sp, Component.translatable("message.mcslime.console_battle_running", data.getPurificationClears(), PurificationBattleManager.TARGET_CLEARS));
            return Press.BATTLE_RUNNING;
        }
        if (!data.isLabyrinthStabilized()) {
            if (!PurificationBattleManager.tryStartBattle(sl, data)) {
                tell(sp, missingMessage(PurificationBattleManager.missingHarmonizers(data)));
                return Press.HARMONIZERS_MISSING;
            }
            sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.PRISMA_BARRIER_START.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
            return Press.BATTLE_STARTED;
        }
        if (restartBattle) {
            PurificationBattleManager.restartChallenge(sl, data);
            sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.PRISMA_BARRIER_START.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
            return Press.BATTLE_AGAIN;
        }
        boolean next = !data.isManualReplayDisruption();
        data.setManualReplayDisruption(next);
        if (!next && data.isDisruptionActive()) {
            data.setDisruptionState(false, ProgressionSavedData.NO_ZONE, 12000);
            SyncDisruptionPayload.broadcastToLabyrinth(sl);
        }
        sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.ENERGY_LINK_CONNECT.get(), SoundSource.BLOCKS, 0.9F, next ? 1.1F : 0.8F);
        tell(sp, Component.translatable(next ? "message.mcslime.console_replay_on" : "message.mcslime.console_replay_off"));
        return next ? Press.REPLAY_ON : Press.REPLAY_OFF;
    }

    /** "2 Harmonizers still to ring: Fire (red), Moon (violet)". */
    public static Component missingMessage(java.util.List<String> colors) {
        net.minecraft.network.chat.MutableComponent names = Component.empty();
        for (int i = 0; i < colors.size(); i++) {
            // Chinese has no spaces to break a line at, so its fourth name starts a new one
            if (i > 0) names.append(Component.translatable(i == 3 ? "message.mcslime.list_separator_wrap" : "message.mcslime.list_separator"));
            names.append(Component.translatable("harmonizer.mcslime." + colors.get(i)));
        }
        return Component.translatable("message.mcslime.console_harmonizers_missing", colors.size(), names);
    }

    private static void tell(ServerPlayer sp, Component message) {
        if (sp.connection != null && !sp.isFakePlayer()) sp.sendOverlayMessage(message);
    }
}
