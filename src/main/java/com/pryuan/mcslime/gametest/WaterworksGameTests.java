package com.pryuan.mcslime.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Waterworks buildings (scripts/sr2/ww_*_70.py) as the game reads them: every block and block state in each structure file is known
 * (a file with an unknown one still loads, with air in its place), and the list of mechanisms beside it fits the building.
 */
final class WaterworksGameTests {
    private WaterworksGameTests() {}

    /** One building: how many mechanisms, falls and pools its list has, and how many of the mechanisms have a cell and a block of this mod. */
    private record Building(String name, int mechs, int placed, int falls, int pools) {}

    private static final List<Building> BUILDINGS = List.of(new Building("ww_corridor", 10, 4, 0, 9),
            new Building("ww_strand", 8, 5, 7, 2), new Building("ww_courtyard", 12, 8, 6, 9));

    /** Mechanisms are put in by the map, not by the file. */
    private static final Set<String> LEFT_OUT = Set.of("unstable_wall", "labyrinth_geyser", "labyrinth_geyser_small", "labyrinth_copper_gate", "portal_switch", "portal_switch_top",
            "shadow_plort_collector", "harmonizer_blue", "plort_door", "plort_statue", "labyrinth_water_gate", "labyrinth_prism_curtain");

    private static final Pattern BLOCK = Pattern.compile("(mcslime:[a-z0-9_]+)(?:\\[([^\\]]*)\\])?");

    static void buildingsReadBack(GameTestHelper helper) {
        ResourceManager files = helper.getLevel().getServer().getResourceManager();
        List<String> wrong = new ArrayList<>();
        for (Building b : BUILDINGS) {
            try {
                check(helper, files, b, wrong);
            } catch (IOException e) {
                wrong.add(b.name + " cannot be read: " + e);
            }
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " things wrong: " + String.join("; ", wrong.subList(0, Math.min(8, wrong.size()))));
        helper.succeed();
    }

    private static void check(GameTestHelper helper, ResourceManager files, Building b, List<String> wrong) throws IOException {
        CompoundTag file;
        try (var in = files.getResourceOrThrow(McSlimeMod.id("structure/sr2_bld/" + b.name + ".nbt")).open()) {
            file = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        }
        JsonObject list;
        try (var in = new InputStreamReader(files.getResourceOrThrow(McSlimeMod.id("structure/sr2_bld/" + b.name + "_mechs.json")).open(), StandardCharsets.UTF_8)) {
            list = JsonParser.parseReader(in).getAsJsonObject();
        }

        // the blocks: known ones, with states that say what the file says
        ListTag palette = file.getListOrEmpty("palette");
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag entry = palette.getCompoundOrEmpty(i);
            String name = entry.getStringOr("Name", ""), props = String.join(",", entry.getCompoundOrEmpty("Properties").keySet().stream()
                    .map(k -> k + "=" + entry.getCompoundOrEmpty("Properties").getStringOr(k, "")).toList());
            String bad = problem(name, props);
            if (bad != null) wrong.add(b.name + ": " + bad);
            if (LEFT_OUT.contains(name.replace("mcslime:", ""))) wrong.add(b.name + " holds a mechanism of its own: " + name);
        }

