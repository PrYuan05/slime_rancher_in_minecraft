package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.PlortMarketCalculator;
import com.pryuan.mcslime.economy.PlortMarketSavedData;
import com.pryuan.mcslime.mechanic.KeyHint;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Compact Plort Price Sign (standalone block from Partner's machines_plan.md).
 * Right-click with any Plort to pin & inspect its exact live price, trend, and village buyer bonus
 * (rendered live onto the parchment face by PlortMarketDisplayRenderer).
 */
public class PlortPriceSignBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE_SOUTH = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 2.0);
    private static final VoxelShape SHAPE_NORTH = Block.box(0.0, 0.0, 14.0, 16.0, 16.0, 16.0);
    private static final VoxelShape SHAPE_EAST = Block.box(0.0, 0.0, 0.0, 2.0, 16.0, 16.0);
    private static final VoxelShape SHAPE_WEST = Block.box(14.0, 0.0, 0.0, 16.0, 16.0, 16.0);

    public PlortPriceSignBlock(Properties properties) {
        super(properties.strength(2.0F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // like a wall sign: clicking the side of a block mounts the plaque flat on that face
        Direction clicked = context.getClickedFace();
        return this.defaultBlockState().setValue(FACING,
                clicked.getAxis().isHorizontal() ? clicked : context.getHorizontalDirection().getOpposite());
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
        if (!"mcslime".equals(key.getNamespace()) || !key.getPath().endsWith("_plort")) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        String speciesId = key.getPath().substring(0, key.getPath().length() - "_plort".length());
        SlimeSpecies species = SlimeSpecies.byId(speciesId);
        if (species == null) return InteractionResult.TRY_WITH_EMPTY_HAND;

        if (level instanceof ServerLevel serverLevel) {
            if (level.getBlockEntity(pos) instanceof PlortMarketDisplayBlockEntity be) {
                be.setPinnedSpecies(species, serverLevel);
            }
            PlortMarketSavedData market = PlortMarketSavedData.get(serverLevel);
            market.tickDayCheck(serverLevel);
            int price = market.getCalculator().getPrice(species);
            PlortMarketCalculator.Trend trend = market.getCalculator().getTrend(species);
            String arrow = trend == PlortMarketCalculator.Trend.UP ? "§a▲"
                    : (trend == PlortMarketCalculator.Trend.DOWN ? "§c▼" : "§e—");
            int bonus = PlortIntakeBlock.computeVillageBonusPercent(serverLevel, pos, species);
            player.sendOverlayMessage(Component.literal(
                    "§f" + stack.getHoverName().getString() + "：§a" + price + " 綠寶石 " + arrow
                            + " §7(收購：" + species.getBuyerProfession()
                            + (bonus > 0 ? "，本村 +" + bonus + "%" : "") + ")"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            PlortMarketSavedData market = PlortMarketSavedData.get(serverLevel);
            market.tickDayCheck(serverLevel);
            SlimeSpecies best = SlimeSpecies.PINK;
            int bestPrice = -1;
            for (SlimeSpecies sp : SlimeSpecies.sellable()) {
                int p = market.getCalculator().getPrice(sp);
                if (p > bestPrice) {
                    bestPrice = p;
                    best = sp;
                }
            }
            player.sendOverlayMessage(Component.translatable("message.mcslime.plort_price_sign.best",
                    Component.literal(best.getId().toUpperCase()).withStyle(ChatFormatting.WHITE),
                    Component.literal(String.valueOf(bestPrice)).withStyle(ChatFormatting.GREEN), KeyHint.use()).withStyle(ChatFormatting.GRAY));
        }
        return InteractionResult.SUCCESS;
    }
}
