package com.pryuan.mcslime.client.model;

import com.mojang.serialization.MapCodec;
import com.pryuan.mcslime.block.LabyrinthBronzeDoorBlock;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;

import java.util.List;

/**
 * A cell of a door that does not fill its hole ({@link LabyrinthBronzeDoorBlock}): its own model, and where that leaves the wall open the faces of
 * the stone beside the hole, as round the gem doors ({@link GemDoorWallModel}).
 *
 * <p>Blockstate JSON: {@code {"type": "mcslime:door_in_wall", "door": {"model": ...}}}.
 */
public final class DoorInWallModel implements DynamicBlockStateModel {
    private final BlockStateModel door;

    private DoorInWallModel(BlockStateModel door) { this.door = door; }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        door.collectParts(level, pos, state, random, parts);
        if (!(state.getBlock() instanceof LabyrinthBronzeDoorBlock)) return;
        LabyrinthBronzeDoorBlock.Place at = LabyrinthBronzeDoorBlock.Place.of(state);
        GemDoorWallModel.wall(level, pos, random, LabyrinthBronzeDoorBlock.SIZE, at.along(), at.row(), List.of(at.face()), at.wall(), parts);
    }

    @Override
    @Deprecated
    public Material.Baked particleMaterial() { return door.particleMaterial(); }

    @Override
    @Deprecated
    @BakedQuad.MaterialFlags
    public int materialFlags() { return door.materialFlags(); }

    public record Unbaked(BlockStateModel.Unbaked door) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = BlockStateModel.Unbaked.CODEC.fieldOf("door").xmap(Unbaked::new, Unbaked::door);

        @Override
        public BlockStateModel bake(ModelBaker baker) { return new DoorInWallModel(door.bake(baker)); }

        @Override
        public void resolveDependencies(Resolver resolver) { door.resolveDependencies(resolver); }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() { return MAP_CODEC; }
    }
}
