package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=aimed_beam: two light sources that are told where to shine, over the Overworld: one 125 blocks east to an orb, one as from the
 * beam puzzle's tower to the first pillar, 71 blocks, and on east to an orb. With the game set to load 5 chunks round the player, from the sources and,
 * long after they would have been unloaded, from the far end. Then all of the long one from the side. Shots aimed_beam_*.png, log lines [BEAM].
 */
final class AimedBeamStage {
    private AimedBeamStage() {}

    private static final BlockPos LONG = new BlockPos(0, 202, 0), FAR = LONG.offset(125, -1, 0), TOWER = LONG.offset(0, 0, 8), PILLAR = TOWER.offset(18, 0, -69);

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 40) {
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            mc.options.fov().set(70);
            far(mc, 5);
            server.execute(() -> build(server));
        }
        if (t == 240) view(server, -4, 204.5, 5, 40, 201, -12);
        if (t == 300) shot(mc, server, "aimed_beam_1_near");
        if (t == 310) view(server, 128.5, 203.5, 2.5, 60, 201.5, 0.5);
        if (t == 830) shot(mc, server, "aimed_beam_2_far_end");       // the sources' hold of 15 s would be over
        if (t == 840) view(server, 21.5, 204, -58, 0.5, 202, 8.5);
        if (t == 940) shot(mc, server, "aimed_beam_3_pillar");
        if (t == 950) {
            far(mc, 12);
            view(server, 62.5, 216, 72, 62.5, 200, 0.5);
        }
        if (t == 1250) shot(mc, server, "aimed_beam_4_whole");
        if (t == 1270) mc.stop();
    }

    private static void far(Minecraft mc, int chunks) {
        mc.options.renderDistance().set(chunks);
        mc.options.simulationDistance().set(chunks);
    }

    private static void build(IntegratedServer server) {
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        ServerLevel over = server.overworld();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");
        stand(over, PILLAR, McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState().setValue(RadiantProjectorBlock.FACING, Direction.EAST));
        stand(over, PILLAR.east(10), McSlimeBlocks.LIGHT_ORB.get().defaultBlockState());
        stand(over, FAR, McSlimeBlocks.LIGHT_ORB.get().defaultBlockState());
        source(over, LONG, Direction.EAST, FAR);
        source(over, TOWER, Direction.NORTH, PILLAR);
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        view(server, -4, 204.5, 5, 40, 201, -12);
    }

    /** A device by its upper half, on a slab of stone. */
    private static void stand(ServerLevel level, BlockPos upper, BlockState state) {
        for (BlockPos q : BlockPos.betweenClosed(upper.offset(-1, -2, -1), upper.offset(1, -2, 1))) level.setBlock(q, Blocks.STONE_BRICKS.defaultBlockState(), 2);
        level.setBlock(upper.below(), state, 3);
    }

    private static void source(ServerLevel level, BlockPos lens, Direction facing, BlockPos aim) {
        stand(level, lens, McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState().setValue(LightSourceBlock.FACING, facing));
        if (level.getBlockEntity(lens.below()) instanceof LightSourceBlock.LightSourceBlockEntity be) be.setAim(aim);
    }

    private static void view(IntegratedServer server, double x, double y, double z, double tx, double ty, double tz) {
        server.execute(() -> {
            double dx = tx - x, dy = ty - y, dz = tz - z;
            server.getPlayerList().getPlayers().getFirst().teleportTo(server.overworld(), x, y - 1.62D, z, Set.of(),
                    (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), true);
        });
    }

    private static void shot(Minecraft mc, IntegratedServer server, String name) {
        server.execute(() -> {
            ServerLevel over = server.overworld();
            McSlimeMod.LOGGER.info("[BEAM] {}: view {}, simulation {}, sources loaded {} running {}, beams {}", name, server.getPlayerList().getViewDistance(), server.getPlayerList().getSimulationDistance(),
                    over.hasChunkAt(LONG), over.shouldTickBlocksAt(LONG), RadiantBeamNetwork.activeIn(over));
        });
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[BEAM] {}", msg.getString()));
    }
}
