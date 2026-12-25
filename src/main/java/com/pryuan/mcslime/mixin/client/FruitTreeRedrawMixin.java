package com.pryuan.mcslime.mixin.client;

import com.pryuan.mcslime.client.render.tree.FruitTrees;
import com.pryuan.mcslime.client.render.tree.WildTrees;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 果樹和野外樹的葉子會照附近的樹幹和葉子長（{@link FruitTrees}、{@link WildTrees}）。放下或挖掉一塊原木或葉子時，原版只重畫緊鄰的區段，
 * 五格內其他區段的葉子也要重畫，不然區段邊界兩邊會接不上。別的方塊不受影響。
 */
@Mixin(LevelExtractor.class)
public abstract class FruitTreeRedrawMixin {
    @Shadow
    public abstract void setSectionDirty(int sectionX, int sectionY, int sectionZ);

    @Inject(method = "setBlockDirty(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)V", at = @At("TAIL"))
    private void mcslime$fruitTree(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
        FruitTrees.onBlockChanged(pos, oldState, newState, this::setSectionDirty);
        WildTrees.onBlockChanged(pos, oldState, newState, this::setSectionDirty);
    }
}
