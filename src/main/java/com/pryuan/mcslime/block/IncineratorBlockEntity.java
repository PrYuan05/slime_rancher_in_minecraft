package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class IncineratorBlockEntity extends BlockEntity {
    /** Ash made from one chicken (SR2 chickens burn into more ash than a single crop). */
    public static final int ASH_PER_CHICKEN = 2;

    /** Most ash the incinerator floor holds: 16 layers of 1. The floor shows it as ash layers rising over the embers. */
    public static final int MAX_ASH = 8;
    public static final int ASH_PER_LAYER = 1;

    private int ashStored;
    /** Floor cells a player dug out: the pile does not grow back there (cleared when the floor is empty again). */
    private final java.util.Set<Long> dug = new java.util.HashSet<>();

    public boolean isDug(BlockPos p) { return dug.contains(p.asLong()); }
    public void markDug(BlockPos p) { dug.add(p.asLong()); setChanged(); }

    public IncineratorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.INCINERATOR.get(), pos, state);
    }

    public int getAshStored() { return ashStored; }

    /** Whole ash layers (0..8) on the floor. */
    public int getAshLayers() { return Math.min(MAX_ASH, (ashStored + ASH_PER_LAYER - 1) / ASH_PER_LAYER); }

    /** Adds ash up to the maximum; returns how much was taken. */
    public int addAsh(int n) {
        int took = Math.max(0, Math.min(n, MAX_ASH - ashStored));
        if (took > 0) { ashStored += took; sync(); }
        return took;
    }

    public int takeAsh(int n) {
        int took = Math.max(0, Math.min(n, ashStored));
        if (took > 0) { ashStored -= took; if (ashStored == 0) dug.clear(); sync(); }
        return took;
    }

    private void sync() {
        setChanged();
        if (level instanceof ServerLevel sl) com.pryuan.mcslime.ranch.IncineratorSpace.syncAsh(sl, worldPosition);
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("AshStored", ashStored);
        out.store("Dug", com.mojang.serialization.Codec.LONG.listOf(), new java.util.ArrayList<>(dug));
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        ashStored = Math.min(MAX_ASH, in.getIntOr("AshStored", 0));   // saves from before the 16-layer rule held bigger amounts
        dug.clear();
        in.read("Dug", com.mojang.serialization.Codec.LONG.listOf()).ifPresent(dug::addAll);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Puts what fits on the floor of the incinerator at pos; returns the rest. */
    public static int store(ServerLevel level, BlockPos pos, int amount) {
        if (amount > 0 && level.getBlockEntity(pos) instanceof IncineratorBlockEntity be) amount -= be.addAsh(amount);
        return amount;
    }

    /**
     * Ash produced by burning one of this item: 1 each for SR2 fruit/veggies/meat, vanilla food and wooden things (logs, planks,
     * sticks, wooden tools...), 0 for everything else (it just burns away), -1 = fireproof (Ash itself).
     */
    public static int ashFor(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (McSlimeMod.MODID.equals(key.getNamespace())) {
            if (key.getPath().equals("ash")) return -1;
            if (key.getPath().endsWith("_plort")) return 0;
            SlimeDiet cat = SlimeFoodRegistry.getFoodCategory(key.getNamespace(), key.getPath());
            return cat == SlimeDiet.FRUIT || cat == SlimeDiet.VEGGIE || cat == SlimeDiet.MEAT ? 1 : 0;
        }
        return stack.has(net.minecraft.core.component.DataComponents.FOOD) || isWooden(stack) ? 1 : 0;
    }

    private static boolean isWooden(ItemStack stack) {
        if (stack.is(net.minecraft.tags.ItemTags.LOGS) || stack.is(net.minecraft.tags.ItemTags.PLANKS)
                || stack.is(net.minecraft.tags.ItemTags.WOODEN_SLABS) || stack.is(net.minecraft.tags.ItemTags.WOODEN_STAIRS)
                || stack.is(net.minecraft.tags.ItemTags.WOODEN_FENCES) || stack.is(net.minecraft.tags.ItemTags.WOODEN_DOORS)
                || stack.is(net.minecraft.tags.ItemTags.WOODEN_BUTTONS) || stack.is(net.minecraft.tags.ItemTags.WOODEN_PRESSURE_PLATES)
                || stack.is(net.minecraft.tags.ItemTags.WOODEN_TRAPDOORS) || stack.is(net.minecraft.tags.ItemTags.SIGNS)
                || stack.is(net.minecraft.tags.ItemTags.BOATS) || stack.is(net.minecraft.world.item.Items.STICK)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.startsWith("wooden_") || path.endsWith("_wood") || path.endsWith("_hyphae") || path.equals("bowl") || path.equals("barrel") || path.equals("chest");
    }

    public static void serverTick(ServerLevel level, BlockPos pos) {
        if ((level.getGameTime() + pos.asLong()) % 5 != 0) return;
        // keep the floor blocks in step with the store (older saves, chunks that were unloaded, a block broken by something else...)
        if (((level.getGameTime() + pos.asLong()) % 100) < 5) com.pryuan.mcslime.ranch.IncineratorSpace.syncAsh(level, pos);
        burnContents(level, pos);
        var zone = com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorZoneAt(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (zone != null) com.pryuan.mcslime.ranch.IncineratorSpace.tick(level, pos, zone);
    }

    /** Burns everything burnable sitting in the bowl right now. */
    public static void burnContents(ServerLevel level, BlockPos pos) {
        // anything touching the column (body + flame tube, ~3 blocks tall)
        AABB inside = new AABB(pos.getX() - 2.0, pos.getY() - 0.5, pos.getZ() - 2.0,
                pos.getX() + 3.0, pos.getY() + 4.5, pos.getZ() + 3.0);   // 5x5 around the column, so thrown items don't have to hit it dead on
        int ash = 0;
        boolean burned = false;
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, inside)) {
            int per = ashFor(it.getItem());
            if (per < 0 || BuiltInRegistries.ITEM.getKey(it.getItem().getItem()).getPath().equals("fire_plort")) continue;   // Fire plorts survive, as in the space
            ash += per * it.getItem().getCount();
            it.discard();
            burned = true;
        }
        for (SRChickenEntity c : level.getEntitiesOfClass(SRChickenEntity.class, inside)) {
            ash += ASH_PER_CHICKEN;
            c.discard();
            burned = true;
        }
        if (burned) {
            burnEffects(level, pos);
            if (ash > 0) outputAsh(level, pos, ash);
        }
    }

    public static void burnEffects(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.INCINERATOR_BURN.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, 12, 0.25, 0.2, 0.25, 0.03);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
    }

    /** Piles ash on the incinerator floor; leftovers pop out on top. */
    public static void outputAsh(ServerLevel level, BlockPos pos, int amount) {
        amount = store(level, pos, amount);   // 地板優先，滿了才進槽
        dropAsh(level, pos, amount);
    }

    /** Pops ash items out beside the incinerator. */
    public static void dropAsh(ServerLevel level, BlockPos pos, int amount) {
        while (amount > 0) {
            int n = Math.min(64, amount);
            amount -= n;
            double ang = level.getRandom().nextDouble() * Math.PI * 2;
            ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5 + Math.cos(ang) * 0.9, pos.getY() + 0.4,
                    pos.getZ() + 0.5 + Math.sin(ang) * 0.9, new ItemStack(McSlimeItems.ASH.get(), n));
            drop.setDeltaMovement(Math.cos(ang) * 0.12, 0.2, Math.sin(ang) * 0.12);
            drop.setPickUpDelay(10);
            level.addFreshEntity(drop);
        }
    }
}
