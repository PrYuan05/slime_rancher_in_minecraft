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

/**
 * Corral upgrades "auto feeder" and "plort collector": they are the existing 3-block device towers, placed by the
 * ranch menu inside the corral and set to cover the whole corral (feeder: load food with right-click / hopper;
 * collector: plorts on the ground are gathered, right-click to take them).
 */
public final class CorralDevices {
    public static final int FEEDER_COST = 25, COLLECTOR_COST = 30;

    public static Block blockFor(DynamicZoneBlockEntity.DeviceKind kind) {
        return kind == DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER ? McSlimeBlocks.AUTO_FEEDER.get() : McSlimeBlocks.PLORT_COLLECTOR.get();
    }

    private static double[] bounds(CorralZoneSavedData.CorralZone zone) {
        double minX = 1e9, maxX = -1e9, minZ = 1e9, maxZ = -1e9;
        for (var p : CorralZoneSavedData.postPoints(zone)) {
            minX = Math.min(minX, p.x()); maxX = Math.max(maxX, p.x());
            minZ = Math.min(minZ, p.z()); maxZ = Math.max(maxZ, p.z());
        }
        return new double[]{minX, maxX, minZ, maxZ};
    }

    /** Base (lower part) of this kind of device standing inside the corral, or null. */
    @Nullable
    public static BlockPos find(Level level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind) {
        Block block = blockFor(kind);
        double[] b = bounds(zone);
        int y0 = (int) Math.floor(zone.baseY());
        for (int x = (int) Math.floor(b[0]); x <= (int) Math.ceil(b[1]); x++) {
            for (int z = (int) Math.floor(b[2]); z <= (int) Math.ceil(b[3]); z++) {
                if (!CorralZoneSavedData.isInsideHorizontally(zone, x + 0.5, z + 0.5)) continue;
                for (int y = y0 - 8; y <= y0 + 8; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState st = level.getBlockState(p);
                    if (st.is(block) && st.getValue(DynamicZoneBlock.PART) != DynamicZoneBlock.TowerPart.MIDDLE
                            && st.getValue(DynamicZoneBlock.PART) != DynamicZoneBlock.TowerPart.UPPER) return p;
                }
            }
        }
        return null;
    }

    /** Stand the device on the ground near the corral's middle and make its zone cover the corral. */
    public static boolean place(ServerLevel level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind) {
        double[] b = bounds(zone);
        double cx = (b[0] + b[1]) / 2, cz = (b[2] + b[3]) / 2;
        // the other device goes beside the middle, not on the same spot
        int off = kind == DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER ? -1 : 1;
        for (int r = 0; r <= 5; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = (int) Math.floor(cx) + off + dx, z = (int) Math.floor(cz) + dz;
                    if (!CorralZoneSavedData.isInsideHorizontally(zone, x + 0.5, z + 0.5)) continue;
                    int y = (int) CorralZoneSavedData.groundY(level, x + 0.5, z + 0.5, zone.baseY());
                    BlockPos p = new BlockPos(x, y, z);
                    if (!level.getBlockState(p).canBeReplaced() || !level.getBlockState(p.above()).canBeReplaced()
                            || !level.getBlockState(p.above(2)).canBeReplaced()) continue;
                    Block block = blockFor(kind);
                    BlockState st = block.defaultBlockState().setValue(DynamicZoneBlock.PART, DynamicZoneBlock.TowerPart.LOWER);
                    level.setBlock(p, st, 3);
                    block.setPlacedBy(level, p, st, null, ItemStack.EMPTY);
                    if (level.getBlockEntity(p) instanceof DynamicZoneBlockEntity be) {
                        be.upgradeTier();
                        be.upgradeTier();
                        int rx = (int) Math.ceil(Math.max(Math.abs(b[0] - x), Math.abs(b[1] - x)));
                        int rz = (int) Math.ceil(Math.max(Math.abs(b[2] - z), Math.abs(b[3] - z)));
                        be.setZoneRadii(rx, rz);
                    }
                    return true;
                }
            }
        }
        return false;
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
