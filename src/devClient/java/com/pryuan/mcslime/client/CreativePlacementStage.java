package com.pryuan.mcslime.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * 創造模式擺放稽核（MCSLIME_CAPTURE_STAGE=creative_placement）：不改任何方塊，只把結果寫成 run/creative_placement/*.json。
 * <ol>
 * <li>registry.json: every mcslime block, its item, whether the item is in a creative tab, and its models (missing / empty).</li>
 * <li>server_overworld.json, server_labyrinth.json: each block item used by the real creative player through
 * ServerPlayerGameMode (RightClickBlock event, block use, then ItemStack.useOn) on every {@link Scene}; what stands
 * right after, {@value #SETTLE} ticks later, and after a run of random ticks.</li>
 * <li>client.json: each block item once more with the client's own right click (Minecraft#startUseItem), on the first
 * scene that worked for the server, with a screenshot (cplace_NNN_id.png).</li>
 * <li>big.json and cplace_big_*: blocks bigger than a cell, placed facing the four ways, their model, collision and
 * outline boxes, shot from the player's side beside one block of oak planks. cplace_icons_*: every inventory icon.</li>
 * </ol>
 * One failing case never stops the run: exceptions are written into its result.
 */
final class CreativePlacementStage {
    private CreativePlacementStage() {}

    private static final int HALF = 12, TALL = 24, PITCH = 32, COLS = 5, SETTLE = 12;
    /** Quiet: clients see it, no neighbour updates, no drops. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** Where the click lands. Every arena is 25 x 25 x 25; the player looks north. */
    enum Scene {
        FLOOR, FLOOR_SNEAK, WALL, WALL_FOOT, CEILING, GRASS, FARMLAND, SAND, NUTRIENT_SOIL, RAINBOW_GRASS, WATER, UNDER_LEAVES,
        /** On a floor, the player looking south / west / north / east / north-east. */
        TURN_S, TURN_W, TURN_N, TURN_E, TURN_NE,
        /** On a wall that stands south / west / north / east of the player. */
        ROOM_S, ROOM_W, ROOM_N, ROOM_E;

        boolean turn() { return name().startsWith("TURN_"); }

        boolean room() { return name().startsWith("ROOM_"); }

        /** Where the player looks. */
        Direction look() {
            return switch (this) {
                case TURN_S, ROOM_S -> Direction.SOUTH;
                case TURN_W, ROOM_W -> Direction.WEST;
                case TURN_E, ROOM_E -> Direction.EAST;
                default -> Direction.NORTH;
            };
        }

        double yaw() { return this == TURN_NE ? 225.0 : look().toYRot(); }
    }

    private record Unit(ItemStack stack, List<Scene> scenes) {}

    private static final class Pass {
        final String name;
        final List<Unit> units;
        int index = 0, wait = -1;
        final JsonArray out = new JsonArray();
        /** scene -> before the use and right after it */
        final Map<Scene, JsonObject> open = new TreeMap<>();
        boolean built;
        /** 0: use, 1: look, 2: look at the break and no-room tests of a multi-block. */
        int step;
        JsonObject row;
        List<Scene> after = List.of();
        Pass(String name, List<Unit> units) { this.name = name; this.units = units; }
    }

