package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthArchCornerBlock;
import com.pryuan.mcslime.block.LabyrinthArchPostBlock;
import com.pryuan.mcslime.block.LabyrinthBoulderBlock;
import com.pryuan.mcslime.block.LabyrinthIvyBlock;
import com.pryuan.mcslime.block.LabyrinthLampBlock;
import com.pryuan.mcslime.block.LabyrinthPendantBlock;
import com.pryuan.mcslime.block.LabyrinthRoundCornerBlock;
import com.pryuan.mcslime.block.LabyrinthSkyEdgeBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

import java.util.List;
import java.util.function.Supplier;

/**
 * The sky buildings' lamps and the stones that go from square to round (textures/models 2026-12-23, MCSLIME_CAPTURE_STAGE=sky_lamps):
 * ten small sets in the air, the lamps by day and by night; the last four show the ivy, plants, boulders, copper pendants and worn
 * edges. An armor stand is there for the size. Then all their items in a chest.
 */
final class SkyLampStage {
    private SkyLampStage() {}

    private static final int START = 300, STEP = 140, HIGH = 9;

    /** One picture: which set, the eye and what it looks at, in blocks from the middle of the set's floor. */
    private record Shot(String name, int set, double ex, double ey, double ez, double x, double y, double z, boolean night) {}

    private static final List<Shot> SHOTS = List.of(
            new Shot("wall_day", 0, 0.5, 2.6, 11, 0.5, 2.6, 0, false), new Shot("wall_night", 0, 0.5, 2.6, 11, 0.5, 2.6, 0, true),
            new Shot("arch_close", 0, -2, 2.2, 5, -4.5, 2, 0, false), new Shot("staffs", 0, 0.5, 1.8, 9.5, -5.5, 1, 5.5, false),
            new Shot("slant_45", 1, 7.5, 2.4, 8.5, 1, 2.4, 0.5, false), new Shot("slant_45_night", 1, 7.5, 2.4, 8.5, 1, 2.4, 0.5, true),
            new Shot("slant_22", 2, 6, 2.4, 10.5, 2, 2.4, 0.5, false),
            new Shot("ceiling", 3, 0.5, 2, 9.5, 0.5, 6.4, 0.5, false), new Shot("ceiling_night", 3, 0.5, 2, 9.5, 0.5, 6.4, 0.5, true),
            new Shot("opening", 4, -5.5, 1.8, 8, -6, 2.2, 0, false), new Shot("opening_under", 4, -4, 1, 3.5, -7, 3.6, 0, false), new Shot("opening_askew", 4, -0.5, 1.8, 9.5, 5.5, 2.2, 3.5, false),
            new Shot("rim", 5, 0, 6, 8.5, 0.5, 0, 0, false), new Shot("rim_low", 5, 7, 2.4, 7, 2, 0.6, 1, false),
            new Shot("ivy", 6, 0.5, 2.6, 10.5, 0.5, 2.8, 0, false), new Shot("ivy_close", 6, -4, 2, 4.5, -6.5, 2.4, 0, false), new Shot("plants", 6, 0.5, 2.6, 8, 0.5, 0.2, 3, false),
            new Shot("plants_close", 6, -2.5, 1.7, 6.4, -4.5, 0.3, 3, false), new Shot("boulders", 7, 0.5, 3, 11, 0.5, 1, 0, false), new Shot("boulders_side", 7, -10, 3.4, 5, -1, 1, 0, false),
            new Shot("pendants", 8, 0.5, 2, 9.5, 0.5, 5.6, 0.5, false), new Shot("pendants_close", 8, 0.5, 4.2, 5, 0.5, 4.6, 0.5, false),
            new Shot("edges", 9, 0.5, 3.4, 11, 0.5, 2.6, 0, false), new Shot("edges_close", 9, 4.5, 3, 4.5, 2.5, 3, 0, false),
            // close by, to set beside SR2's recording
            new Shot("niche_close", 0, 1.6, 1.7, 3.6, 0.5, 1.3, 0, false), new Shot("wall_lamp_close", 0, 6.8, 3.2, 4.4, 5.5, 3.4, 0, false),
            new Shot("staff_close", 0, -4.4, 1.6, 8.2, -6.6, 1, 5.5, false), new Shot("hanging_close", 3, -3.6, 3.6, 4.2, -4.5, 4, 0.5, false),
            new Shot("ring_close", 3, 7.4, 4.4, 3.6, 6.5, 4.9, 0.5, false), new Shot("ceiling_close", 3, 3, 5.6, 5.2, 2.5, 8.3, 2.5, false),
            new Shot("plants_close_2", 6, 3, 1.8, 7, 4.5, 0.3, 3, false), new Shot("boulders_close", 7, -3.5, 2.6, 5.5, -3.5, 1, 0, false));

