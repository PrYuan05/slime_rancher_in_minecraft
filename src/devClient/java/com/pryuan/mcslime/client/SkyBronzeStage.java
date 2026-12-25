package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthBrassBandBlock;
import com.pryuan.mcslime.block.LabyrinthBrassRingBlock;
import com.pryuan.mcslime.block.LabyrinthTowerGemDoorBlockEntity;
import com.pryuan.mcslime.block.BrassFrameGeometry;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=sky_bronze: the pale bronze of the sky buildings (band, round frames, hoops, chain, pendants, grate). The buildings stand
 * out in the labyrinth's empty sky; the core hall and the greenhouse's stand high in their own zones, for the light there. A building
 * whose template is not on this branch is left out with its pictures. Pictures sky_bronze_*.png.
 *
 * <p>MCSLIME_CAPTURE_STAGE=beam_door: the round beam door (strand_beam_door), whose ring, seal and sill are of the same bronze: in the dream gate, in the
 * overworld's way from Starlight Strand (shut and open), and Ember Valley's way, where only the chains are bronze. Pictures beam_door_*.png.
 *
 * <p>MCSLIME_CAPTURE_STAGE=tower_d_door: Tower D's doorway with the three gems in their bronze mounts, dull as its template has them, then with the round
 * gem door and one statue after the other fed. Pictures tower_d_door_*.png.
 */
final class SkyBronzeStage {
    private SkyBronzeStage() {}

    private static final Map<String, BlockPos> AT = Map.of("tower_d", new BlockPos(3600, 66, 3200), "dream_gate", new BlockPos(3700, 66, 3200), "tower_e", new BlockPos(3800, 66, 3200),
            "lower_bridge", new BlockPos(3900, 100, 3200), "terr_gate", new BlockPos(3990, 66, 3200), "core_hall", new BlockPos(-58, 150, -272),
            "terr_pillars", new BlockPos(180, 160, -300), "terr_hall", new BlockPos(240, 170, -300));
    /** A wall and a pillar of our own: one frame of each small size, two hoops, the grate. */
    private static final BlockPos WALL = new BlockPos(3520, 110, 3200);

    private static final ShotList SHOTS = shots();

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static final ShotList BEAM_DOOR = beamDoor();

    static void tickBeamDoor(Minecraft mc, IntegratedServer server, int now) { BEAM_DOOR.tick(mc, server, now); }

    /** Tower D on its own; the middle of its doorway's front and the gate its statues would open. */
    private static final BlockPos TOWER = new BlockPos(3600, 57, 3200), DOORWAY = TOWER.offset(26, 54, 54);
    private static final String STATUES = "labyrinth:shot_tower_d_door";
    /** From where one looks and at what, in the template's own cells: the front, the left, from below, the left joint, the right, and nearer before the door. */
    private static final double[] FRONT = {26.5, 56.88, 65.5, 26.5, 57.7, 53}, LEFT = {17.5, 60.08, 62.5, 24, 59.3, 55}, BELOW = {18.2, 55.68, 58.6, 21.2, 60.5, 54.6},
            JOINT = {22.2, 58.88, 58.2, 23.6, 59.3, 55}, RIGHT = {34.6, 59.68, 59.6, 30.2, 59.7, 55}, BEFORE = {27.6, 55.2, 60.4, 26.4, 57.1, 55};

    private static final ShotList TOWER_DOOR = towerDoor();

    static void tickTowerDoor(Minecraft mc, IntegratedServer server, int now) { TOWER_DOOR.tick(mc, server, now); }

