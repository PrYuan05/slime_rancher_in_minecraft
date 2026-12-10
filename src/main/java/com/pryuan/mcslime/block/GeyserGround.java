package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The ground a geyser vent sits in. Both geyser blocks carry it as a block state so their sides and raised rim of
 * stones use that ground's own texture (one model per ground) and the vent blends into the terrain around it.
 * Worked out from the block below (then the sides) on placement, on neighbour changes and in worldgen.
 */
public enum GeyserGround implements StringRepresentable {
    STONE("stone"),
    SOFT_ROCK("soft_rock"),
    SOFT_ROCK_DARK("soft_rock_dark"),
    SOFT_ROCK_LIGHT("soft_rock_light"),
    SOIL("soil"),
    DIRT("dirt"),
    CALCITE("calcite"),
    DRIPSTONE("dripstone"),
    SANDSTONE("sandstone"),
    EMBER_ROCK("ember_rock");

    public static final EnumProperty<GeyserGround> PROPERTY = EnumProperty.create("ground", GeyserGround.class);

    /**
     * Collision of the Gordo vent (cut into the ground): a solid base up to the vent floor (8 px) and a ring flush
     * with the ground around the 6 x 6 hole, so players stand in the dip over the vent and {@code stepOn} fires.
     * The rim stones and the "virtual 3x3" apron over the neighbours are visual only.
     */
    public static final VoxelShape GORDO_SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(0, 8, 0, 16, 16, 5), Block.box(0, 8, 11, 16, 16, 16),
            Block.box(0, 8, 5, 5, 16, 11), Block.box(11, 8, 5, 16, 16, 11));

    /** Collision of the plain geyser (sits on a floor): a 1 px vent floor in a 5 px ring. */
    public static final VoxelShape GEYSER_SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 1, 16),
            Block.box(0, 1, 0, 16, 5, 5), Block.box(0, 1, 11, 16, 5, 16),
            Block.box(0, 1, 5, 5, 5, 11), Block.box(11, 1, 5, 16, 5, 11));

    private final String name;

    GeyserGround(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** The ground a block reads as, or null for air, fluids, plants and other geysers. */
    public static GeyserGround of(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty()) return null;
        Block b = s.getBlock();
        if (b instanceof GeyserBlock || b instanceof GordoGeyserBlock) return null;
        if (b == McSlimeBlocks.SR2_SOFT_ROCK.get()) return SOFT_ROCK;
        if (b == McSlimeBlocks.SR2_SOFT_ROCK_DARK.get()) return SOFT_ROCK_DARK;
        if (b == McSlimeBlocks.SR2_SOFT_ROCK_LIGHT.get()) return SOFT_ROCK_LIGHT;
        if (b == McSlimeBlocks.SR2_SOIL.get() || b == McSlimeBlocks.RAINBOW_GRASS_BLOCK.get()) return SOIL;
        if (b == McSlimeBlocks.EMBER_BOULDER_ROCK.get() || b == McSlimeBlocks.EMBER_BOULDER_ROCK_DARK.get()) return EMBER_ROCK;
        if (b == Blocks.GRASS_BLOCK || b == Blocks.DIRT || b == Blocks.COARSE_DIRT || b == Blocks.ROOTED_DIRT
                || b == Blocks.PODZOL || b == Blocks.MUD) return DIRT;
        if (b == Blocks.CALCITE) return CALCITE;
        if (b == Blocks.DRIPSTONE_BLOCK) return DRIPSTONE;
        if (b == Blocks.SANDSTONE || b == Blocks.SMOOTH_SANDSTONE || b == Blocks.CUT_SANDSTONE
                || b == Blocks.CHISELED_SANDSTONE || b == Blocks.SAND) return SANDSTONE;
        return s.canOcclude() ? STONE : null;
    }

    /** Ground under {@code pos}, else the first solid side (N, E, S, W), else {@code fallback}. */
    public static GeyserGround around(BlockGetter level, BlockPos pos, GeyserGround fallback) {
        GeyserGround g = of(level.getBlockState(pos.below()));
        if (g != null) return g;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            g = of(level.getBlockState(pos.relative(d)));
            if (g != null) return g;
        }
        return fallback;
    }
}
