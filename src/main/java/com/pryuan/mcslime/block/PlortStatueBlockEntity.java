package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Stores required plort species, gate id, and required sibling parts for a {@link PlortStatueBlock}.
 */
public class PlortStatueBlockEntity extends BlockEntity {
    private String requiredSpecies = "pink";
    private String gateId = "gate:default";
    private String partId = "pink";
    private String requiredPartsCsv = "pink";

    public PlortStatueBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PLORT_STATUE.get(), pos, state);
    }

    public String getRequiredSpecies() { return requiredSpecies; }
    public String getGateId() { return gateId; }
    public String getPartId() { return partId; }

    public void configure(String requiredSpecies, String gateId, String partId, Set<String> requiredParts) {
        this.requiredSpecies = requiredSpecies == null ? "pink" : requiredSpecies.toLowerCase(Locale.ROOT);
        this.gateId = gateId == null ? "gate:default" : gateId;
        this.partId = partId == null ? this.requiredSpecies : partId;
        this.requiredPartsCsv = requiredParts == null || requiredParts.isEmpty()
                ? this.partId
                : String.join(",", requiredParts);
        setChanged();
    }

    public Set<String> getRequiredParts() {
        Set<String> out = new LinkedHashSet<>();
        for (String s : requiredPartsCsv.split(",")) {
            String trimmed = s.trim();
            if (!trimmed.isEmpty()) out.add(trimmed);
        }
        return out.isEmpty() ? Set.of(partId) : out;
    }

    public @Nullable Item expectedPlortItem() {
        try {
            SlimeSpecies sp = SlimeSpecies.valueOf(requiredSpecies.toUpperCase(Locale.ROOT));
            return McSlimeItems.getPlortItem(sp);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public boolean matchesPlort(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item expected = expectedPlortItem();
        return expected != null && stack.is(expected);
    }

    public boolean activate(ServerLevel sl) {
        BlockState state = getBlockState();
        if (state.hasProperty(PlortStatueBlock.ACTIVATED) && state.getValue(PlortStatueBlock.ACTIVATED)) {
            return false;
        }
        if (state.hasProperty(PlortStatueBlock.ACTIVATED)) {
            sl.setBlock(worldPosition, state.setValue(PlortStatueBlock.ACTIVATED, true), 3);
        }
        sl.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.25F);
        sl.sendParticles(ParticleTypes.END_ROD,
                worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5,
                16, 0.3, 0.35, 0.3, 0.05);
        LinkNodeManager.submitStatueCondition(sl, gateId, partId, getRequiredParts());
        setChanged();
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PlortStatueBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (state.hasProperty(PlortStatueBlock.ACTIVATED) && state.getValue(PlortStatueBlock.ACTIVATED)) return;
        if ((sl.getGameTime() + pos.asLong()) % 5L != 0L) return;

        // Accept plorts shot directly into the statue via Vacpack
        AABB scan = new AABB(pos).inflate(0.85D);
        List<ItemEntity> drops = sl.getEntitiesOfClass(ItemEntity.class, scan,
                e -> e.isAlive() && be.matchesPlort(e.getItem()));
        if (!drops.isEmpty()) {
            ItemEntity drop = drops.get(0);
            ItemStack stack = drop.getItem();
            stack.shrink(1);
            if (stack.isEmpty()) {
                drop.discard();
            } else {
                drop.setItem(stack);
            }
            be.activate(sl);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("RequiredSpecies", requiredSpecies);
        out.putString("GateId", gateId);
        out.putString("PartId", partId);
        out.putString("RequiredParts", requiredPartsCsv);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        requiredSpecies = in.getStringOr("RequiredSpecies", "pink");
        gateId = in.getStringOr("GateId", "gate:default");
        partId = in.getStringOr("PartId", requiredSpecies);
        requiredPartsCsv = in.getStringOr("RequiredParts", partId);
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