    private static ShotList towerDoor() {
        List<Shot> l = new ArrayList<>();
        l.add(still("go", 59, s -> {
            quiet(s);
            place(s, "tower_d", TOWER);
            McSlimeBlocks.LABYRINTH_TOWER_GEMS.forEach((kind, gem) -> s.getLevel(LabyrinthDimension.LEVEL).setBlock(kind.at(DOORWAY, Direction.SOUTH), gem.get().defaultBlockState(), 2));
            see(s, FRONT);
        }));
        for (int i = 0; i < 4; i++) l.add(still("wait" + i, 59, s -> {}));
        door(l, "01_front", FRONT);
        door(l, "02_left", LEFT);
        door(l, "03_from_below", BELOW);
        door(l, "04_joint", JOINT);
        door(l, "05_right", RIGHT);
        door(l, "06_twin_near", 22.4, 56.6, 58.1, 23.6, 57, 55.6);
        door(l, "07_top_near", 27.5, 58.1, 58.9, 26.5, 58.6, 55.8);
        door(l, "08_8_blocks_a", 26.5, 56.4, 63.5, 26.5, 57.3, 55);
        door(l, "09_8_blocks_b", 26.6, 56.4, 63.6, 26.5, 57.3, 55);
        door(l, "09b_side_arc_meets_the_arch", 22.6, 56.4, 57.6, 23, 54.6, 55);
        door(l, "09c_arc_meets_the_band", 22.2, 57.4, 58.4, 20.6, 58.7, 55);
        l.add(still("10_gem_door_front", 59, s -> {
            ServerLevel level = s.getLevel(LabyrinthDimension.LEVEL);
            McSlimeBlocks.LABYRINTH_TOWER_GEM_DOOR.get().cells(DOORWAY, Direction.SOUTH).forEach((p, state) -> level.setBlock(p, state, 3));
            ((LabyrinthTowerGemDoorBlockEntity) level.getBlockEntity(DOORWAY.below(2))).setGateId(STATUES);
            see(s, FRONT);
        }));
        door(l, "11_gem_door_left", LEFT);
        l.add(still("12_two_lit_front", 59, s -> { feed(s, "twin"); feed(s, "sloomber"); see(s, FRONT); }));
        door(l, "13_two_lit_before_the_door", BEFORE);
        door(l, "14_two_lit_right", RIGHT);
        door(l, "15_lit_near", 27.5, 58.1, 58.9, 26.5, 58.6, 55.8);
        l.add(still("all_go", 59, s -> { feed(s, "shadow"); see(s, BEFORE); }));
        l.add(still("all_wait", 59, s -> {}));
        door(l, "16_all_lit_open", BEFORE);
        l.add(still("17_night", 59, s -> { ShotList.run(s, "time set 18000"); see(s, FRONT); }));
        l.add(new Shot("18_inventory", 59, 1, 0, CameraType.FIRST_PERSON, true, s -> {
            ServerPlayer p = ShotList.player(s);
            p.setGameMode(GameType.CREATIVE);
            int slot = 0;
            for (var gem : McSlimeBlocks.LABYRINTH_TOWER_GEMS.values()) p.getInventory().setItem(slot++, new ItemStack(gem.get()));
            p.getInventory().setItem(slot++, new ItemStack(McSlimeBlocks.LABYRINTH_TOWER_GEM_DOOR.get()));
            p.getInventory().setItem(slot++, new ItemStack(McSlimeBlocks.labyrinthBrassRing(9)));
            p.getInventory().setItem(slot, new ItemStack(BuiltInRegistries.ITEM.getValue(McSlimeMod.id("labyrinth_sky_copper_band"))));
        }, (s, i) -> {}));
        return new ShotList("tower_d_door_", l.toArray(new Shot[0]));
    }

    private static void door(List<Shot> l, String name, double... from) { l.add(still(name, 59, s -> see(s, from))); }

    private static void see(IntegratedServer s, double[] v) { look(s, TOWER, v[0], v[1], v[2], v[3], v[4], v[5]); }

    private static void feed(IntegratedServer s, String slime) {
        LinkNodeManager.submitStatueCondition(s.overworld(), STATUES, slime, Set.of("twin", "sloomber", "shadow"));
    }

