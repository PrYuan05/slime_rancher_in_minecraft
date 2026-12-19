package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/**
 * Home portal (Refinery, route A M2, blueprint 3.4): the recipe gives a pair. Each player's two newest home portals
 * link to each other; a lone one leads back to the spawn plateau. Travel follows the route A dwell rule (stand on it
 * for 1.5 s), like the story portals.
 */
public class HomePortalBlock extends Block implements EntityBlock {
    public HomePortalBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(2.0F, 6.0F)
                .sound(SoundType.AMETHYST)
                .lightLevel(s -> 10)
                .noOcclusion());   // the teleporter's half-height pad since 2026-12-19: neighbours must not cull their faces
    }

    private static final net.minecraft.world.phys.shapes.VoxelShape PAD = Block.box(0, 0, 0, 16, 8, 16);

    /** The pad is half a block tall; stand on it to go home (the dwell check allows feet 0.5 below the old top). */
    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
                                                                 BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        return PAD;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HomePortalBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.HOME_PORTAL.get()
                ? (l, p, s, be) -> HomePortalBlockEntity.serverTick((ServerLevel) l, p, (HomePortalBlockEntity) be)
                : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel sl && placer instanceof ServerPlayer sp
                && sl.getBlockEntity(pos) instanceof HomePortalBlockEntity be) {
            be.setOwner(sp.getUUID());
            HomePortalBlockEntity.Pairs.get(sl).add(sp.getUUID(), net.minecraft.core.GlobalPos.of(sl.dimension(), pos));
        }
    }
}
