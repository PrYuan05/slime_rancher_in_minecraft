package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.DynamicZoneBlock;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind;
import com.pryuan.mcslime.block.GardenDomeBlock;
import com.pryuan.mcslime.block.GardenDomeBlockEntity;
import com.pryuan.mcslime.block.MarketLinkBlock;
import com.pryuan.mcslime.block.PlortIntakeBlock;
import com.pryuan.mcslime.block.PlortMarketBoardBlock;
import com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity;
import com.pryuan.mcslime.block.PlortPriceSignBlock;
import com.pryuan.mcslime.block.RefineryBlock;
import com.pryuan.mcslime.block.SiloBlock;
import com.pryuan.mcslime.block.SiloBlockEntity;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.item.RanchZoningToolItem;
import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.ranch.CorralDevices;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone;
import com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D;
import com.pryuan.mcslime.ranch.GardenDevices;
import com.pryuan.mcslime.ranch.GardenPlotSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=ranch_machines: every machine of the ranch on one lawn in the air. Three corrals (square, diamond, round) with feeder,
 * collector and music box of level 1, 2 and 3, a row of the machines that stand alone, the silos, the refinery put together and not, a garden.
 * Pictures ranch_machines_*.png.
 */
final class RanchMachinesStage {
    private RanchMachinesStage() {}

    /** The lawn's grass; the machines stand on it. */
    private static final int GRASS = 120, G = GRASS + 1;
    private static final int ALONE = 14, STORES = 32, GARDEN = 56;

    /** A machine, and which way its front looks. */
    private record Machine(BlockPos at, double fx, double fz) {
        Machine(BlockPos at, Direction front) { this(at, front.getStepX(), front.getStepZ()); }

        /** So far to the right as one stands before it, so high above its floor, so far out from its middle. */
        Vec3 place(double right, double up, double out) {
            return new Vec3(at.getX() + 0.5 + right * fz + out * fx, at.getY() + up, at.getZ() + 0.5 - right * fx + out * fz);
        }
    }

    private static final Map<String, Machine> FOUND = new ConcurrentHashMap<>();

