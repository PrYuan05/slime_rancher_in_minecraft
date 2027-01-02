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

    /**
     * Where this pad sits in a 3 x 3 portal (the spawn plateau builds its pads as 3 x 3 story portals): the nine blocks'
     * tops form one big SR2 teleporter, and the centre one sends up the light beam. Worked out from which of the four
     * horizontal neighbours are story portals too; a pad with none (the story structures place single pads) is SINGLE.
     */
    public enum Part implements net.minecraft.util.StringRepresentable {
        SINGLE("single"), CENTER("center"), NORTH("north"), SOUTH("south"), EAST("east"), WEST("west"),
        NORTH_EAST("north_east"), NORTH_WEST("north_west"), SOUTH_EAST("south_east"), SOUTH_WEST("south_west");

        private final String id;

        Part(String id) { this.id = id; }

        @Override
        public String getSerializedName() { return id; }

        /** n/s/e/w: is there a story portal on that side. The missing sides name the edge or corner. */
        public static Part of(boolean n, boolean s, boolean e, boolean w) {
            int count = (n ? 1 : 0) + (s ? 1 : 0) + (e ? 1 : 0) + (w ? 1 : 0);
            if (count == 4) return CENTER;
            if (count == 3) return !n ? NORTH : !s ? SOUTH : !e ? EAST : WEST;
            if (count == 2) {
                if (!n && !e && s && w) return NORTH_EAST;
                if (!n && !w && s && e) return NORTH_WEST;
                if (!s && !e && n && w) return SOUTH_EAST;
                if (!s && !w && n && e) return SOUTH_WEST;
            }
            return SINGLE;
        }

        /** The block that shows the beam: the middle of a 3 x 3 pad, or a lone pad. */
        public boolean beam() { return this == CENTER || this == SINGLE; }
    }

    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Part> PART =
            net.minecraft.world.level.block.state.properties.EnumProperty.create("part", Part.class);

    /**
     * What the pad is built of: the islands' mossy stone, or in a gate of the Grey Labyrinth the gate's own (it stands in the
     * doorway, level with the sill). Worked out from the pad's link, so that pads in worlds that are there already change too.
     */
    public enum Stone implements net.minecraft.util.StringRepresentable {
        FIELD("field"), BRICK("brick"), SKY("sky");

        private final String id;

        Stone(String id) { this.id = id; }

        @Override
        public String getSerializedName() { return id; }

        public static Stone of(String link) {
            return link.startsWith("portal:laby_") || link.startsWith("portal:labyrinth_") && link.endsWith("_dim") ? SKY
                    : link.startsWith("portal:labyrinth_") ? BRICK : FIELD;
        }
    }

    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Stone> STONE =
            net.minecraft.world.level.block.state.properties.EnumProperty.create("stone", Stone.class);

    /** Optional hook installed by LabyrinthDimension (M3) for cross-dimension chunk preloading. */
    public static volatile @Nullable BiConsumer<ServerPlayer, String> LABYRINTH_TELEPORT_HOOK = null;

    /** A target link that starts with this is a way out of the labyrinth, not another pad. */
    public static final String EXIT = "exit:";

    public StoryPortalBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .lightLevel(s -> s.getValue(ACTIVE) ? 12 : 2));
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(PART, Part.SINGLE).setValue(STONE, Stone.FIELD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, PART, STONE);
    }

    /** This pad's part given its neighbours now. */
    public static Part partAt(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        Block self = com.pryuan.mcslime.registry.McSlimeBlocks.STORY_PORTAL.get();
        return Part.of(level.getBlockState(pos.north()).is(self), level.getBlockState(pos.south()).is(self),
                level.getBlockState(pos.east()).is(self), level.getBlockState(pos.west()).is(self));
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
        return defaultBlockState().setValue(PART, partAt(ctx.getLevel(), ctx.getClickedPos()));
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
                                     net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos,
                                     net.minecraft.core.Direction dir, BlockPos neighbourPos, BlockState neighbour,
                                     net.minecraft.util.RandomSource random) {
        if (dir.getAxis().isHorizontal()) return state.setValue(PART, partAt(level, pos));
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbour, random);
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
     * {@link PortalNetwork#DWELL_TICKS} ticks). The target is the other pad's anchor; a pad that has never been loaded
     * has none yet, so the chunks round its fallback spot are loaded and searched for it ({@link #findPad}).
     */
    public static void send(ServerLevel sl, BlockPos pos, StoryPortalBlockEntity be, ServerPlayer sp) {
        long now = sl.getGameTime();
        String targetDim = be.getTargetDimension();
        String targetLink = be.getTargetLinkId();

        // SR2 portal whoosh where the player leaves (heard by anyone nearby); the arrival plays where they land
        sl.playSound(null, pos.above(), com.pryuan.mcslime.registry.McSlimeSounds.PORTAL_DEPART.get(), SoundSource.BLOCKS, 0.9F, 1.0F);

        // the two ways in from the overworld; a link between two pads inside the labyrinth travels like any other below
        if ("mcslime:grey_labyrinth".equals(targetDim) && LABYRINTH_TELEPORT_HOOK != null
                && (targetLink.isEmpty() || com.pryuan.mcslime.dimension.LabyrinthDimension.isEntryAnchor(targetLink))) {
            LABYRINTH_TELEPORT_HOOK.accept(sp, targetLink);
            PortalNetwork.arrived(sp, now);
            return;
        }

        ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(targetDim));
        ServerLevel dest = sl.getServer().getLevel(dimKey);
        if (dest == null) dest = sl.getServer().overworld();

        // a way out of the labyrinth ("exit:" + a LabyrinthLayout.Warp exit): lands where the old map's gates do
        LabyrinthWarpPadBlock.Landing out = targetLink.startsWith(EXIT) ? LabyrinthWarpPadBlock.landing(sl.getServer(), targetLink.substring(EXIT.length())) : null;
        if (out != null) dest = out.level();

        BlockPos fallback = be.getFallbackTargetPos();
        BlockPos plateau = com.pryuan.mcslime.world.archipelago.SpawnPlateau.padSpot(targetLink);
        if (plateau != null) fallback = plateau;
        final ServerLevel destLevel = dest;
        final BlockPos fb = fallback;
        BlockPos destPos = out != null ? out.floor().above() : (!targetLink.isEmpty()
                ? ProgressionSavedData.get(sl).getAnchor(targetLink).map(net.minecraft.core.GlobalPos::pos)
                : java.util.Optional.<BlockPos>empty())
                .orElseGet(() -> findPad(destLevel, fb, targetLink));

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
        dest.playSound(null, destPos, com.pryuan.mcslime.registry.McSlimeSounds.PORTAL_ARRIVE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        dest.sendParticles(ParticleTypes.PORTAL, tx, ty + 0.8, tz, 20, 0.4, 0.6, 0.4, 0.08);
    }

    /**
     * The zone a pad sends you to, for the swirl's colours: the destination dimension when it is not the overworld,
     * otherwise the biome at the destination (Ember, Starlight, Powderfall, Rainbow Fields).
     */
    public static String destZone(ServerLevel sl, StoryPortalBlockEntity be) {
        String dim = be.getTargetDimension();
        if (!dim.isEmpty() && !dim.equals("minecraft:overworld")) return dim;
        BlockPos t = be.getFallbackTargetPos();
        return sl.getServer().overworld().getNoiseBiome(t.getX() >> 2, t.getY() >> 2, t.getZ() >> 2)
                .unwrapKey().map(k -> k.identifier().toString()).orElse("mcslime:rainbow_fields");
    }

    /**
     * The spot over the pad {@code linkId} near {@code fallback}: loads the chunks within 3 of it and looks for the
     * pad's block entity (its anchor is recorded only once it has ticked). Records the anchor when found; the
     * fallback itself when not.
     */
    static BlockPos findPad(ServerLevel level, BlockPos fallback, String linkId) {
        if (linkId.isEmpty()) return fallback;
        int cx = fallback.getX() >> 4, cz = fallback.getZ() >> 4;
        BlockPos any = null;
        for (int r = 0; r <= 3; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            var chunk = level.getChunk(cx + dx, cz + dz);
            for (BlockPos p : java.util.List.copyOf(chunk.getBlockEntitiesPos())) {
                if (chunk.getBlockEntity(p) instanceof StoryPortalRisingBlockEntity rising && linkId.equals(rising.linkId())) {
                    rising.finishNow(level);   // still coming up out of its dais: someone is arriving, so up it is now
                }
                if (!(chunk.getBlockEntity(p) instanceof StoryPortalBlockEntity other) || !linkId.equals(other.getLinkId())) continue;
                BlockPos pad = other.isHidden() && other.isPortalUnlocked(level) ? other.rise(level, p) : p;   // a B pad whose chunk slept
                if (other.isHidden() && pad == p) continue;
                if (partAt(level, pad) == Part.CENTER) {   // arrive on the middle of the 3 x 3
                    ProgressionSavedData.get(level).recordAnchor(linkId, net.minecraft.core.GlobalPos.of(level.dimension(), pad.above()));
                    return pad.above();
                }
                if (any == null) any = pad.above();
            }
        }
        if (any != null) return any;
        com.pryuan.mcslime.McSlimeMod.LOGGER.warn("[StoryPortal] pad {} not found near {}: using the fallback spot", linkId, fallback.toShortString());
        return fallback;
    }
}
