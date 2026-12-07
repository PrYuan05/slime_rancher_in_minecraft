package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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

import java.util.Locale;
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
public class ResourceNodeBlock extends Block {
    public enum NodeKind {
        MINERAL, GEYSER, HIVE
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
    public static final int RECHARGE_TICKS = 1200;

    private final NodeKind kind;

    public ResourceNodeBlock(NodeKind kind, Properties properties) {
        super(properties.strength(2.0F).lightLevel(s -> s.getValue(CHARGED) ? 6 : 0).noOcclusion().randomTicks());
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(CHARGED, true).setValue(RESOURCE, NodeResource.UNSET));
    }

    public NodeKind getKind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGED, RESOURCE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(RESOURCE, rollFor(ctx.getLevel(), ctx.getClickedPos(), ctx.getLevel().getRandom()));
    }

    private NodeResource rollFor(LevelReader level, BlockPos pos, RandomSource rng) {
        String biomePath = level.getBiome(pos).unwrapKey().map(k -> k.identifier().getPath()).orElse("rainbow_fields");
        return pickContents(kind, biomePath, rng);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(RESOURCE) == NodeResource.UNSET;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rng) {
        if (state.getValue(RESOURCE) == NodeResource.UNSET) {
            level.setBlock(pos, state.setValue(RESOURCE, rollFor(level, pos, rng)), 3);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rng) {
        if (!state.getValue(CHARGED)) {
            level.setBlock(pos, state.setValue(CHARGED, true).setValue(RESOURCE, rollFor(level, pos, rng)), 3);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                    6, 0.25, 0.25, 0.25, 0.02);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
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
        sl.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                12, 0.3, 0.3, 0.3, 0.06);
        sl.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.85F, 1.15F);
        return InteractionResult.SUCCESS;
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

        return switch (kind) {
            case MINERAL -> {
                if (labyrinth) yield pick(rng, NodeResource.BLACK_INDIGONIUM, NodeResource.AQUA_GLASS, NodeResource.TIN_PETAL);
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
                if (labyrinth) yield pick(rng, NodeResource.TIN_PETAL, NodeResource.DREAM_BUBBLE);
                if (ember) yield pick(rng, NodeResource.MAGMA_COMB, NodeResource.BUZZ_WAX);
                if (snow) yield pick(rng, NodeResource.SUN_SAP, NodeResource.ROYAL_JELLY);
                yield pick(rng, NodeResource.WILD_HONEY, NodeResource.BUZZ_WAX, NodeResource.ROYAL_JELLY, NodeResource.SUN_SAP);
            }
        };
    }

    private static NodeResource pick(RandomSource rng, NodeResource... options) {
        return options[rng.nextInt(options.length)];
    }
}