    private static ShotList beamDoor() {
        List<Shot> l = new ArrayList<>();
        l.add(still("go", 59, s -> { quiet(s); place(s, "dream_gate", AT.get("dream_gate")); look(s, "dream_gate", 27.5, 58.5, 31, 27.5, 60.2, 17); }));
        for (int i = 0; i < 3; i++) l.add(still("wait" + i, 59, s -> {}));
        add(l, "dream_gate", "01_dream_gate_front", 27.5, 58.5, 31, 27.5, 60.2, 17);
        add(l, "dream_gate", "02_dream_gate_near", 24.6, 57.6, 23.4, 22.4, 58.4, 17.5);
        add(l, "dream_gate", "03_dream_gate_seal", 26.2, 60.6, 23, 27.5, 62.6, 17);
        l.add(still("strand_go", 59, s -> strand(s, 114.5, 25.5, 42.5, 99.5, 25.6, 40.3)));
        for (int i = 0; i < 8; i++) l.add(still("strand_wait" + i, 59, s -> {}));
        l.add(Shot.late("04_strand_hall", 60, s -> strand(s, 114.5, 25.5, 42.5, 99.5, 25.6, 40.3)));
        l.add(Shot.late("05_strand_near", 60, s -> strand(s, 106.5, 23.2, 43.4, 100.6, 24.6, 36.5)));
        l.add(Shot.late("06_strand_from_the_cave", 60, s -> strand(s, 86.5, 23.6, 41.5, 97, 25, 40.4)));
        l.add(still("strand_open", 59, s -> {
            com.pryuan.mcslime.progression.ProgressionSavedData.get(s.overworld()).unlockFlag(com.pryuan.mcslime.world.archipelago.PortalNetwork.BEAM_STARLIGHT_LABYRINTH);
            strand(s, 114.5, 25.5, 42.5, 99.5, 25.6, 40.3);
        }));
        for (int i = 0; i < 3; i++) l.add(still("open_wait" + i, 59, s -> {}));
        l.add(Shot.late("07_strand_hall_open", 60, s -> strand(s, 114.5, 25.5, 42.5, 99.5, 25.6, 40.3)));
        l.add(still("ember_go", 59, s -> ember(s, 38.5, 17.6, 57, 38.5, 18.8, 70)));
        for (int i = 0; i < 8; i++) l.add(still("ember_wait" + i, 59, s -> {}));
        l.add(Shot.late("08_ember_door", 60, s -> ember(s, 38.5, 17.6, 57, 38.5, 18.8, 70)));
        l.add(Shot.late("09_ember_chains", 60, s -> ember(s, 38.5, 18, 112, 38.5, 21.5, 123)));
        return new ShotList("beam_door_", l.toArray(new Shot[0]));
    }

    /** In story/ss_labyrinth_rift_v2's own cells: its garden stands 198 blocks in and 56 up. */
    private static void strand(IntegratedServer s, double x, double y, double z, double tx, double ty, double tz) {
        var way = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlight();
        double floor = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.RIFT_FLOOR_Y - 56;
        double[] eye = way.riftWorld(x - 198, z), at = way.riftWorld(tx - 198, tz);
        overworld(s, new Vec3(eye[0], floor + y, eye[1]), new Vec3(at[0], floor + ty, at[1]));
    }

    /** In story/ev_labyrinth_gate_v2's own cells (its lowest corner: worldgen/structure/story_ev_labyrinth_gate.json). */
    private static void ember(IntegratedServer s, double x, double y, double z, double tx, double ty, double tz) {
        Vec3 o = new Vec3(-112 * 16 - 46, 80, -44 * 16 - 50);
        overworld(s, o.add(x, y, z), o.add(tx, ty, tz));
    }

    private static void overworld(IntegratedServer s, Vec3 eye, Vec3 at) {
        ShotList.player(s).setGameMode(GameType.SPECTATOR);
        ShotList.look(s, eye, at);
    }

    private static void quiet(IntegratedServer s) {
        ShotList.run(s, "gamerule spawn_mobs false");
        ShotList.run(s, "time set 6000");
        SlimeWeatherManager.applyWeather(s.getLevel(LabyrinthDimension.LEVEL), SlimeWeatherType.CLEAR, 72000);
    }

    private static void place(IntegratedServer s, String name, BlockPos at) {
        ServerLevel level = s.getLevel(LabyrinthDimension.LEVEL);
        s.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/" + name)).ifPresentOrElse(t -> {
            load(level, at, t.getSize().getX(), t.getSize().getZ());
            McSlimeMod.LOGGER.info("[SHOTS] {} at {}: {}", name, at, t.placeInWorld(level, at, at, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        }, () -> McSlimeMod.LOGGER.info("[SHOTS] {} is not on this branch", name));
    }

