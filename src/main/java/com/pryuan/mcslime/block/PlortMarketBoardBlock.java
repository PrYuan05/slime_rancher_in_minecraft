package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.PlortMarketCalculator;
import com.pryuan.mcslime.economy.PlortMarketSavedData;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Connectable Villager Plort Market Board displaying today's live floating Emerald prices, trends,
 * connected board size (single item vs multi-block list), and nearby village buyer bonuses!
 * Right-click with any Plort to pin that species directly onto the chalkboard face (rendered by PlortMarketDisplayRenderer).
 */
public class PlortMarketBoardBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE_SOUTH = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 1.0);
    private static final VoxelShape SHAPE_NORTH = Block.box(0.0, 0.0, 15.0, 16.0, 16.0, 16.0);
    private static final VoxelShape SHAPE_EAST = Block.box(0.0, 0.0, 0.0, 1.0, 16.0, 16.0);
    private static final VoxelShape SHAPE_WEST = Block.box(15.0, 0.0, 0.0, 16.0, 16.0, 16.0);

    public PlortMarketBoardBlock(Properties properties) {
        super(properties.strength(2.0F).noOcclusion());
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
        return new PlortMarketDisplayBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case NORTH -> SHAPE_NORTH;
            case EAST -> SHAPE_EAST;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_SOUTH;
        };
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if ("mcslime".equals(key.getNamespace()) && key.getPath().endsWith("_plort")) {
            String speciesId = key.getPath().substring(0, key.getPath().length() - "_plort".length());
            SlimeSpecies species = SlimeSpecies.byId(speciesId);
            if (species != null) {
                if (level instanceof ServerLevel serverLevel
                        && level.getBlockEntity(pos) instanceof PlortMarketDisplayBlockEntity be) {
                    be.setPinnedSpecies(species, serverLevel);
                    player.sendOverlayMessage(Component.literal(
                            "§a已將看板設定為【" + stack.getHoverName().getString() + "】：今日 " + be.getDisplayPrice() + " 綠寶石"));
                }
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    private int countConnectedPanels(Level level, BlockPos pos) {
        int count = 1;
        for (Direction d : new Direction[]{Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            if (level.getBlockState(pos.relative(d)).getBlock() instanceof PlortMarketBoardBlock) {
                count++;
            }
        }
        return count;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            PlortMarketSavedData market = PlortMarketSavedData.get(serverLevel);
            market.tickDayCheck(serverLevel);
            int panels = countConnectedPanels(serverLevel, pos);
            String mode = panels >= 2 ? "相連清單看板（" + panels + " 格）" : "單格行情看板";
            player.sendSystemMessage(Component.literal("§6=== 村莊浮動晶粉市場【" + mode + "】==="));
            for (SlimeSpecies species : SlimeSpecies.values()) {
                int price = market.getCalculator().getPrice(species);
                PlortMarketCalculator.Trend trend = market.getCalculator().getTrend(species);
                int bonus = PlortIntakeBlock.computeVillageBonusPercent(serverLevel, pos, species);
                String arrow = switch (trend) {
                    case UP -> "§a▲";
                    case DOWN -> "§c▼";
                    case STABLE -> "§e—";
                };
                String bonusStr = bonus > 0 ? " §e[本村 +" + bonus + "%]" : "";
                player.sendSystemMessage(Component.literal(
                        "  §f" + species.getId().toUpperCase() + " 晶粉：§a" + price + " 綠寶石 " + arrow
                                + " §7(收購：" + species.getBuyerProfession() + ")" + bonusStr));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
