package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.RefinerySavedData;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * SR2 Refinery Link gadget: remotely deposits plorts directly into the global {@link RefinerySavedData}.
 */
public class RefineryLinkBlock extends Block implements SneakClickBlock {
    public RefineryLinkBlock(Properties properties) {
        super(properties.strength(2.0F).lightLevel(s -> 6).noOcclusion());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return RanchShapes.REFINERY_LINK;
    }

    /** Lets daylight through: the machine is much smaller than its outline. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    public boolean answersSneaking(ItemStack stack) {
        return isRefineryResource(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (depositPlortStack(sl, pos, player, stack, player.isShiftKeyDown())) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    public static final java.util.Set<String> ALL_21_SR2_RESOURCES = java.util.Set.of(
            "dream_bubble", "aqua_glass", "tin_petal", "black_indigonium",
            "lightning_mote", "storm_glass",
            "jellystone", "deep_brine", "primordy_oil", "silky_sand", "radiant_ore",
            "strange_diamond", "slime_fossil", "lava_dust", "magma_comb", "drift_crystal",
            "wild_honey", "buzz_wax", "sun_sap", "royal_jelly", "perfect_snowflake"
    );

    private static boolean isRefineryResource(Identifier key) {
        if (!"mcslime".equals(key.getNamespace())) return false;
        String p = key.getPath();
        return p.endsWith("_plort") || ALL_21_SR2_RESOURCES.contains(p);
    }

    public static boolean depositPlortStack(ServerLevel sl, BlockPos pos, Player player, ItemStack stack, boolean depositAll) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!isRefineryResource(key)) {
            return false;
        }
        int count = depositAll ? stack.getCount() : 1;
        Component name = stack.getHoverName();   // a stack that is used up has none
        int total = RefinerySavedData.get(sl).deposit(key.toString(), count);

        if (!player.getAbilities().instabuild) {
            stack.shrink(count);
        }
        sl.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                10, 0.25, 0.25, 0.25, 0.05);
        sl.playSound(null, pos, McSlimeSounds.REFINERY_CRAFT.get(), SoundSource.BLOCKS, 0.65F, 1.3F);
        player.sendOverlayMessage(Component.translatable("message.mcslime.refinery_link.deposited",
                count, name, total));
        return true;
    }
}
