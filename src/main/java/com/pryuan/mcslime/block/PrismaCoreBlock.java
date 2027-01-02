package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The heart of the Prisma Core, the one block of it that does something. SR2's core lies splashed over the middle of its hall until the labyrinth is purified; from
 * then on a smaller, round one floats there. Which of the two it is stands in the heart's own state, so it is kept with the world; and once a second the heart looks
 * whether it is still the right one ({@link PrismaCoreBlockEntity}), so a hall far from the winner, an old world and a command all come right by themselves.
 * <p>
 * The body is drawn round the heart by {@code client/render/PrismaCoreRenderer}. What one bumps into are {@link PrismaCoreSkinBlock}s; where they lie is read from the
 * two structure files that {@code scripts/sr2/prisma_core_body.py} makes, together with the body's meshes.
 */
public class PrismaCoreBlock extends Block implements EntityBlock {
    /** False: splashed, as before the last battle. */
    public static final BooleanProperty CALM = BooleanProperty.create("calm");
    /** Towards the way into the hall. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final Identifier SPLASHED_CELLS = McSlimeMod.id("sr2_bld/core_hall_core"), CALM_CELLS = McSlimeMod.id("sr2_bld/core_hall_core_after");
    /** Two corners of a box round either body, in blocks from the middle of the heart, for a heart that faces east. */
    private static final Vec3 LOW = new Vec3(-7.2, -13.5, -17.6), HIGH = new Vec3(9.3, 14.2, 7.8);
    /** How far under the heart the hall's floor begins: nobody is ever put lower. */
    static final int FLOOR = 9;
    /** No neighbour is told: nothing that hangs or stands near the core falls off when it changes. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** How long somebody floats who stood on it when it changed, in ticks. */
    private static final int FLOATS = 200;
    /** The places round one, the nearest first and of those the lower ones. */
    private static final List<Vec3i> NEAR = near(14);

