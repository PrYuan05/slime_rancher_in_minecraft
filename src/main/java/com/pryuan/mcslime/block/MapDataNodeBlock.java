package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.MapNodeTracker;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Unmineable SR2 Map Data Node pillar: right-clicking unlocks its region node,
 * fires a 3-second skyward rainbow particle beacon, prints nearest locked story
 * objective distance/direction, and syncs exploration progress to clients.
 */
public class MapDataNodeBlock extends Block implements EntityBlock {
    public static final BooleanProperty UNLOCKED = BooleanProperty.create("unlocked");

    /** Installed by McSlimeNetwork to broadcast SyncProgressionPayload to all players. */
    public static volatile @Nullable Consumer<ServerLevel> ON_PROGRESSION_CHANGED = null;

    public MapDataNodeBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_LIGHT_BLUE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .lightLevel(s -> s.getValue(UNLOCKED) ? 13 : 6)
                .noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(UNLOCKED, false));
    }

    /** SR2's low data console: foot plate, body with bevels, lid, lens (models/block/map_data_node_*.json). */
    private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE = net.minecraft.world.phys.shapes.Shapes.or(
            Block.box(3, 0, 3, 13, 3, 13), Block.box(4, 3, 4, 12, 5, 12), Block.box(7, 5, 7, 9, 6, 9));

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
                                                                  net.minecraft.world.phys.shapes.CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(UNLOCKED);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MapDataNodeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.MAP_DATA_NODE.get()
                ? (l, p, s, be) -> MapDataNodeBlockEntity.serverTick(l, p, s, (MapDataNodeBlockEntity) be)
                : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        String nodeId = MapDataNodeBlockEntity.DEFAULT_NODE;
        if (sl.getBlockEntity(pos) instanceof MapDataNodeBlockEntity be) {
            nodeId = be.getNodeId();
            be.triggerBeaconBurst();
        }
        boolean newlyUnlocked = MapNodeTracker.unlockNode(sl, nodeId);
        if (!state.getValue(UNLOCKED)) {
            sl.setBlock(pos, state.setValue(UNLOCKED, true), 3);
        }
        sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.MAP_NODE_UNCOVER.get(), SoundSource.BLOCKS, 0.9F, newlyUnlocked ? 1.0F : 0.9F);

        ProgressionSavedData data = ProgressionSavedData.get(sl);
        var flagStrings = data.getUnlockedFlags().stream()
                .map(net.minecraft.resources.Identifier::toString)
                .collect(java.util.stream.Collectors.toSet());
        boolean labyrinth = sl.dimension() == com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL;
        var nextOpt = labyrinth ? MapNodeTracker.nearestSilentBell(pos, flagStrings) : MapNodeTracker.findNearestLockedObjective(pos, flagStrings);
        if (sp.connection != null && !sp.isFakePlayer()) {
            if (nextOpt.isPresent()) {
                var next = nextOpt.get();
                sp.sendSystemMessage(Component.translatable(
                        "message.mcslime.map_node_guidance",
                        Component.translatable(next.objectiveKey()),
                        next.distanceBlocks(),
                        next.compassDir()
                ));
            } else {
                sp.sendSystemMessage(Component.translatable(labyrinth ? "message.mcslime.map_node_bells_complete" : "message.mcslime.map_node_all_complete"));
            }
        }
        if (ON_PROGRESSION_CHANGED != null) {
            ON_PROGRESSION_CHANGED.accept(sl);
        }
        return InteractionResult.SUCCESS;
    }
}
