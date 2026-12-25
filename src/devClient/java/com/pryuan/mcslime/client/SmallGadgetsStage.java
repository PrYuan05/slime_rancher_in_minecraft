package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.GordoSnareBlock;
import com.pryuan.mcslime.block.HydroTurretBlock;
import com.pryuan.mcslime.block.MapDataNodeBlock;
import com.pryuan.mcslime.block.SlimeBaitBlock.BaitFood;
import com.pryuan.mcslime.block.SlimeBaitBlock;
import com.pryuan.mcslime.block.TeleporterBlock;
import com.pryuan.mcslime.block.TreasurePodBlock;
import com.pryuan.mcslime.block.TreasurePodBlockEntity;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=small_gadgets: the Gordo snares with and without bait, the water turret four ways, the slime baits, a teleporter of every
 * colour (first alone, then with its partner) and the home portal on one lawn in the air; then in the hand, dropped, in frames and in the inventory.
 * Pictures small_gadgets_*.png.
 * MCSLIME_CAPTURE_STAGE=field_devices: the same with what one comes upon in the field: treasure pods four ways and one that opens, a map data node
 * before and after it is read, the guide beacon. Pictures field_devices_*.png.
 */
final class SmallGadgetsStage {
    private SmallGadgetsStage() {}

    /** The lawn's grass; the gadgets stand on it. */
    private static final int GRASS = 120, G = GRASS + 1;
    private static final int BAITED = -6, SNARES = -1, BAITS = 6, TURRETS = 12, WALL = 18, PARTNERS = -6, PADS = 0, HOME = 9;

    /** Where each gadget stands; all but the turned ones have their front to the south. */
    private static final Map<String, BlockPos> FOUND = new ConcurrentHashMap<>();

