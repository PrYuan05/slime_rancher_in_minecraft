package com.pryuan.mcslime.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Optional;

/**
 * One template, never turned ({@code mcslime:fixed_template}): for big set pieces whose shape must keep its own facing
 * and may be any size (a jigsaw turns its start piece at random, and FixedFacingProcessor can only undo that for a
 * square). The template's minimum corner goes at the start chunk's minimum corner, at {@code start_height}.
 * <p>
 * {@code anchor_square} (optional, 0 = off) keeps a structure that used to be an N x N jigsaw piece where it was: the
 * jigsaw's random turn is drawn just as the jigsaw draws it (the chunk's seeded random, after the start height), and the
 * template's corner moves to where that turned N x N square's minimum corner lay (as FixedFacingProcessor placed it),
 * so a part built in the template's first N x N cells lands exactly where it did, and the rest reaches on in +x and
 * +z. The biome is checked at that square's centre (else at the template's corner).
 * <p>
 * {@code offset_x} / {@code offset_z} (optional, 0) move the corner from there: a structure may reach up to 8 chunks from its
 * start chunk either way, so a long one starts before it. {@code anchor_chunk_x} (optional, 0) is where the square's own chunk
 * lies from the start chunk: the turn is drawn, and the square laid, as if the structure started there.
 */
public final class FixedTemplateStructure extends Structure {
    private static final Holder<StructureProcessorList> NO_PROCESSORS = Holder.direct(new StructureProcessorList(List.of()));

    public static final MapCodec<FixedTemplateStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Identifier.CODEC.fieldOf("template").forGetter(s -> s.template),
            StructureProcessorType.LIST_CODEC.optionalFieldOf("processors", NO_PROCESSORS).forGetter(s -> s.processors),
            HeightProvider.CODEC.fieldOf("start_height").forGetter(s -> s.startHeight),
            Codec.intRange(0, 256).optionalFieldOf("anchor_square", 0).forGetter(s -> s.anchorSquare),
            Codec.intRange(-240, 240).optionalFieldOf("offset_x", 0).forGetter(s -> s.offsetX),
            Codec.intRange(-240, 240).optionalFieldOf("offset_z", 0).forGetter(s -> s.offsetZ),
            Codec.intRange(-8, 8).optionalFieldOf("anchor_chunk_x", 0).forGetter(s -> s.anchorChunkX)
    ).apply(i, FixedTemplateStructure::new));

    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, McSlimeMod.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<FixedTemplateStructure>> TYPE =
            TYPES.register("fixed_template", () -> () -> CODEC);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, McSlimeMod.MODID);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("fixed_template", () -> (StructurePieceType) Piece::new);

    private final Identifier template;
    private final Holder<StructureProcessorList> processors;
    private final HeightProvider startHeight;
    private final int anchorSquare, offsetX, offsetZ, anchorChunkX;

    public FixedTemplateStructure(StructureSettings settings, Identifier template, Holder<StructureProcessorList> processors,
                                  HeightProvider startHeight, int anchorSquare, int offsetX, int offsetZ, int anchorChunkX) {
        super(settings);
        this.template = template;
        this.processors = processors;
        this.startHeight = startHeight;
        this.anchorSquare = anchorSquare;
        this.offsetX = offsetX;
        this.offsetZ = offsetZ;
        this.anchorChunkX = anchorChunkX;
    }

    /**
     * Where an N x N jigsaw piece turned by {@code rotation} (Rotation's order: none, 90, 180, 270 clockwise) has its
     * minimum corner, from the start position: {dx, dz}. N = 0: {0, 0}.
     */
    public static int[] anchorOffset(int rotation, int n) {
        if (n <= 0) return new int[]{0, 0};
        int r = rotation & 3;
        return new int[]{r == 1 || r == 2 ? 1 - n : 0, r == 2 || r == 3 ? 1 - n : 0};
    }

    /** How the template is placed: never turned, entities kept, the processors after the structure-block filter. */
    public static StructurePlaceSettings placeSettings(StructureProcessorList processors) {
        StructurePlaceSettings s = new StructurePlaceSettings();
        s.setRotation(Rotation.NONE);
        s.setKnownShape(true);
        s.setIgnoreEntities(false);
        s.setFinalizeEntities(true);
        s.addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
        processors.list().forEach(s::addProcessor);
        return s;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        WorldgenRandom random = context.random();
        if (anchorChunkX != 0) {   // the draws of a structure that starts in the square's own chunk
            chunk = new ChunkPos(chunk.x() + anchorChunkX, chunk.z());
            random = new WorldgenRandom(new LegacyRandomSource(0L));
            random.setLargeFeatureSeed(context.seed(), chunk.x(), chunk.z());
        }
        int y = startHeight.sample(random, new WorldGenerationContext(context.chunkGenerator(), context.heightAccessor()));
        // drawn as the jigsaw draws its start piece's turn: the next draw after the start height
        int[] off = anchorOffset(Rotation.getRandom(random).ordinal(), anchorSquare);
        BlockPos corner = new BlockPos(chunk.getMinBlockX() + off[0] + offsetX, y, chunk.getMinBlockZ() + off[1] + offsetZ);
        BlockPos check = anchorSquare > 0 ? corner.offset(anchorSquare / 2 - offsetX, 0, anchorSquare / 2 - offsetZ) : corner;
        StructureTemplateManager templates = context.structureTemplateManager();
        return Optional.of(new GenerationStub(check, builder -> builder.addPiece(new Piece(templates, template, processors, corner))));
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }

    /** The placed template; it keeps its processor list's id so it places the same after a reload. */
    public static final class Piece extends TemplateStructurePiece {
        private final String processorsId;

        Piece(StructureTemplateManager templates, Identifier template, Holder<StructureProcessorList> processors, BlockPos corner) {
            super(PIECE.get(), 0, templates, template, template.toString(), FixedTemplateStructure.placeSettings(processors.value()), corner);
            this.processorsId = processors.unwrapKey().map(k -> k.identifier().toString()).orElse("");
        }

        Piece(StructurePieceSerializationContext context, CompoundTag tag) {
            super(PIECE.get(), tag, context.structureTemplateManager(), id -> FixedTemplateStructure.placeSettings(lookup(context, tag.getStringOr("Processors", ""))));
            this.processorsId = tag.getStringOr("Processors", "");
        }

        private static StructureProcessorList lookup(StructurePieceSerializationContext context, String id) {
            if (id.isEmpty()) return NO_PROCESSORS.value();
            return context.registryAccess().lookupOrThrow(Registries.PROCESSOR_LIST)
                    .getValue(ResourceKey.create(Registries.PROCESSOR_LIST, Identifier.parse(id)));
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            tag.putString("Processors", processorsId);
        }

        @Override
        protected void handleDataMarker(String markerId, BlockPos position, ServerLevelAccessor level, RandomSource random, BoundingBox chunkBB) {
        }
    }
}
