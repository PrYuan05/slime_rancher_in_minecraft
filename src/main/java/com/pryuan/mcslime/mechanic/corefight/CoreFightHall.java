package com.pryuan.mcslime.mechanic.corefight;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PrismaCoreBlock;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Prisma Core hall itself, as {@code scripts/sr2/core_hall_70.py} builds it: how the last battle gets to know that one stands in the world. The heart of the
 * core ({@code PrismaCoreBlockEntity}) looks once a second, so nobody has to tell of a new hall, wherever it was set down and however it was turned.
 */
public final class CoreFightHall {
    private CoreFightHall() {}

    /** Where the core's heart and Gigi are, as the hall counts. */
    public static final BlockPos HEART = new BlockPos(0, 11, 1), GIGI = new BlockPos(0, 7, 35);
    /** What grows in it once the labyrinth is purified; it has the same lowest corner as the core's own file. */
    private static final Identifier GROWN = McSlimeMod.id("sr2_bld/core_hall_after");
    /** How far behind her window Gigi stands, at most. */
    private static final double BEHIND_GLASS = 6.0D, BESIDE = 13.0D;

    /** The hall round this heart, which looks towards its way in. */
    public static Arena of(BlockPos heart, Direction front) {
        Rotation turn = Rotation.NONE;
        for (Rotation r : Rotation.values()) if (r.rotate(Direction.EAST) == front) turn = r;
        return new Arena(heart.subtract(HEART.rotate(turn)), turn, false);
    }

    /** Whether this heart stands in a whole hall. The first time that it does, the battle can be fought there, and Gigi comes into her room. */
    public static boolean settle(ServerLevel level, BlockPos heart, Direction front) {
        Arena hall = of(heart, front);
        CoreFightArenas known = CoreFightArenas.get(level);
        if (known.arenas().stream().anyMatch(a -> a.middle().equals(hall.middle()))) return true;
        if (!CoreFight.loaded(level, hall, CoreFightPlaces.HALL) || !level.getBlockState(hall.at(CoreFightPlaces.HALL.sprinkler())).is(McSlimeBlocks.CORE_SPRINKLER.get())) return false;
        known.add(hall);
        BlockPos room = hall.at(GIGI);
        if (level.getEntitiesOfClass(GigiEntity.class, new AABB(room).inflate(6)).isEmpty()) gigi(level, room, hall.facing(Direction.NORTH));
        return true;
    }

    /** The core is gone: no battle there any more. */
    public static void leave(ServerLevel level, BlockPos heart, Direction front) {
        Arena hall = of(heart, front);
        if (!CoreFightArenas.get(level).arenas().contains(hall)) return;
        CoreFight.stop(level, hall);
        CoreFightArenas.get(level).remove(hall);
    }

