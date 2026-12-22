package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * 迷宮噴泉（SR2 {@code mesh_labyGeyser01}：塔 A、塔 E、Dreamland、Waterworks、Terrarium 入口）：5×5×1 的石領圓台，
 * 中間一片波浪紋的金屬格柵。有人靠近，或每隔一陣子，水柱才從格柵往上噴（{@link LabyrinthGeyserBlockEntity}）。模型由 {@code scripts/sr2/labyrinth_geyser_model.py} 產生。
 *
 * <p>走上格柵的任何一處都會被噴起來，力道和 {@link GordoGeyserBlock} 一樣（約 22 格）；石領和金屬圈只是站得上去的地面。
 * 每一階不到 0.6 格，不用跳就走得上去。落在整座噴泉上都不會摔傷（使用者 2026-12-22）。
 *
 * <p>{@link #CELL} 是 5×5 裡的哪一格（由西到東、由北到南，中心是 12），{@link #PATINA} 是綠鏽銅（塔 A 中層）或銅（塔 E）。
 */
public class LabyrinthGeyserBlock extends Block implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 24);
    public static final BooleanProperty PATINA = BooleanProperty.create("patina");
    public static final int MIDDLE = 12;
    /** 格柵和金屬圈的頂面高度（格）。 */
    public static final double TOP = 15 / 16.0;
    /** 腳的中心離圓心多近算踩在格柵上（格）：SR2 的開口半徑 1.23。 */
    public static final double MOUTH = 1.35;
    private static final VoxelShape[] SHAPES = shapes();

    public LabyrinthGeyserBlock(Properties properties) {
        super(properties
                .mapColor(MapColor.STONE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .lightLevel(s -> s.getValue(CELL) == MIDDLE ? 9 : 0));
        registerDefaultState(stateDefinition.any().setValue(CELL, MIDDLE).setValue(PATINA, false));
    }

    public static int dx(int cell) { return cell % 5 - 2; }

    public static int dz(int cell) { return cell / 5 - 2; }

    private static int cell(int dx, int dz) { return (dz + 2) * 5 + dx + 2; }

    /** 和模型一樣的四層圓台：金屬底座、石領外緣、石領、格柵圓盤，切成 2 px 寬的條。 */
    private static VoxelShape[] shapes() {
        double[][] discs = {{39.5, 4.4}, {36.5, 7}, {35.3, 10}, {25.5, 15}};
        VoxelShape[] out = new VoxelShape[25];
        for (int c = 0; c < 25; c++) {
            VoxelShape s = Shapes.empty();
            for (double[] d : discs) for (int x = 0; x < 16; x += 2) {
                double mid = dx(c) * 16 + x + 1 - 8;
                if (Math.abs(mid) >= d[0]) continue;
                double half = Math.sqrt(d[0] * d[0] - mid * mid);
                double z0 = Math.max(0, 8 - half - dz(c) * 16), z1 = Math.min(16, 8 + half - dz(c) * 16);
                if (z1 - z0 > 0.25) s = Shapes.joinUnoptimized(s, Block.box(x, 0, z0, x + 2, d[1], z1), BooleanOp.OR);
            }
            out[c] = s.optimize();
        }
        return out;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CELL, PATINA);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(CELL)];
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }

    /** 中心格的位置。 */
    public static BlockPos middle(BlockPos pos, BlockState state) {
        int c = state.getValue(CELL);
        return pos.offset(-dx(c), 0, -dz(c));
    }

    // --- 噴 ---

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (!(entity instanceof LivingEntity living)) return;
        BlockPos mid = middle(pos, state);
        double x = living.getX() - mid.getX() - 0.5, z = living.getZ() - mid.getZ() - 0.5;
        if (living.getY() < mid.getY() + TOP - 0.05 || x * x + z * z > MOUTH * MOUTH) return;
        Vec3 cur = living.getDeltaMovement();
        if (cur.y >= GordoGeyserBlock.LAUNCH_VELOCITY_Y * 0.85D) return;
        living.setDeltaMovement(cur.x, GordoGeyserBlock.LAUNCH_VELOCITY_Y, cur.z);
        living.fallDistance = 0.0F;
        if (level instanceof ServerLevel sl) {
            if (GeyserBlock.boostSoundReady(sl, mid)) sl.playSound(null, mid, McSlimeSounds.GEYSER_BOOST.get(), SoundSource.BLOCKS, 1.0F, 0.9F);
            sl.sendParticles(ParticleTypes.SPLASH, mid.getX() + 0.5, mid.getY() + 1.05, mid.getZ() + 0.5, 40, 0.7, 0.8, 0.7, 0.2);
            sl.sendParticles(ParticleTypes.CLOUD, mid.getX() + 0.5, mid.getY() + 1.1, mid.getZ() + 0.5, 12, 0.5, 0.9, 0.5, 0.12);
        }
    }

    /** 落在噴泉上不摔傷，只免這一次；落在旁邊的地面照原本扣血。 */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
    }

    // --- 水柱（LabyrinthGeyserRenderer）和水花 ---

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CELL) == MIDDLE ? new LabyrinthGeyserBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!level.isClientSide() || type != McSlimeBlockEntities.LABYRINTH_GEYSER.get()) return null;
        return (l, p, s, be) -> {
            if (!(be instanceof LabyrinthGeyserBlockEntity geyser)) return;
            geyser.tickJet(l);
            var random = l.getRandom();
            if (geyser.height(1.0F) < 0.3F) {               // 沒在噴：偶爾冒一點熱氣
                if (random.nextInt(12) == 0)
                    l.addParticle(ParticleTypes.CLOUD, p.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.4, p.getY() + 0.9, p.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.4,
                            0.0, 0.03 + random.nextDouble() * 0.03, 0.0);
                return;
            }
            double a = random.nextDouble() * Mth.TWO_PI, r = 0.45 + random.nextDouble() * 0.7;
            l.addParticle(ParticleTypes.SPLASH, p.getX() + 0.5 + Math.cos(a) * r, p.getY() + 1.0, p.getZ() + 0.5 + Math.sin(a) * r, 0.0, 0.3, 0.0);
            if (random.nextInt(4) == 0)
                l.addParticle(ParticleTypes.CLOUD, p.getX() + 0.5 + Math.cos(a) * 0.4, p.getY() + 1.05, p.getZ() + 0.5 + Math.sin(a) * 0.4,
                        0.0, 0.2 + random.nextDouble() * 0.15, 0.0);
        };
    }

    // --- 5×5 一起放、一起拆 ---

    /** 手放：點的那格是中心，5×5 都要能放，不然整座不放。 */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        for (int c = 0; c < 25; c++)
            if (!ctx.getLevel().getBlockState(ctx.getClickedPos().offset(dx(c), 0, dz(c))).canBeReplaced(ctx)) return null;
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        for (int c = 0; c < 25; c++)
            if (c != MIDDLE) level.setBlock(pos.offset(dx(c), 0, dz(c)), state.setValue(CELL, c), Block.UPDATE_ALL);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        BlockPos mid = middle(pos, state);
        for (int c = 0; c < 25; c++) {
            BlockPos q = mid.offset(dx(c), 0, dz(c));
            if (!q.equals(pos) && level.getBlockState(q) == state.setValue(CELL, c))
                level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        int c = state.getValue(CELL);
        BlockPos p = new BlockPos(dx(c), 0, dz(c)).rotate(rotation);
        return state.setValue(CELL, cell(p.getX(), p.getZ()));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        int c = state.getValue(CELL);
        return switch (mirror) {
            case LEFT_RIGHT -> state.setValue(CELL, cell(dx(c), -dz(c)));
            case FRONT_BACK -> state.setValue(CELL, cell(-dx(c), dz(c)));
            default -> state;
        };
    }
}
