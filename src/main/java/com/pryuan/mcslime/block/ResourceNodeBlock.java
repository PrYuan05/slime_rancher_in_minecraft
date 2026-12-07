package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Locale;

/**
 * SR2 Harvestable Resource Node (Mineral Vein / Geyser / Wild Hive).
 * Right-click harvests 1-3 biome-specific SR2 crafting resources and enters a 60s recharge cycle.
 */
public class ResourceNodeBlock extends Block {
    public enum NodeKind {
        MINERAL, GEYSER, HIVE
    }

    public static final BooleanProperty CHARGED = BooleanProperty.create("charged");
    public static final int RECHARGE_TICKS = 1200;

    private final NodeKind kind;

    public ResourceNodeBlock(NodeKind kind, Properties properties) {
        super(properties.strength(2.0F).lightLevel(s -> s.getValue(CHARGED) ? 6 : 0).noOcclusion());
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(CHARGED, true));
    }

    public NodeKind getKind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGED);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rng) {
        if (!state.getValue(CHARGED)) {
            level.setBlock(pos, state.setValue(CHARGED, true), 3);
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
        String biomePath = sl.getBiome(pos).unwrapKey().map(k -> k.identifier().getPath()).orElse("rainbow_fields");
        RandomSource rng = sl.getRandom();
        Item drop = pickResource(kind, biomePath, rng);
        int count = 1 + rng.nextInt(3);

        popResource(sl, pos, new ItemStack(drop, count));
        sl.setBlock(pos, state.setValue(CHARGED, false), 3);
        sl.scheduleTick(pos, this, RECHARGE_TICKS);
        sl.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                12, 0.3, 0.3, 0.3, 0.06);
        sl.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.85F, 1.15F);
        return InteractionResult.SUCCESS;
    }

    public static Item pickResource(NodeKind kind, String biomePath, RandomSource rng) {
        String b = biomePath == null ? "" : biomePath.toLowerCase(Locale.ROOT);
        boolean ember = b.contains("ember") || b.contains("badlands") || b.contains("nether") || b.contains("desert");
        boolean snow = b.contains("powderfall") || b.contains("snow") || b.contains("frozen") || b.contains("ice") || b.contains("peaks");
        boolean labyrinth = b.contains("labyrinth") || b.contains("deep_dark");
        boolean starlight = b.contains("starlight") || b.contains("ocean") || b.contains("beach") || b.contains("cherry");

        return switch (kind) {
            case MINERAL -> {
                if (labyrinth) yield switch (rng.nextInt(3)) {
                    case 0 -> McSlimeItems.BLACK_INDIGONIUM.get();
                    case 1 -> McSlimeItems.AQUA_GLASS.get();
                    default -> McSlimeItems.TIN_PETAL.get();
                };
                if (ember) yield switch (rng.nextInt(3)) {
                    case 0 -> McSlimeItems.RADIANT_ORE.get();
                    case 1 -> McSlimeItems.LAVA_DUST.get();
                    default -> McSlimeItems.STRANGE_DIAMOND.get();
                };
                if (snow) yield switch (rng.nextInt(3)) {
                    case 0 -> McSlimeItems.SLIME_FOSSIL.get();
                    case 1 -> McSlimeItems.PERFECT_SNOWFLAKE.get();
                    default -> McSlimeItems.STRANGE_DIAMOND.get();
                };
                if (starlight) yield switch (rng.nextInt(3)) {
                    case 0 -> McSlimeItems.DRIFT_CRYSTAL.get();
                    case 1 -> McSlimeItems.SILKY_SAND.get();
                    default -> McSlimeItems.RADIANT_ORE.get();
                };
                yield switch (rng.nextInt(3)) {
                    case 0 -> McSlimeItems.JELLYSTONE.get();
                    case 1 -> McSlimeItems.RADIANT_ORE.get();
                    default -> McSlimeItems.STRANGE_DIAMOND.get();
                };
            }
            case GEYSER -> {
                if (labyrinth) yield rng.nextBoolean() ? McSlimeItems.DREAM_BUBBLE.get() : McSlimeItems.AQUA_GLASS.get();
                if (ember) yield rng.nextBoolean() ? McSlimeItems.PRIMORDY_OIL.get() : McSlimeItems.LAVA_DUST.get();
                if (snow) yield rng.nextBoolean() ? McSlimeItems.PERFECT_SNOWFLAKE.get() : McSlimeItems.DEEP_BRINE.get();
                yield switch (rng.nextInt(3)) {
                    case 0 -> McSlimeItems.DEEP_BRINE.get();
                    case 1 -> McSlimeItems.PRIMORDY_OIL.get();
                    default -> McSlimeItems.SILKY_SAND.get();
                };
            }
            case HIVE -> {
                if (labyrinth) yield rng.nextBoolean() ? McSlimeItems.TIN_PETAL.get() : McSlimeItems.DREAM_BUBBLE.get();
                if (ember) yield rng.nextBoolean() ? McSlimeItems.MAGMA_COMB.get() : McSlimeItems.BUZZ_WAX.get();
                if (snow) yield rng.nextBoolean() ? McSlimeItems.SUN_SAP.get() : McSlimeItems.ROYAL_JELLY.get();
                yield switch (rng.nextInt(4)) {
                    case 0 -> McSlimeItems.WILD_HONEY.get();
                    case 1 -> McSlimeItems.BUZZ_WAX.get();
                    case 2 -> McSlimeItems.ROYAL_JELLY.get();
                    default -> McSlimeItems.SUN_SAP.get();
                };
            }
        };
    }
}