    private static final ShotList SHOTS = new ShotList("ranch_machines_",
            Shot.late("01_corral", 220, s -> { build(s); view(s, -8.5, 4.6, 7.5, -13, 1.2, -2.5); }),
            Shot.late("02_feeder_askew", 60, s -> see(s, "feeder1", 1.6, 2.1, 2.9, 0, 1.4, 0)),
            near("03_feeder_front", "feeder1", 0, 1.7, 2.5, 0, 1.5, 0),
            near("04_feeder_behind", "feeder1", 1.5, 2.6, -3.0, 0, 1.3, 0),
            near("05_collector_on_the_corner", "collector1", 3.2, 2.5, 2.6, 0.5, 1.3, -0.5),
            near("06_collector_first_screen", "collector1", 0, 1.9, 1.9, 0, 1.75, 0),
            near("07_collector_second_screen", "collector1", 2.8, 1.9, -1.0, 0.9, 1.75, -1.0),
            near("08_collector_from_above", "collector1", 2.2, 5.0, 2.2, 0.4, 1.2, -0.4),
            near("08b_screens_from_above", "collector1", 0.9, 3.4, 1.3, 0, 2.2, 0),
            near("09_collector_from_the_corral", "collector1", -2.6, 2.4, -3.2, 0.3, 1.3, -0.5),
            near("10_collectors_side_by_side", "twin", 1.9, 2.2, 3.6, 0, 1.3, 0),
            near("11_collectors_side_by_side_front", "twin", 0, 1.7, 3.0, 0, 1.45, 0),
            near("12_music_box_askew", "music1", 1.7, 2.1, 3.0, 0, 1.5, 0),
            near("12b_music_box_clamp", "music1", 1.5, 2.1, -0.9, 0, 1.75, -0.1),
            near("13_music_box_level_3", "music3", 1.7, 2.1, 3.0, 0, 1.5, 0),
            near("14_feeder", "feeder2", 1.5, 2.1, 3.0, 0, 1.4, 0),
            near("15_music_box", "music2", 1.7, 2.1, 3.0, 0, 1.5, 0),
            near("16_intake", "intake", 1.5, 1.7, 2.2, 0, 0.75, 0),
            near("17_intake_front", "intake", 0, 1.1, 2.0, 0, 0.75, 0),
            near("18_market", "market", 1.5, 1.9, 4.0, 0, 1.4, 0),
            near("19_price_sign", "sign", 0.9, 1.3, 1.9, 0, 0.6, 0),
            near("20_links", "market_link", -2.6, 2.2, 5.0, -2.6, 1.0, 0),
            near("20b_refinery_link", "refinery_link", 1.5, 1.9, 2.4, 0, 0.8, 0),
            near("21_links_behind", "market_link", -2.6, 2.2, -5.0, -2.6, 1.0, 0),
            near("21b_market_link", "market_link", 1.7, 2.3, 2.9, 0, 1.1, 0),
            near("21c_market_link_front", "market_link", 0, 1.62, 2.6, 0, 1.3, 0),
            near("21d_market_link_dish", "market_link", 0.9, 1.9, 1.7, 0, 0.2, 0.3),
            near("21e_market_link_small", "market_link_old", 1.4, 1.62, 2.2, 0, 0.6, 0),
            near("22_one_block_high", "feeder0", 2.0, 1.8, 3.4, 2.0, 0.55, 0),
            near("23_silos", "silo1", 10.5, 5.0, 16.0, 10.5, 3.2, 0),
            near("24_silo_1", "silo1", 3.6, 3.4, 6.2, 0, 2.0, 0),
            near("24b_silo_1_front", "silo1", 0, 1.62, 4.3, 0, 1.9, 1.9),     // as a player sees it who chooses a slot
            near("24c_silo_1_screen", "silo1", 0.5, 2.1, 3.2, 0, 2.05, 1.9),
            near("24d_silo_1_button", "silo1", 0.6, 1.9, 3.5, 0, 0.9, 2.1),
            near("24e_silo_1_top", "silo1", 2.6, 6.2, 4.2, 0, 3.6, 0.3),
            near("24f_silo_1_foot", "silo1", 3.2, 1.2, 1.9, 0, 1.0, 0),
            near("25_silo_4", "silo4", 6.4, 4.4, 9.4, 0, 3.7, 0),
            near("25b_silo_4_second_side", "silo4", 4.6, 1.62, 0, 1.9, 2.0, 0),     // three digits
            near("25c_silo_4_pipes", "silo4", 3.9, 5.2, 4.4, 0.6, 5.0, 0),
            near("25d_silo_3", "silo3", 5.4, 4.4, 9.0, 0, 3.7, 0),
            near("25e_silo_2_behind", "silo2", -4.4, 3.6, -7.0, 0, 2.8, 0),
            near("26_silo_1_behind", "silo1", -3.6, 3.4, -6.0, 0, 2.0, 0),
            near("26b_silo_small", "silo_old", 1.9, 2.3, 3.0, 0, 1.15, 0),
            near("27_refinery", "refinery", 3.4, 1.5, 4.4, 0.2, 0.55, -1),
            near("28_refinery_front", "refinery", 0.5, 0.62, 5.2, 0.5, 0.6, -1),      // as a player sees it from the lawn
            near("28b_refinery_mouth", "refinery", 0.7, 0.62, 2.4, 0, 0.35, 0),
            near("29_refinery_behind", "refinery", -3.4, 2.2, -6.4, -0.2, 0.55, -1),
            near("30_refinery_in_blocks", "plain", 3.4, 1.5, 4.4, 0.2, 0.55, -1),
            near("30b_refinery_and_its_blocks", "refinery", 4, 2.2, 8.0, 4, 0.5, -1),
            film("30c_refinery_far", 3, 5, "refinery", 5.4, 1.2, 7.0, 0, 0.6, -1),
            Shot.late("31_garden", 60, s -> view(s, 8.5, 5.0, GARDEN + 9.5, 0, 0.8, GARDEN)),
            near("32_garden_dome", "dome", 1.6, 2.0, 2.5, 0, 0.9, 0),
            near("33_garden_dome_front", "dome", 0, 1.3, 2.3, 0, 0.9, 0),
            near("34_harvester_mouth", "harvester", 1.4, 2.0, -2.3, 0, 1.0, 0),
            near("35_harvester_screen", "harvester", 0.4, 1.5, 1.9, 0, 0.9, 0),
            near("36_far", "feeder1", 6, 5, 22, 0, 1.4, 0),
            film("eyes_corner", 5, 2, "collector1", 3.2, 2.2, 2.6, 0.5, 0.9, -0.5),
            film("eyes_side_by_side", 5, 2, "twin", 0, 1.6, 2.8, 0, 1.0, 0),
            film("eyes_intake", 5, 2, "intake", 0.8, 1.5, 1.8, 0, 0.85, 0),
            film("eyes_dome", 5, 2, "dome", 0.8, 1.9, 1.9, 0, 1.2, 0),
            film("eyes_harvester", 5, 2, "harvester", 0.8, 1.8, -1.8, 0, 1.0, 0),
            film("eyes_silo", 5, 2, "silo1", 1.4, 2.4, 4.6, 0, 1.4, 1.9),
            film("eyes_silo_top", 5, 2, "silo4", 3.0, 9.4, 4.4, 0, 8.0, 0.5),
            film("market_link_light", 8, 3, "market_link", 0.9, 1.6, 1.8, 0, 0.4, 0),
            new Shot("smoke", 25, 10, 5, CameraType.FIRST_PERSON, false, s -> see(s, "refinery", 3.4, 1.8, 5.4, 0, 1.3, -1), (s, i) -> { if (i == 0) feedRefinery(s); }),
            new Shot("slide_near", 25, 24, 1, CameraType.FIRST_PERSON, false, s -> {}, (s, i) -> see(s, "feeder1", -3 + i * 0.05, 3.0, 9, 0, 1.4, 0)),
            new Shot("slide_far", 25, 24, 1, CameraType.FIRST_PERSON, false, s -> {}, (s, i) -> view(s, 14 + i * 0.05, 9, 62 - i * 0.05, 10, 1, 24)),
            Shot.late("37_night_corral", 60, s -> { run(s, "time set 18000"); view(s, -8.5, 4.6, 7.5, -13, 1.2, -2.5); }),
            near("38_night_collector", "collector1", 3.2, 2.5, 2.6, 0.5, 1.3, -0.5),
            near("39_night_market", "market", 1.5, 1.9, 4.0, 0, 1.4, 0),
            near("40_night_silos", "silo1", 10.5, 5.0, 16.0, 10.5, 3.2, 0),
            near("40b_night_market_link", "market_link", 1.7, 2.3, 2.9, 0, 1.1, 0),
            near("41_night_refinery", "refinery", 3.4, 1.5, 4.4, 0.2, 0.55, -1),
            near("42_night_music_box", "music3", 1.7, 2.1, 3.0, 0, 1.5, 0),
            new Shot("43_in_the_hand", 60, 1, 0, CameraType.FIRST_PERSON, true, s -> {
                run(s, "time set 6000");
                player(s).setGameMode(GameType.CREATIVE);
                view(s, -4, 2.6, 22, 4, 0.8, ALONE);
                hand(s);
            }, (s, i) -> {}),
            new Shot("44_inventory", 60, 1, 0, CameraType.FIRST_PERSON, true, s -> player(s).setGameMode(GameType.SURVIVAL), (s, i) -> {}));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static Shot near(String name, String machine, double right, double up, double out, double toRight, double toUp, double toOut) {
        return new Shot(name, 40, 1, 0, CameraType.FIRST_PERSON, false, s -> see(s, machine, right, up, out, toRight, toUp, toOut), (s, i) -> {});
    }

