package com.pryuan.mcslime.block;

import com.pryuan.mcslime.ranch.TeleporterSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SR2 Linked Teleporter gadget: pairs two Teleporters on the same color channel (0..7)
 * across chunks or dimensions. Sneak + right-click cycles channel; right-click warps!
 */
public class TeleporterBlock extends Block implements EntityBlock {
    public static final IntegerProperty CHANNEL = IntegerProperty.create("channel", 0, 7);
    /**
     * Another teleporter shares this one's channel (kept by {@link TeleporterBlockEntity#serverTick}). The renderer
     * shows the sphere and spins the ring fast only while linked (user 2026-12-19).
     */
    public static final BooleanProperty LINKED = BooleanProperty.create("linked");
    public static final String[] CHANNEL_NAMES = {"Pink", "Blue", "Amber", "Grey", "Violet", "Red", "Gold", "Green"};
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new ConcurrentHashMap<>();

    public TeleporterBlock(Properties properties) {
        super(properties.strength(2.5F).lightLevel(s -> 8).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(CHANNEL, 0).setValue(LINKED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHANNEL, LINKED);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == com.pryuan.mcslime.registry.McSlimeBlockEntities.TELEPORTER.get()
                ? (l, p, s, be) -> TeleporterBlockEntity.serverTick((ServerLevel) l, p, s)
                : null;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TeleporterBlockEntity(pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (level instanceof ServerLevel sl) {
            String dim = sl.dimension().identifier().toString();
            TeleporterSavedData.get(sl).register(state.getValue(CHANNEL), dim, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
        TeleporterSavedData.get(level).unregister(level.dimension().identifier().toString(), pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        String dimId = sl.dimension().identifier().toString();
        TeleporterSavedData data = TeleporterSavedData.get(sl);

        if (sp.isShiftKeyDown()) {
            int next = (state.getValue(CHANNEL) + 1) & 7;
            sl.setBlock(pos, state.setValue(CHANNEL, next), 3);
            data.register(next, dimId, pos);
            sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.0F + next * 0.08F);
            sp.sendOverlayMessage(Component.translatable("message.mcslime.teleporter.channel",
                    CHANNEL_NAMES[next], data.countChannel(next)));
            return InteractionResult.SUCCESS;
        }

        long now = sl.getGameTime();
        if (now < COOLDOWN_UNTIL.getOrDefault(sp.getUUID(), 0L)) {
            return InteractionResult.SUCCESS;
        }

        int channel = state.getValue(CHANNEL);
        var partnerOpt = data.findPartner(channel, dimId, pos);
        if (partnerOpt.isEmpty()) {
            sp.sendOverlayMessage(Component.translatable("message.mcslime.teleporter.unlinked", CHANNEL_NAMES[channel]));
            return InteractionResult.SUCCESS;
        }

        TeleporterSavedData.Endpoint target = partnerOpt.get();
        ResourceKey<Level> targetKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(target.dimensionId()));
        ServerLevel targetLevel = sl.getServer().getLevel(targetKey);
        if (targetLevel == null) {
            sp.sendOverlayMessage(Component.translatable("message.mcslime.teleporter.unlinked", CHANNEL_NAMES[channel]));
            return InteractionResult.SUCCESS;
        }

        if (com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.blocksTravel(sp)) return InteractionResult.SUCCESS;
        COOLDOWN_UNTIL.put(sp.getUUID(), now + 40L);
        sl.sendParticles(ParticleTypes.PORTAL, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 24, 0.4, 0.6, 0.4, 0.1);
        sl.playSound(null, pos.above(), com.pryuan.mcslime.registry.McSlimeSounds.TELEPORTER_DEPART.get(), SoundSource.BLOCKS, 0.9F, 1.0F);

        BlockPos dest = target.pos();
        sp.teleportTo(targetLevel, dest.getX() + 0.5, dest.getY() + 1.05, dest.getZ() + 0.5,
                Set.of(), sp.getYRot(), sp.getXRot(), false);
        targetLevel.sendParticles(ParticleTypes.PORTAL, dest.getX() + 0.5, dest.getY() + 1.0, dest.getZ() + 0.5, 24, 0.4, 0.6, 0.4, 0.1);
        targetLevel.playSound(null, dest.above(), com.pryuan.mcslime.registry.McSlimeSounds.TELEPORTER_ARRIVE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        sp.sendOverlayMessage(Component.translatable("message.mcslime.teleporter.warped", CHANNEL_NAMES[channel]));
        return InteractionResult.SUCCESS;
    }
}
