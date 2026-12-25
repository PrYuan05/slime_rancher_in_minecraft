package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class GordoSnareBlockEntity extends BlockEntity {
    /** How long a baited snare waits before a Gordo turns up (2 minutes). */
    public static final int SPRING_TICKS = 2400;
    /** The Gordos a Novice snare can lure (the early SR2 ranch slimes). */
    public static final Set<SlimeSpecies> NOVICE_POOL = Set.of(SlimeSpecies.PINK, SlimeSpecies.TABBY, SlimeSpecies.ROCK,
            SlimeSpecies.PHOSPHOR, SlimeSpecies.COTTON, SlimeSpecies.HONEY, SlimeSpecies.PUDDLE, SlimeSpecies.BATTY,
            SlimeSpecies.FLUTTER, SlimeSpecies.ANGLER, SlimeSpecies.RINGTAIL);

    @Nullable private Item bait;
    private long baitedAt;

    public GordoSnareBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.GORDO_SNARE.get(), pos, state);
    }

    public @Nullable Item baitItem() { return bait; }
    public long baitedAt() { return baitedAt; }

    public int tier() {
        return getBlockState().getBlock() instanceof GordoSnareBlock b ? b.tier : 0;
    }

    /** Any SR2 slime food (fruit, veggie, nectar, ash) can bait a snare. */
    public static boolean isBait(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return SlimeFoodRegistry.getFoodCategory(key.getNamespace(), key.getPath()) != null;
    }

    public void bait(Item item, long now) {
        this.bait = item;
        this.baitedAt = now;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    void serverTick(ServerLevel level) {
        if (bait == null || level.getGameTime() - baitedAt < SPRING_TICKS) return;
        spring(level);
    }

    /** Picks the Gordo this snare lures with its bait (null = nothing eats it). */
    public static @Nullable SlimeSpecies pickGordo(int tier, Item baitItem, RandomSource random) {
        String path = BuiltInRegistries.ITEM.getKey(baitItem).getPath();
        if (tier >= 1 && "gilded_ginger".equals(path)) return SlimeSpecies.GOLD;   // SR2: Gilded Ginger lures the Gold Gordo
        SlimeDiet cat = SlimeFoodRegistry.getFoodCategory(McSlimeMod.MODID, path);
        if (cat == null) return null;
        List<SlimeSpecies> eaters = new ArrayList<>(), favourites = new ArrayList<>();
        for (SlimeSpecies sp : SlimeSpecies.values()) {
            if (sp.isRareWild() || !sp.hasPlort()) continue;
            if (!sp.getDiet().acceptsFoodCategory(cat)) continue;
            if (tier == 0 && !NOVICE_POOL.contains(sp)) continue;
            eaters.add(sp);
            if (sp.isFavoriteFood(path)) favourites.add(sp);
        }
        if (tier == 2 && !favourites.isEmpty()) return favourites.get(random.nextInt(favourites.size()));
        if (tier == 1 && !favourites.isEmpty() && random.nextInt(2) == 0) return favourites.get(random.nextInt(favourites.size()));
        if (eaters.isEmpty()) return null;
        return eaters.get(random.nextInt(eaters.size()));
    }

    /** The trap springs: a Gordo appears on top of it and the snare is used up. */
    public @Nullable GordoSlimeEntity spring(ServerLevel level) {
        SlimeSpecies sp = bait == null ? null : pickGordo(tier(), bait, level.getRandom());
        BlockPos pos = worldPosition;
        level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 30, 0.8, 0.6, 0.8, 0.05);
        if (sp == null) {   // nothing came: the bait is gone, the snare stays empty
            bait = null;
            level.setBlock(pos, getBlockState().setValue(GordoSnareBlock.BAITED, false), 3);
            setChanged();
            return null;
        }
        GordoSlimeEntity g = McSlimeEntities.GORDO_SLIME.get().create(level, EntitySpawnReason.TRIGGERED);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        if (g == null) return null;
        g.setSpecies(sp);
        g.setFedCount(0);
        g.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        level.addFreshEntity(g);
        level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.GORDO_SNARE_SPRING.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.GORDO_GULP.get(), SoundSource.NEUTRAL, 1.2F, 0.8F);
        return g;
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (bait != null) out.putString("Bait", BuiltInRegistries.ITEM.getKey(bait).toString());
        out.putLong("BaitedAt", baitedAt);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        String b = in.getStringOr("Bait", "");
        bait = b.isEmpty() ? null : BuiltInRegistries.ITEM.getValue(Identifier.parse(b));
        if (bait == net.minecraft.world.item.Items.AIR) bait = null;
        baitedAt = in.getLongOr("BaitedAt", 0L);
    }

    /** The players' games draw the food on the plate, so they are told which one it is. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
