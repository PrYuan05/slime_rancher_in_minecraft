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

/** Lays {@link LabyrinthForage}'s plan down with each chunk (the chunk generator's decoration step). */
public final class LabyrinthForagePlacer {
    private LabyrinthForagePlacer() {}

    public static void decorate(WorldGenLevel level, int cx, int cz) {
        int x0 = cx << 4, z0 = cz << 4;
        for (Spot sp : LabyrinthForage.get()) {
            if (sp.x() < x0 || sp.x() > x0 + 15 || sp.z() < z0 || sp.z() > z0 + 15) continue;
            BlockPos pos = new BlockPos(sp.x(), sp.y(), sp.z());
            if (!level.getBlockState(pos).isAir()) continue;   // something else got there first
            RandomSource rng = RandomSource.create(((long) sp.x() << 32) ^ sp.z() ^ 0xF04A6EL);
            try {
                place(level, pos, sp, rng);
            } catch (RuntimeException e) {
                McSlimeMod.LOGGER.warn("[LabyrinthForage] could not place {} at {}: {}", sp.what(), pos.toShortString(), e.toString());
            }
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

    /** A 3 x 3 field of wild tilled soil with five to seven ripe plants ("…,odd_onion": a few Odd Onions among them). */
    private static void crops(WorldGenLevel level, BlockPos pos, Spot sp, RandomSource rng) {
        String[] parts = sp.what().split(",");
        Block main = block(parts[0]), odd = parts.length > 1 ? block(parts[1] + "_crop") : null;
        if (!(main instanceof SlimeCropBlock)) return;
        List<BlockPos> field = new java.util.ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) field.add(pos.offset(dx, -1, dz));
        McSlimeBlocks.WILD_TILLED_SOIL.get().layField(level, field, rng.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z);
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos p = pos.offset(dx, 0, dz);
            if ((dx != 0 || dz != 0) && rng.nextInt(4) == 0 && n >= 4) continue;
            Block pick = odd instanceof SlimeCropBlock && rng.nextInt(4) == 0 ? odd : main;
            level.setBlock(p, pick.defaultBlockState().setValue(SlimeCropBlock.AGE, SlimeCropBlock.MAX_AGE), 2);
            n++;
        }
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
