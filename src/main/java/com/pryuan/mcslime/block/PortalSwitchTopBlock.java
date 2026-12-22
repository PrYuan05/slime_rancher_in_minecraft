package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * 一比一開關台中央的白石立方體（審查者 session 2026-12-11）：看不見、只給碰撞和點擊，按它等於按下面那格的 {@link PortalSwitchBlock}。
 * 由開關台放置時（或結構生成後第一次 tick）補上，開關台被移除時一起移除；不掉落、不能破壞。
 */
public class PortalSwitchTopBlock extends Block {
    /** The centre cube: a whole block above the switch. */
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);

    public PortalSwitchTopBlock(BlockBehaviour.Properties properties) {
        super(properties.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE)
                .noOcclusion().pushReaction(PushReaction.IMMOVEABLE));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos below = pos.below();
        BlockState b = level.getBlockState(below);
        if (!(b.getBlock() instanceof PortalSwitchBlock)) return InteractionResult.PASS;
        return b.useWithoutItem(level, player, hit.withPosition(below));
    }

    /** Breaking the top part breaks the switch (creative only, neither can be broken in survival); alone it would come back. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos below = pos.below();
        if (level.getBlockState(below).getBlock() instanceof PortalSwitchBlock) HandPlacement.breakRest(level, pos, List.of(below));
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Puts the top part above a switch when that spot is free. */
    static void ensure(LevelAccessor level, BlockPos switchPos) {
        BlockPos up = switchPos.above();
        BlockState s = level.getBlockState(up);
        if (s.isAir() || s.canBeReplaced()) {
            if (!s.is(McSlimeBlocks.PORTAL_SWITCH_TOP.get())) level.setBlock(up, McSlimeBlocks.PORTAL_SWITCH_TOP.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Removes the top part when its switch goes. */
    static void clear(ServerLevel level, BlockPos switchPos) {
        BlockPos up = switchPos.above();
        if (level.getBlockState(up).is(McSlimeBlocks.PORTAL_SWITCH_TOP.get())) level.removeBlock(up, false);
    }
}