    private static BlockPos middle(int set) {
        return new BlockPos(40 * set, 150, 72);
    }

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> build(server));
        if (t < START) return;
        int i = (t - START) / STEP, local = (t - START) % STEP;
        if (i >= SHOTS.size()) {
            if (i == SHOTS.size()) items(mc, local);
            return;
        }
        Shot shot = SHOTS.get(i);
        if (local == 0 || local == 40) server.execute(() -> look(server, shot));
        if (local == 40) server.execute(() -> relight(server.overworld(), shot.set));
        if (local == 80 && mc.level != null) relight(mc.level, shot.set);
        if (local == STEP - 15) grab(mc, i + 1, shot.name);
    }

    private static void grab(Minecraft mc, int number, String name) {
        Screenshot.grab(mc.gameDirectory, String.format("sky_lamps_%02d_%s.png", number, name), mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[SkyLamps] {}", msg.getString()));
    }

    /** Last, the items' pictures in a chest, and once more with the window twice as large; then the game ends. labyrinth_l1 ends with it too (MCSLIME_BLD_ITEMS). */
    static void items(Minecraft mc, int local) {
        switch (local) {
            case 0 -> mc.gui.setScreen(chest(mc.player.getInventory()));
            case 40 -> grab(mc, SHOTS.size() + 1, "items");
            case 50 -> mc.getWindow().setWindowed(1708, 960);
            case 110 -> grab(mc, SHOTS.size() + 2, "items_large");
            case 125 -> mc.stop();
            default -> {}
        }
    }

    /** Nine to a row; Tower A's gate is the last one, once the branch that has it is in. The lowest row holds the game's own, for the size. */
    private static final String ITEMS = """
            arch_lamp niche_lamp wall_lamp staff_lamp staff_lamp_single hanging_lamp ring_lamp ceiling_lamp lamp_chain
            sky_arch_corner sky_arch_post sky_round_corner sky_copper_band_round_corner sky_copper_band_round_corner_slab sky_wide_round_corner sky_copper_band_wide_round_corner sky_copper_band_wide_round_corner_slab sky_edge
            ivy crimson_ivy blue_ivy broad_grass crimson_broad_grass rosette_flower bud_grass plume_grass bell_flower
            violet_grass amber_poppy violet_pebbles violet_rock violet_rock_stairs violet_rock_slab violet_boulder violet_boulder_tall violet_boulder_wide
            violet_boulder_group copper_chain copper_pendant_plate copper_pendant_keyhole copper_pendant_ring copper_pendant_flower copper_pendant_loop copper_gate""";

    private static ContainerScreen chest(Inventory inventory) {
        SimpleContainer chest = new SimpleContainer(54);
        int slot = 0;
        for (String name : ITEMS.split("\\s+")) {
            var item = BuiltInRegistries.ITEM.getOptional(McSlimeMod.id("labyrinth_" + name));
            if (item.isEmpty()) McSlimeMod.LOGGER.info("[SkyLamps] no item labyrinth_{}", name);
            else chest.setItem(slot, new ItemStack(item.get()));
            slot++;
        }
        slot = 45;
        for (Item item : List.of(Items.LANTERN, Items.VINE, Items.POPPY, Items.SHORT_GRASS)) chest.setItem(slot++, new ItemStack(item));
        slot++;     // the pointer rests on the middle one: left empty, or its name would cover the others
        for (Item item : List.of(Items.STONE, Items.STONE_STAIRS, Items.STONE_SLAB, Items.OAK_FENCE)) chest.setItem(slot++, new ItemStack(item));
        return new ContainerScreen(ChestMenu.sixRows(0, inventory, chest), inventory, Component.literal("sky_lamps"));
    }

    /**
     * The sets are built while nobody is near and their chunks go again before the light is worked out: it is done once more when
     * the camera is there. The server does not send light that changes in a chunk near the player, so the client works it out too.
     * Every block and not only the lamps: under a lintel the daylight was left at 15.
     */
    private static void relight(Level level, int set) {
        BlockPos o = middle(set);
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-11, 0, -7), o.offset(11, HIGH, 12)))
            if (!level.getBlockState(p).isAir()) level.getLightEngine().checkBlock(p);
    }

    private static void command(IntegratedServer server, String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }

    private static void look(IntegratedServer server, Shot s) {
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        BlockPos o = middle(s.set);
        double x = o.getX() + s.ex, y = o.getY() + s.ey - player.getEyeHeight(), z = o.getZ() + s.ez, dx = s.x - s.ex, dy = s.y - s.ey, dz = s.z - s.ez;
        command(server, "time set " + (s.night ? 18000 : 6000));
        player.connection.teleport(x, y, z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    private static void build(IntegratedServer server) {
        for (String line : List.of("gamemode spectator @a", "weather clear", "gamerule advance_time false")) command(server, line);
        ServerLevel level = server.overworld();
        BlockState stone = McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState(), band = McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND.get().defaultBlockState();
        for (int set = 0; set < 10; set++) {
            BlockPos o = middle(set);
            for (int x = -11; x <= 11; x++) for (int z = -7; z <= 12; z++) {
                level.setBlock(o.offset(x, -1, z), McSlimeBlocks.LABYRINTH_SKY_PAVING.get().defaultBlockState(), 2);
                boolean wall = switch (set) {
                    case 0, 3, 6, 8 -> z < 0 && z > -3;
                    case 1 -> x + z <= 0 && x + z > -4;
                    case 2 -> 2 * z + x <= 0 && 2 * z + x > -6;
                    default -> false;
                };
                for (int y = 0; wall && y < HIGH; y++) level.setBlock(o.offset(x, y, z), stone, 2);
                if (set == 3 || set == 8) level.setBlock(o.offset(x, HIGH, z), stone, 2);
            }
        }
        Supplier<LabyrinthLampBlock> arch = McSlimeBlocks.LABYRINTH_ARCH_LAMP, niche = McSlimeBlocks.LABYRINTH_NICHE_LAMP, wall = McSlimeBlocks.LABYRINTH_WALL_LAMP;
        lamp(level, 0, arch, -5, 0, 0, 0);
        lamp(level, 0, niche, 0, 0, 0, 0);
        lamp(level, 0, wall, 5, 1, 0, 0);
        lamp(level, 0, McSlimeBlocks.LABYRINTH_STAFF_LAMP, -7, 0, 5, 15);
        lamp(level, 0, McSlimeBlocks.LABYRINTH_STAFF_LAMP_SINGLE, 7, 0, 5, 1);
        lamp(level, 1, arch, -3, 0, 4, 14);
        lamp(level, 1, niche, 1, 0, 0, 14);
        lamp(level, 1, wall, 5, 1, -4, 14);
        lamp(level, 2, arch, -4, 0, 3, 15);
        lamp(level, 2, niche, 2, 0, 0, 15);
        lamp(level, 2, wall, 8, 1, -3, 15);
        chain(level, 3, -5, 0, 4);
        lamp(level, 3, McSlimeBlocks.LABYRINTH_HANGING_LAMP, -5, HIGH - 6, 0, 0);
        chain(level, 3, -2, 1, 2);
        lamp(level, 3, McSlimeBlocks.LABYRINTH_HANGING_LAMP, -2, HIGH - 4, 1, 0);
        chain(level, 3, 6, 0, 3);
        lamp(level, 3, McSlimeBlocks.LABYRINTH_RING_LAMP, 6, HIGH - 5, 0, 1);
        lamp(level, 3, McSlimeBlocks.LABYRINTH_CEILING_LAMP, 2, HIGH - 1, 2, 0);
        for (int set : new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9}) {
            BlockPos p = middle(set).offset(set == 0 ? 2 : set == 4 ? -3 : set == 7 ? 1 : 4, 0, set == 4 ? 3 : 4);
            command(server, "summon minecraft:armor_stand " + (p.getX() + 0.5) + " " + p.getY() + " " + (p.getZ() + 0.5));
        }

        // a wall 3 thick with an opening 4 wide, and one at 45 degrees with an opening of 3 cells that touch at their corners
        BlockPos o = middle(4), b = o.offset(5, 0, 3);
        for (int x = -10; x <= -3; x++) for (int y = 0; y < 7; y++) for (int z = -1; z <= 1; z++) {
            boolean open = x >= -8 && x <= -5 && y < 4, corner = open && y == 3 && (x == -8 || x == -5);
            if (corner) level.setBlock(o.offset(x, y, z), McSlimeBlocks.LABYRINTH_SKY_ARCH_CORNER.get().defaultBlockState().setValue(LabyrinthArchCornerBlock.TURN, x == -8 ? 0 : 4), 2);
            else if (!open) level.setBlock(o.offset(x, y, z), stone, 2);
        }
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int y = 0; y < 7; y++) {
            if (Math.abs(x - z) > 2 || Math.abs(x + z) > 9 || y < 4 && Math.abs(x + z) <= (y < 3 ? 3 : 2)) continue;     // beside the arch's legs the wall steps back, as at Tower A
            level.setBlock(b.offset(x, y, z), stone, 2);
        }
        for (int k = -1; k <= 1; k += 2) {
            level.setBlock(b.offset(k, 3, k), McSlimeBlocks.LABYRINTH_SKY_ARCH_CORNER.get().defaultBlockState().setValue(LabyrinthArchCornerBlock.TURN, k < 0 ? 7 : 3), 2);
            for (int y = 0; y < 2; y++) level.setBlock(b.offset(2 * k, y, k), McSlimeBlocks.LABYRINTH_SKY_ARCH_POST.get().defaultBlockState().setValue(LabyrinthArchPostBlock.FACING, k < 0 ? Direction.EAST : Direction.WEST), 2);
        }

        // a basin's rim with round corners, and the end of a wall
        o = middle(5);
        BlockState slab = BuiltInRegistries.BLOCK.getOptional(McSlimeMod.id("labyrinth_sky_copper_band_slab")).map(Block::defaultBlockState).orElse(null);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            boolean edge = Math.abs(x) == 4 || Math.abs(z) == 4;
            level.setBlock(o.offset(x, 0, z), edge ? band : Blocks.WATER.defaultBlockState(), 2);
            if (edge && slab != null) level.setBlock(o.offset(x, 1, z), slab, 2);
        }
        for (int x = -3; x <= 3; x += 6) for (int z = -3; z <= 3; z += 6) {
            corner(level, o.offset(x, 0, z), McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_WIDE_ROUND_CORNER.get(), x, z);
            corner(level, o.offset(x, 1, z), McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_WIDE_ROUND_CORNER_SLAB.get(), x, z);
        }
        for (int x = 7; x <= 9; x++) for (int z = -3; z <= 3; z++) for (int y = 0; y < 3; y++) {
            if (Math.abs(z) == 3 && x != 8) corner(level, o.offset(x, y, z), McSlimeBlocks.LABYRINTH_SKY_ROUND_CORNER.get(), x - 8, z);
            else level.setBlock(o.offset(x, y, z), stone, 2);
        }
        decor(level);
    }

    /** The ivy, the plants, the boulders, the copper pendants and the worn edges. */
    private static void decor(ServerLevel level) {
        BlockPos o = middle(6);
        var ivies = List.of(McSlimeBlocks.LABYRINTH_IVY, McSlimeBlocks.LABYRINTH_CRIMSON_IVY, McSlimeBlocks.LABYRINTH_BLUE_IVY);
        for (int x = -10; x <= 10; x++) {
            int foot = 1 + Math.floorMod(x * 7 + 3, 5) / 2 + (Math.floorMod(x + 10, 7) == 6 ? 9 : 0);
            for (int y = HIGH - 1; y >= foot; y--) {
                level.setBlock(o.offset(x, y, 0), ivies.get((x + 10) / 7).get().defaultBlockState().setValue(VineBlock.NORTH, true).setValue(LabyrinthIvyBlock.TIP, y == foot), 2);
            }
        }
        var plants = List.of(McSlimeBlocks.LABYRINTH_BROAD_GRASS, McSlimeBlocks.LABYRINTH_CRIMSON_BROAD_GRASS, McSlimeBlocks.LABYRINTH_ROSETTE_FLOWER, McSlimeBlocks.LABYRINTH_BUD_GRASS,
                McSlimeBlocks.LABYRINTH_PLUME_GRASS, McSlimeBlocks.LABYRINTH_BELL_FLOWER, McSlimeBlocks.LABYRINTH_VIOLET_GRASS, McSlimeBlocks.LABYRINTH_AMBER_POPPY, McSlimeBlocks.LABYRINTH_VIOLET_PEBBLES);
        for (int i = 0; i < plants.size(); i++) for (int k = 0; k < 3; k++) level.setBlock(o.offset(2 * i - 8 + k % 2, 0, 2 + k), plants.get(i).get().defaultBlockState(), 2);

        o = middle(7);
        boulder(level, o.offset(-7, 0, -1), McSlimeBlocks.LABYRINTH_VIOLET_BOULDER.get());
        boulder(level, o.offset(-3, 0, -1), McSlimeBlocks.LABYRINTH_VIOLET_BOULDER_TALL.get());
        boulder(level, o.offset(1, 0, -1), McSlimeBlocks.LABYRINTH_VIOLET_BOULDER_WIDE.get());
        boulder(level, o.offset(6, 0, -1), McSlimeBlocks.LABYRINTH_VIOLET_BOULDER_GROUP.get());
        for (int x = -8; x <= 8; x += 3) level.setBlock(o.offset(x, 0, 3), McSlimeBlocks.LABYRINTH_VIOLET_PEBBLES.get().defaultBlockState(), 2);
        for (int x = 9; x <= 11; x++) for (int y = 0; y < 3; y++) level.setBlock(o.offset(x, y, -2), McSlimeBlocks.LABYRINTH_VIOLET_ROCK.get().defaultBlockState(), 2);
        for (int x = 9; x <= 11; x++) level.setBlock(o.offset(x, 0, -1), McSlimeBlocks.LABYRINTH_VIOLET_ROCK_STAIRS.get().defaultBlockState(), 2);

        var pendants = List.of(McSlimeBlocks.LABYRINTH_COPPER_PENDANT_PLATE, McSlimeBlocks.LABYRINTH_COPPER_PENDANT_KEYHOLE, McSlimeBlocks.LABYRINTH_COPPER_PENDANT_RING, McSlimeBlocks.LABYRINTH_COPPER_PENDANT_FLOWER,
                McSlimeBlocks.LABYRINTH_COPPER_PENDANT_LOOP);
        for (int i = 0; i < pendants.size(); i++) {
            int n = List.of(3, 4, 2, 3, 5).get(i);
            for (int k = 1; k <= n; k++) {
                BlockPos p = middle(8).offset(2 * i - 4, HIGH - k, i % 2);
                level.setBlock(p, McSlimeBlocks.LABYRINTH_COPPER_CHAIN.get().under(level.getBlockState(p.above())), 2);
            }
            level.setBlock(middle(8).offset(2 * i - 4, HIGH - 1 - n, i % 2), pendants.get(i).get().defaultBlockState().setValue(LabyrinthPendantBlock.ROTATION, List.of(0, 1, 0, 7, 2).get(i)), 2);
        }

        lamp(level, 8, McSlimeBlocks.LABYRINTH_CEILING_LAMP, -3, HIGH - 1, 4, 0);
        lamp(level, 8, McSlimeBlocks.LABYRINTH_CEILING_LAMP, 4, HIGH - 1, 4, 0);

        // a wall with a worn edge along its top, a ledge half way up and an opening, beside the cream bricks that stand there now
        o = middle(9);
        BlockState edge = McSlimeBlocks.LABYRINTH_SKY_EDGE.get().defaultBlockState(), stone = McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState();
        for (int x = -10; x <= 10; x++) for (int y = 0; y < 7; y++) for (int z = -2; z <= (y < 3 ? 0 : -1); z++) {
            boolean open = Math.abs(Math.abs(x) - 5) <= 1 && y < 3, top = y == 6 || y == 2 && z == 0, foot = Math.abs(Math.abs(x) - 5) <= 1 && y == 3;
            if (open || x == 0) continue;
            BlockState line = x < 0 ? McSlimeBlocks.LABYRINTH_CREAM_BRICK.get().defaultBlockState() : edge.setValue(LabyrinthSkyEdgeBlock.HALF, foot ? Half.BOTTOM : Half.TOP);
            level.setBlock(o.offset(x, y, z), top || foot ? line : stone, 2);
        }
    }

    private static void boulder(ServerLevel level, BlockPos first, LabyrinthBoulderBlock block) {
        block.cells(first, Direction.NORTH).forEach((p, state) -> level.setBlock(p, state, 2));
    }

    private static void lamp(ServerLevel level, int set, Supplier<LabyrinthLampBlock> lamp, int x, int y, int z, int rotation) {
        lamp.get().place(level, middle(set).offset(x, y, z), rotation);
    }

    /** n links down from the ceiling. */
    private static void chain(ServerLevel level, int set, int x, int z, int n) {
        for (int k = 1; k <= n; k++) {
            BlockPos p = middle(set).offset(x, HIGH - k, z);
            level.setBlock(p, McSlimeBlocks.LABYRINTH_LAMP_CHAIN.get().under(level.getBlockState(p.above())), 2);
        }
    }

    /** The round's middle at p, its edge towards (x, z). */
    private static void corner(ServerLevel level, BlockPos p, LabyrinthRoundCornerBlock block, int x, int z) {
        block.cells(p, x < 0 ? z < 0 ? Direction.WEST : Direction.SOUTH : z < 0 ? Direction.NORTH : Direction.EAST).forEach((q, state) -> level.setBlock(q, state, 2));
    }
}
