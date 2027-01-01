package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.FruitTreeSaplingBlock;
import com.pryuan.mcslime.block.ResourceNodeBlock;
import com.pryuan.mcslime.block.SlimeCropBlock;
import com.pryuan.mcslime.block.SunSapNodeBlock;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Spot;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import com.pryuan.mcslime.block.ChickenNestBlock;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.List;

/** Lays the ores, food and hens of {@link LabyrinthMap#forage} with each chunk (the chunk generator's decoration step). */
public final class LabyrinthForagePlacer {
    private LabyrinthForagePlacer() {}

    public static void decorate(WorldGenLevel level, int cx, int cz) {
        int x0 = cx << 4, z0 = cz << 4;
        for (Spot sp : LabyrinthMap.get().forage()) {
            if (sp.x() < x0 || sp.x() > x0 + 15 || sp.z() < z0 || sp.z() > z0 + 15) continue;
            BlockPos pos = new BlockPos(sp.x(), sp.y(), sp.z());
            clearPlants(level, pos, sp.kind().r);
            if (!level.getBlockState(pos).isAir()) continue;   // something else got there first
            RandomSource rng = RandomSource.create(((long) sp.x() << 32) ^ sp.z() ^ 0xF04A6EL);
            try {
                place(level, pos, sp, rng);
            } catch (RuntimeException e) {
                McSlimeMod.LOGGER.warn("[LabyrinthForage] could not place {} at {}: {}", sp.what(), pos.toShortString(), e.toString());
            }
        }
    }

