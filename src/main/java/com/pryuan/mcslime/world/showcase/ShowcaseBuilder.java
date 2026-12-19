package com.pryuan.mcslime.world.showcase;

import com.mojang.serialization.MapCodec;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.FruitTreeSaplingBlock;
import com.pryuan.mcslime.block.SlimeCropBlock;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import com.pryuan.mcslime.world.archkit.ArchKit;
import com.pryuan.mcslime.world.archkit.ArchSink;
import com.pryuan.mcslime.world.showcase.ShowcaseLayout.Box;
import com.pryuan.mcslime.world.showcase.ShowcaseLayout.Lot;
import com.pryuan.mcslime.world.terrain.Mat;
import com.pryuan.mcslime.world.terrain.Sculpt;
import com.pryuan.mcslime.world.terrain.TerrainKitBuilder;
import com.pryuan.mcslime.world.terrain.TerrainKits;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * {@code /mcslime showcase}: builds a test showcase around the player, a plaza with one section per direction (see
 * {@link ShowcaseLayout}): every slime species in its own glass pen (with its Largo and Gordo), the fruit trees, wild
 * nodes and nests, every plant block, a farm with each crop at four ages and samples of the real zone kits, every
 * block of the mod with a sign, every building template and arch-kit piece, and a teleport hub with one pad per
 * zone, story structure, waypoint and Grey Labyrinth spot.
 *
 * <p>The work runs as a queue of small steps, a time budget per server tick, so the server keeps ticking. Building
 * again over the same spot flattens the sections and removes the old showcase entities first, so it rebuilds clean.
 *
 * <p>Display mobs are tagged {@link #TAG}, persistent and NoAI (Boom cannot blow the showcase up, Quantum cannot
 * leave its pen, largos cannot eat into Tarrs); {@code /mcslime showcase ai on} wakes them up to watch their traits.
 * Story templates are placed with their link, gate and flag ids prefixed ({@link ScrubIds}), so a showcase copy never
 * becomes the anchor of a real portal or unlocks real progression.
 */
public final class ShowcaseBuilder {
    private ShowcaseBuilder() {}

    /** Entity tag of every mob the showcase spawns. */
    public static final String TAG = "mcslime_showcase";
    /** Nanoseconds of building per server tick. */
    private static final long BUDGET_NANOS = 25_000_000L;
    /** How high above the floor the flattening clears. */
    private static final int CLEAR_UP = 40;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static @Nullable Job job;
    private static boolean listening;

    /** Counts for the final report. */
    static final class Report {
        int species, largos, gordos, otherMobs, trees, nodesNests, plants, crops, cropStages, kitSamples,
                blocksPlaced, structures, archPieces, destinations, signs;
        final List<String> notPlaced = new ArrayList<>(), structureFails = new ArrayList<>(), notes = new ArrayList<>();
    }

    /** One queued piece of work; returns false to be run again next tick (a wait). */
    private record Step(String what, Predicate<ServerLevel> run) {}

    private static final class Job {
        final MinecraftServer server;
        final ResourceKey<Level> dim;
        final UUID player;
        final BlockPos o;
        final ArrayDeque<Step> steps = new ArrayDeque<>();
        final Report report = new Report();
        final List<Box> boxes = new ArrayList<>();
        int total, done, lastTenth = -1;
        long started;

        Job(MinecraftServer server, ResourceKey<Level> dim, UUID player, BlockPos o) {
            this.server = server;
            this.dim = dim;
            this.player = player;
            this.o = o;
        }

        void add(String what, Predicate<ServerLevel> run) { steps.add(new Step(what, run)); }

        void addRun(String what, java.util.function.Consumer<ServerLevel> run) {
            steps.add(new Step(what, l -> { run.accept(l); return true; }));
        }
    }

    public static boolean isBuilding() { return job != null; }

    // ================================================================== start

    /** Plans the showcase around {@code player} and starts building it over the next ticks. */
    public static void start(ServerPlayer player) {
        if (job != null) {
            player.sendSystemMessage(Component.literal("A showcase is already being built (" + job.done + "/" + job.total + ").").withStyle(ChatFormatting.RED));
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        int y = player.getBlockY();
        if (level.dimension() == Level.OVERWORLD) y = Math.max(y, level.getSeaLevel() + 1);   // never below the sea: no flooding
        y = Math.max(level.getMinY() + 8, Math.min(y, level.getMaxY() - CLEAR_UP - 40));
        BlockPos o = new BlockPos(player.getBlockX(), y, player.getBlockZ());
        Job j = new Job(level.getServer(), level.dimension(), player.getUUID(), o);
        plan(j, level);
        j.total = j.steps.size();
        j.started = System.currentTimeMillis();
        job = j;
        if (!listening) {
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, ShowcaseBuilder::onServerTick);
            listening = true;
        }
        ProgressionSavedData.get(level).recordAnchor(ShowcaseTeleports.HOME_ANCHOR, GlobalPos.of(level.dimension(), o.offset(0, 0, 4)));
        player.sendSystemMessage(Component.literal("Building the mcslime showcase at " + o.getX() + ", " + o.getY() + ", " + o.getZ()
                + " (" + j.total + " steps; the server keeps running, progress below).").withStyle(ChatFormatting.YELLOW));
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        Job j = job;
        if (j == null) return;
        if (j.server != event.getServer()) {   // a job left over from a world that was closed
            job = null;
            return;
        }
        ServerLevel level = j.server.getLevel(j.dim);
        if (level == null) {
            job = null;
            return;
        }
        long t0 = System.nanoTime();
        while (!j.steps.isEmpty() && System.nanoTime() - t0 < BUDGET_NANOS) {
            Step s = j.steps.peekFirst();
            boolean finished;
            try {
                finished = s.run().test(level);
            } catch (RuntimeException e) {
                McSlimeMod.LOGGER.warn("showcase step '{}' failed", s.what(), e);
                j.report.notes.add("step failed: " + s.what() + " (" + e.getClass().getSimpleName() + ")");
                finished = true;
            }
            if (!finished) break;
            j.steps.pollFirst();
            j.done++;
        }
        int tenth = j.total == 0 ? 10 : j.done * 10 / j.total;
        if (tenth != j.lastTenth) {
            j.lastTenth = tenth;
            ServerPlayer p = j.server.getPlayerList().getPlayer(j.player);
            if (p != null) p.sendOverlayMessage(Component.literal("mcslime showcase: " + tenth * 10 + "% (" + j.done + "/" + j.total + ")"));
        }
        if (j.steps.isEmpty()) job = null;
    }

    // ================================================================== planning

    private static void plan(Job j, ServerLevel level) {
        BlockPos o = j.o;
        // what goes in
        List<SlimeSpecies> species = List.of(SlimeSpecies.values());
        int pens = species.size() + 2;   // + the Tarr, + the chickens
        List<Block> modBlocks = new ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (McSlimeMod.MODID.equals(BuiltInRegistries.BLOCK.getKey(b).getNamespace())) modBlocks.add(b);
        }
        List<Block> plants = modBlocks.stream().filter(ShowcaseBuilder::isPlant).toList();
        List<Block> saplings = modBlocks.stream().filter(b -> b instanceof FruitTreeSaplingBlock).toList();
        List<Block> crops = modBlocks.stream().filter(b -> b instanceof SlimeCropBlock).toList();
        List<ShowcaseTeleports.Dest> dests = ShowcaseTeleports.all(level.getServer());
        List<List<ShowcaseTeleports.Dest>> hubRows = hubRows(dests);
        List<LotSpec> lots = lotSpecs(level, o.getY());
        List<Lot> packed = ShowcaseLayout.packLots(lots.stream().map(l -> new int[]{l.w, l.d}).toList());

        Box plaza = ShowcaseLayout.PLAZA, slimes = ShowcaseLayout.slimes(pens), nature = ShowcaseLayout.nature(),
                hub = ShowcaseLayout.hub(hubRows.size() + 1), gallery = ShowcaseLayout.gallery(hubRows.size() + 1, modBlocks.size()),
                buildings = ShowcaseLayout.buildings(packed);
        j.boxes.add(plaza);
        j.boxes.addAll(ShowcaseLayout.paths());
        j.boxes.add(slimes);
        j.boxes.add(nature);
        j.boxes.add(hub);
        j.boxes.add(gallery);
        j.boxes.add(buildings);