    /** A few pictures in which all the machine's lamps sparkle at once, to see whether they do so in the right place. */
    private static Shot film(String name, int frames, int ticks, String machine, double right, double up, double out, double toRight, double toUp, double toOut) {
        return new Shot(name, 30, frames, ticks, CameraType.FIRST_PERSON, false, s -> see(s, machine, right, up, out, toRight, toUp, toOut), (s, i) -> {
            Machine m = FOUND.get(machine);
            Minecraft mc = Minecraft.getInstance();
            see(s, machine, right, up, out, toRight, toUp, toOut);       // once more for each: a mouse that touches the window turns the camera
            if (m != null && i == 0) mc.execute(() -> {
                BlockState state = mc.level.getBlockState(m.at);
                for (int k = 0; k < 12; k++) state.getBlock().animateTick(state, mc.level, m.at, mc.level.getRandom());
            });
        });
    }

    private static void see(IntegratedServer s, String machine, double right, double up, double out, double toRight, double toUp, double toOut) {
        Machine m = FOUND.get(machine);
        if (m == null) { McSlimeMod.LOGGER.warn("[SHOTS] no {} was built", machine); return; }
        player(s).setGameMode(GameType.SPECTATOR);
        look(s, m.place(right, up, out), m.place(toRight, toUp, toOut));
    }

