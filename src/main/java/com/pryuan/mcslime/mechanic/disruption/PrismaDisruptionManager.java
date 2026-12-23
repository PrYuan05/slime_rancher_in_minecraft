package com.pryuan.mcslime.mechanic.disruption;

import net.minecraft.core.registries.BuiltInRegistries;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.network.SyncDisruptionPayload;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeDataComponents;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import com.google.common.annotations.VisibleForTesting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages the Grey Labyrinth Prisma Disruption cycle (IDLE 9600..14400 <-> ACTIVE 4800 ticks),
 * 100-tick bucketed unstable item expiration, 20-tick decay sweep, and damage-induced item ejection.
 */
public final class PrismaDisruptionManager {
    public static final int IDLE_MIN_TICKS = 9600;
    public static final int IDLE_MAX_TICKS = 14400;
    public static final int ACTIVE_DURATION_TICKS = 4800;
    public static final long UNSTABLE_LIFETIME_TICKS = 1200L;
    /** What happens when that time is up: true = the item is gone, false = it turns back into an ordinary one. */
    public static final boolean UNSTABLE_VANISHES = true;
    public static final long BUCKET_TICKS = 100L;

    public static final List<Identifier> ELIGIBLE_ZONES = List.of(
            RainbowIslandBiomes.LABYRINTH_IMPOSSIBLE_SKY.identifier(),
            RainbowIslandBiomes.LABYRINTH_WATERWORKS.identifier(),
            RainbowIslandBiomes.LABYRINTH_LAVA_DEPTHS.identifier(),
            RainbowIslandBiomes.LABYRINTH_DREAM_LAND.identifier(),
            RainbowIslandBiomes.LABYRINTH_TERRARIUM.identifier()
    );

    private PrismaDisruptionManager() {}

    /**
     * Rounds {@code gameTime + 1200} up to the next 100-tick boundary so unstable items
     * collected within the same 5-second window stack seamlessly.
     */
    public static long bucketedExpireTick(long gameTime) {
        return ((gameTime + UNSTABLE_LIFETIME_TICKS + (BUCKET_TICKS - 1L)) / BUCKET_TICKS) * BUCKET_TICKS;
    }

    public static Identifier pickNextZone(Identifier lastZone, RandomSource rng) {
        List<Identifier> candidates = new ArrayList<>();
        for (Identifier id : ELIGIBLE_ZONES) {
            if (!id.equals(lastZone)) candidates.add(id);
        }
        return candidates.get(rng.nextInt(candidates.size()));
    }

    public static void markUnstable(ItemStack stack, long gameTime) {
        setExpiry(stack, bucketedExpireTick(gameTime));
    }

    /**
     * The four looks of unstable things (SR2 has no more): one each for fruit, veggies, meat and plorts, whatever the
     * kind; the name still says which it is. Each is an item model, assets/mcslime/items/unstable_*.json.
     */
    public enum Look {
        FRUIT, VEGGIE, MEAT, PLORT;

        public final Identifier model = McSlimeMod.id("unstable_" + name().toLowerCase(java.util.Locale.ROOT));

