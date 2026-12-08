package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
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

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Unmineable SR2 story teleporter pad linking Rainbow Island zones and the Grey Labyrinth.
 */
public class StoryPortalBlock extends Block implements EntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new ConcurrentHashMap<>();

    /** Optional hook installed by LabyrinthDimension (M3) for cross-dimension chunk preloading. */
    public static volatile @Nullable BiConsumer<ServerPlayer, String> LABYRINTH_TELEPORT_HOOK = null;

    public StoryPortalBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .lightLevel(s -> s.getValue(ACTIVE) ? 12 : 2));
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StoryPortalBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.STORY_PORTAL.get()
                ? (l, p, s, be) -> StoryPortalBlockEntity.serverTick(l, p, s, (StoryPortalBlockEntity) be)
                : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        tryTeleport(sl, pos, state, sp);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (level instanceof ServerLevel sl && entity instanceof ServerPlayer sp && state.getValue(ACTIVE)) {
            tryTeleport(sl, pos, state, sp);
        }
    }

    private void tryTeleport(ServerLevel sl, BlockPos pos, BlockState state, ServerPlayer sp) {
        long now = sl.getGameTime();
        Long until = COOLDOWN_UNTIL.get(sp.getUUID());
        if (until != null && now < until) return;

        if (!(sl.getBlockEntity(pos) instanceof StoryPortalBlockEntity be)) return;
        if (!be.isPortalUnlocked(sl)) {
            if (sp.connection != null && !sp.isFakePlayer()) {
                sp.sendOverlayMessage(Component.translatable("message.mcslime.story_portal_locked"));
            }
            COOLDOWN_UNTIL.put(sp.getUUID(), now + 20L);
            return;
        }

        COOLDOWN_UNTIL.put(sp.getUUID(), now + 40L);
        String targetDim = be.getTargetDimension();
        String targetLink = be.getTargetLinkId();

        if ("mcslime:grey_labyrinth".equals(targetDim) && LABYRINTH_TELEPORT_HOOK != null) {
            LABYRINTH_TELEPORT_HOOK.accept(sp, targetLink);
            return;
        }

        ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(targetDim));
        ServerLevel dest = sl.getServer().getLevel(dimKey);
        if (dest == null) dest = sl.getServer().overworld();

        BlockPos destPos = (!targetLink.isEmpty()
                ? ProgressionSavedData.get(sl).getAnchor(targetLink).map(net.minecraft.core.GlobalPos::pos)
                : java.util.Optional.<BlockPos>empty())
                .orElse(be.getFallbackTargetPos());

        // Preload the 3x3 chunks around the destination so arrival does not stall on a generation burst
        for (int dcx = -1; dcx <= 1; dcx++) {
            for (int dcz = -1; dcz <= 1; dcz++) {
                dest.getChunk((destPos.getX() >> 4) + dcx, (destPos.getZ() >> 4) + dcz);
            }
        }
        double tx = destPos.getX() + 0.5;
        double ty = destPos.getY() + 0.2;
        double tz = destPos.getZ() + 0.5;

        if (sp.connection != null && !sp.isFakePlayer()) {
            sp.teleportTo(dest, tx, ty, tz, Set.of(), sp.getYRot(), sp.getXRot(), false);
        } else {
            sp.setPos(tx, ty, tz);
        }
        sp.fallDistance = 0.0F;
        dest.playSound(null, destPos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.85F, 1.15F);
        dest.sendParticles(ParticleTypes.PORTAL, tx, ty + 0.8, tz, 20, 0.4, 0.6, 0.4, 0.08);
    }
}
