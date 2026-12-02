package com.pryuan.mcslime.ranch;

import com.pryuan.mcslime.block.DynamicZoneBlock;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Corral upgrades (Auto-Feeder, Plort Collector, Slime Music Box):
 * - Mounted directly onto the corral's perimeter posts instead of blocking the middle of the corral!
 * - Install at Lv.1 and upgradeable to Lv.2 / Lv.3 right from the Ranch Menu (or with an Emerald Block).
 */
public final class CorralDevices {
    public static final int FEEDER_COST = 25;
    public static final int COLLECTOR_COST = 30;
    public static final int MUSIC_BOX_COST = 20;

    public static int installCost(DynamicZoneBlockEntity.DeviceKind kind) {
        return switch (kind) {
            case AUTO_FEEDER -> FEEDER_COST;
            case PLORT_COLLECTOR -> COLLECTOR_COST;
            case MUSIC_BOX -> MUSIC_BOX_COST;
            default -> 25;
        };
    }

    public static int upgradeCost(DynamicZoneBlockEntity.DeviceKind kind, int targetLevel) {
        int base = installCost(kind);
        return targetLevel == 2 ? base : (int) Math.round(base * 1.5);
    }

    public static Block blockFor(DynamicZoneBlockEntity.DeviceKind kind) {
        return switch (kind) {
            case AUTO_FEEDER -> McSlimeBlocks.AUTO_FEEDER.get();
            case PLORT_COLLECTOR -> McSlimeBlocks.PLORT_COLLECTOR.get();
            case MUSIC_BOX -> McSlimeBlocks.SLIME_MUSIC_BOX.get();
            default -> McSlimeBlocks.PLORT_COLLECTOR.get();
        };
    }

    private static double[] bounds(CorralZoneSavedData.CorralZone zone) {
        double minX = 1e9, maxX = -1e9, minZ = 1e9, maxZ = -1e9;
        for (var p : CorralZoneSavedData.postPoints(zone)) {
            minX = Math.min(minX, p.x()); maxX = Math.max(maxX, p.x());
            minZ = Math.min(minZ, p.z()); maxZ = Math.max(maxZ, p.z());
        }
        return new double[]{minX, maxX, minZ, maxZ};
    }

    private static boolean isBaseOf(Level level, BlockPos pos, Block block) {
        BlockState st = level.getBlockState(pos);
        return st.is(block)
                && st.getValue(DynamicZoneBlock.PART) != DynamicZoneBlock.TowerPart.MIDDLE
                && st.getValue(DynamicZoneBlock.PART) != DynamicZoneBlock.TowerPart.UPPER;
    }

