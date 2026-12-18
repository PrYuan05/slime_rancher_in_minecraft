package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Tracks Shadow Plort deposits for one of the 25 Grey Labyrinth Shadow Sundial treasure vault doors.
 */
public class ShadowSundialDoorBlockEntity extends BlockEntity {
    private String doorId = "sundial:door_1";
    private int requiredCount = 5;
    private int depositedCount = 0;
    /** True once this cell's count is the whole door's (it has been through {@link #depositShadowPlorts} since the door
     *  began to count as one); false for a cell saved before, whose count is only what was fed into it. */
    private boolean sharedCount = false;

    public ShadowSundialDoorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.SHADOW_SUNDIAL_DOOR.get(), pos, state);
    }

    public String getDoorId() { return doorId; }
    public int getRequiredCount() { return requiredCount; }
    public int getDepositedCount() { return depositedCount; }
    public boolean hasSharedCount() { return sharedCount; }

    /** A count as a save from before the shared count holds it: this cell's own plorts only (the GameTests use it). */
    public void setOwnCount(int count) {
        depositedCount = Math.max(0, Math.min(requiredCount, count));
        sharedCount = false;
        setChanged();
    }

    public void configure(String doorId, int requiredCount) {
        this.doorId = (doorId == null || doorId.isEmpty()) ? "sundial:door_1" : doorId;
        this.requiredCount = Math.max(1, requiredCount);
        setChanged();
    }

    public boolean depositShadowPlorts(ServerLevel level, int amount) {
        if (amount <= 0) return false;
        if (ProgressionSavedData.get(level).isFlagUnlocked(doorId)) {
            openDoor(level);
            return false;
        }
        // the whole door counts as one (user: 「改成整扇門共用一個計數」, as SR2): a picture door is many cells, and a
        // plort fed into any of them counts for all. What the door holds: the shared count (every shared cell holds
        // it) plus, the first time, what was fed into each cell of a save from before, when every cell counted alone
        List<ShadowSundialDoorBlockEntity> door = sameDoor(level);
        int shared = 0, own = 0;
        for (ShadowSundialDoorBlockEntity cell : door) {
            if (cell.sharedCount) shared = Math.max(shared, cell.depositedCount);
            else own += cell.depositedCount;
        }
        int now = Math.min(requiredCount, shared + own + amount);
        for (ShadowSundialDoorBlockEntity cell : door) {
            cell.depositedCount = now;
            cell.sharedCount = true;
            cell.setChanged();
        }
        level.playSound(null, worldPosition, com.pryuan.mcslime.registry.McSlimeSounds.SHADOW_DOOR_DEPOSIT.get(), SoundSource.BLOCKS, 0.9F, Math.min(2.0F, 0.9F + 0.08F * depositedCount));
        level.sendParticles(ParticleTypes.PORTAL,
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5,
                10, 0.3, 0.35, 0.3, 0.04);
        if (depositedCount >= requiredCount) {
            LinkNodeManager.unlock(level, doorId);
            openDoor(level);
        }
        setChanged();
        return true;
    }

    /** This cell and every door cell joined to it face to face that shares its door id (at most 64: a door, not a wall of them). */
    private List<ShadowSundialDoorBlockEntity> sameDoor(ServerLevel level) {
        List<ShadowSundialDoorBlockEntity> out = new java.util.ArrayList<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
        todo.add(worldPosition);
        seen.add(worldPosition);
        while (!todo.isEmpty() && out.size() < 64) {
            BlockPos at = todo.poll();
            if (!(level.getBlockEntity(at) instanceof ShadowSundialDoorBlockEntity cell) || !cell.doorId.equals(doorId)) continue;
            out.add(cell);
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                BlockPos next = at.relative(d);
                if (seen.add(next) && level.isLoaded(next)) todo.add(next);
            }
        }
        return out;
    }

    private void openDoor(ServerLevel level) {
        BlockState st = getBlockState();
        if (st.hasProperty(ShadowSundialDoorBlock.OPEN) && !st.getValue(ShadowSundialDoorBlock.OPEN)) {
            level.setBlock(worldPosition, st.setValue(ShadowSundialDoorBlock.OPEN, true), 3);
            level.playSound(null, worldPosition, com.pryuan.mcslime.registry.McSlimeSounds.SHADOW_DOOR_OPEN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ShadowSundialDoorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if ((sl.getGameTime() + pos.asLong()) % 5L != 0L) return;
        if (ProgressionSavedData.get(sl).isFlagUnlocked(be.doorId)) {
            be.openDoor(sl);
            return;
        }
        // Accept Shadow Plorts shot directly into the sundial door
        AABB scan = new AABB(pos).inflate(0.95D);
        List<ItemEntity> drops = sl.getEntitiesOfClass(ItemEntity.class, scan,
                e -> e.isAlive() && e.getItem().is(McSlimeItems.SHADOW_PLORT.get()));
        for (ItemEntity drop : drops) {
            int need = be.requiredCount - be.depositedCount;
            if (need <= 0) break;
            ItemStack st = drop.getItem();
            int take = Math.min(need, st.getCount());
            st.shrink(take);
            if (st.isEmpty()) drop.discard();
            else drop.setItem(st);
            be.depositShadowPlorts(sl, take);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("DoorId", doorId);
        out.putInt("RequiredCount", requiredCount);
        out.putInt("DepositedCount", depositedCount);
        out.putBoolean("SharedCount", sharedCount);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        doorId = in.getStringOr("DoorId", "sundial:door_1");
        requiredCount = in.getIntOr("RequiredCount", 5);
        depositedCount = in.getIntOr("DepositedCount", 0);
        sharedCount = in.getBooleanOr("SharedCount", false);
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