        // the cells as the game's own template has them, brought up from the file's older data version
        StructureTemplate template = helper.getLevel().getServer().getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/" + b.name)).orElseThrow(() -> new IOException("no template"));
        CompoundTag loaded = template.save(new CompoundTag());
        ListTag kinds = loaded.getListOrEmpty("palette"), blocks = loaded.getListOrEmpty("blocks");
        BlockState[] states = new BlockState[kinds.size()];
        for (int i = 0; i < states.length; i++) states[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, kinds.getCompoundOrEmpty(i));
        Map<BlockPos, BlockState> cells = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag c = blocks.getCompoundOrEmpty(i);
            ListTag at = c.getListOrEmpty("pos");
            BlockState s = states[c.getIntOr("state", 0)];
            if (!s.isAir()) cells.put(new BlockPos(at.getIntOr(0, -1), at.getIntOr(1, -1), at.getIntOr(2, -1)), s);
        }

        // no block was lost on the way in, and the list agrees on the size
        if (cells.isEmpty() || cells.size() != file.getListOrEmpty("blocks").size()) wrong.add(b.name + ": " + cells.size() + " blocks read of " + file.getListOrEmpty("blocks").size());
        Vec3i size = template.getSize();
        if (!size.equals(cell(list.getAsJsonArray("size")))) wrong.add(b.name + " is " + size + ", its list says " + list.get("size"));
        BlockPos origin = cell(list.getAsJsonArray("origin_mod_y100"));

        // the mechanisms: as many as were planned, blocks that exist, in cells the building leaves free
        int placed = 0;
        JsonArray mechs = list.getAsJsonArray("mechs");
        for (JsonElement e : mechs) {
            JsonObject m = e.getAsJsonObject();
            Matcher block = m.has("block") ? BLOCK.matcher(m.get("block").getAsString()) : null;
            boolean named = block != null && block.find();
            String kind = b.name + " " + m.get("kind").getAsString();
            if (named) {
                String bad = problem(block.group(1), block.group(2) == null ? "" : block.group(2));
                if (bad != null) wrong.add(kind + ": " + bad);
            }
            if (m.get("mod").isJsonNull()) continue;
            BlockPos at = cell(m.getAsJsonArray("struct"));
            if (!at.offset(origin).equals(cell(m.getAsJsonArray("mod")))) wrong.add(kind + ": struct and mod are two places");
            if (at.getX() < 0 || at.getY() < 0 || at.getZ() < 0 || at.getX() >= size.getX() || at.getY() >= size.getY() || at.getZ() >= size.getZ()) wrong.add(kind + " is outside the building");
            if (!named) continue;
            placed++;
            int wide = switch (block.group(1)) { case "mcslime:labyrinth_geyser" -> 2; case "mcslime:labyrinth_geyser_small" -> 1; default -> 0; };
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-wide, 0, -wide), at.offset(wide, 0, wide)))
                if (cells.containsKey(p)) wrong.add(kind + ": " + cells.get(p) + " is in its way at " + p.toShortString());
            if (!m.has("cells_mod")) continue;
            Set<BlockPos> all = new HashSet<>();
            for (JsonElement c : m.getAsJsonArray("cells_mod")) all.add(cell(c.getAsJsonArray()).subtract(origin));
            for (BlockPos p : all) if (cells.containsKey(p)) wrong.add(kind + ": " + cells.get(p) + " is in its way at " + p.toShortString());
            if (!all.contains(at)) wrong.add(kind + ": its place is none of its cells");
            // LabyrinthLayoutTest's rule for a wall on the map
            if (block.group(1).equals("mcslime:unstable_wall") && (all.size() < 13 || all.size() > 64)) wrong.add(kind + " has " + all.size() + " cells, 13 to 64 are allowed");
        }
        JsonArray falls = list.has("falls") ? list.getAsJsonArray("falls") : new JsonArray(), pools = list.getAsJsonArray("pools");
        if (mechs.size() != b.mechs || placed != b.placed || falls.size() != b.falls || pools.size() != b.pools)
            wrong.add(b.name + " lists " + mechs.size() + " mechanisms (" + placed + " with a place), " + falls.size() + " falls, " + pools.size() + " pools");
        for (JsonElement f : falls) for (JsonElement column : f.getAsJsonObject().getAsJsonArray("columns_mod")) {
            JsonArray c = column.getAsJsonArray();
            for (int y = c.get(2).getAsInt(); y <= c.get(3).getAsInt(); y++) {
                BlockPos p = new BlockPos(c.get(0).getAsInt(), y, c.get(1).getAsInt()).subtract(origin);
                if (cells.containsKey(p)) wrong.add(b.name + " " + f.getAsJsonObject().get("name").getAsString() + ": " + cells.get(p) + " is in its way at " + p.toShortString());
            }
        }

        // water stands in the listed pools and nowhere else
        Set<BlockPos> wet = new HashSet<>();
        for (JsonElement pool : pools) for (JsonElement c : pool.getAsJsonObject().getAsJsonArray("cells_mod")) wet.add(cell(c.getAsJsonArray()).subtract(origin));
        for (var c : cells.entrySet())
            if (c.getValue().getFluidState().isEmpty() == wet.contains(c.getKey())) wrong.add(b.name + ": " + c.getValue() + " at " + c.getKey().toShortString() + " and the list of pools differ");
        McSlimeMod.LOGGER.info("[Waterworks] {}: {} blocks, {} kinds of state, {} mechanisms ({} with a place), {} wet cells", b.name, cells.size(), states.length, mechs.size(), placed, wet.size());
    }

    private static BlockPos cell(JsonArray a) { return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()); }

    /** What is wrong with a block and its "key=value,..." properties, or null. */
    private static String problem(String name, String props) {
        Identifier id = Identifier.tryParse(name);
        if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) return "no block " + name;
        Block block = BuiltInRegistries.BLOCK.getValue(id);
        List<String> unknown = new ArrayList<>();
        for (String one : props.split(",")) {
            if (one.isBlank()) continue;
            String[] kv = one.split("=", 2);
            Property<?> p = block.getStateDefinition().getProperty(kv[0].trim());
            if (p == null || kv.length < 2 || p.getValue(kv[1].trim()).isEmpty()) unknown.add(one);
        }
        return unknown.isEmpty() ? null : name + " has no " + String.join(", ", unknown);
    }
}