    private static final ShotList SHOTS = new ShotList("small_gadgets_",
            Shot.late("01_snares", 220, s -> { build(s); view(s, -10, 4.6, 5.5, -10, 0.2, -3.0); }),
            near("02_novice", "novice", 1.6, 1.9, 2.2, 0, 0.3, 0),
            near("03_novice_from_above", "novice", 0, 3.4, 0.5, 0, 0.2, 0),
            near("04_novice_low", "novice", 0.7, 0.6, 2.3, 0, 0.3, 0),
            near("05_advanced", "advanced", 1.6, 1.9, 2.2, 0, 0.3, 0),
            near("06_advanced_behind", "advanced", -1.4, 1.5, -2.3, 0, 0.3, 0),
            near("07_master", "master", 1.6, 1.9, 2.2, 0, 0.3, 0),
            near("08_master_from_above", "master", 0, 3.4, 0.5, 0, 0.2, 0),
            near("09_novice_with_bait", "novice_bait", 1.5, 1.8, 2.1, 0, 0.4, 0),
            near("10_master_with_bait", "master_bait", 1.5, 1.8, 2.1, 0, 0.4, 0),
            Shot.late("11_turrets", 60, s -> view(s, -9.5, 2.8, TURRETS + 5.2, -9.5, 0.5, TURRETS)),
            near("12_turret", "turret", 1.2, 1.5, 1.9, 0, 0.7, 0),
            near("13_turret_front", "turret", 0, 1.1, 1.9, 0, 0.7, 0),
            near("14_turret_nozzle", "turret", 2.0, 1.4, 0.5, 0, 0.7, 0),
            near("15_turret_behind", "turret", -1.2, 1.6, -1.9, 0, 0.7, 0),
            near("16_turret_from_above", "turret", 0.5, 2.6, 0.9, 0, 0.6, 0),
            Shot.late("17_baits", 60, s -> view(s, -9.5, 2.6, BAITS + 4.6, -9.5, 0.8, BAITS)),
            near("18_bait_fruit", "bait_fruit", 1.1, 1.6, 1.7, 0, 0.9, 0),
            near("19_bait_veggie", "bait_veggie", 1.1, 1.6, 1.7, 0, 0.9, 0),
            near("20_bait_meat", "bait_meat", 1.1, 1.6, 1.7, 0, 0.9, 0),
            near("21_bait_meat_side", "bait_meat", 1.9, 1.3, 0.1, 0, 0.9, 0),
            near("22_bait_meat_behind", "bait_meat", -1.0, 1.7, -1.7, 0, 0.9, 0),
            near("23_bait_without_food", "bait_none", 1.1, 1.5, 1.6, 0, 0.5, 0),
            Shot.late("24_teleporters", 60, s -> view(s, 11, 7.0, 9.5, 11, 0, 0.5)),
            near("25_teleporter_pink", "pad0", 1.4, 2.0, 2.0, 0, 0.4, 0),
            near("26_teleporter_from_above", "pad0", 0, 3.2, 0.5, 0, 0.3, 0),
            near("27_teleporter_low", "pad1", 0.8, 0.8, 2.3, 0, 0.4, 0),
            near("28_teleporter_amber", "pad2", 1.4, 2.0, 2.0, 0, 0.4, 0),
            near("29_teleporter_grey", "pad3", 1.4, 2.0, 2.0, 0, 0.4, 0),
            near("30_teleporter_green", "pad7", -1.4, 2.0, -2.0, 0, 0.4, 0),
            film("ring", 10, 2, "pad0", 1.2, 1.5, 1.6, 0, 0.5, 0, (s, i) -> {}),
            Shot.late("31_teleporters_linked", 80, s -> { partners(s); view(s, 11, 7.0, 9.5, 11, 0.6, 0.5); }),
            near("32_teleporter_linked", "pad1", 1.7, 1.9, 2.6, 0, 0.9, 0),
            near("33_home_portal", "home", 1.7, 1.9, 2.6, 0, 0.9, 0),
            near("34_home_portal_from_above", "home", 0.4, 3.6, 1.2, 0, 0.4, 0),
            film("sphere", 10, 2, "home", 1.4, 1.5, 2.2, 0, 0.8, 0, (s, i) -> {}),
            film("slide_near", 24, 1, "novice", 0, 2.4, 4.5, 4, 0.2, 0, (s, i) -> see(s, "novice", i * 0.05, 2.4, 4.5, 4, 0.2, 0)),
            film("slide_far", 24, 1, "home", 0, 9, 22, 0, 0.5, 0, (s, i) -> view(s, 2 + i * 0.05, 9, 34 - i * 0.05, 1, 0, 4)),
            film("turret_fires", 16, 2, "turret", -4.0, 2.2, 3.4, 1.2, 0.8, 1.6, (s, i) -> { if (i == 0) tarr(s); }),
            Shot.late("35_dropped", 60, s -> {
                run(s, "kill @e[type=mcslime:tarr_slime]");
                view(s, 5, 1.7, WALL + 4.4, 5, 0.2, WALL + 1.5);
            }),
            near("36_in_frames", "frames", 3, 1.7, 3.4, 3, 1.4, 0),
            Shot.late("37_night_snares", 60, s -> { run(s, "time set 18000"); view(s, -10, 4.6, 5.5, -10, 0.2, -3.0); }),
            near("38_night_turret", "turret", 1.2, 1.5, 1.9, 0, 0.7, 0),
            near("39_night_baits", "bait_fruit", 1.5, 2.4, 3.6, 1.5, 0.8, 0),
            Shot.late("40_night_teleporters", 60, s -> view(s, 11, 7.0, 9.5, 11, 0.6, 0.5)),
            near("41_night_home_portal", "home", 1.7, 1.9, 2.6, 0, 0.9, 0),
            new Shot("42_in_the_hand", 60, 1, 0, CameraType.FIRST_PERSON, true, SmallGadgetsStage::carry, (s, i) -> {}),
            held("43_in_the_hand_advanced", 1, CameraType.FIRST_PERSON),
            held("44_in_the_hand_master", 2, CameraType.FIRST_PERSON),
            held("45_in_the_hand_turret", 3, CameraType.FIRST_PERSON),
            held("46_in_the_hand_bait", 4, CameraType.FIRST_PERSON),
            held("47_in_the_hand_teleporter", 5, CameraType.FIRST_PERSON),
            held("48_in_the_hand_home_portal", 6, CameraType.FIRST_PERSON),
            held("49_from_outside_snare", 0, CameraType.THIRD_PERSON_FRONT),
            held("50_from_outside_turret", 3, CameraType.THIRD_PERSON_FRONT),
            held("51_from_outside_teleporter", 5, CameraType.THIRD_PERSON_FRONT),
            new Shot("52_inventory", 60, 1, 0, CameraType.FIRST_PERSON, true, s -> player(s).setGameMode(GameType.SURVIVAL), (s, i) -> {}));

