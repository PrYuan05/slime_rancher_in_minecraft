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

    public ShadowSundialDoorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.SHADOW_SUNDIAL_DOOR.get(), pos, state);
    }

    public String getDoorId() { return doorId; }
    public int getRequiredCount() { return requiredCount; }
    public int getDepositedCount() { return depositedCount; }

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
        depositedCount = Math.min(requiredCount, depositedCount + amount);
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
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        doorId = in.getStringOr("DoorId", "sundial:door_1");
        requiredCount = in.getIntOr("RequiredCount", 5);
        depositedCount = in.getIntOr("DepositedCount", 0);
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
