package com.pryuan.mcslime.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

/**
 * Undoes a jigsaw piece's random turn for a square template, so the piece always faces the way it was built:
 * template z+ toward world z+ (the Flutter Gordo's wall toward the Grey Labyrinth's giant wall). Each block and
 * entity is put at the same place in the square the turned piece covers as it has in the template, and blocks
 * keep their unturned state. The square stays the piece's own footprint, so nothing leaves its bounding box.
 * {@code TerrainKits.StarlightStrand.withRift} lays the ground for the same square.
 */
public final class FixedFacingProcessor implements StructureProcessor {
    public static final FixedFacingProcessor INSTANCE = new FixedFacingProcessor();
    public static final MapCodec<FixedFacingProcessor> CODEC = MapCodec.unit(INSTANCE);
    public static final DeferredHolder<MapCodec<? extends StructureProcessor>, MapCodec<FixedFacingProcessor>> FIXED_FACING =
            GroundFitProcessor.PROCESSORS.register("fixed_facing", () -> CODEC);

    private FixedFacingProcessor() {}

    @Override
    public MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }

    /** Every block must be seen, not only the current chunk's: a block may move to another chunk of the piece. */
    @Override
    public boolean evaluatesEntirePieceState() {
        return true;
    }

    /** The minimum corner (block x, z) of the square the turned template covers. */
    private static int[] squareMin(BlockPos position, StructurePlaceSettings settings, StructureTemplate template) {
        int sx = template.getSize().getX(), sz = template.getSize().getZ();
        BlockPos a = StructureTemplate.calculateRelativePosition(settings, BlockPos.ZERO).offset(position);
        BlockPos b = StructureTemplate.calculateRelativePosition(settings, new BlockPos(sx - 1, 0, sz - 1)).offset(position);
        return new int[]{Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ())};
    }

    private static Rotation inverse(Rotation r) {
        return switch (r) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> r;
        };
    }

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo process(LevelReader level, BlockPos targetPosition, BlockPos referencePos,
                                                                  StructureTemplate.StructureBlockInfo original,
                                                                  StructureTemplate.StructureBlockInfo processed,
                                                                  StructurePlaceSettings settings, @Nullable StructureTemplate template) {
        if (processed == null || template == null || settings.getRotation() == Rotation.NONE) return processed;
        int[] m = squareMin(targetPosition, settings, template);
        BlockPos local = original.pos();
        BlockPos pos = new BlockPos(m[0] + local.getX(), processed.pos().getY(), m[1] + local.getZ());
        // placement turns the state by the piece's rotation: pre-turn it back so it lands as built
        // (a jigsaw block is already its final state here, and stays that)
        var state = original.state().is(net.minecraft.world.level.block.Blocks.JIGSAW) ? processed.state() : original.state().rotate(inverse(settings.getRotation()));
        return new StructureTemplate.StructureBlockInfo(pos, state, processed.nbt());
    }

    @Override
    public StructureTemplate.@Nullable StructureEntityInfo processEntity(LevelReader level, BlockPos seedPos,
                                                                       StructureTemplate.StructureEntityInfo original,
                                                                       StructureTemplate.StructureEntityInfo processed,
                                                                       StructurePlaceSettings settings, StructureTemplate template) {
        if (processed == null || template == null || settings.getRotation() == Rotation.NONE) return processed;
        int[] m = squareMin(seedPos, settings, template);
        Vec3 p = new Vec3(m[0] + original.pos.x, processed.pos.y, m[1] + original.pos.z);
        BlockPos bp = new BlockPos(m[0] + original.blockPos.getX(), processed.blockPos.getY(), m[1] + original.blockPos.getZ());
        // placement turns the entity's yaw by the piece's rotation: pre-turn it back so it faces as built
        net.minecraft.nbt.CompoundTag nbt = processed.nbt.copy();
        float back = switch (settings.getRotation()) {
            case CLOCKWISE_90 -> -90F;
            case CLOCKWISE_180 -> -180F;
            case COUNTERCLOCKWISE_90 -> 90F;
            default -> 0F;
        };
        float yaw = nbt.getListOrEmpty("Rotation").getFloatOr(0, 0F);
        net.minecraft.nbt.ListTag rot = new net.minecraft.nbt.ListTag();
        rot.add(net.minecraft.nbt.FloatTag.valueOf(yaw + back));
        rot.add(net.minecraft.nbt.FloatTag.valueOf(0F));
        nbt.put("Rotation", rot);
        return new StructureTemplate.StructureEntityInfo(p, bp, nbt);
    }
}
