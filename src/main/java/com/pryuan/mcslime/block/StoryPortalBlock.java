package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.world.archipelago.PortalNetwork;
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

import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Unmineable SR2 story teleporter pad linking Rainbow Island zones and the Grey Labyrinth. Route A: stand on the pad
 * for 1.5 s to travel ({@link PortalNetwork}); a fresh arrival is not sent back until the player has stepped off.
 */
public class StoryPortalBlock extends Block implements EntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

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

    /** Right click only says whether the pad is open: travel is by standing on it (route A dwell rule). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        if (sl.getBlockEntity(pos) instanceof StoryPortalBlockEntity be && sp.connection != null && !sp.isFakePlayer()) {
            boolean open = be.isPortalUnlocked(sl) && PortalNetwork.unlockedFor(sp, be.getUnlockFlag(), true);
            sp.sendOverlayMessage(Component.translatable(open ? "message.mcslime.story_portal_stand"
                    : PortalNetwork.PLAYER_JETPACK.equals(be.getUnlockFlag()) ? "message.mcslime.story_portal_locked_jetpack"
                    : "message.mcslime.story_portal_locked"));
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Sends a player through the pad at {@code pos} (called by the block entity once they have stood on it for
     * {@link PortalNetwork#DWELL_TICKS} ticks). Arrival pads that used to lead to the Conservatory lead to the spawn
     * plateau's pads instead ({@link PortalNetwork#retarget}).
     */
    public static void send(ServerLevel sl, BlockPos pos, StoryPortalBlockEntity be, ServerPlayer sp) {
        long now = sl.getGameTime();
        String targetDim = be.getTargetDimension();
        String targetLink = PortalNetwork.retarget(be.getLinkId(), be.getTargetLinkId());

        if ("mcslime:grey_labyrinth".equals(targetDim) && LABYRINTH_TELEPORT_HOOK != null) {
            LABYRINTH_TELEPORT_HOOK.accept(sp, targetLink);
            PortalNetwork.arrived(sp, now);
            return;
        }

        ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(targetDim));
        ServerLevel dest = sl.getServer().getLevel(dimKey);
        if (dest == null) dest = sl.getServer().overworld();

        BlockPos fallback = be.getFallbackTargetPos();
        if (PortalNetwork.retargeted(be.getLinkId())) {
            BlockPos pad = com.pryuan.mcslime.world.archipelago.SpawnPlateau.padSpot(targetLink);
            if (pad != null) fallback = pad;
        }
        BlockPos destPos = (!targetLink.isEmpty()
                ? ProgressionSavedData.get(sl).getAnchor(targetLink).map(net.minecraft.core.GlobalPos::pos)
                : java.util.Optional.<BlockPos>empty())
                .orElse(fallback);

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
        PortalNetwork.arrived(sp, now);
        dest.playSound(null, destPos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.85F, 1.15F);
        dest.sendParticles(ParticleTypes.PORTAL, tx, ty + 0.8, tz, 20, 0.4, 0.6, 0.4, 0.08);
    }
}