    private static final ShotList DEVICES = new ShotList("field_devices_",
            Shot.late("01_pods", 220, s -> { build(s); view(s, -9.5, 2.8, PADS + 5.4, -9.5, 0.5, PADS); }),
            near("02_pod", "pod", 1.3, 1.5, 1.9, 0, 0.5, 0),
            near("03_pod_front", "pod", 0, 0.9, 2.0, 0, 0.5, 0),
            near("04_pod_side", "pod", 2.0, 1.2, 0.2, 0, 0.5, 0),
            near("05_pod_behind", "pod", -1.2, 1.5, -1.8, 0, 0.5, 0),
            near("06_pod_from_above", "pod", 0.3, 2.6, 0.9, 0, 0.5, 0),
            near("07_pod_close", "pod", 0.5, 0.9, 1.2, 0, 0.6, 0),
            near("08_node", "node", 1.2, 1.5, 1.9, 0, 0.5, 0),
            near("09_node_low", "node", 0.6, 0.5, 1.7, 0, 0.2, 0),
            near("10_node_read", "node_read", 0.9, 1.2, 1.4, 0, 0.2, 0),
            near("11_node_read_from_above", "node_read", 0.2, 1.9, 0.5, 0, 0.2, 0),
            near("12_node_read_behind", "node_read", -0.9, 1.1, -1.4, 0, 0.2, 0),
            near("13_beacon", "beacon", 1.4, 1.6, 2.0, 0, 0.5, 0),
            near("14_beacon_from_above", "beacon", 0.6, 1.9, 1.0, 0, 0.5, 0),
            near("15_beacon_and_its_crystal", "beacon", 2.6, 2.2, 5.6, 0, 1.7, 0),
            film("pod_opens", 34, 2, "pod_opening", 1.1, 1.3, 2.2, 0, 0.5, 0, (s, i) -> { if (i == 0) open(s); }),
            film("slide_near", 24, 1, "pod", 0, 2.4, 4.5, 4, 0.2, 0, (s, i) -> see(s, "pod", i * 0.05, 2.4, 4.5, 4, 0.2, 0)),
            film("slide_far", 24, 1, "beacon", 0, 9, 22, 0, 0.5, 0, (s, i) -> view(s, -6 + i * 0.05, 9, 26 - i * 0.05, -6, 0, 2)),
            Shot.late("16_dropped", 60, s -> view(s, 3.5, 1.5, WALL + 3.8, 3.5, 0.2, WALL + 1.5)),
            near("17_in_frames", "frames", 1.5, 1.6, 2.6, 1.5, 1.4, 0),
            Shot.late("18_night_pod", 60, s -> { run(s, "time set 18000"); see(s, "pod", 1.3, 1.5, 1.9, 0, 0.5, 0); }),
            near("19_night_node", "node", 1.2, 1.5, 1.9, 0, 0.5, 0),
            near("20_night_beacon", "beacon", 1.4, 1.6, 2.0, 0, 0.5, 0),
            new Shot("21_in_the_hand", 60, 1, 0, CameraType.FIRST_PERSON, true, SmallGadgetsStage::carry, (s, i) -> {}),
            held("22_in_the_hand_node", 1, CameraType.FIRST_PERSON),
            held("23_in_the_hand_beacon", 2, CameraType.FIRST_PERSON),
            held("24_from_outside_pod", 0, CameraType.THIRD_PERSON_FRONT),
            held("25_from_outside_beacon", 2, CameraType.THIRD_PERSON_FRONT),
            new Shot("26_inventory", 60, 1, 0, CameraType.FIRST_PERSON, true, s -> player(s).setGameMode(GameType.SURVIVAL), (s, i) -> {}));

    /** Which of the two is run. */
    private static boolean field;

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    static void devices(Minecraft mc, IntegratedServer server, int now) {
        field = true;
        DEVICES.tick(mc, server, now);
    }