    private static void view(IntegratedServer s, double x, double y, double z, double toX, double toY, double toZ) {
        if (player(s).gameMode() != GameType.CREATIVE) player(s).setGameMode(GameType.SPECTATOR);
        look(s, new Vec3(x, G + y, z), new Vec3(toX, G + toY, toZ));
    }

    private static void build(IntegratedServer s) {
        ServerLevel level = s.overworld();
        run(s, "gamerule spawn_mobs false");
        run(s, "time set 6000");
        SlimeWeatherManager.applyWeather(level, SlimeWeatherType.CLEAR, 72000);
        for (int x = -2; x <= 3; x++) for (int z = -1; z <= 4; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
        for (int x = -28; x <= 44; x++) for (int z = -14; z <= 70; z++) {
            level.setBlock(new BlockPos(x, GRASS - 1, z), Blocks.DIRT.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x, GRASS, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        corrals(level);
        alone(level);
        stores(level);
        garden(s, level);
        // as large as a player, to see how large the machines are
        figure(s, "intake", -1.5, -0.2);
        figure(s, "market_link", -1.6, 0);
        figure(s, "silo1", 2.6, 0.3);
        figure(s, "silo4", -2.3, 2.3);
        figure(s, "dome", -1.4, 0.9);
        figure(s, "harvester", -1.6, -0.9);
        figure(s, "refinery", 2.2, -1, 0.2);                   // its terminal stands on the lowest row
        player(s).setGameMode(GameType.SPECTATOR);
        McSlimeMod.LOGGER.info("[SHOTS] built: {}", FOUND);
    }

    private static void corrals(ServerLevel level) {
        List<CorralZone> zones = List.of(
                CorralZone.polygon(List.of(new Vertex2D(-16, -6), new Vertex2D(-10, -6), new Vertex2D(-10, 0), new Vertex2D(-16, 0)), G, 1, false, false, false),
                CorralZone.polygon(List.of(new Vertex2D(4, -8), new Vertex2D(9, -3), new Vertex2D(4, 2), new Vertex2D(-1, -3)), G, 1, false, false, false),
                CorralZone.circle(24.5, -3.5, 4.0, G, 1, false, false, false));
        for (int i = 0; i < zones.size(); i++) {
            CorralZone zone = zones.get(i);
            CorralZoneSavedData.get(level).addZone(zone);
            for (DeviceKind kind : List.of(DeviceKind.PLORT_COLLECTOR, DeviceKind.AUTO_FEEDER, DeviceKind.MUSIC_BOX)) {
                CorralDevices.place(level, zone, kind);
                BlockPos base = CorralDevices.find(level, zone, kind);
                if (base == null) { McSlimeMod.LOGGER.warn("[SHOTS] corral {}: no place for {}", i + 1, kind); continue; }
                for (int k = 0; k < i; k++) CorralDevices.upgrade(level, zone, base);
                if (level.getBlockEntity(base) instanceof DynamicZoneBlockEntity be) {
                    if (kind == DeviceKind.PLORT_COLLECTOR && i != 1) {
                        be.setItem(0, new ItemStack(McSlimeItems.PINK_PLORT.get(), 7));
                        be.setItem(1, new ItemStack(McSlimeItems.HONEY_PLORT.get(), 24));
                        be.syncToClients();
                    }
                    if (kind == DeviceKind.AUTO_FEEDER) be.insertFood(new ItemStack(McSlimeItems.SLIME_CARROT.get(), 40));
                }
                BlockState state = level.getBlockState(base);
                double[] out = DynamicZoneBlock.outward(state);
                String name = kind == DeviceKind.PLORT_COLLECTOR ? "collector" : kind == DeviceKind.AUTO_FEEDER ? "feeder" : "music";
                Machine m = new Machine(base, out[0], out[1]);
                FOUND.put(name + (i + 1), m);
                if (state.getValue(DynamicZoneBlock.TWIN)) FOUND.put("twin", m);
                McSlimeMod.LOGGER.info("[SHOTS] corral {} {} at {}: {}", i + 1, name, base, state);
            }
        }
        McSlimeNetwork.syncCorralZones(level);
    }

    /** In a row to the south: the intake, the market, the price sign, the two links (their fronts to the north), the towers of one block. */
    private static void alone(ServerLevel level) {
        Direction south = Direction.SOUTH;
        put(level, "intake", new BlockPos(-16, G, ALONE), McSlimeBlocks.PLORT_INTAKE.get().defaultBlockState().setValue(PlortIntakeBlock.FACING, south), south);
        String[] plorts = {"pink", "honey", "crystal"};
        for (int i = 0; i < 3; i++) {
            for (int y = 0; y < 3; y++) level.setBlock(new BlockPos(-11 + i, G + y, ALONE - 1), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            BlockPos board = new BlockPos(-11 + i, G + 2, ALONE);
            level.setBlock(board, McSlimeBlocks.PLORT_MARKET_BOARD.get().defaultBlockState().setValue(PlortMarketBoardBlock.FACING, south), 3);
            if (level.getBlockEntity(board) instanceof PlortMarketDisplayBlockEntity be) be.setDisplaySnapshot(plorts[i], 2 + i * 4, 1);
        }
        put(level, "market", new BlockPos(-10, G, ALONE), McSlimeBlocks.PLORT_INTAKE.get().defaultBlockState().setValue(PlortIntakeBlock.FACING, south), south);
        put(level, "sign", new BlockPos(-5, G, ALONE), McSlimeBlocks.PLORT_PRICE_SIGN.get().defaultBlockState().setValue(PlortPriceSignBlock.FACING, south), south);
        if (level.getBlockEntity(new BlockPos(-5, G, ALONE)) instanceof PlortMarketDisplayBlockEntity be) be.setDisplaySnapshot("pink", 3, -1);
        put(level, "market_link", new BlockPos(0, G, ALONE), McSlimeBlocks.MARKET_LINK.get().defaultBlockState(), Direction.NORTH);
        MarketLinkBlock.tend(level, new BlockPos(0, G, ALONE));
        put(level, "market_link_old", new BlockPos(6, G, ALONE), McSlimeBlocks.MARKET_LINK.get().defaultBlockState(), Direction.NORTH);
        level.setBlock(new BlockPos(6, G + 2, ALONE), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);   // no room under it for a tall one
        put(level, "refinery_link", new BlockPos(3, G, ALONE), McSlimeBlocks.REFINERY_LINK.get().defaultBlockState(), Direction.NORTH);
        put(level, "feeder0", new BlockPos(9, G, ALONE), McSlimeBlocks.AUTO_FEEDER.get().defaultBlockState().setValue(DynamicZoneBlock.FACING, south), south);
        put(level, "collector0", new BlockPos(11, G, ALONE), McSlimeBlocks.PLORT_COLLECTOR.get().defaultBlockState().setValue(DynamicZoneBlock.FACING, south), south);
        put(level, "music0", new BlockPos(13, G, ALONE), McSlimeBlocks.SLIME_MUSIC_BOX.get().defaultBlockState().setValue(DynamicZoneBlock.FACING, south), south);
    }

    private static void stores(ServerLevel level) {
        List<ItemLike> goods = List.of(McSlimeItems.PINK_PLORT.get(), McSlimeItems.POGOFRUIT.get(), McSlimeItems.FIRE_PLORT.get(), McSlimeItems.HONEY_PLORT.get(), McSlimeItems.CRYSTAL_PLORT.get());
        for (int n = 1; n <= 4; n++) {
            BlockPos at = new BlockPos(-23 + (n - 1) * 7, G, STORES);
            SiloBlock.placeBig(level, at, Direction.SOUTH, n);
            if (level.getBlockEntity(at) instanceof SiloBlockEntity be) {
                for (int slot = 0; slot < be.slotCount(); slot += 2) be.insertInto(slot, new ItemStack(goods.get((slot / 2 + n) % goods.size()), 7 + 13 * slot));
                for (int port = 0; port < n; port++) be.select(port * SiloBlockEntity.SLOTS_PER_PORT + port % 2);   // every green frame holds something
            }
            FOUND.put("silo" + n, new Machine(at, Direction.SOUTH));
        }
        BlockPos old = new BlockPos(-23, G, STORES + 9);   // one from an older world, with no room to grow
        SiloBlock.placeWhole(level, old, Direction.SOUTH, 2);
        for (int y = 0; y < 2; y++) level.setBlock(old.offset(-2, y, 0), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
        if (level.getBlockEntity(old) instanceof SiloBlockEntity be) be.insertInto(1, new ItemStack(goods.getFirst(), 20));
        FOUND.put("silo_old", new Machine(old, Direction.SOUTH));
        RefineryBlock.formStructure(level, refinery(level, new BlockPos(9, G + 1, STORES - 1), "refinery"), Direction.SOUTH);
        refinery(level, new BlockPos(17, G + 1, STORES - 1), "plain");
    }

    /** The refinery's blocks round this middle, its terminal to the south; that is what is given back. */
    private static BlockPos refinery(ServerLevel level, BlockPos middle, String name) {
        BlockState casing = McSlimeBlocks.REFINERY_CASING.get().defaultBlockState();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            level.setBlock(middle.offset(x, -1, z), McSlimeBlocks.REFINERY_BASE.get().defaultBlockState(), 3);
            if (x != 0 || z != 0) level.setBlock(middle.offset(x, 0, z), casing, 3);
            if (Math.abs(x) + Math.abs(z) <= 1) level.setBlock(middle.offset(x, 1, z), casing, 3);
        }
        BlockPos terminal = middle.south();
        level.setBlock(terminal, McSlimeBlocks.REFINERY.get().defaultBlockState().setValue(RefineryBlock.FACING, Direction.SOUTH), 3);
        FOUND.put(name, new Machine(terminal, Direction.SOUTH));
        return terminal;
    }

    private static void garden(IntegratedServer s, ServerLevel level) {
        ServerPlayer p = player(s);
        BlockPos middle = new BlockPos(0, GRASS, GARDEN);
        p.setGameMode(GameType.CREATIVE);
        p.teleportTo(middle.getX() - 9.0, G, middle.getZ() - 9.0);
        RanchZoningToolItem.buildGarden(level, p, middle);
        GardenPlotSavedData.GardenRecord plot = GardenPlotSavedData.get(level).findContaining(middle.above());
        if (plot == null) { McSlimeMod.LOGGER.warn("[SHOTS] the garden was not built"); return; }
        BlockPos dome = plot.domePos();
        FOUND.put("dome", new Machine(dome, level.getBlockState(dome).getValue(GardenDomeBlock.FACING)));
        if (level.getBlockEntity(dome) instanceof GardenDomeBlockEntity be) be.updateDisplay(new ItemStack(McSlimeItems.SLIME_CARROT.get()), 16, 49);
        GardenDevices.place(level, plot, DeviceKind.HARVESTER);
        BlockPos harvester = GardenDevices.find(level, middle, DeviceKind.HARVESTER);
        if (harvester == null) { McSlimeMod.LOGGER.warn("[SHOTS] no place for the harvester"); return; }
        GardenDevices.upgrade(level, harvester, DeviceKind.HARVESTER);
        FOUND.put("harvester", new Machine(harvester, level.getBlockState(harvester).getValue(DynamicZoneBlock.FACING)));
        // it holds one kind at a time, so only carrots lie about
        for (int i = 0; i < 8; i++) level.addFreshEntity(new ItemEntity(level, 0.5 + i % 4 - 2, G + 0.4, GARDEN + 0.5 + i / 4, new ItemStack(McSlimeItems.SLIME_CARROT.get(), 3 + i)));
    }

    /** A mannequin beside a machine, so far to its right and out from its middle, looking the way the machine does. */
    private static void figure(IntegratedServer s, String machine, double right, double out) { figure(s, machine, right, 0, out); }

    private static void figure(IntegratedServer s, String machine, double right, double up, double out) {
        Machine m = FOUND.get(machine);
        if (m == null) return;
        Vec3 at = m.place(right, up, out);
        run(s, String.format(java.util.Locale.ROOT, "summon minecraft:mannequin %.2f %.2f %.2f {immovable:1b,NoGravity:1b,hide_description:1b,Rotation:[%.1ff,0f]}",
                at.x, at.y, at.z, Math.toDegrees(Math.atan2(-m.fx, m.fz))));
    }

    private static void put(ServerLevel level, String name, BlockPos at, BlockState state, Direction front) {
        level.setBlock(at, state, 3);
        FOUND.put(name, new Machine(at, front));
    }

    /** A Pink Plort goes into the refinery: smoke. */
    private static void feedRefinery(IntegratedServer s) {
        Machine m = FOUND.get("refinery");
        ServerLevel level = s.overworld();
        level.getBlockState(m.at).useItemOn(new ItemStack(McSlimeItems.PINK_PLORT.get()), level, player(s), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(m.at), Direction.SOUTH, m.at, false));
    }

    private static void hand(IntegratedServer s) {
        List<ItemLike> all = List.of(McSlimeItems.AUTO_FEEDER_ITEM.get(), McSlimeItems.PLORT_COLLECTOR_ITEM.get(), McSlimeItems.SLIME_MUSIC_BOX_ITEM.get(), McSlimeItems.PLORT_INTAKE_ITEM.get(),
                McSlimeItems.GARDEN_DOME_ITEM.get(), McSlimeItems.HARVESTER_ITEM.get(), McSlimeItems.PLORT_PRICE_SIGN_ITEM.get(), McSlimeItems.SILO_ITEM.get(), McSlimeItems.INCINERATOR_ITEM.get(),
                McSlimeItems.MARKET_LINK_ITEM.get(), McSlimeItems.REFINERY_LINK_ITEM.get(), McSlimeItems.REFINERY_ITEM.get(), McSlimeItems.REFINERY_CASING_ITEM.get(), McSlimeItems.REFINERY_BASE_ITEM.get());
        for (int i = 0; i < all.size(); i++) player(s).getInventory().setItem(i, new ItemStack(all.get(i)));
    }
}
