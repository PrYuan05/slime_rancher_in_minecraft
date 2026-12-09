package com.pryuan.mcslime.client;

import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * SR2 footsteps: players' vanilla step sounds become SR2's for the ground they walk on (grass, leaves, dirt, stone,
 * glass, metal, snow, wool, moss, honey; anything else, such as wood, stays vanilla), and the local player gets SR2's
 * jump and landing sounds for that ground, with a heavier landing after a long fall.
 */
public final class FootstepAudioClient {
    private static final RandomSource RANDOM = RandomSource.create();
    /** Vanilla plays steps at 0.15 x the block's sound volume; the SR2 step files are levelled to vanilla's. */
    private static final float STEP_VOLUME = 0.15F;
    private static final float JUMP_VOLUME = 0.22F;
    private static final float LAND_VOLUME = 0.26F;
    private static final float HEAVY_LAND_VOLUME = 0.4F;
    /** A plain jump falls ~1.25 blocks; below this a "landing" is a step off a slab or a stair. */
    private static final double LAND_MIN_FALL = 0.9D;
    private static final double HEAVY_LAND_FALL = 4.0D;

    private static final Map<SoundType, String> MATERIAL = new IdentityHashMap<>();

    static {
        for (SoundType t : new SoundType[]{SoundType.GRASS, SoundType.WET_GRASS, SoundType.ROOTS, SoundType.NYLIUM,
                SoundType.PINK_PETALS, SoundType.LEAF_LITTER}) MATERIAL.put(t, "grass");
        for (SoundType t : new SoundType[]{SoundType.AZALEA_LEAVES, SoundType.CHERRY_LEAVES, SoundType.POPLAR_LEAVES,
                SoundType.AZALEA, SoundType.FLOWERING_AZALEA, SoundType.BIG_DRIPLEAF, SoundType.SMALL_DRIPLEAF,
                SoundType.LILY_PAD, SoundType.VINE, SoundType.CAVE_VINES, SoundType.SWEET_BERRY_BUSH}) MATERIAL.put(t, "foliage");
        for (SoundType t : new SoundType[]{SoundType.GRAVEL, SoundType.SAND, SoundType.SOUL_SAND, SoundType.SOUL_SOIL,
                SoundType.ROOTED_DIRT, SoundType.MUD, SoundType.MANGROVE_ROOTS, SoundType.MUDDY_MANGROVE_ROOTS,
                SoundType.SUSPICIOUS_SAND, SoundType.SUSPICIOUS_GRAVEL, SoundType.PACKED_MUD}) MATERIAL.put(t, "dirt");
        for (SoundType t : new SoundType[]{SoundType.STONE, SoundType.DEEPSLATE, SoundType.DEEPSLATE_BRICKS,
                SoundType.DEEPSLATE_TILES, SoundType.POLISHED_DEEPSLATE, SoundType.TUFF, SoundType.TUFF_BRICKS,
                SoundType.POLISHED_TUFF, SoundType.CALCITE, SoundType.DRIPSTONE_BLOCK, SoundType.BASALT,
                SoundType.NETHERRACK, SoundType.NETHER_BRICKS, SoundType.NETHER_ORE, SoundType.NETHER_GOLD_ORE,
                SoundType.GILDED_BLACKSTONE, SoundType.BONE_BLOCK, SoundType.MUD_BRICKS, SoundType.ANCIENT_DEBRIS,
                SoundType.LODESTONE, SoundType.CORAL_BLOCK, SoundType.DECORATED_POT, SoundType.DECORATED_POT_CRACKED,
                SoundType.RESIN_BRICKS, SoundType.CINNABAR, SoundType.SULFUR}) MATERIAL.put(t, "stone");
        for (SoundType t : new SoundType[]{SoundType.GLASS, SoundType.AMETHYST, SoundType.AMETHYST_CLUSTER,
                SoundType.SMALL_AMETHYST_BUD, SoundType.MEDIUM_AMETHYST_BUD, SoundType.LARGE_AMETHYST_BUD,
                SoundType.FROGLIGHT, SoundType.SHROOMLIGHT}) MATERIAL.put(t, "glass");
        for (SoundType t : new SoundType[]{SoundType.METAL, SoundType.ANVIL, SoundType.CHAIN, SoundType.LANTERN,
                SoundType.COPPER, SoundType.COPPER_BULB, SoundType.COPPER_GRATE, SoundType.NETHERITE_BLOCK,
                SoundType.HEAVY_CORE, SoundType.VAULT, SoundType.TRIAL_SPAWNER, SoundType.IRON, SoundType.SPAWNER})
            MATERIAL.put(t, "metal");
        MATERIAL.put(SoundType.SNOW, "snow");
        MATERIAL.put(SoundType.POWDER_SNOW, "snow");
        MATERIAL.put(SoundType.WOOL, "quilt");
        MATERIAL.put(SoundType.MOSS, "moss");
        MATERIAL.put(SoundType.MOSS_CARPET, "moss");
        MATERIAL.put(SoundType.HONEY_BLOCK, "honey");
    }

