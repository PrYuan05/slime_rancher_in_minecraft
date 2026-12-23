package com.pryuan.mcslime.block;

import com.pryuan.mcslime.mechanic.disruption.PrismaStabilizing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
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
 * Unmineable Grey Labyrinth Stabilizing Gate: every Unstable Plort thrown through it becomes one Prisma Plort
 * ({@link PrismaStabilizing}).
 * <p>
 * {@link #OPEN} (placed by hand; for SR2's fixed gates) lets players walk through, which converts all the Unstable
 * Plorts they carry; it stays for good. The ones the layout places lock a vault: closed, it stops players (user 2026-12-19: 「Prisma stabilizing gate 他可以直接穿過去」) while drops and slimes still
 * pass, so it keeps stabilizing what is thrown through; once the Labyrinth is stabilized every gate is gone, like an
 * opened Shadow door ({@link #openAll}; a gate in a chunk that was away then goes on its next random tick).
 */
public class StabilizingGateBlock extends Block {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public StabilizingGateBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .dynamicShape()
                .randomTicks()
                .noOcclusion()
                .lightLevel(s -> 12));
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(OPEN, true);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return !state.getValue(OPEN) && ctx instanceof EntityCollisionContext ec && ec.getEntity() instanceof Player ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(OPEN) && com.pryuan.mcslime.progression.ProgressionSavedData.get(level).isLabyrinthStabilized()) open(level, pos);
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
        if (!(level instanceof ServerLevel sl)) return;
        if (entity instanceof ItemEntity itemEntity) stabilizeItemEntity(sl, itemEntity);
        else if (entity instanceof Player player && !player.isSpectator()) PrismaStabilizing.stabilize(sl, player, 0F);
    }

    public static boolean stabilizeItemEntity(ServerLevel sl, ItemEntity itemEntity) {
        return PrismaStabilizing.stabilize(sl, itemEntity, 0F);
    }
}
