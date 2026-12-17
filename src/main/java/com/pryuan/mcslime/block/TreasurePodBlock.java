package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeParticles;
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
import net.minecraft.world.level.block.entity.BlockEntity;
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
public class TreasurePodBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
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

    /** True while the pod plays its opening; the block model is hidden and {@code TreasurePodRenderer} animates it. */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty OPENING =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("opening");

    /** Burst confetti colour per tier (green / blue / purple pods). */
    private static final int[] TIER_COLORS = {0x7CE85A, 0x5CC8FF, 0xC07CFF};

    public TreasurePodBlock(Properties properties) {
        super(properties.strength(2.5F).noOcclusion().sound(net.minecraft.world.level.block.SoundType.METAL));   // hit / break / step: metal shell
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.SOUTH).setValue(OPENING, false));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TreasurePodBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state,
            net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (!state.getValue(OPENING) || type != com.pryuan.mcslime.registry.McSlimeBlockEntities.TREASURE_POD.get()) return null;
        if (level.isClientSide()) return (lvl, pos, st, be) -> { if (be instanceof TreasurePodBlockEntity pod) pod.clientTick(); };
        return (lvl, pos, st, be) -> { if (be instanceof TreasurePodBlockEntity pod) pod.serverTick((ServerLevel) lvl); };
    }

    @Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return state.getValue(OPENING) ? net.minecraft.world.level.block.RenderShape.INVISIBLE : net.minecraft.world.level.block.RenderShape.MODEL;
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
        builder.add(FACING, OPENING);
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

    /** Starts the opening: the latch clicks with SR2's open sound and the loot comes out at the burst, 3.1 s later. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(OPENING)) return InteractionResult.CONSUME;
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.setBlock(pos, state.setValue(OPENING, true), Block.UPDATE_ALL);
            if (serverLevel.getBlockEntity(pos) instanceof TreasurePodBlockEntity pod) pod.openTicks = 0;
            openers.put(pos.immutable(), player.getUUID());
            serverLevel.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.TREASURE_POD_OPEN.get(),
                    SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Who opened each pod still mid-animation (the burst pays them the emeralds). */
    private static final java.util.Map<BlockPos, java.util.UUID> openers = new java.util.concurrent.ConcurrentHashMap<>();

    /** The burst: loot flies out in an arc, confetti in the tier colour, and the pod is gone. */
    void burst(ServerLevel serverLevel, BlockPos pos, BlockState state) {
        RandomSource rng = serverLevel.getRandom();
        java.util.UUID who = openers.remove(pos);
        Player player = who == null ? null : serverLevel.getPlayerByUUID(who);
        if (player == null) player = serverLevel.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8.0D, false);
        String biomePath = serverLevel.getBiome(pos).unwrapKey()
                .map(k -> k.identifier().getPath()).orElse("plains");
        PodTier tier = tierForBiome(biomePath);
        ItemStack fixedDrop = serverLevel.getBlockEntity(pos) instanceof TreasurePodBlockEntity tpe ? tpe.fixedRewardStack() : ItemStack.EMPTY;

        serverLevel.removeBlock(pos, false);

        LootTable table = serverLevel.getServer().reloadableRegistries().getLootTable(tier.lootTableKey());
        LootParams.Builder pb = new LootParams.Builder(serverLevel).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos));
        if (player != null) pb.withOptionalParameter(LootContextParams.THIS_ENTITY, player);
        List<ItemStack> drops = table.getRandomItems(pb.create(LootContextParamSets.CHEST));
        if (drops.isEmpty()) {
            List<Item> lootPool = new ArrayList<>();
            McSlimeItems.getAllToyItems().forEach(t -> lootPool.add(t.get()));
            drops = new ArrayList<>();
            drops.add(new ItemStack(lootPool.get(rng.nextInt(lootPool.size()))));
            Item plort = switch (tier) {
                case GREEN -> McSlimeItems.HONEY_PLORT.get();
                case BLUE -> McSlimeItems.ANGLER_PLORT.get();
                case PURPLE -> McSlimeItems.CRYSTAL_PLORT.get();
            };
            drops.add(new ItemStack(plort, 2 + tier.ordinal() + rng.nextInt(3)));
        }
        if (!fixedDrop.isEmpty()) drops = new ArrayList<>(List.of(fixedDrop));   // a blueprint pod gives its blueprint only
        for (ItemStack drop : drops) {
            net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(serverLevel,
                    pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, drop);
            double a = rng.nextDouble() * Math.PI * 2.0;
            item.setDeltaMovement(Math.cos(a) * 0.12, 0.38 + rng.nextDouble() * 0.12, Math.sin(a) * 0.12);
            item.setDefaultPickUpDelay();
            serverLevel.addFreshEntity(item);
        }

        double x = pos.getX() + 0.5, y = pos.getY() + 0.8, z = pos.getZ() + 0.5;
        serverLevel.sendParticles(McSlimeParticles.SHOCKWAVE.get(), x, pos.getY() + 0.1, z, 1, 0, 0, 0, 0);
        serverLevel.sendParticles(new net.minecraft.core.particles.DustParticleOptions(TIER_COLORS[tier.ordinal()], 1.6F),
                x, y, z, 40, 0.5, 0.6, 0.5, 0.0);
        serverLevel.sendParticles(McSlimeParticles.GLOW.get(), x, y, z, 24, 0.3, 0.4, 0.3, 0.12);
        serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 14, 0.5, 0.5, 0.5, 0.06);
        serverLevel.sendParticles(ParticleTypes.POOF, x, pos.getY() + 0.3, z, 3, 0.3, 0.1, 0.3, 0.02);

        if (player != null) {
            int bonusEmeralds = tier.minEmeralds + rng.nextInt(tier.emeraldSpread);
            player.getData(McSlimeAttachments.EMERALD_POUCH).deposit(bonusEmeralds);
            player.syncData(McSlimeAttachments.EMERALD_POUCH);
            player.sendOverlayMessage(Component.translatable("message.mcslime.pod.opened")
                    .append(" [" + tier.name() + "] (+" + bonusEmeralds + " Emeralds)"));
        }
    }
}
