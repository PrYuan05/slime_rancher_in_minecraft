package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 3-tiered chamfered SR2 Garden Depositor Dome (from Partner's machines_plan.md §2 & §5.3).
 * Sits on a corner paver of a 9x9 Garden Plot.
 * Right-click with any SR2 veggie or fruit tree sapling to auto-plant across the adjacent 7x7 Nutrient Soil bed!
 */
public class GardenDomeBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0.5, 0.0, 0.5, 15.5, 12.5, 15.5),
            Block.box(2.0, 12.5, 2.0, 14.0, 15.0, 14.0),
            Block.box(3.5, 15.0, 3.5, 12.5, 17.5, 12.5)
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    private static Block resolvePlantBlock(Item item) {
        if (item == McSlimeItems.SLIME_CARROT.get()) return McSlimeBlocks.SLIME_CARROT_CROP.get();
        if (item == McSlimeItems.WATER_LETTUCE.get()) return McSlimeBlocks.WATER_LETTUCE_CROP.get();
        if (item == McSlimeItems.HEART_BEET.get()) return McSlimeBlocks.HEART_BEET_CROP.get();
        if (item == McSlimeItems.OCA_OCA.get()) return McSlimeBlocks.OCA_OCA_CROP.get();
        if (item == McSlimeItems.ODD_ONION.get()) return McSlimeBlocks.ODD_ONION_CROP.get();
        if (item == McSlimeItems.SILVER_PARSNIP.get()) return McSlimeBlocks.SILVER_PARSNIP_CROP.get();
        if (item instanceof BlockItem bi && bi.getBlock() instanceof FruitTreeSaplingBlock) {
            return bi.getBlock();
        }
        return null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        Block plantBlock = resolvePlantBlock(stack.getItem());
        if (plantBlock == null) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            // Find adjacent Nutrient Soil tiles (y-1 or y relative to dome)
            List<BlockPos> emptySoil = new ArrayList<>();
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    for (int dy = -1; dy <= 0; dy++) {
                        BlockPos soil = pos.offset(dx, dy, dz);
                        if (level.getBlockState(soil).getBlock() instanceof NutrientSoilBlock
                                && level.isEmptyBlock(soil.above())) {
                            emptySoil.add(soil.above());
                        }
                    }
                }
            }
            if (emptySoil.isEmpty()) {
                player.sendOverlayMessage(Component.literal("§e附近沒有空閒的營養土可以自動播種！"));
                return InteractionResult.SUCCESS;
            }
            int planted = 0;
            if (plantBlock instanceof FruitTreeSaplingBlock) {
                // Plant single sapling near the centroid of the nutrient soil bed
                int sumX = 0, sumZ = 0;
                for (BlockPos p : emptySoil) { sumX += p.getX(); sumZ += p.getZ(); }
                double avgX = sumX / (double) emptySoil.size();
                double avgZ = sumZ / (double) emptySoil.size();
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
            level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 0.9F, 1.2F);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 16, 0.5, 0.3, 0.5, 0.04);
            }
            player.sendOverlayMessage(Component.literal("§a菜園投放圓頂已自動播種 " + planted + " 格【" + stack.getHoverName().getString() + "】！"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            int totalSoil = 0, plantedSoil = 0;
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    for (int dy = -1; dy <= 0; dy++) {
                        BlockPos soil = pos.offset(dx, dy, dz);
                        if (level.getBlockState(soil).getBlock() instanceof NutrientSoilBlock) {
                            totalSoil++;
                            if (!level.isEmptyBlock(soil.above())) plantedSoil++;
                        }
                    }
                }
            }
            player.sendOverlayMessage(Component.literal(
                    "§b菜園投放圓頂：周圍營養土 " + plantedSoil + "/" + totalSoil + " 格已種植（持蔬菜或果樹樹苗右鍵可一鍵播種）"));
        }
        return InteractionResult.SUCCESS;
    }
}
