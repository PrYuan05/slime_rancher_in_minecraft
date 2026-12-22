package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * SR2 Harvestable Resource Node (Mineral Vein / Geyser / Wild Hive).
 *
 * <p>Each node holds one biome-specific SR2 resource in its {@link #RESOURCE} state. The model shows
 * that resource (crystals, pool or honey drips in the resource's colours) while the node is charged;
 * harvesting drops exactly what is shown and empties the node, and recharging rolls new contents.
 * Nodes placed by world generation start {@link NodeResource#UNSET} and pick contents on their first
 * random tick (or when harvested first, whichever comes sooner).
 */
public class ResourceNodeBlock extends Block implements EntityBlock {
    public enum NodeKind {
        /** SAP：陽光樹液，貼在樹幹側面的一格節點（{@link SunSapNodeBlock}），沒有副格。 */
        MINERAL, GEYSER, HIVE, SAP
    }

    /** Contents a node can hold. The serialized name doubles as the resource item id. */
    public enum NodeResource implements StringRepresentable {
        UNSET(null),
        JELLYSTONE(McSlimeItems.JELLYSTONE),
        RADIANT_ORE(McSlimeItems.RADIANT_ORE),
        STRANGE_DIAMOND(McSlimeItems.STRANGE_DIAMOND),
        BLACK_INDIGONIUM(McSlimeItems.BLACK_INDIGONIUM),
        AQUA_GLASS(McSlimeItems.AQUA_GLASS),
        TIN_PETAL(McSlimeItems.TIN_PETAL),
        LAVA_DUST(McSlimeItems.LAVA_DUST),
        SLIME_FOSSIL(McSlimeItems.SLIME_FOSSIL),
        PERFECT_SNOWFLAKE(McSlimeItems.PERFECT_SNOWFLAKE),
        DRIFT_CRYSTAL(McSlimeItems.DRIFT_CRYSTAL),
        SILKY_SAND(McSlimeItems.SILKY_SAND),
        DREAM_BUBBLE(McSlimeItems.DREAM_BUBBLE),
        PRIMORDY_OIL(McSlimeItems.PRIMORDY_OIL),
        DEEP_BRINE(McSlimeItems.DEEP_BRINE),
        MAGMA_COMB(McSlimeItems.MAGMA_COMB),
        BUZZ_WAX(McSlimeItems.BUZZ_WAX),
        SUN_SAP(McSlimeItems.SUN_SAP),
        ROYAL_JELLY(McSlimeItems.ROYAL_JELLY),
        WILD_HONEY(McSlimeItems.WILD_HONEY);

        private final Supplier<? extends Item> item;

        NodeResource(Supplier<? extends Item> item) {
            this.item = item;
        }

        public Item item() {
            return item == null ? null : item.get();
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final BooleanProperty CHARGED = BooleanProperty.create("charged");
    public static final EnumProperty<NodeResource> RESOURCE = EnumProperty.create("resource", NodeResource.class);
    /** 節點是上下兩格（SR2 的節點約 2 m 高）：模型與方塊實體都在下格，上格只負責碰撞與外框。 */
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /**
     * 只有蜂巢用：吊在樹上（使用者 2026-12-09：「他主要要是 hanging from trees」，SR2 的蜂巢靠頂上的短柄吊在樹枝下）。
     * 吊掛時 HALF=LOWER 的「主格」（方塊實體、模型、掉落）是緊貼樹枝下方的那格，HALF=UPPER 的「副格」在它<b>下面</b>；
     * 站立時照舊，副格在主格上面（地上沒有東西可以吊時，用木架立著）。
     */
    public static final BooleanProperty HANGING = BooleanProperty.create("hanging");
    /**
     * Hives only (other nodes have no such property): the side its front faces, the player's when placed by hand, its
     * post to the viewer's right. South is how every hive stood before it could turn.
     */
    public static final EnumProperty<Direction> HIVE_FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final int RECHARGE_TICKS = 1200;

    // 形狀（像素座標，和 docs/art_spec_v7/models/rebuild_resource_nodes.py 的幾何對應）
    private static final VoxelShape MINERAL_LOWER = Block.box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape MINERAL_UPPER = Block.box(2, 0, 2, 14, 15, 14);
    private static final VoxelShape GEYSER_LOWER = Block.box(1, 0, 1, 15, 7, 15);
    private static final VoxelShape GEYSER_COLUMN_LOWER = Shapes.or(GEYSER_LOWER, Block.box(5, 7, 5, 11, 16, 11));
    private static final VoxelShape GEYSER_COLUMN_UPPER = Block.box(4, 0, 4, 12, 13, 12);
    // 木架在 +x 那邊＝正面朝南；依「正面的反方向」查表（NORTH＝沒轉）
    private static final Map<Direction, VoxelShape> HIVE_LOWER = Shapes.rotateHorizontal(Shapes.or(Block.box(11, 0, 5, 16, 2, 12),
            Block.box(13, 0, 7, 16, 16, 10), Block.box(3, 6, 3, 13, 16, 13)));
    private static final Map<Direction, VoxelShape> HIVE_UPPER = Shapes.rotateHorizontal(Shapes.or(
            Block.box(5, 0, 7, 16, 12, 10), Block.box(3, 0, 3, 13, 7, 13)));
    // 吊掛：主格是柄＋蜂巢上半（蜂巢的吊點在主格 y=12），副格是蜂巢下半
    private static final VoxelShape HIVE_HANGING_MAIN = Shapes.or(Block.box(6, 12, 6, 10, 16, 10), Block.box(3, 0, 3, 13, 12, 13));
    private static final VoxelShape HIVE_HANGING_AUX = Block.box(4, 10, 4, 12, 16, 12);

    private final NodeKind kind;

    public ResourceNodeBlock(NodeKind kind, Properties properties) {
        this.kind = kind;   // before super(): createBlockStateDefinition runs in there and reads it
        super(properties.strength(2.0F)
                .lightLevel(s -> s.getValue(HALF) == DoubleBlockHalf.LOWER && s.getValue(CHARGED) ? 6 : 0)
                .noOcclusion().randomTicks());
        BlockState state = stateDefinition.any().setValue(CHARGED, true).setValue(RESOURCE, NodeResource.UNSET)
                .setValue(HALF, DoubleBlockHalf.LOWER).setValue(HANGING, false);
        registerDefaultState(kind == NodeKind.HIVE ? state.setValue(HIVE_FACING, Direction.SOUTH) : state);
    }

    public NodeKind getKind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGED, RESOURCE, HALF, HANGING);
        if (kind == NodeKind.HIVE) builder.add(HIVE_FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        Level level = ctx.getLevel();
        BlockState base = defaultBlockState().setValue(RESOURCE, rollFor(level, pos, level.getRandom()));
        if (kind == NodeKind.HIVE) base = base.setValue(HIVE_FACING, ctx.getHorizontalDirection().getOpposite());
        // 蜂巢優先吊在上方的方塊（樹葉、原木或任何實心方塊）下面；上方是空的才用木架立著
        if (kind == NodeKind.HIVE && canHangAt(level, pos) && level.getBlockState(pos.below()).canBeReplaced(ctx)) {
            return base.setValue(HANGING, true);
        }
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(ctx)) return null;
        return base;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new ResourceNodeBlockEntity(pos, state) : null;
    }

    // ---- 兩格 ----

    /** 蜂巢能不能吊在 pos：正上方是不能取代的方塊（樹葉、原木、石頭…），而且 pos 本身是空的。世界生成也可以用這個判斷。 */
    public static boolean canHangAt(LevelReader level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        return pos.getY() < level.getMaxY() && !above.isAir() && !above.canBeReplaced()
                && !(above.getBlock() instanceof ResourceNodeBlock);
    }

    /** 副格在主格的哪個方向：站立在上面，吊掛在下面。 */
    private static Direction auxDir(BlockState state) {
        return state.getValue(HANGING) ? Direction.DOWN : Direction.UP;
    }

    /** 副格（HALF=UPPER）往哪個方向是主格。 */
    private static Direction toMain(BlockState aux) {
        return auxDir(aux).getOpposite();
    }

    private static BlockState upperOf(BlockState lower) {
        return lower.setValue(HALF, DoubleBlockHalf.UPPER).setValue(CHARGED, true).setValue(RESOURCE, NodeResource.UNSET);
    }

    /** 補上副格（世界生成只放一格；玩家放置、指令放置、第一次 random tick 都會補）。 */
    private static void ensureUpper(Level level, BlockPos pos, BlockState lower) {
        if (lower.getBlock() instanceof ResourceNodeBlock b && b.kind == NodeKind.SAP) return;   // 樹液只有一格
        BlockPos aux = pos.relative(auxDir(lower));
        if (aux.getY() <= level.getMaxY() && aux.getY() >= level.getMinY() && level.getBlockState(aux).canBeReplaced()
                && !level.getBlockState(aux).is(lower.getBlock())) {
            level.setBlock(aux, upperOf(lower), 3);
        }
    }

    private boolean isMainOf(BlockState aux, BlockState other) {
        return other.is(this) && other.getValue(HALF) == DoubleBlockHalf.LOWER && other.getValue(HANGING) == aux.getValue(HANGING);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.LOWER && !oldState.is(this)) {
            ensureUpper(level, pos, state);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        // 副格離開主格就消失；主格少了副格仍然留著（世界生成放的節點一開始只有主格）
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER && dir == toMain(state) && !isMainOf(state, neighbourState)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbourState, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // 打上格等於打整個節點：把下格一起拆掉（照原本的掉落規則掉落）
        if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.relative(toMain(state));
            BlockState lower = level.getBlockState(below);
            if (isMainOf(state, lower)) {
                if (player.preventsBlockDrops()) {
                    level.setBlock(below, Blocks.AIR.defaultBlockState(), 35);
                } else {
                    level.destroyBlock(below, true, player);
                }
                level.levelEvent(player, 2001, below, Block.getId(lower));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? List.of() : super.getDrops(state, params);
    }

    // ---- 形狀 ----

    /** 下格的狀態（上格會去讀它）；找不到時回傳 null。 */
    private @Nullable BlockState lowerState(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) return state;
        BlockState main = level.getBlockState(pos.relative(toMain(state)));
        return isMainOf(state, main) ? main : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        boolean upper = state.getValue(HALF) == DoubleBlockHalf.UPPER;
        BlockState lower = lowerState(state, level, pos);
        boolean charged = lower != null && lower.getValue(CHARGED);
        return switch (kind) {
            case MINERAL -> upper ? (charged ? MINERAL_UPPER : Shapes.empty()) : MINERAL_LOWER;
            case GEYSER -> upper ? (charged ? GEYSER_COLUMN_UPPER : Shapes.empty()) : (charged ? GEYSER_COLUMN_LOWER : GEYSER_LOWER);
            case HIVE -> state.getValue(HANGING) ? (upper ? HIVE_HANGING_AUX : HIVE_HANGING_MAIN) : (upper ? HIVE_UPPER : HIVE_LOWER).get(state.getValue(HIVE_FACING).getOpposite());
            case SAP -> Shapes.block();   // SunSapNodeBlock 依朝向覆寫
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (kind == NodeKind.GEYSER) {   // 液柱可以穿過，只有岩盆會擋
            return state.getValue(HALF) == DoubleBlockHalf.UPPER ? Shapes.empty() : GEYSER_LOWER;
        }
        return getShape(state, level, pos, ctx);
    }

    // ---- 行為（全部以下格為準） ----

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER && state.getValue(RESOURCE) == NodeResource.UNSET;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rng) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER) return;
        if (state.getValue(RESOURCE) == NodeResource.UNSET) {
            level.setBlock(pos, state.setValue(RESOURCE, rollFor(level, pos, rng)), 3);
        }
        ensureUpper(level, pos, state);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rng) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER) return;
        if (!state.getValue(CHARGED)) {
            level.setBlock(pos, state.setValue(CHARGED, true).setValue(RESOURCE, rollFor(level, pos, rng)), 3);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    8, 0.3, 0.5, 0.3, 0.02);
        }
        ensureUpper(level, pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos mainPos = pos.relative(toMain(state));
            BlockState lower = level.getBlockState(mainPos);
            return isMainOf(state, lower) ? useWithoutItem(lower, level, mainPos, player, hit) : InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        ensureUpper(sl, pos, state);
        if (!state.getValue(CHARGED)) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.resource_node.recharging"));
            return InteractionResult.SUCCESS;
        }
        RandomSource rng = sl.getRandom();
        NodeResource contents = state.getValue(RESOURCE);
        if (contents == NodeResource.UNSET) contents = rollFor(sl, pos, rng);
        int count = 1 + rng.nextInt(3);

        popResource(sl, pos, new ItemStack(contents.item(), count));
        sl.setBlock(pos, state.setValue(CHARGED, false).setValue(RESOURCE, contents), 3);
        sl.scheduleTick(pos, this, RECHARGE_TICKS);
        sl.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                12, 0.3, 0.5, 0.3, 0.06);
        sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.RESOURCE_NODE_HARVEST.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
        sl.playSound(null, pos.above(), com.pryuan.mcslime.registry.McSlimeSounds.RESOURCE_NODE_REWARD.get(), SoundSource.BLOCKS, 0.75F, 0.95F + rng.nextFloat() * 0.1F);
        return InteractionResult.SUCCESS;
    }

    // ---- 客戶端粒子：讓節點看起來是活的 ----

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rng) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER || !state.getValue(CHARGED)) return;
        NodeResource res = state.getValue(RESOURCE);
        double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
        switch (kind) {
            case MINERAL -> {
                if (rng.nextInt(3) != 0) return;
                double py = y + 0.9 + rng.nextDouble() * 0.9;
                double px = x + (rng.nextDouble() - 0.5) * 0.7, pz = z + (rng.nextDouble() - 0.5) * 0.7;
                switch (res) {
                    case LAVA_DUST -> level.addParticle(ParticleTypes.SMALL_FLAME, px, py, pz, 0, 0.01, 0);
                    case SILKY_SAND -> level.addParticle(ParticleTypes.WHITE_ASH, px, py, pz, 0, 0, 0);
                    case PERFECT_SNOWFLAKE -> level.addParticle(ParticleTypes.SNOWFLAKE, px, py, pz, 0, -0.01, 0);
                    case TIN_PETAL -> level.addParticle(ParticleTypes.CHERRY_LEAVES, px, py, pz, 0, 0, 0);
                    default -> level.addParticle(ParticleTypes.END_ROD, px, py, pz, 0, 0.005, 0);
                }
            }
            case GEYSER -> {
                double top = y + 1.7;
                switch (res) {
                    case DREAM_BUBBLE -> level.addParticle(ParticleTypes.BUBBLE_POP, x + (rng.nextDouble() - 0.5) * 0.4, top, z + (rng.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
                    case LAVA_DUST -> level.addParticle(rng.nextInt(4) == 0 ? ParticleTypes.LAVA : ParticleTypes.SMALL_FLAME, x, top, z, 0, 0.03, 0);
                    case SILKY_SAND -> level.addParticle(ParticleTypes.WHITE_ASH, x, top, z, 0, 0, 0);
                    case PERFECT_SNOWFLAKE -> level.addParticle(ParticleTypes.SNOWFLAKE, x, top, z, (rng.nextDouble() - 0.5) * 0.1, 0.02, (rng.nextDouble() - 0.5) * 0.1);
                    default -> {
                        for (int i = 0; i < 2; i++) {
                            level.addParticle(ParticleTypes.SPLASH, x + (rng.nextDouble() - 0.5) * 0.6, top, z + (rng.nextDouble() - 0.5) * 0.6, 0, 0, 0);
                        }
                        level.addParticle(ParticleTypes.SPLASH, x + (rng.nextDouble() - 0.5) * 0.4, y + 0.32, z + (rng.nextDouble() - 0.5) * 0.4, 0, 0, 0);
                    }
                }
            }
            case HIVE -> {
                if (rng.nextInt(3) != 0) return;
                double dripY = state.getValue(HANGING) ? y - 0.55 : y + 0.3;   // 吊掛時蜂巢底在主格下方約 10 px
                level.addParticle(ParticleTypes.DRIPPING_HONEY, x + (rng.nextDouble() - 0.5) * 0.4, dripY, z + (rng.nextDouble() - 0.5) * 0.4, 0, 0, 0);
            }
        }
    }

    private NodeResource rollFor(LevelReader level, BlockPos pos, RandomSource rng) {
        String biomePath = level.getBiome(pos).unwrapKey().map(k -> k.identifier().getPath()).orElse("rainbow_fields");
        return pickContents(kind, biomePath, rng);
    }

    /** Back-compat helper: the item a node of {@code kind} in {@code biomePath} would yield. */
    public static Item pickResource(NodeKind kind, String biomePath, RandomSource rng) {
        return pickContents(kind, biomePath, rng).item();
    }

    /** Biome-specific contents table (unchanged drop odds from the original random-drop version). */
    public static NodeResource pickContents(NodeKind kind, String biomePath, RandomSource rng) {
        String b = biomePath == null ? "" : biomePath.toLowerCase(Locale.ROOT);
        boolean ember = b.contains("ember") || b.contains("badlands") || b.contains("nether") || b.contains("desert");
        boolean snow = b.contains("powderfall") || b.contains("snow") || b.contains("frozen") || b.contains("ice") || b.contains("peaks");
        boolean labyrinth = b.contains("labyrinth") || b.contains("deep_dark");
        boolean starlight = b.contains("starlight") || b.contains("ocean") || b.contains("beach") || b.contains("cherry");
        if (b.contains("labyrinth") && kind != NodeKind.SAP) return labyrinthContents(kind, b, rng);

        return switch (kind) {
            case MINERAL -> {
                if (labyrinth) yield pick(rng, NodeResource.BLACK_INDIGONIUM, NodeResource.TIN_PETAL);   // deep_dark
                if (ember) yield pick(rng, NodeResource.RADIANT_ORE, NodeResource.LAVA_DUST, NodeResource.STRANGE_DIAMOND);
                if (snow) yield pick(rng, NodeResource.SLIME_FOSSIL, NodeResource.PERFECT_SNOWFLAKE, NodeResource.STRANGE_DIAMOND);
                if (starlight) yield pick(rng, NodeResource.DRIFT_CRYSTAL, NodeResource.SILKY_SAND, NodeResource.RADIANT_ORE);
                yield pick(rng, NodeResource.JELLYSTONE, NodeResource.RADIANT_ORE, NodeResource.STRANGE_DIAMOND);
            }
            case GEYSER -> {
                if (labyrinth) yield pick(rng, NodeResource.DREAM_BUBBLE, NodeResource.AQUA_GLASS);
                if (ember) yield pick(rng, NodeResource.PRIMORDY_OIL, NodeResource.LAVA_DUST);
                if (snow) yield pick(rng, NodeResource.PERFECT_SNOWFLAKE, NodeResource.DEEP_BRINE);
                yield pick(rng, NodeResource.DEEP_BRINE, NodeResource.PRIMORDY_OIL, NodeResource.SILKY_SAND);
            }
            case HIVE -> {
                if (labyrinth) yield NodeResource.ROYAL_JELLY;   // deep_dark
                if (ember) yield pick(rng, NodeResource.MAGMA_COMB, NodeResource.BUZZ_WAX);
                // 陽光樹液改由樹幹上的 SunSapNodeBlock 產出（SR2：長在雪崖區、迷宮溫室的樹幹上，不是蜂巢）
                if (snow) yield pick(rng, NodeResource.ROYAL_JELLY, NodeResource.WILD_HONEY);
                yield pick(rng, NodeResource.WILD_HONEY, NodeResource.BUZZ_WAX, NodeResource.ROYAL_JELLY);
            }
            case SAP -> NodeResource.SUN_SAP;
        };
    }

    /**
     * The Grey Labyrinth's nodes, by area (wiki location pages; SR2's node models in sr2_resource tell the node kind:
     * Magma Comb and Royal Jelly are hives, Aqua Glass and Dream Bubble spouts, Black Indigonium, Tin Petal and
     * Strange Diamond ores). Each area's own resource: Lava Depths Magma Comb, Waterworks Aqua Glass, Dream Land Dream
     * Bubble; Black Indigonium in the Impossible Sky and the Terrarium; Royal Jelly in the Impossible Sky and Dream Land;
     * the Terrarium keeps a little of every area (a seed bank). A node re-rolls on recharge, so it stays in its area.
     * Kinds an area has no node of in SR2 fall back to the nearest fit (they are not placed there).
     */
    static NodeResource labyrinthContents(NodeKind kind, String b, RandomSource rng) {
        boolean lava = b.contains("lava"), water = b.contains("waterworks"), dream = b.contains("dream"),
                sky = b.contains("impossible_sky"), terrarium = b.contains("terrarium");
        return switch (kind) {
            case MINERAL -> {
                if (rng.nextInt(10) == 0 && (lava || sky)) yield NodeResource.STRANGE_DIAMOND;   // a few, in caves and the sky
                if (lava) yield pick(rng, NodeResource.BLACK_INDIGONIUM, NodeResource.LAVA_DUST);
                if (dream) yield NodeResource.TIN_PETAL;
                if (terrarium) yield NodeResource.BLACK_INDIGONIUM;
                yield pick(rng, NodeResource.BLACK_INDIGONIUM, NodeResource.TIN_PETAL);
            }
            case GEYSER -> {
                if (dream) yield NodeResource.DREAM_BUBBLE;
                if (lava) yield NodeResource.LAVA_DUST;
                if (water || sky) yield NodeResource.AQUA_GLASS;
                yield pick(rng, NodeResource.AQUA_GLASS, NodeResource.DREAM_BUBBLE);
            }
            case HIVE -> {
                if (lava) yield NodeResource.MAGMA_COMB;
                if (sky || dream || water) yield NodeResource.ROYAL_JELLY;
                yield pick(rng, NodeResource.MAGMA_COMB, NodeResource.ROYAL_JELLY);
            }
            case SAP -> NodeResource.SUN_SAP;
        };
    }

    private static NodeResource pick(RandomSource rng, NodeResource... options) {
        return options[rng.nextInt(options.length)];
    }
}
