package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * 迷宮的圓石柱（SR2 塔 E 一樓的 labyrinthPillar02 和 labyrinthPillar01C）：整根是 3×3 格寬的多格方塊，
 * 十六邊的圓斷面，有圓底座和柱頭。使用者 2026-12-22：「這部分應該是柱子」。
 *
 * <p>{@link #CELL} 是 3×3 裡的哪一格，layer 是由下往上第幾層；外圈八格（和石環經過的格子）各畫落在自己格內的柱面，
 * 由 {@code scripts/sr2/round_pillar_model.py} 產生。碰撞箱照每層的半徑切。拆掉任何一格，整根一起消失。
 */
public abstract class LabyrinthRoundPillarBlock extends Block {
    /** 3×3 裡的位置，{@code dx}、{@code dz} 從柱心算。 */
    public enum Cell implements StringRepresentable {
        MIDDLE(0, 0), NORTH(0, -1), NORTH_EAST(1, -1), EAST(1, 0), SOUTH_EAST(1, 1), SOUTH(0, 1), SOUTH_WEST(-1, 1), WEST(-1, 0), NORTH_WEST(-1, -1);

        public final int dx, dz;

        Cell(int dx, int dz) {
            this.dx = dx;
            this.dz = dz;
        }

        public static Cell of(int dx, int dz) {
            for (Cell c : values()) if (c.dx == dx && c.dz == dz) return c;
            throw new IllegalArgumentException(dx + "," + dz);
        }

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final EnumProperty<Cell> CELL = EnumProperty.create("cell", Cell.class);

    /** 下粗上細的柱子，13 層。 */
    public static class Tapered extends LabyrinthRoundPillarBlock {
        public static final IntegerProperty LAYER = IntegerProperty.create("layer", 0, 12);
        private static final int[] RADII = {34, 32, 27, 24, 22, 20, 18, 17, 16, 15, 18, 31, 34};

        public Tapered(Properties properties) { super(properties, RADII); }

        @Override
        public IntegerProperty layer() { return LAYER; }
    }

    /** 70% 建築用的下粗上細柱子，9 層。 */
    public static class TaperedSmall extends LabyrinthRoundPillarBlock {
        public static final IntegerProperty LAYER = IntegerProperty.create("layer", 0, 8);
        private static final int[] RADII = {24, 19, 17, 15, 13, 11, 10, 14, 24};

        public TaperedSmall(Properties properties) { super(properties, RADII); }

        @Override
        public IntegerProperty layer() { return LAYER; }
    }

    /** 直的柱子，中段有一個直立的石環，21 層。{@link #TURN}：石環的軸從南北向順時針轉幾個 30 度。 */
    public static class Ringed extends LabyrinthRoundPillarBlock {
        public static final IntegerProperty LAYER = IntegerProperty.create("layer", 0, 20);
        public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 5);
        private static final int[] RADII = {36, 22, 18, 18, 18, 18, 18, 18, 18, 18, 21, 26, 26, 26, 26, 21, 21, 24, 26, 34, 37};

        public Ringed(Properties properties) { this(properties, RADII); }

        protected Ringed(Properties properties, int[] radii) {
            super(properties, radii);
            registerDefaultState(defaultBlockState().setValue(TURN, 0));
        }

        @Override
        public IntegerProperty layer() { return LAYER; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(TURN);
        }

        /** 石環正對玩家（最接近的 30 度）。 */
        @Override
        public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
            BlockState s = super.getStateForPlacement(ctx);
            return s == null ? null : s.setValue(TURN, Math.floorMod(Math.round(ctx.getRotation() / 30.0F), 6));
        }

        @Override
        protected BlockState rotate(BlockState state, Rotation rotation) {
            int quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90 ? 3 : 0;
            return super.rotate(state, rotation).setValue(TURN, (state.getValue(TURN) + quarter) % 6);
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            BlockState s = super.mirror(state, mirror);
            return mirror == Mirror.NONE ? s : s.setValue(TURN, (6 - state.getValue(TURN)) % 6);
        }
    }

    /** 70% 建築用的石環柱子，15 層。 */
    public static class RingedSmall extends Ringed {
        public static final IntegerProperty LAYER = IntegerProperty.create("layer", 0, 14);
        private static final int[] RADII = {25, 15, 13, 13, 13, 13, 13, 15, 18, 18, 18, 15, 17, 23, 26};

        public RingedSmall(Properties properties) { super(properties, RADII); }

        @Override
        public IntegerProperty layer() { return LAYER; }
    }

    private final VoxelShape[][] shapes;

    protected LabyrinthRoundPillarBlock(Properties properties, int[] radii) {
        super(properties);
        this.shapes = new VoxelShape[radii.length][Cell.values().length];
        for (int l = 0; l < radii.length; l++) for (Cell c : Cell.values()) shapes[l][c.ordinal()] = disc(radii[l], c);
        registerDefaultState(stateDefinition.any().setValue(CELL, Cell.MIDDLE).setValue(layer(), 0));
    }

    /** 層的屬性（兩種柱子層數不同）。建構時父類別就會用到，所以只能回傳 static 的那個。 */
    public abstract IntegerProperty layer();

    public int height() { return layer().getPossibleValues().size(); }

    /** 半徑 {@code r}（1/16 格）的圓在這一格裡的部分，切成 4 px 寬的條。 */
    private static VoxelShape disc(int r, Cell c) {
        VoxelShape out = Shapes.empty();
        for (int x = 0; x < 16; x += 4) {
            double mid = c.dx * 16 + x + 2 - 8;
            if (Math.abs(mid) >= r) continue;
            double half = Math.sqrt(r * r - mid * mid);
            double z0 = Math.max(0, 8 - half - c.dz * 16), z1 = Math.min(16, 8 + half - c.dz * 16);
            if (z1 - z0 > 0.5) out = Shapes.joinUnoptimized(out, Block.box(x, 0, z0, x + 4, 16, z1), BooleanOp.OR);
        }
        return out.optimize();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CELL, layer());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(layer())][state.getValue(CELL).ordinal()];
    }

    /** 整根柱子最底層的中心格。 */
    public BlockPos basePos(BlockPos pos, BlockState state) {
        Cell c = state.getValue(CELL);
        return pos.offset(-c.dx, -state.getValue(layer()), -c.dz);
    }

    /** 手放：點的那格是柱底中心，3×3×高度都要能放。 */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos base = ctx.getClickedPos();
        if (base.getY() + height() - 1 > level.getMaxY()) return null;
        for (int l = 0; l < height(); l++) for (Cell c : Cell.values())
            if (!level.getBlockState(base.offset(c.dx, l, c.dz)).canBeReplaced(ctx)) return null;
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        for (int l = 0; l < height(); l++) for (Cell c : Cell.values())
            if (l > 0 || c != Cell.MIDDLE)
                level.setBlock(pos.offset(c.dx, l, c.dz), state.setValue(layer(), l).setValue(CELL, c), Block.UPDATE_ALL);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        BlockPos base = basePos(pos, state);
        for (int l = 0; l < height(); l++) for (Cell c : Cell.values()) {
            BlockPos q = base.offset(c.dx, l, c.dz);
            if (!q.equals(pos) && level.getBlockState(q) == state.setValue(layer(), l).setValue(CELL, c))
                level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Cell c = state.getValue(CELL);
        BlockPos p = new BlockPos(c.dx, 0, c.dz).rotate(rotation);
        return state.setValue(CELL, Cell.of(p.getX(), p.getZ()));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Cell c = state.getValue(CELL);
        return switch (mirror) {
            case LEFT_RIGHT -> state.setValue(CELL, Cell.of(c.dx, -c.dz));
            case FRONT_BACK -> state.setValue(CELL, Cell.of(-c.dx, c.dz));
            default -> state;
        };
    }
}
