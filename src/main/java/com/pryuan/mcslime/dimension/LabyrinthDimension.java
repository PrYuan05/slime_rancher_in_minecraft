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

    /** Ember Valley Boom gate -> Lava Depths arrival cave, on its bridge over the lava river (spec 2, east). */
    public static final BlockPos LAVA_ENTRY_POS = new BlockPos(300, 72, 240);
    /**
     * Starlight Strand Flutter rift -> Waterworks arrival cave (spec 2, south). As in SR2 neither entry lands in the
     * Impossible Sky: it is walked into from either zone through its plort statue door.
     */
    public static final BlockPos WATER_ENTRY_POS = new BlockPos(-140, 80, 450);
    /** Prisma Core arena centre, north of the Impossible Sky. */
    public static final BlockPos PRISMACORE_POS = new BlockPos(0, 60, -215);

    private LabyrinthDimension() {}

    public static boolean isLabyrinth(Level level) {
        return level != null && LEVEL.equals(level.dimension());
    }

    /** Whether {@code anchorId} is one of the two ways in from the overworld. */
    public static boolean isEntryAnchor(String anchorId) {
        return "portal:labyrinth_water_dim".equalsIgnoreCase(anchorId) || "portal:labyrinth_lava_dim".equalsIgnoreCase(anchorId);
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
            // #103 (user: 「傳送門方塊種也請用它下方方塊或是這個生態系主要的方塊」): the fallback deck is the zone's own
            // floor stone, flush, no gilded border
            var zone = com.pryuan.mcslime.world.labyrinth.LabyrinthZone.at(floorCenter.getX(), floorCenter.getZ());
            BlockState stone = com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.state(
                    com.pryuan.mcslime.world.labyrinth.ZonePalette.of(zone).floor(), zone);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    labLevel.setBlock(floorCenter.offset(dx, 0, dz), stone, 3);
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
        // a recorded landing is only trusted near today's arrival cave: worlds from before the L1 layout recorded the
        // old halls, which now lie in other zones
        BlockPos entry = entryPosForAnchor(anchorId);
        BlockPos target = ProgressionSavedData.get(labLevel)
                .getAnchor(anchorId)
                .filter(gp -> LEVEL.equals(gp.dimension()))
                .map(GlobalPos::pos)
                .filter(p -> p.distSqr(entry) <= 64)
                .orElse(entry);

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
        labLevel.playSound(null, safePos, com.pryuan.mcslime.registry.McSlimeSounds.PORTAL_ARRIVE.get(), SoundSource.PLAYERS, 1.0F, 0.95F);
        labLevel.sendParticles(ParticleTypes.END_ROD, destVec.x, destVec.y + 1.0, destVec.z, 24, 0.5, 0.7, 0.5, 0.06);
        return true;
    }

    // ------------------------------------------------------------------ 光影 session: the Grey Labyrinth Portal gadget

    /** Where the player-built Grey Labyrinth Portal sets you down: over the Sky's portal landing (its floor block + 1). */
    public static BlockPos skyLandingPos() {
        int[] l = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.PORTAL_LANDING;
        return new BlockPos(l[0], l[1] + 1, l[2]);
    }

    /**
     * SR2's Grey Labyrinth Portal (one-way, player only): to the platform beside bridge 4 in the Impossible Sky
     * ({@link com.pryuan.mcslime.world.labyrinth.LabyrinthLayout#PORTAL_LANDING}). The way back is the labyrinth's
     * own exits, as in SR2.
     */
    public static boolean teleportToSkyLanding(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) return false;
        ServerLevel labLevel = player.level().getServer().getLevel(LEVEL);
        if (labLevel == null) {
            McSlimeMod.LOGGER.warn("Grey Labyrinth dimension level not loaded; skipping portal teleport.");
            return false;
        }
        BlockPos safePos = ensureHubLoaded(labLevel, skyLandingPos());
        Vec3 destVec = new Vec3(safePos.getX() + 0.5, safePos.getY() + 0.1, safePos.getZ() + 0.5);
        player.getData(McSlimeAttachments.SAFE_ANCHOR).setLabyrinthAnchor(destVec);
        player.fallDistance = 0.0F;
        player.setDeltaMovement(Vec3.ZERO);
        if (player.connection != null && !player.isFakePlayer()) {
            player.teleportTo(labLevel, destVec.x, destVec.y, destVec.z, Set.of(), player.getYRot(), player.getXRot(), false);
        } else {
            player.setPos(destVec.x, destVec.y, destVec.z);
        }
        labLevel.playSound(null, safePos, com.pryuan.mcslime.registry.McSlimeSounds.PORTAL_ARRIVE.get(), SoundSource.PLAYERS, 1.0F, 0.95F);
        labLevel.sendParticles(ParticleTypes.END_ROD, destVec.x, destVec.y + 1.0, destVec.z, 24, 0.5, 0.7, 0.5, 0.06);
        return true;
    }
}
