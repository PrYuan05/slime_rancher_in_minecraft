package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.ranch.RanchZoneTier;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeParticles;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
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
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Create-inspired dynamically resizable & tier-upgradeable Ranch Device BlockEntity!
 * Supports:
 * - SPRINKLER: hydrates farmland, boosts crop/hanging-fruit growth, Lv.3 gently harvests ripe hanging fruits
 * - AIR_NET: contains bouncing/flying slimes below the top of the selected zone (players walk freely!)
 * - PLORT_COLLECTOR: vacuums plorts in zone into a vanilla-hopper-compatible Container
 * - AUTO_FEEDER: dispenses SR2 food into zone (Lv.3 smart mode only feeds when a slime is hungry!)
 * - MUSIC_BOX: calms slime agitation in zone (Lv.2+ also gently raises friendship!)
 * - SOLAR_SHIELD: shields slimes in zone from sky sunlight
 */
public class DynamicZoneBlockEntity extends BlockEntity implements Container {
    public enum DeviceKind {
        SPRINKLER,
        AIR_NET,
        PLORT_COLLECTOR,
        AUTO_FEEDER,
        MUSIC_BOX,
        SOLAR_SHIELD,
        SCARECROW,
        HARVESTER
    }

    public record DisplayEntry(ItemStack icon, int count) {}

    public static final int ACTION_NONE = 0;
    public static final int ACTION_FEED = 1;
    public static final int ACTION_COLLECT = 2;

    private RanchZoneTier tier = RanchZoneTier.TIER_1;
    private int radiusX = 2;
    /** Auto-Feeder hanging outside a corral post: where its food should land (inside the corral), in 1/16 blocks. */
    private boolean hasFeedTarget = false;
    private int feedTargetX16, feedTargetZ16;
    private int radiusZ = 2;
    private int zoneHeight = 5;
    private final NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    private int tickCounter = 0;
    private long lastActionTick = 0L;
    private int lastActionKind = ACTION_NONE;
    /** Music Box: game time the current play of musicbox_full.ogg started (synced so the speakers pump on its beats). */
    private long musicStartTick = NO_MUSIC;
    public static final long NO_MUSIC = Long.MIN_VALUE;
    /** Length of sounds/ranch/musicbox_full.ogg (138.06 s) in ticks, rounded up: the next play starts only after this. */
    public static final int MUSIC_LENGTH_TICKS = 2762;

