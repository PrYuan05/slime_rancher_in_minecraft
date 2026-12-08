package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Route A soft distance haze over the archipelago islands: the fog starts at 45 % of the render distance instead
 * of near its end, so far cliffs and the opposite islands fade into each zone's pastel fog colour (biome json)
 * rather than ending in a hard, jagged block edge. Overworld island biomes only; the Grey Labyrinth keeps its own
 * atmosphere renderer. Route A M2 adds the sea-fog barrier ({@link com.pryuan.mcslime.world.archipelago.SeaFog}).
 */
public final class ArchipelagoFog {
    private static final float START_FRACTION = 0.45F;
    private static float blend = 0.0F;

    private ArchipelagoFog() {}

    public static void onRenderFog(ViewportEvent.RenderFog event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) {
            blend = 0.0F;
            seaBlend = 0.0F;
            return;
        }
        var pos = event.getCamera().position();
        Holder<Biome> biome = mc.level.getBiome(BlockPos.containing(pos.x, pos.y, pos.z));
        boolean island = biome.unwrapKey().map(k -> k.identifier().getNamespace().equals(McSlimeMod.MODID)).orElse(false);
        // route A sea-fog barrier: far out over the slime sea the fog closes in to 24 blocks (eased like the haze)
        boolean barrier = com.pryuan.mcslime.world.archipelago.SeaFog.clientEnabled && offshore(pos.x, pos.z);
        seaBlend += ((barrier ? 1.0F : 0.0F) - seaBlend) * 0.03F;
        // ease in / out over ~2 s so walking across a biome line does not pop the fog
        blend += ((island ? 1.0F : 0.0F) - blend) * 0.02F;
        if (blend < 0.01F && seaBlend < 0.01F) return;
        float far = event.getFarPlaneDistance();
        float near = event.getNearPlaneDistance();
        float target = Math.min(near, far * START_FRACTION);
        event.setNearPlaneDistance(near + (target - near) * blend);
        if (seaBlend > 0.01F) {
            float seaFar = com.pryuan.mcslime.world.archipelago.SeaFog.FOG_DISTANCE;
            float f = event.getFarPlaneDistance();
            event.setFarPlaneDistance(f + (Math.min(f, seaFar) - f) * seaBlend);
            event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), event.getFarPlaneDistance() * 0.2F));
        }
    }

    private static float seaBlend = 0.0F;
    private static int lastX = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;
    private static boolean lastOffshore;

    /** Cached per block column: the topology lookups are cheap but run on every fog event. */
    private static boolean offshore(double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (bx != lastX || bz != lastZ) {
            lastX = bx;
            lastZ = bz;
            lastOffshore = com.pryuan.mcslime.world.archipelago.SeaFog.farOffshore(bx, bz);
        }
        return lastOffshore;
    }
}
