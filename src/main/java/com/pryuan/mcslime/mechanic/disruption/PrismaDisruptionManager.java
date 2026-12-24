package com.pryuan.mcslime.mechanic.disruption;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.network.SyncDisruptionPayload;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.ranch.CoopSpace;
import com.pryuan.mcslime.registry.McSlimeDataComponents;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import com.pryuan.mcslime.vacpack.VacHotbar;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import com.google.common.annotations.VisibleForTesting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
    /**
     * Unstable things pop out of the pack one at a time, this far apart (20 to 40 s). Our numbers: the wiki only says
     * "irregularly", and the user's SR2 recording of 2026-12-20 shows three in about 100 s.
     */
    public static final int POP_MIN_TICKS = 400, POP_MAX_TICKS = 800;
    /** Most drops turned unstable in one tick, so a disruption starting over a big pile does not stall the game. */
    public static final int TURN_PER_TICK = 16;
    /** "You can't travel" is shown at most this often. */
    private static final long NOTICE_TICKS = 40L;

    private static final Map<UUID, Long> NEXT_POP = new HashMap<>();
    private static final Map<UUID, Long> LAST_NOTICE = new HashMap<>();
    private static final ArrayDeque<ItemEntity> TURNING = new ArrayDeque<>();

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
        stack.set(McSlimeDataComponents.UNSTABLE_EXPIRE_TICK.get(), expireTick);
        dress(stack);
    }

    /** Gives an unstable stack its look and name; those in worlds from before 2026-12-23 have only the time. */
    private static void dress(ItemStack stack) {
        if (stack.is(McSlimeItems.UNSTABLE_PRISMA_MATTER.get())) return;   // has its own
        Identifier model = Look.of(stack).model;
        if (model.equals(stack.get(DataComponents.ITEM_MODEL))) return;
        Component plain = stack.getPrototype().get(DataComponents.ITEM_NAME);
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.mcslime.unstable_name", plain != null ? plain : stack.getItemName()));
        stack.set(DataComponents.ITEM_MODEL, model);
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
     * Food taken from a plant at {@code pos}: unstable while a Prisma Disruption is on in that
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
            for (ServerPlayer sp : List.copyOf(level.players())) if (!sp.isSpectator()) popByItself(level, sp, now);
        }
        turnDroppedFood(level, now);
        UnstablePortals.tick(level);
        FlameBarrier.tick(level);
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
            removed += sweepInventory(level, sp, now);
            // Also sweep dropped unstable ItemEntities around each player
            AABB box = sp.getBoundingBox().inflate(48.0D);
            for (ItemEntity ie : level.getEntitiesOfClass(ItemEntity.class, box)) {
                if (isExpired(ie.getItem(), now)) {
                    removed += ie.getItem().getCount();
                    level.sendParticles(ParticleTypes.WITCH, ie.getX(), ie.getY() + 0.25, ie.getZ(), 8, 0.2, 0.2, 0.2, 0.03);
                    ItemStack rest = expired(ie.getItem());
                    if (rest.isEmpty()) ie.discard(); else ie.setItem(rest);
                } else if (isUnstable(ie.getItem())) {
                    dress(ie.getItem());
                }
            }
        }
        return removed;
    }

    /** One player's things: those whose time is up go, the others get their look if they lack it. */
    @VisibleForTesting
    public static int sweepInventory(ServerLevel level, ServerPlayer sp, long now) {
        int removed = 0;
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
            ItemStack st = sp.getInventory().getItem(i);
            if (isExpired(st, now)) {
                removed += st.getCount();
                sp.getInventory().setItem(i, expired(st));
                level.sendParticles(ParticleTypes.WITCH, sp.getX(), sp.getY() + 1.0, sp.getZ(), 10, 0.4, 0.4, 0.4, 0.04);
            } else if (isUnstable(st)) {
                dress(st);
            }
        }
        return removed;
    }

    // ------------------------------------------------------------------ food on the ground, chickens

    private static boolean isFood(ItemStack stack) {
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        SlimeDiet food = SlimeFoodRegistry.getFoodCategory(id.getNamespace(), id.getPath());
        return food != null && food != SlimeDiet.ASH;
    }

    /**
     * Food lying in the disrupted area turns unstable (Gigi: "you can find food on the ground that has become
     * unstable"), a few per tick. Food still on its plant only does when picked: nothing says SR2 turns that.
     */
    private static void turnDroppedFood(ServerLevel level, long now) {
        if (!LabyrinthDimension.isLabyrinth(level)) return;
        if (!ProgressionSavedData.get(level).isDisruptionActive()) {
            TURNING.clear();
            return;
        }
        if (now % 20L == 0L && TURNING.isEmpty()) {
            for (ServerPlayer sp : level.players()) queueDroppedFood(level, sp.getBoundingBox().inflate(48.0D));
        }
        turnQueuedFood(level, now);
    }

    @VisibleForTesting
    public static void queueDroppedFood(ServerLevel level, AABB box) {
        TURNING.addAll(level.getEntitiesOfClass(ItemEntity.class, box,
                e -> !isUnstable(e.getItem()) && isFood(e.getItem()) && isDisruptedAt(level, e.blockPosition())));
    }

    /** Turns up to {@link #TURN_PER_TICK} of the queued drops; returns how many. */
    @VisibleForTesting
    public static int turnQueuedFood(ServerLevel level, long now) {
        int turned = 0;
        while (turned < TURN_PER_TICK && !TURNING.isEmpty()) {
            ItemEntity e = TURNING.poll();
            if (e.isRemoved() || e.level() != level || isUnstable(e.getItem())) continue;
            ItemStack stack = e.getItem().copy();
            markUnstable(stack, now);
            e.setItem(stack);
            level.sendParticles(ParticleTypes.WITCH, e.getX(), e.getY() + 0.25, e.getZ(), 4, 0.15, 0.15, 0.15, 0.02);
            turned++;
        }
        return turned;
    }

    /**
     * Whether a chicken standing here turns unstable now. Chicks are no food, so they don't; chickens in a coop belong
     * to a ranch and don't either. One a player brought in does (nothing says SR2 spares those).
     */
    public static boolean turnsUnstable(ServerLevel level, SRChickenEntity chicken) {
        return !chicken.isBabyChickadoo() && isDisruptedAt(level, chicken.blockPosition())
                && CoopSpace.coopAt(level, chicken) == null;
    }

    // ------------------------------------------------------------------ carrying unstable things

    /** Unstable things anywhere on the player: every slot, the cursor, and inside bundles and boxes. */
    public static boolean carriesUnstable(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (holdsUnstable(player.getInventory().getItem(i))) return true;
        }
        return holdsUnstable(player.containerMenu.getCarried());
    }

    private static boolean holdsUnstable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (isUnstable(stack)) return true;
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && bundle.itemCopies().anyMatch(PrismaDisruptionManager::isUnstable)) return true;
        ItemContainerContents box = stack.get(DataComponents.CONTAINER);
        return box != null && box.nonEmptyItemCopyStream().anyMatch(PrismaDisruptionManager::isUnstable);
    }

    /**
     * SR2: warp technology does not work for anyone carrying unstable things. Every portal that sends players asks this
     * first; it tells them why. Respawning, commands, Stabilizing Gates and unstable portals don't ask.
     */
    public static boolean blocksTravel(ServerPlayer player) {
        if (!carriesUnstable(player)) {
            LAST_NOTICE.remove(player.getUUID());
            return false;
        }
        if (noticeDue(player, player.level().getGameTime())) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.unstable_no_travel"));
        }
        return true;
    }

    @VisibleForTesting
    public static boolean noticeDue(ServerPlayer player, long now) {
        Long last = LAST_NOTICE.get(player.getUUID());
        if (last != null && now >= last && now - last < NOTICE_TICKS) return false;
        LAST_NOTICE.put(player.getUUID(), now);
        return true;
    }

    /** SR2: unstable things pop out of the pack irregularly. Called once a second; true when one did. */
    public static boolean popByItself(ServerLevel level, ServerPlayer player, long now) {
        UUID id = player.getUUID();
        List<Integer> slots = unstableSlots(player);
        if (slots.isEmpty()) {
            NEXT_POP.remove(id);
            return false;
        }
        Long due = NEXT_POP.get(id);
        boolean stale = due == null || now - due > 200L || due - now > POP_MAX_TICKS;   // first one, or back after a while
        if (stale || now >= due) {
            if (!stale) {
                Vec3 way = popDirection(level, player);
                if (way == null) return false;   // over a drop or lava: it waits
                eject(level, player, slots, 1, way.scale(0.15D).add(0.0D, 0.2D, 0.0D));
            }
            NEXT_POP.put(id, now + POP_MIN_TICKS + level.getRandom().nextInt(POP_MAX_TICKS - POP_MIN_TICKS + 1));
            return !stale;
        }
        return false;
    }

    private static List<Integer> unstableSlots(ServerPlayer player) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (isUnstable(player.getInventory().getItem(i))) slots.add(i);
        }
        return slots;
    }

    /** A level way out with room and a floor for three blocks; none = straight down at the feet, or null if that is a drop or lava. */
    @Nullable
    private static Vec3 popDirection(ServerLevel level, Player player) {
        double start = level.getRandom().nextDouble() * Math.PI * 2.0;
        for (int i = 0; i < 8; i++) {
            Vec3 way = new Vec3(Math.cos(start + i * Math.PI / 4.0), 0.0, Math.sin(start + i * Math.PI / 4.0));
            boolean clear = true;
            for (int d = 1; d <= 3 && clear; d++) {
                Vec3 at = player.position().add(way.scale(d));
                clear = level.noCollision(AABB.ofSize(at.add(0.0D, 0.9D, 0.0D), 0.3D, 0.3D, 0.3D)) && landsSafely(level, at);
            }
            if (clear) return way;
        }
        return landsSafely(level, player.position()) ? Vec3.ZERO : null;
    }

    private static boolean landsSafely(ServerLevel level, Vec3 from) {
        BlockPos at = BlockPos.containing(from.x, from.y + 0.9D, from.z);
        for (int dy = 0; dy <= 5; dy++) {
            BlockPos p = at.below(dy);
            BlockState state = level.getBlockState(p);
            if (state.getFluidState().is(FluidTags.LAVA)) return false;
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level, p).isEmpty()) return true;
        }
        return false;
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
        return eject(level, player, unstableSlots(player), 1 + level.getRandom().nextInt(3), null);
    }

    /** Pops {@code toEject} things out of those slots at {@code motion}, or each its own way if null. The time they have left stays. */
    private static int eject(ServerLevel level, ServerPlayer player, List<Integer> unstableSlots, int toEject, @Nullable Vec3 motion) {
        if (unstableSlots.isEmpty()) return 0;
        RandomSource rng = level.getRandom();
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
            Vec3 speed = motion != null ? motion : new Vec3(Math.cos(angle) * 0.38, 0.26, Math.sin(angle) * 0.38);
            Vec3 from = player.position().add(0.0D, 0.9D, 0.0D);
            if (VacHotbar.isLocked(single)) {
                VacHotbar.release(level, from, single, speed);   // a chicken comes out as a chicken
            } else {
                ItemEntity drop = new ItemEntity(level, from.x, from.y, from.z, single);
                drop.setDeltaMovement(speed);
                drop.setPickUpDelay(30);
                level.addFreshEntity(drop);
            }
            ejected++;
        }
        if (ejected > 0) {
            player.getInventory().setChanged();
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
