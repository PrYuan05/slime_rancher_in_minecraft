package com.pryuan.mcslime.client.color;

import com.mojang.blaze3d.platform.NativeImage;
import com.pryuan.mcslime.block.ResourceNodeBlock;
import com.pryuan.mcslime.block.ResourceNodeBlock.NodeResource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Colour of a mineral vein's rock base and a geyser's shell (使用者 2026-12-10：「礦脈底座 或是間歇泉本人可以根據礦種與連接地面方塊顏色去改顏色」).
 *
 * <p>The shell textures are stored as near-neutral shading with a mean luminance of {@link #SHELL_LUM}
 * (docs/art_spec_v7/models/rebuild_resource_nodes.py). The tint is the average colour of the top face of the block the node
 * stands on, scaled so the tinted shell lands near that ground's brightness, with a fifth of the held ore's colour mixed in.
 * So a vein on Ember Valley clay reads as warm clay rock, one on Powderfall snow as pale blue-grey stone, and a radiant ore
 * vein leans blue while a jellystone vein leans pink. A node with nothing under it uses a neutral grey ground.
 */
public final class NodeGroundTint {
    /** Mean luminance of the stored shell textures; must match SHELL_LUM in rebuild_resource_nodes.py. */
    private static final double SHELL_LUM = 0.74;
    private static final double ORE_MIX = 0.2;
    private static final double DEPTH = 0.88;
    private static final int NEUTRAL = 0x8A8478;
    /** Average top-face colour per sprite (sprites are stable between resource reloads; a reload re-reads them). */
    private static final Map<Identifier, Integer> SPRITE_AVG = new ConcurrentHashMap<>();
    private static final Map<BlockState, Integer> GROUND = new ConcurrentHashMap<>();
    private static volatile Object modelSetSeen;

    private NodeGroundTint() {}

    public static BlockTintSource source() {
        return new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return 0xFF000000 | tint(NEUTRAL, state);
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                BlockPos lower = state.hasProperty(ResourceNodeBlock.HALF) && state.getValue(ResourceNodeBlock.HALF) == DoubleBlockHalf.UPPER
                        ? pos.below() : pos;
                BlockState ground = level.getBlockState(lower.below());
                int g = ground.isAir() ? NEUTRAL : groundColor(ground);
                return 0xFF000000 | tint(g, state);
            }

            @Override
            public java.util.Set<net.minecraft.world.level.block.state.properties.Property<?>> relevantProperties() {
                return java.util.Set.of(ResourceNodeBlock.RESOURCE, ResourceNodeBlock.HALF);
            }

            @Override
            public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return colorInWorld(state, level, pos);
            }
        };
    }

    /**
     * Ground colour divided by the shell's mean brightness (so the tinted shell lands near the ground's colour), scaled down
     * to keep its hue when a channel would pass white (snow stays blue-grey rather than turning grey), darkened by
     * {@link #DEPTH} so the rock still reads against the ground, with {@link #ORE_MIX} of the ore's colour mixed in.
     */
    static int tint(int ground, BlockState state) {
        NodeResource res = state.hasProperty(ResourceNodeBlock.RESOURCE) ? state.getValue(ResourceNodeBlock.RESOURCE) : NodeResource.UNSET;
        int ore = oreColor(res);
        double[] c = new double[3];
        double max = 1.0;
        for (int i = 0; i < 3; i++) {
            int sh = 16 - 8 * i;
            double g = ((ground >> sh) & 0xFF) / 255.0 / SHELL_LUM;
            if (ore >= 0) g = g * (1 - ORE_MIX) + ((ore >> sh) & 0xFF) / 255.0 / SHELL_LUM * ORE_MIX;
            c[i] = g;
            max = Math.max(max, g);
        }
        int out = 0;
        for (double v : c) out = (out << 8) | (int) Math.round(Math.min(1.0, v / max * DEPTH) * 255);
        return out;
    }

    /** Mean colour of each held resource's animated texture (first frame), or -1 to leave the ground colour alone. */
    private static int oreColor(NodeResource res) {
        return switch (res) {
            case JELLYSTONE -> 0xC32396;
            case RADIANT_ORE -> 0x2977AF;
            case STRANGE_DIAMOND -> 0x2645B2;
            case BLACK_INDIGONIUM -> 0x1D2047;
            case AQUA_GLASS -> 0x226198;
            case TIN_PETAL -> 0x6E719C;
            case LAVA_DUST -> 0x912D1F;
            case SLIME_FOSSIL -> 0x615B7C;
            case PERFECT_SNOWFLAKE -> 0x3374D6;
            case DRIFT_CRYSTAL -> 0xA17ADA;
            case SILKY_SAND -> 0xC06E44;
            case DREAM_BUBBLE -> 0x8067E9;
            case PRIMORDY_OIL -> 0x5527A1;
            case DEEP_BRINE -> 0x206876;
            default -> -1;
        };
    }

    /** Average colour of the ground block's top face (its first UP quad's sprite; the particle sprite if it has none). */
    private static int groundColor(BlockState ground) {
        Object set = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        if (set != modelSetSeen) {          // resource reload: the sprites may have changed
            SPRITE_AVG.clear();
            GROUND.clear();
            modelSetSeen = set;
        }
        return GROUND.computeIfAbsent(ground, NodeGroundTint::computeGround);
    }

    private static int computeGround(BlockState ground) {
        try {
            BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(ground);
            TextureAtlasSprite sprite = null;
            List<BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(RandomSource.create(42L), parts);
            for (BlockStateModelPart part : parts) {
                for (BakedQuad q : part.getQuads(Direction.UP)) {
                    sprite = q.materialInfo().sprite();
                    break;
                }
                if (sprite != null) break;
            }
            if (sprite == null) sprite = model.particleMaterial().sprite();
            SpriteContents c = sprite.contents();
            return SPRITE_AVG.computeIfAbsent(c.name(), k -> average(c));
        } catch (RuntimeException e) {
            return NEUTRAL;
        }
    }

    private static int average(SpriteContents c) {
        NativeImage img = c.getOriginalImage();
        int w = Math.min(c.width(), img.getWidth()), h = Math.min(c.height(), img.getHeight());
        long r = 0, g = 0, b = 0, n = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = img.getPixel(x, y);
                if ((argb >>> 24) < 128) continue;
                r += (argb >> 16) & 0xFF;
                g += (argb >> 8) & 0xFF;
                b += argb & 0xFF;
                n++;
            }
        }
        if (n == 0) return NEUTRAL;
        return (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
    }
}
