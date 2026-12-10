package com.pryuan.mcslime.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Turns a story room's Gordo to look out of its cave, whichever way the jigsaw turned the room. Needed where the cave
 * around the room is carved by the zone terrain kit (Rock and Batty caves open south, the three-statue vault north,
 * the Ringtail cave toward its fixed mouth) rather than by the template, so the way out is fixed in the world and
 * not in the template. Either {@code yaw} (world yaw: 0 looks south, 180 north) or {@code toward} (world x, z the
 * Gordo looks at) is given. Other entities are left as they are.
 */
public record GordoFacingProcessor(Optional<Float> yaw, Optional<List<Double>> toward) implements StructureProcessor {
    public static final MapCodec<GordoFacingProcessor> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.FLOAT.optionalFieldOf("yaw").forGetter(GordoFacingProcessor::yaw),
            Codec.DOUBLE.listOf(2, 2).optionalFieldOf("toward").forGetter(GordoFacingProcessor::toward)
    ).apply(inst, GordoFacingProcessor::new));
    public static final DeferredHolder<MapCodec<? extends StructureProcessor>, MapCodec<GordoFacingProcessor>> GORDO_FACING =
            GroundFitProcessor.PROCESSORS.register("gordo_facing", () -> CODEC);

    @Override
    public MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo process(LevelReader level, BlockPos targetPosition, BlockPos referencePos,
                                                                  StructureTemplate.StructureBlockInfo original,
                                                                  StructureTemplate.StructureBlockInfo processed,
                                                                  StructurePlaceSettings settings, @Nullable StructureTemplate template) {
        return processed;
    }

    @Override
    public StructureTemplate.@Nullable StructureEntityInfo processEntity(LevelReader level, BlockPos seedPos,
                                                                       StructureTemplate.StructureEntityInfo original,
                                                                       StructureTemplate.StructureEntityInfo processed,
                                                                       StructurePlaceSettings settings, StructureTemplate template) {
        if (processed == null || !"mcslime:gordo_slime".equals(processed.nbt.getStringOr("id", ""))) return processed;
        float want;
        if (toward.isPresent()) {
            double dx = toward.get().get(0) - processed.pos.x, dz = toward.get().get(1) - processed.pos.z;
            want = (float) Math.toDegrees(Math.atan2(-dx, dz));
        } else if (yaw.isPresent()) {
            want = yaw.get();
        } else {
            return processed;
        }
        // placement then turns the entity by the piece's rotation: pre-turn it back so it lands at the wanted yaw
        float turn = switch (settings.getRotation()) {
            case CLOCKWISE_90 -> 90F;
            case CLOCKWISE_180 -> 180F;
            case COUNTERCLOCKWISE_90 -> 270F;
            default -> 0F;
        };
        CompoundTag nbt = processed.nbt.copy();
        ListTag rot = new ListTag();
        rot.add(FloatTag.valueOf(want - turn));
        rot.add(FloatTag.valueOf(0F));
        nbt.put("Rotation", rot);
        return new StructureTemplate.StructureEntityInfo(processed.pos, processed.blockPos, nbt);
    }
}
