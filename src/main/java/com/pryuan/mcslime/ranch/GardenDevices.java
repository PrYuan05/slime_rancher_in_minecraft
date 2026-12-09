package com.pryuan.mcslime.ranch;

import com.pryuan.mcslime.block.DynamicZoneBlock;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.block.NutrientSoilBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Garden upgrades (Sprinkler, Scarecrow, Harvester) + Soil Upgrade (default 0 = none):
 * - Mounted directly onto the 9x9 garden's perimeter corners (skipping the Garden Dome corner)
 *   so the 7x7 soil bed stays completely clear for crops and fruit trees!
 */
public final class GardenDevices {
    public static final int[] SOIL_COST = {0, 15, 30};          // index 1 = Lv.1, 2 = Lv.2
    public static final int[] SPRINKLER_COST = {15, 25, 40};
    public static final int[] SCARECROW_COST = {12, 22};
    public static final int[] HARVESTER_COST = {20, 35};

    public static int maxTier(DynamicZoneBlockEntity.DeviceKind kind) {
        return switch (kind) {
            case SPRINKLER -> 3;
            case SCARECROW, HARVESTER -> 2;
            default -> 3;
        };
    }

    public static int installCost(DynamicZoneBlockEntity.DeviceKind kind) {
        return costsFor(kind)[0];
    }

    public static int upgradeCost(DynamicZoneBlockEntity.DeviceKind kind, int targetTier) {
        int[] c = costsFor(kind);
        return targetTier >= 1 && targetTier <= c.length ? c[targetTier - 1] : 999;
    }

    public static int soilUpgradeCost(int targetLevel) {
        return targetLevel >= 1 && targetLevel < SOIL_COST.length ? SOIL_COST[targetLevel] : 999;
    }

    private static int[] costsFor(DynamicZoneBlockEntity.DeviceKind kind) {
        return switch (kind) {
            case SPRINKLER -> SPRINKLER_COST;
            case SCARECROW -> SCARECROW_COST;
            case HARVESTER -> HARVESTER_COST;
            default -> SPRINKLER_COST;
        };
    }

    private static Block blockFor(DynamicZoneBlockEntity.DeviceKind kind) {
        return switch (kind) {
            case SPRINKLER -> McSlimeBlocks.SPRINKLER.get();
            case SCARECROW -> McSlimeBlocks.SCARECROW.get();
            case HARVESTER -> McSlimeBlocks.HARVESTER.get();
            default -> McSlimeBlocks.SPRINKLER.get();
        };
    }

    /** Returns the 4 corner positions of the 9x9 garden perimeter at center.y + 1 (rail top). */
    public static List<BlockPos> cornerPositions(BlockPos center) {
        int y = center.getY() + 1;
        return List.of(
                new BlockPos(center.getX() - 4, y, center.getZ() - 4),
                new BlockPos(center.getX() + 4, y, center.getZ() - 4),
                new BlockPos(center.getX() + 4, y, center.getZ() + 4),
                new BlockPos(center.getX() - 4, y, center.getZ() + 4)
        );
    }