    /** Tufts and flowers the buildings have on the ground make way. */
    private static void clearPlants(WorldGenLevel level, BlockPos pos, int r) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, 0, -r), pos.offset(r, 1, r))) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !s.is(Blocks.LIGHT) && s.getFluidState().isEmpty() && !s.hasBlockEntity() && s.getCollisionShape(level, p).isEmpty())
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** Lays one spot down at {@code pos} (public for the GameTest, which lays them on a test floor). */
    public static void place(WorldGenLevel level, BlockPos pos, Spot sp, RandomSource rng) {
        switch (sp.kind()) {
            case MINERAL -> node(level, pos, McSlimeBlocks.RESOURCE_NODE_MINERAL.get(), sp.what());
            case GEYSER -> node(level, pos, McSlimeBlocks.RESOURCE_NODE_GEYSER.get(), sp.what());
            case HIVE -> node(level, pos, McSlimeBlocks.RESOURCE_NODE_HIVE.get(), sp.what());
            case TREE -> tree(level, pos, sp, rng);
            case CROP -> crops(level, pos, sp, rng);
            case MOONDEW -> level.setBlock(pos, McSlimeBlocks.MOONDEW_FLOWER.get().defaultBlockState(), 2);
            case CHICKENS -> chickens(level, pos, sp.what(), rng);
        }
    }

    private static void node(WorldGenLevel level, BlockPos pos, ResourceNodeBlock block, String resource) {
        ResourceNodeBlock.NodeResource res = ResourceNodeBlock.NodeResource.valueOf(resource.toUpperCase(java.util.Locale.ROOT));
        BlockState lower = block.defaultBlockState().setValue(ResourceNodeBlock.CHARGED, true).setValue(ResourceNodeBlock.RESOURCE, res);
        level.setBlock(pos, lower, 2);
        // world generation sets no neighbours: the upper half goes in here (the block itself adds it when placed live)
        level.setBlock(pos.above(), lower.setValue(ResourceNodeBlock.HALF, DoubleBlockHalf.UPPER)
                .setValue(ResourceNodeBlock.RESOURCE, ResourceNodeBlock.NodeResource.UNSET), 2);
    }

    /** The zone's own ground under a tree or a veggie patch (a dirt-tag block, so crops keep growing on it). */
    private static BlockState soil(LabyrinthZone z) {
        Mat m = switch (z) {
            case TERRARIUM -> Mat.COBALT_GRASS;
            case LAVA -> Mat.EMBER_TURF;
            case DREAM -> Mat.SOIL;
            case WATER -> Mat.MOSS;
            default -> Mat.RAINBOW_GRASS;
        };
        BlockState st = LabyrinthChunkGenerator.state(m, z);
        return st.is(BlockTags.DIRT) ? st : Blocks.MOSS_BLOCK.defaultBlockState();
    }

    private static void tree(WorldGenLevel level, BlockPos pos, Spot sp, RandomSource rng) {
        Block b = block(sp.what());
        if (!(b instanceof FruitTreeSaplingBlock sapling)) return;
        level.setBlock(pos.below(), soil(sp.zone()), 2);
        sapling.growTree(level, pos, rng);
        if (!sp.sap()) return;
        // Sun Sap by the tree (SR2: on the Terrarium hall's trees). The fruit trees' trunks are thinner than a block, so
        // nothing hangs on them; it goes on the nearest sturdy face beside the tree instead (the wall the spot hugs,
        // or the soil block's side), the closest first
        BlockPos best = null;
        Direction bestFacing = null;
        double bestD = Double.MAX_VALUE;
        for (int dy = 0; dy <= 2; dy++) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            BlockPos at = pos.offset(dx, dy, dz);
            if (!level.getBlockState(at).isAir()) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (!SunSapNodeBlock.canAttach(level, at, d)) continue;
                double dd = dx * dx + dz * dz + dy * 0.5;
                if (dd < bestD) { bestD = dd; best = at; bestFacing = d; }
            }
        }
        if (best != null)
            level.setBlock(best, McSlimeBlocks.RESOURCE_NODE_SUN_SAP.get().defaultBlockState()
                    .setValue(SunSapNodeBlock.FACING, bestFacing).setValue(ResourceNodeBlock.CHARGED, true), 2);
    }

    /**
     * A field of wild tilled soil grown from a 3 x 3 core with an irregular edge ({@link com.pryuan.mcslime.world.FieldShape};
     * user 2026-12-19: 「灰色迷宮裡的耕地還是固定 3×3 方形改一下」), ripe plants on most of it ("…,odd_onion": a few Odd
     * Onions among them). The 3 x 3 core is laid and planted as before; the edge only grows onto solid floor with two
     * blocks of air above.
     */
    private static void crops(WorldGenLevel level, BlockPos pos, Spot sp, RandomSource rng) {
        String[] parts = sp.what().split(",");
        Block main = block(parts[0]), odd = parts.length > 1 ? block(parts[1] + "_crop") : null;
        if (!(main instanceof SlimeCropBlock)) return;
        BlockPos corner = pos.offset(-1, -1, -1);
        List<BlockPos> field = new java.util.ArrayList<>();
        for (int[] c : com.pryuan.mcslime.world.FieldShape.grow(rng, 3, 3, (x, z) -> {
            if (x >= 0 && x < 3 && z >= 0 && z < 3) return true;   // the old 3 x 3
            BlockPos g = corner.offset(x, 0, z);
            return level.getBlockState(g).isCollisionShapeFullBlock(level, g)
                    && level.getBlockState(g.above()).isAir() && level.getBlockState(g.above(2)).isAir();
        })) field.add(corner.offset(c[0], 0, c[1]));
        java.util.Set<BlockPos> core = new java.util.LinkedHashSet<>();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) core.add(pos.offset(dx, -1, dz));
        for (BlockPos g : core) if (!field.contains(g)) field.add(g);   // the 3 x 3 stays whole: the edge grows past it
        McSlimeBlocks.WILD_TILLED_SOIL.get().layField(level, field, rng.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z);
        int n = 0;
        for (BlockPos g : core) {   // five to nine ripe plants on the 3 x 3, as before
            BlockPos p = g.above();
            if (!p.equals(pos) && rng.nextInt(4) == 0 && n >= 4) continue;
            plant(level, p, main, odd, rng);
            n++;
        }
        for (BlockPos g : field) {   // and most of the outer edge
            if (core.contains(g) || rng.nextInt(4) == 0) continue;
            plant(level, g.above(), main, odd, rng);
        }
    }

    private static void plant(WorldGenLevel level, BlockPos p, Block main, @org.jspecify.annotations.Nullable Block odd, RandomSource rng) {
        Block pick = odd instanceof SlimeCropBlock && rng.nextInt(4) == 0 ? odd : main;
        level.setBlock(p, pick.defaultBlockState().setValue(SlimeCropBlock.AGE, SlimeCropBlock.MAX_AGE), 2);
    }

    private static void chickens(WorldGenLevel level, BlockPos pos, String group, RandomSource rng) {
        if (!(level instanceof ServerLevelAccessor sla)) return;
        // the flock's nest (user 2026-12-18: 「生成雞時要有雞窩」): 2 x 2 around the spot, where the floor is level
        ChickenNestBlock.Style style = switch (group) {
            case "sea" -> ChickenNestBlock.Style.SEAWEED;
            case "candied" -> ChickenNestBlock.Style.CANDIED;
            default -> ChickenNestBlock.Style.GRASS;
        };
        // the nearest north-west corner (within three blocks, a step up or down; moss carpet makes way) where a 2 x 2 nest sits on level floor
        List<BlockPos> tries = new java.util.ArrayList<>();
        for (int dy : new int[]{0, -1, 1}) for (int dx = -3; dx <= 2; dx++) for (int dz = -3; dz <= 2; dz++) tries.add(pos.offset(dx, dy, dz));
        tries.sort(java.util.Comparator.comparingDouble(q -> Math.abs(q.getX() + 0.5 - pos.getX()) + Math.abs(q.getZ() + 0.5 - pos.getZ())
                + 2 * Math.abs(q.getY() - pos.getY())));
        for (BlockPos nw : tries) {
            if (ChickenNestBlock.fits(level, nw)) {
                McSlimeBlocks.CHICKEN_NEST.get().placeNest(level, nw, style);
                break;
            }
        }
        List<EntityType<SRChickenEntity>> flock = switch (group) {
            case "sea" -> List.of(extra("sea_hen"), extra("sea_hen"), extra("sea_chick"));
            case "candied" -> List.of(extra("candied_hen"), extra("candied_hen"), extra("candied_chick"));
            default -> List.of(McSlimeEntities.HEN_HEN.get(), McSlimeEntities.HEN_HEN.get(), McSlimeEntities.ROOSTRO.get(),
                    McSlimeEntities.CHICKADOO.get());
        };
        for (EntityType<SRChickenEntity> t : flock) {
            SRChickenEntity c = t.create(sla.getLevel(), EntitySpawnReason.STRUCTURE);
            if (c == null) continue;
            c.setPersistenceRequired();
            c.setPos(pos.getX() + 0.5 + (rng.nextDouble() - 0.5) * 0.8, pos.getY() + 0.3, pos.getZ() + 0.5 + (rng.nextDouble() - 0.5) * 0.8);
            c.setYRot(rng.nextFloat() * 360.0F);
            level.addFreshEntity(c);
        }
    }

    private static EntityType<SRChickenEntity> extra(String variant) { return McSlimeEntities.EXTRA_CHICKENS.get(variant).get(); }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(McSlimeMod.MODID, id));
    }
}
