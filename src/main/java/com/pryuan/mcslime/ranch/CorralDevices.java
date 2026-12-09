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

        // 1. Check all corral perimeter posts and the 2-block ring around each (devices stand 1~2 blocks outside a post)
        for (var post : CorralZoneSavedData.postPoints(zone)) {
            int px = (int) Math.floor(post.x());
            int pz = (int) Math.floor(post.z());
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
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

    /** Every base of this kind of device hanging outside one of the corral's posts (a corral can have several collectors). */
    public static java.util.List<BlockPos> findAll(Level level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind) {
        Block block = blockFor(kind);
        int y0 = (int) Math.floor(zone.baseY());
        java.util.LinkedHashSet<BlockPos> out = new java.util.LinkedHashSet<>();
        for (var post : CorralZoneSavedData.postPoints(zone)) {
            int px = (int) Math.floor(post.x());
            int pz = (int) Math.floor(post.z());
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int y = y0 - 8; y <= y0 + 8; y++) {
                        BlockPos p = new BlockPos(px + dx, y, pz + dz);
                        if (isBaseOf(level, p, block)) out.add(p);
                    }
                }
            }
        }
        if (out.isEmpty()) {
            BlockPos one = find(level, zone, kind);
            if (one != null) out.add(one);
        }
        return new java.util.ArrayList<>(out);
    }

    /**
     * Returns 0 if not installed, or 1/2/3 for its current upgrade tier. With several (Plort Collectors), the lowest
     * tier: the menu's next upgrade goes to that one ({@link #lowestTier}).
     */
    public static int tierOf(Level level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind) {
        BlockPos pos = lowestTier(level, zone, kind);
        if (pos != null && level.getBlockEntity(pos) instanceof DynamicZoneBlockEntity be) {
            return be.getTier().getLevel();
        }
        return 0;
    }

    /** The installed device of this kind with the lowest tier (the first one found on a tie), or null. */
    @Nullable
    public static BlockPos lowestTier(Level level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind) {
        BlockPos best = null;
        int bestLv = Integer.MAX_VALUE;
        for (BlockPos p : findAll(level, zone, kind)) {
            if (level.getBlockEntity(p) instanceof DynamicZoneBlockEntity be && be.getTier().getLevel() < bestLv) {
                bestLv = be.getTier().getLevel();
                best = p;
            }
        }
        return best;
    }

    /**
     * Mount the device at Lv.1 on the OUTSIDE of one of the corral's posts, facing away from the corral, with its
     * whole (two-block-wide) body clear of the fence: see {@link CorralMount}. Falls back to the old spot right on
     * a post only when no post has room outside.
     */
    public static boolean place(ServerLevel level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind) {
        var posts = CorralZoneSavedData.postPoints(zone);
        if (posts.isEmpty()) return false;
        int preferredIdx = switch (kind) {
            case AUTO_FEEDER -> 0;
            case PLORT_COLLECTOR -> 1;
            case MUSIC_BOX -> 2;
            default -> 0;
        };
        // the SR2-style Plort Collector, Auto-Feeder and Music Box hang outside a post
        if (!(blockFor(kind) instanceof DynamicZoneBlock dzb) || !dzb.mountsOutsidePost()) {
            return placeOnPost(level, zone, kind, posts, preferredIdx);
        }
        java.util.List<double[]> outline = new java.util.ArrayList<>();
        for (var v : posts) outline.add(new double[]{v.x(), v.z()});
        // the Plort Collector wraps a corner (an L of two capsules); with no corner that fits (a diamond, a sharp
        // triangle) it falls back to its two capsules side by side. A single device (Auto-Feeder, Music Box) sits on a
        // right-angle corner turned 45° like SR2's, else straight out from any post.
        boolean collector = kind == DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR;
        CorralMount.Mount m = null;
        CorralMount.Shape shape = CorralMount.Shape.STRAIGHT;
        for (CorralMount.Shape tryShape : collector
                ? new CorralMount.Shape[]{CorralMount.Shape.CORNER, CorralMount.Shape.STRAIGHT}
                : new CorralMount.Shape[]{CorralMount.Shape.DIAG, CorralMount.Shape.STRAIGHT}) {
            m = CorralMount.choose(outline, preferredIdx, tryShape, (bx, bz, dx, dz) -> roomFor(level, zone, bx, bz, dx, dz, tryShape, true));
            if (m == null) m = CorralMount.choose(outline, preferredIdx, tryShape, (bx, bz, dx, dz) -> roomFor(level, zone, bx, bz, dx, dz, tryShape, false));
            if (m != null) { shape = tryShape; break; }
        }
        if (m != null) {
            boolean diag = shape == CorralMount.Shape.DIAG;
            // diagonal (dx, dz): the facing whose sum with its right-hand side (getCounterClockWise) is that diagonal
            int fx = diag ? (m.dirX() - m.dirZ()) / 2 : m.dirX(), fz = diag ? (m.dirX() + m.dirZ()) / 2 : m.dirZ();
            net.minecraft.core.Direction facing = fx > 0 ? net.minecraft.core.Direction.EAST : fx < 0 ? net.minecraft.core.Direction.WEST
                    : fz > 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH;
            int y = (int) CorralZoneSavedData.groundY(level, m.bx() + 0.5, m.bz() + 0.5, zone.baseY());
            BlockPos at = new BlockPos(m.bx(), y, m.bz());
            boolean ok = install(level, zone, kind, at, facing, collector && shape == CorralMount.Shape.STRAIGHT, diag);
            double[] target = CorralMount.feedTarget(outline, m);
            if (ok && target != null && level.getBlockEntity(at) instanceof DynamicZoneBlockEntity be) be.setFeedTarget(target[0], target[1]);
            return ok;
        }
        // a second Plort Collector never goes on a post: it needs a free corner of its own
        if (kind == DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR && find(level, zone, kind) != null) return false;
        return placeOnPost(level, zone, kind, posts, preferredIdx);
    }

    /**
     * The tower's 3 blocks are free, no other corral device is within 2 blocks (their capsules would overlap), and the
     * footprint stays clear of every other corral; with {@code sides}, the blocks the capsules reach into are free too.
     */
    private static boolean roomFor(ServerLevel level, CorralZoneSavedData.CorralZone zone, int bx, int bz, int dx, int dz,
                                   CorralMount.Shape shape, boolean sides) {
        int y = (int) CorralZoneSavedData.groundY(level, bx + 0.5, bz + 0.5, zone.baseY());
        if (Math.abs(y - zone.baseY()) > 3) return false;
        BlockPos p = new BlockPos(bx, y, bz);
        for (int i = 0; i <= 2; i++) if (!level.getBlockState(p.above(i)).canBeReplaced()) return false;
        for (int ox = -2; ox <= 2; ox++) {
            for (int oz = -2; oz <= 2; oz++) {
                for (int oy = -2; oy <= 2; oy++) {
                    if (level.getBlockState(p.offset(ox, oy, oz)).getBlock() instanceof DynamicZoneBlock) return false;
                }
            }
        }
        // never inside (or against the fence of) a neighbouring corral either
        for (var other : CorralZoneSavedData.get(level).getZones()) {
            if (other.id().equals(zone.id()) || Math.abs(other.baseY() - zone.baseY()) > 6) continue;
            var pts = CorralZoneSavedData.postPoints(other);
            if (pts.size() < 3) continue;
            double[][] poly = new double[pts.size()][];
            for (int k = 0; k < poly.length; k++) poly[k] = new double[]{pts.get(k).x(), pts.get(k).z()};
            if (!CorralMount.footprintClear(poly, bx, bz, dx, dz, shape)) return false;
        }
        if (sides && shape != CorralMount.Shape.DIAG) {
            int rx = dz, rz = -dx;   // the device's right-hand side
            int[][] cells = shape == CorralMount.Shape.CORNER
                    ? new int[][]{{rx, rz}, {rx - dx, rz - dz}}           // capsule B and the elbow, beside the post
                    : new int[][]{{rx, rz}, {-rx, -rz}};                  // both sides of a straight device
            for (int[] c : cells) {
                for (int i = 0; i <= 1; i++) {
                    BlockPos q = new BlockPos(bx + c[0], y + i, bz + c[1]);
                    var st = level.getBlockState(q);
                    if (!st.canBeReplaced() && !st.getCollisionShape(level, q).isEmpty()) return false;
                }
            }
        }
        return true;
    }

    private static boolean install(ServerLevel level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind,
                                   BlockPos p, net.minecraft.core.Direction facing) {
        return install(level, zone, kind, p, facing, false, false);
    }

    private static boolean install(ServerLevel level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind,
                                   BlockPos p, net.minecraft.core.Direction facing, boolean twin, boolean diag) {
        Block block = blockFor(kind);
        BlockState st = block.defaultBlockState()
                .setValue(DynamicZoneBlock.TWIN, twin)
                .setValue(DynamicZoneBlock.DIAG, diag)
                .setValue(DynamicZoneBlock.FACING, facing)
                .setValue(DynamicZoneBlock.PART, DynamicZoneBlock.TowerPart.LOWER);
        level.setBlock(p, st, 3);
        block.setPlacedBy(level, p, st, null, ItemStack.EMPTY);
        if (level.getBlockEntity(p) instanceof DynamicZoneBlockEntity be) {
            double[] b = bounds(zone);
            int rx = (int) Math.ceil(Math.max(Math.abs(b[0] - p.getX()), Math.abs(b[1] - p.getX())));
            int rz = (int) Math.ceil(Math.max(Math.abs(b[2] - p.getZ()), Math.abs(b[3] - p.getZ())));
            be.setZoneRadii(rx, rz);
            be.syncToClients();
        }
        return true;
    }

    /** Old placement: right on a post (or next to it), facing away from the corral's bounding-box centre. */
    private static boolean placeOnPost(ServerLevel level, CorralZoneSavedData.CorralZone zone, DynamicZoneBlockEntity.DeviceKind kind,
                                       java.util.List<CorralZoneSavedData.Vertex2D> posts, int preferredIdx) {
        double[] b = bounds(zone);
        double cx = (b[0] + b[1]) * 0.5;
        double cz = (b[2] + b[3]) * 0.5;
        for (int step = 0; step < posts.size(); step++) {
            var post = posts.get((preferredIdx + step) % posts.size());
            int px = (int) Math.floor(post.x());
            int pz = (int) Math.floor(post.z());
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
                double dx = (x + 0.5) - cx;
                double dz = (z + 0.5) - cz;
                net.minecraft.core.Direction outward = Math.abs(dx) >= Math.abs(dz)
                        ? (dx >= 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST)
                        : (dz >= 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH);
                return install(level, zone, kind, p, outward);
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
