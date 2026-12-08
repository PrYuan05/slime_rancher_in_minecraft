package com.pryuan.mcslime.item;

import com.pryuan.mcslime.block.UnstableWallBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * The Nullifier device: dissolves connected {@link UnstableWallBlock} barriers (BFS <= 64 blocks)
 * when activated within 3 blocks.
 */
public class NullifierItem extends Item {
    public NullifierItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        BlockPos pos = ctx.getClickedPos();
        if (ctx.getPlayer() != null && ctx.getPlayer().blockPosition().distManhattan(pos) > 5) {
            return InteractionResult.PASS;
        }
        if (sl.getBlockState(pos).getBlock() instanceof UnstableWallBlock) {
            int dissolved = UnstableWallBlock.dissolveConnectedWall(sl, pos);
            if (dissolved > 0 && ctx.getPlayer() instanceof ServerPlayer sp && sp.connection != null && !sp.isFakePlayer()) {
                sp.sendOverlayMessage(Component.translatable("message.mcslime.nullifier_dissolved", dissolved));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
