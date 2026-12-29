package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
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

import java.util.HashMap;
import java.util.Map;

/**
 * 迷宮噴泉（SR2 {@code mesh_labyGeyser01}：塔 A、塔 E、Dreamland、Waterworks、Terrarium 入口）：5×5×1 的石領圓台，
 * 中間一片波浪紋的金屬格柵。有人靠近，或每隔一陣子，水柱才從格柵往上噴（{@link LabyrinthGeyserBlockEntity}）。模型由 {@code scripts/sr2/labyrinth_geyser_model.py} 產生。
 *
 * <p>走上格柵的任何一處都會被噴起來，力道和 {@link GordoGeyserBlock} 一樣（約 22 格），除非這一座的中心格另外寫了要推多高
 * （{@link LabyrinthGeyserBlockEntity#setLift}）；石領和金屬圈只是站得上去的地面。
 * 每一階不到 0.6 格，不用跳就走得上去。落在整座噴泉上都不會摔傷（使用者 2026-12-22）；被噴起來之後，第一次落地在哪裡都不扣血（2026-12-23）。
 * 另外寫了要推多高的那幾座在深井底，跳進井裡的人落在井底哪裡也都不扣血（{@link LabyrinthGeyserBlockEntity#catches}）。
 *
 * <p>3×3 的小噴泉是 {@link LabyrinthGeyserSmallBlock}：同一個形狀、同樣的力道，縮成 {@link #scale()} 倍。
 *
 * <p>{@link #CELL} 是 5×5 裡的哪一格（由西到東、由北到南，中心是 12），{@link #PATINA} 是綠鏽銅（塔 A 中層）或銅（塔 E）。
 */
