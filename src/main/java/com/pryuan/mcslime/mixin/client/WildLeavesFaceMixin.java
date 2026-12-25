package com.pryuan.mcslime.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.pryuan.mcslime.client.render.tree.WildTrees;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 焦木和圓紅杉的樹葉方塊是不透明的整塊，原版會省掉旁邊方塊貼著它的那一面。野外的樹葉改成一片片以後（{@link WildTrees}），
 * 從葉縫會看到那個洞，所以那一面要照畫。灰色迷宮裡的樹葉還是整塊，不變。{@code require = 0}：找不到這裡時照原版，不會當掉。
 */
@Mixin(Block.class)
public abstract class WildLeavesFaceMixin {
    @ModifyExpressionValue(require = 0,
            method = "shouldRenderFace(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Z",
            at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/world/level/block/state/BlockState;getFaceOcclusionShape(Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
    private static VoxelShape mcslime$behindLeaves(VoxelShape occluder, @Local(argsOnly = true, ordinal = 1) BlockState neighbor) {
        return occluder == Shapes.block() && WildTrees.showsWhatIsBehind(neighbor) ? Shapes.empty() : occluder;
    }
}
