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

    /** In order; the first goal whose flag is not unlocked yet is the current one. */
    public static final Goal[] GOALS = {
            new Goal("pink_gordo", 0x47C9B4, -216, -184, true),        // Rainbow: pink Gordo at the geyser ledge opens Ember
            new Goal("ember_vault", 0xF29A54, -1016, -1208, true),     // Ember: waterfall vault gate opens Powderfall
            new Goal("cotton_gordo", 0xF2A7D0, 232, 232, true),        // Rainbow: cotton Gordo opens Starlight
            new Goal("saber_summit", 0x9ED8F5, 8, -1720, true),        // Powderfall: aurora bridges at night, Saber summit
            new Goal("labyrinth", 0xA78BFA, 1544, 1576, true),         // Starlight rift into the Grey Labyrinth
            new Goal("done", 0xF6E7A8, 0, 0, false)
    };
    private static final String[] FLAGS = {
            "link:rf_pink_geyser", "gate:ev_waterfall_vault", "link:rf_cotton_portal", "link:pb_saber_return", "link:ss_flutter_rift"
    };

    private int goalIndex = 0;

    public GuideBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.GUIDE_BEACON.get(), pos, state);
    }

    public Goal goal() {
        return GOALS[Math.max(0, Math.min(GOALS.length - 1, goalIndex))];
    }

    public int goalIndex() {
        return goalIndex;
    }

    static int computeGoal(ProgressionSavedData data) {
        for (int i = 0; i < FLAGS.length; i++) {
            if (!data.isFlagUnlocked(FLAGS[i])) return i;
        }
        return GOALS.length - 1;
    }

    /** Recomputes the goal; on change marks the entity dirty and pushes it to clients. */
    public void refresh(ServerLevel level) {
        int g = computeGoal(ProgressionSavedData.get(level));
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
