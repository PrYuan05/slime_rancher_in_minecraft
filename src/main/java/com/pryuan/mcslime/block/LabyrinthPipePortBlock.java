package com.pryuan.mcslime.block;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A window in the top of a Grey Labyrinth 2 x 2 pipe (SR2 labyPipe01_glassPort): one of the pipe's two upper quarters,
 * its shell cut open between brass rails, glass over it and the water showing inside. It is a {@link LabyrinthPipeBlock}
 * (same axis, corner and shape) with {@link #SECTION}: the window's first, middle or last block along the pipe (the
 * first and last wear the brass hoop that closes it). Models: docs/art_spec_v7/labyrinth/gen_pipe_support_port_burst.py.
 */
public class LabyrinthPipePortBlock extends LabyrinthPipeBlock {
    public enum Section implements StringRepresentable {
        FIRST("first"), MID("mid"), LAST("last");
        private final String name;
        Section(String name) { this.name = name; }
        @Override public String getSerializedName() { return name; }
    }

    public static final EnumProperty<Section> SECTION = EnumProperty.create("section", Section.class);

    public LabyrinthPipePortBlock(Properties properties, double radius) {
        super(properties, radius);
        registerDefaultState(defaultBlockState().setValue(SECTION, Section.MID));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SECTION);
    }
}
