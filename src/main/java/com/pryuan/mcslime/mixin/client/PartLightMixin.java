package com.pryuan.mcslime.mixin.client;

import com.mojang.blaze3d.vertex.QuadInstance;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.model.PartLight;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 沒有開環境光遮蔽的零件（銅圈、銅邊、圓管…）每一面只有一個亮度，跨很多格的東西就一格一階。這裡讓每個角自己算（{@link PartLight}）。
 * 只管這個模組、自己不發光的方塊。{@code require = 0}：別的模組換掉算光的程式時照它的，不會當掉。
 */
@Mixin(BlockModelLighter.class)
public abstract class PartLightMixin {
    @Shadow
    public abstract int getLightCoords(BlockState state, BlockAndTintGetter level, BlockPos relativePos);

    @Unique private final int[] mcslime$around = new int[27];
    @Unique private final BlockPos.MutableBlockPos mcslime$cell = new BlockPos.MutableBlockPos();
    /** What {@link #mcslime$around} was read for; a section's region is a new object each time it is drawn anew. */
    @Unique private BlockAndTintGetter mcslime$level;
    @Unique private BlockState mcslime$state;
    @Unique private long mcslime$pos;
    @Unique private boolean mcslime$ours;

    @Inject(method = "prepareQuadFlat", at = @At("TAIL"), require = 0)
    private void mcslime$smooth(BlockAndTintGetter level, BlockState state, BlockPos pos, int lightCoords, BakedQuad quad, QuadInstance out, CallbackInfo ci) {
        if (level != mcslime$level || state != mcslime$state || pos.asLong() != mcslime$pos) mcslime$read(level, state, pos);
        if (!mcslime$ours) return;
        int own = out.getLightCoords(0);
        for (int i = 0; i < 4; i++) {
            Vector3fc at = quad.position(i);
            out.setLightCoords(i, PartLight.at(mcslime$around, own, at.x(), at.y(), at.z()));
        }
    }

    @Unique
    private void mcslime$read(BlockAndTintGetter level, BlockState state, BlockPos pos) {
        mcslime$level = level;
        mcslime$state = state;
        mcslime$pos = pos.asLong();
        mcslime$ours = state.getLightEmission(level, pos) == 0 && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(McSlimeMod.MODID);
        if (!mcslime$ours) return;
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            mcslime$cell.setWithOffset(pos, x, y, z);
            BlockState there = level.getBlockState(mcslime$cell);
            mcslime$around[PartLight.index(x, y, z)] = there.isSolidRender() ? PartLight.CLOSED : getLightCoords(there, level, mcslime$cell);
        }
    }
}
