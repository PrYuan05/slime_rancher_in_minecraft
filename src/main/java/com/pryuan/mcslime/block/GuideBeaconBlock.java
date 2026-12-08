package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The spawn plateau's progression guide ("嚮導晶標"): a low round pedestal; its block entity renderer draws a slowly
 * turning holographic crystal, a soft light column tinted for the next goal's zone and a chevron pointing toward
 * it. Right-click prints the next step in chat. Unbreakable; placed by {@code SpawnPlateau} when the world starts.
 */
public class GuideBeaconBlock extends Block implements EntityBlock {
    private static final VoxelShape PEDESTAL = Block.box(1, 0, 1, 15, 10, 15);

    public GuideBeaconBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_LIGHT_BLUE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .lightLevel(s -> 12));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return PEDESTAL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GuideBeaconBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.GUIDE_BEACON.get()
                ? (l, p, s, be) -> GuideBeaconBlockEntity.serverTick(l, p, s, (GuideBeaconBlockEntity) be)
                : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && sl.getBlockEntity(pos) instanceof GuideBeaconBlockEntity be) {
            be.refresh(sl);
            GuideBeaconBlockEntity.Goal g = be.goal();
            int dist = g.hasTarget() ? (int) Math.round(Math.hypot(g.x() - pos.getX(), g.z() - pos.getZ())) : 0;
            player.sendSystemMessage(Component.translatable("message.mcslime.guide_beacon.goal." + g.id(), dist));
        }
        return InteractionResult.SUCCESS;
    }
}
