package com.pryuan.mcslime.block;

import com.pryuan.mcslime.mechanic.KeyHint;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * 3-tiered chamfered SR2 Garden Depositor Dome (from Partner's machines_plan.md §2 & §5.3).
 * Sits on a corner paver of a 9x9 Garden Plot.
 * Right-click with any SR2 veggie or fruit tree sapling to auto-plant across the adjacent 7x7 Nutrient Soil bed!
 */
public class GardenDomeBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    /** The SR2-style dome (model garden_dome.json): rounded-square body, tapering top, intake ring on the front. */
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2.0, 0.0, 2.0, 14.0, 5.0, 14.0),     // plinth up onto the rail's raised edge
            Block.box(1.0, 5.0, 2.0, 15.0, 21.0, 14.0),
            Block.box(2.0, 5.0, 1.0, 14.0, 21.0, 15.0),    // not turned with FACING: kept symmetric
            Block.box(2.0, 21.0, 2.0, 14.0, 24.0, 14.0),
            Block.box(3.0, 24.0, 3.0, 13.0, 28.0, 13.0)
    );

    public GardenDomeBlock(Properties properties) {
        super(properties.strength(2.5F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GardenDomeBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    public static Block resolvePlantBlock(Item item) {
        if (item == McSlimeItems.SLIME_CARROT.get()) return McSlimeBlocks.SLIME_CARROT_CROP.get();
        if (item == McSlimeItems.WATER_LETTUCE.get()) return McSlimeBlocks.WATER_LETTUCE_CROP.get();
        if (item == McSlimeItems.HEART_BEET.get()) return McSlimeBlocks.HEART_BEET_CROP.get();
        if (item == McSlimeItems.OCA_OCA.get()) return McSlimeBlocks.OCA_OCA_CROP.get();
        if (item == McSlimeItems.ODD_ONION.get()) return McSlimeBlocks.ODD_ONION_CROP.get();
        if (item == McSlimeItems.SILVER_PARSNIP.get()) return McSlimeBlocks.SILVER_PARSNIP_CROP.get();
        if (item == McSlimeItems.GILDED_GINGER.get()) return McSlimeBlocks.GILDED_GINGER_CROP.get();
        if (item == McSlimeItems.TURBO_TATER.get()) return McSlimeBlocks.TURBO_TATER_CROP.get();
        if (item == McSlimeItems.POGOFRUIT.get()) return McSlimeBlocks.POGOFRUIT_SAPLING.get();
        if (item == McSlimeItems.MINT_MANGO.get()) return McSlimeBlocks.MINT_MANGO_SAPLING.get();
        if (item == McSlimeItems.CUBERRY.get()) return McSlimeBlocks.CUBERRY_SAPLING.get();
        if (item == McSlimeItems.PHASE_LEMON.get()) return McSlimeBlocks.PHASE_LEMON_SAPLING.get();
        if (item == McSlimeItems.POLARICHERRY.get()) return McSlimeBlocks.POLARICHERRY_SAPLING.get();
        if (item == McSlimeItems.POMEGRANITE.get()) return McSlimeBlocks.POMEGRANITE_SAPLING.get();
        if (item == McSlimeItems.PRICKLE_PEAR.get()) return McSlimeBlocks.PRICKLE_PEAR_SAPLING.get();
        if (item == McSlimeItems.KOOKADOBA.get()) return McSlimeBlocks.KOOKADOBA_LEAVES.get();
        if (item instanceof BlockItem bi && bi.getBlock() instanceof FruitTreeSaplingBlock) {
            return bi.getBlock();
        }
        return null;
    }

    /**
     * A Vacpack shot landing on the dome: plants one veggie (or a sapling, if the bed has no tree yet) on the
     * bed's first empty soil tile. Returns false when the item can't be planted here, leaving it unused.
     */
    public static boolean plantShot(Level level, BlockPos domePos, Item item) {
        Block plant = resolvePlantBlock(item);
        if (plant == null) return false;
        List<BlockPos> soil = findGardenSoilTiles(level, domePos);
        BlockPos target = null;
        for (BlockPos s : soil) {
            Block above = level.getBlockState(s.above()).getBlock();
            if (plant instanceof FruitTreeSaplingBlock && (above instanceof FruitTreeSaplingBlock || above instanceof FruitTreeLogBlock)) {
                return false;
            }
            if (target == null && level.isEmptyBlock(s.above())) target = s.above();
        }
        if (target == null) return false;
        level.setBlock(target, plant.defaultBlockState(), 3);
        if (level.getBlockEntity(domePos) instanceof GardenDomeBlockEntity be) {
            int planted = 0;
            for (BlockPos s : soil) if (!level.isEmptyBlock(s.above())) planted++;
            be.updateDisplay(new ItemStack(item), planted, soil.size());
        }
        level.playSound(null, target, com.pryuan.mcslime.registry.McSlimeSounds.GARDEN_DOME_PLANT.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        return true;
    }

    /** A Vacpack shot landing on bare Nutrient Soil or Farmland plants that one tile. */
    public static boolean plantOnSoil(Level level, BlockPos soilPos, Item item) {
        Block plant = resolvePlantBlock(item);
        if (plant == null || plant instanceof FruitTreeSaplingBlock || plant instanceof FruitingLeavesBlock) return false;
        BlockState soil = level.getBlockState(soilPos);
        if (!(soil.getBlock() instanceof NutrientSoilBlock) && !soil.is(net.minecraft.world.level.block.Blocks.FARMLAND)) return false;
        if (!level.isEmptyBlock(soilPos.above())) return false;
        level.setBlock(soilPos.above(), plant.defaultBlockState(), 3);
        level.playSound(null, soilPos, com.pryuan.mcslime.registry.McSlimeSounds.GARDEN_DOME_PLANT.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        return true;
    }

    /**
     * Flood-fills the single Nutrient Soil bed belonging to this dome (starts from the closest NutrientSoilBlock
     * within 2 blocks horizontally of the dome), so clearing/switching never touches neighboring gardens.
     */
    private static List<BlockPos> findGardenSoilTiles(Level level, BlockPos domePos) {
        BlockPos seed = null;
        int bestDist = Integer.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 0; dy++) {
                    BlockPos p = domePos.offset(dx, dy, dz);
                    if (level.getBlockState(p).getBlock() instanceof NutrientSoilBlock) {
                        int d = dx * dx + dz * dz + dy * dy;
                        if (d < bestDist) {
                            bestDist = d;
                            seed = p;
                        }
                    }
                }
            }
        }
        List<BlockPos> result = new ArrayList<>();
        if (seed == null) return result;
        java.util.Set<BlockPos> visited = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        visited.add(seed);
        queue.add(seed);
        while (!queue.isEmpty() && result.size() < 120) {
            BlockPos cur = queue.poll();
            result.add(cur);
            BlockPos[] neighbors = {cur.north(), cur.south(), cur.east(), cur.west()};
            for (BlockPos n : neighbors) {
                if (!visited.contains(n) && level.getBlockState(n).getBlock() instanceof NutrientSoilBlock) {
                    visited.add(n);
                    queue.add(n);
                }
            }
        }
        return result;
    }

    /** Clears all crops, saplings, and grown fruit trees (trunks, fruiting leaves, hanging fruits) on this garden. */
    private static int clearGardenPlants(Level level, List<BlockPos> soilTiles) {
        int cleared = 0;
        for (BlockPos soil : soilTiles) {
            for (int dy = 1; dy <= 7; dy++) {
                BlockPos p = soil.above(dy);
                Block b = level.getBlockState(p).getBlock();
                if (b instanceof SlimeCropBlock
                        || b instanceof FruitTreeSaplingBlock
                        || b instanceof FruitTreeLogBlock
                        || b instanceof FruitingLeavesBlock
                        || b instanceof HangingFruitBlock) {
                    level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    cleared++;
                }
            }
        }
        return cleared;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        Block plantBlock = resolvePlantBlock(stack.getItem());
        if (plantBlock == null) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            List<BlockPos> soilTiles = findGardenSoilTiles(level, pos);
            if (soilTiles.isEmpty()) {
                player.sendOverlayMessage(Component.literal("§e附近沒有找到相連的營養土！"));
                return InteractionResult.SUCCESS;
            }
            // Sneak + Right-Click with a crop/fruit/sapling: clear existing crops/tree first, then replant!
            boolean replacing = player.isShiftKeyDown();
            if (replacing) {
                clearGardenPlants(level, soilTiles);
            }

            List<BlockPos> allSoil = new ArrayList<>();
            List<BlockPos> emptySoil = new ArrayList<>();
            boolean hasExistingTree = false;
            for (BlockPos soil : soilTiles) {
                BlockPos above = soil.above();
                allSoil.add(above);
                Block aboveBlock = level.getBlockState(above).getBlock();
                if (aboveBlock instanceof FruitTreeSaplingBlock || aboveBlock instanceof FruitTreeLogBlock) {
                    hasExistingTree = true;
                }
                if (level.isEmptyBlock(above)) {
                    emptySoil.add(above);
                }
            }
            if (plantBlock instanceof FruitTreeSaplingBlock && hasExistingTree) {
                level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.65F, 1.0F);
                player.sendOverlayMessage(Component.translatable("message.mcslime.garden_dome.has_tree", KeyHint.sneak(), KeyHint.use()).withStyle(ChatFormatting.YELLOW));
                return InteractionResult.SUCCESS;
            }
            if (emptySoil.isEmpty()) {
                player.sendOverlayMessage(Component.translatable("message.mcslime.garden_dome.full",
                        KeyHint.sneak(), KeyHint.use(), KeyHint.sneak(), KeyHint.use()).withStyle(ChatFormatting.YELLOW));
                return InteractionResult.SUCCESS;
            }
            int planted = 0;
            if (plantBlock instanceof FruitTreeSaplingBlock) {
                // Plant single sapling at the true center of the nutrient soil bed
                int sumX = 0, sumZ = 0;
                for (BlockPos p : allSoil) { sumX += p.getX(); sumZ += p.getZ(); }
                double avgX = sumX / (double) allSoil.size();
                double avgZ = sumZ / (double) allSoil.size();
                BlockPos best = emptySoil.getFirst();
                double bestD = Double.MAX_VALUE;
                for (BlockPos p : emptySoil) {
                    double d = (p.getX() - avgX) * (p.getX() - avgX) + (p.getZ() - avgZ) * (p.getZ() - avgZ);
                    if (d < bestD) { bestD = d; best = p; }
                }
                level.setBlock(best, plantBlock.defaultBlockState(), 3);
                planted = 1;
            } else {
                int maxToPlant = player.getAbilities().instabuild ? emptySoil.size() : Math.min(emptySoil.size(), stack.getCount());
                for (int i = 0; i < maxToPlant; i++) {
                    level.setBlock(emptySoil.get(i), plantBlock.defaultBlockState(), 3);
                    planted++;
                }
            }
            if (!player.getAbilities().instabuild && planted > 0) {
                stack.shrink(planted);
            }
            if (level.getBlockEntity(pos) instanceof GardenDomeBlockEntity domeBe) {
                int totalSoil = soilTiles.size();
                int plantedSoil = 0;
                for (BlockPos soil : soilTiles) {
                    if (!level.isEmptyBlock(soil.above())) plantedSoil++;
                }
                domeBe.updateDisplay(new ItemStack(stack.getItem()), plantedSoil, totalSoil);
            }
            level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.GARDEN_DOME_PLANT.get(),
                    SoundSource.BLOCKS, 0.85F, 0.96F + level.getRandom().nextFloat() * 0.10F);
            level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.SLIME_AURA_SHIMMER.get(),
                    SoundSource.BLOCKS, 0.45F, 1.15F);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 16, 0.5, 0.3, 0.5, 0.04);
            }
            String action = replacing ? "已清空並更換為" : "已自動播種";
            player.sendOverlayMessage(Component.literal("§a農地圓頂" + action + " " + planted + " 格【" + stack.getHoverName().getString() + "】！"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            List<BlockPos> soilTiles = findGardenSoilTiles(level, pos);
            int totalSoil = soilTiles.size();

            // Sneak + Empty-hand Right-Click: cancel/clear all crops and fruit trees in this garden plot!
            if (player.isShiftKeyDown()) {
                int cleared = clearGardenPlants(level, soilTiles);
                if (level.getBlockEntity(pos) instanceof GardenDomeBlockEntity domeBe) {
                    domeBe.updateDisplay(ItemStack.EMPTY, 0, totalSoil);
                }
                if (cleared > 0) {
                    level.playSound(null, pos, SoundEvents.GRASS_BREAK, SoundSource.BLOCKS, 0.85F, 0.95F);
                    if (level instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.CLOUD,
                                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 14, 0.45, 0.25, 0.45, 0.03);
                    }
                    player.sendOverlayMessage(Component.literal("§e已清空耕地上的作物（共清除 " + cleared + " 個植物方塊），可重新種植！"));
                } else {
                    player.sendOverlayMessage(Component.translatable("message.mcslime.garden_dome.empty", KeyHint.use()).withStyle(ChatFormatting.GRAY));
                }
                return InteractionResult.SUCCESS;
            }

            int plantedSoil = 0;
            ItemStack detected = ItemStack.EMPTY;
            for (BlockPos soil : soilTiles) {
                var above = level.getBlockState(soil.above());
                if (!above.isAir()) {
                    plantedSoil++;
                    if (detected.isEmpty() && above.getBlock() instanceof SlimeCropBlock crop) {
                        detected = new ItemStack(crop.getHarvestItem());
                    } else if (detected.isEmpty() && above.getBlock() instanceof FruitTreeSaplingBlock sapling) {
                        detected = new ItemStack(sapling.asItem());
                    } else if (detected.isEmpty() && above.getBlock() instanceof FruitingLeavesBlock bush && bush.isBush()) {
                        detected = new ItemStack(bush.getFruitItem());
                    }
                }
            }
            if (level.getBlockEntity(pos) instanceof GardenDomeBlockEntity domeBe) {
                ItemStack icon = !detected.isEmpty() ? detected : (plantedSoil > 0 ? domeBe.getPlantedIcon() : ItemStack.EMPTY);
                domeBe.updateDisplay(icon, plantedSoil, totalSoil);
            }
            player.sendOverlayMessage(Component.translatable("message.mcslime.garden_dome.status",
                    plantedSoil, totalSoil, KeyHint.use(), KeyHint.sneak(), KeyHint.use()).withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * The two slime-eye LEDs (model garden_dome.json: x 2..4 and 12..14, y 19..21, front z 16; their texture
     * ranch_led_eye.png blinks) now and then give off a little green sparkle that drifts up.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Direction f = state.getValue(FACING), r = f.getCounterClockWise();
        for (int side = -1; side <= 1; side += 2) {
            if (random.nextFloat() < 0.6F) continue;
            double lx = side * 4.9 / 16.0, lz = 2.8 / 16.0 + 0.04;
            double x = pos.getX() + 0.5 + lx * r.getStepX() + lz * f.getStepX();
            double z = pos.getZ() + 0.5 + lx * r.getStepZ() + lz * f.getStepZ();
            level.addParticle(com.pryuan.mcslime.registry.McSlimeParticles.LED_GLINT.get(), x, pos.getY() + 23.0 / 16.0, z,
                    f.getStepX() * 0.006, 0.01 + random.nextFloat() * 0.01, f.getStepZ() * 0.006);
        }
    }
}
