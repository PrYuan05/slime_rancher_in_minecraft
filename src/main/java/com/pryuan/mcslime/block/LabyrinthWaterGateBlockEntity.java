package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Water gate block entity (both kinds): holds no data; the gate moves with the game time. The rectangular gate's
 * face (13 across, 17 up round its anchor, LabyrinthWaterGatePlacer.face) is an invisible wall where its pieces are
 * and air where they have gone: as they part, each cell opens once the pieces have moved far enough to leave it
 * ({@link #OPEN_AT}), and shuts again as they come back, so what stops you is what you see. A cell that shuts on a
 * player, a slime or an item first pushes it out in front of the gate. Only barrier and air cells are touched; after a
 * reload the whole face is set again from the time.
 */
public class LabyrinthWaterGateBlockEntity extends BlockEntity {
    /** The face's half width and height, as LabyrinthWaterGatePlacer.GATE_HALF / GATE_H. */
    public static final int HALF = 6, HEIGHT = 17;
    /** How far each piece moves as the gate opens, in blocks (the renderer's TRAVEL): its whole height, so wide open the way is all clear. */
    public static final float TRAVEL = 17.0F;
    /** The pieces' travel in whole blocks, as {@link #OPEN_AT} counts it. */
    public static final int STEPS = 17;

    /**
     * For each face cell, how far the pieces must have parted (in blocks, 'a' = 0 .. 'r' = 17) for it to be clear and
     * stay clear as they part further ('#': never). Row b = 0 (the foot)
     * up to 16, each row a = -6..6 along the face's clockwise side: from the SR2 meshes, by
     * docs/art_spec_v7/labyrinth/gen_water_gate.py's masks. [0] upright, [1] upside down (FLIP).
     */
    static final String[][] OPEN_AT = {
            {"kkkkjjjihfbbb", "jjjjiiihgeccc", "iiiihhhgfdddd", "hhhhgggfeceee", "ggggfffedcfff", "ffffeeedcdggg",
                    "eeeedddcbehhh", "ddddcccbcfiii", "ccccbbbcdgjjj", "bbbbbccdehkkk", "bccccddefilll", "cddddeefgjmmm",
                    "deeeeffghknnn", "effffgghilooo", "fgggghhijmppp", "ghhhhiijknqqq", "hiiiijjklorrr"},
            {"rrrnlkjiiihhh", "qqqmkjihhhggg", "pppljihgggfff", "oookihgfffeee", "nnnjhgfeeeddd", "mmmigfedddccc",
                    "lllhfedcccbbb", "kkkgedcbbbbbb", "jjjfdcbcccccc", "iiiecbcdddddd", "hhhdbcdeeeeee", "gggccdeffffff",
                    "fffcdefgggggg", "eeedefghhhhhh", "dddefghiiiiii", "cccfghijjjjjj", "bbbghijkkkkkk"}};

    /** Whether face cell (a across, b up) is clear with the pieces {@code step} blocks apart (0 shut, 17 open). */
    public static boolean clearAt(boolean flip, int a, int b, int step) {
        char c = OPEN_AT[flip ? 1 : 0][b].charAt(a + HALF);
        return step > 0 && c != '#' && c - 'a' <= step;
    }

    /** The pieces' travel at game time {@code now}, in blocks (rounded down: a cell opens a little late, never early). */
    public static int step(BlockPos pos, long now) {
        return (int) Math.floor(LabyrinthWaterGateBlock.openness(pos, now) * STEPS + 1e-4);
    }

    /** The travel the face was last set for; -1 until it has been set since loading. */
    private int faceStep = -1;

    public LabyrinthWaterGateBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_WATER_GATE.get(), pos, state);
    }

    /** What stops you in a gate's face goes with it, whatever takes it away: a round gate's parts, a rectangular one's barriers. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel sl) || !(state.getBlock() instanceof LabyrinthWaterGateBlock g)) return;
        if (!g.isDisc()) {
            Direction side = state.getValue(LabyrinthWaterGateBlock.FACING).getClockWise();
            for (int a = -HALF; a <= HALF; a++) for (int b = 0; b < HEIGHT; b++) {
                BlockPos p = pos.relative(side, a).above(b);
                if (sl.getBlockState(p).is(Blocks.BARRIER)) sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            return;
        }
        for (BlockPos p : LabyrinthWaterGateBlock.discCells(pos, state).keySet()) {
            if (sl.getBlockState(p).getBlock() instanceof LabyrinthWaterDiscPartBlock) sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, LabyrinthWaterGateBlockEntity be) {
        if (LabyrinthWaterGateBlock.startsMoving(pos, level.getGameTime()))
            level.playSound(null, pos.above(LabyrinthWaterGateBlock.MIDDLE), McSlimeSounds.LABYRINTH_WATER_GATE_MOVE.get(), SoundSource.BLOCKS, 1.5F, 1.0F);   // 24 blocks
        int step = step(pos, level.getGameTime());
        if (step == be.faceStep) return;
        if (setFace(level, pos, state.getValue(LabyrinthWaterGateBlock.FACING), state.getValue(LabyrinthWaterGateBlock.FLIP), step))
            be.faceStep = step;
    }

    /**
     * Sets the face's cells for the pieces {@code step} blocks apart: barrier where they are, air where they have
     * gone. A cell about to turn barrier with an entity in it pushes the entity out in front of the gate first. False
     * when a cell's chunk is not loaded (tried again next tick).
     */
    public static boolean setFace(ServerLevel level, BlockPos anchor, Direction facing, boolean flip, int step) {
        Direction side = facing.getClockWise();
        BlockState barrier = Blocks.BARRIER.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        boolean all = true;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int a = -HALF; a <= HALF; a++)
            for (int b = 0; b < HEIGHT; b++) {
                if (a == 0 && b == 0) continue;   // the anchor
                p.set(anchor.getX() + side.getStepX() * a, anchor.getY() + b, anchor.getZ() + side.getStepZ() * a);
                if (!level.isLoaded(p)) { all = false; continue; }
                BlockState now = level.getBlockState(p);
                boolean clear = clearAt(flip, a, b, step);
                if (clear && now == barrier) level.setBlock(p, air, Block.UPDATE_CLIENTS);
                else if (!clear && now.isAir()) {
                    pushOut(level, p.immutable(), facing);
                    level.setBlock(p, barrier, Block.UPDATE_CLIENTS);
                }
            }
        return all;
    }

    /** Moves every entity standing in {@code cell} out of it, in front of the gate (the way its face looks). */
    static void pushOut(ServerLevel level, BlockPos cell, Direction facing) {
        AABB box = new AABB(cell);
        for (Entity e : level.getEntities((Entity) null, box, en -> !en.isSpectator() && !en.noPhysics)) {
            double half = e.getBbWidth() / 2.0 + 0.05;
            double x = e.getX(), z = e.getZ();
            if (facing.getStepX() != 0) x = cell.getX() + 0.5 + facing.getStepX() * (0.5 + half);
            else z = cell.getZ() + 0.5 + facing.getStepZ() * (0.5 + half);
            e.teleportTo(x, e.getY(), z);
            e.setDeltaMovement(e.getDeltaMovement().multiply(0, 1, 0));
        }
    }
}
