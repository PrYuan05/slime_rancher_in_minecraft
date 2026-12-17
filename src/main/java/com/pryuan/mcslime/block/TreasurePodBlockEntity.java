package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Drives a Treasure Pod's opening, timed to SR2's {@code treasurepod_open} sound: the latch clicks at 0, the
 * mechanism whirs from about 1.4 s and the pod bursts at {@link #BURST_TICK} (3.1 s), when the loot comes out.
 * The server counts ticks for the particles and the burst; the client counts its own for
 * {@code TreasurePodRenderer}'s wobble-and-swell animation. Only ticks while the pod is {@link TreasurePodBlock#OPENING}.
 */
public class TreasurePodBlockEntity extends BlockEntity {
    /** The burst in SR2's open sound lands 3.1 s in. */
    public static final int BURST_TICK = 62;
    /** The whir / shaking starts about 1.4 s in. */
    public static final int RUMBLE_TICK = 28;

    /** Ticks since the pod started opening (-1 = not opening). */
    public int openTicks = -1;

    /**
     * A fixed reward instead of the tier's loot (SR2: a vault's blueprint pod), as an item id; empty = the usual loot.
     * Worldgen sets it from a {@code reward:<item id>} mech id (see {@link #REWARD_PREFIX}).
     */
    private String fixedReward = "";
    public static final String REWARD_PREFIX = "reward:";

    public TreasurePodBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.TREASURE_POD.get(), pos, state);
    }

    public String getFixedReward() { return fixedReward; }

    public void setFixedReward(String itemId) {
        this.fixedReward = itemId == null ? "" : itemId;
        setChanged();
    }

    /** The fixed reward as a stack, or empty when the pod gives its tier's loot (or the id names no item). */
    public net.minecraft.world.item.ItemStack fixedRewardStack() {
        if (fixedReward.isEmpty()) return net.minecraft.world.item.ItemStack.EMPTY;
        net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(fixedReward);
        if (id == null) return net.minecraft.world.item.ItemStack.EMPTY;
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id)
                .map(net.minecraft.world.item.ItemStack::new).orElse(net.minecraft.world.item.ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput out) {
        super.saveAdditional(out);
        if (!fixedReward.isEmpty()) out.putString("FixedReward", fixedReward);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput in) {
        super.loadAdditional(in);
        fixedReward = in.getStringOr("FixedReward", "");
    }

    public void clientTick() {
        openTicks = getBlockState().getValue(TreasurePodBlock.OPENING) ? openTicks + 1 : -1;
    }

    public void serverTick(ServerLevel level) {
        if (!getBlockState().getValue(TreasurePodBlock.OPENING)) {
            openTicks = -1;
            return;
        }
        openTicks++;
        BlockPos p = worldPosition;
        double x = p.getX() + 0.5, z = p.getZ() + 0.5;
        if (openTicks == 1) {   // latch: the lime lights flare
            level.sendParticles(McSlimeParticles.GLOW.get(), x, p.getY() + 1.1, z, 10, 0.25, 0.35, 0.25, 0.01);
        }
        if (openTicks >= RUMBLE_TICK && openTicks < BURST_TICK && openTicks % 4 == 0) {   // whir: sparks leak from the seams
            float k = (openTicks - RUMBLE_TICK) / (float) (BURST_TICK - RUMBLE_TICK);
            level.sendParticles(McSlimeParticles.SPARK.get(), x, p.getY() + 0.7, z, 1 + (int) (k * 4), 0.35, 0.45, 0.35, 0.02 + k * 0.04);
        }
        if (openTicks >= BURST_TICK && getBlockState().getBlock() instanceof TreasurePodBlock pod) {
            pod.burst(level, p, getBlockState());
        }
    }
}
