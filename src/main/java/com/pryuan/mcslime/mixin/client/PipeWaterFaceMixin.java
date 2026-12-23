package com.pryuan.mcslime.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.pryuan.mcslime.block.LabyrinthPipeWaterBlock;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 水管含水時，朝管內的那幾面水不畫（使用者 2026-12-23：「水管要含水外部」）。水畫滿整格，管壁卻退在格子邊的後面，
 * 不擋的話從管口往裡看會先看到水。
 *
 * <p>方塊自己的遮擋形狀只夠擋側面和下面：朝上的那一面，原版只看上面那一格，躺著的管子底部還是會有一片水，所以要改這裡。
 * 只管 {@link LabyrinthPipeWaterBlock}，別的水不變。{@code require = 0}：別的模組換掉畫水的程式時找不到這裡，就照它的畫法，不會當掉。
 */
@Mixin(FluidRenderer.class)
public abstract class PipeWaterFaceMixin {
    @Inject(method = "isFaceOccludedBySelf", at = @At("HEAD"), cancellable = true, require = 0)
    private static void mcslime$pipeSide(BlockState state, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (mcslime$inward(state, direction)) cir.setReturnValue(true);
    }

    /** The first thing asked for is whether the water goes on above: over a pipe's lower wall it counts as if it did. */
    @ModifyExpressionValue(method = "tesselate", require = 0, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/block/FluidRenderer;isNeighborSameFluid(Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/world/level/material/FluidState;)Z"))
    private boolean mcslime$pipeTop(boolean goesOn, @Local(argsOnly = true) BlockState state) {
        return goesOn || mcslime$inward(state, Direction.UP);
    }

    @Unique
    private static boolean mcslime$inward(BlockState state, Direction direction) {
        return state.getBlock() instanceof LabyrinthPipeWaterBlock pipe && (pipe.inward(state) & LabyrinthPipeWaterBlock.bit(direction)) != 0;
    }
}
