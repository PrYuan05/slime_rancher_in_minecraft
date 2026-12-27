package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.PlortMarketSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * SR2 Market Link gadget: remotely sells plorts at current Plort Market prices and deposits
 * Emeralds directly into the player's Emerald Pouch.
 * It stands as high as SR2's (user 2026-12-26: the old one was far too low): two blocks, LOWER and UPPER, and what the model has outside them, the rim of
 * its dish and the upper end of its board. Where there is no room for that it is SMALL, one block as in older worlds, works just the same, and grows by
 * itself once there is room; a large one that something comes to stand in the way of is small again. Whichever block is broken, both go and leave one link.
 */
public class MarketLinkBlock extends Block implements SneakClickBlock {
    public enum Half implements StringRepresentable {
        SMALL, LOWER, UPPER;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Half> HALF = EnumProperty.create("half", Half.class);
    /** How often a link looks whether there is room for it, in ticks. */
    private static final int LOOK = 40;

    // After the models market_link_shell and market_link_tall (docs/art_spec_v7/facilities/build_silo.py), whose front looks to the north: dish, body, board.
    private static final VoxelShape SMALL = Shapes.or(RanchShapes.round(8, 0, 3.2), Block.box(4, 3, 3.5, 12, 11, 8), Block.box(3.5, 2.9, 7.9, 12.5, 22, 10.9), Block.box(4.8, 2.5, 10.9, 11.2, 18, 14));
    /** The large one from its lowest block's corner. */
    private static final VoxelShape TALL = Shapes.or(RanchShapes.round(13.8, 0, 5.5), RanchShapes.round(7, 5.5, 15.6), Block.box(2.3, 15.6, 1.8, 13.7, 20, 8), Block.box(0, 14.5, 8, 16, 39, 13), Block.box(2.1, 3.5, 13, 13.9, 26, 18));
    private static final VoxelShape TALL_LOWER = Shapes.join(TALL, Block.box(-16, 0, -16, 32, 16, 32), BooleanOp.AND), TALL_UPPER = Shapes.join(TALL, Block.box(-16, 16, -16, 32, 48, 32), BooleanOp.AND).move(0, -1, 0);

    public MarketLinkBlock(Properties properties) {
        super(properties.strength(2.0F).lightLevel(s -> 6).noOcclusion().randomTicks());
        registerDefaultState(defaultBlockState().setValue(HALF, Half.SMALL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(HALF);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(HALF)) {
            case SMALL -> SMALL;
            case LOWER -> TALL_LOWER;
            case UPPER -> TALL_UPPER;
        };
    }

    /** Whether a large one has room with its lowest block here. {@code byItself}: it grows into air alone, while a player may put it into short grass. */
    private boolean room(Level level, BlockPos low, boolean byItself) {
        BlockPos up = low.above();
        if (up.getY() > level.getMaxY()) return false;
        BlockState over = level.getBlockState(up);
        boolean stands = over.is(this) && over.getValue(HALF) == Half.UPPER;
        if (!stands && !(byItself ? over.isAir() : over.canBeReplaced() && over.getFluidState().isEmpty())) return false;
        for (BlockPos p : BlockPos.betweenClosed(low.offset(-1, 0, -1), low.offset(1, 2, 1))) {
            if (p.equals(low) || p.equals(up)) continue;
            VoxelShape there = level.getBlockState(p).getCollisionShape(level, p);
            if (!there.isEmpty() && Shapes.joinIsNotEmpty(there.move(p.getX() - low.getX(), p.getY() - low.getY(), p.getZ() - low.getZ()), TALL, BooleanOp.AND)) return false;
        }
        if (stands) return true;
        for (Entity e : level.getEntities((Entity) null, TALL.bounds().move(low), SiloBlock::minds)) {   // nobody is shut in or lifted up
            for (AABB box : TALL.toAabbs()) if (box.move(low).intersects(e.getBoundingBox())) return false;
        }
        return true;
    }

    private void grow(Level level, BlockPos low) {
        level.setBlock(low, defaultBlockState().setValue(HALF, Half.LOWER), 3);
        level.setBlock(low.above(), defaultBlockState().setValue(HALF, Half.UPPER), 3);
    }

    /** Looks after the link whose lowest block this is: a small one grows if it can, a large one that something stands in the way of becomes small. */
    public static void tend(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MarketLinkBlock link && state.getValue(HALF) != Half.UPPER) link.tend(level, pos, state);
    }