    /** Jumps and landings have no separate grass set in SR2: grass and leaves share the foliage ones. */
    private static String jumpLandSet(String material) {
        return "grass".equals(material) ? "foliage" : material;
    }

    private static boolean wasOnGround = true;
    private static double lastFall = 0.0D;

    private FootstepAudioClient() {}

    /** The SR2 material for a block, or null when SR2 has nothing for it (the vanilla sound stays). */
    public static String materialOf(BlockState state) {
        if (state.is(BlockTags.LEAVES)) return "foliage";
        return MATERIAL.get(state.getSoundType());
    }

    /** What the feet at (x, y, z) stand on: the block just below, or a carpet / snow layer the feet are inside. */
    private static BlockState groundAt(Level level, double x, double y, double z) {
        BlockPos feet = BlockPos.containing(x, y, z);
        BlockState in = level.getBlockState(feet);
        if (!in.isAir() && !in.getCollisionShape(level, feet).isEmpty()) return in;   // carpet, snow layer, bottom slab
        return level.getBlockState(BlockPos.containing(x, y - 0.2D, z));
    }

    /** Vanilla step sounds from players ("minecraft:block.*.step", source PLAYERS) become SR2 steps. */
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance s = event.getSound();
        if (s == null || s.getSource() != SoundSource.PLAYERS) return;
        Identifier id = s.getIdentifier();
        if (!"minecraft".equals(id.getNamespace()) || !id.getPath().startsWith("block.") || !id.getPath().endsWith(".step")) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        String mat = materialOf(groundAt(mc.level, s.getX(), s.getY(), s.getZ()));
        SoundEvent sr2 = mat == null ? null : McSlimeSounds.footstep("step", mat);
        if (sr2 == null) return;
        event.setSound(new SimpleSoundInstance(sr2, SoundSource.PLAYERS, STEP_VOLUME, 0.94F + RANDOM.nextFloat() * 0.12F,
                RANDOM, s.getX(), s.getY(), s.getZ()));
    }

    /** The local player leaving the ground on a jump. */
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getEntity() != mc.player || mc.level == null) return;
        LocalPlayer p = mc.player;
        if (p.isInWater() || p.isPassenger() || p.getAbilities().flying) return;
        play(p, "jump", JUMP_VOLUME);
    }

    /** Landings, seen as the local player touching down after a fall worth hearing. */
    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.isPaused()) {
            wasOnGround = true;
            lastFall = 0.0D;
            return;
        }
        boolean onGround = p.onGround();
        if (onGround && !wasOnGround && lastFall >= LAND_MIN_FALL
                && !p.isInWater() && !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying()) {
            boolean heavy = lastFall >= HEAVY_LAND_FALL;
            play(p, heavy ? "land_heavy" : "land", heavy ? HEAVY_LAND_VOLUME : LAND_VOLUME);
        }
        wasOnGround = onGround;
        lastFall = p.fallDistance;
    }

    private static void play(LocalPlayer p, String kind, float volume) {
        String mat = materialOf(groundAt(p.level(), p.getX(), p.getY(), p.getZ()));
        SoundEvent sr2 = mat == null ? null : McSlimeSounds.footstep(kind, jumpLandSet(mat));
        if (sr2 == null) return;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sr2, SoundSource.PLAYERS, volume,
                0.95F + RANDOM.nextFloat() * 0.1F, RANDOM, p.getX(), p.getY(), p.getZ()));
    }
}