    /** Base (lower part) of this kind of device standing on a corral post or inside the corral, or null. */
    @Nullable
    public static BlockPos find(Level level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind) {
        Block block = blockFor(kind);
        int y0 = (int) Math.floor(zone.baseY());

        // 1. Check all corral perimeter posts (and immediate 1-block ring around each post)
        for (var post : CorralZoneSavedData.postPoints(zone)) {
            int px = (int) Math.floor(post.x());
            int pz = (int) Math.floor(post.z());
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int y = y0 - 8; y <= y0 + 8; y++) {
                        BlockPos p = new BlockPos(px + dx, y, pz + dz);
                        if (isBaseOf(level, p, block)) return p;
                    }
                }
            }
        }

        // 2. Fallback: scan inside corral bounds (supports older corrals with indoor devices)
        double[] b = bounds(zone);
        for (int x = (int) Math.floor(b[0]); x <= (int) Math.ceil(b[1]); x++) {
            for (int z = (int) Math.floor(b[2]); z <= (int) Math.ceil(b[3]); z++) {
                if (!CorralZoneSavedData.isInsideHorizontally(zone, x + 0.5, z + 0.5)) continue;
                for (int y = y0 - 8; y <= y0 + 8; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (isBaseOf(level, p, block)) return p;
                }
            }
        }
        return null;
    }

    /** Returns 0 if not installed, or 1/2/3 for its current upgrade tier. */
    public static int tierOf(Level level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind) {
        BlockPos pos = find(level, zone, kind);
        if (pos != null && level.getBlockEntity(pos) instanceof DynamicZoneBlockEntity be) {
            return be.getTier().getLevel();
        }
        return 0;
    }

    /** Mount the device onto one of the corral's perimeter posts at Lv.1! */
    public static boolean place(ServerLevel level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind) {
        var posts = CorralZoneSavedData.postPoints(zone);
        if (posts.isEmpty()) return false;
        double[] b = bounds(zone);
        double cx = (b[0] + b[1]) * 0.5;
        double cz = (b[2] + b[3]) * 0.5;

        int preferredIdx = switch (kind) {
            case AUTO_FEEDER -> 0;
            case PLORT_COLLECTOR -> 1;
            case MUSIC_BOX -> 2;
            default -> 0;
        };

        // Try each perimeter post starting from the preferred post index
        for (int step = 0; step < posts.size(); step++) {
            var post = posts.get((preferredIdx + step) % posts.size());
            int px = (int) Math.floor(post.x());
            int pz = (int) Math.floor(post.z());
            // Check exact post coordinate first, then immediate 4 neighbors if another device already occupies that post
            int[][] offsets = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] off : offsets) {
                int x = px + off[0];
                int z = pz + off[1];
                int y = (int) CorralZoneSavedData.groundY(level, x + 0.5, z + 0.5, zone.baseY());
                BlockPos p = new BlockPos(x, y, z);
                if (!level.getBlockState(p).canBeReplaced()
                        || !level.getBlockState(p.above()).canBeReplaced()
                        || !level.getBlockState(p.above(2)).canBeReplaced()) {
                    continue;
                }
                // Face outward away from the corral center so the Lv.1 front panel faces the player outside!
                double dx = (x + 0.5) - cx;
                double dz = (z + 0.5) - cz;
                net.minecraft.core.Direction outward = Math.abs(dx) >= Math.abs(dz)
                        ? (dx >= 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST)
                        : (dz >= 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH);

                Block block = blockFor(kind);
                BlockState st = block.defaultBlockState()
                        .setValue(DynamicZoneBlock.FACING, outward)
                        .setValue(DynamicZoneBlock.PART, DynamicZoneBlock.TowerPart.LOWER);
                level.setBlock(p, st, 3);
                block.setPlacedBy(level, p, st, null, ItemStack.EMPTY);
                if (level.getBlockEntity(p) instanceof DynamicZoneBlockEntity be) {
                    int rx = (int) Math.ceil(Math.max(Math.abs(b[0] - x), Math.abs(b[1] - x)));
                    int rz = (int) Math.ceil(Math.max(Math.abs(b[2] - z), Math.abs(b[3] - z)));
                    be.setZoneRadii(rx, rz);
                    be.syncToClients();
                }
                return true;
            }
        }
        return false;
    }

    /** Upgrade an already-installed corral device by 1 tier (Lv.1 -> Lv.2 -> Lv.3) and expand its coverage. */
    public static boolean upgrade(ServerLevel level, CorralZoneSavedData.CorralZone zone, BlockPos base) {
        if (!(level.getBlockEntity(base) instanceof DynamicZoneBlockEntity be)) return false;
        if (!be.upgradeTier()) return false;
        double[] b = bounds(zone);
        int rx = (int) Math.ceil(Math.max(Math.abs(b[0] - base.getX()), Math.abs(b[1] - base.getX())));
        int rz = (int) Math.ceil(Math.max(Math.abs(b[2] - base.getZ()), Math.abs(b[3] - base.getZ())));
        be.setZoneRadii(rx, rz);
        be.syncToClients();
        return true;
    }

    /** Take the device away (its contents drop on the ground). */
    public static void remove(ServerLevel level, BlockPos base) {
        if (level.getBlockEntity(base) instanceof DynamicZoneBlockEntity be) {
            Containers.dropContents(level, base.above(), be);
            be.clearContent();
        }
        for (int i = 2; i >= 0; i--) {
            BlockPos p = base.above(i);
            if (level.getBlockState(p).getBlock() instanceof DynamicZoneBlock) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private CorralDevices() {}
}
