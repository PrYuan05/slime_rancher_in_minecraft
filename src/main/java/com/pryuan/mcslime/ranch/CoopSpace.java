package com.pryuan.mcslime.ranch;

import com.pryuan.mcslime.entity.chicken.SRChickenBreed;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * SR2 Coop as a corral upgrade (wiki: Coop (Slime Rancher 2)):
 * <ul>
 *   <li>Coop: a hen always lays when a (non-elder) Roostro is anywhere in the coop; breeding stops above 12 chickens.</li>
 *   <li>Spring Grass: chicks grow up twice as fast.</li>
 *   <li>Vitamizer: hens have a 50% chance to lay two eggs.</li>
 *   <li>Elder Collector: Elder hens and roostros are gently moved out of the flock into the collector; release them
 *       from the ranch menu (they make fine meat for slimes).</li>
 * </ul>
 * High Walls is the corral's own wall upgrade. Chickens age into Elders after {@link #ELDER_AGE} ticks as adults.
 */
public final class CoopSpace {
    public static final int MAX_FLOCK = 12;
    /** Adults turn Elder after two in-game days. */
    public static final int ELDER_AGE = 48000;

    public static @Nullable CorralZoneSavedData.CorralZone coopAt(ServerLevel level, SRChickenEntity c) {
        return CorralZoneSavedData.zoneAt(level, c.getX(), c.getY(), c.getZ(), CorralZoneSavedData.CorralZone::coop);
    }

    public static List<SRChickenEntity> flock(ServerLevel level, CorralZoneSavedData.CorralZone zone) {
        return level.getEntitiesOfClass(SRChickenEntity.class, IncineratorSpace.bounds(zone),
                e -> e.isAlive() && CorralZoneSavedData.isInsideHorizontally(zone, e.getX(), e.getZ()));
    }

    public static boolean isElder(SRChickenEntity c) {
        return c.getBreed() == SRChickenBreed.ELDER;
    }

    /** Lays a chick (two with the Vitamizer, half the time). Returns false when the coop rules say no. */
    public static boolean coopBreed(ServerLevel level, SRChickenEntity hen, CorralZoneSavedData.CorralZone zone) {
        SRChickenBreed breed = hen.getBreed();
        if (breed.chick == null) return false;
        List<SRChickenEntity> flock = flock(level, zone);
        if (flock.size() >= MAX_FLOCK) return false;
        if (flock.stream().noneMatch(c -> c.isRoostro() && !isElder(c))) return false;
        int eggs = zone.has(CorralZoneSavedData.CorralZone.VITAMIZER) && hen.getRandom().nextBoolean() ? 2 : 1;
        eggs = Math.min(eggs, MAX_FLOCK - flock.size());
        for (int i = 0; i < eggs; i++) {
            SRChickenEntity chick = McSlimeEntities.getChickenType(breed.chick).create(level, EntitySpawnReason.BREEDING);
            if (chick == null) continue;
            chick.setVariant(breed.chick);
            chick.setRanch();
            chick.setPos(hen.getX() + (hen.getRandom().nextDouble() - 0.5), hen.getY(), hen.getZ() + (hen.getRandom().nextDouble() - 0.5));
            level.addFreshEntity(chick);
        }
        level.sendParticles(ParticleTypes.HEART, hen.getX(), hen.getY() + 0.5, hen.getZ(), 5 * eggs, 0.25, 0.25, 0.25, 0.02);
        if (eggs > 1) level.sendParticles(ParticleTypes.WITCH, hen.getX(), hen.getY() + 0.6, hen.getZ(), 8, 0.2, 0.2, 0.2, 0.02);
        hen.playSound(com.pryuan.mcslime.registry.McSlimeSounds.HEN_IDLE.get(), 0.8F, 1.05F);
        return true;
    }

    /** Elder Collector: moves an elder out of the flock into the collector. */
    public static void collectElder(ServerLevel level, SRChickenEntity elder, CorralZoneSavedData.CorralZone zone) {
        level.sendParticles(com.pryuan.mcslime.registry.McSlimeParticles.VAC_SWIRL.get(), elder.getX(), elder.getY() + 0.4, elder.getZ(), 10, 0.2, 0.3, 0.2, 0.05);
        level.playSound(null, elder.blockPosition(), com.pryuan.mcslime.registry.McSlimeSounds.HEN_IDLE.get(), SoundSource.NEUTRAL, 0.5F, 0.7F);
        elder.discard();
        CorralZoneSavedData.get(level).replaceZone(zone.withElderStored(zone.elderStored() + 1));
        com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(level);
    }

    /** Lets the collected elders out next to the player (half hens, half roostros). Returns how many. */
    public static int releaseElders(ServerLevel level, ServerPlayer player, CorralZoneSavedData.CorralZone zone) {
        int n = zone.elderStored();
        for (int i = 0; i < n; i++) {
            String v = i % 2 == 0 ? SRChickenBreed.ELDER.hen : SRChickenBreed.ELDER.rooster;
            SRChickenEntity c = McSlimeEntities.getChickenType(v).create(level, EntitySpawnReason.MOB_SUMMONED);
            if (c == null) continue;
            c.setVariant(v);
            c.setRanch();
            double a = level.getRandom().nextDouble() * Math.PI * 2;
            c.setPos(player.getX() + Math.cos(a) * 1.5, player.getY(), player.getZ() + Math.sin(a) * 1.5);
            level.addFreshEntity(c);
        }
        if (n > 0) level.playSound(null, player.blockPosition(), com.pryuan.mcslime.registry.McSlimeSounds.HEN_IDLE.get(), SoundSource.NEUTRAL, 1.0F, 0.8F);
        CorralZoneSavedData.get(level).replaceZone(zone.withElderStored(0));
        return n;
    }

    private CoopSpace() {}
}
