package com.pryuan.mcslime.dimension;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Coordinates the standalone {@code mcslime:grey_labyrinth} dimension, dual entry portals
 * (Ember Valley Lava Depths & Starlight Strand Waterworks), chunk preloading, and safe
 * landing platform guarantees.
 */
public final class LabyrinthDimension {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, McSlimeMod.id("grey_labyrinth"));
    public static final ResourceKey<DimensionType> DIMENSION_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, McSlimeMod.id("grey_labyrinth"));

    /** Ember Valley -> Lava Depths arrival hall (cx=-18, cz=0). */
    public static final BlockPos LAVA_ENTRY_POS = new BlockPos(-288, 72, 8);
    /** Starlight Strand -> Waterworks arrival hall (cx=0, cz=18). */
    public static final BlockPos WATER_ENTRY_POS = new BlockPos(8, 80, 288);
    /** Deep sunken Prisma Core sanctum (cx=0, cz=0). */
    public static final BlockPos PRISMACORE_POS = new BlockPos(8, 60, 8);

    private LabyrinthDimension() {}

    public static boolean isLabyrinth(Level level) {
        return level != null && LEVEL.equals(level.dimension());
    }

    public static BlockPos entryPosForAnchor(String anchorId) {
        if ("portal:labyrinth_water_dim".equalsIgnoreCase(anchorId)) {
            return WATER_ENTRY_POS;
        }
        return LAVA_ENTRY_POS;
    }

    /**
     * Forces the target hub chunk and its immediate neighbors to load, and guarantees
     * a solid 5x5 walkable landing deck beneath {@code landingPos} with 3 blocks of headroom.
     */
    public static BlockPos ensureHubLoaded(ServerLevel labLevel, BlockPos landingPos) {
        int cx = landingPos.getX() >> 4;
        int cz = landingPos.getZ() >> 4;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                labLevel.getChunk(cx + dx, cz + dz);
            }
        }
        BlockPos floorCenter = landingPos.below();
        BlockState floorState = labLevel.getBlockState(floorCenter);
        if (!floorState.isSolidRender()) {
            BlockState stone = McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState();
            BlockState gilded = McSlimeBlocks.GILDED_LABYRINTH_BRICK.get().defaultBlockState();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    boolean border = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    labLevel.setBlock(floorCenter.offset(dx, 0, dz), border ? gilded : stone, 3);
                }
            }
        }
        for (int dy = 0; dy <= 2; dy++) {
            BlockPos clear = landingPos.above(dy);
            if (!labLevel.getBlockState(clear).isAir()) {
                labLevel.removeBlock(clear, false);
            }
        }
        return landingPos;
    }

    /**
     * Teleports a player from Overworld (or within Labyrinth) to the requested dual-entry hub.
     */
    public static boolean teleportToLabyrinth(ServerPlayer player, String anchorId) {
        if (player == null || player.level().getServer() == null) return false;
        ServerLevel labLevel = player.level().getServer().getLevel(LEVEL);
        if (labLevel == null) {
            McSlimeMod.LOGGER.warn("Grey Labyrinth dimension level not loaded; skipping teleport.");
            return false;
        }
        BlockPos target = ProgressionSavedData.get(labLevel)
                .getAnchor(anchorId)
                .filter(gp -> LEVEL.equals(gp.dimension()))
                .map(GlobalPos::pos)
                .orElseGet(() -> entryPosForAnchor(anchorId));

        BlockPos safePos = ensureHubLoaded(labLevel, target);
        ProgressionSavedData.get(labLevel).recordAnchor(anchorId, GlobalPos.of(LEVEL, safePos));

        Vec3 destVec = new Vec3(safePos.getX() + 0.5, safePos.getY() + 0.1, safePos.getZ() + 0.5);
        player.getData(McSlimeAttachments.SAFE_ANCHOR).setLabyrinthAnchor(destVec);
        player.fallDistance = 0.0F;
        player.setDeltaMovement(Vec3.ZERO);

        if (player.connection != null && !player.isFakePlayer()) {
            player.teleportTo(labLevel, destVec.x, destVec.y, destVec.z, Set.of(), player.getYRot(), player.getXRot(), false);
        } else {
            player.setPos(destVec.x, destVec.y, destVec.z);
        }
        labLevel.playSound(null, safePos, SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.7F, 1.1F);
        labLevel.sendParticles(ParticleTypes.END_ROD, destVec.x, destVec.y + 1.0, destVec.z, 24, 0.5, 0.7, 0.5, 0.06);
        return true;
    }
}
