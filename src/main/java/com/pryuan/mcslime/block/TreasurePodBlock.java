package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Rainbow Treasure Pod with biome-tiered loot tables (Green / Blue / Purple).
 * Looks up {@code mcslime:chests/treasure_pod_<tier>} first (datapack-customizable via DataGen)
 * and falls back cleanly to tier-scaled toys, plorts, and Emerald Pouch coins.
 */
public class TreasurePodBlock extends Block {
    public enum PodTier {
        GREEN(8, 12),
        BLUE(16, 16),
        PURPLE(28, 20);

        public final int minEmeralds;
        public final int emeraldSpread;

        PodTier(int minEmeralds, int emeraldSpread) {
            this.minEmeralds = minEmeralds;
            this.emeraldSpread = emeraldSpread;
        }

        public ResourceKey<LootTable> lootTableKey() {
            return ResourceKey.create(Registries.LOOT_TABLE,
                    McSlimeMod.id("chests/treasure_pod_" + name().toLowerCase(Locale.ROOT)));
        }
    }

    /** The window side. The model's window is on +z (SOUTH); shrines turn it to face the same way as their Gordo. */
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<net.minecraft.core.Direction> FACING =
            net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

    public TreasurePodBlock(Properties properties) {
        super(properties.strength(2.5F).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.SOUTH));
    }

    public static PodTier tierForBiome(String biomePath) {
        if (biomePath == null) return PodTier.GREEN;
        String b = biomePath.toLowerCase(Locale.ROOT);
        if (b.contains("ember") || b.contains("powderfall") || b.contains("labyrinth")
                || b.contains("badlands") || b.contains("desert") || b.contains("snowy")
                || b.contains("frozen") || b.contains("ice") || b.contains("peaks")
                || b.contains("deep_dark") || b.contains("nether") || b.contains("crimson")
                || b.contains("warped") || b.contains("basalt") || b.contains("end")) {
            return PodTier.PURPLE;
        }
        if (b.contains("starlight") || b.contains("ocean") || b.contains("beach")
                || b.contains("river") || b.contains("jungle") || b.contains("swamp")
                || b.contains("mangrove") || b.contains("mushroom") || b.contains("dark_forest")
                || b.contains("cherry") || b.contains("lush") || b.contains("dripstone")) {
            return PodTier.BLUE;
        }
        return PodTier.GREEN;
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** SR2-style pod, a sphere (model treasure_pod.json, baked by build_ranch_towers.py): radius 7 px, centre y 8, on a 1 px foot. */
    private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE = net.minecraft.world.phys.shapes.Shapes.or(
            Block.box(5.0, 0.0, 5.0, 11.0, 1.0, 11.0), Block.box(3.0, 1.0, 3.0, 13.0, 15.0, 13.0),
            Block.box(1.0, 4.0, 4.0, 15.0, 12.0, 12.0), Block.box(4.0, 4.0, 1.0, 12.0, 12.0, 15.0));

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
                                                                BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            RandomSource rng = serverLevel.getRandom();
            String biomePath = serverLevel.getBiome(pos).unwrapKey()
                    .map(k -> k.identifier().getPath()).orElse("plains");
            PodTier tier = tierForBiome(biomePath);

            LootTable table = serverLevel.getServer().reloadableRegistries().getLootTable(tier.lootTableKey());
            LootParams params = new LootParams.Builder(serverLevel)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withOptionalParameter(LootContextParams.THIS_ENTITY, player)
                    .create(LootContextParamSets.CHEST);
            List<ItemStack> drops = table.getRandomItems(params);

            if (!drops.isEmpty()) {
                for (ItemStack drop : drops) {
                    popResource(serverLevel, pos, drop);
                }
            } else {
                List<Item> lootPool = new ArrayList<>();
                McSlimeItems.getAllToyItems().forEach(t -> lootPool.add(t.get()));
                Item reward = lootPool.get(rng.nextInt(lootPool.size()));
                popResource(serverLevel, pos, new ItemStack(reward));
                Item plort = switch (tier) {
                    case GREEN -> McSlimeItems.HONEY_PLORT.get();
                    case BLUE -> McSlimeItems.ANGLER_PLORT.get();
                    case PURPLE -> McSlimeItems.CRYSTAL_PLORT.get();
                };
                popResource(serverLevel, pos, new ItemStack(plort, 2 + tier.ordinal() + rng.nextInt(3)));
            }

            int bonusEmeralds = tier.minEmeralds + rng.nextInt(tier.emeraldSpread);
            player.getData(McSlimeAttachments.EMERALD_POUCH).deposit(bonusEmeralds);
            player.syncData(McSlimeAttachments.EMERALD_POUCH);

            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                    18, 0.4, 0.4, 0.4, 0.06);
            serverLevel.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.TREASURE_POD_OPEN.get(),
                    SoundSource.BLOCKS, 0.90F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.mcslime.pod.opened")
                    .append(" [" + tier.name() + "] (+" + bonusEmeralds + " Emeralds)"));
            serverLevel.removeBlock(pos, false);
        }
        return InteractionResult.SUCCESS;
    }
}
