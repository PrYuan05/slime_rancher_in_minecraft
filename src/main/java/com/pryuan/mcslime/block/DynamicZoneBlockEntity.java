package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.ranch.RanchZoneTier;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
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

import java.util.List;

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
        SOLAR_SHIELD
    }

    private RanchZoneTier tier = RanchZoneTier.TIER_1;
    private int radiusX = 2;
    private int radiusZ = 2;
    private int zoneHeight = 5;
    private final NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    private int tickCounter = 0;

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

    public boolean upgradeTier() {
        if (tier == RanchZoneTier.TIER_3) return false;
        this.tier = tier.next();
        this.radiusX = tier.getMaxRadius();
        this.radiusZ = tier.getMaxRadius();
        this.zoneHeight = 4 + tier.getLevel() * 2;
        setChanged();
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
        return new AABB(
                worldPosition.getX() - radiusX,
                worldPosition.getY() - 1,
                worldPosition.getZ() - radiusZ,
                worldPosition.getX() + radiusX + 1,
                worldPosition.getY() + zoneHeight,
                worldPosition.getZ() + radiusZ + 1
        );
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DynamicZoneBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.tickCounter++;
        switch (be.getDeviceKind()) {
            case SPRINKLER -> be.tickSprinkler(serverLevel);
            case AIR_NET -> be.tickAirNet(serverLevel);
            case PLORT_COLLECTOR -> be.tickPlortCollector(serverLevel);
            case AUTO_FEEDER -> be.tickAutoFeeder(serverLevel);
            case MUSIC_BOX -> be.tickMusicBox(serverLevel);
            case SOLAR_SHIELD -> be.tickSolarShield(serverLevel);
        }
    }

    private void tickSprinkler(ServerLevel level) {
        int interval = Math.max(20, (int) (80 / tier.getEfficiencyMultiplier()));
        if (tickCounter % interval != 0) return;

        for (int dx = -radiusX; dx <= radiusX; dx++) {
            for (int dz = -radiusZ; dz <= radiusZ; dz++) {
                for (int dy = -1; dy <= zoneHeight; dy++) {
                    BlockPos p = worldPosition.offset(dx, dy, dz);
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
                        if (age < FruitingLeavesBlock.MAX_AGE && level.getRandom().nextFloat() < 0.20F * tier.getEfficiencyMultiplier()) {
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
        level.sendParticles(ParticleTypes.SPLASH, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5,
                6, radiusX * 0.4, 0.2, radiusZ * 0.4, 0.05);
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
        if (tickCounter % 20 != 0) return;
        AABB zone = getActiveZoneBox();
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, zone);
        for (ItemEntity drop : drops) {
            ItemStack st = drop.getItem();
            Identifier key = BuiltInRegistries.ITEM.getKey(st.getItem());
            if ("mcslime".equals(key.getNamespace()) && key.getPath().endsWith("_plort")) {
                if (insertIntoInventory(st)) {
                    if (st.isEmpty()) drop.discard();
                    setChanged();
                }
            }
        }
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
                ItemEntity drop = new ItemEntity(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, dispensed);
                drop.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.25, 0.3, (level.getRandom().nextDouble() - 0.5) * 0.25);
                level.addFreshEntity(drop);
                setChanged();
                break;
            }
        }
    }

    private void tickMusicBox(ServerLevel level) {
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
        if (tickCounter % 480 == 0) {
            level.playSound(null, worldPosition, com.pryuan.mcslime.registry.McSlimeSounds.RANCH_MUSIC_BOX.get(),
                    net.minecraft.sounds.SoundSource.RECORDS, 0.55F, 1.0F);
        }
    }

    private void tickSolarShield(ServerLevel level) {
        if (tickCounter % 60 != 0) return;
        level.sendParticles(ParticleTypes.ENCHANT, worldPosition.getX() + 0.5, worldPosition.getY() + zoneHeight - 0.5, worldPosition.getZ() + 0.5,
                3, radiusX * 0.3, 0.1, radiusZ * 0.3, 0.01);
    }

    private boolean insertIntoInventory(ItemStack stack) {
        int slotLimit = Math.min(items.size(), tier.getStorageSlots());
        boolean inserted = false;
        for (int i = 0; i < slotLimit && !stack.isEmpty(); i++) {
            ItemStack existing = items.get(i);
            if (existing.isEmpty()) {
                items.set(i, stack.copy());
                stack.setCount(0);
                return true;
            } else if (ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < existing.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), existing.getMaxStackSize() - existing.getCount());
                existing.grow(move);
                stack.shrink(move);
                inserted = true;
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
        ContainerHelper.saveAllItems(out, items);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        this.tier = RanchZoneTier.byLevel(in.getIntOr("Tier", 1));
        this.radiusX = tier.clampRadius(in.getIntOr("RadiusX", 2));
        this.radiusZ = tier.clampRadius(in.getIntOr("RadiusZ", 2));
        this.zoneHeight = Math.max(2, in.getIntOr("ZoneHeight", 5));
        ContainerHelper.loadAllItems(in, items);
    }
}