    private static ShotList shots() {
        List<Shot> l = new ArrayList<>();
        l.add(still("go", 59, s -> { build(s); look(s, "dream_gate", 24, 77, 30, 24, 77.5, 17); }));
        for (int i = 0; i < 4; i++) l.add(still("wait" + i, 59, s -> {}));
        add(l, "dream_gate", "01_dream_gate", 24, 77, 30, 24, 77.5, 17);
        add(l, "dream_gate", "02_chains_near", 23.2, 76.4, 22.2, 20.6, 75.6, 17.5);
        add(l, "dream_gate", "03_dream_gate_low", 27.5, 58.5, 31, 27.5, 61, 17);
        add(l, "dream_gate", "03b_floor_ring_close", 24.2, 55.75, 27.6, 29.5, 55.15, 23.5);
        add(l, "dream_gate", "03c_floor_ring_along", 33.6, 55.6, 26.6, 34.7, 55.05, 21);
        add(l, "dream_gate", "03d_frame_meets_the_band", 23.5, 62.5, 22.5, 20.3, 61.6, 17);
        go(l, "tower_d", 20.5, 57, 67.5, 26.3, 55.8, 55);
        add(l, "tower_d", "04_tower_d_door", 20.5, 57, 67.5, 26.3, 55.8, 55);
        add(l, "tower_d", "05_tower_d_frame_near", 22.2, 58.9, 58.4, 26.5, 58.6, 55.2);
        add(l, "tower_d", "06_tower_d_8_blocks_a", 26.5, 57, 63.5, 26.5, 56.5, 55);
        add(l, "tower_d", "07_tower_d_8_blocks_b", 26.6, 57, 63.6, 26.5, 56.5, 55);
        go(l, "tower_e", 24.5, 75.6, 26, 19, 75.6, 20);
        add(l, "tower_e", "08_tower_e_chains", 24.5, 75.6, 26, 19, 75.6, 20);
        add(l, "lower_bridge", "09_lower_bridge", 27, 18.5, 24, 15, 22, 6);
        l.add(still("wall_go", 59, s -> look(s, WALL, 8, 4.5, 13, 8, 4, 0)));
        l.add(still("10_small_frames_and_hoops", 59, s -> look(s, WALL, 8, 4.5, 13, 8, 4, 0)));
        l.add(still("11_hoops_near", 40, s -> look(s, WALL, 14.2, 6.4, 6.2, 17.2, 4.4, 2.2)));
        l.add(still("12_grate_near", 40, s -> look(s, WALL, 3.4, 4.6, 4.2, 5.6, 6.6, 0)));
        go(l, "terr_pillars", 33, 66.8, 11.5, 28.5, 64.2, 5.5);
        add(l, "terr_pillars", "13_greenhouse_pillars", 33, 66.8, 11.5, 28.5, 64.2, 5.5);
        add(l, "terr_pillars", "14_greenhouse_pillars_wide", 28.5, 69.5, 15.5, 28.3, 64.3, 5.5);
        go(l, "terr_hall", 50.5, 8.2, 22, 50.5, 3.4, 11.5);
        add(l, "terr_hall", "15_greenhouse_hall", 50.5, 8.2, 22, 50.5, 3.4, 11.5);
        go(l, "terr_gate", 66, 98, 87, 58, 97, 77);
        add(l, "terr_gate", "16_greenhouse_gate_chains", 66, 98, 87, 58, 97, 77);
        go(l, "core_hall", 56, 15, 40, 62, 9.2, 55);
        go(l, "core_hall", 56, 15, 40, 62, 9.2, 55);
        add(l, "core_hall", "17_core_hall", 56, 15, 40, 62, 9.2, 55);
        add(l, "core_hall", "18_core_hall_basin", 56, 13.2, 31, 64, 7.5, 47);
        add(l, "core_hall", "19_core_hall_window", 45, 12.5, 56.5, 31.5, 14.5, 56.5);
        add(l, "core_hall", "19b_core_hall_window_corner", 36.5, 12, 48.5, 31.5, 10.8, 46.5);
        add(l, "core_hall", "20_core_hall_frame_near", 56.5, 11.6, 38.6, 60.5, 9.2, 42.4);
        l.add(still("night_go", 59, s -> { ShotList.run(s, "time set 18000"); look(s, "dream_gate", 24, 77, 30, 24, 77.5, 17); }));
        add(l, "dream_gate", "21_dream_gate_night", 24, 77, 30, 24, 77.5, 17);
        l.add(still("map_go", 59, s -> { ShotList.run(s, "time set 6000"); map(s, 0, 0); }));
        l.add(still("map_wait", 59, s -> {}));
        l.add(still("22_map_swirl", 59, s -> map(s, 0, 0.35)));
        l.add(still("map_go2", 59, s -> map(s, 2, 0.2)));
        l.add(still("map_wait2", 59, s -> {}));
        l.add(still("23_map_gem_tower", 59, s -> map(s, 2, 0.2)));
        l.add(still("24_map_temple", 59, s -> map(s, 1, 0.3)));
        l.add(still("map_go3", 59, s -> go(s, new Vec3(-183, 92.5, 411.5), new Vec3(-188.2, 89.8, 406.8))));
        l.add(still("25_map_tower_hoops", 59, s -> go(s, new Vec3(-183, 92.5, 411.5), new Vec3(-188.2, 89.8, 406.8))));
        l.add(still("26_map_tower_hoops_low", 59, s -> go(s, new Vec3(-185.2, 88.2, 409.4), new Vec3(-187.6, 89.4, 406.6))));
        l.add(new Shot("27_inventory", 59, 1, 0, CameraType.FIRST_PERSON, true, SkyBronzeStage::items, (s, i) -> {}));
        return new ShotList("sky_bronze_", l.toArray(new Shot[0]));
    }

