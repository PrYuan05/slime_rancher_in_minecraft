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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Unmineable Grey Labyrinth Stabilizing Gate: strips {@code UNSTABLE_EXPIRE_TICK} from
 * passing {@link ItemEntity} drops and converts {@code mcslime:unstable_prisma_matter} into
 * permanent {@code mcslime:prisma_plort}.
 * <p>
 * Closed it stops players (user 2026-12-19: 「Prisma stabilizing gate 他可以直接穿過去」) while drops and slimes still
 * pass, so it keeps stabilizing what is thrown through; once the Labyrinth is stabilized every gate is gone, like an
 * opened Shadow door ({@link #openAll}; a gate in a chunk that was away then goes on its next random tick).
 */
public class StabilizingGateBlock extends Block {
    public StabilizingGateBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .dynamicShape()
                .randomTicks()
                .noOcclusion()
                .lightLevel(s -> 12));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return ctx instanceof EntityCollisionContext ec && ec.getEntity() instanceof Player ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (com.pryuan.mcslime.progression.ProgressionSavedData.get(level).isLabyrinthStabilized()) open(level, pos);
    }

    /** The Labyrinth is stabilized: every gate the layout placed goes (their chunks are loaded for it). */
    public static int openAll(ServerLevel level) {
        int n = 0;
        for (com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech m : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().mechs())
            if (m.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.STABILIZING_GATE && open(level, new BlockPos(m.x(), m.y(), m.z()))) n++;
        return n;
    }

    private static boolean open(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof StabilizingGateBlock)) return false;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
        return true;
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
