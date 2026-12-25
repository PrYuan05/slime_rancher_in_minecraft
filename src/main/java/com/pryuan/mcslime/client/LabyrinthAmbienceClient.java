package com.pryuan.mcslime.client;

import com.pryuan.mcslime.block.LabyrinthAmbientSound;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Plays the Grey Labyrinth's {@link LabyrinthAmbientSound}s round the player, as loud as {@link LabyrinthAmbienceMix}
 * says, and now and then the creak of a hanging lamp. Looks through one of the 27 chunk sections round the player a
 * tick (most are ruled out by their palette), so a source is found, or found gone, within a second and a half.
 */
public final class LabyrinthAmbienceClient {
    private static final LabyrinthAmbientSound[] LOOPS = LabyrinthAmbientSound.values();
    /** The hanging lamps' tags and creaks, after the loops in every array of sources. */
    @SuppressWarnings("unchecked")
    private static final TagKey<Block>[] SWINGS = new TagKey[]{LabyrinthAmbientSound.tag("labyrinth_lamp_swing_large"), LabyrinthAmbientSound.tag("labyrinth_lamp_swing_small")};
    private static final int KINDS = LOOPS.length + SWINGS.length;
    private static final double SWING_RANGE = 12.0;
    /** Ticks near a hanging lamp between two creaks: 15 to 45 seconds. */
    private static final int SWING_MIN = 300, SWING_MAX = 900;
    private static final int NEIGHBOURS = 27;

    private static final LabyrinthAmbienceMix MIX = new LabyrinthAmbienceMix(Arrays.stream(LOOPS).mapToDouble(s -> s.range).toArray());
    private static final RandomSource RANDOM = RandomSource.create();
    /** By section: its source of each kind nearest to the player when it was last looked through (null for none). */
    private static final Map<Long, BlockPos[]> FOUND = new HashMap<>();
    /** {@link #kinds} by state, worked out afresh each time round the sections so that reloaded tags count. */
    private static final Map<BlockState, Integer> KINDS_OF = new IdentityHashMap<>();
    private static final Loop[] PLAYING = new Loop[LOOPS.length];
    private static final int[] SWING_IN = new int[SWINGS.length];
    private static ClientLevel level;
    private static int next;