public class LabyrinthGeyserBlock extends Block implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 24);
    public static final BooleanProperty PATINA = BooleanProperty.create("patina");
    /** 整座往東南移半格，中心落在中心格的東南角：放在寬度是偶數格的圓台上（黃金房的圓柱）。只有大噴泉有，只由程式放，不能轉向。 */
    public static final BooleanProperty ON_CORNER = BooleanProperty.create("on_corner");
    public static final int MIDDLE = 12;
    /** 格柵和金屬圈的頂面高度（格）。 */
    public static final double TOP = 15 / 16.0;
    /** 腳的中心離圓心多近算踩在格柵上（格）：SR2 的開口半徑 1.23。 */
    public static final double MOUTH = 1.35;
    private static final VoxelShape[] SHAPES = shapes(5, 1.0), CORNER_SHAPES = shapes(5, 1.0, 8);

    public LabyrinthGeyserBlock(Properties properties) {
        super(properties
                .mapColor(MapColor.STONE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .lightLevel(s -> s.getBlock() instanceof LabyrinthGeyserBlock g && s.getValue(g.cells()) == g.middle() ? 9 : 0));
        BlockState first = stateDefinition.any().setValue(cells(), middle()).setValue(PATINA, false);
        registerDefaultState(first.hasProperty(ON_CORNER) ? first.setValue(ON_CORNER, false) : first);
    }

    // --- 大小：小噴泉只換這幾個。建構時就會問到，所以是方法不是欄位 ---

    /** 哪一格的屬性，0 到 寬×寬−1。 */
    IntegerProperty cells() { return CELL; }

    /** 幾格寬。 */
    int wide() { return 5; }

    /** 是大噴泉的幾倍。 */
    public double scale() { return 1.0; }

    VoxelShape[] boxes() { return SHAPES; }

    public final int middle() { return wide() * wide() / 2; }

    /** 是中心格，水柱在這一格。噴泉換位置時，舊的中心格直接變成新噴泉的別格，遊戲會留著那一格的方塊實體，所以要看狀態。 */
    final boolean isMiddle(BlockState state) { return state.getValue(cells()) == middle(); }

    public static boolean onCorner(BlockState state) { return state.getValueOrElse(ON_CORNER, false); }

    /** 圓心離中心格的西北角多遠（格），東西和南北一樣。 */
    public static double centre(BlockState state) { return onCorner(state) ? 1.0 : 0.5; }

    /** 格柵的頂面高度（格）。 */
    public final double top() { return TOP * scale(); }

    final int dx(int cell) { return cell % wide() - wide() / 2; }

    final int dz(int cell) { return cell / wide() - wide() / 2; }

    private int cell(int dx, int dz) { return (dz + wide() / 2) * wide() + dx + wide() / 2; }

    /** 和模型一樣的四層圓台：金屬底座、石領外緣、石領、格柵圓盤，切成 2 px 寬的條。 */
    static VoxelShape[] shapes(int wide, double scale) {
        return shapes(wide, scale, 0);
    }

    /**
     * 同上，圓心往東南移 {@code off} px。每一格只管自己這格裡的，凸出整座的那一點歸東邊和南邊的格：
     * 遊戲找碰撞時會看伸過來的正鄰格，不看斜角的，所以不能把每格的形狀直接平移。
     */
    static VoxelShape[] shapes(int wide, double scale, int off) {
        double[][] discs = {{39.5, 4.4}, {36.5, 7}, {35.3, 10}, {25.5, 15}};
        VoxelShape[] out = new VoxelShape[wide * wide];
        for (int c = 0; c < out.length; c++) {
            VoxelShape s = Shapes.empty();
            int dx = c % wide - wide / 2, dz = c / wide - wide / 2;
            int toX = dx == wide / 2 ? 16 + off : 16, toZ = dz == wide / 2 ? 16 + off : 16;
            for (double[] d : discs) for (int x = 0; x < toX; x += 2) {
                double mid = dx * 16 + x + 1 - 8 - off, r = d[0] * scale;
                if (Math.abs(mid) >= r) continue;
                double half = Math.sqrt(r * r - mid * mid);
                double z0 = Math.max(0, 8 + off - half - dz * 16), z1 = Math.min(toZ, 8 + off + half - dz * 16);
                if (z1 - z0 > 0.25) s = Shapes.joinUnoptimized(s, Block.box(x, 0, z0, x + 2, d[1] * scale, z1), BooleanOp.OR);
            }
            out[c] = s.optimize();
        }
        return out;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(cells(), PATINA);
        if (wide() == 5) builder.add(ON_CORNER);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return (onCorner(state) ? CORNER_SHAPES : boxes())[state.getValue(cells())];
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
    public final BlockPos middle(BlockPos pos, BlockState state) {
        int c = state.getValue(cells());
        return pos.offset(-dx(c), 0, -dz(c));
    }

    // --- 噴 ---

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (!(entity instanceof LivingEntity living)) return;
        BlockPos mid = middle(pos, state);
        if (level.getBlockEntity(mid) instanceof LabyrinthGeyserBlockEntity geyser && geyser.asleep()) return;
        double cx = mid.getX() + centre(state), cz = mid.getZ() + centre(state), x = living.getX() - cx, z = living.getZ() - cz;
        double k = scale(), mouth = MOUTH * k;
        if (living.getY() < mid.getY() + top() - 0.05 || x * x + z * z > mouth * mouth) return;
        Vec3 cur = living.getDeltaMovement();
        double up = speed(level, mid);
        if (cur.y >= up * 0.85D) return;
        living.setDeltaMovement(cur.x, up, cur.z);
        living.fallDistance = 0.0F;
        if (level instanceof ServerLevel sl) {
            if (GeyserBlock.boostSoundReady(sl, mid)) sl.playSound(null, mid, McSlimeSounds.GEYSER_BOOST.get(), SoundSource.BLOCKS, 1.0F, 0.9F);
            sl.sendParticles(ParticleTypes.SPLASH, cx, mid.getY() + 1.05 * k, cz, 40, 0.7 * k, 0.8, 0.7 * k, 0.2);
            sl.sendParticles(ParticleTypes.CLOUD, cx, mid.getY() + 1.1 * k, cz, 12, 0.5 * k, 0.9, 0.5 * k, 0.12);
        }
    }

    /**
     * 被噴起來的，第一次落地不扣血，落在哪裡都一樣（使用者 2026-12-23：「不扣血」；SR2 沒有摔落傷害）。用的是原版風彈的免摔傷：
     * 落地一次就取消，掉進水裡也會取消；起點記在世界底下，所以落得比噴泉低也不扣。
     *
     * <p>不寫在 {@link #stepOn}：玩家的移動由客戶端送來，踩上去和飛起來可能擠在伺服器的同一刻，那一刻結束時人已經在空中，
     * stepOn 不會執行。這裡會把那一刻經過的每一段都算進來。
     */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean intersects) {
        super.entityInside(state, level, pos, entity, applier, intersects);
        if (entity instanceof LivingEntity living && living.getKnownMovement().y > 0 && living.getKnownMovement().y > speed(level, middle(pos, state)) / 2)
            living.setIgnoreFallDamageFromCurrentImpulse(true, new Vec3(living.getX(), level.getMinY() - 1, living.getZ()));
    }

    /** 這一座往上噴的初速，格／刻。 */
    private static double speed(Level level, BlockPos mid) {
        return level.getBlockEntity(mid) instanceof LabyrinthGeyserBlockEntity geyser ? geyser.speed() : GordoGeyserBlock.LAUNCH_VELOCITY_Y;
    }

    /** 落在噴泉上不摔傷；沒被噴起來、自己摔在旁邊地面的照原本扣血。 */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
    }

    // --- 水柱（LabyrinthGeyserRenderer）和水花 ---

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(cells()) == middle() ? new LabyrinthGeyserBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != McSlimeBlockEntities.LABYRINTH_GEYSER.get() || !isMiddle(state)) return null;
        if (!level.isClientSide()) return (l, p, s, be) -> {
            if (be instanceof LabyrinthGeyserBlockEntity geyser && geyser.lift() > 0) l.players().forEach(geyser::catches);
        };
        return (l, p, s, be) -> {
            if (!(be instanceof LabyrinthGeyserBlockEntity geyser)) return;
            geyser.tickJet(l);
            GeyserSounds.near(l, p, geyser);
            if (geyser.asleep()) return;
            double q = scale(), cx = p.getX() + centre(s), cz = p.getZ() + centre(s);
            var random = l.getRandom();
            if (geyser.height(1.0F) < 0.3F) {               // 沒在噴：偶爾冒一點熱氣
                if (random.nextInt(12) == 0)
                    l.addParticle(ParticleTypes.CLOUD, cx + (random.nextDouble() - 0.5) * 1.4 * q, p.getY() + 0.9 * q, cz + (random.nextDouble() - 0.5) * 1.4 * q,
                            0.0, 0.03 + random.nextDouble() * 0.03, 0.0);
                return;
            }
            double a = random.nextDouble() * Mth.TWO_PI, r = (0.45 + random.nextDouble() * 0.7) * q;
            l.addParticle(ParticleTypes.SPLASH, cx + Math.cos(a) * r, p.getY() + q, cz + Math.sin(a) * r, 0.0, 0.3, 0.0);
            if (random.nextInt(4) == 0)
                l.addParticle(ParticleTypes.CLOUD, cx + Math.cos(a) * 0.4 * q, p.getY() + 1.05 * q, cz + Math.sin(a) * 0.4 * q,
                        0.0, 0.2 + random.nextDouble() * 0.15, 0.0);
        };
    }

    // --- 整座一起放、一起拆 ---

    /** 整座的每一格，中心在 {@code mid}。 */
    public final Map<BlockPos, BlockState> cells(BlockPos mid) {
        return cells(mid, false);
    }

    /** 同上；{@code corner}：圓心在 {@code mid} 的東南角。 */
    public final Map<BlockPos, BlockState> cells(BlockPos mid, boolean corner) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        BlockState one = corner ? defaultBlockState().setValue(ON_CORNER, true) : defaultBlockState();
        for (int c = 0; c < boxes().length; c++) out.put(mid.offset(dx(c), 0, dz(c)), one.setValue(cells(), c));
        return out;
    }

    /** 手放：點的那格是中心，整座的每一格都要能放，不然不放。 */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        for (int c = 0; c < boxes().length; c++)
            if (!ctx.getLevel().getBlockState(ctx.getClickedPos().offset(dx(c), 0, dz(c))).canBeReplaced(ctx)) return null;
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        for (int c = 0; c < boxes().length; c++)
            if (c != middle()) level.setBlock(pos.offset(dx(c), 0, dz(c)), state.setValue(cells(), c), Block.UPDATE_ALL);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        BlockPos mid = middle(pos, state);
        for (int c = 0; c < boxes().length; c++) {
            BlockPos q = mid.offset(dx(c), 0, dz(c));
            if (!q.equals(pos) && level.getBlockState(q) == state.setValue(cells(), c))
                level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        int c = state.getValue(cells());
        BlockPos p = new BlockPos(dx(c), 0, dz(c)).rotate(rotation);
        return state.setValue(cells(), cell(p.getX(), p.getZ()));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        int c = state.getValue(cells());
        return switch (mirror) {
            case LEFT_RIGHT -> state.setValue(cells(), cell(dx(c), -dz(c)));
            case FRONT_BACK -> state.setValue(cells(), cell(-dx(c), dz(c)));
            default -> state;
        };
    }
}
