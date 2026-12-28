package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** The size and lean of a {@link RuinSlimeStatueBlock}: Scale is its width in blocks, Tilt how far it looks down, Roll how far it lies over to a side. */
public class RuinSlimeStatueBlockEntity extends BlockEntity {
    public static final float MIN_SCALE = 0.25F, MAX_SCALE = 18.0F;     // SR2's greatest, over the lava extractors, is 16.6 wide
    private float scale = 0.95F;
    private float tilt = 0.0F;
    private float roll = 0.0F;
    private boolean gold;

    public RuinSlimeStatueBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.RUIN_SLIME_STATUE.get(), pos, state);
    }

    public float getScale() { return scale; }
    public void setScale(float v) { scale = Mth.clamp(v, MIN_SCALE, MAX_SCALE); setChanged(); }
    /** Degrees it leans forward round its middle, -90..90 (SR2's heads high on a wall look down at the room). */
    public float getTilt() { return tilt; }
    public void setTilt(float v) { tilt = Mth.clamp(v, -90.0F, 90.0F); setChanged(); }

    /** Degrees it leans sideways round the way it looks, -90..90; above 0 its top goes to its own right. */
    public float getRoll() { return roll; }
    public void setRoll(float v) { roll = Mth.clamp(v, -90.0F, 90.0F); setChanged(); }

    /** Old gold instead of the ruins' grey stone: the ones in the Terrarium's gold room (SR2 objFieldsRuinSlimeStatue01_GoldWarmer). */
    public boolean isGold() { return gold; }
    public void setGold(boolean v) { gold = v; setChanged(); }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putFloat("Scale", scale);
        if (tilt != 0.0F) out.putFloat("Tilt", tilt);
        if (roll != 0.0F) out.putFloat("Roll", roll);
        if (gold) out.putBoolean("Gold", true);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        scale = Mth.clamp(in.getFloatOr("Scale", 0.95F), MIN_SCALE, MAX_SCALE);
        tilt = Mth.clamp(in.getFloatOr("Tilt", 0.0F), -90.0F, 90.0F);
        roll = Mth.clamp(in.getFloatOr("Roll", 0.0F), -90.0F, 90.0F);
        gold = in.getBooleanOr("Gold", false);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
