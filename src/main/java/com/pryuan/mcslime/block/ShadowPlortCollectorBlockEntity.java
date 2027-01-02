package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * An SR2 Shadow Plort collector (objLabyShadowPlortCollector): fed {@link #getRequiredCount()} Shadow Plorts it lights
 * its dial wedge by wedge, opens its flaps and gives its reward once, for the whole world (its id becomes a
 * progression flag). The reward is {@code "item:<id>*<count>"}, several joined by {@code ";"}.
 */
public class ShadowPlortCollectorBlockEntity extends BlockEntity {
    private String collectorId = "collector:unset";
    private int requiredCount = 10;
    private int depositedCount = 0;
    private String reward = "";

    public ShadowPlortCollectorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.SHADOW_PLORT_COLLECTOR.get(), pos, state);
    }

    public String getCollectorId() { return collectorId; }
    public int getRequiredCount() { return requiredCount; }
    public int getDepositedCount() { return depositedCount; }
    public String getReward() { return reward; }

    public void configure(String id, int requiredCount, String reward) {
        this.collectorId = id == null || id.isEmpty() ? "collector:unset" : id;
        this.requiredCount = Math.max(1, requiredCount);
        this.reward = reward == null ? "" : reward;
        setChanged();
    }

    /** The reward's stacks; an id the game does not know is left out (logged by the caller's test, not here). */
    public static List<ItemStack> rewardStacks(String reward) {
        List<ItemStack> out = new ArrayList<>();
        for (String part : reward.split(";")) {
            part = part.trim();
            if (!part.startsWith("item:")) continue;
            String body = part.substring(5);
            int n = 1, star = body.lastIndexOf('*');
            if (star > 0) {
                n = Integer.parseInt(body.substring(star + 1).trim());
                body = body.substring(0, star);
            }
            Identifier id = Identifier.tryParse(body.trim());
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) continue;
            Item item = BuiltInRegistries.ITEM.getValue(id);
            out.add(new ItemStack(item, n));
        }
        return out;
    }

    /** Takes up to {@code amount} plorts; returns how many it took. */
    public int deposit(ServerLevel level, int amount) {
        if (amount <= 0 || isClaimed(level)) return 0;
        int take = Math.min(amount, requiredCount - depositedCount);
        if (take <= 0) return 0;
        depositedCount += take;
        level.playSound(null, worldPosition, McSlimeSounds.SHADOW_DOOR_DEPOSIT.get(), SoundSource.BLOCKS, 0.9F,
                Math.min(2.0F, 0.9F + 1.1F * depositedCount / requiredCount));
        level.sendParticles(ParticleTypes.PORTAL, worldPosition.getX() + 0.5, worldPosition.getY() + 0.6,
                worldPosition.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.04);
        BlockState st = getBlockState();
        int fill = Math.min(ShadowPlortCollectorBlock.FULL, depositedCount * ShadowPlortCollectorBlock.FULL / requiredCount);
        if (st.getValue(ShadowPlortCollectorBlock.FILL) != fill)
            level.setBlock(worldPosition, st = st.setValue(ShadowPlortCollectorBlock.FILL, fill), 3);
        if (depositedCount >= requiredCount) complete(level, st);
        setChanged();
        return take;
    }

    private boolean isClaimed(ServerLevel level) {
        return getBlockState().getValue(ShadowPlortCollectorBlock.CLAIMED) || LinkNodeManager.isUnlocked(level, collectorId);
    }

    private void complete(ServerLevel level, BlockState st) {
        LinkNodeManager.unlock(level, collectorId);
        level.setBlock(worldPosition, st.setValue(ShadowPlortCollectorBlock.FILL, ShadowPlortCollectorBlock.FULL)
                .setValue(ShadowPlortCollectorBlock.CLAIMED, true), 3);
        level.playSound(null, worldPosition, McSlimeSounds.SHADOW_DOOR_OPEN.get(), SoundSource.BLOCKS, 1.0F, 1.1F);
        Direction f = st.getValue(ShadowPlortCollectorBlock.FACING);
        double x = worldPosition.getX() + 0.5 + f.getStepX() * 1.2, y = worldPosition.getY() - 0.2,
                z = worldPosition.getZ() + 0.5 + f.getStepZ() * 1.2;
        level.sendParticles(ParticleTypes.END_ROD, x, y + 0.5, z, 24, 0.4, 0.4, 0.4, 0.05);
        for (ItemStack stack : rewardStacks(reward)) {
            ItemEntity e = new ItemEntity(level, x, y, z, stack);
            e.setDeltaMovement(0, 0.2, 0);   // straight down at its foot: beyond that one step there may be a drop
            e.setDefaultPickUpDelay();
            e.setPermanentlyInvulnerable(true);   // some hang over lava, and a reward comes only once
            e.setUnlimitedLifetime();
            level.addFreshEntity(e);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ShadowPlortCollectorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if ((sl.getGameTime() + pos.asLong()) % 5L != 0L) return;
        if (be.isClaimed(sl)) {
            if (!state.getValue(ShadowPlortCollectorBlock.CLAIMED))
                sl.setBlock(pos, state.setValue(ShadowPlortCollectorBlock.CLAIMED, true).setValue(ShadowPlortCollectorBlock.FILL, ShadowPlortCollectorBlock.FULL), 3);
            return;
        }
        // Shadow Plorts shot into the collector (it fills its 3 x 3 x 3)
        AABB scan = new AABB(pos).inflate(1.6D);
        for (ItemEntity drop : sl.getEntitiesOfClass(ItemEntity.class, scan,
                e -> e.isAlive() && e.getItem().is(McSlimeItems.SHADOW_PLORT.get()))) {
            ItemStack st = drop.getItem();
            int took = be.deposit(sl, st.getCount());
            if (took <= 0) break;
            st.shrink(took);
            if (st.isEmpty()) drop.discard();
            else drop.setItem(st);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("CollectorId", collectorId);
        out.putInt("RequiredCount", requiredCount);
        out.putInt("DepositedCount", depositedCount);
        out.putString("Reward", reward);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        collectorId = in.getStringOr("CollectorId", "collector:unset");
        requiredCount = in.getIntOr("RequiredCount", 10);
        depositedCount = in.getIntOr("DepositedCount", 0);
        reward = in.getStringOr("Reward", "");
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
