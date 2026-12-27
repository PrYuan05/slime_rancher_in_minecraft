package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.PlortMarketSavedData;
import com.pryuan.mcslime.mechanic.KeyHint;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Standalone Plort Market Intake block (from Partner's machines_plan.md).
 * Right-click with any Plort (sneak for whole stack) to sell at today's live market price
 * plus a Village Buyer Bonus (+5% per nearby matching villager profession, up to +25%).
 */
public class PlortIntakeBlock extends Block implements SneakClickBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public PlortIntakeBlock(Properties properties) {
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
        return RanchShapes.INTAKE;
    }

    /**
     * The two slime-eye LEDs (model px (4.46, 17.34, 12.17) and (11.54, 17.34, 12.17); their texture ranch_led_eye.png blinks)
     * now and then give off a little green sparkle, like the garden dome's and the Plort Collector's.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        Direction f = state.getValue(FACING), r = f.getCounterClockWise();
        for (int side = -1; side <= 1; side += 2) {
            if (random.nextFloat() < 0.6F) continue;
            double lx = side * 4.05 / 16.0, lz = 4.76 / 16.0 + 0.04;
            double x = pos.getX() + 0.5 + lx * r.getStepX() + lz * f.getStepX();
            double z = pos.getZ() + 0.5 + lx * r.getStepZ() + lz * f.getStepZ();
            level.addParticle(com.pryuan.mcslime.registry.McSlimeParticles.LED_GLINT.get(), x, pos.getY() + 19.7 / 16.0, z,
                    f.getStepX() * 0.006, 0.01 + random.nextFloat() * 0.01, f.getStepZ() * 0.006);
        }
    }

    public static int computeVillageBonusPercent(ServerLevel level, BlockPos pos, SlimeSpecies species) {
        String buyerProf = species.getBuyerProfession();
        if (buyerProf == null || buyerProf.isEmpty()) return 0;
        AABB box = new AABB(pos).inflate(24.0);
        List<Villager> villagers = level.getEntitiesOfClass(Villager.class, box);
        int matching = 0;
        for (Villager v : villagers) {
            String profKey = v.getVillagerData().profession().getRegisteredName();
            if (profKey.endsWith(":" + buyerProf) || profKey.equals(buyerProf)) {
                matching++;
            }
        }
        return Math.min(25, matching * 5);
    }

    /** The slime whose plort this is, or null for anything else. */
    private static SlimeSpecies speciesOf(ItemStack stack) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!"mcslime".equals(key.getNamespace()) || !key.getPath().endsWith("_plort")) return null;
        return SlimeSpecies.byId(key.getPath().substring(0, key.getPath().length() - "_plort".length()));
    }

    @Override
    public boolean answersSneaking(ItemStack stack) {
        return speciesOf(stack) != null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        SlimeSpecies species = speciesOf(stack);
        if (species == null) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        if (level instanceof ServerLevel serverLevel) {
            int qty = player.isShiftKeyDown() ? stack.getCount() : 1;
            String name = stack.getHoverName().getString();
            if (!player.getAbilities().instabuild) {
                stack.shrink(qty);
            }
            sell(serverLevel, pos, player, species, qty, name);
        }
        return InteractionResult.SUCCESS;
    }

    /** Sell plorts at this intake (right-click, or a plort shot in by the Vacpack): emeralds to the player. */
    public static void sell(ServerLevel serverLevel, BlockPos pos, Player player, SlimeSpecies species, int qty, String name) {
        {
            PlortMarketSavedData market = PlortMarketSavedData.get(serverLevel);
            market.tickDayCheck(serverLevel);
            int baseTotal = market.sellPlorts(species, qty);
            int bonusPct = computeVillageBonusPercent(serverLevel, pos, species);
            int totalEmeralds = Math.max(1, Math.round(baseTotal * (1.0F + bonusPct / 100.0F)));

            ItemStack payout = new ItemStack(Items.EMERALD, totalEmeralds);
            player.getInventory().add(payout);
            if (!payout.isEmpty()) {   // what the inventory has no room for
                net.minecraft.world.Containers.dropItemStack(serverLevel, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, payout);
            }

            serverLevel.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.UI_SELL_CHIME.get(),
                    SoundSource.BLOCKS, 0.85F, 0.96F + serverLevel.getRandom().nextFloat() * 0.08F);
            serverLevel.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.PLORT_MARKET_COINS.get(), SoundSource.BLOCKS, 0.65F, 1.0F);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 6, 0.25, 0.2, 0.25, 0.02);

            String bonusTag = bonusPct > 0 ? " §e(村莊加成 +" + bonusPct + "%)" : "";
            player.sendOverlayMessage(Component.literal(
                    "§a售出 " + qty + "× " + name
                            + " → §2" + totalEmeralds + " 綠寶石" + bonusTag));
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.plort_intake.hint",
                    KeyHint.use(), KeyHint.sneak(), KeyHint.use()).withStyle(ChatFormatting.YELLOW));
        }
        return InteractionResult.SUCCESS;
    }
}