    private LabyrinthAmbienceClient() {}

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level || mc.player == null) {
            for (Loop l : PLAYING) if (l != null) l.end();
            Arrays.fill(PLAYING, null);
            FOUND.clear();
            MIX.clear();
            for (int i = 0; i < SWING_IN.length; i++) SWING_IN[i] = pause();
            level = mc.level;
        }
        if (mc.player == null || mc.level == null || mc.isPaused()) return;
        Vec3 ear = mc.player.getEyePosition();
        look(mc.level, ear);

        BlockPos[] nearest = new BlockPos[KINDS];
        double[] distance = new double[KINDS];
        Arrays.fill(distance, Double.POSITIVE_INFINITY);
        for (BlockPos[] section : FOUND.values()) {
            for (int k = 0; k < KINDS; k++) {
                if (section[k] == null) continue;
                double d = Math.sqrt(section[k].distToCenterSqr(ear));
                if (d < distance[k]) { distance[k] = d; nearest[k] = section[k]; }
            }
        }
        MIX.tick(distance);
        for (int k = 0; k < LOOPS.length; k++) {
            Loop loop = PLAYING[k];
            if (MIX.gain(k) <= 0.0F) {
                if (loop != null) loop.end();
                PLAYING[k] = null;
                continue;
            }
            if (loop == null || loop.lost(mc)) {
                if (nearest[k] == null) continue;
                PLAYING[k] = loop = new Loop(event(LOOPS[k]), nearest[k]);
                loop.follow(nearest[k], MIX.gain(k));
                mc.getSoundManager().play(loop);
            } else loop.follow(nearest[k], MIX.gain(k));
        }
        for (int i = 0; i < SWINGS.length; i++) {
            int k = LOOPS.length + i;
            if (distance[k] > SWING_RANGE || --SWING_IN[i] > 0) continue;
            SWING_IN[i] = pause();
            SoundEvent creak = (i == 0 ? McSlimeSounds.LABYRINTH_LAMP_SWING_LARGE : McSlimeSounds.LABYRINTH_LAMP_SWING_SMALL).get();
            mc.getSoundManager().play(new SimpleSoundInstance(creak, SoundSource.AMBIENT, 1.0F, 1.0F, SoundInstance.createUnseededRandom(), nearest[k]));
        }
    }

    private static int pause() { return RANDOM.nextIntBetweenInclusive(SWING_MIN, SWING_MAX); }

    private static SoundEvent event(LabyrinthAmbientSound sound) {
        return (switch (sound) {
            case FOUNTAIN -> McSlimeSounds.LABYRINTH_FOUNTAIN_AMBIENT;
            case TROUGH -> McSlimeSounds.LABYRINTH_TROUGH_AMBIENT;
            case PIPE -> McSlimeSounds.LABYRINTH_PIPE_AMBIENT;
            case PIPE_THIN -> McSlimeSounds.LABYRINTH_PIPE_THIN_AMBIENT;
            case PIPE_GRATE -> McSlimeSounds.LABYRINTH_PIPE_GRATE_AMBIENT;
            case AQUARIUM -> McSlimeSounds.LABYRINTH_AQUARIUM_AMBIENT;
            case LAMP_HUM -> McSlimeSounds.LABYRINTH_LAMP_HUM;
            case UNSTABLE_WALL -> McSlimeSounds.UNSTABLE_WALL_HUM;
            case STABILIZING_GATE -> McSlimeSounds.STABILIZING_GATE_HUM;
            case LIGHT_BEAM -> McSlimeSounds.LIGHT_BEAM_HUM;
        }).get();
    }

    /** Forgets the sections the player has left and looks through the next of the 27 round them. */
    private static void look(ClientLevel level, Vec3 ear) {
        int cx = SectionPos.blockToSectionCoord(ear.x), cy = SectionPos.blockToSectionCoord(ear.y), cz = SectionPos.blockToSectionCoord(ear.z);
        FOUND.keySet().removeIf(s -> Math.abs(SectionPos.x(s) - cx) > 1 || Math.abs(SectionPos.y(s) - cy) > 1 || Math.abs(SectionPos.z(s) - cz) > 1);
        int i = next = (next + 1) % NEIGHBOURS;
        if (i == 0) KINDS_OF.clear();
        int sx = cx + i % 3 - 1, sy = cy + i / 3 % 3 - 1, sz = cz + i / 9 - 1;
        BlockPos[] found = sources(level, sx, sy, sz, ear);
        if (found == null) FOUND.remove(SectionPos.asLong(sx, sy, sz));
        else FOUND.put(SectionPos.asLong(sx, sy, sz), found);
    }

    private static BlockPos[] sources(ClientLevel level, int sx, int sy, int sz, Vec3 ear) {
        if (sy < level.getMinSectionY() || sy > level.getMaxSectionY()) return null;
        var chunk = level.getChunk(sx, sz, ChunkStatus.FULL, false);
        if (chunk == null) return null;
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
        if (section.hasOnlyAir() || !section.maybeHas(s -> kinds(s) != 0)) return null;
        BlockPos[] found = null;
        double[] best = new double[KINDS];
        Arrays.fill(best, Double.POSITIVE_INFINITY);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int kinds = KINDS_OF.computeIfAbsent(section.getBlockState(x, y, z), LabyrinthAmbienceClient::kinds);
            if (kinds == 0) continue;
            at.set((sx << 4) + x, (sy << 4) + y, (sz << 4) + z);
            double d = at.distToCenterSqr(ear);
            for (int k = 0; k < KINDS; k++) {
                if ((kinds & 1 << k) == 0 || d >= best[k]) continue;
                if (found == null) found = new BlockPos[KINDS];
                best[k] = d;
                found[k] = at.immutable();
            }
        }
        return found;
    }

    /** One bit a kind of sound this block makes. */
    private static int kinds(BlockState state) {
        if (state.isAir()) return 0;
        int bits = 0;
        for (int k = 0; k < LOOPS.length; k++) if (LOOPS[k].from(state)) bits |= 1 << k;
        for (int i = 0; i < SWINGS.length; i++) if (state.is(SWINGS[i])) bits |= 1 << LOOPS.length + i;
        return bits;
    }

    /** The mix does the fading with distance, so the engine's is off; the place only says from which side it comes. */
    private static final class Loop extends AbstractTickableSoundInstance {
        private int age;

        private Loop(SoundEvent event, BlockPos p) {
            super(event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.attenuation = Attenuation.NONE;
            this.x = p.getX() + 0.5;
            this.y = p.getY() + 0.5;
            this.z = p.getZ() + 0.5;
        }

        /** Glides to the source that is nearest now (stays where it is while fading out with none left). */
        private void follow(BlockPos p, float gain) {
            volume = gain;
            if (p == null) return;
            x += (p.getX() + 0.5 - x) * 0.2;
            y += (p.getY() + 0.5 - y) * 0.2;
            z += (p.getZ() + 0.5 - z) * 0.2;
        }

        private void end() { stop(); }

        /** Dropped by the sound engine (resource reload, no free channel): worth starting again. */
        private boolean lost(Minecraft mc) { return ++age > 20 && !mc.getSoundManager().isActive(this); }

        @Override
        public boolean canStartSilent() { return true; }

        @Override
        public void tick() { }
    }
}
