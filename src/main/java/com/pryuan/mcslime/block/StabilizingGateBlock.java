package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeDataComponents;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * Unmineable Grey Labyrinth Stabilizing Gate: strips {@code UNSTABLE_EXPIRE_TICK} from
 * passing {@link ItemEntity} drops and converts {@code mcslime:unstable_prisma_matter} into
 * permanent {@code mcslime:prisma_plort}.
 */
public class StabilizingGateBlock extends Block {
    public StabilizingGateBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noCollision()
                .noOcclusion()
                .lightLevel(s -> 12));
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean intersects) {
        super.entityInside(state, level, pos, entity, applier, intersects);
        if (level instanceof ServerLevel sl && entity instanceof ItemEntity itemEntity) {
            stabilizeItemEntity(sl, itemEntity);
        }
    }

    public static boolean stabilizeItemEntity(ServerLevel sl, ItemEntity itemEntity) {
        ItemStack stack = itemEntity.getItem();
        if (stack.isEmpty()) return false;
        boolean changed = false;

        if (stack.is(McSlimeItems.UNSTABLE_PRISMA_MATTER.get())) {
            ItemStack converted = new ItemStack(McSlimeItems.PRISMA_PLORT.get(), stack.getCount());
            itemEntity.setItem(converted);
            changed = true;
        } else if (stack.has(McSlimeDataComponents.UNSTABLE_EXPIRE_TICK.get())) {
            ItemStack copy = stack.copy();
            copy.remove(McSlimeDataComponents.UNSTABLE_EXPIRE_TICK.get());
            itemEntity.setItem(copy);
            changed = true;
        }

        if (changed) {
            sl.playSound(null, itemEntity.blockPosition(), com.pryuan.mcslime.registry.McSlimeSounds.STABILIZING_GATE_STABILIZE.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
            sl.sendParticles(ParticleTypes.END_ROD,
                    itemEntity.getX(), itemEntity.getY() + 0.3, itemEntity.getZ(),
                    14, 0.25, 0.25, 0.25, 0.05);
        }
        return changed;
    }
}