    private static final Path OUT = Path.of("creative_placement");
    private static final List<ItemStack> STACKS = new ArrayList<>();
    private static volatile Pass overworld, labyrinth;
    private static volatile boolean serverDone, serverBusy;
    private static boolean onlyServer, clicksFirst, clicksDone;
    /** Item index -> the scene its client click uses. */
    private static final Map<Integer, Scene> CLIENT_SCENE = new TreeMap<>();
    /** Items that stay when placed on a floor with the player facing each way. */
    private static final Set<Integer> FLOOR_OK = new TreeSet<>();
    private static final JsonArray CLIENT = new JsonArray();
    private static int phaseStart = -1, clientIndex = -1, clientStep, shots;
    private static volatile JsonObject clientServerSide;

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            for (String c : new String[]{"gamemode creative @a", "weather clear", "time set 6000", "difficulty peaceful",
                    "gamerule advance_time false", "gamerule spawn_mobs false", "tick rate 60"})
                server.getCommands().performPrefixedCommand(src, c);
        });
        if (t == 20) {
            try {
                Files.createDirectories(OUT);
                registry(mc);
            } catch (Throwable e) {
                McSlimeMod.LOGGER.error("[CPLACE] registry pass failed", e);
            }
            List<Unit> a = new ArrayList<>(), b = new ArrayList<>();
            for (ItemStack s : STACKS) {
                List<Scene> all = List.of(Scene.values());
                // one portal per player: a second one takes the first up, so its scenes run one at a time
                if (idOf(s).equals("mcslime:grey_labyrinth_portal")) for (Scene sc : all) a.add(new Unit(s, List.of(sc)));
                else a.add(new Unit(s, all));
                b.add(new Unit(s, List.of(Scene.FLOOR, Scene.WALL, Scene.WALL_FOOT, Scene.CEILING)));
            }
            // MCSLIME_CPLACE_ONLY=SAND,WALL...: only the server pass, on these scenes (server_only.json)
            String only = System.getenv().getOrDefault("MCSLIME_CPLACE_ONLY", "");
            clicksFirst = only.trim().equals("CLIENT");   // the clicks first; the server passes go on from the run before
            onlyServer = !only.isBlank() && !clicksFirst;
            held = only.trim().startsWith("HELD:");   // HELD:plort_door|...: the held right click of these from each side, by hand
            boolean photos = held || only.trim().startsWith("BIG");   // icons and photos alone, from the server pass of the run before
            boolean lab = only.trim().equals("LAB");   // the labyrinth's server pass alone
            onlyServer &= !photos;
            JsonArray before = clicksFirst || photos ? readServerPass() : new JsonArray();
            for (var e : before) a.removeIf(u -> label(u.stack).equals(e.getAsJsonObject().get("label").getAsString())
                    && e.getAsJsonObject().getAsJsonObject("scenes").has(u.scenes.getFirst().name()));
            if (lab) a.clear();
            if (onlyServer && !lab) {
                List<Scene> scenes = java.util.Arrays.stream(only.trim().split(",")).map(Scene::valueOf).toList();
                a.clear();
                b.clear();
                for (ItemStack s : STACKS) a.add(new Unit(s, scenes));
            }
            labyrinth = new Pass("labyrinth", b);
            Pass first = new Pass(onlyServer ? "only" : "overworld", a);
            first.out.addAll(before);
            if (photos) {
                first.units.clear();
                b.clear();
                String some = only.trim().substring(held ? 4 : 3);   // BIG:refinery|silo... photos of these only
                if (some.startsWith(":")) {
                    BIG.clear();
                    for (int i = 0; i < STACKS.size(); i++) if (idOf(STACKS.get(i)).matches("mcslime:(" + some.substring(1) + ")")) BIG.add(i);
                    iconStep = 1 << 20;
                }
                clientIndex = STACKS.size();
                clientStep = 1;
                mc.gui.hud.toggle();
            }
            overworld = first;
            if (clicksFirst) server.execute(() -> home(server, server.getPlayerList().getPlayers().getFirst()));
        }
        if (t < 40 || overworld == null) return;
        if (!serverDone && (!clicksFirst || clicksDone)) {
            if (t % 40 == 0) mc.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal(
                    "伺服器檢查中：程式直接放方塊，不會動滑鼠，請不要關閉"), false);
            if (t % 1200 == 0) shot(mc, "cplace_progress_" + (t / 1200));   // the capture script's watchdog looks for new shots
            if (!serverBusy) {
                serverBusy = true;
                server.execute(() -> {
                    try {
                        serverTick(server);
                    } catch (Throwable e) {
                        McSlimeMod.LOGGER.error("[CPLACE] server pass failed", e);
                    } finally {
                        serverBusy = false;
                    }
                });
            }
            return;
        }
        if (onlyServer) {
            mc.stop();
            return;
        }
        if (phaseStart < 0) phaseStart = t;
        if (t - phaseStart < 60) return;   // back in the overworld
        clientTick(mc, server);
    }

    /** What the overworld pass leaves for the client pass, from its json. */
    private static JsonArray readServerPass() {
        try {
            JsonArray rows = com.google.gson.JsonParser.parseString(Files.readString(OUT.resolve("server_overworld.json"))).getAsJsonArray();
            for (var e : rows) {
                JsonObject o = e.getAsJsonObject();
                int i = 0;
                while (!label(STACKS.get(i)).equals(o.get("label").getAsString())) i++;
                for (Scene s : Scene.values()) {
                    JsonObject r = o.getAsJsonObject("scenes").getAsJsonObject(s.name());
                    if (r == null || !r.has("later") || r.getAsJsonObject("later").get("own").getAsInt() == 0) continue;
                    // not the other scenes: water and farmland change by themselves around any block
                    if ((s.turn() || s.room()) && r.getAsJsonObject("later").getAsJsonArray("cells").size() > 1) BIG.add(i);
                    stays(i, s);
                }
            }
            return rows;
        } catch (Exception e) {
            throw new IllegalStateException("no server pass to go on from", e);
        }
    }

    private static void stays(int i, Scene s) {
        CLIENT_SCENE.putIfAbsent(i, s);
        if (s == Scene.GRASS) CLIENT_SCENE.put(i, s);   // where a player would try it first
        if (s == Scene.TURN_N) FLOOR_OK.add(i);
    }

    // ------------------------------------------------------------------ 1. registry, tabs, models

    private static String idOf(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    private static String label(ItemStack s) {
        var st = s.get(DataComponents.BLOCK_STATE);
        return idOf(s) + (st == null || st.isEmpty() ? "" : st.properties().toString());
    }

    private static void registry(Minecraft mc) throws Exception {
        CreativeModeTabs.tryRebuildTabContents(mc.player.connection.enabledFeatures(), true, mc.level.registryAccess());
        Map<String, Set<String>> tabsOf = new TreeMap<>();
        for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
            if (tab.getType() != CreativeModeTab.Type.CATEGORY) continue;
            String tabId = String.valueOf(BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab));
            for (ItemStack s : tab.getDisplayItems()) {
                if (!idOf(s).startsWith("mcslime:")) continue;
                tabsOf.computeIfAbsent(idOf(s), k -> new TreeSet<>()).add(tabId);
                if (s.getItem() instanceof BlockItem) add(s.copyWithCount(1));
            }
        }
        for (var item : BuiltInRegistries.ITEM) {   // the ones no tab has
            if (item instanceof BlockItem && BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("mcslime")
                    && !tabsOf.containsKey(BuiltInRegistries.ITEM.getKey(item).toString())) add(new ItemStack(item));
        }
        JsonObject root = new JsonObject();
        JsonArray blocks = new JsonArray();
        for (Block b : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(b);
            if (!id.getNamespace().equals("mcslime")) continue;
            JsonObject o = new JsonObject();
            o.addProperty("block", id.toString());
            o.addProperty("key", b.getDescriptionId());
            o.addProperty("class", b.getClass().getSimpleName());
            JsonArray items = new JsonArray();
            JsonArray tabs = new JsonArray();
            for (var item : BuiltInRegistries.ITEM) {
                if (!(item instanceof BlockItem bi) || bi.getBlock() != b) continue;
                String iid = BuiltInRegistries.ITEM.getKey(item).toString();
                items.add(iid);
                tabsOf.getOrDefault(iid, Set.of()).forEach(tabs::add);
            }
            o.add("items", items);
            o.add("tabs", tabs);
            int states = 0, missing = 0, empty = 0;
            for (BlockState st : b.getStateDefinition().getPossibleStates()) {
                states++;
                String look = look(mc, st, BlockPos.ZERO);
                if (look.equals("missing_model")) missing++;
                if (look.equals("nothing")) empty++;
            }
            float[] box = {0, 0, 0, 1, 1, 1};
            boolean renderer = false;
            for (BlockState st : b.getStateDefinition().getPossibleStates()) {
                grow(mc, st, BlockPos.ZERO, 0, 0, 0, box);
                renderer |= look(mc, st, BlockPos.ZERO).contains("renderer");
            }
            o.addProperty("modelBox", java.util.Arrays.toString(box));
            float over = Math.max(Math.max(-box[0], Math.max(-box[1], -box[2])), Math.max(box[3], Math.max(box[4], box[5])) - 1);
            if (over > 0.07F || renderer) for (int i = 0; i < STACKS.size(); i++)
                if (((BlockItem) STACKS.get(i).getItem()).getBlock() == b) BIG.add(i);
            o.addProperty("props", b.getStateDefinition().getProperties().stream().map(net.minecraft.world.level.block.state.properties.Property::getName).toList().toString());
            o.addProperty("states", states);
            o.addProperty("missingModelStates", missing);
            o.addProperty("invisibleStates", empty);
            o.addProperty("defaultLook", look(mc, b.defaultBlockState(), BlockPos.ZERO));
            blocks.add(o);
        }
        root.add("blocks", blocks);
        JsonArray stacks = new JsonArray();
        for (ItemStack s : STACKS) {
            JsonObject o = new JsonObject();
            o.addProperty("label", label(s));
            o.addProperty("item", idOf(s));
            o.addProperty("block", BuiltInRegistries.BLOCK.getKey(((BlockItem) s.getItem()).getBlock()).toString());
            o.addProperty("name", s.getHoverName().getString());
            o.addProperty("itemKey", s.getItem().getDescriptionId());
            o.addProperty("inTab", tabsOf.containsKey(idOf(s)));
            var model = s.get(DataComponents.ITEM_MODEL);
            o.addProperty("itemModelMissing", model == null
                    || mc.getModelManager().getItemModel(model) == mc.getModelManager().getMissingModels().item());
            stacks.add(o);
        }
        root.add("stacks", stacks);
        write("registry.json", root);
        McSlimeMod.LOGGER.info("[CPLACE] {} blocks, {} block item stacks", blocks.size(), STACKS.size());
    }

    private static void add(ItemStack s) {
        for (ItemStack o : STACKS) if (ItemStack.isSameItemSameComponents(o, s)) return;
        STACKS.add(s);
    }

    /** What the client would draw for a state: model, renderer, both, missing_model, or nothing. */
    private static String look(Minecraft mc, BlockState st, BlockPos pos) {
        try {
            boolean renderer = false;
            if (st.getBlock() instanceof EntityBlock eb) {
                var be = eb.newBlockEntity(pos, st);
                renderer = be != null && mc.getBlockEntityRenderDispatcher().getRenderer(be) != null;
            }
            boolean fluid = !st.getFluidState().isEmpty();
            var set = mc.getModelManager().getBlockStateModelSet();
            BlockStateModel model = set.get(st);
            boolean quads = false;
            if (st.getRenderShape() == RenderShape.MODEL) {
                if (model == set.missingModel()) return "missing_model";
                List<BlockStateModelPart> parts = new ArrayList<>();
                model.collectParts(mc.level, pos, st, RandomSource.create(42L), parts);
                for (BlockStateModelPart p : parts) {
                    quads |= !p.getQuads(null).isEmpty();
                    for (Direction d : Direction.values()) quads |= !p.getQuads(d).isEmpty();
                }
            }
            if (quads) return renderer ? "model+renderer" : "model";
            return renderer ? "renderer" : fluid ? "fluid" : "nothing";
        } catch (Throwable e) {
            return "error " + e;
        }
    }

    /** Grows box (min xyz, max xyz) by the state's baked model, moved by (dx, dy, dz). */
    private static void grow(Minecraft mc, BlockState st, BlockPos pos, int dx, int dy, int dz, float[] box) {
        if (st.getRenderShape() != RenderShape.MODEL) return;
        try {
            List<BlockStateModelPart> parts = new ArrayList<>();
            mc.getModelManager().getBlockStateModelSet().get(st).collectParts(mc.level, pos, st, RandomSource.create(42L), parts);
            for (BlockStateModelPart p : parts) for (int f = 0; f <= 6; f++)
                for (var q : p.getQuads(f == 6 ? null : Direction.values()[f])) for (int v = 0; v < 4; v++) {
                    float[] at = {q.position(v).x() + dx, q.position(v).y() + dy, q.position(v).z() + dz};
                    for (int i = 0; i < 3; i++) {
                        box[i] = Math.min(box[i], at[i]);
                        box[i + 3] = Math.max(box[i + 3], at[i]);
                    }
                }
        } catch (Throwable e) {
            McSlimeMod.LOGGER.warn("[CPLACE] no model box for {}: {}", st, e.toString());
        }
    }

    // ------------------------------------------------------------------ arenas

    private static BlockPos centre(ServerLevel lv, Scene s) {
        boolean lab = LabyrinthDimension.isLabyrinth(lv);
        int i = s.ordinal(), x = (i % COLS) * PITCH - PITCH * (COLS - 1) / 2, z = (i / COLS) * PITCH - PITCH;
        return lab ? new BlockPos(1504 + x, 150, 1504 + z) : new BlockPos(x, 100, z);
    }

    /** The clean arena's block at an offset from the arena's floor centre. */
    private static BlockState clean(Scene s, int dx, int dy, int dz) {
        boolean floor = dy == 0;
        BlockState stone = Blocks.STONE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        if (s.turn()) return floor ? stone : air;
        if (s.room()) return dx * s.look().getStepX() + dz * s.look().getStepZ() == 1 ? stone : air;
        return switch (s) {
            case FLOOR, FLOOR_SNEAK -> floor ? stone : air;
            case WALL -> dz == -1 ? stone : air;
            case WALL_FOOT -> floor || dz == -1 ? stone : air;
            case CEILING -> dy == TALL - 4 ? stone : air;
            case UNDER_LEAVES -> dy == TALL - 4 ? Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true) : air;
            case GRASS -> floor ? Blocks.GRASS_BLOCK.defaultBlockState() : air;
            case FARMLAND -> floor ? Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7) : air;
            case SAND -> floor ? Blocks.SAND.defaultBlockState() : air;
            case NUTRIENT_SOIL -> floor ? McSlimeBlocks.NUTRIENT_SOIL.get().defaultBlockState() : air;
            case RAINBOW_GRASS -> floor ? McSlimeBlocks.RAINBOW_GRASS_BLOCK.get().defaultBlockState() : air;
            case WATER -> floor ? stone : dy == 1
                    ? (Math.abs(dx) == HALF || Math.abs(dz) == HALF ? stone : Blocks.WATER.defaultBlockState()) : air;
            default -> air;
        };
    }

    private static void restore(ServerLevel lv, Scene s) {
        BlockPos c = centre(lv, s);
        for (int pass = 0; pass < 3; pass++) {   // again after a change: taking a multi-block part away can change another
            List<BlockPos> cells = dirty(lv, s);
            if (cells.isEmpty()) return;
            for (BlockPos p : cells) lv.setBlock(p, clean(s, p.getX() - c.getX(), p.getY() - c.getY(), p.getZ() - c.getZ()), QUIET);
        }
    }

    private static final Map<Scene, BlockState[]> CLEAN = new TreeMap<>();

    /** The arena's cells that are not as in the clean arena, bottom up. Reads the chunks directly: this runs millions of times. */
    private static List<BlockPos> dirty(ServerLevel lv, Scene s) {
        int n = 2 * HALF + 1;
        BlockState[] want = CLEAN.computeIfAbsent(s, k -> {
            BlockState[] a = new BlockState[(TALL + 1) * n * n];
            int i = 0;
            for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) for (int dy = 0; dy <= TALL; dy++) a[i++] = clean(s, dx, dy, dz);
            return a;
        });
        BlockPos c = centre(lv, s);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        List<BlockPos> out = new ArrayList<>();
        net.minecraft.world.level.chunk.LevelChunk chunk = null;
        int i = 0;
        for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
            int x = c.getX() + dx, z = c.getZ() + dz;
            if (chunk == null || chunk.getPos().x() != x >> 4 || chunk.getPos().z() != z >> 4) chunk = lv.getChunk(x >> 4, z >> 4);
            for (int dy = 0; dy <= TALL; dy++) if (chunk.getBlockState(p.set(x, c.getY() + dy, z)) != want[i++]) out.add(p.immutable());
        }
        out.sort(java.util.Comparator.comparingInt(BlockPos::getY));
        return out;
    }

    /** Every cell that is not the clean arena: how many are the item's block, and what else there is. */
    private static JsonObject diff(ServerLevel lv, Scene s, Block want) {
        BlockPos c = centre(lv, s);
        int own = 0;
        Map<String, Integer> all = new TreeMap<>();
        JsonArray cells = new JsonArray();
        for (BlockPos q : dirty(lv, s)) {
            int dx = q.getX() - c.getX(), dy = q.getY() - c.getY(), dz = q.getZ() - c.getZ();
            BlockState st = lv.getBlockState(q);
            if (st.is(want)) own++;
            all.merge(BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString(), 1, Integer::sum);
            if (cells.size() < 40) cells.add(dx + "," + dy + "," + dz + " " + st);
        }
        JsonObject o = new JsonObject();
        o.addProperty("own", own);
        o.addProperty("changed", all.toString());
        o.add("cells", cells);
        return o;
    }

    private static BlockHitResult hit(ServerLevel lv, Scene s) {
        BlockPos c = centre(lv, s);
        if (s.room()) return face(c.offset(s.look().getStepX(), 5, s.look().getStepZ()), s.look().getOpposite());
        return switch (s) {
            case WALL -> face(c.offset(0, 5, -1), Direction.SOUTH);
            case WALL_FOOT -> face(c.offset(0, 1, -1), Direction.SOUTH);
            case CEILING, UNDER_LEAVES -> face(c.offset(0, TALL - 4, 0), Direction.DOWN);
            default -> face(c, Direction.UP);
        };
    }

    private static BlockHitResult face(BlockPos p, Direction d) {
        Vec3 at = Vec3.atCenterOf(p).add(d.getStepX() * 0.5, d.getStepY() * 0.5, d.getStepZ() * 0.5);
        return new BlockHitResult(at, d, p, false);
    }

    /** Feet position, yaw and pitch of a player a few blocks back from the click, looking at it. */
    private static double[] stand(ServerLevel lv, Scene s) {
        return stand(lv, s, 3.0);
    }

    private static double[] stand(ServerLevel lv, Scene s, double back) {
        Vec3 at = hit(lv, s).getLocation();
        BlockPos c = centre(lv, s);
        double rad = Math.toRadians(s.yaw()), x = at.x + Math.sin(rad) * back, z = at.z - Math.cos(rad) * back;
        double y = s.room() || s == Scene.WALL ? at.y - 1.62 : switch (s) {
            case CEILING, UNDER_LEAVES -> at.y - 3.2;
            default -> c.getY() + 1.0 + (s == Scene.WATER ? 1.0 : 0.0);
        };
        return new double[]{x, y, z, s.yaw(), -Math.toDegrees(Math.atan2(at.y - (y + 1.62), back))};
    }

    // ------------------------------------------------------------------ 2. server passes

    private static void arenas(ServerLevel lv) {
        for (Scene s : Scene.values()) {
            BlockPos c = centre(lv, s);
            for (int cx = (c.getX() - HALF) >> 4; cx <= (c.getX() + HALF) >> 4; cx++)
                for (int cz = (c.getZ() - HALF) >> 4; cz <= (c.getZ() + HALF) >> 4; cz++) {
                    lv.getChunk(cx, cz);
                    lv.setChunkForced(cx, cz, true);
                }
            if (s == Scene.SAND) for (BlockPos q : BlockPos.betweenClosed(c.offset(-HALF, -1, -HALF), c.offset(HALF, -1, HALF)))
                lv.setBlock(q, Blocks.STONE.defaultBlockState(), QUIET);   // or the sand falls
            restore(lv, s);
        }
    }

    private static void serverTick(IntegratedServer server) {
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        Pass pass = overworld.index < overworld.units.size() ? overworld : labyrinth;
        if (pass.index >= pass.units.size()) {
            home(server, p);
            serverDone = true;
            return;
        }
        ServerLevel lv = pass == overworld ? server.overworld() : server.getLevel(LabyrinthDimension.LEVEL);
        if (lv == null) {
            McSlimeMod.LOGGER.error("[CPLACE] no labyrinth level in this world");
            pass.index = pass.units.size();
            return;
        }
        if (!pass.built) {
            pass.built = true;
            arenas(lv);
            fly(p);
            double[] at = stand(lv, Scene.FLOOR, 6.0);   // in front of the first arena, so that whoever watches sees the blocks
            p.teleportTo(lv, at[0], at[1], at[2], Set.of(), (float) at[3], (float) at[4], false);
            pass.wait = 60;
            return;
        }
        if (pass.wait-- > 0) return;
        Unit u = pass.units.get(pass.index);
        Block want = ((BlockItem) u.stack.getItem()).getBlock();
        if (pass.step == 2) {
            JsonObject multi = new JsonObject();
            for (Scene s : pass.after) {
                multi.add(MULTI[pass.after.indexOf(s)], diff(lv, s, want));
                restore(lv, s);
            }
            pass.row.add("multi", multi);
            next(pass, lv);
            return;
        }
        if (pass.open.isEmpty()) {
            for (Scene s : u.scenes) pass.open.put(s, use(lv, p, u.stack, s, want));
            pass.wait = SETTLE;
            return;
        }
        JsonObject o = new JsonObject();
        o.addProperty("label", label(u.stack));
        o.addProperty("item", idOf(u.stack));
        JsonObject scenes = new JsonObject();
        for (Scene s : u.scenes) {
            JsonObject r = pass.open.get(s);
            try {
                JsonObject later = diff(lv, s, want);
                r.add("later", later);
                r.addProperty("agedOwn", later.get("own").getAsInt() == 0 ? 0 : age(lv, s, want));
                if (pass == overworld && later.get("own").getAsInt() > 0) {
                    stays(STACKS.indexOf(u.stack), s);
                }
            } catch (Throwable e) {
                r.addProperty("error", String.valueOf(e));
            }
            scenes.add(s.name(), r);
            restore(lv, s);
        }
        o.add("scenes", scenes);
        pass.out.add(o);
        pass.row = o;
        pass.open.clear();
        List<Scene> good = new ArrayList<>();
        int most = 0;
        for (Scene s : u.scenes) {
            JsonObject later = scenes.getAsJsonObject(s.name()).getAsJsonObject("later");
            if (later == null || later.get("own").getAsInt() == 0) continue;
            if (!s.turn() && !s.room()) continue;   // water and farmland change by themselves around any block
            most = Math.max(most, later.getAsJsonArray("cells").size());
            good.add(s);
        }
        if (pass == overworld && most > 1) BIG.add(STACKS.indexOf(u.stack));
        if (pass != overworld || most < 2 || good.size() < 3) {
            next(pass, lv);
            return;
        }
        // a multi-block: break its clicked cell, break its farthest cell, and place it with that cell taken
        pass.after = List.copyOf(good.subList(0, 3));
        for (int i = 0; i < 3; i++) {
            Scene s = pass.after.get(i);
            BlockPos hit = hit(lv, s).getBlockPos().relative(hit(lv, s).getDirection());
            use(lv, p, u.stack, s, want);
            BlockPos far = farthest(lv, s, hit);
            if (i < 2) p.gameMode.destroyBlock(i == 0 ? hit : far);
            else {
                restore(lv, s);
                lv.setBlock(far, Blocks.STONE.defaultBlockState(), QUIET);
                use(lv, p, u.stack, s, want);
            }
        }
        pass.step = 2;
        pass.wait = SETTLE;
    }

    private static final String[] MULTI = {"brokeClickedCell", "brokeFarCell", "farCellTaken"};
    /** Items that get direction photos: more than one cell, a model outside its cell, or a block entity renderer. */
    private static final Set<Integer> BIG = new TreeSet<>();

    private static BlockPos farthest(ServerLevel lv, Scene s, BlockPos from) {
        BlockPos best = from;
        for (BlockPos p : dirty(lv, s)) if (p.distSqr(from) > best.distSqr(from)) best = p;
        return best;
    }

    private static void next(Pass pass, ServerLevel lv) {
        pass.step = 0;
        pass.index++;
        sweep(lv);
        if (pass.index % 40 == 0 || pass.index == pass.units.size()) {
            McSlimeMod.LOGGER.info("[CPLACE] {} {}/{}", pass.name, pass.index, pass.units.size());
            write("server_" + pass.name + ".json", pass.out);
        }
    }

    /** The same calls the server makes for a right click: use on the block, and use in the air when that passes. */
    private static JsonObject use(ServerLevel lv, ServerPlayer p, ItemStack proto, Scene s, Block want) {
        JsonObject r = new JsonObject();
        Vec3 was = p.position();
        float yaw = p.getYRot(), pitch = p.getXRot();
        try {
            double[] at = stand(lv, s);
            p.setPos(at[0], at[1], at[2]);
            p.setYRot((float) at[3]);
            p.setXRot((float) at[4]);
            p.setYHeadRot((float) at[3]);
            p.setShiftKeyDown(s == Scene.FLOOR_SNEAK);
            ItemStack stack = proto.copy();
            p.setItemInHand(InteractionHand.MAIN_HAND, stack);
            p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(stack));
            InteractionResult res = p.gameMode.useItemOn(p, lv, stack, InteractionHand.MAIN_HAND, hit(lv, s));
            String how = "useOn " + res.getClass().getSimpleName();
            if (!(res instanceof InteractionResult.Success) && !(res instanceof InteractionResult.Fail)) {
                res = p.gameMode.useItem(p, lv, stack, InteractionHand.MAIN_HAND);
                how += ", use " + res.getClass().getSimpleName();
            }
            r.addProperty("result", how);
        } catch (Throwable e) {
            r.addProperty("error", String.valueOf(e));
            McSlimeMod.LOGGER.error("[CPLACE] {} on {}", label(proto), s, e);
        } finally {
            p.stopUsingItem();
            p.setShiftKeyDown(false);
            p.setPos(was.x, was.y, was.z);
            p.setYRot(yaw);
            p.setXRot(pitch);
        }
        r.add("now", diff(lv, s, want));
        return r;
    }

    /** 40 random ticks on each of the block's cells (a few minutes to hours of play): how many cells still have it. */
    private static int age(ServerLevel lv, Scene s, Block want) {
        int own = 0;
        for (BlockPos p : dirty(lv, s)) {
            if (!lv.getBlockState(p).is(want)) continue;
            for (int i = 0; i < 40 && lv.getBlockState(p).is(want) && lv.getBlockState(p).isRandomlyTicking(); i++)
                lv.getBlockState(p).randomTick(lv, p, lv.getRandom());
            if (lv.getBlockState(p).is(want)) own++;
        }
        return own;
    }

    private static void sweep(ServerLevel lv) {
        List<Entity> gone = new ArrayList<>();
        for (Entity e : lv.getAllEntities()) if (!(e instanceof Player)) gone.add(e);
        gone.forEach(Entity::discard);
    }

    private static void fly(ServerPlayer p) {
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
    }

    private static void home(IntegratedServer server, ServerPlayer p) {
        ServerLevel lv = server.overworld();
        arenas(lv);
        fly(p);
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "tick rate 20");
        double[] at = stand(lv, Scene.FLOOR);
        p.teleportTo(lv, at[0], at[1], at[2], Set.of(), (float) at[3], (float) at[4], false);
    }

    // ------------------------------------------------------------------ 3. the client's own right click

    private static void clientTick(Minecraft mc, IntegratedServer server) {
        if (clientIndex < 0) {
            clientIndex = 0;
            clientStep = 0;
            mc.gui.hud.toggle();   // the stage hides it: here the hand and the hotbar icon belong in the shot
        }
        if (clientIndex >= STACKS.size()) {
            if (clientStep++ == 0) write("client.json", CLIENT);
            if (!serverDone) {
                clicksDone = true;
                phaseStart = -1;
                server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "tick rate 60"));
                return;
            }
            if (held) {
                if (tabIcons(mc, server) || iconPages(mc, server) || heldTick(mc, server)) return;
                write("held.json", HELD_OUT);
                mc.stop();
                return;
            }
            if (iconPages(mc, server) || bigTick(mc, server)) return;
            McSlimeMod.LOGGER.info("[CPLACE] done");
            write(System.getenv("MCSLIME_CPLACE_ONLY") != null && System.getenv("MCSLIME_CPLACE_ONLY").contains(":") ? "big_more.json" : "big.json", BIG_OUT);
            mc.stop();
            return;
        }
        ItemStack proto = STACKS.get(clientIndex);
        Scene s = CLIENT_SCENE.getOrDefault(clientIndex, Scene.GRASS);
        Block want = ((BlockItem) proto.getItem()).getBlock();
        switch (clientStep++) {
            case 0 -> server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                boolean ground = s.turn() || List.of(Scene.FLOOR, Scene.FLOOR_SNEAK, Scene.GRASS, Scene.FARMLAND, Scene.SAND,
                        Scene.NUTRIENT_SOIL, Scene.RAINBOW_GRASS, Scene.WALL_FOOT).contains(s);
                fly(p);
                if (ground) {   // on foot, as in play
                    p.getAbilities().flying = false;
                    p.onUpdateAbilities();
                }
                double[] at = stand(server.overworld(), s);
                p.connection.teleport(at[0], at[1], at[2], (float) at[3], (float) at[4]);
                p.setItemInHand(InteractionHand.MAIN_HAND, proto.copy());
            });
            case 4 -> {
                JsonObject o = new JsonObject();
                o.addProperty("label", label(proto));
                o.addProperty("scene", s.name());
                o.addProperty("item", label(mc.player.getMainHandItem()));
                o.addProperty("aim", mc.hitResult instanceof BlockHitResult b
                        ? b.getType() + " " + b.getDirection() + " " + mc.level.getBlockState(b.getBlockPos()) : String.valueOf(mc.hitResult));
                mc.options.keyShift.setDown(s == Scene.FLOOR_SNEAK);
                o.addProperty("eye", mc.player.getEyePosition() + " on foot " + mc.player.onGround());
                mc.options.keyUse.setDown(true);   // pressed here, let go at 16: the game's own key handling does the rest
                net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey());
                CLIENT.add(o);
            }
            case 7 -> {
                clientServerSide = null;
                server.execute(() -> clientServerSide = diff(server.overworld(), s, want));
                shot(mc, "cplace_" + String.format("%03d", clientIndex) + "_" + idOf(proto).replace("mcslime:", ""));
            }
            case 16 -> {
                JsonObject o = CLIENT.get(CLIENT.size() - 1).getAsJsonObject();
                if (clientServerSide != null) o.add("firstClick", clientServerSide);
                o.addProperty("stillHeld", mc.options.keyUse.isDown());
                mc.options.keyUse.setDown(false);
                mc.options.keyShift.setDown(false);
                o.addProperty("screen", mc.gui.screen() == null ? "" : mc.gui.screen().getClass().getSimpleName());
                if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) mc.player.closeContainer();
                else if (mc.gui.screen() != null) mc.gui.setScreen(null);
                clientServerSide = null;
                server.execute(() -> clientServerSide = diff(server.overworld(), s, want));
            }
            case 19 -> {
                JsonObject o = CLIENT.get(CLIENT.size() - 1).getAsJsonObject();
                int own = 0;
                Set<String> looks = new TreeSet<>();
                BlockPos c = centre(server.overworld(), s);
                for (int dy = 0; dy <= TALL; dy++) for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
                    BlockPos p = c.offset(dx, dy, dz);
                    BlockState st = mc.level.getBlockState(p);
                    if (st == clean(s, dx, dy, dz) || !st.is(want)) continue;
                    own++;
                    looks.add(look(mc, st, p));
                }
                o.addProperty("clientOwn", own);
                o.addProperty("looks", looks.toString());
                if (clientServerSide != null) o.add("held", clientServerSide);
            }
            case 20 -> server.execute(() -> {
                ServerLevel lv = server.overworld();
                restore(lv, s);
                sweep(lv);
                server.getPlayerList().getPlayers().getFirst().removeAllEffects();
            });
            case 21 -> {
                clientStep = 0;
                clientIndex++;
                if (clientIndex % 40 == 0) {
                    write("client.json", CLIENT);
                    McSlimeMod.LOGGER.info("[CPLACE] clicks {}/{}", clientIndex, STACKS.size());
                }
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ 4. icons, and the big ones from four sides

    private static int iconStep, bigIndex = -1, bigStep;
    private static List<Object[]> bigUnits;
    private static final JsonArray BIG_OUT = new JsonArray();
    private static final List<Scene> ON_FLOOR = List.of(Scene.TURN_S, Scene.TURN_W, Scene.TURN_N, Scene.TURN_E);
    private static final List<Scene> ON_WALL = List.of(Scene.ROOM_S, Scene.ROOM_W, Scene.ROOM_N, Scene.ROOM_E);

    private static int tabStep;

    /** The items put into the creative tab on 2026-12-22, their icons on one page (cplace_held_tab_icons.png) and whether they are in it. */
    private static boolean tabIcons(Minecraft mc, IntegratedServer server) {
        if (tabStep > 20) return false;
        List<ItemStack> ten = STACKS.stream().filter(s -> idOf(s).matches("mcslime:(labyrinth_(bounce_bloom|lamp_bloom|warp_pad|lilac_moss|lilac_moss_carpet)|"
                + "dream_soil|chiseled_labyrinth_brick|starlight_violet_leaves|scarecrow|harvester|ss_rift_seal)")).toList();
        switch (tabStep++) {
            case 0 -> server.execute(() -> {
                var box = new net.minecraft.world.SimpleContainer(54);
                int k = 0;
                for (ItemStack s : ten) if (!idOf(s).endsWith("ss_rift_seal")) box.setItem(k++, s.copy());
                server.getPlayerList().getPlayers().getFirst().openMenu(new net.minecraft.world.SimpleMenuProvider(
                        (id, inv, pl) -> net.minecraft.world.inventory.ChestMenu.sixRows(id, inv, box), net.minecraft.network.chat.Component.literal("+10")));
            });
            case 14 -> shot(mc, "cplace_held_tab_icons");
            case 16 -> {
                for (CreativeModeTab tab : CreativeModeTabs.allTabs()) for (ItemStack s : ten)
                    if (tab.getType() == CreativeModeTab.Type.CATEGORY && tab.getDisplayItems().stream().anyMatch(q -> q.is(s.getItem())))
                        McSlimeMod.LOGGER.info("[CPLACE] tab {} has {} ({})", BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab), idOf(s), s.getHoverName().getString());
                mc.player.closeContainer();
            }
            default -> { }
        }
        return true;
    }

    /** Whether something the size of a player standing in front of {@code cell} walks through it, going {@code way}. */
    static boolean walks(ServerLevel lv, BlockPos cell, Direction way) {
        var body = new net.minecraft.world.entity.decoration.ArmorStand(lv, cell.getX() + 0.5 - way.getStepX() * 1.2, cell.getY() + 0.02, cell.getZ() + 0.5 - way.getStepZ() * 1.2);
        Vec3 from = body.position();
        body.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(way.getStepX() * 2.0, 0, way.getStepZ() * 2.0));
        return body.position().distanceTo(from) > 1.95;
    }

    /** Every block item's inventory icon, 54 to a chest page (cplace_icons_N.png, order as in registry.json). */
    private static boolean iconPages(Minecraft mc, IntegratedServer server) {
        int page = iconStep / 16, local = iconStep % 16;
        if (page * 54 >= STACKS.size()) {
            if (mc.gui.screen() != null) mc.player.closeContainer();
            return false;
        }
        iconStep++;
        try {   // the game's idea of the mouse into the corner (not the real one): no tooltip over the icons
            for (String n : new String[]{"xpos", "ypos"}) {
                var f = net.minecraft.client.MouseHandler.class.getDeclaredField(n);
                f.setAccessible(true);
                f.setDouble(mc.mouseHandler, 0);
            }
        } catch (ReflectiveOperationException e) {
            McSlimeMod.LOGGER.warn("[CPLACE] the mouse stays", e);
        }
        if (local == 0) server.execute(() -> {
            var box = new net.minecraft.world.SimpleContainer(54);
            for (int i = 0; i < 54 && page * 54 + i < STACKS.size(); i++) box.setItem(i, STACKS.get(page * 54 + i).copy());
            server.getPlayerList().getPlayers().getFirst().openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (id, inv, pl) -> net.minecraft.world.inventory.ChestMenu.sixRows(id, inv, box),
                    net.minecraft.network.chat.Component.literal("icons " + page)));
        });
        if (local == 14) shot(mc, "cplace_icons_" + page);
        return true;
    }

    /** Units {item index, scenes, variant}: placed by the player in four arenas at once, then shot from the player's side. */
    private static boolean bigTick(Minecraft mc, IntegratedServer server) {
        if (bigIndex < 0) {
            bigIndex = 0;
            mc.gui.hud.toggle();
            bigUnits = new ArrayList<>();
            for (int i : BIG) {
                Scene first = CLIENT_SCENE.get(i);
                if (first == null) continue;
                List<Scene> on = FLOOR_OK.contains(i) ? ON_FLOOR : ON_WALL;
                if (idOf(STACKS.get(i)).equals("mcslime:grey_labyrinth_portal")) for (Scene s : on) bigUnits.add(new Object[]{i, List.of(s), ""});
                else bigUnits.add(new Object[]{i, on, ""});
                // the sizes the world generators give: their own field, which a hand-placed one leaves at its default
                for (int size : switch (idOf(STACKS.get(i))) {
                    case "mcslime:plort_door" -> new int[]{3, 5};
                    case "mcslime:labyrinth_windmill_hub" -> new int[]{4, 8};
                    case "mcslime:plort_statue" -> new int[]{3};
                    default -> new int[0];
                }) bigUnits.add(new Object[]{i, on, "_map" + size});
            }
        }
        if (bigIndex >= bigUnits.size()) return false;
        Object[] u = bigUnits.get(bigIndex);
        int item = (Integer) u[0];
        @SuppressWarnings("unchecked") List<Scene> on = (List<Scene>) u[1];
        ItemStack proto = STACKS.get(item);
        Block want = ((BlockItem) proto.getItem()).getBlock();
        int st = bigStep++;
        if (st == 0) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                ServerLevel lv = server.overworld();
                for (Scene s : on) {
                    use(lv, p, proto, s, want);
                    BlockPos at = hit(lv, s).getBlockPos().relative(hit(lv, s).getDirection());
                    if (!u[2].equals("")) {
                        int size = Integer.parseInt(((String) u[2]).substring(4));
                        var be = lv.getBlockEntity(at);
                        if (be instanceof com.pryuan.mcslime.block.PlortDoorBlockEntity d) d.setSize(size, size);
                        else if (be instanceof com.pryuan.mcslime.block.PlortStatueBlockEntity d) {
                            d.setScale(size);
                            lv.sendBlockUpdated(at, lv.getBlockState(at), lv.getBlockState(at), 3);
                        } else if (lv.getBlockState(at).hasProperty(com.pryuan.mcslime.block.LabyrinthWindmillHubBlock.SCALE))
                            lv.setBlock(at, lv.getBlockState(at).setValue(com.pryuan.mcslime.block.LabyrinthWindmillHubBlock.SCALE, size), 3);
                    }
                }
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            });
            return true;
        }
        if (st < 10) return true;
        int k = (st - 10) / 8, local = (st - 10) % 8;
        if (k >= on.size()) {
            if (local == 0) server.execute(() -> {
                for (Scene s : on) restore(server.overworld(), s);
                sweep(server.overworld());
            });
            if (local == 2) {
                bigStep = 0;
                bigIndex++;
                if (bigIndex % 20 == 0) write("big.json", BIG_OUT);
            }
            return true;
        }
        Scene s = on.get(k);
        ServerLevel lv = server.overworld();
        BlockPos c = centre(lv, s), at = hit(lv, s).getBlockPos().relative(hit(lv, s).getDirection());
        Direction right = s.look().getClockWise();
        if (local == 0) {
            float[] box = null;
            float[] solid = {99, 99, 99, -99, -99, -99}, outline = solid.clone();
            int own = 0, reach = 0;
            JsonArray cells = new JsonArray();
            for (int dy = 0; dy <= TALL; dy++) for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
                BlockPos p = c.offset(dx, dy, dz);
                BlockState state = mc.level.getBlockState(p);
                if (state == clean(s, dx, dy, dz)) continue;
                own++;
                BlockPos d = p.subtract(at);
                reach = Math.max(reach, Math.max(Math.abs(d.getX() * right.getStepX() + d.getZ() * right.getStepZ()), d.getY()));
                if (box == null) box = new float[]{99, 99, 99, -99, -99, -99};
                grow(mc, state, p, d.getX(), d.getY(), d.getZ(), box);
                addShape(state.getCollisionShape(mc.level, p, net.minecraft.world.phys.shapes.CollisionContext.of(mc.player)), d, solid);
                addShape(state.getShape(mc.level, p), d, outline);
                if (cells.size() < 40) cells.add(d.toShortString() + " " + state + " " + look(mc, state, p));
            }
            JsonObject o = new JsonObject();
            o.addProperty("label", label(proto) + u[2]);
            o.addProperty("scene", s.name());
            o.addProperty("cells", own);
            o.addProperty("modelBox", java.util.Arrays.toString(box));
            o.addProperty("collisionBox", java.util.Arrays.toString(solid));
            o.addProperty("outlineBox", java.util.Arrays.toString(outline));
            o.add("states", cells);
            BIG_OUT.add(o);
            // no model at all (a renderer draws it): go by the cells it takes
            float tall = idOf(proto).contains("water_") ? 17 : box == null || box[4] < 0 ? reach + 1 : Math.max(box[4], Math.max(box[3], box[5]));
            boolean mapMill = !u[2].equals("") && idOf(proto).endsWith("windmill_hub");
            double back = Math.max(mapMill ? 7 * Integer.parseInt(((String) u[2]).substring(4)) : cells.toString().contains("renderer") ? 8.5 : 5.5, Math.max(reach + 1, Math.min(tall, 12)) * 1.9 + 3);
            int side = Math.min(HALF, reach + 3);
            server.execute(() -> {
                // the scale: one vanilla block (oak planks) beside it, at the clicked cell's depth and height
                lv.setBlock(at.relative(right, side), Blocks.OAK_PLANKS.defaultBlockState(), QUIET);
                double[] from = stand(lv, s, back);
                double y = from[1] + (s.room() ? 1.0 : 1.5 + back * 0.12);
                double pitch = Math.toDegrees(Math.atan2(y + 1.62 - (at.getY() + 0.5 + Math.min(tall, 17) * 0.35), back));
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                fly(p);
                p.connection.teleport(from[0], y, from[2], (float) from[3], (float) pitch);
            });
        }
        if (local == 7) shot(mc, "cplace_big_" + String.format("%03d", item) + "_" + idOf(proto).replace("mcslime:", "") + u[2] + "_" + s.name());
        return true;
    }

    // ------------------------------------------------------------------ 5. HELD: one press, a broken cell, a long press, no room

    private static boolean held;
    private static int heldIndex, heldStep;
    private static List<Object[]> heldUnits;
    private static final JsonArray HELD_OUT = new JsonArray();
    private static volatile List<BlockPos> heldCells = List.of();
    private static volatile int heldLeft;

    /** What stands in the arena that the player's item put there. */
    private static List<BlockPos> placed(ServerLevel lv, Scene s) {
        return dirty(lv, s).stream().filter(p -> !lv.getBlockState(p).is(Blocks.SMOOTH_STONE) && !lv.getBlockState(p).is(Blocks.OAK_PLANKS)
                && !lv.getBlockState(p).is(Blocks.GOLD_BLOCK) && !lv.getBlockState(p).isAir()).toList();
    }

    /** Clean arena, the player standing on a floor three blocks from the click (for a wall, on a ledge), the item in hand. */
    private static void ready(IntegratedServer server, Scene s, ItemStack proto, BlockPos taken, boolean survival) {
        ServerLevel lv = server.overworld();
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        restore(lv, s);
        sweep(lv);
        BlockPos c = centre(lv, s);
        double[] at = stand(lv, s);
        if (s.room()) {
            Direction back = s.look().getOpposite(), side = back.getClockWise();
            for (int b = 2; b <= 5; b++) for (int k = -1; k <= 1; k++)
                lv.setBlock(c.relative(back, b).relative(side, k).above(2), Blocks.SMOOTH_STONE.defaultBlockState(), QUIET);
            at[1] = c.getY() + 3.0;
            at[4] = -Math.toDegrees(Math.atan2(c.getY() + 5.5 - (at[1] + 1.62), 3.0));
        }
        if (taken != null) lv.setBlock(taken, Blocks.GOLD_BLOCK.defaultBlockState(), QUIET);
        p.setGameMode(survival ? net.minecraft.world.level.GameType.SURVIVAL : net.minecraft.world.level.GameType.CREATIVE);
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        p.connection.teleport(at[0], at[1], at[2], (float) at[3], (float) at[4]);
        p.setItemInHand(InteractionHand.MAIN_HAND, proto.copyWithCount(1));
    }

    private static void press(Minecraft mc, boolean down) {
        mc.options.keyUse.setDown(down);
        if (down) net.minecraft.client.KeyMapping.click(mc.options.keyUse.getKey());
    }

    private static boolean heldTick(Minecraft mc, IntegratedServer server) {
        if (heldUnits == null) {
            heldUnits = new ArrayList<>();
            for (int i : BIG) {
                String id = idOf(STACKS.get(i));
                List<Scene> on = new ArrayList<>(id.matches(".*pipe(_med|_large)?") || id.contains("windmill") ? ON_WALL : ON_FLOOR);
                if (id.matches(".*pipe(_med|_large)?")) on.add(Scene.TURN_N);
                for (Scene s : on) heldUnits.add(new Object[]{i, s});
            }
        }
        if (heldIndex >= heldUnits.size()) return false;
        int item = (Integer) heldUnits.get(heldIndex)[0], st = heldStep++;
        Scene s = (Scene) heldUnits.get(heldIndex)[1];
        ItemStack proto = STACKS.get(item);
        ServerLevel lv = server.overworld();
        BlockPos at = hit(lv, s).getBlockPos().relative(hit(lv, s).getDirection());
        String name = "cplace_held_" + String.format("%03d", item) + "_" + idOf(proto).replace("mcslime:", "") + "_" + s.name();
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        switch (st) {
            case 0 -> server.execute(() -> ready(server, s, proto, null, false));
            case 8 -> {
                JsonObject o = new JsonObject();
                o.addProperty("label", label(proto));
                o.addProperty("scene", s.name());
                o.addProperty("aim", mc.hitResult instanceof BlockHitResult b && b.getBlockPos().equals(hit(lv, s).getBlockPos())
                        ? "ok " + b.getDirection() : "MISSED " + mc.hitResult);
                o.addProperty("onFoot", mc.player.onGround());
                HELD_OUT.add(o);
                press(mc, true);
            }
            case 10 -> press(mc, false);
            case 13 -> server.execute(() -> heldCells = placed(lv, s));
            case 15 -> {
                JsonObject o = HELD_OUT.get(HELD_OUT.size() - 1).getAsJsonObject();
                o.addProperty("onePress", heldCells.size());
                JsonArray cells = new JsonArray();
                float[] box = {99, 99, 99, -99, -99, -99};
                int reach = 0;
                Direction right = s.look().getClockWise();
                for (BlockPos q : heldCells) {
                    BlockPos d = q.subtract(at);
                    BlockState state = mc.level.getBlockState(q);
                    cells.add(d.toShortString() + " " + state);
                    reach = Math.max(reach, Math.max(Math.abs(d.getX() * right.getStepX() + d.getZ() * right.getStepZ()), d.getY()));
                    grow(mc, state, q, d.getX(), d.getY(), d.getZ(), box);
                }
                o.add("cells", cells);
                boolean disc = idOf(proto).contains("water_disc"), mill = disc || idOf(proto).contains("windmill"), drawn = idOf(proto).contains("harmonizer") || idOf(proto).contains("plort_door");
                float tall = disc ? 18 : Math.max(reach + 1, box[4] < 0 ? 1 : Math.min(box[4], 12));
                double back = mill ? 28 : Math.max(drawn ? 8.5 : 5.5, tall * 1.9 + 3);
                int side = Math.min(HALF, reach + 3);
                server.execute(() -> {
                    for (BlockPos q : dirty(lv, s)) if (lv.getBlockState(q).is(Blocks.SMOOTH_STONE)) lv.setBlock(q, Blocks.AIR.defaultBlockState(), QUIET);
                    lv.setBlock(at.relative(right, side), Blocks.OAK_PLANKS.defaultBlockState(), QUIET);
                    camera(p, lv, s, at, back, tall, 0);
                });
                o.addProperty("back", back);
                o.addProperty("tall", tall);
            }
            case 25 -> {
                shot(mc, name + "_front");
                JsonObject o = HELD_OUT.get(HELD_OUT.size() - 1).getAsJsonObject();
                server.execute(() -> camera(p, lv, s, at, o.get("back").getAsDouble(), o.get("tall").getAsDouble(), 35));
            }
            case 33 -> {
                shot(mc, name + "_side");
                JsonObject o = HELD_OUT.get(HELD_OUT.size() - 1).getAsJsonObject();
                server.execute(() -> o.addProperty("walkThrough", walks(lv, at, s.look())));
            }
            case 34 -> server.execute(() -> {   // one cell away: the far one of a large block, the door's own of a plort door (its parts come back)
                BlockPos gone = idOf(proto).endsWith("plort_door") ? at : heldCells.stream().max(java.util.Comparator.comparingDouble(q -> q.distSqr(at))).orElse(at);
                // brass rings: looking west or east the break is a sneaking one (one cell); looking north another ring stands beside it
                if (proto.getItem() instanceof BlockItem b && b.getBlock() instanceof com.pryuan.mcslime.block.LabyrinthBrassRingBlock ring) {
                    Direction facing = s.look().getOpposite();
                    if (s == Scene.TURN_N && ring.diameter() <= 7) com.pryuan.mcslime.block.LabyrinthBrassRingBlock.place(lv,
                            com.pryuan.mcslime.block.BrassFrameGeometry.offset(com.pryuan.mcslime.block.LabyrinthBrassRingBlock.bottomLeftFromBottomMiddle(
                                    at, facing, ring.diameter()), facing, -ring.diameter(), 0), facing, ring, Block.UPDATE_ALL);
                    p.setShiftKeyDown(s == Scene.TURN_W || s == Scene.TURN_E);
                }
                p.gameMode.destroyBlock(gone);
                p.setShiftKeyDown(false);
            });
            case 40 -> {
                shot(mc, name + "_broken");
                JsonObject o = HELD_OUT.get(HELD_OUT.size() - 1).getAsJsonObject();
                server.execute(() -> o.addProperty("walkThroughAfter", walks(lv, at, s.look())));
                server.execute(() -> heldLeft = placed(lv, s).size());
            }
            case 43 -> {
                HELD_OUT.get(HELD_OUT.size() - 1).getAsJsonObject().addProperty("leftAfterOneBroken", heldLeft);
                server.execute(() -> ready(server, s, proto, null, false));
            }
            case 51 -> press(mc, true);
            case 63 -> {
                shot(mc, name + "_long");
                press(mc, false);
            }
            case 66 -> server.execute(() -> heldLeft = placed(lv, s).size());
            case 68 -> {
                HELD_OUT.get(HELD_OUT.size() - 1).getAsJsonObject().addProperty("longPress", heldLeft);
                if (heldCells.size() < 2) heldStep = 91;
                else {
                    BlockPos taken = heldCells.stream().max(java.util.Comparator.comparingDouble(q -> q.distSqr(at))).orElseThrow();
                    server.execute(() -> ready(server, s, proto, taken, true));
                }
            }
            case 76 -> press(mc, true);
            case 86 -> {
                shot(mc, name + "_noroom");
                press(mc, false);
            }
            case 88 -> server.execute(() -> heldLeft = placed(lv, s).size() * 100 + p.getMainHandItem().getCount());
            case 90 -> {
                JsonObject o = HELD_OUT.get(HELD_OUT.size() - 1).getAsJsonObject();
                o.addProperty("noRoomCells", heldLeft / 100);
                o.addProperty("noRoomItemsKept", heldLeft % 100);
            }
            case 91 -> server.execute(() -> {
                p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                restore(lv, s);
                sweep(lv);
            });
            case 93 -> {
                heldStep = 0;
                heldIndex++;
                write("held.json", HELD_OUT);
            }
            default -> { }
        }
        return true;
    }

    /** Flies the player to where the direction photos are taken from, {@code turn} degrees round to the right. */
    private static void camera(ServerPlayer p, ServerLevel lv, Scene s, BlockPos at, double back, double tall, double turn) {
        fly(p);
        double yaw = s.yaw() - turn, rad = Math.toRadians(yaw), y = at.getY() + (s.room() ? 0.5 : 1.5) + back * 0.12;
        double pitch = Math.toDegrees(Math.atan2(y + 1.62 - (at.getY() + 0.5 + Math.min(tall, 17) * 0.35), back));
        p.connection.teleport(at.getX() + 0.5 + Math.sin(rad) * back, y, at.getZ() + 0.5 - Math.cos(rad) * back, (float) yaw, (float) pitch);
    }

    private static void addShape(net.minecraft.world.phys.shapes.VoxelShape shape, BlockPos d, float[] box) {
        if (shape.isEmpty()) return;
        var b = shape.bounds().move(d);
        float[] v = {(float) b.minX, (float) b.minY, (float) b.minZ, (float) b.maxX, (float) b.maxY, (float) b.maxZ};
        for (int i = 0; i < 3; i++) {
            box[i] = Math.min(box[i], v[i]);
            box[i + 3] = Math.max(box[i + 3], v[i + 3]);
        }
    }

    private static void shot(Minecraft mc, String name) {
        shots++;
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> { });
    }

    private static void write(String name, com.google.gson.JsonElement json) {
        try {
            Files.writeString(OUT.resolve(name), new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(json));
        } catch (Exception e) {
            McSlimeMod.LOGGER.error("[CPLACE] could not write {}", name, e);
        }
    }
}