    public DynamicZoneBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.DYNAMIC_ZONE_DEVICE.get(), pos, state);
    }

    public DeviceKind getDeviceKind() {
        if (getBlockState().getBlock() instanceof DynamicZoneBlock dzb) {
            return dzb.getDeviceKind();
        }
        return DeviceKind.SPRINKLER;
    }

    public RanchZoneTier getTier() { return tier; }
    public int getRadiusX() { return radiusX; }
    public int getRadiusZ() { return radiusZ; }
    public int getZoneHeight() { return zoneHeight; }
    public long getLastActionTick() { return lastActionTick; }
    public int getLastActionKind() { return lastActionKind; }
    public long getMusicStartTick() { return musicStartTick; }

    /**
     * A Plort Collector holds 2 plort types at every tier, one per capsule (user 2026-12-09: 「一處只能蒐集兩種」);
     * more types take another collector on another corner. The tier raises its storage (9 / 18 / 27 stacks).
     */
    public int getMaxPlortTypes() {
        return maxPlortTypesForTier(tier);
    }

    public static int maxPlortTypesForTier(RanchZoneTier tier) {
        return 2;
    }

    /** Aggregated distinct (item, totalCount) list for live 3D rendering on Auto-Feeder & Plort Collector faces. */
    public List<DisplayEntry> getDisplayEntries() {
        Map<Item, Integer> totals = new LinkedHashMap<>();
        int limit = getContainerSize();
        for (int i = 0; i < limit; i++) {
            ItemStack st = items.get(i);
            if (!st.isEmpty()) {
                totals.merge(st.getItem(), st.getCount(), Integer::sum);
            }
        }
        List<DisplayEntry> out = new ArrayList<>();
        for (var e : totals.entrySet()) {
            out.add(new DisplayEntry(new ItemStack(e.getKey()), e.getValue()));
        }
        return out;
    }

    public void syncToClients() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean upgradeTier() {
        if (tier == RanchZoneTier.TIER_3) return false;
        this.tier = tier.next();
        this.radiusX = tier.getMaxRadius();
        this.radiusZ = tier.getMaxRadius();
        this.zoneHeight = 4 + tier.getLevel() * 2;
        if (level != null && !level.isClientSide()) {
            DynamicZoneBlock.syncTowerTier(level, worldPosition, this.tier.getLevel());
        }
        syncToClients();
        return true;
    }

    public void cycleRadius() {
        int next = radiusX + 1;
        if (next > tier.getMaxRadius()) next = 1;
        this.radiusX = next;
        this.radiusZ = next;
        setChanged();
    }

    public void setZoneRadii(int rx, int rz) {
        this.radiusX = tier.clampRadius(rx);
        this.radiusZ = tier.clampRadius(rz);
        setChanged();
    }

    public AABB getActiveZoneBox() {
        AABB base = new AABB(
                worldPosition.getX() - radiusX,
                worldPosition.getY() - 1,
                worldPosition.getZ() - radiusZ,
                worldPosition.getX() + radiusX + 1,
                worldPosition.getY() + zoneHeight,
                worldPosition.getZ() + radiusZ + 1
        );
        // When mounted on (or inside) a CorralZone, always cover the ENTIRE corral regardless of post corner position!
        if (level instanceof ServerLevel serverLevel) {
            double bx = worldPosition.getX() + 0.5;
            double bz = worldPosition.getZ() + 0.5;
            for (var zone : com.pryuan.mcslime.ranch.CorralZoneSavedData.get(serverLevel).getZones()) {
                if (Math.abs(worldPosition.getY() - zone.baseY()) > 8) continue;
                boolean near = com.pryuan.mcslime.ranch.CorralZoneSavedData.isInsideHorizontally(zone, bx, bz)
                        || com.pryuan.mcslime.ranch.CorralZoneSavedData.distanceToWall(zone, bx, bz) <= 2.5;
                if (!near) continue;
                double minX = 1e9, maxX = -1e9, minZ = 1e9, maxZ = -1e9;
                for (var pt : com.pryuan.mcslime.ranch.CorralZoneSavedData.postPoints(zone)) {
                    minX = Math.min(minX, pt.x());
                    maxX = Math.max(maxX, pt.x());
                    minZ = Math.min(minZ, pt.z());
                    maxZ = Math.max(maxZ, pt.z());
                }
                if (minX < maxX && minZ < maxZ) {
                    AABB corralBox = new AABB(
                            minX - 1.0, Math.min(worldPosition.getY(), zone.baseY()) - 2.0, minZ - 1.0,
                            maxX + 1.0, Math.max(worldPosition.getY() + zoneHeight, zone.baseY() + zone.wallHeight() + 2.0), maxZ + 1.0
                    );
                    base = base.minmax(corralBox);
                }
            }
            for (var garden : com.pryuan.mcslime.ranch.GardenPlotSavedData.get(serverLevel).getGardens()) {
                BlockPos c = garden.center();
                if (Math.abs(worldPosition.getX() - c.getX()) <= 5
                        && Math.abs(worldPosition.getZ() - c.getZ()) <= 5
                        && Math.abs(worldPosition.getY() - c.getY()) <= 3) {
                    AABB gardenBox = new AABB(
                            c.getX() - 4.0, c.getY() - 1.0, c.getZ() - 4.0,
                            c.getX() + 5.0, c.getY() + Math.max(zoneHeight, 6), c.getZ() + 5.0
                    );
                    base = base.minmax(gardenBox);
                }
            }
        }
        return base;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DynamicZoneBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.tickCounter++;
        if (be.tickCounter == 1 && state.hasProperty(DynamicZoneBlock.TIER) && state.getValue(DynamicZoneBlock.TIER) != be.tier.getLevel()) {
            DynamicZoneBlock.syncTowerTier(serverLevel, pos, be.tier.getLevel());
        }
        switch (be.getDeviceKind()) {
            case SPRINKLER -> be.tickSprinkler(serverLevel);
            case AIR_NET -> be.tickAirNet(serverLevel);
            case PLORT_COLLECTOR -> be.tickPlortCollector(serverLevel);
            case AUTO_FEEDER -> be.tickAutoFeeder(serverLevel);
            case MUSIC_BOX -> be.tickMusicBox(serverLevel);
            case SOLAR_SHIELD -> be.tickSolarShield(serverLevel);
            case SCARECROW -> be.tickScarecrow(serverLevel);
            case HARVESTER -> be.tickHarvester(serverLevel);
        }
    }

    private void tickSprinkler(ServerLevel level) {
        int interval = Math.max(20, (int) (80 / tier.getEfficiencyMultiplier()));
        if (tickCounter % interval != 0) return;

        AABB box = getActiveZoneBox();
        int minX = (int) Math.floor(box.minX), maxX = (int) Math.floor(box.maxX - 0.01);
        int minY = (int) Math.floor(box.minY), maxY = (int) Math.floor(box.maxY - 0.01);
        int minZ = (int) Math.floor(box.minZ), maxZ = (int) Math.floor(box.maxZ - 0.01);
        for (int bx = minX; bx <= maxX; bx++) {
            for (int bz = minZ; bz <= maxZ; bz++) {
                for (int by = minY; by <= maxY; by++) {
                    BlockPos p = new BlockPos(bx, by, bz);
                    BlockState st = level.getBlockState(p);
                    if (st.is(Blocks.FARMLAND) && st.getValue(FarmlandBlock.MOISTURE) < 7) {
                        level.setBlock(p, st.setValue(FarmlandBlock.MOISTURE, 7), 2);
                    } else if (st.getBlock() instanceof SlimeCropBlock && st.getValue(SlimeCropBlock.AGE) < SlimeCropBlock.MAX_AGE) {
                        if (level.getRandom().nextFloat() < 0.25F * tier.getEfficiencyMultiplier()) {
                            level.setBlock(p, st.setValue(SlimeCropBlock.AGE, st.getValue(SlimeCropBlock.AGE) + 1), 2);
                        }
                    } else if (st.getBlock() instanceof HangingFruitBlock fruit) {
                        if (!fruit.isRipe(st) && level.getRandom().nextFloat() < 0.20F * tier.getEfficiencyMultiplier()) {
                            level.setBlock(p, st.setValue(HangingFruitBlock.AGE, st.getValue(HangingFruitBlock.AGE) + 1), 2);
                        } else if (fruit.isRipe(st) && tier == RanchZoneTier.TIER_3) {
                            // Tier 3 Sprinkler gently shakes ripe hanging fruits loose!
                            ItemEntity drop = new ItemEntity(level, p.getX() + 0.5, p.getY() + 0.2, p.getZ() + 0.5, new ItemStack(fruit.getFruitItem()));
                            level.addFreshEntity(drop);
                            level.setBlock(p, st.setValue(HangingFruitBlock.AGE, 0), 3);
                        }
                    } else if (st.getBlock() instanceof FruitingLeavesBlock leaves) {
                        int age = st.getValue(FruitingLeavesBlock.AGE);
                        if (age < FruitingLeavesBlock.MAX_AGE && leaves.canCarryFruit(level, p) && level.getRandom().nextFloat() < 0.20F * tier.getEfficiencyMultiplier()) {
                            level.setBlock(p, st.setValue(FruitingLeavesBlock.AGE, age + 1), 2);
                        } else if (age >= FruitingLeavesBlock.MAX_AGE && tier == RanchZoneTier.TIER_3 && level.getRandom().nextFloat() < 0.35F) {
                            ItemEntity drop = new ItemEntity(level, p.getX() + 0.5, p.getY() - 0.2, p.getZ() + 0.5, new ItemStack(leaves.getFruitItem()));
                            level.addFreshEntity(drop);
                            level.setBlock(p, st.setValue(FruitingLeavesBlock.AGE, 0), 3);
                        }
                    }
                }
            }
        }
        sprayFromNozzles(level);
        level.sendParticles(ParticleTypes.SPLASH, box.getCenter().x, box.minY + 1.15, box.getCenter().z,
                8, 2.2, 0.2, 2.2, 0.04);
        level.playSound(null, worldPosition, com.pryuan.mcslime.registry.McSlimeSounds.RANCH_SPRINKLER.get(),
                SoundSource.BLOCKS, 0.45F, 0.95F + level.getRandom().nextFloat() * 0.1F);
    }

    /**
     * Water out of the garden sprinkler's nozzles (model sprinkler*.json, facing south: the spray head at (5, 11, 5) px
     * sprays inward over both rails, Lv.2 adds the nozzle on pipe A at (-2, 2.5, -8) spraying -x, Lv.3 the one on pipe B
     * at (-8, 2.5, -2) spraying -z). Model x maps to FACING.getCounterClockWise(), model z to FACING.
     */
    private void sprayFromNozzles(ServerLevel level) {
        net.minecraft.core.Direction f = getBlockState().hasProperty(DynamicZoneBlock.FACING) ? getBlockState().getValue(DynamicZoneBlock.FACING) : net.minecraft.core.Direction.SOUTH;
        net.minecraft.core.Direction r = f.getCounterClockWise();
        double[][] nozzles = {{5, 11, 5, -1, -1}, {-2, 2.5, -8, -1, 0}, {-8, 2.5, -2, 0, -1}};   // x, y, z, dir x, dir z
        for (int i = 0; i < Math.min(tier.getLevel(), nozzles.length); i++) {
            double[] n = nozzles[i];
            double lx = (n[0] - 8) / 16.0, lz = (n[2] - 8) / 16.0;
            double wx = worldPosition.getX() + 0.5 + lx * r.getStepX() + lz * f.getStepX();
            double wz = worldPosition.getZ() + 0.5 + lx * r.getStepZ() + lz * f.getStepZ();
            double dx = n[3] * r.getStepX() + n[4] * f.getStepX(), dz = n[3] * r.getStepZ() + n[4] * f.getStepZ();
            double len = Math.max(1e-6, Math.hypot(dx, dz));
            dx /= len; dz /= len;
            for (int k = 0; k < 14; k++) {   // count 0: the offsets are the particle's velocity
                double spread = (level.getRandom().nextDouble() - 0.5) * 0.5;
                double sp = 0.22 + level.getRandom().nextDouble() * 0.18;
                level.sendParticles(McSlimeParticles.WATER_SPRAY.get(), wx, worldPosition.getY() + n[1] / 16.0, wz, 0,
                        (dx - dz * spread) * sp, 0.18 + level.getRandom().nextDouble() * 0.1, (dz + dx * spread) * sp, 1.0);
            }
        }
    }

    private void tickAirNet(ServerLevel level) {
        if (tickCounter % 3 != 0) return;
        AABB zone = getActiveZoneBox();
        double ceilingY = zone.maxY - 0.6;
        for (BaseSlimeEntity slime : level.getEntitiesOfClass(BaseSlimeEntity.class, zone)) {
            if (slime.getY() >= ceilingY && slime.getDeltaMovement().y > 0) {
                Vec3 vel = slime.getDeltaMovement();
                slime.setDeltaMovement(vel.x * 0.5, -0.35D, vel.z * 0.5);
                if (tier == RanchZoneTier.TIER_3) {
                    slime.calmDown(5);
                }
                level.sendParticles(ParticleTypes.END_ROD, slime.getX(), ceilingY, slime.getZ(), 4, 0.2, 0.05, 0.2, 0.01);
            }
        }
    }

    private void tickPlortCollector(ServerLevel level) {
        if (tickCounter % 15 != 0) return;
        AABB zone = getActiveZoneBox();
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, zone);
        boolean collectedAny = false;
        Vec3 intake = new Vec3(worldPosition.getX() + 0.5, worldPosition.getY() + 1.5, worldPosition.getZ() + 0.5);
        for (ItemEntity drop : drops) {
            ItemStack st = drop.getItem();
            Identifier key = BuiltInRegistries.ITEM.getKey(st.getItem());
            if ("mcslime".equals(key.getNamespace()) && key.getPath().endsWith("_plort")) {
                if (insertPlortIntoCollector(st)) {
                    Vec3 from = drop.position().add(0.0, 0.25, 0.0);
                    for (int s = 0; s < 6; s++) {
                        double t = s / 5.0;
                        Vec3 p = from.lerp(intake, t);
                        Vec3 d = intake.subtract(p).scale(0.35);
                        level.sendParticles(McSlimeParticles.VAC_SWIRL.get(), p.x, p.y, p.z, 0, d.x, d.y, d.z, 1.0);
                    }
                    level.sendParticles(McSlimeParticles.GLOW.get(), intake.x, intake.y, intake.z, 3, 0.2, 0.2, 0.2, 0.02);
                    if (st.isEmpty()) drop.discard();
                    collectedAny = true;
                }
            }
        }
        if (collectedAny) {
            this.lastActionTick = level.getGameTime();
            this.lastActionKind = ACTION_COLLECT;
            level.playSound(null, worldPosition, com.pryuan.mcslime.registry.McSlimeSounds.PLORT_COLLECTOR_SUCK.get(),
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 1.0F);
            syncToClients();
        }
    }

    public void setFeedTarget(double x, double z) {
        this.hasFeedTarget = true;
        this.feedTargetX16 = (int) Math.round(x * 16);
        this.feedTargetZ16 = (int) Math.round(z * 16);
        setChanged();
    }

    /** Horizontal distance an item thrown at speed 1 covers before falling {@code drop} blocks (vy0 up; item physics). */
    private static double throwReach(double vy0, double drop) {
        double y = 0, vy = vy0, reach = 0, f = 1;
        for (int t = 0; t < 200; t++) {
            vy -= 0.04;
            y += vy;
            reach += f;
            vy *= 0.98;
            f *= 0.98;
            if (y <= -drop) break;
        }
        return reach;
    }

    private void tickAutoFeeder(ServerLevel level) {
        int interval = switch (tier) {
            case TIER_1 -> 200;
            case TIER_2 -> 120;
            case TIER_3 -> 80;
        };
        if (tickCounter % interval != 0) return;
        AABB zone = getActiveZoneBox();

        // Tier 3 Smart Feeding: only dispense when at least one slime in zone is hungry!
        if (tier == RanchZoneTier.TIER_3) {
            boolean anyHungry = level.getEntitiesOfClass(BaseSlimeEntity.class, zone).stream()
                    .anyMatch(BaseSlimeEntity::isHungry);
            if (!anyHungry) return;
        }

        int slotLimit = Math.min(items.size(), tier.getStorageSlots());
        for (int i = 0; i < slotLimit; i++) {
            ItemStack st = items.get(i);
            if (st.isEmpty()) continue;
            Identifier key = BuiltInRegistries.ITEM.getKey(st.getItem());
            if (SlimeFoodRegistry.getFoodCategory(key.getNamespace(), key.getPath()) != null) {
                ItemStack dispensed = st.split(1);
                // The SR2-style feeder hangs OUTSIDE a corral post facing away from the corral: launch the food out of
                // the top of its back, over the fence, into the corral (lands about 2.5 to 4.5 blocks in).
                double[] out = com.pryuan.mcslime.block.DynamicZoneBlock.outward(getBlockState());   // diagonal on a corner
                double bkx = -out[0], bkz = -out[1];
                double sx = worldPosition.getX() + 0.5 + bkx * 0.6, sz = worldPosition.getZ() + 0.5 + bkz * 0.6;
                double vx, vz;
                if (hasFeedTarget) {
                    // aim at the landing spot picked at install time (CorralMount.feedTarget), ±0.4 blocks of scatter
                    double tx = feedTargetX16 / 16.0 + (level.getRandom().nextDouble() - 0.5) * 0.8;
                    double tz = feedTargetZ16 / 16.0 + (level.getRandom().nextDouble() - 0.5) * 0.8;
                    double reach = throwReach(0.42, 2.5);
                    vx = (tx - sx) / reach;
                    vz = (tz - sz) / reach;
                } else {
                    double spread = (level.getRandom().nextDouble() - 0.5) * 0.16;
                    double fwd = 0.20 + level.getRandom().nextDouble() * 0.10;
                    vx = bkx * fwd - bkz * spread;
                    vz = bkz * fwd + bkx * spread;
                }
                ItemEntity drop = new ItemEntity(level, sx, worldPosition.getY() + 2.5, sz, dispensed);
                drop.setDeltaMovement(vx, 0.42, vz);
                level.addFreshEntity(drop);

                this.lastActionTick = level.getGameTime();
                this.lastActionKind = ACTION_FEED;
                level.playSound(null, worldPosition.above(2), com.pryuan.mcslime.registry.McSlimeSounds.AUTO_FEEDER_DISPENSE.get(),
                        SoundSource.BLOCKS, 0.80F, 0.95F + level.getRandom().nextFloat() * 0.12F);
                level.playSound(null, worldPosition.above(2), SoundEvents.DISPENSER_LAUNCH, SoundSource.BLOCKS, 0.45F, 1.25F);
                level.sendParticles(ParticleTypes.CLOUD, worldPosition.getX() + 0.5, worldPosition.getY() + 2.35, worldPosition.getZ() + 0.5,
                        5, 0.15, 0.10, 0.15, 0.04);
                level.sendParticles(McSlimeParticles.GLOW.get(), worldPosition.getX() + 0.5, worldPosition.getY() + 2.35, worldPosition.getZ() + 0.5,
                        4, 0.2, 0.15, 0.2, 0.02);
                syncToClients();
                break;
            }
        }
    }

    private void tickMusicBox(ServerLevel level) {
        // one copy of the song at a time: start it on the first tick (sounds don't survive a reload or chunk unload),
        // then again each time it has finished. The old fixed 720-tick timer layered up to four copies of the 138 s track.
        long now = level.getGameTime();
        if (tickCounter == 1 || musicStartTick == NO_MUSIC || now < musicStartTick || now - musicStartTick >= MUSIC_LENGTH_TICKS) {
            musicStartTick = now;
            level.playSound(null, worldPosition, com.pryuan.mcslime.registry.McSlimeSounds.RANCH_MUSIC_BOX.get(),
                    net.minecraft.sounds.SoundSource.RECORDS, 0.35F, 1.0F);
            syncToClients();
        }
        if (tickCounter % 40 != 0) return;
        AABB zone = getActiveZoneBox();
        int calmAmount = 8 * tier.getLevel();
        for (BaseSlimeEntity slime : level.getEntitiesOfClass(BaseSlimeEntity.class, zone)) {
            slime.calmDown(calmAmount);
            if (tier.getLevel() >= 2 && tickCounter % 200 == 0) {
                slime.addFriendshipPoints(1);
            }
        }
        level.sendParticles(ParticleTypes.NOTE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5,
                2, 0.3, 0.2, 0.3, 0.05);
    }

    private void tickScarecrow(ServerLevel level) {
        if (tickCounter % 10 != 0) return;
        double range = tier.getLevel() >= 2 ? 9.0D : 6.0D;
        AABB zone = getActiveZoneBox().inflate(range - 4.0D);
        Vec3 center = getActiveZoneBox().getCenter();
        for (BaseSlimeEntity slime : level.getEntitiesOfClass(BaseSlimeEntity.class, zone)) {
            if (slime.isCompanionMode()) continue;
            Vec3 away = slime.position().subtract(center);
            double horiz = Math.hypot(away.x, away.z);
            if (horiz < 0.01D) away = new Vec3(1.0D, 0.0D, 0.0D);
            else away = new Vec3(away.x / horiz, 0.0D, away.z / horiz);
            double pushSpeed = tier.getLevel() >= 2 ? 0.42D : 0.28D;
            slime.setDeltaMovement(away.x * pushSpeed, Math.max(slime.getDeltaMovement().y, 0.22D), away.z * pushSpeed);
            if (tickCounter % 30 == 0) {
                level.sendParticles(ParticleTypes.WITCH, slime.getX(), slime.getY() + 0.5, slime.getZ(), 4, 0.25, 0.2, 0.25, 0.03);
                level.sendParticles(ParticleTypes.SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.15, worldPosition.getZ() + 0.5,
                        3, 0.2, 0.15, 0.2, 0.02);
                level.playSound(null, worldPosition.above(), com.pryuan.mcslime.registry.McSlimeSounds.RANCH_SCARESLIME_HIT.get(),
                        SoundSource.BLOCKS, 0.65F, 1.0F);
            }
        }
    }

    private void tickHarvester(ServerLevel level) {
        if (tickCounter % 20 != 0) return;
        AABB zone = getActiveZoneBox();
        boolean collectedAny = false;
        Vec3 intake = new Vec3(worldPosition.getX() + 0.5, worldPosition.getY() + 1.5, worldPosition.getZ() + 0.5);

        // 1. Collect dropped crops & fruits inside the garden
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, zone)) {
            if (drop.getAge() < 15) continue; // Let freshly tossed items settle briefly
            ItemStack st = drop.getItem();
            Identifier key = BuiltInRegistries.ITEM.getKey(st.getItem());
            if ("mcslime".equals(key.getNamespace()) && !key.getPath().endsWith("_plort")) {
                if (insertIntoBuffer(st)) {
                    Vec3 from = drop.position().add(0.0, 0.25, 0.0);
                    for (int s = 0; s < 5; s++) {
                        Vec3 p = from.lerp(intake, s / 4.0);
                        Vec3 d = intake.subtract(p).scale(0.35);
                        level.sendParticles(McSlimeParticles.VAC_SWIRL.get(), p.x, p.y, p.z, 0, d.x, d.y, d.z, 1.0);
                    }
                    if (st.isEmpty()) drop.discard();
                    collectedAny = true;
                }
            }
        }

        // 2. Lv.2+: automatically harvest fully ripe SlimeCropBlocks & reset to AGE 0
        if (tier.getLevel() >= 2 && tickCounter % 40 == 0) {
            int minX = (int) Math.floor(zone.minX), maxX = (int) Math.floor(zone.maxX - 0.01);
            int minY = (int) Math.floor(zone.minY), maxY = (int) Math.floor(zone.maxY - 0.01);
            int minZ = (int) Math.floor(zone.minZ), maxZ = (int) Math.floor(zone.maxZ - 0.01);
            for (int bx = minX; bx <= maxX; bx++) {
                for (int bz = minZ; bz <= maxZ; bz++) {
                    for (int by = minY; by <= maxY; by++) {
                        BlockPos p = new BlockPos(bx, by, bz);
                        BlockState st = level.getBlockState(p);
                        if (st.getBlock() instanceof SlimeCropBlock crop && crop.isRipe(st)) {
                            ItemStack harvested = new ItemStack(crop.getHarvestItem(), 1);
                            if (insertIntoBuffer(harvested)) {
                                level.setBlock(p, st.setValue(SlimeCropBlock.AGE, 0), 3);
                                Vec3 from = new Vec3(p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5);
                                for (int sIdx = 0; sIdx < 5; sIdx++) {
                                    Vec3 pt = from.lerp(intake, sIdx / 4.0);
                                    Vec3 dir = intake.subtract(pt).scale(0.35);
                                    level.sendParticles(McSlimeParticles.VAC_SWIRL.get(), pt.x, pt.y, pt.z, 0, dir.x, dir.y, dir.z, 1.0);
                                }
                                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.02);
                                collectedAny = true;
                            }
                        }
                    }
                }
            }
        }

        if (collectedAny) {
            this.lastActionTick = level.getGameTime();
            this.lastActionKind = ACTION_COLLECT;
            level.sendParticles(McSlimeParticles.GLOW.get(), intake.x, intake.y, intake.z, 3, 0.2, 0.2, 0.2, 0.02);
            level.playSound(null, worldPosition, com.pryuan.mcslime.registry.McSlimeSounds.HARVESTER_COLLECT.get(),
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1.0F);
            syncToClients();
        }
    }

    /**
     * A harvester holds one kind of crop at a time (user 2026-12-26): others stay where they are until it is empty again. One that still holds
     * several kinds from before takes nothing in until a single kind is left.
     */
    private boolean harvesterTakes(ItemStack incoming) {
        for (int i = 0; i < getContainerSize(); i++) if (!items.get(i).isEmpty() && !items.get(i).is(incoming.getItem())) return false;
        return true;
    }

    /** Hoppers, too, bring a harvester only what it holds already. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return getDeviceKind() != DeviceKind.HARVESTER || harvesterTakes(stack);
    }

    private boolean insertIntoBuffer(ItemStack incoming) {
        if (incoming.isEmpty() || !harvesterTakes(incoming)) return false;
        int limit = Math.min(items.size(), tier.getStorageSlots());
        for (int i = 0; i < limit; i++) {
            ItemStack slot = items.get(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, incoming)) {
                int space = slot.getMaxStackSize() - slot.getCount();
                if (space > 0) {
                    int move = Math.min(space, incoming.getCount());
                    slot.grow(move);
                    incoming.shrink(move);
                    if (incoming.isEmpty()) return true;
                }
            }
        }
        for (int i = 0; i < limit; i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, incoming.split(incoming.getCount()));
                return true;
            }
        }
        return false;
    }

    private void tickSolarShield(ServerLevel level) {
        if (tickCounter % 60 != 0) return;
        level.sendParticles(ParticleTypes.ENCHANT, worldPosition.getX() + 0.5, worldPosition.getY() + zoneHeight - 0.5, worldPosition.getZ() + 0.5,
                3, radiusX * 0.3, 0.1, radiusZ * 0.3, 0.01);
    }

    private boolean insertPlortIntoCollector(ItemStack stack) {
        int slotLimit = Math.min(items.size(), tier.getStorageSlots());
        // Count distinct plort types currently stored and check if this plort type is already present
        java.util.Set<Item> presentTypes = new java.util.HashSet<>();
        for (int i = 0; i < slotLimit; i++) {
            ItemStack existing = items.get(i);
            if (!existing.isEmpty()) presentTypes.add(existing.getItem());
        }
        if (!presentTypes.contains(stack.getItem())
                && (presentTypes.size() >= getMaxPlortTypes() || anotherCollectorHolds(stack.getItem()))) {
            return false;
        }
        return insertIntoInventory(stack);
    }

    /**
     * Another Plort Collector of the same corral (zone boxes overlap) already holds this plort type: leave the plort
     * to it, so with two collectors on a corral each type goes to one collector and up to 4 types are kept apart.
     */
    private boolean anotherCollectorHolds(Item item) {
        if (level == null) return false;
        AABB mine = getActiveZoneBox();
        int cx0 = ((int) Math.floor(mine.minX) - 3) >> 4, cx1 = ((int) Math.floor(mine.maxX) + 3) >> 4;
        int cz0 = ((int) Math.floor(mine.minZ) - 3) >> 4, cz1 = ((int) Math.floor(mine.maxZ) + 3) >> 4;
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity other : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (other == this || !(other instanceof DynamicZoneBlockEntity d) || d.getDeviceKind() != DeviceKind.PLORT_COLLECTOR) continue;
                    if (!d.getActiveZoneBox().intersects(mine)) continue;
                    for (ItemStack st : d.items) if (!st.isEmpty() && st.getItem() == item) return true;
                }
            }
        }
        return false;
    }

    /** First slot holding the {@code typeIndex}-th distinct item (in display order), or any filled slot, or -1. */
    public int firstSlotOfType(int typeIndex) {
        List<Item> seen = new ArrayList<>();
        for (int i = 0; i < getContainerSize(); i++) {
            ItemStack st = items.get(i);
            if (st.isEmpty() || seen.contains(st.getItem())) continue;
            if (seen.size() == typeIndex) return i;
            seen.add(st.getItem());
        }
        return firstFilledSlot();
    }

    /** Plort Collector and Harvester store what they gather; a Vacpack aimed at them can pull it back out. */
    public boolean isVacPullable() {
        return getDeviceKind() == DeviceKind.PLORT_COLLECTOR || getDeviceKind() == DeviceKind.HARVESTER;
    }

    /** First non-empty stored stack's slot, or -1. */
    public int firstFilledSlot() {
        for (int i = 0; i < getContainerSize(); i++) if (!items.get(i).isEmpty()) return i;
        return -1;
    }

    public boolean insertFood(ItemStack stack) {
        boolean inserted = insertIntoInventory(stack);
        if (inserted) syncToClients();
        return inserted;
    }

    private boolean insertIntoInventory(ItemStack stack) {
        int slotLimit = Math.min(items.size(), tier.getStorageSlots());
        boolean inserted = false;
        // First pass: merge into existing matching stacks
        for (int i = 0; i < slotLimit && !stack.isEmpty(); i++) {
            ItemStack existing = items.get(i);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < existing.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), existing.getMaxStackSize() - existing.getCount());
                existing.grow(move);
                stack.shrink(move);
                inserted = true;
            }
        }
        // Second pass: place remainder into empty slots
        for (int i = 0; i < slotLimit && !stack.isEmpty(); i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, stack.copy());
                stack.setCount(0);
                return true;
            }
        }
        return inserted;
    }

    // --- Vanilla Container implementation (full Hopper / Chest automation compatibility!) ---
    @Override
    public int getContainerSize() {
        return Math.min(items.size(), tier.getStorageSlots());
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < getContainerSize(); i++) {
            if (!items.get(i).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < getContainerSize() ? items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < getContainerSize()) {
            items.set(slot, stack);
            setChanged();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("Tier", tier.getLevel());
        out.putInt("RadiusX", radiusX);
        out.putInt("RadiusZ", radiusZ);
        out.putInt("ZoneHeight", zoneHeight);
        out.putLong("LastActionTick", lastActionTick);
        out.putInt("LastActionKind", lastActionKind);
        out.putLong("MusicStartTick", musicStartTick);
        out.putInt("HasFeedTarget", hasFeedTarget ? 1 : 0);
        out.putInt("FeedTargetX16", feedTargetX16);
        out.putInt("FeedTargetZ16", feedTargetZ16);
        ContainerHelper.saveAllItems(out, items);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        this.tier = RanchZoneTier.byLevel(in.getIntOr("Tier", 1));
        this.radiusX = tier.clampRadius(in.getIntOr("RadiusX", 2));
        this.radiusZ = tier.clampRadius(in.getIntOr("RadiusZ", 2));
        this.zoneHeight = Math.max(2, in.getIntOr("ZoneHeight", 5));
        this.lastActionTick = in.getLongOr("LastActionTick", 0L);
        this.lastActionKind = in.getIntOr("LastActionKind", ACTION_NONE);
        this.musicStartTick = in.getLongOr("MusicStartTick", NO_MUSIC);
        this.hasFeedTarget = in.getIntOr("HasFeedTarget", 0) == 1;
        this.feedTargetX16 = in.getIntOr("FeedTargetX16", 0);
        this.feedTargetZ16 = in.getIntOr("FeedTargetZ16", 0);
        items.clear();
        ContainerHelper.loadAllItems(in, items);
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