        // 1. clear old showcase mobs, flatten every section, then clear again once the chunks' entities have loaded
        j.addRun("remove old showcase mobs", l -> sweepEntities(j, l));
        for (Box b : j.boxes) flattenSteps(j, b, floorFor(b));
        final long[] waitUntil = {0};
        j.add("wait for entities", l -> {
            if (waitUntil[0] == 0) waitUntil[0] = l.getGameTime() + 40;
            return l.getGameTime() >= waitUntil[0];
        });
        j.addRun("remove leftover mobs", l -> sweepEntities(j, l));

        // 2. plaza with the map board
        j.addRun("plaza", l -> buildPlaza(j, l, slimes, nature, hub, gallery, buildings));
        // 3. slimes
        for (int i = 0; i < species.size(); i++) {
            int idx = i;
            j.addRun("pen " + species.get(i).getId(), l -> speciesPen(j, l, idx, species.get(idx)));
        }
        j.addRun("pen tarr", l -> tarrPen(j, l, species.size()));
        j.addRun("pen chickens", l -> chickenPen(j, l, species.size() + 1));
        j.addRun("slime label", l -> sectionSign(j, l, new BlockPos(o.getX(), o.getY(), o.getZ() - ShowcaseLayout.PLAZA_R - 2), 0,
                "SLIME PENS", species.size() + " species", "+Largo +Gordo", "+Tarr, chickens"));
        // 4. nature
        for (int i = 0; i < saplings.size(); i++) {
            int idx = i;
            j.addRun("tree", l -> fruitTree(j, l, idx, (FruitTreeSaplingBlock) saplings.get(idx)));
        }
        List<Holder.Reference<Feature>> wild = level.registryAccess().lookupOrThrow(Registries.FEATURE).listElements()
                .filter(h -> h.key().identifier().getNamespace().equals(McSlimeMod.MODID))
                .filter(h -> h.key().identifier().getPath().startsWith("wild_node_") || h.key().identifier().getPath().startsWith("chicken_nest_"))
                .sorted(Comparator.comparing(h -> h.key().identifier().getPath()))
                .toList();
        for (int i = 0; i < wild.size(); i++) {
            int idx = i;
            j.addRun("wild feature", l -> wildFeature(j, l, idx, wild.get(idx)));
        }
        for (int i = 0; i < plants.size(); i += 12) {
            int from = i;
            j.addRun("plants", l -> {
                for (int k = from; k < Math.min(from + 12, plants.size()); k++) plantCell(j, l, k, plants.get(k));
            });
        }
        for (int i = 0; i < crops.size(); i++) {
            int idx = i;
            j.addRun("crop", l -> cropStrip(j, l, idx, (SlimeCropBlock) crops.get(idx)));
        }
        TerrainKits.Zone[] kitZones = {TerrainKits.Zone.RAINBOW_FIELDS, TerrainKits.Zone.EMBER_VALLEY,
                TerrainKits.Zone.STARLIGHT_STRAND, TerrainKits.Zone.POWDERFALL_BLUFFS};
        for (int k = 0; k < kitZones.length; k++) {
            int idx = k;
            j.addRun("zone sample " + kitZones[k].id(), l -> kitSample(j, l, idx, kitZones[idx]));
        }
        j.addRun("nature label", l -> sectionSign(j, l, new BlockPos(o.getX() + ShowcaseLayout.NATURE_X0 - 2, o.getY(), o.getZ() + 2), 4,
                "NATURE & FARM", saplings.size() + " fruit trees", plants.size() + " plant blocks", crops.size() + " crops, 4 zones"));
        // 5. teleport hub
        for (int r = 0; r < hubRows.size(); r++) {
            List<ShowcaseTeleports.Dest> row = hubRows.get(r);
            for (int c = 0; c < row.size(); c++) {
                int rr = r, cc = c;
                j.addRun("pad", l -> hubPad(j, l, rr, cc, row.get(cc)));
            }
            int rr = r;
            j.addRun("hub row label", l -> sectionSign(j, l,
                    new BlockPos(o.getX() + ShowcaseLayout.HUB_X1 - 1, o.getY(), o.getZ() + ShowcaseLayout.hubPadZ(rr)), 4,
                    "TELEPORTS", row.get(0).row(), "step on a plate", "or click a sign"));
        }
        j.addRun("home pad", l -> hubPad(j, l, hubRows.size(), 0, new ShowcaseTeleports.Dest("home", "Home",
                Component.literal("Showcase plaza"), List.of("back here from", "anywhere:", "/mcslime showcase home"))));
        // 6. block gallery
        int hubRowCount = hubRows.size() + 1;
        for (int i = 0; i < modBlocks.size(); i += 10) {
            int from = i;
            j.addRun("gallery", l -> {
                for (int k = from; k < Math.min(from + 10, modBlocks.size()); k++) galleryCell(j, l, hubRowCount, k, modBlocks.get(k));
            });
        }
        j.addRun("gallery label", l -> {
            int[] c0 = ShowcaseLayout.galleryCell(hubRowCount, 0);
            sectionSign(j, l, new BlockPos(o.getX() + c0[0] + 2, o.getY(), o.getZ() + c0[1] - 3), 8,
                    "BLOCK GALLERY", modBlocks.size() + " mod blocks", "registry order", "id under each");
        });
        // 7. buildings
        for (int i = 0; i < lots.size(); i++) {
            int idx = i;
            j.addRun("building " + lots.get(i).title, l -> buildLot(j, l, lots.get(idx), packed.get(idx)));
        }
        j.addRun("buildings label", l -> sectionSign(j, l, new BlockPos(o.getX() + 2, o.getY(), o.getZ() + ShowcaseLayout.BUILD_Z0 - 2), 0,
                "BUILDINGS", lots.size() + " lots", "story, shrines,", "ruins, labyrinth"));
        // 8. done
        j.addRun("report", l -> finish(j, l, slimes, nature, hub, gallery, buildings));
    }

    // ================================================================== flattening

    private static BlockState floorFor(Box b) {
        return switch (b.name()) {
            case "plaza" -> Blocks.POLISHED_ANDESITE.defaultBlockState();
            case "path_east", "path_west", "path_south" -> Blocks.STONE_BRICKS.defaultBlockState();
            case "hub" -> Blocks.POLISHED_DEEPSLATE.defaultBlockState();
            case "gallery" -> Blocks.SMOOTH_STONE.defaultBlockState();
            default -> Blocks.GRASS_BLOCK.defaultBlockState();
        };
    }

    /** One step per 16 x 16 piece of the box: fill the ground under the floor, lay the floor, clear above it. */
    private static void flattenSteps(Job j, Box b, BlockState floor) {
        int ax = j.o.getX() + b.x0(), bx = j.o.getX() + b.x1(), az = j.o.getZ() + b.z0(), bz = j.o.getZ() + b.z1();
        for (int cx = ax >> 4; cx <= bx >> 4; cx++)
            for (int cz = az >> 4; cz <= bz >> 4; cz++) {
                int x0 = Math.max(ax, cx << 4), x1 = Math.min(bx, (cx << 4) + 15);
                int z0 = Math.max(az, cz << 4), z1 = Math.min(bz, (cz << 4) + 15);
                j.addRun("flatten " + b.name(), l -> flatten(l, x0, z0, x1, z1, j.o.getY(), floor, CLEAR_UP));
            }
    }

    private static void flatten(ServerLevel l, int x0, int z0, int x1, int z1, int oy, BlockState floor, int up) {
        BlockState stone = Blocks.STONE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                for (int y = oy - 4; y <= oy - 2; y++) {
                    p.set(x, y, z);
                    BlockState st = l.getBlockState(p);
                    if (st.isAir() || st.canBeReplaced() || !st.getFluidState().isEmpty()) l.setBlock(p, stone, FLAGS);
                }
                p.set(x, oy - 1, z);
                if (l.getBlockState(p) != floor) l.setBlock(p, floor, FLAGS);
                int top = Math.min(oy + up, l.getMaxY());
                for (int y = oy; y <= top; y++) {
                    p.set(x, y, z);
                    if (!l.getBlockState(p).isAir()) l.setBlock(p, air, FLAGS);
                }
            }
        AABB box = new AABB(x0, oy - 6, z0, x1 + 1, oy + up + 1, z1 + 1);
        for (Entity e : l.getEntities((Entity) null, box, e -> !(e instanceof Player))) e.discard();
    }

    /** Removes every tagged showcase mob anywhere loaded, and anything but players in the section boxes. */
    private static void sweepEntities(Job j, ServerLevel l) {
        for (ServerLevel any : j.server.getAllLevels()) {
            List<Entity> tagged = new ArrayList<>();
            for (Entity e : any.getAllEntities()) if (e.entityTags().contains(TAG)) tagged.add(e);
            tagged.forEach(Entity::discard);
        }
        for (Box b : j.boxes) {
            AABB box = new AABB(j.o.getX() + b.x0(), j.o.getY() - 6, j.o.getZ() + b.z0(),
                    j.o.getX() + b.x1() + 1, j.o.getY() + CLEAR_UP + 40, j.o.getZ() + b.z1() + 1);
            for (Entity e : l.getEntities((Entity) null, box, e -> !(e instanceof Player))) e.discard();
        }
    }

    // ================================================================== small helpers

    private static void set(ServerLevel l, BlockPos p, BlockState st) {
        l.setBlock(p, st, FLAGS);
    }

    private static BlockPos at(Job j, int dx, int dy, int dz) {
        return j.o.offset(dx, dy, dz);
    }

    /** A standing sign (rotation 0 faces south, 4 west, 8 north, 12 east) with the same waxed text on both sides. */
    static void sign(Job j, ServerLevel l, BlockPos p, int rotation, List<Component> lines, @Nullable String command, DyeColor color) {
        set(l, p, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation & 15));
        writeSign(l, p, lines, command, color);
        j.report.signs++;
    }

    static void wallSign(Job j, ServerLevel l, BlockPos p, Direction facing, List<Component> lines, DyeColor color) {
        set(l, p, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing));
        writeSign(l, p, lines, null, color);
        j.report.signs++;
    }

    private static void writeSign(ServerLevel l, BlockPos p, List<Component> lines, @Nullable String command, DyeColor color) {
        if (!(l.getBlockEntity(p) instanceof SignBlockEntity be)) return;
        SignText.Mutable t = SignText.EMPTY.asMutable().setColor(color).setTextGlowing(true);
        for (int i = 0; i < Math.min(4, lines.size()); i++) {
            Component c = lines.get(i);
            if (i == 0 && command != null) {
                c = c.copy().withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand(command)));
            }
            t.setLine(i, c);
        }
        SignText text = t.asImmutable();
        be.setText(text, SignTextSlot.FRONT);
        be.setText(text, SignTextSlot.BACK);
        be.setWaxed(true);
        be.setChanged();
    }

    private static List<Component> lit(String... lines) {
        List<Component> out = new ArrayList<>();
        for (String s : lines) out.add(Component.literal(s));
        return out;
    }

    private static void sectionSign(Job j, ServerLevel l, BlockPos p, int rotation, String... lines) {
        set(l, p.below(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        sign(j, l, p, rotation, lit(lines), null, DyeColor.YELLOW);
    }

    private static String id(Block b) {
        return BuiltInRegistries.BLOCK.getKey(b).getPath();
    }

    private static <T extends Entity> @Nullable T spawn(ServerLevel l, EntityType<T> type, double x, double y, double z, float yaw) {
        T e = type.create(l, EntitySpawnReason.COMMAND);
        if (e == null) return null;
        e.snapTo(x, y, z, yaw, 0.0F);
        e.addTag(TAG);
        if (e instanceof Mob m) {
            m.setNoAi(true);
            m.setPersistenceRequired();
            m.setYHeadRot(yaw);
            m.setYBodyRot(yaw);
        }
        return e;
    }

    // ================================================================== plaza

    private static void buildPlaza(Job j, ServerLevel l, Box slimes, Box nature, Box hub, Box gallery, Box buildings) {
        int r = ShowcaseLayout.PLAZA_R;
        // a ring of chiseled bricks and four lamps
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                if (Math.max(Math.abs(dx), Math.abs(dz)) == r - 1)
                    set(l, at(j, dx, -1, dz), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        for (int[] c : new int[][]{{-r + 2, -r + 2}, {r - 2, -r + 2}, {-r + 2, r - 2}, {r - 2, r - 2}}) {
            set(l, at(j, c[0], 0, c[1]), Blocks.ANDESITE_WALL.defaultBlockState());
            set(l, at(j, c[0], 1, c[1]), Blocks.LANTERN.defaultBlockState());
        }
        // the map board: a 7 x 4 wall north of the stand point, two rows of signs on its south face
        for (int dx = -3; dx <= 3; dx++)
            for (int dy = 0; dy <= 3; dy++) set(l, at(j, dx, dy, -6), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        BlockPos o = j.o;
        String[][] top = {
                {"MCSLIME", "SHOWCASE", "stand here,", "look around"},
                {"NORTH (-Z)", "Slime pens", "Largo + Gordo", "ai on/off cmd"},
                {"EAST (+X)", "Nature, farm", "trees, plants,", "zone samples"},
                {"SOUTH (+Z)", "Buildings", "story, shrines,", "ruins, labyrinth"},
                {"WEST (-X)", "Teleport hub", "then the", "block gallery"},
        };
        String[][] bottom = {
                {"commands:", "/mcslime", "showcase home", "showcase ai on"},
                xz("pens", o, slimes),
                xz("nature", o, nature),
                xz("buildings", o, buildings),
                {"hub " + (o.getX() + hub.x0()) + ".." + (o.getX() + hub.x1()), "gallery x " + (o.getX() + gallery.x0()),
                        ".." + (o.getX() + gallery.x1()), "z " + (o.getZ() + gallery.z0()) + ".." + (o.getZ() + gallery.z1())},
        };
        for (int i = 0; i < 5; i++) {
            wallSign(j, l, at(j, i - 2, 2, -5), Direction.SOUTH, lit(top[i]), DyeColor.YELLOW);
            wallSign(j, l, at(j, i - 2, 1, -5), Direction.SOUTH, lit(bottom[i]), DyeColor.WHITE);
        }
        // direction posts at the plaza's edges, facing the middle
        sign(j, l, at(j, 0, 0, -r + 1), 0, lit("^ NORTH ^", "Slime pens"), null, DyeColor.LIME);
        sign(j, l, at(j, r - 1, 0, 0), 4, lit("EAST >", "Nature & farm", "zone samples"), null, DyeColor.LIME);
        sign(j, l, at(j, -r + 1, 0, 0), 12, lit("< WEST", "Teleport hub,", "block gallery"), null, DyeColor.LIME);
        sign(j, l, at(j, 0, 0, r - 1), 8, lit("v SOUTH v", "Buildings"), null, DyeColor.LIME);
    }

    private static String[] xz(String name, BlockPos o, Box b) {
        return new String[]{name + ":", "x " + (o.getX() + b.x0()) + ".." + (o.getX() + b.x1()),
                "z " + (o.getZ() + b.z0()) + ".." + (o.getZ() + b.z1()), "y " + o.getY()};
    }

    // ================================================================== slimes

    /** Glass pen {@code i}: walls 5 high, glass roof with a sea lantern, grass floor, sign in the aisle south of it. */
    private static void pen(Job j, ServerLevel l, int i) {
        int x0 = ShowcaseLayout.penX0(i), front = ShowcaseLayout.penFrontZ(i), s = ShowcaseLayout.PEN_SIZE;
        BlockState glass = Blocks.GLASS.defaultBlockState();
        for (int dx = 0; dx < s; dx++)
            for (int dz = 0; dz < s; dz++) {
                boolean edge = dx == 0 || dz == 0 || dx == s - 1 || dz == s - 1;
                if (edge) for (int y = 0; y <= 4; y++) set(l, at(j, x0 + dx, y, front - dz), glass);
                set(l, at(j, x0 + dx, 5, front - dz), dx == s / 2 && dz == s / 2 ? Blocks.SEA_LANTERN.defaultBlockState() : glass);
            }
    }

    private static void speciesPen(Job j, ServerLevel l, int i, SlimeSpecies sp) {
        pen(j, l, i);
        int x0 = ShowcaseLayout.penX0(i), front = ShowcaseLayout.penFrontZ(i);
        int oy = j.o.getY();
        double bx = j.o.getX() + x0, bz = j.o.getZ() + front;
        if (sp.isWaterDependent()) {   // Puddle: a little pool under it
            for (int dx = 1; dx <= 3; dx++)
                for (int dz = 1; dz <= 3; dz++) set(l, at(j, x0 + dx, -1, front - dz), Blocks.WATER.defaultBlockState());
        }
        BaseSlimeEntity slime = spawn(l, McSlimeEntities.getSlimeType(sp), bx + 2.5, oy, bz - 1.5, 180.0F);
        if (slime != null) {
            slime.setSpecies(sp);
            l.addFreshEntity(slime);
            j.report.species++;
        }
        String largoLine = "no Largo";
        if (sp.canLargo()) {
            SlimeSpecies partner = sp == SlimeSpecies.PINK ? SlimeSpecies.TABBY : SlimeSpecies.PINK;
            LargoSlimeEntity largo = spawn(l, McSlimeEntities.LARGO_SLIME.get(), bx + 6.0, oy, bz - 2.0, 180.0F);
            if (largo != null) {
                largo.setSpecies(sp);
                largo.setSecondarySpecies(partner);
                l.addFreshEntity(largo);
                j.report.largos++;
                largoLine = "Largo +" + partner.getId();
            }
        }
        String gordoLine = "no Gordo";
        if (hasGordo(l, sp)) {
            GordoSlimeEntity gordo = spawn(l, McSlimeEntities.GORDO_SLIME.get(), bx + 4.5, oy, bz - 5.5, 180.0F);
            if (gordo != null) {
                gordo.setSpecies(sp);
                gordo.setFedGoal(GordoSlimeEntity.goalFor(sp));
                l.addFreshEntity(gordo);
                j.report.gordos++;
                gordoLine = "Gordo (back)";
            }
        }
        EntityType<BaseSlimeEntity> type = McSlimeEntities.getSlimeType(sp);
        sign(j, l, at(j, x0 + 4, 0, front + 1), 0, List.of(
                Component.translatable(type.getDescriptionId()),
                Component.literal(largoLine),
                Component.literal(gordoLine),
                Component.literal("diet " + sp.getDiet().name().toLowerCase(Locale.ROOT))), null, DyeColor.WHITE);
    }

    /** A species has a Gordo in SR2 when the mod ships its Gordo shrine. */
    private static boolean hasGordo(ServerLevel l, SlimeSpecies sp) {
        return l.getServer().getStructureTemplateManager().get(McSlimeMod.id("gordo_shrine_" + sp.getId())).isPresent();
    }

    private static void tarrPen(Job j, ServerLevel l, int i) {
        pen(j, l, i);
        int x0 = ShowcaseLayout.penX0(i), front = ShowcaseLayout.penFrontZ(i);
        var tarr = spawn(l, McSlimeEntities.TARR_SLIME.get(), j.o.getX() + x0 + 4.5, j.o.getY(), j.o.getZ() + front - 3.5, 180.0F);
        if (tarr != null) {
            l.addFreshEntity(tarr);
            j.report.otherMobs++;
        }
        sign(j, l, at(j, x0 + 4, 0, front + 1), 0, List.of(Component.translatable(McSlimeEntities.TARR_SLIME.get().getDescriptionId()),
                Component.literal("always NoAI"), Component.literal("(eats slimes)")), null, DyeColor.RED);
    }

    private static void chickenPen(Job j, ServerLevel l, int i) {
        pen(j, l, i);
        int x0 = ShowcaseLayout.penX0(i), front = ShowcaseLayout.penFrontZ(i);
        List<EntityType<?>> chickens = new ArrayList<>();
        for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
            if (!McSlimeMod.MODID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t).getNamespace())) continue;
            Entity probe = t.create(l, EntitySpawnReason.COMMAND);
            if (probe instanceof SRChickenEntity) chickens.add(t);
            if (probe != null) probe.discard();
        }
        for (int k = 0; k < chickens.size(); k++) {
            Entity c = spawn(l, chickens.get(k), j.o.getX() + x0 + 1.5 + (k % 6), j.o.getY(), j.o.getZ() + front - 1.5 - (k / 6) * 1.5, 180.0F);
            if (c != null) {
                l.addFreshEntity(c);
                j.report.otherMobs++;
            }
        }
        sign(j, l, at(j, x0 + 4, 0, front + 1), 0, lit("Chickens", chickens.size() + " kinds", "(slime food)"), null, DyeColor.WHITE);
    }

    /** {@code /mcslime showcase ai on|off}: wakes the display mobs up (Gordos and the Tarr stay still). */
    public static int setAi(MinecraftServer server, boolean on) {
        int n = 0;
        for (ServerLevel l : server.getAllLevels())
            for (Entity e : l.getAllEntities()) {
                if (!e.entityTags().contains(TAG) || !(e instanceof Mob m)) continue;
                if (e instanceof GordoSlimeEntity || e.getType() == McSlimeEntities.TARR_SLIME.get()) continue;
                m.setNoAi(!on);
                n++;
            }
        return n;
    }

    // ================================================================== nature

    private static void fruitTree(Job j, ServerLevel l, int i, FruitTreeSaplingBlock sapling) {
        int dx = ShowcaseLayout.NATURE_X0 + 4 + i * ShowcaseLayout.TREE_PITCH, dz = ShowcaseLayout.TREE_Z;
        BlockPos p = at(j, dx, 0, dz);
        set(l, p.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        set(l, p, sapling.defaultBlockState());
        sapling.growTree(l, p, RandomSource.create(31L * i + 7));
        j.report.trees++;
        sign(j, l, at(j, dx, 0, dz + 5), 0, List.of(Component.translatable(sapling.getDescriptionId()),
                Component.literal("grown fruit tree"), Component.literal(id(sapling))), null, DyeColor.WHITE);
    }

    private static void wildFeature(Job j, ServerLevel l, int i, Holder.Reference<Feature> f) {
        int dx = ShowcaseLayout.NATURE_X0 + 3 + i * ShowcaseLayout.NEST_PITCH, dz = ShowcaseLayout.NEST_Z;
        BlockPos p = at(j, dx, 0, dz);
        boolean ok = f.value().place(l, l.getChunkSource().getGenerator(), RandomSource.create(17L * i + 3), p);
        if (ok) j.report.nodesNests++;
        else j.report.notes.add("wild feature " + f.key().identifier().getPath() + " declined to place");
        String path = f.key().identifier().getPath();
        sign(j, l, at(j, dx, 0, dz + 4), 0, lit(ShowcaseTeleports.pretty(path.replace("wild_node_", "node_").replace("chicken_nest_", "nest_")),
                ok ? "placed by its" : "did not place", "worldgen feature", path.startsWith("chicken") ? "(with chickens)" : ""), null,
                ok ? DyeColor.WHITE : DyeColor.RED);
    }

    private static final String[] PLANT_WORDS = {"grass", "tuft", "flower", "shroom", "shrub", "moss", "coral", "kelp", "vine",
            "bloom", "fungus", "lily", "plant", "canopy", "wisteria", "frond", "poppy", "daisy", "bell", "anemone", "leaves",
            "_log", "sapling", "fruit", "crop", "glow_vine", "cypress", "bonsai", "palm", "spruce", "redwood", "pine"};

    static boolean isPlant(Block b) {
        String path = id(b);
        BlockState s = b.defaultBlockState();
        if (s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.FLOWERS)) return true;
        for (String w : PLANT_WORDS) if (path.contains(w)) return true;
        return false;
    }

    private static void plantCell(Job j, ServerLevel l, int k, Block b) {
        int dx = ShowcaseLayout.NATURE_X0 + 2 + (k % ShowcaseLayout.PLANT_COLS) * ShowcaseLayout.CELL_PITCH_X;
        int dz = ShowcaseLayout.PLANT_Z0 + (k / ShowcaseLayout.PLANT_COLS) * ShowcaseLayout.CELL_PITCH_Z;
        boolean ok = placeDisplay(l, at(j, dx, 0, dz), b);
        if (ok) j.report.plants++;
        blockSign(j, l, at(j, dx, 0, dz + 2), b, ok);
    }

    /** Ages 0..3 on hydrated farmland, then a wild ripe one on coarse dirt (wild crops stay ripe). */
    private static void cropStrip(Job j, ServerLevel l, int i, SlimeCropBlock crop) {
        int dx = ShowcaseLayout.NATURE_X0 + 3 + i * ShowcaseLayout.FARM_PITCH, dz0 = ShowcaseLayout.FARM_Z0;
        for (int age = 0; age <= SlimeCropBlock.MAX_AGE; age++) {
            set(l, at(j, dx, -1, dz0 + age), Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.MOISTURE, 7));
            set(l, at(j, dx + 1, -1, dz0 + age), Blocks.WATER.defaultBlockState());
            set(l, at(j, dx, 0, dz0 + age), crop.defaultBlockState().setValue(SlimeCropBlock.AGE, age));
            j.report.cropStages++;
        }
        set(l, at(j, dx, -1, dz0 + 5), Blocks.COARSE_DIRT.defaultBlockState());
        set(l, at(j, dx, 0, dz0 + 5), crop.defaultBlockState().setValue(SlimeCropBlock.AGE, SlimeCropBlock.MAX_AGE));
        j.report.crops++;
        sign(j, l, at(j, dx, 0, dz0 - 2), 8, List.of(Component.translatable(crop.getDescriptionId()),
                Component.literal("age 0,1,2,3 ->"), Component.literal("(farmland)"), Component.literal("last: wild ripe")), null, DyeColor.WHITE);
    }

    // ------------------------------------------------------------------ zone samples (the real zone kits)

    /** Centres on land in each zone of the bound archipelago (KitPropsGroundedTest's sample centres). */
    private static final Map<TerrainKits.Zone, int[][]> SAMPLE_CENTRES = Map.of(
            TerrainKits.Zone.RAINBOW_FIELDS, new int[][]{{160, 160}, {-200, -150}, {-386, -165}, {250, -200}, {-150, 250}},
            TerrainKits.Zone.EMBER_VALLEY, new int[][]{{-1000, -900}, {-860, -180}, {-1250, -1100}, {-800, -600}, {-745, -690}, {-680, 20}},
            TerrainKits.Zone.STARLIGHT_STRAND, new int[][]{{1100, 1200}, {1400, 900}, {900, 700}, {1240, 1060}},
            TerrainKits.Zone.POWDERFALL_BLUFFS, new int[][]{{0, -1450}, {150, -1800}, {-150, -1300}, {8, -1720}});

    /**
     * Copies a window of the zone's kit (the archipelago's own bound field when this is an archipelago world, else a
     * fresh field for the world seed) into the nature section: the candidate centre with the most trees, lifted so its
     * ground meets the showcase floor, feathered into it at the edges, with the real biomes painted in.
     */
    private static void kitSample(Job j, ServerLevel l, int k, TerrainKits.Zone zone) {
        boolean bound = ArchipelagoTerrain.isBound();
        TerrainKits.Field f = null;
        if (bound) {
            f = switch (zone) {
                case RAINBOW_FIELDS -> ArchipelagoTerrain.rainbow();
                case EMBER_VALLEY -> ArchipelagoTerrain.ember();
                case STARLIGHT_STRAND -> ArchipelagoTerrain.starlight();
                case POWDERFALL_BLUFFS -> ArchipelagoTerrain.powderfall();
                default -> null;
            };
        }
        int[][] cands;
        if (f != null) {
            cands = SAMPLE_CENTRES.get(zone);
        } else {
            bound = false;
            long seed = l.getSeed() ^ zone.ordinal();
            f = zone.field(seed);
            int[] fc = zone.focus(seed);
            cands = new int[][]{fc, {fc[0] + 150, fc[1]}, {fc[0] - 150, fc[1]}, {fc[0], fc[1] + 150}, {fc[0], fc[1] - 150}};
        }
        int[] best = cands[0];
        int bestScore = Integer.MIN_VALUE;
        for (int[] c : cands) {
            Sculpt s = f.sculpt(c[0] - 10, c[1] - 10, c[0] + 10, c[1] + 10, null);
            int score = 0;
            for (int x = s.x0; x <= s.x1; x++)
                for (int z = s.z0; z <= s.z1; z++)
                    for (int y = 0; y < s.height; y++) {
                        Mat m = s.get(x, y, z);
                        if (m == Mat.AIR) continue;
                        String n = m.name();
                        if (n.contains("LOG") || n.contains("LEAVES") || n.contains("WOOD") || n.contains("FROND")) score += 2;
                        else if (m == Mat.WATER || m == Mat.LAVA) score -= 1;
                    }
            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        int R = ShowcaseLayout.KIT_R, border = 8;
        int cx = best[0], cz = best[1];
        Sculpt probe = f.sculpt(cx - 1, cz - 1, cx + 1, cz + 1, null);
        int ground = groundTop(probe, cx, cz);
        int oy = j.o.getY();
        int baseY = oy - 1 - ground;
        baseY = Math.max(l.getMinY(), Math.min(baseY, l.getMaxY() - probe.height));
        final int by = baseY;
        int x0 = cx - R, x1 = cx + R, z0 = cz - R, z1 = cz + R;
        Sculpt.Feather feather = new Sculpt.Feather() {
            @Override
            public double weight(int x, int z) {
                int d = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                double t = Math.max(0, Math.min(1, d / (double) border));
                return t * t * (3 - 2 * t);
            }

            @Override
            public double worldHeight(int x, int z) {
                return oy - 1 - by + 0.5;
            }
        };
        Sculpt s = f.sculpt(x0, z0, x1, z1, feather);
        var pal = TerrainKitBuilder.palette();
        int wcx = j.o.getX() + ShowcaseLayout.kitCentreX(k), wcz = j.o.getZ() + ShowcaseLayout.kitCentreZ(k);
        int offX = wcx - cx, offZ = wcz - cz;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                for (int y = 0; y < s.height; y++) {
                    BlockState want = TerrainKitBuilder.stateAt(s, pal, x, y, z);
                    p.set(x + offX, by + y, z + offZ);
                    if (want.getBlock() instanceof com.pryuan.mcslime.block.GiantLilypadBigBlock)
                        want = com.pryuan.mcslime.block.GiantLilypadBigBlock.orient(want, p);
                    if (l.getBlockState(p) != want) l.setBlock(p, want, flags);
                }
        paintBiomes(l, zone, bound, offX, offZ, wcx - R, wcz - R, wcx + R, wcz + R, by, by + s.height);
        j.report.kitSamples++;
        sign(j, l, new BlockPos(wcx, oy, wcz - R - 2), 8, lit("ZONE SAMPLE", zone.id().replace('_', ' '),
                bound ? "real archipelago" : "kit (seeded)", "src " + cx + "," + cz), null, DyeColor.YELLOW);
        set(l, new BlockPos(wcx, oy - 1, wcz - R - 2), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
    }

    /** Highest solid, non-tree cell of a column. */
    private static int groundTop(Sculpt s, int x, int z) {
        for (int y = s.height - 1; y >= 0; y--) {
            Mat m = s.get(x, y, z);
            if (!m.solid()) continue;
            String n = m.name();
            if (n.contains("LOG") || n.contains("LEAVES") || n.contains("WOOD") || n.contains("FROND")) continue;
            return y;
        }
        return TerrainKits.BASE;
    }

    private static void paintBiomes(ServerLevel l, TerrainKits.Zone zone, boolean bound, int offX, int offZ,
                                    int ax, int az, int bx, int bz, int ay, int byTop) {
        var lookup = l.registryAccess().lookupOrThrow(Registries.BIOME);
        ResourceKey<Biome> fallbackKey = switch (zone) {
            case RAINBOW_FIELDS -> com.pryuan.mcslime.world.RainbowIslandBiomes.RAINBOW_FIELDS;
            case EMBER_VALLEY -> com.pryuan.mcslime.world.RainbowIslandBiomes.EMBER_VALLEY_BASIN;
            case STARLIGHT_STRAND -> com.pryuan.mcslime.world.RainbowIslandBiomes.STARLIGHT_STRAND_PINK;
            case POWDERFALL_BLUFFS -> com.pryuan.mcslime.world.RainbowIslandBiomes.POWDERFALL_BLUFFS;
            case GREY_LABYRINTH -> com.pryuan.mcslime.world.RainbowIslandBiomes.LABYRINTH_IMPOSSIBLE_SKY;
        };
        Optional<Holder.Reference<Biome>> fallback = lookup.get(fallbackKey);
        if (fallback.isEmpty()) return;
        List<ChunkAccess> chunks = new ArrayList<>();
        for (int chx = ax >> 4; chx <= bx >> 4; chx++)
            for (int chz = az >> 4; chz <= bz >> 4; chz++) {
                ChunkAccess chunk = l.getChunk(chx, chz, ChunkStatus.FULL, true);
                if (chunk == null) continue;
                chunk.fillBiomesFromNoise((qx, qy, qz) -> {
                    int x = QuartPos.toBlock(qx), y = QuartPos.toBlock(qy), z = QuartPos.toBlock(qz);
                    boolean in = x >= ax && x <= bx && z >= az && z <= bz && y >= ay && y <= byTop;
                    if (!in) return chunk.getNoiseBiome(qx, qy, qz);
                    if (bound) {
                        var key = ArchipelagoTopology.biomeAt(x - offX, z - offZ, false);
                        if (key.isPresent()) {
                            var h = lookup.get(key.get());
                            if (h.isPresent()) return h.get();
                        }
                    }
                    return fallback.get();
                });
                chunk.markUnsaved();
                chunks.add(chunk);
            }
        l.getChunkSource().chunkMap.resendBiomesForChunks(chunks);
    }

    // ================================================================== teleport hub

    /** Destinations in rows of {@link ShowcaseLayout#HUB_COLS}, a new row for each category. */
    static List<List<ShowcaseTeleports.Dest>> hubRows(List<ShowcaseTeleports.Dest> dests) {
        List<List<ShowcaseTeleports.Dest>> rows = new ArrayList<>();
        List<ShowcaseTeleports.Dest> cur = null;
        for (ShowcaseTeleports.Dest d : dests) {
            if (cur == null || cur.size() >= ShowcaseLayout.HUB_COLS || !cur.get(0).row().equals(d.row())) {
                cur = new ArrayList<>();
                rows.add(cur);
            }
            cur.add(d);
        }
        return rows;
    }

    private static BlockState padBlock(String id) {
        String b;
        if (id.startsWith("zone/rainbow") || id.startsWith("story/rf_")) b = "rainbow_grass_block";
        else if (id.startsWith("zone/ember") || id.startsWith("story/ev_") || id.equals("spot/ember_arrival")) b = "ember_grass";
        else if (id.startsWith("zone/starlight_strand_blue")) b = "starlight_blue_grass";
        else if (id.startsWith("zone/starlight") || id.startsWith("story/ss_") || id.equals("spot/starlight_arrival")) b = "starlight_pink_grass";
        else if (id.startsWith("zone/powderfall") || id.startsWith("story/pb_")) b = "sr2_snow";
        else if (id.startsWith("lab/")) b = "labyrinth_pale_brick";
        else if (id.equals("home")) b = "gilded_labyrinth_brick";
        else b = "sr2_soft_rock";
        Block block = BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(b));
        return block == Blocks.AIR ? Blocks.POLISHED_ANDESITE.defaultBlockState() : block.defaultBlockState();
    }

    /** A 3 x 3 pad with a pressure plate over a command block in the middle, two signs north of it. */
    private static void hubPad(Job j, ServerLevel l, int row, int col, ShowcaseTeleports.Dest d) {
        int px = ShowcaseLayout.hubPadX(col), pz = ShowcaseLayout.hubPadZ(row);
        BlockState pad = padBlock(d.id());
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) set(l, at(j, px + dx, -1, pz + dz), pad);
        String cmd = "mcslime showcase tp " + d.id();
        BlockPos cb = at(j, px, -1, pz);
        set(l, cb, Blocks.COMMAND_BLOCK.defaultBlockState());
        if (l.getBlockEntity(cb) instanceof CommandBlockEntity be) {
            be.getCommandBlock().setCommand("execute as @p[distance=..2] run " + cmd);
            be.getCommandBlock().setTrackOutput(false);
            be.setChanged();
        }
        set(l, at(j, px, 0, pz), Blocks.POLISHED_BLACKSTONE_PRESSURE_PLATE.defaultBlockState());
        List<Component> title = new ArrayList<>();
        title.add(d.title().copy().withStyle(ChatFormatting.BOLD));
        title.add(Component.literal(d.row()));
        title.add(Component.literal("click or step"));
        title.add(Component.literal("on the plate"));
        sign(j, l, at(j, px - 1, 0, pz - 2), 0, title, "/" + cmd, DyeColor.LIGHT_BLUE);
        List<Component> info = new ArrayList<>();
        info.add(Component.literal("check:"));
        for (String s : d.info()) info.add(Component.literal(s));
        sign(j, l, at(j, px + 1, 0, pz - 2), 0, info, "/" + cmd, DyeColor.WHITE);
        if (!d.id().equals("home")) j.report.destinations++;
    }

    // ================================================================== block gallery

    private static void galleryCell(Job j, ServerLevel l, int hubRows, int k, Block b) {
        int[] c = ShowcaseLayout.galleryCell(hubRows, k);
        BlockPos p = at(j, c[0], 0, c[1]);
        boolean ok = placeDisplay(l, p, b);
        if (ok) j.report.blocksPlaced++;
        else j.report.notPlaced.add(id(b));
        blockSign(j, l, p.offset(0, 0, 2), b, ok);
    }

    private static void blockSign(Job j, ServerLevel l, BlockPos p, Block b, boolean ok) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(b.getDescriptionId()));
        for (String s : ShowcaseLayout.wrap(id(b), 15, ok ? 3 : 2)) lines.add(Component.literal(s));
        if (!ok) lines.add(Component.literal("(not placeable)"));
        sign(j, l, p, 0, lines, null, ok ? DyeColor.WHITE : DyeColor.RED);
    }

    private static final Block[] SOILS = {Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.SAND, Blocks.FARMLAND, Blocks.SNOW_BLOCK,
            Blocks.STONE, Blocks.WATER, Blocks.NETHERRACK, Blocks.END_STONE};

    /**
     * Places block {@code b} at {@code p} the way a player would (its item, so multi-block parts and facing come along),
     * first giving it ground it can stand on: soil under it, else leaves over it (hanging fruit), else a wall beside
     * it. Fluids get a glass basin. Falls back to the default state; true when the block is there afterwards.
     */
    static boolean placeDisplay(ServerLevel l, BlockPos p, Block b) {
        if (b instanceof LiquidBlock) {
            BlockState glass = Blocks.GLASS.defaultBlockState();
            for (Direction d : Direction.Plane.HORIZONTAL) set(l, p.relative(d), glass);
            set(l, p.below(), glass);
            set(l, p, b.defaultBlockState());
            return l.getBlockState(p).is(b);
        }
        BlockState def = b.defaultBlockState();
        BlockPos below = p.below();
        BlockState floor = l.getBlockState(below);
        if (!def.canSurvive(l, p)) {
            boolean found = false;
            for (Block soil : SOILS) {
                set(l, below, soil.defaultBlockState());
                if (def.canSurvive(l, p)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                set(l, below, floor);
                BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
                set(l, p.above(), leaves);
                if (!def.canSurvive(l, p)) {
                    set(l, p.above(), Blocks.AIR.defaultBlockState());
                    set(l, p.north(), Blocks.STONE.defaultBlockState());
                    if (!def.canSurvive(l, p)) set(l, p.north(), Blocks.AIR.defaultBlockState());
                }
            }
        }
        boolean placed = false;
        Item item = b.asItem();
        if (item instanceof BlockItem bi && bi.getBlock() == b) {
            try {
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false);
                BlockPlaceContext ctx = new BlockPlaceContext(l, null, InteractionHand.MAIN_HAND, new ItemStack(bi), hit);
                placed = bi.place(ctx).consumesAction() && l.getBlockState(p).is(b);
            } catch (RuntimeException e) {
                McSlimeMod.LOGGER.debug("showcase: item placement of {} failed", id(b), e);
            }
        }
        if (!placed) {
            set(l, p, def);
            placed = l.getBlockState(p).is(b);
        }
        return placed;
    }

    // ================================================================== buildings

    /** A building lot: its sign text, footprint and how to build it with its north-west corner at a floor spot. */
    private record LotSpec(String title, String zone, int w, int d, int h, LotPlacer placer) {}

    @FunctionalInterface
    private interface LotPlacer {
        boolean place(ServerLevel level, BlockPos nwFloor);
    }

    /** An arch-kit building: writes into a sink with its anchor at (x, y, z). */
    @FunctionalInterface
    private interface ArchPiece {
        void build(ArchSink s, int x, int y, int z);
    }

    private static List<LotSpec> lotSpecs(ServerLevel level, int oy) {
        List<LotSpec> out = new ArrayList<>();
        var tm = level.getServer().getStructureTemplateManager();
        List<Identifier> ids = tm.listTemplates()
                .filter(id -> id.getNamespace().equals(McSlimeMod.MODID))
                .distinct()
                .sorted(Comparator.comparing(Identifier::getPath))
                .toList();
        List<Identifier> story = new ArrayList<>(), shrines = new ArrayList<>(), other = new ArrayList<>();
        for (Identifier id : ids) {
            String p = id.getPath();
            if (p.endsWith("_b") || p.endsWith("_c")) continue;   // the weathered variants of the main story pieces
            if (p.startsWith("story/")) story.add(id);
            else if (p.startsWith("gordo_shrine_")) shrines.add(id);
            else other.add(id);
        }
        // story pieces grouped by zone (rf, ev, ss, pb)
        for (String prefix : new String[]{"rf_", "ev_", "ss_", "pb_"})
            for (Identifier id : story)
                if (id.getPath().substring(6).startsWith(prefix)) out.add(templateLot(tm, id, oy - 1));
        for (Identifier id : story)
            if (out.stream().noneMatch(s -> s.title.equals(lotTitle(id)))) out.add(templateLot(tm, id, oy - 1));
        // the arch kit's ruins and labyrinth pieces
        ArchKit.Palette ruin = ArchKit.ruin();
        archLot(out, "Ruin portal seat", "RF/SS ruins", oy, (s, x, y, z) -> {
            ArchKit.portalPlinth(s, x, y, z, ruin, 11);
            ArchKit.archGate(new ArchKit.Frame(s, x, y, z - 16, Direction.SOUTH), ruin, 12);
            int[][] pil = {{8, 8, 13, 0}, {-8, 8, 12, 1}, {8, -8, 13, 1}, {-8, -8, 13, 0}};
            for (int[] q : pil) ArchKit.pillar(s, x + q[0], y, z + q[1], q[2], ruin, q[3] == 1, 13 + q[0] * 7L + q[1]);
        });
        archLot(out, "Ruin arch gate", "Ember Valley", oy, (s, x, y, z) -> ArchKit.archGate(new ArchKit.Frame(s, x, y, z, Direction.SOUTH), ArchKit.ruinEmber(), 5));
        archLot(out, "Ruin arch gate", "Powderfall", oy, (s, x, y, z) -> ArchKit.archGate(new ArchKit.Frame(s, x, y, z, Direction.SOUTH), ArchKit.ruinFrost(), 6));
        archLot(out, "Ruin colonnade", "RF/SS ruins", oy, (s, x, y, z) -> ArchKit.pillarCluster(s, x, y, z, 4, 7.5, ruin, 9));
        archLot(out, "Ruin arch bridge", "RF ravine", oy, (s, x, y, z) -> ArchKit.ruinBridge(new ArchKit.Frame(s, x, y, z, Direction.SOUTH), ruin, 21));
        archLot(out, "Labyrinth gate", "Grey Labyrinth", oy, (s, x, y, z) -> ArchKit.archGate(new ArchKit.Frame(s, x, y, z, Direction.SOUTH), ArchKit.labyrinthTwoTone(), 7));
        archLot(out, "Labyrinth arcade", "Grey Labyrinth", oy, (s, x, y, z) -> ArchKit.corridor(new ArchKit.Frame(s, x, y, z, Direction.NORTH), ArchKit.labyrinth(), 4, 31));
        archLot(out, "Ecodome", "Grey Labyrinth", oy, (s, x, y, z) -> ArchKit.ecodome(s, x, y, z, ArchKit.labyrinth(), 41));
        archLot(out, "Waterworks arcade", "Labyrinth", oy, (s, x, y, z) -> ArchKit.corridor(new ArchKit.Frame(s, x, y, z, Direction.NORTH), ArchKit.waterworks(), 3, 32));
        archLot(out, "Lava Depths arcade", "Labyrinth", oy, (s, x, y, z) -> ArchKit.corridor(new ArchKit.Frame(s, x, y, z, Direction.NORTH), ArchKit.lavaworks(), 3, 33));
        archLot(out, "Terrarium arcade", "Labyrinth", oy, (s, x, y, z) -> ArchKit.corridor(new ArchKit.Frame(s, x, y, z, Direction.NORTH), ArchKit.terrarium(), 3, 34));
        archLot(out, "Dream Land arcade", "Labyrinth", oy, (s, x, y, z) -> ArchKit.corridor(new ArchKit.Frame(s, x, y, z, Direction.NORTH), ArchKit.dreamland(), 3, 35));
        for (Identifier id : other) out.add(templateLot(tm, id, oy - 1));
        for (Identifier id : shrines) out.add(templateLot(tm, id, oy - 2));   // shrines sit in a crater, two under
        return out;
    }

    private static String lotTitle(Identifier id) {
        String p = id.getPath();
        if (p.startsWith("story/")) return ShowcaseTeleports.prettyStory(p.substring(6));
        if (p.startsWith("gordo_shrine_")) return ShowcaseTeleports.pretty(p.substring(13)) + " Gordo shrine";
        return ShowcaseTeleports.pretty(p.replace('/', '_'));
    }

    private static String lotZone(Identifier id) {
        String p = id.getPath();
        if (p.startsWith("story/")) return ShowcaseTeleports.zoneOfPrefix(p.substring(6));
        if (p.startsWith("gordo_shrine_")) return "Overworld shrine";
        if (p.startsWith("village")) return "Villages";
        return "mcslime";
    }

    private static LotSpec templateLot(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager tm, Identifier id, int y) {
        Optional<StructureTemplate> t = tm.get(id);
        var size = t.map(StructureTemplate::getSize).orElse(new net.minecraft.core.Vec3i(5, 5, 5));
        String title = lotTitle(id);
        return new LotSpec(title, lotZone(id) + " | " + id.getPath(), size.getX(), size.getZ(), size.getY(), (level, nw) -> {
            if (t.isEmpty()) return false;
            BlockPos origin = new BlockPos(nw.getX(), y, nw.getZ());
            StructurePlaceSettings settings = new StructurePlaceSettings().addProcessor(ScrubIds.INSTANCE);
            return t.get().placeInWorld(level, origin, origin, settings, RandomSource.create(id.hashCode()), Block.UPDATE_CLIENTS);
        });
    }

    /** Measures an arch-kit piece on a dry run (flat stone ground under {@code oy}) and adds its lot. */
    private static void archLot(List<LotSpec> out, String title, String zone, int oy, ArchPiece piece) {
        MeasureSink m = new MeasureSink(oy);
        try {
            piece.build(m, 0, oy, 0);
        } catch (RuntimeException e) {
            McSlimeMod.LOGGER.warn("showcase: measuring arch piece {} failed", title, e);
            return;
        }
        if (m.minX > m.maxX) return;
        int w = m.maxX - m.minX + 1, d = m.maxZ - m.minZ + 1, h = m.maxY - oy + 1;
        int minX = m.minX, minZ = m.minZ;
        out.add(new LotSpec(title, zone + " | arch kit", w, d, h, (level, nw) -> {
            ArchSink.LevelSink s = new ArchSink.LevelSink(level);
            piece.build(s, nw.getX() - minX, oy, nw.getZ() - minZ);
            s.finish();
            return true;
        }));
    }

    /** Dry-run sink: flat stone under {@code ground}, air above; records the bounds of what is written. */
    private static final class MeasureSink implements ArchSink {
        final int ground;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;

        MeasureSink(int ground) { this.ground = ground; }

        @Override
        public BlockState get(int x, int y, int z) {
            return y < ground ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
        }

        @Override
        public void set(int x, int y, int z, BlockState state) {
            if (state.isAir()) return;
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
            maxY = Math.max(maxY, y);
        }
    }

    private static void buildLot(Job j, ServerLevel l, LotSpec spec, Lot lot) {
        int oy = j.o.getY();
        BlockPos nw = at(j, lot.x0(), 0, lot.z0());
        int top = spec.h + 4;
        if (top > CLEAR_UP)   // taller than the flattening reached: clear the rest of the lot
            flatten(l, nw.getX(), nw.getZ(), nw.getX() + lot.w() - 1, nw.getZ() + lot.d() - 1, oy, Blocks.GRASS_BLOCK.defaultBlockState(), top);
        boolean ok;
        try {
            ok = spec.placer.place(l, nw);
        } catch (RuntimeException e) {
            McSlimeMod.LOGGER.warn("showcase: building {} failed", spec.title, e);
            ok = false;
        }
        if (ok) {
            if (spec.zone.contains("arch kit")) j.report.archPieces++;
            else j.report.structures++;
        } else {
            j.report.structureFails.add(spec.title);
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(spec.title).withStyle(ChatFormatting.BOLD));
        String[] parts = spec.zone.split(" \\| ");
        lines.add(Component.literal(parts[0]));
        if (parts.length > 1) for (String s : ShowcaseLayout.wrap(parts[1], 15, 2)) lines.add(Component.literal(s));
        BlockPos sp = new BlockPos(nw.getX() + lot.w() / 2, oy, nw.getZ() - 2);
        set(l, sp.below(), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        sign(j, l, sp, 8, lines, null, ok ? DyeColor.WHITE : DyeColor.RED);
    }

    /**
     * Prefixes every story id in a placed template (portal link ids and unlock flags, statue and door gates, map
     * nodes, Gordo links), so showcase copies never take over a real portal's anchor or unlock real progression.
     */
    static final class ScrubIds implements StructureProcessor {
        static final ScrubIds INSTANCE = new ScrubIds();
        static final MapCodec<ScrubIds> CODEC = MapCodec.unit(INSTANCE);
        private static final String[] KEYS = {"LinkId", "TargetLinkId", "UnlockFlag", "GateId", "DoorId", "CollectorId", "NodeId"};

        static boolean scrub(CompoundTag tag) {
            boolean changed = false;
            for (String k : KEYS) {
                String v = tag.getStringOr(k, "");
                if (v.isEmpty() || v.startsWith("showcase_")) continue;
                tag.putString(k, "showcase_" + v.replace(':', '_'));
                changed = true;
            }
            return changed;
        }

        @Override
        public StructureTemplate.@Nullable StructureBlockInfo process(LevelReader level, BlockPos targetPosition, BlockPos referencePos,
                                                                     StructureTemplate.StructureBlockInfo originalBlockInfo,
                                                                     StructureTemplate.StructureBlockInfo processedBlockInfo,
                                                                     StructurePlaceSettings settings, @Nullable StructureTemplate template) {
            if (processedBlockInfo.nbt() == null) return processedBlockInfo;
            CompoundTag n = processedBlockInfo.nbt().copy();
            return scrub(n) ? new StructureTemplate.StructureBlockInfo(processedBlockInfo.pos(), processedBlockInfo.state(), n) : processedBlockInfo;
        }

        @Override
        public StructureTemplate.@Nullable StructureEntityInfo processEntity(LevelReader level, BlockPos seedPos,
                                                                           StructureTemplate.StructureEntityInfo originalEntityInfo,
                                                                           StructureTemplate.StructureEntityInfo processedEntityInfo,
                                                                           StructurePlaceSettings settings, StructureTemplate template) {
            CompoundTag n = processedEntityInfo.nbt.copy();
            n.putBoolean("PersistenceRequired", true);
            n.putBoolean("NoAI", true);
            scrub(n);
            return new StructureTemplate.StructureEntityInfo(processedEntityInfo.pos, processedEntityInfo.blockPos, n);
        }

        @Override
        public MapCodec<? extends StructureProcessor> codec() {
            return CODEC;
        }
    }

    // ================================================================== finish

    private static void finish(Job j, ServerLevel l, Box slimes, Box nature, Box hub, Box gallery, Box buildings) {
        Report r = j.report;
        ServerPlayer p = j.server.getPlayerList().getPlayer(j.player);
        long secs = (System.currentTimeMillis() - j.started) / 1000;
        McSlimeMod.LOGGER.info("[showcase] built at {} in {} s: {} species, {} largos, {} gordos, {} trees, {} wild, {} plants, {} crops, "
                        + "{} kit samples, {} blocks ({} not placed: {}), {} structures + {} arch pieces (failed: {}), {} destinations, {} signs; notes {}",
                j.o, secs, r.species, r.largos, r.gordos, r.trees, r.nodesNests, r.plants, r.crops, r.kitSamples, r.blocksPlaced,
                r.notPlaced.size(), r.notPlaced, r.structures, r.archPieces, r.structureFails, r.destinations, r.signs, r.notes);
        if (p == null) return;
        if (p.level() == l) {
            BlockPos stand = j.o.offset(0, 0, 4);
            p.teleportTo(l, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, java.util.Set.of(), 180.0F, 0.0F, false);
        }
        BlockPos o = j.o;
        p.sendSystemMessage(Component.literal("mcslime showcase ready (" + secs + " s) at " + o.getX() + ", " + o.getY() + ", " + o.getZ()).withStyle(ChatFormatting.GREEN));
        p.sendSystemMessage(Component.literal(" N  slime pens: " + r.species + " species, " + r.largos + " largos, " + r.gordos + " gordos, +" + r.otherMobs + " others  " + range(o, slimes)));
        p.sendSystemMessage(Component.literal(" E  nature: " + r.trees + " fruit trees, " + r.nodesNests + " nodes/nests, " + r.plants + " plants, "
                + r.crops + " crops x5, " + r.kitSamples + " zone samples  " + range(o, nature)));
        p.sendSystemMessage(Component.literal(" S  buildings: " + r.structures + " templates, " + r.archPieces + " arch-kit pieces  " + range(o, buildings)));
        p.sendSystemMessage(Component.literal(" W  teleport hub: " + r.destinations + " destinations  " + range(o, hub)));
        p.sendSystemMessage(Component.literal(" W  block gallery: " + r.blocksPlaced + " blocks  " + range(o, gallery)));
        if (!r.notPlaced.isEmpty()) p.sendSystemMessage(Component.literal(" not placeable: " + String.join(", ", r.notPlaced)).withStyle(ChatFormatting.GOLD));
        if (!r.structureFails.isEmpty()) p.sendSystemMessage(Component.literal(" buildings that failed: " + String.join(", ", r.structureFails)).withStyle(ChatFormatting.GOLD));
        if (!r.notes.isEmpty()) p.sendSystemMessage(Component.literal(" notes: " + String.join("; ", r.notes)).withStyle(ChatFormatting.GRAY));
        p.sendSystemMessage(Component.literal(" mobs are NoAI: /mcslime showcase ai on to watch traits; /mcslime showcase home returns here").withStyle(ChatFormatting.GRAY));
    }

    private static String range(BlockPos o, Box b) {
        return "x " + (o.getX() + b.x0()) + ".." + (o.getX() + b.x1()) + ", z " + (o.getZ() + b.z0()) + ".." + (o.getZ() + b.z1());
    }
}
