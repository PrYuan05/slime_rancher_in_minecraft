package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PortalRingBlock;
import com.pryuan.mcslime.block.PortalRingShape;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Bakes the great portal ring's cells from {@link PortalRingShape}: still block models, so they cost no more than any other
 * block once their chunk is built. The model file only names the three pictures, one element for each, in the shape's order.
 */
public final class PortalRingModels {
    private static final String[] PICTURES = {"portal_ring_stone", "portal_ring_bronze", "portal_ring_tile"};
    private static final float ATLAS = 32;

    private PortalRingModels() {}

    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        BlockState any = McSlimeBlocks.PORTAL_RING.get().defaultBlockState();
        BlockStateModel named = models.get(any);
        if (named == null) return;
        BakedQuad.MaterialInfo[] pictures = pictures(named);
        if (pictures == null) {
            McSlimeMod.LOGGER.error("[PortalRing] the model does not name its three pictures: the ring stays a plain plate");
            return;
        }
        for (BlockState state : any.getBlock().getStateDefinition().getPossibleStates()) {
            int x = state.getValue(PortalRingBlock.X) - PortalRingShape.REACH, z = state.getValue(PortalRingBlock.Z) - PortalRingShape.REACH;
            List<BakedQuad> quads = new ArrayList<>();
            for (PortalRingShape.Face f : PortalRingShape.cell(state.getValue(PortalRingBlock.SMALL), x, z)) quads.add(quad(f, pictures[f.picture()]));
            models.put(state, new SingleVariant(new Cell(List.copyOf(quads), named.particleMaterial(), named.materialFlags())));
        }
    }

    private static BakedQuad.MaterialInfo @Nullable [] pictures(BlockStateModel named) {
        BakedQuad.MaterialInfo[] found = new BakedQuad.MaterialInfo[PICTURES.length];
        List<BlockStateModelPart> parts = new ArrayList<>();
        named.collectParts(RandomSource.create(0), parts);
        for (BlockStateModelPart part : parts) for (BakedQuad q : part.getQuads(null)) for (int i = 0; i < PICTURES.length; i++) {
            BakedQuad.MaterialInfo m = q.materialInfo();
            if (!m.sprite().contents().name().getPath().endsWith(PICTURES[i])) continue;
            found[i] = new BakedQuad.MaterialInfo(m.sprite(), m.layer(), m.itemRenderType(), m.itemGlintRenderType(), m.itemGlintSpecialRenderType(),
                    -1, m.shadeDirectionOverride(), m.lightEmission(), false);
        }
        for (BakedQuad.MaterialInfo m : found) if (m == null) return null;
        return found;
    }

    private static BakedQuad quad(PortalRingShape.Face f, BakedQuad.MaterialInfo picture) {
        float[] a = f.at();
        Vector3f[] p = new Vector3f[4];
        long[] uv = new long[4];
        for (int v = 0; v < 4; v++) {
            int c = 3 - v;   // the game goes round a face the other way
            p[v] = new Vector3f(a[c * 3], a[c * 3 + 1], a[c * 3 + 2]);
            uv[v] = UVPair.pack(picture.sprite().getU(f.uv()[c * 2] / ATLAS), picture.sprite().getV(f.uv()[c * 2 + 1] / ATLAS));
        }
        // from the diagonals: a slice that ends in the middle of a lobe has two corners in one place
        Vector3f n = new Vector3f(p[2]).sub(p[0]).cross(new Vector3f(p[3]).sub(p[1])).normalize();
        int normal = BakedNormals.pack(n.x, n.y, n.z), tone = ARGB.color(255, part(f.tone()[0]), part(f.tone()[1]), part(f.tone()[2]));
        return new BakedQuad(p[0], p[1], p[2], p[3], uv[0], uv[1], uv[2], uv[3], Direction.getApproximateNearest(n.x, n.y, n.z), picture,
                BakedNormals.of(normal, normal, normal, normal), BakedColors.of(tone, tone, tone, tone));
    }

    private static int part(float tone) {
        return Math.clamp(Math.round(tone * 255), 0, 255);
    }

    private record Cell(List<BakedQuad> quads, Material.Baked particleMaterial, int materialFlags) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? quads : List.of();
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public TriState ambientOcclusion() {
            return TriState.FALSE;
        }
    }
}