    private void tend(ServerLevel level, BlockPos pos, BlockState state) {
        if (!level.hasChunksAt(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) return;
        boolean tall = state.getValue(HALF) == Half.LOWER, stands = tall && isHalf(level, pos.above(), Half.UPPER), room = room(level, pos, true);
        if (room && !stands) grow(level, pos);
        if (room || !tall) return;
        level.setBlock(pos, defaultBlockState(), 3);
        if (stands) level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
    }

    private boolean isHalf(BlockGetter level, BlockPos pos, Half half) {
        BlockState state = level.getBlockState(pos);
        return state.is(this) && state.getValue(HALF) == half;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(HALF, room(ctx.getLevel(), ctx.getClickedPos(), false) ? Half.LOWER : Half.SMALL);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide() && state.getValue(HALF) == Half.LOWER) level.setBlock(pos.above(), state.setValue(HALF, Half.UPPER), 3);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (state.getValue(HALF) != Half.UPPER && !oldState.is(this)) level.scheduleTick(pos, this, LOOK);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(HALF) == Half.UPPER) {   // left over where only a part was saved, or a command took the lower one
            if (!isHalf(level, pos.below(), Half.LOWER)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3 | Block.UPDATE_SUPPRESS_DROPS);
            return;
        }
        tend(level, pos, state);
        level.scheduleTick(pos, this, LOOK);
    }

    /** Links from older worlds begin to look for room here. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (state.getValue(HALF) == Half.UPPER && !isHalf(level, pos.below(), Half.LOWER)) ticks.scheduleTick(pos, this, 1);
        return state;
    }

    /** One half is gone, whoever took it away: so goes the other, and leaves nothing behind, for the first has already given its one link. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        Half half = state.getValue(HALF);
        if (half == Half.SMALL) return;
        BlockPos other = half == Half.LOWER ? pos.above() : pos.below();
        if (isHalf(level, other, half == Half.LOWER ? Half.UPPER : Half.LOWER)) level.setBlock(other, Blocks.AIR.defaultBlockState(), 3 | Block.UPDATE_SUPPRESS_DROPS);
    }

    /** A piston may push a small one, as ever; a large one stays where it is. */
    @Override
    public @Nullable PushReaction getPistonPushReaction(BlockState state) {
        return state.getValue(HALF) == Half.SMALL ? null : PushReaction.IMMOVEABLE;
    }

    /** Lets daylight through: the machine is much smaller than its outline. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    public boolean answersSneaking(ItemStack stack) {
        return speciesOf(stack) != null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (sellPlortStack(sl, state.getValue(HALF) == Half.UPPER ? pos.below() : pos, player, stack, player.isShiftKeyDown())) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** The slime whose plort this is, or null for anything that is not for sale. */
    private static SlimeSpecies speciesOf(ItemStack stack) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!"mcslime".equals(key.getNamespace()) || !key.getPath().endsWith("_plort")) return null;
        SlimeSpecies species = SlimeSpecies.byId(key.getPath().substring(0, key.getPath().length() - "_plort".length()));
        return species != null && species.hasPlort() ? species : null;
    }

    public static boolean sellPlortStack(ServerLevel sl, BlockPos pos, Player player, ItemStack stack, boolean sellAll) {
        SlimeSpecies species = speciesOf(stack);
        if (species == null) return false;

        int count = sellAll ? stack.getCount() : 1;
        Component name = stack.getHoverName();   // a stack that is used up has none
        PlortMarketSavedData market = PlortMarketSavedData.get(sl);
        market.tickDayCheck(sl);
        int earned = market.sellPlorts(species, count);

        if (!player.getAbilities().instabuild) {
            stack.shrink(count);
        }
        player.getData(McSlimeAttachments.EMERALD_POUCH).deposit(earned);
        player.syncData(McSlimeAttachments.EMERALD_POUCH);

        BlockState link = sl.getBlockState(pos);
        double high = link.hasProperty(HALF) && link.getValue(HALF) == Half.LOWER ? 1.6 : 0.9;
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + high, pos.getZ() + 0.5,
                10, 0.25, 0.25, 0.25, 0.04);
        sl.playSound(null, pos, McSlimeSounds.UI_SELL_CHIME.get(), SoundSource.BLOCKS, 0.85F, 1.05F);
        player.sendOverlayMessage(Component.translatable("message.mcslime.market_link.sold",
                count, name, earned));
        return true;
    }
}