    private static Shot still(String name, int ready, Consumer<IntegratedServer> first) {
        return new Shot(name, ready, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
    }

    /** On the way to another building: a picture nobody needs, while its sections are drawn. */
    private static void go(List<Shot> l, String building, double x, double y, double z, double tx, double ty, double tz) { add(l, building, "go_" + building + l.size(), x, y, z, tx, ty, tz); }

    private static void add(List<Shot> l, String building, String name, double x, double y, double z, double tx, double ty, double tz) {
        if (SkyBronzeStage.class.getResource("/data/mcslime/structure/sr2_bld/" + building + ".nbt") == null) return;
        l.add(still(name, 59, s -> look(s, building, x, y, z, tx, ty, tz)));
    }

    private static void build(IntegratedServer s) {
        ServerLevel level = s.getLevel(LabyrinthDimension.LEVEL);
        quiet(s);
        AT.forEach((name, at) -> place(s, name, at));
        load(level, WALL, 24, 16);
        BlockState smooth = McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState(), paving = McSlimeBlocks.LABYRINTH_SKY_PAVING.get().defaultBlockState();
        for (int x = -2; x <= 22; x++) for (int z = -1; z <= 12; z++) level.setBlock(WALL.offset(x, -1, z), paving, 2);
        for (int x = -2; x <= 13; x++) for (int y = 0; y <= 10; y++) level.setBlock(WALL.offset(x, y, -1), smooth, 2);
        for (int x = -2; x <= 13; x++) level.setBlock(WALL.offset(x, 10, -1), McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND.get().defaultBlockState(), 2);
        int left = -1;
        for (int d : new int[]{2, 3, 4}) { ring(level, WALL.offset(left, 0, 0), d); left += d + 1; }
        ring(level, WALL.offset(9, 0, 0), 5);
        BlockState grate = BuiltInRegistries.BLOCK.getValue(McSlimeMod.id("labyrinth_sky_copper_grate")).defaultBlockState();
        for (int x = 4; x <= 7; x++) for (int y = 5; y <= 8; y++) level.setBlock(WALL.offset(x, y, -1), grate, 3);
        for (int x = 16; x <= 19; x++) for (int z = 0; z <= 3; z++) for (int y = 0; y <= 10; y++) level.setBlock(WALL.offset(x, y, z), smooth, 2);
        hoop(level, 1, 8);
        hoop(level, 4, 9);
        hoop(level, 7, 14);
    }

    private static void load(ServerLevel level, BlockPos at, int sx, int sz) {
        for (int x = (at.getX() - 4) >> 4; x <= (at.getX() + sx + 4) >> 4; x++) for (int z = (at.getZ() - 4) >> 4; z <= (at.getZ() + sz + 4) >> 4; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
    }

    /** One round frame on the wall, its lowest left cell at {@code at}, seen from the south. */
    private static void ring(ServerLevel level, BlockPos at, int d) {
        LabyrinthBrassRingBlock ring = McSlimeBlocks.labyrinthBrassRing(d);
        List<int[]> cells = LabyrinthBrassRingBlock.cells(d);
        for (int i = 0; i < cells.size(); i++) level.setBlock(BrassFrameGeometry.offset(at, Direction.SOUTH, cells.get(i)[0], cells.get(i)[1]),
                ring.defaultBlockState().setValue(LabyrinthBrassRingBlock.FACING, Direction.SOUTH).setValue(ring.cellProperty(), i), 2);
    }

    private static void hoop(ServerLevel level, int y, int width) {
        for (int x = 15; x <= 20; x++) for (int z = -1; z <= 4; z++) {
            BlockPos p = WALL.offset(x, y, z);
            if (x > 15 && x < 20 && z >= 0 && z < 4) continue;
            BlockState band = LabyrinthBrassBandBlock.hoopState(McSlimeBlocks.LABYRINTH_BRASS_BAND.get(), p, q -> q.getX() - WALL.getX() >= 16 && q.getX() - WALL.getX() <= 19 && q.getZ() - WALL.getZ() >= 0 && q.getZ() - WALL.getZ() <= 3);
            if (band != null) level.setBlock(p, band.setValue(LabyrinthBrassBandBlock.WIDTH, width), 2);
        }
    }

    private static void items(IntegratedServer s) {
        ServerPlayer p = ShotList.player(s);
        p.setGameMode(GameType.CREATIVE);
        int slot = 0;
        for (int d : new int[]{2, 3, 4, 5, 6, 7, 8, 9, 11, 13, 15, 17}) p.getInventory().setItem(slot++, new ItemStack(McSlimeBlocks.labyrinthBrassRing(d)));
        for (String name : List.of("labyrinth_brass_band", "labyrinth_sky_copper_band", "labyrinth_sky_copper_grate", "labyrinth_copper_chain", "labyrinth_copper_pendant_plate", "labyrinth_copper_pendant_keyhole",
                "labyrinth_copper_pendant_ring", "labyrinth_copper_pendant_flower", "labyrinth_copper_pendant_loop")) p.getInventory().setItem(slot++, new ItemStack(BuiltInRegistries.ITEM.getValue(McSlimeMod.id(name))));
    }

    /** Before one of the Strand court's frames (0 the swirl, 1 the temple, 2 the gem tower): {x, y, z, facing, diameter} of its lowest middle cell. */
    private static void map(IntegratedServer s, int which, double aside) {
        int[] r = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().strandRings().get(which);
        var dir = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Dir.values()[r[3]];
        double out = r[4] * 0.8 + 3, y = r[1] + r[4] / 2.0;
        McSlimeMod.LOGGER.info("[SHOTS] frame {} of the map: {}", which, java.util.Arrays.toString(r));
        go(s, new Vec3(r[0] + 0.5 + dir.dx * out - dir.dz * out * aside, y + 0.6, r[2] + 0.5 + dir.dz * out + dir.dx * out * aside), new Vec3(r[0] + 0.5, y, r[2] + 0.5));
    }

    private static void look(IntegratedServer s, String building, double x, double y, double z, double tx, double ty, double tz) { look(s, AT.get(building), x, y, z, tx, ty, tz); }

    private static void look(IntegratedServer s, BlockPos o, double x, double y, double z, double tx, double ty, double tz) {
        go(s, new Vec3(o.getX() + x, o.getY() + y, o.getZ() + z), new Vec3(o.getX() + tx, o.getY() + ty, o.getZ() + tz));
    }

    private static void go(IntegratedServer s, Vec3 eye, Vec3 at) {
        ServerPlayer p = ShotList.player(s);
        p.setGameMode(GameType.SPECTATOR);       // the new world starts in survival, where the eye would fall off the island
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        Vec3 d = at.subtract(eye);
        p.teleportTo(s.getLevel(LabyrinthDimension.LEVEL), eye.x, eye.y - 1.62, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }
}
