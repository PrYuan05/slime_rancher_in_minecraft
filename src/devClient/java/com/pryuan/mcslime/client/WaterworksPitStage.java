package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * MCSLIME_CAPTURE_STAGE=waterworks_pit: the Waterworks' lower tunnel B as it is built: the pit without a way across, the Vacpack's water on the
 * button in the ceiling, and the walkway that comes up. Pictures waterworks_pit_*.png, films waterworks_pit_film_*_000.png …
 */
final class WaterworksPitStage {
    private WaterworksPitStage() {}

    /** From the building's own coordinates (origin_mod_y100) to where it stands here. */
    private static final BlockPos BY = new BlockPos(122, 50, -136);
    private static final Vec3 BUTTON = new Vec3(-79.5, 78, 151.5);

    private static final ShotList SHOTS = new ShotList("waterworks_pit_",
            new Shot("01_before_from_the_west", 200, 1, 0, CameraType.FIRST_PERSON, false, s -> { build(s); see(s, new Vec3(-97, 71.2, 151.5), new Vec3(-70, 68.5, 151.5)); }, (s, i) -> {}),
            Shot.late("02_before_down", 60, s -> see(s, new Vec3(-94, 71.5, 151.5), new Vec3(-80, 50, 151.5))),
            Shot.late("03_the_button", 60, s -> see(s, new Vec3(-85, 73.5, 151.5), BUTTON)),
            new Shot("film_1_water", 60, 20, 3, CameraType.FIRST_PERSON, true, s -> { arm(s); see(s, new Vec3(-85.5, 74.5, 151.5), BUTTON); }, (s, i) -> { if (i >= 3 && i < 9) VacpackItem.shootFromVacpack(s.overworld(), player(s)); }),
            Shot.late("04_after_from_the_west", 60, s -> see(s, new Vec3(-97, 71.2, 151.5), new Vec3(-70, 68.5, 151.5))),
            Shot.late("05_after_down", 60, s -> see(s, new Vec3(-94, 71.5, 151.5), new Vec3(-80, 50, 151.5))),
            Shot.late("06_on_the_disc", 60, s -> see(s, new Vec3(-83, 70.62, 151.5), new Vec3(-60, 69.5, 159))),
            Shot.late("07_after_from_the_east", 60, s -> see(s, new Vec3(-66, 71.2, 156.5), new Vec3(-80, 68.5, 151.5))),
            // once more from the side, the whole of it
            new Shot("film_2_rises", 60, 30, 3, CameraType.FIRST_PERSON, false, s -> { build(s); see(s, new Vec3(-95.5, 73.5, 151.5), new Vec3(-80, 62, 151.5)); }, (s, i) -> { if (i == 2) hit(s); }));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static void see(IntegratedServer server, Vec3 eye, Vec3 at) {
        look(server, eye.add(Vec3.atLowerCornerOf(BY)), at.add(Vec3.atLowerCornerOf(BY)));
    }

    private static void hit(IntegratedServer server) {
        ServerLevel level = server.overworld();
        RisingRoutes.jet(level, player(server), BUTTON.add(0, -4, 0).add(Vec3.atLowerCornerOf(BY)), new Vec3(0, 1, 0));
    }

    private static void arm(IntegratedServer server) {
        ServerPlayer p = player(server);
        p.getInventory().clearContent();
        p.getInventory().setItem(0, new ItemStack(McSlimeItems.VACPACK.get()));
        p.getInventory().setSelectedSlot(0);
        VacpackInventoryModel vac = p.getData(McSlimeAttachments.VACPACK_DATA);
        vac.setHasWaterTank(true);
        vac.fillWater(999);
        vac.setSelectedSlot(vac.getWaterSlotIndex());
        p.syncData(McSlimeAttachments.VACPACK_DATA);
    }

    /** The hall as its file has it, over whatever stood here, and its route with a flag of its own: the way is not open yet. */
    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        ServerLevel level = server.overworld();
        String flag = "gate:stage_waterworks_pit_" + level.getGameTime();
        RisingRoute way = RisingRoute.WATERWORKS_PIT.moved(BY);
        RisingRoute.Rise rise = way.rises().getFirst();
        var walkway = server.getStructureTemplateManager().get(rise.structure()).orElseThrow().getSize();
        for (BlockPos p : BlockPos.betweenClosed(rise.low(), rise.low().offset(walkway).offset(-1, -1, -1))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        BlockPos low = new BlockPos(-122, 35, 136).offset(BY);
        server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/ww_lower_b")).orElseThrow()
                .placeInWorld(level, low, low, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        RisingRoutes.TEST.clear();
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, new RisingRoute(List.of(), List.of(new RisingRoute.Target(way.targets().getFirst().box(), flag)), List.of(), List.of(),
                List.of(new RisingRoute.Rise(rise.structure(), rise.low(), flag, rise.towards())), List.of())));
        McSlimeMod.LOGGER.info("[WWPIT] hall at {}", low);
    }
}
