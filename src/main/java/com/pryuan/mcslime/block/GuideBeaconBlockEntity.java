package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Works out the next progression goal from {@link ProgressionSavedData}'s unlock flags (the story Gordo / gate
 * flags that open each portal) and syncs its index to clients for {@code GuideBeaconRenderer}.
 */
public class GuideBeaconBlockEntity extends BlockEntity {
    /** One step of the guide: lang id suffix, beam colour (RGB) and the overworld x / z it points at. */
    public record Goal(String id, int rgb, int x, int z, boolean hasTarget) {}

    /**
     * In order; the first goal whose flag is not unlocked yet is the current one. SR2's flow (docs/collab/portal_flow.md):
     * build the ranch, burst the Pink Gordo and press the switch on its geyser ledge (the Ember portal wakes), the same
     * with the Cotton Gordo for Starlight, feed the vault's three statues (Powderfall), the Saber Gordo by the springs, and last the
     * beam door into the Grey Labyrinth.
     */
    public static final Goal[] GOALS = {
            // there is no ready-made Conservatory: the first step is building the ranch on the empty spawn plateau
            new Goal("build_facility", 0x8FD694, 0, 0, false),
            new Goal("pink_gordo", 0x47C9B4, -216, -184, true),        // Rainbow: the Pink Gordo blocks the way up to the geyser ledge
            new Goal("ember_switch", 0x47C9B4, -216, -184, true),      // ... and the switch up there wakes the Ember portal
            new Goal("cotton_gordo", 0xF2A7D0, 232, 232, true),        // Rainbow: the Cotton Gordo blocks the cave mouth
            new Goal("starlight_switch", 0xF2A7D0, 232, 232, true),    // ... and the switch inside wakes the Starlight portal
            new Goal("ember_vault", 0xF29A54, -1016, -1208, true),     // Ember: the vault's three statues sink the floor to Powderfall
            new Goal("saber_springs", 0x9ED8F5, -107, -1445, true),    // Powderfall: down from the summit, up the table west of the hot springs
            new Goal("labyrinth", 0xA78BFA, 1544, 1576, true),         // Starlight: the beam door into the Grey Labyrinth
            new Goal("done", 0xF6E7A8, 0, 0, false)
    };
    private static final int SABER = 6;
    /** In a world whose springs were there before the Saber Gordo moved to them (goal index {@code GOALS.length}): it still sits on the summit. */
    static final Goal SABER_ON_SUMMIT = new Goal("saber_summit", 0x9ED8F5, 8, -1720, true);
    /** Set by {@link FirstFacilityTracker} when a player puts down the first ranch facility. */
    public static final String FIRST_FACILITY_FLAG = "progress:first_facility";

    private static final String[] FLAGS = {
            FIRST_FACILITY_FLAG, "link:rf_pink_geyser", com.pryuan.mcslime.world.archipelago.PortalNetwork.SWITCH_EMBER,
            "link:rf_cotton_portal", com.pryuan.mcslime.world.archipelago.PortalNetwork.SWITCH_STARLIGHT, "gate:ev_waterfall_vault",
            "link:pb_saber_return", com.pryuan.mcslime.world.archipelago.PortalNetwork.BEAM_STARLIGHT_LABYRINTH
    };

    private int goalIndex = 0;
    /** Whether this world has the Saber Gordo by the springs; null until asked for. */
    private @Nullable Boolean saberAtSprings;

    public GuideBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.GUIDE_BEACON.get(), pos, state);
    }

    public Goal goal() {
        return goalIndex == GOALS.length ? SABER_ON_SUMMIT : GOALS[Math.max(0, Math.min(GOALS.length - 1, goalIndex))];
    }

    public int goalIndex() {
        return goalIndex;
    }

    static int computeGoal(ProgressionSavedData data, boolean ranchBuilt) {
        for (int i = 0; i < FLAGS.length; i++) {
            if (i == 0 && ranchBuilt) continue;
            if (!data.isFlagUnlocked(FLAGS[i])) return i;
        }
        return GOALS.length - 1;
    }

    /** A corral zone drawn with the zoning tool counts as the first facility too (read only). */
    static boolean ranchBuilt(ServerLevel level) {
        return !com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level).getZones().isEmpty();
    }

    /** Looks only at which buildings start in the Gordo's chunk: nothing of the land there is made for it. */
    private static boolean saberAtSprings(ServerLevel level) {
        BlockPos site = com.pryuan.mcslime.world.archipelago.PortalNetwork.NICHE_SABER.fallback();
        var building = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .getValue(com.pryuan.mcslime.McSlimeMod.id("story_pb_saber_spring"));
        if (building == null) return false;
        var start = level.getChunk(site.getX() >> 4, site.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS)
                .getStartForStructure(building);
        return start != null && start.isValid();
    }

    /** Recomputes the goal; on change marks the entity dirty and pushes it to clients. */
    public void refresh(ServerLevel level) {
        int g = computeGoal(ProgressionSavedData.get(level), ranchBuilt(level));
        if (g == SABER) {
            if (saberAtSprings == null) saberAtSprings = saberAtSprings(level);
            if (!saberAtSprings) g = GOALS.length;
        }
        if (g != goalIndex) {
            goalIndex = g;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GuideBeaconBlockEntity be) {
        if (level instanceof ServerLevel sl && (sl.getGameTime() + pos.asLong()) % 40L == 0L) be.refresh(sl);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("Goal", goalIndex);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        goalIndex = in.getIntOr("Goal", 0);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
