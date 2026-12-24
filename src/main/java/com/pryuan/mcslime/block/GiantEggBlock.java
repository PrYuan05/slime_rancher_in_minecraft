package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.chicken.SRChickenBreed;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;

/**
 * SR2 Yolky "giant egg": a Yolky near a breeding hen makes her lay one of these. A fresh egg glows softly and, when
 * cracked, hatches five chicks of the hen's breed plus Yolky plorts. After a while it goes stale (no light) and only
 * gives a single chick.
 */
public class GiantEggBlock extends Block {
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 6);
    public static final BooleanProperty FRESH = BooleanProperty.create("fresh");
    public static final int STALE_AFTER_TICKS = 3600;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public GiantEggBlock(Properties props) {
        super(props.strength(0.6F).lightLevel(s -> s.getValue(FRESH) ? 9 : 0).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(VARIANT, 0).setValue(FRESH, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(VARIANT, FRESH); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }

    public static int variantOf(SRChickenBreed breed) { return Math.min(6, breed.ordinal()); }

    public static final String YOLKY_FAVORITE_TOY_ID = "happy_plush_bread_loaf";

    public static boolean hasBreadLoafToyNearby(ServerLevel level, BlockPos pos) {
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(pos).inflate(8.0D);
        return !level.getEntitiesOfClass(com.pryuan.mcslime.entity.toy.SlimeToyEntity.class, box,
                t -> YOLKY_FAVORITE_TOY_ID.equals(t.getToyId())).isEmpty();
    }

    public static int freshDurationTicks(ServerLevel level, BlockPos pos) {
        return hasBreadLoafToyNearby(level, pos) ? STALE_AFTER_TICKS * 2 : STALE_AFTER_TICKS;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (level instanceof ServerLevel sl && state.getValue(FRESH)) {
            sl.scheduleTick(pos, this, freshDurationTicks(sl, pos));
        }
        if (!level.isClientSide() && !moved && !old.is(this)) {
            level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.YOLKY_EGG_CREATE.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
        }
    }

    /** A fresh egg wobbles and hums now and then. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rnd) {
        if (state.getValue(FRESH) && rnd.nextInt(160) == 0) {
            level.playLocalSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, com.pryuan.mcslime.registry.McSlimeSounds.YOLKY_EGG_IDLE.get(),
                    SoundSource.BLOCKS, 0.5F, 1.0F, false);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rnd) {
        if (state.getValue(FRESH)) level.setBlock(pos, state.setValue(FRESH, false), 3);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        SRChickenBreed[] breeds = SRChickenBreed.values();
        SRChickenBreed breed = breeds[Math.min(breeds.length - 1, state.getValue(VARIANT))];
        boolean fresh = state.getValue(FRESH);
        int chicks = fresh ? 5 : 1;
        for (int i = 0; i < chicks && breed.chick != null; i++) {
            SRChickenEntity c = McSlimeEntities.getChickenType(breed.chick).create(sl, EntitySpawnReason.BREEDING);
            if (c == null) continue;
            c.setVariant(breed.chick);
            c.setRanch();
            c.setPos(pos.getX() + 0.5D + (sl.getRandom().nextDouble() - 0.5D), pos.getY() + 0.3D, pos.getZ() + 0.5D + (sl.getRandom().nextDouble() - 0.5D));
            sl.addFreshEntity(c);
        }
        if (fresh) {
            int n = 1 + sl.getRandom().nextInt(3);
            sl.addFreshEntity(new ItemEntity(sl, pos.getX() + 0.5D, pos.getY() + 0.6D, pos.getZ() + 0.5D,
                    new ItemStack(McSlimeItems.YOLKY_PLORT.get(), n)));
        } else {
            player.sendOverlayMessage(Component.translatable("message.mcslime.giant_egg_stale"));
        }
        sl.removeBlock(pos, false);
        sl.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 12, 0.3, 0.3, 0.3, 0.04);
        sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.YOLKY_EGG_BREAK.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return InteractionResult.SUCCESS;
    }
}