    public PrismaCoreBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CALM, false).setValue(FACING, Direction.SOUTH));
    }

    private static List<Vec3i> near(int far) {
        List<Vec3i> all = new ArrayList<>();
        for (int x = -far; x <= far; x++) for (int y = -far; y <= far; y++) for (int z = -far; z <= far; z++)
            if (x * x + y * y + z * z <= far * far) all.add(new Vec3i(x, y, z));
        all.sort(Comparator.comparingInt((Vec3i v) -> v.getX() * v.getX() + v.getY() * v.getY() + v.getZ() * v.getZ()).thenComparingInt(Vec3i::getY));
        return List.copyOf(all);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CALM, FACING);
    }

    /** The place that lies {@code (x, y, z)} from the middle of a heart that faces east, for one that faces {@code front}. */
    public static Vec3 turned(Direction front, Vec3 v) {
        int x = front.getStepX(), z = front.getStepZ();
        return new Vec3(v.x * x - v.z * z, v.y, v.x * z + v.z * x);
    }

    /** All the room that the core takes, in either shape. */
    public static AABB room(BlockPos heart, Direction front) {
        return new AABB(turned(front, LOW), turned(front, HIGH)).move(Vec3.atCenterOf(heart));
    }

    private static boolean isBody(BlockState state) {
        return state.getBlock() instanceof PrismaCoreSkinBlock || state.getBlock() instanceof PrismaCoreBlock;
    }

    /** What stands where round this heart in one of its two shapes: the skin, the hidden lights and the heart itself. Empty when the file is missing. */
    static Map<BlockPos, BlockState> cells(ServerLevel level, BlockPos heart, Direction front, boolean calm) {
        Map<BlockPos, BlockState> cells = new HashMap<>();
        StructureTemplate file = level.getStructureTemplateManager().get(calm ? CALM_CELLS : SPLASHED_CELLS).orElse(null);
        if (file == null) return cells;
        for (Rotation turn : Rotation.values()) {
            StructurePlaceSettings turned = new StructurePlaceSettings().setRotation(turn);
            List<StructureTemplate.StructureBlockInfo> hearts = file.filterBlocks(BlockPos.ZERO, turned, McSlimeBlocks.PRISMA_CORE.get());
            if (hearts.isEmpty() || hearts.getFirst().state().getValue(FACING) != front) continue;
            BlockPos corner = heart.subtract(hearts.getFirst().pos());
            for (Block kind : List.of(McSlimeBlocks.PRISMA_CORE_SKIN.get(), Blocks.LIGHT, McSlimeBlocks.PRISMA_CORE.get()))
                for (StructureTemplate.StructureBlockInfo cell : file.filterBlocks(corner, turned, kind)) cells.put(cell.pos(), cell.state());
        }
        return cells;
    }

    /** Makes the whole core the one that is asked for, puts back what of its skin is missing, and lets out whoever is inside it. Waits while part of it is not loaded. */
    static void tend(ServerLevel level, PrismaCoreBlockEntity heart, boolean calm) {
        BlockPos pos = heart.getBlockPos();
        Direction front = heart.getBlockState().getValue(FACING);
        AABB room = room(pos, front), all = room.inflate(1);
        if (!level.hasChunksAt(BlockPos.containing(all.getMinPosition()), BlockPos.containing(all.getMaxPosition()))) return;
        Map<BlockPos, BlockState> now = heart.cells(level, calm);
        if (now.isEmpty()) return;
        boolean changes = heart.getBlockState().getValue(CALM) != calm;
        for (BlockPos p : heart.cells(level, !calm).keySet())
            if (!now.containsKey(p) && isBody(level.getBlockState(p))) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        now.forEach((p, state) -> {
            BlockState there = level.getBlockState(p);
            if (there != state && (there.isAir() || there.is(Blocks.LIGHT) || isBody(there))) level.setBlock(p, state, QUIET);
        });
        if (changes)
            for (ServerPlayer player : level.players())   // what they stood on is gone
                if (!player.isSpectator() && room.inflate(1.5).intersects(player.getBoundingBox())) player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, FLOATS, 0, true, false, false));
        for (Entity inside : level.getEntities((Entity) null, room, e -> isInside(level, e))) letOut(level, pos, inside);
    }

    /** Whether part of it is in the core's skin. Those that go through everything are left alone, and those that ride go with what they ride. */
    static boolean isInside(BlockGetter level, Entity e) {
        if (e.noPhysics || e.isSpectator() || e.isPassenger()) return false;
        AABB box = e.getBoundingBox().deflate(1e-3);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.getMinPosition()), BlockPos.containing(box.getMaxPosition()))) {
            BlockState state = level.getBlockState(p);
            if (isBody(state) && box.minY < p.getY() + state.getCollisionShape(level, p).max(Direction.Axis.Y)) return true;
        }
        return false;
    }

    private static void letOut(ServerLevel level, BlockPos heart, Entity e) {
        for (Vec3i way : NEAR) {
            if (e.getY() + way.getY() < heart.getY() - FLOOR || !level.noBlockCollision(e, e.getBoundingBox().move(way.getX(), way.getY(), way.getZ()))) continue;
            e.teleportTo(e.getX() + way.getX(), e.getY() + way.getY(), e.getZ() + way.getZ());
            e.resetFallDistance();
            return;
        }
    }

    /** Without its heart nothing is left of it. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        com.pryuan.mcslime.mechanic.corefight.CoreFightHall.leave(level, pos, state.getValue(FACING));
        cells(level, pos, state.getValue(FACING), state.getValue(CALM)).forEach((p, cell) -> {
            if (isBody(level.getBlockState(p)) || cell.is(Blocks.LIGHT) && level.getBlockState(p) == cell) level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        });
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PrismaCoreBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != McSlimeBlockEntities.PRISMA_CORE.get()) return null;
        return (l, p, s, heart) -> ((PrismaCoreBlockEntity) heart).tick((ServerLevel) l);
    }
}