    /** Finds a border-mounted device of {@code kind} on the garden's perimeter. */
    @Nullable
    public static BlockPos find(Level level, BlockPos center, DynamicZoneBlockEntity.DeviceKind kind) {
        Block target = blockFor(kind);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (Math.abs(dx) != 4 && Math.abs(dz) != 4) continue;
                for (int dy = 0; dy <= 2; dy++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    if (level.getBlockState(p).is(target)
                            && level.getBlockEntity(p) instanceof DynamicZoneBlockEntity) {
                        return p;
                    }
                }
            }
        }
        return null;
    }

    public static int tierOf(Level level, BlockPos center, DynamicZoneBlockEntity.DeviceKind kind) {
        BlockPos p = find(level, center, kind);
        if (p == null) return 0;
        return level.getBlockEntity(p) instanceof DynamicZoneBlockEntity be ? be.getTier().getLevel() : 1;
    }

    /** Finds the soil level (0 = no upgrade, 1 = Lv.1, 2 = Lv.2) of the 7x7 nutrient soil bed. */
    public static int soilLevelOf(Level level, BlockPos center) {
        BlockState st = level.getBlockState(center);
        if (st.getBlock() instanceof NutrientSoilBlock && st.hasProperty(NutrientSoilBlock.SOIL_LEVEL)) {
            return st.getValue(NutrientSoilBlock.SOIL_LEVEL);
        }
        return 0;
    }

    /** Mounts {@code kind} onto an unoccupied corner of the 9x9 garden border at Lv.1. */
    public static boolean place(ServerLevel level, GardenPlotSavedData.GardenRecord record, DynamicZoneBlockEntity.DeviceKind kind) {
        BlockPos center = record.center();
        List<BlockPos> corners = cornerPositions(center);
        int preferred = switch (kind) {
            case SPRINKLER -> 1;
            case SCARECROW -> 2;
            case HARVESTER -> 3;
            default -> 1;
        };
        Block block = blockFor(kind);
        for (int off = 0; off < corners.size(); off++) {
            BlockPos pos = corners.get((preferred + off) % corners.size());
            if (pos.equals(record.domePos())) continue;
            BlockState existing = level.getBlockState(pos);
            if (!existing.isAir() && !existing.canBeReplaced()) continue;

            // Face outward away from garden center
            int dx = pos.getX() - center.getX();
            int dz = pos.getZ() - center.getZ();
            Direction facing = Math.abs(dx) >= Math.abs(dz)
                    ? (dx >= 0 ? Direction.EAST : Direction.WEST)
                    : (dz >= 0 ? Direction.SOUTH : Direction.NORTH);
            if (kind == DynamicZoneBlockEntity.DeviceKind.SPRINKLER) {
                // the sprinkler's pipes run along both rails of its corner: turn it so the garden is behind it and to
                // its right (model -z and -x), i.e. both FACING and FACING.getCounterClockWise() point out of the garden
                facing = dx > 0 ? (dz < 0 ? Direction.EAST : Direction.SOUTH) : (dz < 0 ? Direction.NORTH : Direction.WEST);
            }

            BlockState state = block.defaultBlockState();
            if (state.hasProperty(DynamicZoneBlock.FACING)) state = state.setValue(DynamicZoneBlock.FACING, facing);
            if (state.hasProperty(DynamicZoneBlock.TIER)) state = state.setValue(DynamicZoneBlock.TIER, 1);
            level.setBlock(pos, state, 3);
            if (block instanceof DynamicZoneBlock) {
                block.setPlacedBy(level, pos, state, null, net.minecraft.world.item.ItemStack.EMPTY);
            }
            if (level.getBlockEntity(pos) instanceof DynamicZoneBlockEntity be) {
                be.setZoneRadii(4, 4);
                be.syncToClients();
            }
            return true;
        }
        return false;
    }

    /** Upgrades an already-installed border device by 1 tier. */
    public static boolean upgrade(ServerLevel level, BlockPos base, DynamicZoneBlockEntity.DeviceKind kind) {
        if (!(level.getBlockEntity(base) instanceof DynamicZoneBlockEntity be)) return false;
        if (be.getTier().getLevel() >= maxTier(kind)) return false;
        if (!be.upgradeTier()) return false;
        be.setZoneRadii(4, 4);
        be.syncToClients();
        return true;
    }

    /** Upgrades all NutrientSoilBlocks in the 7x7 garden bed to {@code targetLevel} (1 or 2). */
    public static void applySoilLevel(ServerLevel level, GardenPlotSavedData.GardenRecord record, int targetLevel) {
        BlockPos c = record.center();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                BlockPos p = c.offset(dx, 0, dz);
                BlockState st = level.getBlockState(p);
                if (st.getBlock() instanceof NutrientSoilBlock && st.hasProperty(NutrientSoilBlock.SOIL_LEVEL)) {
                    level.setBlock(p, st.setValue(NutrientSoilBlock.SOIL_LEVEL, targetLevel), 2);
                    if ((dx + dz) % 2 == 0) {
                        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 1.05, p.getZ() + 0.5, 2, 0.25, 0.1, 0.25, 0.02);
                    }
                }
            }
        }
        GardenPlotSavedData data = GardenPlotSavedData.get(level);
        data.addGarden(record.withSoilLevel(targetLevel));
    }

    /** Removes all border-mounted devices on this garden and returns total invested emerald value. */
    public static int removeAllDevices(ServerLevel level, BlockPos center) {
        int value = 0;
        for (var kind : List.of(
                DynamicZoneBlockEntity.DeviceKind.SPRINKLER,
                DynamicZoneBlockEntity.DeviceKind.SCARECROW,
                DynamicZoneBlockEntity.DeviceKind.HARVESTER)) {
            BlockPos p = find(level, center, kind);
            if (p != null) {
                int lv = tierOf(level, center, kind);
                int[] costs = costsFor(kind);
                for (int i = 0; i < Math.min(lv, costs.length); i++) value += costs[i];
                for (int dy = 0; dy <= 2; dy++) {
                    BlockPos up = p.above(dy);
                    if (level.getBlockState(up).is(blockFor(kind))) {
                        level.removeBlock(up, false);
                    }
                }
            }
        }
        return value;
    }

    private GardenDevices() {}
}