    private static Shot near(String name, String gadget, double right, double up, double out, double toRight, double toUp, double toOut) {
        return new Shot(name, 40, 1, 0, CameraType.FIRST_PERSON, false, s -> see(s, gadget, right, up, out, toRight, toUp, toOut), (s, i) -> {});
    }

    private static Shot film(String name, int frames, int ticks, String gadget, double right, double up, double out, double toRight, double toUp, double toOut, ShotList.Film at) {
        return new Shot(name, 40, frames, ticks, CameraType.FIRST_PERSON, false, s -> see(s, gadget, right, up, out, toRight, toUp, toOut), at);
    }

    private static Shot held(String name, int slot, CameraType camera) {
        return new Shot(name, 40, 1, 0, camera, camera == CameraType.FIRST_PERSON, s -> hold(s, slot), (s, i) -> {});
    }

    /** From a place so far to the right as one stands before the gadget, so high above its floor, so far out from its middle; and what one looks at. */
    private static void see(IntegratedServer s, String gadget, double right, double up, double out, double toRight, double toUp, double toOut) {
        BlockPos at = FOUND.get(gadget);
        if (at == null) { McSlimeMod.LOGGER.warn("[SHOTS] no {} was built", gadget); return; }
        Vec3 middle = Vec3.atBottomCenterOf(at);
        player(s).setGameMode(GameType.SPECTATOR);
        look(s, middle.add(right, up, out), middle.add(toRight, toUp, toOut));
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
        for (int x = -2; x <= 2; x++) for (int z = -1; z <= 2; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
        for (int x = -24; x <= 34; x++) for (int z = -14; z <= 36; z++) {
            level.setBlock(new BlockPos(x, GRASS - 1, z), Blocks.DIRT.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x, GRASS, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        if (field) devices(level); else gadgets(level);
        FOUND.put("frames", new BlockPos(2, G, WALL + 1));
        for (int i = 0; i < items().size(); i++) {
            BlockPos frame = new BlockPos(2 + i, G + 1, WALL + 1);
            for (int y = 0; y < 3; y++) level.setBlock(new BlockPos(2 + i, G + y, WALL), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            ItemFrame it = new ItemFrame(level, frame, Direction.SOUTH);
            it.setItem(new ItemStack(items().get(i)));
            level.addFreshEntity(it);
            ItemEntity dropped = new ItemEntity(level, 2.5 + i, G + 0.2, WALL + 2.5, new ItemStack(items().get(i)));
            dropped.setDeltaMovement(Vec3.ZERO);
            dropped.setPickUpDelay(32767);
            level.addFreshEntity(dropped);
        }
        player(s).setGameMode(GameType.SPECTATOR);
        McSlimeMod.LOGGER.info("[SHOTS] built: {}", FOUND);
    }

    private static void devices(ServerLevel level) {
        BlockState pod = McSlimeBlocks.TREASURE_POD.get().defaultBlockState(), node = McSlimeBlocks.MAP_DATA_NODE.get().defaultBlockState();
        Direction[] ways = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
        for (int i = 0; i < 4; i++) put(level, ways[i] == Direction.SOUTH ? "pod" : "pod_" + ways[i].getSerializedName(), -14 + 3 * i, PADS, pod.setValue(TreasurePodBlock.FACING, ways[i]));
        put(level, "pod_opening", -2, BAITS, pod);
        put(level, "node", -14, BAITS, node);
        put(level, "node_read", -10, BAITS, node.setValue(MapDataNodeBlock.UNLOCKED, true));
        put(level, "beacon", 6, PADS, McSlimeBlocks.GUIDE_BEACON.get().defaultBlockState());
    }

    private static void gadgets(ServerLevel level) {
        List<GordoSnareBlock> snares = List.of(McSlimeBlocks.NOVICE_GORDO_SNARE.get(), McSlimeBlocks.ADVANCED_GORDO_SNARE.get(), McSlimeBlocks.MASTER_GORDO_SNARE.get());
        String[] tiers = {"novice", "advanced", "master"};
        for (int i = 0; i < 3; i++) {
            put(level, tiers[i], -14 + 4 * i, SNARES, snares.get(i).defaultBlockState());
            put(level, tiers[i] + "_bait", -14 + 4 * i, BAITED, snares.get(i).defaultBlockState().setValue(GordoSnareBlock.BAITED, true));
        }
        BlockState bait = McSlimeBlocks.SLIME_BAIT.get().defaultBlockState().setValue(SlimeBaitBlock.FACING, Direction.SOUTH);
        for (BaitFood food : BaitFood.values()) put(level, "bait_" + food.getSerializedName(), -14 + 3 * food.ordinal(), BAITS, bait.setValue(SlimeBaitBlock.FOOD, food));
        Direction[] ways = {Direction.WEST, Direction.SOUTH, Direction.EAST, Direction.NORTH};
        for (int i = 0; i < 4; i++) {
            BlockState turret = McSlimeBlocks.HYDRO_TURRET.get().defaultBlockState().setValue(HydroTurretBlock.FACING, ways[i]);
            put(level, ways[i] == Direction.SOUTH ? "turret" : "turret_" + ways[i].getSerializedName(), -14 + 3 * i, TURRETS, turret);
        }
        for (int channel = 0; channel < 8; channel++) put(level, "pad" + channel, 1 + 3 * channel, PADS, pad(channel));
        put(level, "home", 4, HOME, McSlimeBlocks.HOME_PORTAL.get().defaultBlockState());
    }

    /** What a click does to a pod. */
    private static void open(IntegratedServer s) {
        ServerLevel level = s.overworld();
        BlockPos at = FOUND.get("pod_opening");
        if (at == null) return;
        level.setBlock(at, level.getBlockState(at).setValue(TreasurePodBlock.OPENING, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof TreasurePodBlockEntity pod) pod.openTicks = 0;
    }

    /** Every item into the bar at the bottom, the first into both hands. */
    private static void carry(IntegratedServer s) {
        run(s, "time set 6000");
        player(s).setGameMode(GameType.CREATIVE);
        view(s, 4, 2.6, 30, 4, 1.2, WALL);
        for (int i = 0; i < items().size(); i++) player(s).getInventory().setItem(i, new ItemStack(items().get(i)));
        hold(s, 0);
    }

    private static BlockState pad(int channel) { return McSlimeBlocks.TELEPORTER.get().defaultBlockState().setValue(TeleporterBlock.CHANNEL, channel); }

    /** A second teleporter for every channel: within a second both have their sphere. */
    private static void partners(IntegratedServer s) {
        for (int channel = 0; channel < 8; channel++) put(s.overworld(), "partner" + channel, 1 + 3 * channel, PARTNERS, pad(channel));
    }

    /** A Tarr that stands still before the turret. */
    private static void tarr(IntegratedServer s) {
        ServerLevel level = s.overworld();
        TarrSlimeEntity tarr = McSlimeEntities.TARR_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        BlockPos at = FOUND.get("turret");
        if (tarr == null || at == null) return;
        tarr.setNoAi(true);
        tarr.setPos(at.getX() + 3.0, G, at.getZ() + 4.0);
        level.addFreshEntity(tarr);
    }

    private static void put(ServerLevel level, String name, int x, int z, BlockState state) {
        BlockPos at = new BlockPos(x, G, z);
        level.setBlock(at, state, Block.UPDATE_ALL);
        FOUND.put(name, at);
    }

    /** The same thing in both hands. */
    private static void hold(IntegratedServer s, int slot) {
        player(s).setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(items().get(slot)));
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.player.getInventory().setSelectedSlot(slot));
    }

    private static List<ItemLike> items() {
        return field ? List.of(McSlimeItems.TREASURE_POD_ITEM.get(), McSlimeItems.MAP_DATA_NODE_ITEM.get(), McSlimeItems.GUIDE_BEACON_ITEM.get()) : List.of(McSlimeItems.NOVICE_GORDO_SNARE_ITEM.get(), McSlimeItems.ADVANCED_GORDO_SNARE_ITEM.get(), McSlimeItems.MASTER_GORDO_SNARE_ITEM.get(),
                McSlimeItems.HYDRO_TURRET_ITEM.get(), McSlimeItems.SLIME_BAIT_ITEM.get(), McSlimeItems.TELEPORTER_ITEM.get(), McSlimeItems.HOME_PORTAL_ITEM.get());
    }
}