        public static Look of(ItemStack stack) {
            Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id.getPath().endsWith("_plort")) return PLORT;
            SlimeDiet food = SlimeFoodRegistry.getFoodCategory(id.getNamespace(), id.getPath());
            if (food == SlimeDiet.VEGGIE) return VEGGIE;
            return food != null ? FRUIT : MEAT;   // nectar has no look of its own; what the registry does not know is chicken
        }
    }

    /** Marks a stack unstable until {@code expireTick}: it looks it and its name says so. */
    public static void setExpiry(ItemStack stack, long expireTick) {
        if (stack.isEmpty()) return;
        if (!isUnstable(stack)) {
            stack.set(DataComponents.ITEM_NAME, Component.translatable("item.mcslime.unstable_name", stack.getItemName()));
            stack.set(DataComponents.ITEM_MODEL, Look.of(stack).model);
        }
        stack.set(McSlimeDataComponents.UNSTABLE_EXPIRE_TICK.get(), expireTick);
    }

    /** The tick this stack pops out of existence, or null for an ordinary stack. */
    @Nullable
    public static Long expiryOf(ItemStack stack) {
        return stack.isEmpty() ? null : stack.get(McSlimeDataComponents.UNSTABLE_EXPIRE_TICK.get());
    }

    /** Takes the unstable mark (and its name and look) off again. */
    public static void clearUnstable(ItemStack stack) {
        if (!isUnstable(stack)) return;
        stack.remove(McSlimeDataComponents.UNSTABLE_EXPIRE_TICK.get());
        stack.set(DataComponents.ITEM_MODEL, stack.getPrototype().get(DataComponents.ITEM_MODEL));
        stack.set(DataComponents.ITEM_NAME, stack.getPrototype().get(DataComponents.ITEM_NAME));
    }

    /**
     * Food taken from a plant (or a chicken eaten) at {@code pos}: unstable while a Prisma Disruption is on in that
     * area of the Labyrinth (SR2: foods become unstable during a disruption). Returns the same stack.
     */
    public static ItemStack disrupted(Level level, BlockPos pos, ItemStack food) {
        if (level instanceof ServerLevel sl && isDisruptedAt(sl, pos)) markUnstable(food, sl.getGameTime());
        return food;
    }

    /** GameTests: a box that counts as disrupted (their level is not the Labyrinth). */
    @VisibleForTesting
    @Nullable
    public static AABB testZone;

    public static boolean isDisruptedAt(ServerLevel level, BlockPos pos) {
        if (testZone != null && testZone.contains(Vec3.atCenterOf(pos))) return true;
        return LabyrinthDimension.isLabyrinth(level)
                && level.getBiome(pos).unwrapKey().map(k -> isDisruptedLabyrinthBiome(level, k.identifier())).orElse(false);
    }

    public static boolean isUnstable(ItemStack stack) {
        return !stack.isEmpty() && stack.has(McSlimeDataComponents.UNSTABLE_EXPIRE_TICK.get());
    }

    public static boolean isExpired(ItemStack stack, long gameTime) {
        if (stack.isEmpty()) return false;
        Long expire = stack.get(McSlimeDataComponents.UNSTABLE_EXPIRE_TICK.get());
        return expire != null && gameTime >= expire;
    }

    public static void tickServer(ServerLevel level) {
        // Advance disruption state machine once per tick on Overworld
        if (level == level.getServer().overworld()) {
            advanceDisruptionCycle(level);
        }
        // Sweep expired unstable items every 20 ticks in any level with players
        long now = level.getGameTime();
        if (now % 20L == 0L) {
            sweepExpiredItems(level, now);
        }
        UnstablePortals.tick(level);
    }

    private static void advanceDisruptionCycle(ServerLevel overworld) {
        ProgressionSavedData data = ProgressionSavedData.get(overworld);
        if (data.isLabyrinthStabilized() && !data.isManualReplayDisruption()) {
            if (data.isDisruptionActive()) {
                data.setDisruptionState(false, ProgressionSavedData.NO_ZONE, IDLE_MIN_TICKS);
                SyncDisruptionPayload.broadcastToLabyrinth(overworld);
            }
            return;
        }
        if (!data.advanceDisruptionTimer(1)) {
            return;
        }
        RandomSource rng = overworld.getRandom();
        if (data.isDisruptionActive()) {
            int nextIdle = IDLE_MIN_TICKS + rng.nextInt(IDLE_MAX_TICKS - IDLE_MIN_TICKS + 1);
            data.setLastZoneId(data.getActiveZoneId());
            data.setDisruptionState(false, ProgressionSavedData.NO_ZONE, nextIdle);
        } else {
            Identifier nextZone = pickNextZone(data.getLastZoneId(), rng);
            data.setLastZoneId(nextZone);
            data.setDisruptionState(true, nextZone, ACTIVE_DURATION_TICKS);
        }
        SyncDisruptionPayload.broadcastToLabyrinth(overworld);
    }

    public static int sweepExpiredItems(ServerLevel level, long now) {
        int removed = 0;
        for (ServerPlayer sp : level.players()) {
            for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
                ItemStack st = sp.getInventory().getItem(i);
                if (isExpired(st, now)) {
                    removed += st.getCount();
                    sp.getInventory().setItem(i, expired(st));
                    level.sendParticles(ParticleTypes.WITCH, sp.getX(), sp.getY() + 1.0, sp.getZ(), 10, 0.4, 0.4, 0.4, 0.04);
                }
            }
            // Also sweep dropped unstable ItemEntities around each player
            AABB box = sp.getBoundingBox().inflate(48.0D);
            for (ItemEntity ie : level.getEntitiesOfClass(ItemEntity.class, box)) {
                if (isExpired(ie.getItem(), now)) {
                    removed += ie.getItem().getCount();
                    level.sendParticles(ParticleTypes.WITCH, ie.getX(), ie.getY() + 0.25, ie.getZ(), 8, 0.2, 0.2, 0.2, 0.03);
                    ItemStack rest = expired(ie.getItem());
                    if (rest.isEmpty()) ie.discard(); else ie.setItem(rest);
                }
            }
        }
        return removed;
    }

    /** What is left of an unstable stack whose time is up. */
    private static ItemStack expired(ItemStack stack) {
        if (UNSTABLE_VANISHES) return ItemStack.EMPTY;
        ItemStack plain = stack.copy();
        clearUnstable(plain);
        return plain;
    }

    /**
     * Ejects 1 to 3 unstable items horizontally with {@code pickupDelay=30} when a player takes damage.
     */
    public static int ejectUnstableOnDamage(ServerLevel level, ServerPlayer player) {
        List<Integer> unstableSlots = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (isUnstable(player.getInventory().getItem(i))) {
                unstableSlots.add(i);
            }
        }
        if (unstableSlots.isEmpty()) return 0;

        RandomSource rng = level.getRandom();
        int toEject = 1 + rng.nextInt(3); // 1..3 items
        int ejected = 0;
        while (ejected < toEject && !unstableSlots.isEmpty()) {
            int listIdx = rng.nextInt(unstableSlots.size());
            int slot = unstableSlots.get(listIdx);
            ItemStack st = player.getInventory().getItem(slot);
            if (st.isEmpty()) {
                unstableSlots.remove(listIdx);
                continue;
            }
            ItemStack single = st.split(1);
            if (st.isEmpty()) {
                player.getInventory().setItem(slot, ItemStack.EMPTY);
                unstableSlots.remove(listIdx);
            }
            double angle = rng.nextDouble() * Math.PI * 2.0;
            ItemEntity drop = new ItemEntity(level, player.getX(), player.getY() + 0.9, player.getZ(), single);
            drop.setDeltaMovement(Math.cos(angle) * 0.38, 0.26, Math.sin(angle) * 0.38);
            drop.setPickUpDelay(30);
            level.addFreshEntity(drop);
            ejected++;
        }
        if (ejected > 0) {
            level.playSound(null, player.blockPosition(), com.pryuan.mcslime.registry.McSlimeSounds.PRISMA_POP.get(), SoundSource.PLAYERS, 0.85F, 1.0F);
            level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 0.9, player.getZ(), 12, 0.35, 0.35, 0.35, 0.05);
        }
        return ejected;
    }

    public static boolean isDisruptedLabyrinthBiome(ServerLevel level, Identifier biomeId) {
        if (!LabyrinthDimension.isLabyrinth(level)) return false;
        ProgressionSavedData data = ProgressionSavedData.get(level);
        return data.isDisruptionActive() && data.getActiveZoneId().equals(biomeId);
    }
}
