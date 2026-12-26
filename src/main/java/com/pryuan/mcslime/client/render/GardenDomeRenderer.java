package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.GardenDomeBlock;
import com.pryuan.mcslime.block.GardenDomeBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

import java.util.HashMap;
import java.util.Map;

/**
 * Renders the planted crop/fruit as a glowing fluorescent-green silhouette in the lit hoop at the back of the dome's
 * mouth (model garden_dome.json by build_ranch_machines.py: the hoop's middle at x 8, y 17.17, its plate at z 11.13), and the
 * "planted/total" count in the same green on the dark label of the visor over the mouth, which leans back by 47 degrees.
 * The dome stands on a 5 px plinth so the corner rail's raised outer edge does not hide its blue band. With nothing
 * planted the hoop stays empty and the label dark.
 */
public class GardenDomeRenderer implements BlockEntityRenderer<GardenDomeBlockEntity, GardenDomeRenderer.RenderState> {
    private final Font font;
    private final ItemModelResolver itemModelResolver;

    public GardenDomeRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class RenderState extends BlockEntityRenderState {
        public Direction facing = Direction.SOUTH;
        public boolean hasIcon = false;
        public int plantedCount = 0;
        public int totalSoil = 49;
        public final ItemStackRenderState icon = new ItemStackRenderState();
        public @Nullable TextureAtlasSprite iconSprite;
    }

    /** One green silhouette texture per item sprite, made the first time that crop is shown. */
    private static final Map<Identifier, Identifier> SILHOUETTES = new HashMap<>();
    private static final RandomSource PICK = RandomSource.create(0L);

    /** The sprite's opaque pixels in three fluorescent greens by brightness (the LED look of the SR2 dome's display). */
    private static Identifier silhouette(TextureAtlasSprite sprite) {
        Identifier key = sprite.contents().name();
        Identifier have = SILHOUETTES.get(key);
        if (have != null) return have;
        int w = sprite.contents().width(), h = sprite.contents().height();
        NativeImage img = new NativeImage(w, h, true);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = sprite.getPixelARGB(0, x, y);
                int a = argb >>> 24;
                if (a < 128) { img.setPixel(x, y, 0); continue; }
                float lum = (0.299F * ((argb >> 16) & 255) + 0.587F * ((argb >> 8) & 255) + 0.114F * (argb & 255)) / 255.0F;
                int c = lum > 0.62F ? 0xFFDCFF8A : lum > 0.30F ? 0xFF9BEA3C : 0xFF4FB424;
                img.setPixel(x, y, c);
            }
        }
        Identifier id = com.pryuan.mcslime.McSlimeMod.id("dynamic/dome_silhouette/" + key.getNamespace() + "/" + key.getPath());
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, img));
        SILHOUETTES.put(key, id);
        return id;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public int getViewDistance() {
        return 24;
    }

    @Override
    public void extractRenderState(
            GardenDomeBlockEntity be,
            RenderState state,
            float partialTick,
            Vec3 cameraPos,
            @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = be.getBlockState().hasProperty(GardenDomeBlock.FACING)
                ? be.getBlockState().getValue(GardenDomeBlock.FACING) : Direction.SOUTH;
        state.plantedCount = be.getPlantedCount();
        state.totalSoil = be.getTotalSoil();

        ItemStack stack = be.getPlantedIcon();
        state.hasIcon = !stack.isEmpty();
        if (state.hasIcon) {
            itemModelResolver.updateForTopItem(state.icon, stack, ItemDisplayContext.GUI, be.getLevel(), null, (int) be.getBlockPos().asLong());
            var mat = state.icon.pickParticleMaterial(PICK);
            state.iconSprite = mat != null ? mat.sprite() : null;
        } else {
            state.iconSprite = null;
        }
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords;
        float yRot = switch (state.facing) {
            case SOUTH -> 0.0F;
            case EAST -> 90.0F;
            case NORTH -> 180.0F;
            case WEST -> -90.0F;
            default -> 0.0F;
        };

        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, yRot);

        if (state.hasIcon) {
            if (state.iconSprite != null) {   // glowing green silhouette in the hoop's dark centre
                Identifier tex = silhouette(state.iconSprite);
                float hs = 0.125F, cy = 17.17F / 16.0F, z = 3.13F / 16.0F + 0.004F;
                collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(tex), (pose, vc) -> {
                    glowVertex(pose, vc, -hs, cy - hs, z, 0.0F, 1.0F);
                    glowVertex(pose, vc, hs, cy - hs, z, 1.0F, 1.0F);
                    glowVertex(pose, vc, hs, cy + hs, z, 1.0F, 0.0F);
                    glowVertex(pose, vc, -hs, cy + hs, z, 0.0F, 0.0F);
                });
            }

            String label = state.plantedCount + "/" + state.totalSoil;
            FormattedCharSequence seq = Component.literal(label).getVisualOrderText();
            int wide = font.width(seq) - 1;
            poseStack.pushPose();   // on the visor's label, 5 px wide and 2.6 px high
            poseStack.translate(0.0, 21.55 / 16.0, 4.79 / 16.0);
            poseStack.rotateDegrees(Axis.XP, -47.0F);
            float ts = Math.min(1.0F / 90.0F, 4.6F / 16.0F / wide);
            poseStack.translate(0.0, 3.5F * ts, 0.005);
            poseStack.scale(ts, -ts, ts);
            collector.submitText(poseStack, -wide / 2.0F, 0.0F, seq, false, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0, 0xFF9BEA3C, 0, 0);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    /** Full-bright, upward normal: the LED silhouette is lit the same from every side and at night. */
    private static void glowVertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v) {
        vc.addVertex(pose, x, y, z).setColor(1.0F, 1.0F, 1.0F, 1.0F).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0).setNormal(pose, 0, 1, 0);
    }
}
