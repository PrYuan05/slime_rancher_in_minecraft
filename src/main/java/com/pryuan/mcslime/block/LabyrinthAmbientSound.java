package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Grey Labyrinth's quiet running sounds. A block makes one by being in its block tag {@code mcslime:ambience/<name>};
 * where no block of its own stands for the thing (a fountain, a basin, an aquarium), builders put a
 * {@link LabyrinthSoundBlock} there instead. client/LabyrinthAmbienceClient finds and plays them.
 */
public enum LabyrinthAmbientSound implements StringRepresentable {
    FOUNTAIN("labyrinth_fountain", 16),
    TROUGH("labyrinth_trough", 10),
    PIPE("labyrinth_pipe", 12),
    PIPE_THIN("labyrinth_pipe_thin", 8),
    PIPE_GRATE("labyrinth_pipe_grate", 12),
    AQUARIUM("labyrinth_aquarium", 12),
    LAMP_HUM("labyrinth_lamp_hum", 6),
    UNSTABLE_WALL("unstable_wall", 10),
    STABILIZING_GATE("stabilizing_gate", 12),
    LIGHT_BEAM("light_beam", 10);

    private final String id;
    /** Blocks from which it is silent; at most 16, as far as the client looks. */
    public final int range;
    public final TagKey<Block> blocks;

    LabyrinthAmbientSound(String id, int range) {
        this.id = id;
        this.range = range;
        this.blocks = tag(id);
    }

    public static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(McSlimeMod.MODID, "ambience/" + name));
    }

    public boolean from(BlockState state) {
        if (state.getBlock() instanceof UnstableWallBlock && state.getValue(UnstableWallBlock.OPEN)) return false;   // a Nullifier has quieted it
        return state.is(blocks) || state.getBlock() instanceof LabyrinthSoundBlock && state.getValue(LabyrinthSoundBlock.SOUND) == this;
    }

    @Override
    public String getSerializedName() { return id; }
}
