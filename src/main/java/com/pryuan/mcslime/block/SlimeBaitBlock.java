package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 Slime Bait gadget: load any Fruit, Veggie, or Meat food to attract matching slimes within 16 blocks.
 */
public class SlimeBaitBlock extends Block implements EntityBlock {
    /** 彈簧上插的食物（外觀）：沒放＝空盤；水果＝波果果、蔬菜＝胡蘿蔔、肉＝母雞（SR2 三種誘餌，2026-12-09）。 */
    public enum BaitFood implements StringRepresentable {
        NONE("none"), FRUIT("fruit"), VEGGIE("veggie"), MEAT("meat");

        private final String name;

        BaitFood(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        /** SlimeBaitBlockEntity 的 dietFilter（ANY／FRUIT／VEGGIE／MEAT）→ 外觀。 */
        public static BaitFood fromFilter(String filter) {
            if (filter == null) return NONE;
            return switch (filter) {
                case "FRUIT" -> FRUIT;
                case "VEGGIE" -> VEGGIE;
                case "MEAT" -> MEAT;
                default -> NONE;
            };
        }
    }

    public static final EnumProperty<BaitFood> FOOD = EnumProperty.create("food", BaitFood.class);
    /** 母雞、胡蘿蔔朝的方向（放下時朝向玩家；模型預設朝北）。 */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public SlimeBaitBlock(Properties properties) {
        super(properties.strength(1.5F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(FOOD, BaitFood.NONE).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FOOD, FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SlimeBaitBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.SLIME_BAIT.get()
                ? (lvl, p, st, be) -> SlimeBaitBlockEntity.serverTick(lvl, p, st, (SlimeBaitBlockEntity) be)
                : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (!(sl.getBlockEntity(pos) instanceof SlimeBaitBlockEntity be)) return InteractionResult.PASS;

        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        SlimeDiet cat = SlimeFoodRegistry.getFoodCategory(id.getNamespace(), id.getPath());
        if (cat == SlimeDiet.FRUIT || cat == SlimeDiet.VEGGIE || cat == SlimeDiet.MEAT) {
            be.setDietFilter(cat.name());
            sl.setBlock(pos, state.setValue(FOOD, BaitFood.fromFilter(cat.name())), Block.UPDATE_ALL);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            sl.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 1.1F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.slime_bait.set", cat.name()));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && sl.getBlockEntity(pos) instanceof SlimeBaitBlockEntity be) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.slime_bait.status", be.getDietFilter(), com.pryuan.mcslime.mechanic.KeyHint.use()));
        }
        return InteractionResult.SUCCESS;
    }
}
