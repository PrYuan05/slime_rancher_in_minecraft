package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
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
    /** How much bigger than a gate statue this one is drawn (L6's avenue statues): 1 for a gate statue. */
    private float scale = 1.0F;
    /** How far the statue is drawn forward along its facing, in blocks (the Lava arrival cave's pouring statue). */
    private float shift = 0.0F;
    /** Whether lava pours from its mouth: drips of lava there (PlortStatueBlock.animateTick). */
    private boolean pours = false;
    /** Ticks until the door's completion jingle plays, after the last statue's note (0: none pending). Not saved. */
    private int jingleIn;
    /** How far away a player looking at the statue is told which plort it wants. */
    private static final double HINT_RANGE = 7.0D;
    /** The feeding notes, in semitones above the first: each statue fed toward one door sings the next note up. */
    private static final int[] NOTE_STEPS = {0, 4, 7, 12, 16, 19};

    public PlortStatueBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PLORT_STATUE.get(), pos, state);
    }

    public String getRequiredSpecies() { return requiredSpecies; }
    public String getGateId() { return gateId; }
    public String getPartId() { return partId; }
    public float getScale() { return scale; }
    public void setScale(float scale) { this.scale = Math.max(0.25F, Math.min(scale, 6.0F)); setChanged(); }
    public float getShift() { return shift; }
    public void setShift(float shift) { this.shift = Math.max(-1.0F, Math.min(shift, 1.0F)); setChanged(); }
    public boolean pours() { return pours; }
    public void setPours(boolean pours) { this.pours = pours; setChanged(); }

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
        sl.sendParticles(ParticleTypes.END_ROD,
                worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5,
                16, 0.3, 0.35, 0.3, 0.05);
        LinkNodeManager.submitStatueCondition(sl, gateId, partId, getRequiredParts());
        // the note rises with each statue of the door that has been fed; the last one is followed by the jingle
        ProgressionSavedData data = ProgressionSavedData.get(sl);
        int fed = Math.max(1, data.getGateParts(gateId).size());
        float pitch = (float) Math.pow(2.0D, NOTE_STEPS[Math.min(fed, NOTE_STEPS.length) - 1] / 12.0D);
        sl.playSound(null, worldPosition, McSlimeSounds.PLORT_STATUE_FEED.get(), SoundSource.BLOCKS, 1.2F, pitch);
        if (data.isFlagUnlocked(gateId)) jingleIn = 14;
        setChanged();
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PlortStatueBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (be.jingleIn > 0 && --be.jingleIn == 0) {
            sl.playSound(null, pos, McSlimeSounds.PLORT_STATUE_COMPLETE.get(), SoundSource.BLOCKS, 2.0F, 1.0F);
        }
        boolean fed = state.hasProperty(PlortStatueBlock.ACTIVATED) && state.getValue(PlortStatueBlock.ACTIVATED);
        if ((sl.getGameTime() + pos.asLong()) % 20L == 0L) be.hintLookers(sl, state, fed);
        if (fed) return;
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

    /**
     * The feeding hint: a player looking at the statue from nearby is told on the action bar which plort it wants and,
     * for a door held by several statues, how many are fed; an unfed statue also breathes a few motes from its mouth.
     */
    private void hintLookers(ServerLevel sl, BlockState state, boolean fed) {
        Item plort = expectedPlortItem();
        if (plort == null) return;
        Set<String> required = getRequiredParts();
        boolean anyNear = false;
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator() || p.isFakePlayer() || p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(worldPosition)) > HINT_RANGE * HINT_RANGE) continue;
            anyNear = true;
            HitResult hit = p.pick(HINT_RANGE, 1.0F, false);
            if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK || !bh.getBlockPos().equals(worldPosition)) continue;
            int done = ProgressionSavedData.get(sl).getGateParts(gateId).size();
            Component msg;
            if (fed) {
                if (required.size() <= 1 || done >= required.size()) continue;
                msg = Component.translatable("message.mcslime.plort_statue_waiting", done, required.size());
            } else if (required.size() > 1) {
                msg = Component.translatable("message.mcslime.plort_statue_feed_progress", new ItemStack(plort).getHoverName(), done, required.size());
            } else {
                msg = Component.translatable("message.mcslime.plort_statue_feed", new ItemStack(plort).getHoverName());
            }
            p.sendOverlayMessage(msg);
        }
        if (anyNear && !fed) {
            Direction f = state.hasProperty(PlortStatueBlock.FACING) ? state.getValue(PlortStatueBlock.FACING) : Direction.NORTH;
            sl.sendParticles(ParticleTypes.WAX_ON,
                    worldPosition.getX() + 0.5 + f.getStepX() * 0.55, worldPosition.getY() + 0.45, worldPosition.getZ() + 0.5 + f.getStepZ() * 0.55,
                    2, 0.12, 0.08, 0.12, 0.0);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("RequiredSpecies", requiredSpecies);
        out.putString("GateId", gateId);
        out.putString("PartId", partId);
        out.putString("RequiredParts", requiredPartsCsv);
        if (scale != 1.0F) out.putFloat("Scale", scale);
        if (shift != 0.0F) out.putFloat("Shift", shift);
        if (pours) out.putBoolean("Pours", true);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        requiredSpecies = in.getStringOr("RequiredSpecies", "pink");
        gateId = in.getStringOr("GateId", "gate:default");
        partId = in.getStringOr("PartId", requiredSpecies);
        requiredPartsCsv = in.getStringOr("RequiredParts", partId);
        scale = in.getFloatOr("Scale", 1.0F);
        shift = in.getFloatOr("Shift", 0.0F);
        pours = in.getBooleanOr("Pours", false);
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
