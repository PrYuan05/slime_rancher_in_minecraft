package com.pryuan.mcslime.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

/**
 * Story templates mark their ruins (the stones round a map node, the rock frame round a door) with infested
 * stone blocks; this swaps each for the stone of the place it lands in, the way a vanilla ruined portal takes its
 * surroundings' stone: the zone comes from the biome, and a cave (rock over it) gets the zone's SR2 cave rock while
 * open ground gets its surface stone. An "eroded" marker becomes the ground there (cave floor, grass or sand), so
 * the ruin looks half buried.
 * <ul>
 *   <li>{@code infested_stone}: rough rock (door frames, plinths)</li>
 *   <li>{@code infested_stone_bricks}: dressed stone (paving, pillars, low walls)</li>
 *   <li>{@code infested_cracked_stone_bricks}: weathered dressed stone</li>
 *   <li>{@code infested_cobblestone}: rubble</li>
 *   <li>{@code infested_mossy_stone_bricks}: eroded, taken by the ground</li>
 * </ul>
 */
public final class LocalStoneProcessor implements StructureProcessor {
    public static final LocalStoneProcessor INSTANCE = new LocalStoneProcessor();
    public static final MapCodec<LocalStoneProcessor> CODEC = MapCodec.unit(INSTANCE);
    public static final DeferredHolder<MapCodec<? extends StructureProcessor>, MapCodec<LocalStoneProcessor>> LOCAL_STONE =
            GroundFitProcessor.PROCESSORS.register("local_stone", () -> CODEC);

    private enum Role { ROCK, DRESSED, WEATHERED, RUBBLE, ERODED }

    /** A zone's stones: {cave rock, surface rock, dressed, weathered, rubble, cave floor, surface ground}. */
    private record Stones(String caveRock, String rock, String dressed, String weathered, String rubble, String caveFloor, String ground) {}

    private static final Stones RAINBOW = new Stones("mcslime:sr2_cave_wall", "mcslime:sr2_soft_rock", "mcslime:sr2_soft_rock_dark",
            "mcslime:sr2_soft_rock", "mcslime:sr2_cave_floor", "mcslime:sr2_cave_floor", "mcslime:rainbow_grass_block");
    private static final Stones EMBER = new Stones("mcslime:ev_cave_plate_rock", "mcslime:ember_boulder_rock", "mcslime:ember_boulder_rock",
            "mcslime:ev_cave_plate_rock", "mcslime:ember_ash_rock", "mcslime:ev_cave_plate_rock", "minecraft:coarse_dirt");
    private static final Stones STARLIGHT_BLUE = new Stones("mcslime:ss_cave_rock", "mcslime:ss_white_rock", "mcslime:ss_ruin_stone_pale",
            "mcslime:ss_ruin_stone", "mcslime:ss_ruin_stone_rose", "mcslime:ss_cave_rock", "mcslime:starlight_blue_grass");
    private static final Stones STARLIGHT_PINK = new Stones("mcslime:ss_cave_rock", "mcslime:ss_white_rock", "mcslime:ss_ruin_stone_pale",
            "mcslime:ss_ruin_stone", "mcslime:ss_ruin_stone_rose", "mcslime:ss_cave_rock", "mcslime:starlight_pink_grass");
    private static final Stones POWDERFALL = new Stones("mcslime:pb_cave_ice_rock", "mcslime:frozen_stone", "mcslime:frozen_stone_bricks",
            "mcslime:frozen_stone", "mcslime:frozen_stone", "mcslime:pb_cave_ice_floor", "mcslime:sr2_snow");
    private static final Stones LABYRINTH = new Stones("mcslime:labyrinth_stone_brick", "mcslime:labyrinth_stone_brick", "mcslime:labyrinth_pale_brick",
            "mcslime:labyrinth_dark_brick", "mcslime:labyrinth_dark_brick", "mcslime:labyrinth_stone_brick", "mcslime:labyrinth_stone_brick");

    private LocalStoneProcessor() {}

    @Override
    public MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }

    private static @Nullable Role role(BlockState s) {
        Block b = s.getBlock();
        if (b == Blocks.INFESTED_STONE) return Role.ROCK;
        if (b == Blocks.INFESTED_STONE_BRICKS) return Role.DRESSED;
        if (b == Blocks.INFESTED_CRACKED_STONE_BRICKS) return Role.WEATHERED;
        if (b == Blocks.INFESTED_COBBLESTONE) return Role.RUBBLE;
        if (b == Blocks.INFESTED_MOSSY_STONE_BRICKS) return Role.ERODED;
        return null;
    }

    /** The zone by the biome stored in this block's own chunk (getBiome's blur would read neighbours that may not be loaded). */
    private static Stones stones(LevelReader level, BlockPos pos) {
        String biome = level.getNoiseBiome(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2).unwrapKey().map(k -> k.identifier().getPath()).orElse("rainbow_fields");
        if (biome.startsWith("ember")) return EMBER;
        if (biome.equals("starlight_strand_blue")) return STARLIGHT_BLUE;
        if (biome.startsWith("starlight")) return STARLIGHT_PINK;
        if (biome.startsWith("powderfall")) return POWDERFALL;
        if (biome.startsWith("labyrinth")) return LABYRINTH;
        return RAINBOW;
    }

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).orElse(Blocks.STONE).defaultBlockState();
    }

    /** Pick of two by a position hash, so neighbouring blocks vary without noise. */
    private static boolean odd(BlockPos p, int salt) {
        long h = p.asLong() * 0x9E3779B97F4A7C15L + salt * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 31;
        return (h & 7) < 3;
    }

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo process(LevelReader level, BlockPos targetPosition, BlockPos referencePos,
                                                                  StructureTemplate.StructureBlockInfo original,
                                                                  StructureTemplate.StructureBlockInfo processed,
                                                                  StructurePlaceSettings settings, @Nullable StructureTemplate template) {
        if (processed == null) return null;
        Role role = role(processed.state());
        if (role == null) return processed;
        BlockPos p = processed.pos();
        // the template is processed whole for each chunk it touches, but only the generating chunk's blocks get
        // placed: any other block is left as it is (reading another chunk's biome mid-generation can fail)
        if (level instanceof net.minecraft.server.level.WorldGenRegion region
                ? !region.getCenter().equals(new net.minecraft.world.level.ChunkPos(p.getX() >> 4, p.getZ() >> 4))
                : !level.hasChunk(p.getX() >> 4, p.getZ() >> 4)) return processed;
        Stones st = stones(level, p);
        // a cave: the ground (or rock) stands well over this block
        boolean cave = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, p.getX(), p.getZ()) > p.getY() + 4;
        String id = switch (role) {
            case ROCK -> cave ? st.caveRock() : odd(p, 1) ? st.caveRock() : st.rock();
            case DRESSED -> odd(p, 2) ? st.weathered() : st.dressed();
            case WEATHERED -> odd(p, 3) ? st.rubble() : st.weathered();
            case RUBBLE -> odd(p, 4) ? st.rock() : st.rubble();
            case ERODED -> cave ? st.caveFloor() : st.ground();
        };
        return new StructureTemplate.StructureBlockInfo(p, block(id), null);
    }
}