    static void gigi(ServerLevel level, BlockPos at, Direction looks) {
        GigiEntity gigi = McSlimeEntities.GIGI.get().create(level, EntitySpawnReason.STRUCTURE);
        if (gigi == null) return;
        gigi.snapTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, looks.toYRot(), 0.0F);
        gigi.setYHeadRot(looks.toYRot());
        gigi.setYBodyRot(looks.toYRot());
        gigi.setPersistenceRequired();
        level.addFreshEntity(gigi);
    }

    // --- she talks through her window: her room has no door, as in SR2

    /** The Gigi whom a player means who clicks this glass; null if none stands right behind it. The same on the client, which knows no halls. */
    public static @Nullable GigiEntity behind(Level level, BlockHitResult hit) {
        BlockState glass = level.getBlockState(hit.getBlockPos());
        if (!glass.is(McSlimeBlocks.LABYRINTH_GIGI_WINDOW.get()) && !glass.is(McSlimeBlocks.LABYRINTH_DOME_GLASS.get())) return null;
        Vec3 pane = Vec3.atCenterOf(hit.getBlockPos());
        Direction in = hit.getDirection().getOpposite();
        if (in.getAxis().isVertical()) return null;
        return level.getEntitiesOfClass(GigiEntity.class, new AABB(hit.getBlockPos()).inflate(BESIDE), g -> {
            Vec3 to = g.position().subtract(pane);
            double deep = to.dot(in.getUnitVec3());
            return !g.isProjected() && deep > 0.0D && deep <= BEHIND_GLASS;
        }).stream().min(Comparator.comparingDouble(g -> g.distanceToSqr(pane))).orElse(null);
    }

    /** A player clicks a block; true if that was a word to Gigi behind her window. */
    public static boolean talk(Player player, BlockHitResult hit) {
        GigiEntity gigi = behind(player.level(), hit);
        if (gigi == null) return false;
        if (player instanceof net.minecraft.server.level.ServerPlayer sp)
            gigi.interactWithPlayer(sp.level(), sp, sp.getMainHandItem(), com.pryuan.mcslime.progression.ProgressionSavedData.get(sp.level()));
        return true;
    }

    // --- purified, the hall comes into leaf

    public record Plant(BlockPos at, BlockState state) {
        /** Grass takes the place of the hall's own floor, all else only that of air: what a player has built stays. */
        boolean fits(BlockState there) {
            return there.isAir() || state.is(McSlimeBlocks.RAINBOW_GRASS_BLOCK.get()) && (there.is(McSlimeBlocks.LABYRINTH_SKY_PAVING.get()) || there.is(McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get()));
        }
    }

    /** All that grows, the nearest to the core first, and of one column the ground before what stands on it. */
    public static List<Plant> plants(ServerLevel level, BlockPos heart, Direction front) {
        StructureTemplate core = level.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/core_hall_core")).orElse(null), grown = level.getStructureTemplateManager().get(GROWN).orElse(null);
        List<Plant> out = new ArrayList<>();
        if (core == null || grown == null) return out;
        StructurePlaceSettings turned = new StructurePlaceSettings();
        List<StructureTemplate.StructureBlockInfo> hearts = List.of();
        for (Rotation turn : Rotation.values()) {   // the files have a front of their own, so it is the one in them that has to be brought round, not the hall's east
            turned.setRotation(turn);
            hearts = core.filterBlocks(BlockPos.ZERO, turned, McSlimeBlocks.PRISMA_CORE.get());
            if (hearts.isEmpty() || hearts.getFirst().state().getValue(PrismaCoreBlock.FACING) == front) break;
        }
        if (hearts.isEmpty()) return out;
        BlockPos corner = heart.subtract(hearts.getFirst().pos());
        for (Block kind : List.of(McSlimeBlocks.RAINBOW_GRASS_BLOCK.get(), McSlimeBlocks.RAINBOW_SHORT_GRASS.get(), McSlimeBlocks.RAINBOW_TALL_GRASS.get(), McSlimeBlocks.LABYRINTH_VIOLET_GRASS.get(),
                McSlimeBlocks.LABYRINTH_AMBER_POPPY.get(), McSlimeBlocks.LABYRINTH_BELL_FLOWER.get(), McSlimeBlocks.LABYRINTH_IVY.get()))
            for (StructureTemplate.StructureBlockInfo cell : grown.filterBlocks(corner, turned, kind)) out.add(new Plant(cell.pos(), cell.state()));
        out.sort(Comparator.<Plant>comparingInt(p -> {
            int x = p.at().getX() - heart.getX(), z = p.at().getZ() - heart.getZ();
            return x * x + z * z;
        }).thenComparingInt(p -> p.at().getX()).thenComparingInt(p -> p.at().getZ()).thenComparingInt(p -> p.at().getY()));
        return out;
    }

    /** One of them comes; false while its place is not loaded. */
    public static boolean grow(ServerLevel level, Plant p) {
        if (!level.isLoaded(p.at())) return false;
        if (!p.fits(level.getBlockState(p.at()))) return true;
        level.setBlock(p.at(), p.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (level.getRandom().nextInt(6) == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.at().getX() + 0.5D, p.at().getY() + 0.7D, p.at().getZ() + 0.5D, 2, 0.3D, 0.3D, 0.3D, 0.0D);
        return true;
    }
}
