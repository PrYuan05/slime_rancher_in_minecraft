package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * SR2's round gem door in the Sky's tower D (objLabyrinthPlortDoor02Small), the way into the switch room. Three statues feed it: the gem of
 * each ({@link LabyrinthTowerGemBlock}) lights over the door, and with the third the stone turns a quarter round to the right and goes
 * down into the floor ({@link GemDoorMove}); the round hole stays. User 2026-12-24: 「都照 SR2 改」.
 *
 * <p>It fills the same 5 x 5 x 2 blocks as the {@link LabyrinthRoundDoorBlock} and counts them alike, but opens only for its GateId
 * ({@link LabyrinthTowerGemDoorBlockEntity}): no button and no redstone moves it.
 */
public class LabyrinthTowerGemDoorBlock extends LabyrinthRoundDoorBlock {
    private static final List<Map<Direction, VoxelShape>> OPEN = shapes(false), SHUT = shapes(true);

    public LabyrinthTowerGemDoorBlock(Properties properties) {
        super(properties);
    }

    /** What stands in the way in each part: the hole's frame, two blocks deep; shut, the stone as well, 10 px thick in the front's middle. */
    private static List<Map<Direction, VoxelShape>> shapes(boolean shut) {
        List<Map<Direction, VoxelShape>> out = new ArrayList<>();
        for (int part : PART.getPossibleValues()) {                       // of a door that faces north: seen from the front, x runs to the left
            VoxelShape s = shut && behind(part) == 0 ? Block.box(0, 0, 3, 16, 16, 13) : Shapes.empty();
            for (double[] b : GemDoorMove.frame(SIZE, right(part), row(part))) s = Shapes.or(s, Block.box(16 - b[2], b[1], 0, 16 - b[0], b[3], 16));
            out.add(Shapes.rotateHorizontal(s.optimize()));
        }
        return out;
    }

    /** The row a part lies in, from the floor up. */
    static int row(int part) {
        return up(part) + SIZE / 2;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(GATE) == Gate.OPEN ? OPEN : SHUT).get(state.getValue(PART)).get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == FOOT ? new LabyrinthTowerGemDoorBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != McSlimeBlockEntities.LABYRINTH_TOWER_GEM_DOOR.get()) return null;
        if (!level.isClientSide()) return (l, p, s, be) -> ((LabyrinthTowerGemDoorBlockEntity) be).serverTick((ServerLevel) l);
        return state.getValue(GATE) != Gate.SINKING ? null : (l, p, s, be) -> ((LabyrinthTowerGemDoorBlockEntity) be).dust();
    }
}
