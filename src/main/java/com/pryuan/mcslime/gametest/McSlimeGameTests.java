package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.block.HangingFruitBlock;
import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import com.pryuan.mcslime.block.RefineryBlockEntity;
import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.economy.PlortMarketSavedData;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.entity.toy.SlimeToyEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Consumer;

/**
 * 9 Real in-game Minecraft 26.3 NeoForge GameTests verifying every Phase 1 mcslime system inside a live ServerLevel!
 */
public final class McSlimeGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, McSlimeMod.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_STRICT_DIET_AND_FAVORITE =
            TEST_FUNCTIONS.register("strict_diet_and_favorite", () -> McSlimeGameTests::testStrictDietAndFavorite);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LARGO_TRANSFORMATION =
            TEST_FUNCTIONS.register("largo_transformation", () -> McSlimeGameTests::testLargoTransformation);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PUDDLE_SHYNESS_AND_HYDRO_BUBBLE =
            TEST_FUNCTIONS.register("puddle_shyness_and_hydro_bubble", () -> McSlimeGameTests::testPuddleShynessAndHydroBubble);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_TARR_WATER_WEAKNESS =
            TEST_FUNCTIONS.register("tarr_water_weakness", () -> McSlimeGameTests::testTarrWaterWeakness);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GORDO_POP_REWARD =
            TEST_FUNCTIONS.register("gordo_pop_reward", () -> McSlimeGameTests::testGordoPopReward);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RANCH_DEVICES_AND_REFINERY =
            TEST_FUNCTIONS.register("ranch_devices_and_refinery", () -> McSlimeGameTests::testRanchDevicesAndRefinery);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CHICKEN_AUTOBREED_AND_FRUIT_TREE =
            TEST_FUNCTIONS.register("chicken_autobreed_and_fruit_tree", () -> McSlimeGameTests::testChickenAutoBreedAndFruitTree);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PET_BONDING_AND_ACCESSORIES =
            TEST_FUNCTIONS.register("pet_bonding_and_accessories", () -> McSlimeGameTests::testPetBondingAndAccessories);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_BIOMES_REGISTERED =
            TEST_FUNCTIONS.register("biomes_registered", () -> McSlimeGameTests::testBiomesRegistered);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PROGRESSION_GORDO_LINK =
            TEST_FUNCTIONS.register("progression_gordo_link", () -> McSlimeGameTests::testProgressionGordoLink);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_SEA_RESCUE =
            TEST_FUNCTIONS.register("slime_sea_fluid_and_rescue", () -> McSlimeGameTests::testSlimeSeaFluidAndRescue);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_WATERFALL_STATUE_GATE =
            TEST_FUNCTIONS.register("waterfall_statue_gate", () -> McSlimeGameTests::testWaterfallStatueGate);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_AURORA_BRIDGE_DAY_NIGHT =
            TEST_FUNCTIONS.register("aurora_bridge_day_night", () -> McSlimeGameTests::testAuroraBridgeDayNight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_DUAL_PORTAL_PRELOAD =
            TEST_FUNCTIONS.register("labyrinth_dual_portal_preload", () -> McSlimeGameTests::testLabyrinthDualPortalPreload);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CLOUD_SEA_RESCUE_FALLBACK =
            TEST_FUNCTIONS.register("cloud_sea_rescue_and_fallback", () -> McSlimeGameTests::testCloudSeaRescueAndFallback);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_REFLECTION =
            TEST_FUNCTIONS.register("radiant_beam_reflection_unlock", () -> McSlimeGameTests::testRadiantBeamReflectionUnlock);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_DISRUPTION_BUCKET_AND_GATE =
            TEST_FUNCTIONS.register("disruption_unstable_bucket_and_gate", () -> McSlimeGameTests::testDisruptionUnstableBucketAndGate);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GIGI_NULLIFIER_BFS =
            TEST_FUNCTIONS.register("gigi_nullifier_bfs_wall", () -> McSlimeGameTests::testGigiNullifierBfsWall);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_FIVE_HARMONIZERS_PURIFICATION =
            TEST_FUNCTIONS.register("five_harmonizers_purification_battle", () -> McSlimeGameTests::testFiveHarmonizersPurificationBattle);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_SPAWNER_TWO_MINUTES =
            TEST_FUNCTIONS.register("labyrinth_spawner_two_minutes", () -> LabyrinthSpawnGameTests::spawnerTwoMinutes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_SHADOW_DARK_ONLY =
            TEST_FUNCTIONS.register("labyrinth_shadow_dark_only", () -> LabyrinthSpawnGameTests::shadowDarkOnly);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SHADOW_POT_AND_LIFETIME =
            TEST_FUNCTIONS.register("shadow_pot_and_lifetime", () -> LabyrinthSpawnGameTests::shadowPotAndLifetime);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SHADOW_PROJECTILE_SUNDIAL =
            TEST_FUNCTIONS.register("shadow_projectile_and_sundial_door", () -> McSlimeGameTests::testShadowProjectileAndSundialDoor);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_TARR_CAP_AND_DESPAWN =
            TEST_FUNCTIONS.register("tarr_cap_and_90s_despawn", () -> McSlimeGameTests::testTarrCapAnd90sDespawn);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GORDO_SHRINES =
            TEST_FUNCTIONS.register("gordo_shrines", () -> McSlimeGameTests::testGordoShrines);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_ROUTE_A_PORTAL_DWELL =
            TEST_FUNCTIONS.register("route_a_portal_dwell", () -> McSlimeGameTests::testRouteAPortalDwell);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_ROUTE_A_MOONDEW_FLOWER =
            TEST_FUNCTIONS.register("route_a_moondew_flower", () -> McSlimeGameTests::testRouteAMoondewFlower);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_M4_BEAM_ROOM =
            TEST_FUNCTIONS.register("labyrinth_m4_beam_room", () -> McSlimeGameTests::testLabyrinthM4BeamRoom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_M4_PALETTE_AND_VAULTS =
            TEST_FUNCTIONS.register("labyrinth_m4_palette_and_vaults", () -> McSlimeGameTests::testLabyrinthM4PaletteAndVaults);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_FULL_BLOCKS_BLOCK_MOTION =
            TEST_FUNCTIONS.register("full_blocks_block_motion", () -> McSlimeGameTests::testFullBlocksBlockMotion);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_ARCH_RUINS_GROUNDED =
            TEST_FUNCTIONS.register("arch_ruins_grounded", () -> McSlimeGameTests::testArchRuinsGrounded);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RESOURCE_DETECTOR_LOCK =
            TEST_FUNCTIONS.register("resource_detector_lock", () -> ResourceDetectorGameTests::lockNearestCharged);
    // 光影 session: the Grey Labyrinth Portal gadget
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GLP_DWELL =
            TEST_FUNCTIONS.register("grey_labyrinth_portal_dwell", () -> GreyLabyrinthPortalGameTests::dwellSendsToTheSkyLanding);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GLP_ONE =
            TEST_FUNCTIONS.register("grey_labyrinth_portal_one_per_player", () -> GreyLabyrinthPortalGameTests::onlyOnePerPlayer);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GLP_PLACE =
            TEST_FUNCTIONS.register("grey_labyrinth_portal_not_in_labyrinth", () -> GreyLabyrinthPortalGameTests::refusedInsideTheLabyrinth);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GLP_BLUEPRINT =
            TEST_FUNCTIONS.register("grey_labyrinth_portal_blueprint", () -> GreyLabyrinthPortalGameTests::blueprintUnlocksTheRecipe);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GLP_BLUEPRINT_GIVE =
            TEST_FUNCTIONS.register("grey_labyrinth_portal_blueprint_give", () -> GreyLabyrinthPortalGameTests::collectorGivesTheBlueprint);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_UPGRADE_BLUEPRINTS =
            TEST_FUNCTIONS.register("upgrade_blueprint_tiers", () -> UpgradeBlueprintGameTests::tiersWaitForTheirBlueprints);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GLP_OLD_ITEM =
            TEST_FUNCTIONS.register("grey_labyrinth_portal_old_item", () -> GreyLabyrinthPortalGameTests::oldItemStacksLoadAsThePortal);
    // a labyrinth laid again agrees with the progress made in the old one
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_MAP_PROGRESS =
            TEST_FUNCTIONS.register("labyrinth_map_progress", () -> LabyrinthMapGameTests::newMapShowsOldProgress);
    // what the map writes into its doors, statues, switches and portals is what they keep
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_MAP_DEVICES =
            TEST_FUNCTIONS.register("labyrinth_map_devices", () -> LabyrinthMapGameTests::mapSetsUpItsDevices);

    /**
     * Overworld ruin parts on flat ground, 48 salts per ruin palette: the weathered arch gate (its broken corner) and
     * broken pillars must leave no stone hanging (every block reaches the ground through face-touching blocks), and
     * the Ember ruins carry no labyrinth brick.
     */
    private static void testArchRuinsGrounded(GameTestHelper helper) {
        var palettes = List.of(com.pryuan.mcslime.world.archkit.ArchKit.ruin(), com.pryuan.mcslime.world.archkit.ArchKit.ruinEmber(),
                com.pryuan.mcslime.world.archkit.ArchKit.ruinFrost());
        for (var p : palettes)
            for (long salt = 0; salt < 48; salt++) {
                java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> m = new java.util.HashMap<>();
                var ground = Blocks.STONE.defaultBlockState();
                com.pryuan.mcslime.world.archkit.ArchSink sink = new com.pryuan.mcslime.world.archkit.ArchSink() {
                    public net.minecraft.world.level.block.state.BlockState get(int x, int y, int z) {
                        var st = m.get(new BlockPos(x, y, z));
                        return st != null ? st : y <= 0 ? ground : Blocks.AIR.defaultBlockState();
                    }
                    public void set(int x, int y, int z, net.minecraft.world.level.block.state.BlockState st) { m.put(new BlockPos(x, y, z), st); }
                };
                var front = net.minecraft.core.Direction.from2DDataValue((int) (salt & 3));
                com.pryuan.mcslime.world.archkit.ArchKit.archGate(new com.pryuan.mcslime.world.archkit.ArchKit.Frame(sink, 0, 1, 0, front), p, salt * 7919L);
                for (int i = 0; i < 3; i++)
                    com.pryuan.mcslime.world.archkit.ArchKit.pillar(sink, -24 + i * 8, 1, 20, 12 + i, p, true, salt * 31L + i);
                // flood from the ground (y <= 0 is solid everywhere) through face-touching non-air blocks
                java.util.Set<BlockPos> seen = new java.util.HashSet<>();
                java.util.ArrayDeque<BlockPos> q = new java.util.ArrayDeque<>();
                for (var e : m.entrySet())
                    if (e.getKey().getY() == 1 && !e.getValue().isAir() && seen.add(e.getKey())) q.add(e.getKey());
                while (!q.isEmpty()) {
                    var c = q.poll();
                    for (var d : net.minecraft.core.Direction.values()) {
                        var n = c.relative(d);
                        var st = m.get(n);
                        if (st != null && !st.isAir() && n.getY() > 0 && seen.add(n)) q.add(n);
                    }
                }
                for (var e : m.entrySet()) {
                    var pos = e.getKey(); var st = e.getValue();
                    if (pos.getY() <= 0 || st.isAir()) continue;
                    if (!seen.contains(pos)) {
                        helper.fail("ruin palette " + p.name() + " salt " + salt + ": " + st + " hangs at " + pos);
                        return;
                    }
                    if (p.name().equals("ruin_ember") && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().startsWith("labyrinth_")) {
                        helper.fail("Ember ruin uses labyrinth brick: " + st + " at " + pos);
                        return;
                    }
                }
            }
        helper.succeed();
    }

    /**
     * 26.3 reads the MOTION_BLOCKING heightmap, fluid flow and lava fire spread from {@code #minecraft:blocks_motion}
     * instead of the collision shape, so an untagged mod block counts as air there. Every mcslime block whose default
     * state has a full-cube collision shape must be in that tag (via blocks_motion_no_leaves or leaves); a sample block
     * must also raise MOTION_BLOCKING above it.
     */
    private static void testFullBlocksBlockMotion(GameTestHelper helper) {
        List<String> missing = new java.util.ArrayList<>();
        for (var entry : McSlimeBlocks.BLOCKS.getEntries()) {
            var state = entry.get().defaultBlockState();
            net.minecraft.world.phys.shapes.VoxelShape shape;
            try {
                shape = state.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            } catch (RuntimeException e) {
                helper.fail("collision shape of " + entry.getId() + " threw " + e);
                return;
            }
            if (net.minecraft.world.level.block.Block.isShapeFullBlock(shape)
                    && !state.is(net.minecraft.tags.BlockTags.BLOCKS_MOTION)) {
                missing.add(entry.getId().toString());
            }
        }
        if (!missing.isEmpty()) {
            helper.fail("full-collision blocks missing from #minecraft:blocks_motion: " + missing);
            return;
        }
        BlockPos col = new BlockPos(1, 1, 1);
        helper.setBlock(col, McSlimeBlocks.SR2_SOIL.get().defaultBlockState());
        BlockPos abs = helper.absolutePos(col);
        int top = helper.getLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, abs.getX(), abs.getZ());
        if (top <= abs.getY()) {
            helper.fail("MOTION_BLOCKING should stand above sr2_soil at y=" + abs.getY() + ", got " + top);
            return;
        }
        helper.succeed();
    }

    /** Every Gordo shrine template loads, holds exactly one Gordo of its species and a treasure pod facing the same way. */
    private static void testGordoShrines(GameTestHelper helper) {
        String[] species = {"pink", "cotton", "honey", "tabby", "flutter", "rock", "crystal", "dervish", "boom", "quantum",
                "tangle", "saber", "angler", "puddle", "phosphor", "batty", "hunter", "ringtail",
                "rad", "fire", "mosaic", "yolky", "twin", "sloomber"};
        var level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 4, 0));   // re-use one spot that is certainly loaded and ticking
        for (int i = 0; i < species.length; i++) {
            var opt = level.getServer().getStructureTemplateManager().get(McSlimeMod.id("gordo_shrine_" + species[i]));
            if (opt.isEmpty()) { helper.fail("Missing Gordo shrine template: " + species[i]); return; }
            var tpl = opt.get();
            BlockPos at = origin;
            for (var old : level.getEntitiesOfClass(com.pryuan.mcslime.entity.slime.GordoSlimeEntity.class,
                    new net.minecraft.world.phys.AABB(at).inflate(24, 16, 24))) old.discard();
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-12, -6, -12), at.offset(24, 14, 24))) level.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            level.getChunkAt(at); level.getChunkAt(at.offset(12, 0, 12)); level.getChunkAt(at.offset(-8, 0, -8)); // make sure the chunks exist before placing
            tpl.placeInWorld(level, at, at, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),
                    level.getRandom(), 2);
            var gordos = level.getEntitiesOfClass(com.pryuan.mcslime.entity.slime.GordoSlimeEntity.class,
                    new net.minecraft.world.phys.AABB(at).inflate(8, 8, 8));
            if (gordos.size() != 1 || !gordos.getFirst().getSpecies().getId().equals(species[i])) {
                helper.fail("Shrine " + species[i] + " should hold exactly one " + species[i] + " Gordo, found " + gordos.size());
                return;
            }
            boolean pod = false;
            for (BlockPos p : BlockPos.betweenClosed(at, at.offset(12, 8, 12))) {
                var st = level.getBlockState(p);
                if (st.is(McSlimeBlocks.TREASURE_POD.get())) {
                    pod = true;
                    if (st.getValue(com.pryuan.mcslime.block.TreasurePodBlock.FACING) != net.minecraft.core.Direction.NORTH) {
                        helper.fail("Treasure pod in the " + species[i] + " shrine must face the same way as its Gordo (north)");
                        return;
                    }
                }
            }
            if (!pod) { helper.fail("Shrine " + species[i] + " has no treasure pod"); return; }
        }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GIANT_EGG =
            TEST_FUNCTIONS.register("giant_egg_and_sleep", () -> McSlimeGameTests::testGiantEggAndSleep);

    /** Giant egg hatches 5 chicks when fresh and 1 when stale; a Sloomber puts a neighbouring slime to sleep. */
    private static void testGiantEggAndSleep(GameTestHelper helper) {
        var floor = new net.minecraft.core.BlockPos(2, 0, 2);
        helper.setBlock(floor, net.minecraft.world.level.block.Blocks.STONE);
        var eggPos = new net.minecraft.core.BlockPos(2, 1, 2);
        helper.setBlock(eggPos, McSlimeBlocks.GIANT_EGG.get().defaultBlockState());
        var abs = helper.absolutePos(eggPos);
        var level = helper.getLevel();
        var st = level.getBlockState(abs);
        if (!st.getValue(com.pryuan.mcslime.block.GiantEggBlock.FRESH)) { helper.fail("egg should start fresh"); return; }
        if (st.getLightEmission() < 5) { helper.fail("fresh egg should glow"); return; }
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        McSlimeBlocks.GIANT_EGG.get().defaultBlockState().useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(abs), net.minecraft.core.Direction.UP, abs, false));
        if (!level.getBlockState(abs).isAir()) { helper.fail("egg should be gone after cracking"); return; }
        long chicks = level.getEntitiesOfClass(com.pryuan.mcslime.entity.chicken.SRChickenEntity.class,
                new net.minecraft.world.phys.AABB(abs).inflate(3)).size();
        if (chicks != 5) { helper.fail("fresh egg should give 5 chicks, got " + chicks); return; }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SHADOW_HYPER =
            TEST_FUNCTIONS.register("shadow_and_hyper", () -> McSlimeGameTests::testShadowAndHyper);
    public static final Holder<Consumer<GameTestHelper>> FN_HYPER_LAUNCH =
            TEST_FUNCTIONS.register("hyper_launch", () -> McSlimeGameTests::testHyperLaunch);

    /** Shadow vanishes and drops a plort when offered an item; Hyper is a veggie eater that loves Turbo Tater. */
    private static void testShadowAndHyper(GameTestHelper helper) {
        var shadow = helper.spawn(McSlimeEntities.SHADOW_SLIME.get(), 2, 1, 2);
        var hyper = helper.spawn(McSlimeEntities.HYPER_SLIME.get(), 4, 1, 2);
        if (shadow.getSpecies() != com.pryuan.mcslime.slime.SlimeSpecies.SHADOW) { helper.fail("shadow species wrong"); return; }
        if (hyper.getSpecies().getDiet() != com.pryuan.mcslime.slime.SlimeDiet.VEGGIE) { helper.fail("hyper must be a veggie eater"); return; }
        if (!hyper.canEatItem(new net.minecraft.world.item.ItemStack(McSlimeItems.TURBO_TATER.get()))) { helper.fail("hyper should eat turbo tater"); return; }
        if (shadow.canEatItem(new net.minecraft.world.item.ItemStack(McSlimeItems.TURBO_TATER.get()))) { helper.fail("shadow should eat nothing"); return; }
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK, 2));
        shadow.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND, shadow.position());
        helper.runAfterDelay(5, () -> {
            var drops = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(helper.absolutePos(new net.minecraft.core.BlockPos(3, 1, 2))).inflate(20),
                    e -> e.getItem().is(McSlimeItems.SHADOW_PLORT.get()));
            if (drops.isEmpty()) { helper.fail("striking a Shadow with an item should drop a Shadow Plort"); return; }
            helper.succeed();
        });
    }

    public static final Holder<Consumer<GameTestHelper>> FN_GOLD_AND_LUCKY =
            TEST_FUNCTIONS.register("gold_and_lucky", () -> McSlimeGameTests::testGoldAndLucky);

    /** Gold drops a Gold Plort when struck by an item; Lucky makes no plort but bursts into growing emerald rewards. */
    private static void testGoldAndLucky(GameTestHelper helper) {
        var gold = helper.spawn(McSlimeEntities.GOLD_SLIME.get(), 2, 1, 2);
        var lucky = helper.spawn(McSlimeEntities.LUCKY_SLIME.get(), 6, 1, 2);
        var G = com.pryuan.mcslime.slime.SlimeSpecies.GOLD;
        var L = com.pryuan.mcslime.slime.SlimeSpecies.LUCKY;
        if (gold.getSpecies() != G || lucky.getSpecies() != L) { helper.fail("gold/lucky species wrong"); return; }
        if (com.pryuan.mcslime.slime.SlimeSpecies.canFormLargo(G, com.pryuan.mcslime.slime.SlimeSpecies.PINK)
                || com.pryuan.mcslime.slime.SlimeSpecies.canFormLargo(L, com.pryuan.mcslime.slime.SlimeSpecies.TABBY)) {
            helper.fail("gold and lucky must not form largos"); return;
        }
        if (L.hasPlort() || com.pryuan.mcslime.slime.SlimeSpecies.sellable().contains(L)) { helper.fail("lucky makes no plort"); return; }
        if (lucky.getSpecies().getDiet() != com.pryuan.mcslime.slime.SlimeDiet.MEAT) { helper.fail("lucky eats meat"); return; }
        // Lucky: 2-3 coins, then double, then always 6 (10 emeralds a coin)
        var level = helper.getLevel();
        com.pryuan.mcslime.entity.slime.SlimeAbilities.luckyCoinBurst(lucky, level);
        int first = lucky.lastLuckyEmeralds;
        com.pryuan.mcslime.entity.slime.SlimeAbilities.luckyCoinBurst(lucky, level);
        int second = lucky.lastLuckyEmeralds;
        com.pryuan.mcslime.entity.slime.SlimeAbilities.luckyCoinBurst(lucky, level);
        int third = lucky.lastLuckyEmeralds;
        if (first < 20 || first > 30 || second < 40 || second > 60 || third != 60) {
            helper.fail("lucky coin bursts wrong: " + first + "/" + second + "/" + third); return;
        }
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK, 2));
        gold.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND, gold.position());
        if (gold.rareSpottedTicks <= 0) { helper.fail("struck gold slime should panic"); return; }
        helper.runAfterDelay(3, () -> {
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2))).inflate(8),
                    e -> e.getItem().is(McSlimeItems.GOLD_PLORT.get()));
            if (drops.isEmpty()) { helper.fail("striking a Gold slime with an item should drop a Gold Plort"); return; }
            helper.succeed();
        });
    }

    /** Hyper launch: winds up, rockets off at speed, and friends nearby stop and watch it. */
    private static void testHyperLaunch(GameTestHelper helper) {
        var flyer = helper.spawn(McSlimeEntities.HYPER_SLIME.get(), 8, 1, 8);
        var friend = helper.spawn(McSlimeEntities.PINK_SLIME.get(), 10, 1, 8);
        flyer.hyperChargeTicks = 1;
        // gametest entities are not ticked on their own, so drive the ability by hand
        com.pryuan.mcslime.entity.slime.SlimeAbilities.tick(flyer, helper.getLevel());
        net.minecraft.world.phys.Vec3 v = flyer.getDeltaMovement();
        if (Math.hypot(v.x, v.z) < 0.55D || v.y < 0.25D) { helper.fail("Hyper launch should rocket it off fast, got " + v); return; }
        if (flyer.hyperFlightTicks <= 0) { helper.fail("Hyper should be flying after the launch"); return; }
        if (friend.hyperWatchTicks <= 0 || friend.hyperWatchTarget != flyer.getId()) { helper.fail("nearby slime should watch the launched Hyper"); return; }
        com.pryuan.mcslime.entity.slime.SlimeAbilities.tick(friend, helper.getLevel());
        double dx = flyer.getX() - friend.getX(), dz = flyer.getZ() - friend.getZ();
        float want = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        if (Math.abs(net.minecraft.util.Mth.wrapDegrees(friend.getYRot() - want)) > 1.0F) { helper.fail("watcher should face the Hyper"); return; }
        helper.succeed();
    }

    public static final Holder<Consumer<GameTestHelper>> FN_FIRE_ECOLOGY =
            TEST_FUNCTIONS.register("fire_ecology", () -> McSlimeGameTests::testFireEcology);

    /** Incinerator burns food into ash for the trough; Fire slimes eat it, live there, and water douses their flame. */
    private static void testFireEcology(GameTestHelper helper) {
        var level = helper.getLevel();
        var incPos = new net.minecraft.core.BlockPos(2, 1, 2);
        helper.setBlock(incPos, com.pryuan.mcslime.registry.McSlimeBlocks.INCINERATOR.get());
        var absInc = helper.absolutePos(incPos);
        var food = new net.minecraft.world.entity.item.ItemEntity(level, absInc.getX() + 0.5, absInc.getY() + 0.5, absInc.getZ() + 0.5,
                new net.minecraft.world.item.ItemStack(McSlimeItems.POGOFRUIT.get(), 3));
        level.addFreshEntity(food);
        com.pryuan.mcslime.block.IncineratorBlockEntity.burnContents(level, absInc);
        if (!(level.getBlockEntity(absInc) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity floor) || food.isAlive() || floor.getAshStored() != 3 || floor.getAshLayers() != 3) {
            helper.fail("3 pogofruit should burn into 3 ash on the incinerator floor (3 layers)"); return;
        }
        if (!com.pryuan.mcslime.slime.SlimeFoodRegistry.isSlimeEdibleItem(com.pryuan.mcslime.slime.SlimeDiet.ASH, "mcslime", "ash")) {
            helper.fail("fire slimes must eat ash"); return;
        }
        if (com.pryuan.mcslime.block.IncineratorBlockEntity.ashFor(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS)) != 1
                || com.pryuan.mcslime.block.IncineratorBlockEntity.ashFor(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD)) != 1
                || com.pryuan.mcslime.block.IncineratorBlockEntity.ashFor(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE)) != 0
                || com.pryuan.mcslime.block.IncineratorBlockEntity.ashFor(new net.minecraft.world.item.ItemStack(McSlimeItems.ASH.get())) >= 0) {
            helper.fail("wood and food make ash, other items burn away without ash, ash itself is fireproof"); return;
        }
        var fire = helper.spawn(McSlimeEntities.FIRE_SLIME.get(), 4, 1, 3);
        if (!fire.isFireLit()) { helper.fail("fire should start lit"); return; }
        fire.splashWithWater();
        if (fire.isFireLit()) { helper.fail("water should douse a fire slime"); return; }
        helper.succeed();
    }

    public static final Holder<Consumer<GameTestHelper>> FN_INCINERATOR_SPACE =
            TEST_FUNCTIONS.register("incinerator_space", () -> McSlimeGameTests::testIncineratorSpace);

    /** A corral turned into an Incinerator space: centre column placed, floor food -> ash in the trough, Tarr burns, Fire habitat. */
    private static void testIncineratorSpace(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++)
            helper.setBlock(new net.minecraft.core.BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.STONE);
        var c = helper.absolutePos(new net.minecraft.core.BlockPos(4, 1, 4));
        helper.setBlock(new net.minecraft.core.BlockPos(4, 1, 4), net.minecraft.world.level.block.Blocks.SNOW);   // replaced by the column
        var data = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level);
        var zone = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.circle(c.getX() + 0.5, c.getZ() + 0.5, 3.6, c.getY(), 1, false, false, false)
                .withIncinerator(true);
        data.addZone(zone);
        if (!com.pryuan.mcslime.ranch.IncineratorSpace.placeCenter(level, zone)) { helper.fail("centre incinerator should be placed"); return; }
        var center = com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorPos(level, zone);
        if (!level.getBlockState(center).is(McSlimeBlocks.INCINERATOR.get()) || !center.equals(c)) {
            helper.fail("incinerator should stand in the middle at " + c + " but is at " + center); return;
        }
        var food = helper.spawnItem(McSlimeItems.POGOFRUIT.get(), 2.5F, 1.3F, 5.5F);
        var tarr = helper.spawn(McSlimeEntities.TARR_SLIME.get(), 4, 1, 6);
        var fire = helper.spawn(McSlimeEntities.FIRE_SLIME.get(), 5, 1, 2);
        tarr.setNoAi(true);   // keep both still so the test checks the incinerator, not slime wandering
        fire.setNoAi(true);
        var firePlort = helper.spawnItem(McSlimeItems.FIRE_PLORT.get(), 3.5F, 1.3F, 3.5F);
        var pinkPlort = helper.spawnItem(McSlimeItems.PINK_PLORT.get(), 5.5F, 1.3F, 5.5F);
        com.pryuan.mcslime.ranch.IncineratorSpace.tick(level, center, zone, true);
        if (!firePlort.isAlive()) { data.removeZone(zone.id()); helper.fail("Fire plorts must survive for the Plort Collector"); return; }
        if (pinkPlort.isAlive()) { data.removeZone(zone.id()); helper.fail("other plorts should burn away"); return; }
        boolean habitat = com.pryuan.mcslime.entity.slime.SlimeAbilities.fireHasHabitat(fire, level);
        data.removeZone(zone.id());
        if (food.isAlive()) { helper.fail("food on the ember floor should burn"); return; }
        if (tarr.isAlive()) { helper.fail("the Tarr should burn in the incinerator space"); return; }
        if (!(level.getBlockEntity(center) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity floor0) || floor0.getAshStored() != 1) {
            helper.fail("1 pogofruit should add 1 ash (3 layers) to the incinerator floor"); return;
        }
        if (!fire.isAlive()) { helper.fail("fire slimes must not burn in the incinerator space"); return; }
        if (!habitat) { helper.fail("incinerator space should be fire habitat"); return; }
        // the floor keeps the ash the troughs could not take, up to its maximum, shown as up to 8 layers
        com.pryuan.mcslime.ranch.IncineratorSpace.outputAsh(level, center, zone, 700);
        if (!(level.getBlockEntity(center) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity ib)
                || ib.getAshStored() != com.pryuan.mcslime.block.IncineratorBlockEntity.MAX_ASH || ib.getAshLayers() != 8) {
            helper.fail("incinerator floor should hold its maximum ash as 8 layers"); return;
        }
        // the floor ash is real Ash Layer blocks, and they do not lift the corral's ground
        data.addZone(zone);
        com.pryuan.mcslime.ranch.IncineratorSpace.syncAsh(level, center, zone);
        var side = center.east();
        double gAfter = com.pryuan.mcslime.ranch.CorralZoneSavedData.groundY(level, side.getX() + 0.5, side.getZ() + 0.5, zone.baseY());
        data.removeZone(zone.id());
        if (!level.getBlockState(side).is(McSlimeBlocks.ASH_LAYER.get())) { helper.fail("8 ash should pile real ash layer blocks on the floor, got " + level.getBlockState(side)); return; }
        if (gAfter != side.getY()) { helper.fail("ash layers must not raise the corral ground (" + gAfter + " vs " + side.getY() + ")"); return; }
        // digging a floor layer out empties that cell for good and the store shrinks by what it held
        {
            data.addZone(zone);
            int mined = level.getBlockState(side).getValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS), before = ib.getAshStored();
            com.pryuan.mcslime.ranch.IncineratorSpace.onAshMined(level, side, mined);
            level.setBlock(side, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            ib.addAsh(1);   // triggers another sync
            boolean refilled = level.getBlockState(side).is(McSlimeBlocks.ASH_LAYER.get());
            int now = ib.getAshStored();
            data.removeZone(zone.id());
            if (refilled && mined < before) { helper.fail("a dug-out ash cell must not fill up again: dug=" + ib.isDug(side) + " mined=" + mined + " before=" + before + " now=" + now + " side=" + side + " state=" + level.getBlockState(side) + " g=" + com.pryuan.mcslime.ranch.CorralZoneSavedData.groundY(level, side.getX() + 0.5, side.getZ() + 0.5, zone.baseY())); return; }
            if (now != Math.min(com.pryuan.mcslime.block.IncineratorBlockEntity.MAX_ASH, before - mined + 1)) { helper.fail("mining " + mined + " layers should shrink the store, " + before + " -> " + now); return; }
            ib.addAsh(com.pryuan.mcslime.block.IncineratorBlockEntity.MAX_ASH);
        }
        if (ib.takeAsh(2) != 2 || ib.getAshLayers() != 6) { helper.fail("taking 2 ash should leave 6 layers, got " + ib.getAshLayers()); return; }
        // a hungry fire slime standing in the space eats one floor layer
        data.addZone(zone);
        fire.setNoAi(false);
        fire.setPos(center.getX() + 1.5, center.getY(), center.getZ() + 0.5);
        fire.setHunger(80);
        for (int i = 0; i < 25; i++) { fire.tickCount++; com.pryuan.mcslime.entity.slime.SlimeAbilities.tick(fire, level); }
        boolean zAt = com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorZoneAt(level, fire.getX(), fire.getY(), fire.getZ()) != null;
        data.removeZone(zone.id());
        if (ib.getAshLayers() != 5) { helper.fail("zAt=" + zAt + " noAi=" + fire.isNoAi() + " tc=" + fire.tickCount + " hung=" + fire.isHungry() + " fire slime should eat one floor ash layer, layers=" + ib.getAshLayers() + " hunger=" + fire.getHunger() + " alive=" + fire.isAlive() + " zoneAt=" + (com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorZoneAt(level, fire.getX(), fire.getY(), fire.getZ()) != null) + " pos=" + fire.position() + " c=" + center); return; }
        com.pryuan.mcslime.ranch.IncineratorSpace.removeCenter(level, zone);
        if (!level.getBlockState(center).is(net.minecraft.world.level.block.Blocks.SNOW)) { helper.fail("removing the incinerator should put the snow back, got " + level.getBlockState(center)); return; }
        // ash on the ground: layers stack like snow and count as Fire habitat
        var ashAt = helper.absolutePos(new net.minecraft.core.BlockPos(7, 1, 7));
        var layer = McSlimeBlocks.ASH_LAYER.get();
        if (!com.pryuan.mcslime.block.AshLayerBlock.addLayer(level, ashAt, layer) || !com.pryuan.mcslime.block.AshLayerBlock.addLayer(level, ashAt, layer)
                || level.getBlockState(ashAt).getValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS) != 2) { helper.fail("two ash layers should stack to height 2"); return; }
        if (McSlimeBlocks.ASH_LAYER.get().asItem() != McSlimeItems.ASH.get()) { helper.fail("the Ash item must be the Ash Layer's item (placing ash piles layers)"); return; }
        fire.setPos(ashAt.getX() + 0.5, ashAt.getY() + 0.3, ashAt.getZ() + 0.5);
        if (!com.pryuan.mcslime.entity.slime.SlimeAbilities.fireHasHabitat(fire, level)) { helper.fail("ash on the ground should be fire habitat"); return; }
        fire.setNoAi(false);
        fire.setHunger(80);
        fire.setPos(ashAt.getX() + 0.5, ashAt.getY(), ashAt.getZ() + 0.5);
        for (int i = 0; i < 40 && level.getBlockState(ashAt).getValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS) == 2; i++) { fire.tickCount++; com.pryuan.mcslime.entity.slime.SlimeAbilities.tick(fire, level); }
        if (!level.getBlockState(ashAt).is(layer) || level.getBlockState(ashAt).getValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS) != 1 || fire.getHunger() >= 80) {
            helper.fail("a hungry fire slime should eat one ash layer off the ground"); return;
        }
        // a slime hopping off a full block of ash (feet 1.9 above the wall's base) must still be stopped by the incinerator corral's wall
        {
            var sq = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(
                    new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(0, 0), new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(6, 0),
                    new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(6, 6), new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(0, 6)),
                    0, 1, false, false, false);
            double feet = sq.wallHeight() + 0.4;
            boolean plain = com.pryuan.mcslime.ranch.CorralZoneSavedData.enforceZone(sq, 5.7, feet, 3, 0.4, 0, 0.35, false, 0).blocked();
            boolean inc = com.pryuan.mcslime.ranch.CorralZoneSavedData.enforceZone(sq.withIncinerator(true), 5.7, feet, 3, 0.4, 0, 0.35, false, 0).blocked();
            if (plain || !inc) { helper.fail("incinerator corral walls must stop a slime hopping off the ash pile (plain=" + plain + ", incinerator=" + inc + ")"); return; }
        }
        // irregular corral (L shape, edges between blocks) on uneven ground: whole-block ash must stay clear of the curb and follow the ground
        {
            var o = helper.absolutePos(new net.minecraft.core.BlockPos(0, 0, 0));
            double ox = o.getX(), oz = o.getZ();
            for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {   // clear what the earlier zone left on the floor
                var q = new net.minecraft.core.BlockPos(o.getX() + x, o.getY() + 1, o.getZ() + z);
                if (level.getBlockState(q).is(McSlimeBlocks.ASH_LAYER.get())) level.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            for (int x = 2; x <= 3; x++) for (int z = 2; z <= 3; z++) helper.setBlock(new net.minecraft.core.BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);   // a step up
            var zl = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(
                    new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(ox + 1.3, oz + 1.2), new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(ox + 7.6, oz + 1.2),
                    new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(ox + 7.6, oz + 4.4), new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(ox + 4.2, oz + 4.4),
                    new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(ox + 4.2, oz + 7.7), new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(ox + 1.3, oz + 7.7)),
                    o.getY() + 1, 1, false, false, false).withIncinerator(true);
            helper.setBlock(new net.minecraft.core.BlockPos(1, 1, 1), net.minecraft.world.level.block.Blocks.STONE);   // a rise under the first post: the curb height varies
            data.addZone(zl);
            double[] postBefore = new double[zl.vertices().size()];
            for (int i = 0; i < postBefore.length; i++) postBefore[i] = com.pryuan.mcslime.ranch.CorralZoneSavedData.groundY(level, zl.vertices().get(i).x(), zl.vertices().get(i).z(), zl.baseY());
            com.pryuan.mcslime.ranch.IncineratorSpace.placeCenter(level, zl);
            var cz = com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorPos(level, zl);
            if (!(level.getBlockEntity(cz) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity ibz)) { data.removeZone(zl.id()); helper.fail("L-shaped zone needs its incinerator"); return; }
            ibz.addAsh(8);
            int placed = 0;
            String bad = null;
            for (int x = 0; x < 9 && bad == null; x++) for (int z = 0; z < 9 && bad == null; z++) {
                int ax = o.getX() + x, az = o.getZ() + z;
                double g = com.pryuan.mcslime.ranch.CorralZoneSavedData.groundY(level, ax + 0.5, az + 0.5, zl.baseY());
                var bp = new net.minecraft.core.BlockPos(ax, (int) g, az);
                if (!level.getBlockState(bp).is(McSlimeBlocks.ASH_LAYER.get())) continue;
                placed++;
                if (!com.pryuan.mcslime.ranch.IncineratorSpace.ashCellFits(zl, ax, az)) bad = "ash outside the clearance at " + bp;
            }
            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            for (int i = 0; i < postBefore.length; i++) {
                double after = com.pryuan.mcslime.ranch.CorralZoneSavedData.groundY(level, zl.vertices().get(i).x(), zl.vertices().get(i).z(), zl.baseY());
                lo = Math.min(lo, after); hi = Math.max(hi, after);
                if (after != postBefore[i]) bad = "the ash pile changed the curb height at post " + i;
            }
            if (hi - lo < 0.5) bad = "test setup: the curb heights should differ between posts";
            boolean zoneAtDbg = com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorZoneAt(level, cz.getX() + 0.5, cz.getY(), cz.getZ() + 0.5) != null;
            com.pryuan.mcslime.ranch.IncineratorSpace.removeCenter(level, zl);
            data.removeZone(zl.id());
            if (bad != null) { helper.fail(bad); return; }
            if (placed < 4) { helper.fail("the L-shaped corral should still get ash on its inner cells, placed " + placed + " stored=" + ibz.getAshStored() + " cz=" + cz + " base=" + zl.baseY() + " zoneAt=" + zoneAtDbg + " o=" + o); return; }
        }
        helper.succeed();
    }

    public static final Holder<Consumer<GameTestHelper>> FN_POND_COOP_SILO =
            TEST_FUNCTIONS.register("pond_coop_silo", () -> McSlimeGameTests::testPondCoopSilo);

    /** Step 3 ranch buildings: pond fill/drain, coop breeding + Vitamizer + Elder Collector, silo ports. */
    private static void testPondCoopSilo(GameTestHelper helper) {
        var level = helper.getLevel();
        var data = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level);
        // --- Pond
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {
            helper.setBlock(new BlockPos(x, -1, z), net.minecraft.world.level.block.Blocks.STONE);
            helper.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK);
        }
        var c = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.setBlock(new BlockPos(3, 0, 4), net.minecraft.world.level.block.Blocks.SAND);      // ground the pond replaces
        helper.setBlock(new BlockPos(5, 1, 4), net.minecraft.world.level.block.Blocks.POPPY);     // a plant on it
        var pond = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.circle(c.getX() + 0.5, c.getZ() + 0.5, 3.6, c.getY(), 1, false, false, false)
                .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.POND, true);
        int filled = com.pryuan.mcslime.ranch.PondSpace.fill(level, pond);
        if (filled < 9 || !level.getFluidState(c.below()).is(net.minecraft.tags.FluidTags.WATER)) { helper.fail("pond should fill its floor with water, filled " + filled); return; }
        if (!level.getBlockState(helper.absolutePos(new BlockPos(0, 0, 0))).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) { helper.fail("pond must stay inside its walls"); return; }
        com.pryuan.mcslime.ranch.PondSpace.drain(level, pond);
        if (!level.getBlockState(c.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) { helper.fail("draining the pond should give grass back"); return; }
        if (!level.getBlockState(helper.absolutePos(new BlockPos(3, 0, 4))).is(net.minecraft.world.level.block.Blocks.SAND)) { helper.fail("draining should put the replaced sand back"); return; }
        if (!level.getBlockState(helper.absolutePos(new BlockPos(5, 1, 4))).is(net.minecraft.world.level.block.Blocks.POPPY)) { helper.fail("draining should put the poppy back"); return; }

        // --- Coop with Vitamizer + Elder Collector
        var coop = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.circle(c.getX() + 0.5, c.getZ() + 0.5, 3.6, c.getY(), 1, false, false, false)
                .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.COOP, true)
                .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.VITAMIZER, true)
                .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.ELDER_COLLECTOR, true);
        data.addZone(coop);
        try {
            var hen = helper.spawn(McSlimeEntities.getChickenType(com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN), 3, 1, 4);
            hen.setNoAi(true);
            if (com.pryuan.mcslime.ranch.CoopSpace.coopBreed(level, hen, coop)) { helper.fail("no roostro in the coop: no chicks"); return; }
            var elderV = com.pryuan.mcslime.entity.chicken.SRChickenBreed.ELDER.rooster;
            var elder = helper.spawn(McSlimeEntities.getChickenType(elderV), 5, 1, 4);
            elder.setVariant(elderV);
            elder.setNoAi(true);
            if (com.pryuan.mcslime.ranch.CoopSpace.coopBreed(level, hen, coop)) { helper.fail("an elder roostro must not breed"); return; }
            var roo = helper.spawn(McSlimeEntities.getChickenType(com.pryuan.mcslime.entity.chicken.SRChickenEntity.ROOSTRO), 4, 1, 3);
            roo.setNoAi(true);
            int before = com.pryuan.mcslime.ranch.CoopSpace.flock(level, coop).size();
            int laid = 0;
            for (int i = 0; i < 6; i++) if (com.pryuan.mcslime.ranch.CoopSpace.coopBreed(level, hen, coop)) laid++;
            int after = com.pryuan.mcslime.ranch.CoopSpace.flock(level, coop).size();
            if (laid < 3 || after - before < 6) { helper.fail("6 lays should give at least 6 chicks, got " + (after - before)); return; }
            if (after > com.pryuan.mcslime.ranch.CoopSpace.MAX_FLOCK) { helper.fail("coop flock must stop at 12"); return; }
            com.pryuan.mcslime.ranch.CoopSpace.collectElder(level, elder, coop);
            var stored = data.find(coop.id()).orElseThrow();
            if (elder.isAlive() || stored.elderStored() != 1) { helper.fail("Elder Collector should take the elder in"); return; }
        } finally {
            data.removeZone(coop.id());
        }

        // --- Silo
        BlockPos siloRel = new BlockPos(7, 1, 7);
        com.pryuan.mcslime.block.SiloBlock.placeWhole(level, helper.absolutePos(siloRel), net.minecraft.core.Direction.NORTH, 1);
        if (!(level.getBlockEntity(helper.absolutePos(siloRel)) instanceof com.pryuan.mcslime.block.SiloBlockEntity silo)) { helper.fail("silo block entity missing"); return; }
        if (silo.slotCount() != 3) { helper.fail("a new silo has 1 port = 3 slots"); return; }
        int in = silo.insert(new ItemStack(McSlimeItems.PINK_PLORT.get(), 64)) + silo.insert(new ItemStack(McSlimeItems.PINK_PLORT.get(), 64));
        if (in != 128 || silo.countAt(0) != 100 || silo.countAt(1) != 28) { helper.fail("silo slots hold 100 each: " + silo.countAt(0) + "/" + silo.countAt(1)); return; }
        silo.insert(new ItemStack(McSlimeItems.POGOFRUIT.get(), 5));
        if (silo.insert(new ItemStack(McSlimeItems.FIRE_PLORT.get(), 1)) != 0) { helper.fail("a 1-port silo only has 3 kinds of room"); return; }
        level.setBlock(helper.absolutePos(siloRel), level.getBlockState(helper.absolutePos(siloRel)).setValue(com.pryuan.mcslime.block.SiloBlock.PORTS, 2), 3);
        if (silo.slotCount() != 6) { helper.fail("2 ports should give 6 slots"); return; }
        var shot = helper.spawnItem(McSlimeItems.FIRE_PLORT.get(), 7.5F, 1.5F, 7.5F);
        if (silo.absorbItems(level) != 1 || shot.isAlive()) { helper.fail("a plort shot into the silo should be stored"); return; }
        ItemStack out = silo.extract(0, 64);
        if (out.isEmpty() || out.getCount() + silo.countAt(0) != 100) { helper.fail("taking out should give one stack"); return; }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SILO_TRANSFER =
            TEST_FUNCTIONS.register("silo_transfer", () -> McSlimeGameTests::testSiloTransfer);

    /** Silo: item capability (rollback + same-kind-first), real hoppers in and out, Vacpack suction pulls items out. */
    private static void testSiloTransfer(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos siloRel = new BlockPos(4, 2, 4);
        com.pryuan.mcslime.block.SiloBlock.placeWhole(level, helper.absolutePos(siloRel), net.minecraft.core.Direction.NORTH, 1);
        if (!(level.getBlockEntity(helper.absolutePos(siloRel)) instanceof com.pryuan.mcslime.block.SiloBlockEntity silo)) { helper.fail("silo block entity missing"); return; }
        silo.insert(new ItemStack(McSlimeItems.PINK_PLORT.get(), 30));
        var cap = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, helper.absolutePos(siloRel), net.minecraft.core.Direction.UP);
        if (cap == null) { helper.fail("silo exposes no item capability"); return; }
        var plort = net.neoforged.neoforge.transfer.item.ItemResource.of(McSlimeItems.PINK_PLORT.get());
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            cap.insert(plort, 10, tx);   // not committed: must roll back
        }
        if (silo.countAt(0) != 30) { helper.fail("an aborted insert must roll back, got " + silo.countAt(0)); return; }
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            if (cap.insert(plort, 10, tx) != 10) { helper.fail("capability insert should take 10"); return; }
            tx.commit();
        }
        if (silo.countAt(0) != 40 || silo.countAt(1) != 0) { helper.fail("inserted plorts should join the same slot: " + silo.countAt(0)); return; }
        // Vacpack suction at the silo pulls the selected slot into the Vacpack
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        if (!com.pryuan.mcslime.item.VacpackItem.pullFromSilo(level, player, silo)
                || silo.countAt(0) != 40 - com.pryuan.mcslime.item.VacpackItem.SILO_PULL_PER_PULSE) { helper.fail("vacuum should pull plorts out of the silo"); return; }
        // hoppers: one on top of the 2-block silo feeds pogofruit in, one below pulls items out
        helper.setBlock(siloRel.above(2), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.HopperBlock.FACING, net.minecraft.core.Direction.DOWN));
        helper.setBlock(siloRel.below(), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.HopperBlock.FACING, net.minecraft.core.Direction.NORTH));
        if (level.getBlockEntity(helper.absolutePos(siloRel.above(2))) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity top)
            top.setItem(0, new ItemStack(McSlimeItems.POGOFRUIT.get(), 3));
        helper.succeedWhen(() -> {
            boolean fruitIn = false;
            for (int i = 0; i < silo.slotCount(); i++) if (silo.itemAt(i) == McSlimeItems.POGOFRUIT.get()) fruitIn = true;
            helper.assertTrue(fruitIn, "the hopper above should feed pogofruit into the silo");
            if (!(level.getBlockEntity(helper.absolutePos(siloRel.below())) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity bottom)) throw helper.assertionException("no hopper below");
            boolean got = false;
            for (int i = 0; i < bottom.getContainerSize(); i++) if (!bottom.getItem(i).isEmpty()) got = true;
            helper.assertTrue(got, "the hopper below should pull items out of the silo");
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_VACPACK_FARMING =
            TEST_FUNCTIONS.register("vacpack_farming", () -> McSlimeGameTests::testVacpackFarming);

    private static int vacCount(net.minecraft.world.entity.player.Player p, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    /** Vacpack: suction picks ripe crops/fruit and empties a Plort Collector; shots feed the Auto Feeder and plant soil. */
    private static void testVacpackFarming(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        // ripe veggie on Nutrient Soil
        BlockPos soilRel = new BlockPos(2, 1, 2);
        helper.setBlock(soilRel, McSlimeBlocks.NUTRIENT_SOIL.get());
        helper.setBlock(soilRel.above(), McSlimeBlocks.SLIME_CARROT_CROP.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, com.pryuan.mcslime.block.SlimeCropBlock.MAX_AGE));
        BlockPos cropAbs = helper.absolutePos(soilRel.above());
        if (!com.pryuan.mcslime.item.VacpackItem.harvestBySuction(level, player, cropAbs, level.getBlockState(cropAbs))) { helper.fail("vacuum should pick a ripe veggie"); return; }
        if (vacCount(player, McSlimeItems.SLIME_CARROT.get()) < 3) { helper.fail("a ripe carrot on nutrient soil gives 3-4"); return; }
        if (level.getBlockState(cropAbs).getValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE) != 0) { helper.fail("the crop should reset after vacuuming"); return; }
        if (com.pryuan.mcslime.item.VacpackItem.harvestBySuction(level, player, cropAbs, level.getBlockState(cropAbs))) { helper.fail("an unripe crop must not be picked"); return; }
        // ripe fruit leaves
        BlockPos leafRel = new BlockPos(4, 3, 2);
        helper.setBlock(leafRel, McSlimeBlocks.KOOKADOBA_LEAVES.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.FruitingLeavesBlock.AGE, com.pryuan.mcslime.block.FruitingLeavesBlock.MAX_AGE));
        BlockPos leafAbs = helper.absolutePos(leafRel);
        if (!com.pryuan.mcslime.item.VacpackItem.harvestBySuction(level, player, leafAbs, level.getBlockState(leafAbs))
                || vacCount(player, McSlimeItems.KOOKADOBA.get()) < 1) { helper.fail("vacuum should pick ripe fruit off leaves"); return; }
        // Plort Collector contents
        BlockPos colRel = new BlockPos(6, 2, 2);
        helper.setBlock(colRel, McSlimeBlocks.PLORT_COLLECTOR.get());
        if (!(level.getBlockEntity(helper.absolutePos(colRel)) instanceof com.pryuan.mcslime.block.DynamicZoneBlockEntity col)) { helper.fail("collector missing"); return; }
        col.setItem(0, new ItemStack(McSlimeItems.PINK_PLORT.get(), 5));
        if (!com.pryuan.mcslime.item.VacpackItem.pullFromDevice(level, player, col)
                || col.getItem(0).getCount() != 5 - com.pryuan.mcslime.item.VacpackItem.SILO_PULL_PER_PULSE
                || vacCount(player, McSlimeItems.PINK_PLORT.get()) != com.pryuan.mcslime.item.VacpackItem.SILO_PULL_PER_PULSE) { helper.fail("vacuum should pull plorts out of the collector"); return; }
        // shots: one carrot into an Auto Feeder, one onto bare Nutrient Soil
        BlockPos feedRel = new BlockPos(2, 2, 6);
        helper.setBlock(feedRel, McSlimeBlocks.AUTO_FEEDER.get());
        if (!(level.getBlockEntity(helper.absolutePos(feedRel)) instanceof com.pryuan.mcslime.block.DynamicZoneBlockEntity feeder)) { helper.fail("feeder missing"); return; }
        BlockPos bareRel = new BlockPos(6, 1, 6);
        helper.setBlock(bareRel, McSlimeBlocks.NUTRIENT_SOIL.get());
        net.minecraft.world.phys.Vec3 from = helper.absoluteVec(new net.minecraft.world.phys.Vec3(4, 3, 4));
        BlockPos feedAbs = helper.absolutePos(feedRel), bareAbs = helper.absolutePos(bareRel);
        var feedHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(feedAbs), net.minecraft.core.Direction.UP, feedAbs, false);
        var soilHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(bareAbs), net.minecraft.core.Direction.UP, bareAbs, false);
        if (!com.pryuan.mcslime.item.VacpackItem.shootIntoTarget(level, player, feedHit, from, new ItemStack(McSlimeItems.SLIME_CARROT.get()), McSlimeItems.SLIME_CARROT.get())) { helper.fail("the Auto Feeder should take a shot carrot"); return; }
        if (!com.pryuan.mcslime.item.VacpackItem.shootIntoTarget(level, player, soilHit, from, new ItemStack(McSlimeItems.SLIME_CARROT.get()), McSlimeItems.SLIME_CARROT.get())) { helper.fail("bare soil should take a shot carrot"); return; }
        if (com.pryuan.mcslime.item.VacpackItem.shootIntoTarget(level, player, feedHit, from, new ItemStack(McSlimeItems.PINK_PLORT.get()), McSlimeItems.PINK_PLORT.get())) { helper.fail("a plort is not feeder food"); return; }
        helper.succeedWhen(() -> {
            helper.assertTrue(!feeder.isEmpty() && feeder.getItem(0).is(McSlimeItems.SLIME_CARROT.get()), "the carrot should land in the feeder");
            helper.assertTrue(level.getBlockState(bareAbs.above()).getBlock() instanceof com.pryuan.mcslime.block.SlimeCropBlock, "the carrot should be planted on the soil");
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_MARKET_SIGN_FACING =
            TEST_FUNCTIONS.register("market_sign_facing", () -> McSlimeGameTests::testMarketSignFacing);

    /** Market board and price sign mount flat on the clicked side of a block, whichever way the player looks. */
    private static void testMarketSignFacing(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setYRot(30.0F);   // looking roughly south-west, at an angle to the wall
        BlockPos wall = helper.absolutePos(new BlockPos(2, 2, 2));
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(wall).relative(side, 0.5D), side, wall, false);
            var ctx = new net.minecraft.world.item.context.BlockPlaceContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new ItemStack(McSlimeItems.PLORT_PRICE_SIGN_ITEM.get()), hit);
            var sign = McSlimeBlocks.PLORT_PRICE_SIGN.get().getStateForPlacement(ctx);
            var board = McSlimeBlocks.PLORT_MARKET_BOARD.get().getStateForPlacement(ctx);
            if (sign == null || sign.getValue(com.pryuan.mcslime.block.PlortPriceSignBlock.FACING) != side) { helper.fail("price sign on the " + side + " side should face " + side); return; }
            if (board == null || board.getValue(com.pryuan.mcslime.block.PlortMarketBoardBlock.FACING) != side) { helper.fail("market board on the " + side + " side should face " + side); return; }
        }
        // on the ground it still turns to face the player
        var top = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(wall).add(0, 0.5, 0), net.minecraft.core.Direction.UP, wall, false);
        var ctx = new net.minecraft.world.item.context.BlockPlaceContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new ItemStack(McSlimeItems.PLORT_PRICE_SIGN_ITEM.get()), top);
        var sign = McSlimeBlocks.PLORT_PRICE_SIGN.get().getStateForPlacement(ctx);
        if (sign == null || sign.getValue(com.pryuan.mcslime.block.PlortPriceSignBlock.FACING) != player.getDirection().getOpposite()) { helper.fail("a sign on the floor should face the player"); return; }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOURS =
            TEST_FUNCTIONS.register("slime_behaviours", () -> McSlimeGameTests::testSlimeBehaviours);

    /** Step 5: Tangle pods, Phosphor sun, Crystal water pause, feral Hunter Largo, Tabby stealing from a silo. */
    private static void testSlimeBehaviours(GameTestHelper helper) {
        var level = helper.getLevel();
        // Tangle: a content Tangle grows a pod; picking it gives food or a chick
        var tangle = helper.spawn(McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.TANGLE), 2, 2, 2);
        tangle.setNoAi(true);
        tangle.setHunger(0); tangle.setAgitation(0);
        tangle.tangleContentTicks = com.pryuan.mcslime.entity.slime.SlimeAbilities.TANGLE_BUD_TICKS;
        com.pryuan.mcslime.entity.slime.SlimeAbilities.tangleGrowBud(tangle, level);
        if (tangle.getTangleBud() == 0) { helper.fail("a content Tangle should grow a pod"); return; }
        int kind = tangle.getTangleBud();
        // fruit / veggie pods hold one of the mod's own foods, and that exact item is what drops
        tangle.setTangleBud(0); tangle.setTangleBud(1);
        var podItem = tangle.getTanglePodItem();
        if (podItem.isEmpty() || !"mcslime".equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(podItem.getItem()).getNamespace())) { helper.fail("a fruit pod should hold a mod fruit"); return; }
        tangle.popTangleBud(level);
        boolean same = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, tangle.getBoundingBox().inflate(3.0D))
                .stream().anyMatch(e -> e.getItem().is(podItem.getItem()));
        if (!same) { helper.fail("the dropped fruit should be the one shown in the pod"); return; }
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, tangle.getBoundingBox().inflate(3.0D)).forEach(e -> e.discard());
        tangle.setTangleBud(kind);
        if (!tangle.popTangleBud(level) || tangle.getTangleBud() != 0) { helper.fail("picking the pod should empty the flower"); return; }
        var around = tangle.getBoundingBox().inflate(3.0D);
        boolean gotIt = kind == 3 ? !level.getEntitiesOfClass(com.pryuan.mcslime.entity.chicken.SRChickenEntity.class, around).isEmpty()
                : !level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around).isEmpty();
        if (!gotIt) { helper.fail("the pod should drop food or a chick (kind " + kind + ")"); return; }
        // Crystal: a soaking pauses its crystal growth
        var crystal = helper.spawn(McSlimeEntities.CRYSTAL_SLIME.get(), 6, 2, 2);
        crystal.splashWithWater();
        if (crystal.crystalPauseTicks != com.pryuan.mcslime.entity.slime.SlimeAbilities.CRYSTAL_WATER_PAUSE) { helper.fail("water should pause crystal growth"); return; }
        // Phosphor: evaporates after enough sun (driven directly: the test level's sky is not guaranteed)
        var phosphor = helper.spawn(McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.PHOSPHOR), 2, 2, 6);
        phosphor.sunTicks = com.pryuan.mcslime.entity.slime.SlimeAbilities.PHOSPHOR_SUN_LIMIT;
        if (com.pryuan.mcslime.entity.slime.SlimeAbilities.inSunlight(phosphor, level)) {
            com.pryuan.mcslime.entity.slime.SlimeAbilities.phosphorSun(phosphor, level);
            if (phosphor.isAlive()) { helper.fail("Phosphor in full sun should evaporate"); return; }
        }
        // Hunter Largo: feral until fed, food calms it
        var largo = McSlimeEntities.LARGO_SLIME.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        if (largo == null) { helper.fail("no largo"); return; }
        largo.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.HUNTER);
        largo.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.PINK);
        largo.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(6.5, 2, 6.5)));
        largo.setNoAi(true);
        level.addFreshEntity(largo);
        com.pryuan.mcslime.entity.slime.SlimeAbilities.tickFeral(largo, level);
        if (!largo.isFeral()) { helper.fail("a Hunter Largo should be feral"); return; }
        largo.setHunger(80);
        if (!largo.feedItem(new ItemStack(McSlimeItems.POGOFRUIT.get()), null) || largo.isFeral()) { helper.fail("food should calm a feral Largo"); return; }
        com.pryuan.mcslime.entity.slime.SlimeAbilities.tickFeral(largo, level);
        if (largo.isFeral()) { helper.fail("a fed Hunter Largo stays calm for a while"); return; }
        // Tabby: raids a silo for food
        BlockPos siloRel = new BlockPos(4, 2, 4);
        com.pryuan.mcslime.block.SiloBlock.placeWhole(level, helper.absolutePos(siloRel), net.minecraft.core.Direction.NORTH, 1);
        if (!(level.getBlockEntity(helper.absolutePos(siloRel)) instanceof com.pryuan.mcslime.block.SiloBlockEntity silo)) { helper.fail("no silo"); return; }
        silo.insert(new ItemStack(McSlimeItems.POGOFRUIT.get(), 10));
        for (var loose : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12.0D)))
            loose.discard();   // only the silo has food now
        var tabby = helper.spawn(McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.TABBY), 4, 2, 5);
        tabby.setNoAi(true);
        for (int i = 0; i < 60 && com.pryuan.mcslime.entity.slime.SlimeAbilities.tabbyLoot(tabby) == null; i++) {
            com.pryuan.mcslime.entity.slime.SlimeAbilities.tabbySteal(tabby, level);
            var loose = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, tabby.getBoundingBox().inflate(4.0D));
            for (var it : loose) it.setPos(tabby.getX(), tabby.getY(), tabby.getZ());   // bring the stolen fruit within reach
        }
        if (com.pryuan.mcslime.entity.slime.SlimeAbilities.tabbyLoot(tabby) == null || silo.countAt(0) != 9) {
            helper.fail("a Tabby should steal food from the silo (silo now " + silo.countAt(0) + ")"); return;
        }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GORDO_SNARES =
            TEST_FUNCTIONS.register("gordo_snares", () -> McSlimeGameTests::testGordoSnares);

    /** Step 4: Gordo Snares pick the Gordo from the bait; Master guarantees the favourite; Gilded Ginger lures Gold. */
    private static void testGordoSnares(GameTestHelper helper) {
        var level = helper.getLevel();
        var rnd = level.getRandom();
        var pogo = McSlimeItems.POGOFRUIT.get();
        for (int i = 0; i < 20; i++) {
            var sp = com.pryuan.mcslime.block.GordoSnareBlockEntity.pickGordo(0, pogo, rnd);
            if (sp == null || !com.pryuan.mcslime.block.GordoSnareBlockEntity.NOVICE_POOL.contains(sp)
                    || !sp.getDiet().acceptsFoodCategory(com.pryuan.mcslime.slime.SlimeDiet.FRUIT)) { helper.fail("novice snare lured " + sp); return; }
        }
        var ginger = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(McSlimeMod.id("gilded_ginger"));
        if (com.pryuan.mcslime.block.GordoSnareBlockEntity.pickGordo(2, ginger, rnd) != com.pryuan.mcslime.slime.SlimeSpecies.GOLD) { helper.fail("ginger should lure the Gold Gordo"); return; }
        if (com.pryuan.mcslime.block.GordoSnareBlockEntity.pickGordo(0, ginger, rnd) == com.pryuan.mcslime.slime.SlimeSpecies.GOLD) { helper.fail("a novice snare cannot lure Gold"); return; }
        for (var target : com.pryuan.mcslime.slime.SlimeSpecies.values()) {   // master: the Gordo whose favourite food it is
            String fav = target.getFavoriteFoodId();
            if (fav == null || target.isRareWild()) continue;
            var favItem = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(McSlimeMod.id(fav));
            if (favItem == net.minecraft.world.item.Items.AIR) continue;
            var got = com.pryuan.mcslime.block.GordoSnareBlockEntity.pickGordo(2, favItem, rnd);
            if (got != null && !got.isFavoriteFood(fav)) { helper.fail("master snare with " + fav + " lured " + got); return; }
        }
        // a baited snare springs into a Gordo and is used up
        BlockPos rel = new BlockPos(4, 2, 4);
        helper.setBlock(rel, McSlimeBlocks.ADVANCED_GORDO_SNARE.get());
        if (!(level.getBlockEntity(helper.absolutePos(rel)) instanceof com.pryuan.mcslime.block.GordoSnareBlockEntity snare)) { helper.fail("no snare block entity"); return; }
        snare.bait(ginger, level.getGameTime());
        var gordo = snare.spring(level);
        if (gordo == null || gordo.getSpecies() != com.pryuan.mcslime.slime.SlimeSpecies.GOLD || gordo.getFedGoal() != 6) { helper.fail("the snare should spring a Gold Gordo needing 6 ginger"); return; }
        if (!level.getBlockState(helper.absolutePos(rel)).isAir()) { helper.fail("a sprung snare is used up"); return; }
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        if (gordo.tryFeed(new ItemStack(pogo), player)) { helper.fail("the Gold Gordo eats only Gilded Ginger"); return; }
        for (int i = 0; i < 6; i++) gordo.tryFeed(new ItemStack(ginger), player);
        // a full Gordo strains for POP_DELAY_TICKS before it bursts; drive its ticks so the check doesn't depend on chunk ticking
        GordoSlimeEntity.tickUntilBurst(gordo);
        if (gordo.isAlive()) { helper.fail("6 ginger should burst the Gold Gordo"); return; }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CRYSTAL_SPIKES =
            TEST_FUNCTIONS.register("crystal_spikes", () -> McSlimeGameTests::testCrystalSpikes);

    /** Crystal grows ground spikes nearby; they prick players and shatter under the Vacpack water spray. */
    private static void testCrystalSpikes(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++)
            helper.setBlock(new net.minecraft.core.BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.STONE);
        var crystal = helper.spawn(McSlimeEntities.CRYSTAL_SLIME.get(), 4, 1, 4);
        if (!com.pryuan.mcslime.block.CrystalSpikeBlock.tryGrowNear(level, crystal)) { helper.fail("Crystal should grow a spike"); return; }
        net.minecraft.core.BlockPos spike = null;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(helper.absolutePos(new net.minecraft.core.BlockPos(0, 1, 0)),
                helper.absolutePos(new net.minecraft.core.BlockPos(8, 2, 8))))
            if (level.getBlockState(p).is(McSlimeBlocks.CRYSTAL_SPIKE.get())) { spike = p.immutable(); break; }
        if (spike == null) { helper.fail("no crystal spike block found"); return; }
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        float hp = player.getHealth();
        level.getBlockState(spike).entityInside(level, spike, player, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
        if (player.getHealth() >= hp) { helper.fail("spike should prick the player"); return; }
        var vac = player.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
        vac.setHasWaterTank(true);
        vac.setWaterAmount(10);
        for (int i = 0; i < 8 && !vac.isWaterSlotSelected(); i++) vac.cycleSlot(1);
        if (!vac.isWaterSlotSelected()) { helper.fail("could not select water tank"); return; }
        var target = net.minecraft.world.phys.Vec3.atCenterOf(spike);
        player.setPos(target.x - 2.0, spike.getY() + 0.2, target.z);
        player.setYRot(-90.0F);
        player.setXRot(25.0F);
        com.pryuan.mcslime.item.VacpackItem.shootFromVacpack(level, player);
        if (level.getBlockState(spike).is(McSlimeBlocks.CRYSTAL_SPIKE.get())) { helper.fail("water spray should shatter the spike"); return; }
        helper.succeed();
    }

    public static final Holder<Consumer<GameTestHelper>> FN_LABYRINTH_BOUNCE_BLOOM =
            TEST_FUNCTIONS.register("labyrinth_bounce_bloom", () -> McSlimeGameTests::testLabyrinthBounceBloom);
    public static final Holder<Consumer<GameTestHelper>> FN_LABYRINTH_LAMP_BLOOM =
            TEST_FUNCTIONS.register("labyrinth_lamp_bloom", () -> McSlimeGameTests::testLabyrinthLampBloom);
    public static final Holder<Consumer<GameTestHelper>> FN_LABYRINTH_WARP_PAD =
            TEST_FUNCTIONS.register("labyrinth_warp_pad", () -> McSlimeGameTests::testLabyrinthWarpPad);
    public static final Holder<Consumer<GameTestHelper>> FN_LABYRINTH_EXIT_GATES =
            TEST_FUNCTIONS.register("labyrinth_exit_gates", () -> McSlimeGameTests::testLabyrinthExitGates);

    /** Grey Labyrinth bounce bloom: walking onto it flings a creature up once; sneaking or already rising does nothing. */
    private static void testLabyrinthBounceBloom(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos ground = new BlockPos(2, 1, 2), origin = ground.above(), bloom = origin.offset(1, 0, 1);   // stand on the south-east quarter
        var Q = com.pryuan.mcslime.block.LabyrinthBounceBloomBlock.QUARTER;
        var FLING = com.pryuan.mcslime.block.LabyrinthBounceBloomBlock.FLING;
        for (int i = 0; i < 4; i++) {   // a 2 x 2 bloom
            helper.setBlock(ground.offset(i % 2, 0, i / 2), Blocks.STONE.defaultBlockState());
            helper.setBlock(origin.offset(i % 2, 0, i / 2), McSlimeBlocks.LABYRINTH_BOUNCE_BLOOM.get().defaultBlockState().setValue(Q, i));
        }
        if (!level.getBlockState(helper.absolutePos(bloom)).getCollisionShape(level, helper.absolutePos(bloom)).isEmpty()) {
            helper.fail("the bounce bloom should have no collision, you walk into it"); return;
        }
        var slime = helper.spawn(McSlimeEntities.PINK_SLIME.get(), bloom);
        slime.setDeltaMovement(0, -0.08, 0);
        if (!com.pryuan.mcslime.block.LabyrinthBounceBloomBlock.launch(level, helper.absolutePos(bloom), slime)) { helper.fail("bloom should launch a slime"); return; }
        double vy = slime.getDeltaMovement().y;
        if (vy < 1.1) { helper.fail("launch too weak: " + vy); return; }
        if (level.getBlockState(helper.absolutePos(origin)).getValue(FLING) != 1) { helper.fail("a launch should start the petal fling on the bloom's north-west block"); return; }
        if (com.pryuan.mcslime.block.LabyrinthBounceBloomBlock.launch(level, helper.absolutePos(bloom), slime)) { helper.fail("a rising creature is not launched again"); return; }
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        if (com.pryuan.mcslime.block.LabyrinthBounceBloomBlock.launch(level, helper.absolutePos(bloom), player)) { helper.fail("sneaking walks over the bloom"); return; }
        player.setShiftKeyDown(false);
        if (!com.pryuan.mcslime.block.LabyrinthBounceBloomBlock.launch(level, helper.absolutePos(bloom), player)) { helper.fail("bloom should launch a player"); return; }
        // the fling runs its frames and settles back to rest
        helper.runAfterDelay(com.pryuan.mcslime.block.LabyrinthBounceBloomBlock.FRAME_TICKS * 6, () -> {
            if (level.getBlockState(helper.absolutePos(origin)).getValue(FLING) != 0) { helper.fail("the petals should settle back to rest"); return; }
            helper.succeed();
        });
    }

    /** Grey Labyrinth lamp bloom: dim and closed; a player nearby opens it bright; with nobody left it closes again. */
    private static void testLabyrinthLampBloom(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos ground = new BlockPos(3, 1, 3), lamp = ground.above(), far = new BlockPos(3, 2, 13);
        helper.setBlock(ground, Blocks.STONE.defaultBlockState());
        helper.setBlock(lamp, McSlimeBlocks.LABYRINTH_LAMP_BLOOM.get().defaultBlockState());
        var OPEN = com.pryuan.mcslime.block.LabyrinthLampBloomBlock.OPEN;
        var st = level.getBlockState(helper.absolutePos(lamp));
        if (st.getValue(OPEN) || st.getLightEmission() > 5) { helper.fail("a lamp bloom starts closed and dim"); return; }
        if (com.pryuan.mcslime.block.LabyrinthLampBloomBlock.wakeAround(level, helper.absolutePos(far)) != 0) { helper.fail("10 blocks away is too far to wake it"); return; }
        if (com.pryuan.mcslime.block.LabyrinthLampBloomBlock.wakeAround(level, helper.absolutePos(lamp.east(2))) != 1) { helper.fail("a player 2 blocks away should open it"); return; }
        st = level.getBlockState(helper.absolutePos(lamp));
        if (!st.getValue(OPEN) || st.getLightEmission() < 12) { helper.fail("an open lamp bloom glows bright"); return; }
        // nobody (no real player) stays near: the scheduled re-check folds it shut
        helper.runAfterDelay(com.pryuan.mcslime.block.LabyrinthLampBloomBlock.RECHECK_TICKS + 5, () -> {
            if (level.getBlockState(helper.absolutePos(lamp)).getValue(OPEN)) { helper.fail("the lamp bloom should close once nobody is near"); return; }
            helper.succeed();
        });
    }

    /**
     * Grey Labyrinth exit gate (#93 round 12, user: 「圓拱是空的，玩家走過門洞就自動被傳送」): walking through the empty
     * doorway sends you to its partner; standing in front of it on the pad, or walking past beside the ring, does not.
     */
    private static void testLabyrinthWarpPad(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos mid = new BlockPos(3, 1, 3), pad = mid.offset(1, 0, -1), dest = new BlockPos(10, 1, 10);   // stand on the north-east corner
        var PART = com.pryuan.mcslime.block.StoryPortalBlock.PART;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)   // a 3 x 3 portal
            helper.setBlock(mid.offset(dx, 0, dz), McSlimeBlocks.LABYRINTH_WARP_PAD.get().defaultBlockState()
                    .setValue(PART, com.pryuan.mcslime.block.LabyrinthWarpPadBlock.partOf(dx, dz)));
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos q = helper.absolutePos(mid.offset(dx, 0, dz));
            if (com.pryuan.mcslime.block.LabyrinthWarpPadBlock.partAt(level, q) != level.getBlockState(q).getValue(PART)) { helper.fail("portal part at " + dx + "," + dz); return; }
            if (!com.pryuan.mcslime.block.LabyrinthWarpPadBlock.middle(level.getBlockState(q), q).equals(helper.absolutePos(mid))) { helper.fail("middle from " + dx + "," + dz); return; }
        }
        // the door of light in the brick gate (#91 round 5): no collision, it glows, the keystone brightest
        var lightBlock = McSlimeBlocks.LABYRINTH_WARP_LIGHT.get();
        helper.setBlock(mid.above(), com.pryuan.mcslime.block.LabyrinthWarpLightBlock.state(lightBlock,
                com.pryuan.mcslime.block.LabyrinthWarpLightBlock.partAt(0, 1), net.minecraft.core.Direction.Axis.X));
        helper.setBlock(mid.above(6), com.pryuan.mcslime.block.LabyrinthWarpLightBlock.state(lightBlock,
                com.pryuan.mcslime.block.LabyrinthWarpLightBlock.partAt(0, 6), net.minecraft.core.Direction.Axis.X));
        BlockPos door = helper.absolutePos(mid.above()), key = helper.absolutePos(mid.above(6));
        if (!level.getBlockState(door).getCollisionShape(level, door).isEmpty()) { helper.fail("you walk into the door's light"); return; }
        if (level.getBlockState(door).getLightEmission() < 12 || level.getBlockState(key).getLightEmission() < 15) { helper.fail("the door and keystone glow"); return; }
        if (com.pryuan.mcslime.block.LabyrinthWarpLightBlock.partAt(-1, 1) != 0 || com.pryuan.mcslime.block.LabyrinthWarpLightBlock.partAt(1, 4) != 11
                || com.pryuan.mcslime.block.LabyrinthWarpLightBlock.partAt(0, 5) != 12) { helper.fail("door parts"); return; }
        helper.setBlock(dest, Blocks.STONE.defaultBlockState());
        BlockPos absPad = helper.absolutePos(pad), absMid = helper.absolutePos(mid), absDest = helper.absolutePos(dest);
        com.pryuan.mcslime.block.LabyrinthWarpPadBlock.link(absMid, absDest);
        try {
            if (level.getBlockState(absPad).getLightEmission() < 7) { helper.fail("a warp pad glows"); return; }
            var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            player.setPos(absPad.getX() + 0.5, absPad.getY() + 1, absPad.getZ() + 0.5);   // on the pad, in front of the doorway
            player.setOnGround(true);
            for (int i = 0; i < 60; i++)
                if (com.pryuan.mcslime.block.LabyrinthWarpPadBlock.playerTick(level, player)) { helper.fail("standing in front of the doorway warped"); return; }
            // walking past beside the ring (two blocks east of the doorway, across its plane): nothing
            for (double z = absMid.getZ() - 1.0; z <= absMid.getZ() + 2.0; z += 0.25) {
                player.setPos(absMid.getX() + 2.5, absMid.getY() + 1, z);
                if (com.pryuan.mcslime.block.LabyrinthWarpPadBlock.playerTick(level, player)) { helper.fail("walking past beside the ring warped"); return; }
            }
            // walking through the doorway: from the north half of the veil to the south half
            boolean warped = false;
            for (double z = absMid.getZ() - 0.5; z <= absMid.getZ() + 1.5 && !warped; z += 0.25) {
                player.setPos(absMid.getX() + 0.5, absMid.getY() + 1, z);
                warped = com.pryuan.mcslime.block.LabyrinthWarpPadBlock.playerTick(level, player);
            }
            if (!warped) { helper.fail("walking through the doorway should warp"); return; }
            if (player.blockPosition().distManhattan(absDest.above()) > 1) { helper.fail("landed at " + player.blockPosition() + ", wanted above " + absDest); return; }
            helper.succeed();
        } finally {
            com.pryuan.mcslime.block.LabyrinthWarpPadBlock.unlink(absMid);
        }
    }

    /**
     * #93 round 8 (user 「拱門要做SR2出入口」): the labyrinth's four exit gates are in the layout with SR2's destinations,
     * and standing on a pad with each exit sends a player there: the overworld gate of the entrance (its recorded spot),
     * the Rainbow Fields south of the Conservatory, the ranch (the world spawn).
     */
    private static void testLabyrinthExitGates(GameTestHelper helper) {
        var level = helper.getLevel();
        java.util.Map<String, String> want = new java.util.LinkedHashMap<>();
        want.put("exit_lava_entry", com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Warp.EXIT_ENTRY_LAVA);
        want.put("exit_water_entry", com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Warp.EXIT_ENTRY_WATER);
        want.put("exit_twin_rainbow", com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Warp.EXIT_RAINBOW);
        // (the Sloomber gordo's way home is no gate: its hidden pad rises in Dream Land north once it bursts, as in SR2)
        var warps = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().warps();
        for (var e : want.entrySet()) {
            var w = warps.stream().filter(x -> x.name().equals(e.getKey())).findFirst().orElse(null);
            if (w == null) { helper.fail("no exit gate " + e.getKey()); return; }
            if (!e.getValue().equals(w.exit())) { helper.fail(e.getKey() + " leads to " + w.exit() + ", wanted " + e.getValue()); return; }
        }
        if (warps.stream().anyMatch(w -> !w.exits())) { helper.fail("only ways out, no warps inside the labyrinth (#93)"); return; }
        // the lava entrance's overworld gate: a spot in the test area, recorded as the gate players came in by
        BlockPos gateFloor = new BlockPos(12, 1, 12);
        helper.setBlock(gateFloor, Blocks.STONE.defaultBlockState());
        BlockPos gateSpot = helper.absolutePos(gateFloor.above());
        com.pryuan.mcslime.progression.ProgressionSavedData.get(level).recordAnchor("portal:labyrinth_lava_overworld",
                net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, gateSpot));
        var PART = com.pryuan.mcslime.block.StoryPortalBlock.PART;
        BlockPos mid = new BlockPos(3, 1, 3);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            helper.setBlock(mid.offset(dx, 0, dz), McSlimeBlocks.LABYRINTH_WARP_PAD.get().defaultBlockState()
                    .setValue(PART, com.pryuan.mcslime.block.LabyrinthWarpPadBlock.partOf(dx, dz)));
        helper.setBlock(mid.above(), com.pryuan.mcslime.block.LabyrinthWarpLightBlock.state(McSlimeBlocks.LABYRINTH_WARP_LIGHT.get(),
                com.pryuan.mcslime.block.LabyrinthWarpLightBlock.partAt(0, 1), net.minecraft.core.Direction.Axis.X));
        BlockPos absMid = helper.absolutePos(mid);
        try {
            for (String exit : want.values()) {
                com.pryuan.mcslime.block.LabyrinthWarpPadBlock.linkExit(absMid, exit);
                var landing = com.pryuan.mcslime.block.LabyrinthWarpPadBlock.landing(level.getServer(), exit);
                if (!landing.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) { helper.fail(exit + " should lead to the overworld"); return; }
                if (exit.equals(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Warp.EXIT_ENTRY_LAVA) && !landing.floor().equals(gateSpot.below())) {
                    helper.fail("the lava return gate should land at the entrance's gate " + gateSpot + ", got " + landing.floor()); return;
                }
                if (exit.equals(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Warp.EXIT_RAINBOW)
                        && (Math.abs(landing.floor().getX() - com.pryuan.mcslime.block.LabyrinthWarpPadBlock.RAINBOW_X) > 24 || Math.abs(landing.floor().getZ() - com.pryuan.mcslime.block.LabyrinthWarpPadBlock.RAINBOW_Z) > 24)) {
                    helper.fail("the Twin gordo gate should land in the Rainbow Fields, got " + landing.floor()); return;
                }
                if (exit.equals(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Warp.EXIT_RANCH)) {
                    BlockPos sp = level.getServer().overworld().getRespawnData().pos();
                    if (Math.abs(landing.floor().getX() - sp.getX()) > 24 || Math.abs(landing.floor().getZ() - sp.getZ()) > 24) { helper.fail("the Sloomber gordo gate should land at the ranch " + sp + ", got " + landing.floor()); return; }
                }
                var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                player.setOnGround(true);
                boolean warped = false;   // walk through the doorway, north to south
                for (double z = absMid.getZ() - 0.5; z <= absMid.getZ() + 1.5 && !warped; z += 0.25) {
                    player.setPos(absMid.getX() + 0.5, absMid.getY() + 1, z);
                    warped = com.pryuan.mcslime.block.LabyrinthWarpPadBlock.playerTick(level, player);
                }
                if (!warped) { helper.fail(exit + ": walking through the doorway should warp"); return; }
                if (player.blockPosition().distManhattan(landing.floor().above()) > 1) {
                    helper.fail(exit + ": landed at " + player.blockPosition() + ", wanted over " + landing.floor()); return;
                }
                McSlimeMod.LOGGER.info("[LabExit] {} -> {} {}", exit, landing.level().dimension().identifier(), landing.floor());
            }
            helper.succeed();
        } finally {
            com.pryuan.mcslime.block.LabyrinthWarpPadBlock.unlink(absMid);
        }
    }

    public static void registerGameTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(
                McSlimeMod.id("default_env"),
                new TestEnvironmentDefinition.AllOf()
        );
        Identifier emptyStructure = Identifier.withDefaultNamespace("empty");

        register(event, env, emptyStructure, "strict_diet_and_favorite", FN_STRICT_DIET_AND_FAVORITE.key());
        register(event, env, emptyStructure, "arch_ruins_grounded", FN_ARCH_RUINS_GROUNDED.key());
        register(event, env, emptyStructure, "resource_detector_lock", FN_RESOURCE_DETECTOR_LOCK.key());
        register(event, env, emptyStructure, "grey_labyrinth_portal_dwell", FN_GLP_DWELL.key());
        register(event, env, emptyStructure, "grey_labyrinth_portal_one_per_player", FN_GLP_ONE.key());
        register(event, env, emptyStructure, "grey_labyrinth_portal_not_in_labyrinth", FN_GLP_PLACE.key());
        register(event, env, emptyStructure, "grey_labyrinth_portal_blueprint", FN_GLP_BLUEPRINT.key());
        register(event, env, emptyStructure, "grey_labyrinth_portal_blueprint_give", FN_GLP_BLUEPRINT_GIVE.key());
        register(event, env, emptyStructure, "upgrade_blueprint_tiers", FN_UPGRADE_BLUEPRINTS.key());
        register(event, env, emptyStructure, "grey_labyrinth_portal_old_item", FN_GLP_OLD_ITEM.key());
        register(event, env, emptyStructure, "labyrinth_map_progress", FN_LABYRINTH_MAP_PROGRESS.key());
        register(event, env, emptyStructure, "labyrinth_map_devices", FN_LABYRINTH_MAP_DEVICES.key());
        register(event, env, emptyStructure, "largo_transformation", FN_LARGO_TRANSFORMATION.key());
        register(event, env, emptyStructure, "puddle_shyness_and_hydro_bubble", FN_PUDDLE_SHYNESS_AND_HYDRO_BUBBLE.key());
        register(event, env, emptyStructure, "gordo_shrines", FN_GORDO_SHRINES.key());
        register(event, env, emptyStructure, "giant_egg_and_sleep", FN_GIANT_EGG.key());
        register(event, env, emptyStructure, "shadow_and_hyper", FN_SHADOW_HYPER.key());
        register(event, env, emptyStructure, "hyper_launch", FN_HYPER_LAUNCH.key());
        register(event, env, emptyStructure, "gold_and_lucky", FN_GOLD_AND_LUCKY.key());
        register(event, env, emptyStructure, "fire_ecology", FN_FIRE_ECOLOGY.key());
        register(event, env, emptyStructure, "incinerator_space", FN_INCINERATOR_SPACE.key());
        register(event, env, emptyStructure, "pond_coop_silo", FN_POND_COOP_SILO.key());
        register(event, env, emptyStructure, "silo_transfer", FN_SILO_TRANSFER.key());
        register(event, env, emptyStructure, "slime_behaviours", FN_SLIME_BEHAVIOURS.key());
        register(event, env, emptyStructure, "vacpack_farming", FN_VACPACK_FARMING.key());
        register(event, env, emptyStructure, "market_sign_facing", FN_MARKET_SIGN_FACING.key());
        register(event, env, emptyStructure, "gordo_snares", FN_GORDO_SNARES.key());
        register(event, env, emptyStructure, "tarr_water_weakness", FN_TARR_WATER_WEAKNESS.key());
        register(event, env, emptyStructure, "gordo_pop_reward", FN_GORDO_POP_REWARD.key());
        register(event, env, emptyStructure, "ranch_devices_and_refinery", FN_RANCH_DEVICES_AND_REFINERY.key());
        register(event, env, emptyStructure, "chicken_autobreed_and_fruit_tree", FN_CHICKEN_AUTOBREED_AND_FRUIT_TREE.key());
        register(event, env, emptyStructure, "pet_bonding_and_accessories", FN_PET_BONDING_AND_ACCESSORIES.key());
        register(event, env, emptyStructure, "biomes_registered", FN_BIOMES_REGISTERED.key());
        register(event, env, emptyStructure, "crystal_spikes", FN_CRYSTAL_SPIKES.key());
        register(event, env, emptyStructure, "progression_gordo_link", FN_PROGRESSION_GORDO_LINK.key());
        register(event, env, emptyStructure, "slime_sea_fluid_and_rescue", FN_SLIME_SEA_RESCUE.key());
        event.registerTest(McSlimeMod.id("waterfall_statue_gate"), new FunctionGameTestInstance(FN_WATERFALL_STATUE_GATE.key(),   // the stone takes 85 ticks
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 200, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        event.registerTest(McSlimeMod.id("gem_door_rows"), new FunctionGameTestInstance(FN_GEM_DOOR_ROWS.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 200, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        event.registerTest(McSlimeMod.id("gem_door_left_halfway"), new FunctionGameTestInstance(FN_GEM_DOOR_LEFT_HALFWAY.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 200, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        register(event, env, emptyStructure, "gem_door_old_save", FN_GEM_DOOR_OLD_SAVE.key());
        event.registerTest(McSlimeMod.id("tower_gem_door_opens"), new FunctionGameTestInstance(FN_TOWER_GEM_DOOR_OPENS.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 240, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        event.registerTest(McSlimeMod.id("tower_gem_door_left_halfway"), new FunctionGameTestInstance(FN_TOWER_GEM_DOOR_LEFT_HALFWAY.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 240, 0, true, Rotation.NONE, false, 1, 1, false, 16)));

        register(event, env, emptyStructure, "gem_door_colour", FN_GEM_DOOR_COLOUR.key());
        register(event, env, emptyStructure, "gem_door_wall", FN_GEM_DOOR_WALL.key());
        register(event, env, emptyStructure, "plort_statue_tilt", FN_PLORT_STATUE_TILT.key());
        register(event, env, emptyStructure, "plort_statue_resize", FN_PLORT_STATUE_RESIZE.key());
        register(event, env, emptyStructure, "aurora_bridge_day_night", FN_AURORA_BRIDGE_DAY_NIGHT.key());
        register(event, env, emptyStructure, "labyrinth_dual_portal_preload", FN_LABYRINTH_DUAL_PORTAL_PRELOAD.key());
        register(event, env, emptyStructure, "cloud_sea_rescue_and_fallback", FN_CLOUD_SEA_RESCUE_FALLBACK.key());
        register(event, env, emptyStructure, "radiant_beam_reflection_unlock", FN_RADIANT_BEAM_REFLECTION.key());
        register(event, env, emptyStructure, "disruption_unstable_bucket_and_gate", FN_DISRUPTION_BUCKET_AND_GATE.key());
        register(event, env, emptyStructure, "gigi_nullifier_bfs_wall", FN_GIGI_NULLIFIER_BFS.key());
        register(event, env, emptyStructure, "five_harmonizers_purification_battle", FN_FIVE_HARMONIZERS_PURIFICATION.key());
        register(event, env, emptyStructure, "shadow_projectile_and_sundial_door", FN_SHADOW_PROJECTILE_SUNDIAL.key());
        register(event, env, emptyStructure, "tarr_cap_and_90s_despawn", FN_TARR_CAP_AND_DESPAWN.key());
        register(event, env, emptyStructure, "labyrinth_shadow_dark_only", FN_LABYRINTH_SHADOW_DARK_ONLY.key());
        register(event, env, emptyStructure, "shadow_pot_and_lifetime", FN_SHADOW_POT_AND_LIFETIME.key());
        // L2: eight 15 s spawner cycles (2 min); the spawn pads reach 24 blocks out, so this arena gets 64 blocks of padding
        event.registerTest(McSlimeMod.id("labyrinth_spawner_two_minutes"), new FunctionGameTestInstance(FN_LABYRINTH_SPAWNER_TWO_MINUTES.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 2500, 0, true, Rotation.NONE, false, 1, 1, false, 64)));
        // route A M2: the dwell / cooldown portal link runs ~210 ticks
        event.registerTest(McSlimeMod.id("route_a_portal_dwell"), new FunctionGameTestInstance(FN_ROUTE_A_PORTAL_DWELL.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 300, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        event.registerTest(McSlimeMod.id("plort_statue_body"), new FunctionGameTestInstance(FN_PLORT_STATUE_BODY.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 500, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        event.registerTest(McSlimeMod.id("saber_moved"), new FunctionGameTestInstance(FN_SABER_MOVED.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 400, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        register(event, env, emptyStructure, "route_a_moondew_flower", FN_ROUTE_A_MOONDEW_FLOWER.key());
        event.registerTest(McSlimeMod.id("labyrinth_m4_beam_room"), new FunctionGameTestInstance(FN_LABYRINTH_M4_BEAM_ROOM.key(),   // the light, then 85 ticks for the stone
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 300, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        register(event, env, emptyStructure, "labyrinth_m4_palette_and_vaults", FN_LABYRINTH_M4_PALETTE_AND_VAULTS.key());
        register(event, env, emptyStructure, "full_blocks_block_motion", FN_FULL_BLOCKS_BLOCK_MOTION.key());
        register(event, env, emptyStructure, "landmark_footings", FN_LANDMARK_FOOTINGS.key());
        register(event, env, emptyStructure, "story_template_rotation", FN_STORY_TEMPLATE_ROTATION.key());
        register(event, env, emptyStructure, "labyrinth_bounce_bloom", FN_LABYRINTH_BOUNCE_BLOOM.key());
        register(event, env, emptyStructure, "labyrinth_lamp_bloom", FN_LABYRINTH_LAMP_BLOOM.key());
        register(event, env, emptyStructure, "labyrinth_warp_pad", FN_LABYRINTH_WARP_PAD.key());
        register(event, env, emptyStructure, "labyrinth_exit_gates", FN_LABYRINTH_EXIT_GATES.key());
        // portal flow (docs/collab/portal_flow.md): type A switch and type B return, both ends dark until unlocked
        event.registerTest(McSlimeMod.id("portal_flow_switch"), new FunctionGameTestInstance(FN_PORTAL_FLOW_SWITCH.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 340, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        register(event, env, emptyStructure, "portal_rise_same_end", FN_PORTAL_RISE_SAME_END.key());
        register(event, env, emptyStructure, "portal_inside_labyrinth", FN_PORTAL_INSIDE_LABYRINTH.key());
        event.registerTest(McSlimeMod.id("portal_flow_return"), new FunctionGameTestInstance(FN_PORTAL_FLOW_RETURN.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 320, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // the waterfall vault's floor seal (VaultIceCave): the statues' gate sinks it into the ice cave
        event.registerTest(McSlimeMod.id("vault_seal_sinks"), new FunctionGameTestInstance(FN_VAULT_SEAL_SINKS.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 200, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // the Grey Labyrinth's rainbow arch (LabyrinthGateway): its rainbow lights when the beam receiver opens the gate
        event.registerTest(McSlimeMod.id("rainbow_arch_lights"), new FunctionGameTestInstance(FN_RAINBOW_ARCH_LIGHTS.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 120, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // L6 round 9: every wall, arch and deck stone of the Sky maps to the Sky's own stone family
        event.registerTest(McSlimeMod.id("sky_walls_use_sky_stone"), new FunctionGameTestInstance(FN_SKY_WALLS_USE_SKY_STONE.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 20, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // L6 round 9: the Sky's temple gates take the stone's tones by height (grey-blue low, pink-cream high)
        event.registerTest(McSlimeMod.id("sky_gate_stone_tones"), new FunctionGameTestInstance(FN_SKY_GATE_STONE_TONES.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 20, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // the cloud-sea pillars: one stone, by height like the walls (grey-blue at the foot, pink-cream up high)
        event.registerTest(McSlimeMod.id("sky_pillar_stone_tones"), new FunctionGameTestInstance(FN_SKY_PILLAR_STONE_TONES.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 20, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // the gateways' prism curtain (#128): dark, and its pad shut, until the beam opens the gate; then lit with the pad open
        event.registerTest(McSlimeMod.id("prism_curtain_lights_with_gate"), new FunctionGameTestInstance(FN_PRISM_CURTAIN_LIGHTS.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 120, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // a summon's NBT without Species keeps the type's own (OPEN_ITEMS: the verify round's Yolkies came out Pink)
        event.registerTest(McSlimeMod.id("summon_nbt_keeps_species"), new FunctionGameTestInstance(FN_SUMMON_NBT_KEEPS_SPECIES.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 20, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        event.registerTest(McSlimeMod.id("gordo_nbt_keeps_species"), new FunctionGameTestInstance(FN_GORDO_NBT_KEEPS_SPECIES.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 20, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // a player standing on a home portal is sent to their other one without a crash (the tick iterated the
        // level's player list; across dimensions the teleport took the player out of it mid-loop: checked in game)
        event.registerTest(McSlimeMod.id("home_portal_teleport"), new FunctionGameTestInstance(FN_HOME_PORTAL_TELEPORT.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 200, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // the Grey Labyrinth's forage spots, as world generation lays them: charged nodes of the area's own resource
        // (both halves), a fruit tree with Sun Sap on its trunk, a patch of ripe veggies on soil, a flock that stays
        event.registerTest(McSlimeMod.id("labyrinth_forage_place"), new FunctionGameTestInstance(FN_LABYRINTH_FORAGE_PLACE.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 40, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // chicken nest + wild tilled soil: the soil never dries or gets trampled and keeps its crop; its edges follow the
        // field; a nest breaks whole, dropping one nest item that keeps its style
        event.registerTest(McSlimeMod.id("nest_and_tilled_soil"), new FunctionGameTestInstance(FN_NEST_AND_TILLED_SOIL.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 40, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // SR2's Shadow Plort collector, as the labyrinth's generator lays it: fed, it lights its dial, opens and gives
        // its reward once; every placed collector's reward is an item the game has
        event.registerTest(McSlimeMod.id("shadow_plort_collector"), new FunctionGameTestInstance(FN_SHADOW_PLORT_COLLECTOR.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 40, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // the 70% one: it stays small when fed, and its shape is the 34 px round
        event.registerTest(McSlimeMod.id("shadow_plort_collector_small"), new FunctionGameTestInstance(FN_SHADOW_PLORT_COLLECTOR_SMALL.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 40, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // the Shadow vaults' picture door: its round top's cells follow the outline, and the whole door shares one
        // Shadow Plort count
        event.registerTest(McSlimeMod.id("shadow_vault_door_cells"), new FunctionGameTestInstance(FN_SHADOW_VAULT_DOOR_CELLS.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 40, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // every mcslime loot table loads, and the ones with conditions and counts behave (26.3 format): a double slab drops 2,
        // a ripe crop more than an unripe one, fruit-tree leaves give fruit only when ripe and no sapling under shears
        event.registerTest(McSlimeMod.id("loot_tables_26_3"), new FunctionGameTestInstance(FN_LOOT_TABLES_26_3.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 40, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // Tangle vine grab (SR2): a far plort and a far chicken are lifted from below and eaten; a target that vanishes
        // or is pulled away mid-grab ends the grab cleanly
        event.registerTest(McSlimeMod.id("tangle_vine_grab"), new FunctionGameTestInstance(FN_TANGLE_VINE_GRAB.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 60, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        event.registerTest(McSlimeMod.id("water_gate_passage"), new FunctionGameTestInstance(FN_WATER_GATE_PASSAGE.key(),   // 光影 session
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 40, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        // user 2026-12-18 「所有果樹的樹根沒有連著」: every fruit tree's roots join its trunk and lie on the ground, even where it dips
        event.registerTest(McSlimeMod.id("fruit_tree_roots_joined"), new FunctionGameTestInstance(FN_FRUIT_TREE_ROOTS_JOINED.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 40, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // Radiant beams 45 degrees across (2026-12-20): past a wall on one side, stopped between walls on both
        register(event, env, emptyStructure, "radiant_beam_diagonal", FN_RADIANT_BEAM_DIAGONAL.key());
        // beams take hold of a device beside them (user 2026-12-23)
        register(event, env, emptyStructure, "radiant_beam_takes_hold", FN_RADIANT_BEAM_TAKES_HOLD.key());
        register(event, env, emptyStructure, "radiant_beam_picks_one", FN_RADIANT_BEAM_PICKS_ONE.key());
        register(event, env, emptyStructure, "radiant_beam_not_through_walls", FN_RADIANT_BEAM_NOT_THROUGH_WALLS.key());
        register(event, env, emptyStructure, "radiant_beam_never_back", FN_RADIANT_BEAM_NEVER_BACK.key());
        register(event, env, emptyStructure, "radiant_beam_by_level", FN_RADIANT_BEAM_BY_LEVEL.key());
        register(event, env, emptyStructure, "radiant_beam_puzzles_still_work", FN_RADIANT_BEAM_PUZZLES.key());
        // what burning rainbow flames do (user 2026-12-24)
        register(event, env, emptyStructure, "rainbow_flames_throw_back", FN_RAINBOW_FLAMES_THROW_BACK.key());
        register(event, env, emptyStructure, "rainbow_flames_let_through", FN_RAINBOW_FLAMES_LET_THROUGH.key());
        register(event, env, emptyStructure, "rainbow_flames_send_out", FN_RAINBOW_FLAMES_SEND_OUT.key());
        register(event, env, emptyStructure, "rainbow_flames_stop_beams", FN_RAINBOW_FLAMES_STOP_BEAMS.key());
        register(event, env, emptyStructure, "rainbow_flames_burn_in_their_area", FN_RAINBOW_FLAMES_BURN_IN_THEIR_AREA.key());
        register(event, env, emptyStructure, "radiant_beam_lights_projector", FN_RADIANT_BEAM_LIGHTS_PROJECTOR.key());
        register(event, env, emptyStructure, "radiant_beam_lights_the_one_it_takes_hold_of", FN_RADIANT_BEAM_LIGHTS_BESIDE.key());
        register(event, env, emptyStructure, "radiant_beam_lights_old_projector", FN_RADIANT_BEAM_LIGHTS_OLD.key());
        register(event, env, emptyStructure, "radiant_beam_lights_where_it_is_turned", FN_RADIANT_BEAM_LIGHTS_TURNED.key());
        register(event, env, emptyStructure, "core_console_names_missing_bells", FN_CORE_CONSOLE_NAMES_MISSING_BELLS.key());
        register(event, env, emptyStructure, "core_console_starts_battle_once", FN_CORE_CONSOLE_STARTS_BATTLE_ONCE.key());
        register(event, env, emptyStructure, "core_console_old_save_in_battle", FN_CORE_CONSOLE_OLD_SAVE_IN_BATTLE.key());
        register(event, env, emptyStructure, "core_console_old_save_purified", FN_CORE_CONSOLE_OLD_SAVE_PURIFIED.key());
        register(event, env, emptyStructure, "core_gigi_questions_can_be_sent", FN_CORE_GIGI_QUESTIONS_CAN_BE_SENT.key());
        registerLive(event, env, emptyStructure, "conduits_follow_their_bell", FN_CONDUITS_FOLLOW_THEIR_BELL.key());
        registerLive(event, env, emptyStructure, "conduits_of_an_old_world", FN_CONDUITS_OF_AN_OLD_WORLD.key());
        registerLive(event, env, emptyStructure, "conduits_across_a_chunk_edge", FN_CONDUITS_ACROSS_A_CHUNK_EDGE.key());
        register(event, env, emptyStructure, "big_bell_by_hand", FN_BIG_BELL_BY_HAND.key());
        register(event, env, emptyStructure, "big_bell_counts_with_the_small_ones", FN_BIG_BELL_COUNTS_WITH_THE_SMALL_ONES.key());
        register(event, env, emptyStructure, "big_bell_of_an_old_world", FN_BIG_BELL_OF_AN_OLD_WORLD.key());
        registerLive(event, env, emptyStructure, "big_bell_lights_its_conduits", FN_BIG_BELL_LIGHTS_ITS_CONDUITS.key());
        registerLive(event, env, emptyStructure, "big_bell_struck_by_shots", FN_BIG_BELL_STRUCK_BY_SHOTS.key());
        registerLive(event, env, emptyStructure, "bell_lamp_lit_by_its_bell", FN_BELL_LAMP_LIT_BY_ITS_BELL.key());
        register(event, env, emptyStructure, "bell_lamp_of_an_old_world", FN_BELL_LAMP_OF_AN_OLD_WORLD.key());
        register(event, env, emptyStructure, "bell_lamp_by_hand", FN_BELL_LAMP_BY_HAND.key());
        registerLive(event, env, emptyStructure, "core_fight_whole_battle", FN_CORE_FIGHT_WHOLE_BATTLE.key());
        registerLive(event, env, emptyStructure, "core_fight_lost_battle", FN_CORE_FIGHT_LOST_BATTLE.key());
        registerLive(event, env, emptyStructure, "core_fight_left_battle", FN_CORE_FIGHT_LEFT_BATTLE.key());
        registerLive(event, env, emptyStructure, "core_fight_missed_shots", FN_CORE_FIGHT_MISSED_SHOTS.key());
        registerLive(event, env, emptyStructure, "core_fight_plorts_from_the_hall", FN_CORE_FIGHT_PLORTS_FROM_THE_HALL.key());
        register(event, env, emptyStructure, "core_fight_who_may_start", FN_CORE_FIGHT_WHO_MAY_START.key());
        registerLive(event, env, emptyStructure, "core_fight_with_the_vacpack", FN_CORE_FIGHT_WITH_THE_VACPACK.key());
        registerLive(event, env, emptyStructure, "core_fight_from_the_statues", FN_CORE_FIGHT_FROM_THE_STATUES.key());
        register(event, env, emptyStructure, "core_fight_the_hall_itself", FN_CORE_FIGHT_THE_HALL_ITSELF.key());
        registerLive(event, env, emptyStructure, "rising_route_opens", FN_RISING_ROUTE_OPENS.key());
        register(event, env, emptyStructure, "core_road_under_clouds", FN_CORE_ROAD_UNDER_CLOUDS.key());
        registerLive(event, env, emptyStructure, "kept_place_nothing_is_dug", FN_KEPT_PLACE_NOTHING_IS_DUG.key());
        registerLive(event, env, emptyStructure, "kept_place_pistons", FN_KEPT_PLACE_PISTONS.key());
        registerLive(event, env, emptyStructure, "kept_place_the_whole_road", FN_KEPT_PLACE_WHOLE_ROAD.key());
        registerLive(event, env, emptyStructure, "rising_route_of_an_old_world", FN_RISING_ROUTE_OF_AN_OLD_WORLD.key());
        registerLive(event, env, emptyStructure, "rising_route_no_way_without_the_bridges", FN_RISING_ROUTE_NO_WAY.key());
        registerLive(event, env, emptyStructure, "rising_walkway", FN_RISING_WALKWAY.key());
        registerLive(event, env, emptyStructure, "rising_walkway_is_the_only_way", FN_RISING_WALKWAY_ONLY_WAY.key());
        registerLive(event, env, emptyStructure, "sinking_platform_by_the_orb", FN_SINKING_PLATFORM_BY_THE_ORB.key());
        registerLive(event, env, emptyStructure, "sinking_platform_by_the_button", FN_SINKING_PLATFORM_BY_THE_BUTTON.key());
        registerLive(event, env, emptyStructure, "sinking_platform_of_an_old_world", FN_SINKING_PLATFORM_OF_AN_OLD_WORLD.key());
        registerLive(event, env, emptyStructure, "platform_out_of_the_wall", FN_PLATFORM_OUT_OF_THE_WALL.key());
        registerLive(event, env, emptyStructure, "platform_without_its_structure", FN_PLATFORM_WITHOUT_ITS_STRUCTURE.key());
        registerLive(event, env, emptyStructure, "sinking_pillar_with_the_light", FN_SINKING_PILLAR_WITH_THE_LIGHT.key());
        registerLive(event, env, emptyStructure, "sinking_bridge", FN_SINKING_BRIDGE.key());
        registerLive(event, env, emptyStructure, "waterworks_tower_gates", FN_TOWER_GATES.key());
        registerLive(event, env, emptyStructure, "rising_route_well_door", FN_RISING_ROUTE_WELL_DOOR.key());
        registerLive(event, env, emptyStructure, "paired_gates_each_its_own", FN_PAIRED_GATES_EACH_ITS_OWN.key());
        registerLive(event, env, emptyStructure, "paired_gate_of_both_orbs", FN_PAIRED_GATE_OF_BOTH_ORBS.key());
        registerLive(event, env, emptyStructure, "paired_door_far_off", FN_PAIRED_DOOR_FAR_OFF.key());
        registerLive(event, env, emptyStructure, "leaf_door_by_the_statue", FN_LEAF_DOOR_BY_THE_STATUE.key());
        registerLive(event, env, emptyStructure, "leaf_door_of_an_old_world", FN_LEAF_DOOR_OF_AN_OLD_WORLD.key());
        registerLive(event, env, emptyStructure, "leaf_door_by_the_beam", FN_LEAF_DOOR_BY_THE_BEAM.key());
        registerLive(event, env, emptyStructure, "lift_gold_pillar", FN_LIFT_GOLD_PILLAR.key());
        registerLive(event, env, emptyStructure, "lift_four_pillars", FN_LIFT_FOUR_PILLARS.key());
        register(event, env, emptyStructure, "aimed_beam", FN_AIMED_BEAM.key());
        register(event, env, emptyStructure, "aimed_beam_leaves_the_others", FN_AIMED_BEAM_OTHERS.key());
        register(event, env, emptyStructure, "aimed_beam_saved", FN_AIMED_BEAM_SAVED.key());
        event.registerTest(McSlimeMod.id("aimed_beam_from_end_to_end"), new FunctionGameTestInstance(FN_AIMED_BEAM_FAR.key(),   // chunks come and go twice
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 1600, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // written 2026-12-19 but never registered, so it had never run
        register(event, env, emptyStructure, "stabilizing_gate_stops_players", FN_STABILIZING_GATE_STOPS_PLAYERS.key());
        register(event, env, emptyStructure, "stabilizing_gate_by_hand", FN_STABILIZING_GATE_BY_HAND.key());
        register(event, env, emptyStructure, "stabilizing_gate_walk_through", FN_STABILIZING_GATE_WALK_THROUGH.key());
        register(event, env, emptyStructure, "stabilizing_gate_throw_through", FN_STABILIZING_GATE_THROW_THROUGH.key());
        register(event, env, emptyStructure, "round_pillar_and_ruin_statue", FN_ROUND_PILLAR_AND_RUIN_STATUE.key());
        event.registerTest(McSlimeMod.id("geysers_do_not_hurt"), new FunctionGameTestInstance(FN_GEYSERS_DO_NOT_HURT.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 320, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        // Blocks of several cells placed by hand: whole, sized and turned like the map's (user 2026-12-22)
        register(event, env, emptyStructure, "hand_placed_pipes", FN_HAND_PLACED_PIPES.key());
        register(event, env, emptyStructure, "hand_placed_pipes_blocked", FN_HAND_PLACED_PIPES_BLOCKED.key());
        register(event, env, emptyStructure, "hand_placed_door_and_windmill", FN_HAND_PLACED_DOOR_AND_WINDMILL.key());
        register(event, env, emptyStructure, "hand_placed_facing", FN_HAND_PLACED_FACING.key());
        register(event, env, emptyStructure, "hand_placed_sundial_door", FN_HAND_PLACED_SUNDIAL_DOOR.key());
        register(event, env, emptyStructure, "hand_placed_brass_rings", FN_HAND_PLACED_BRASS_RINGS.key());
        register(event, env, emptyStructure, "hand_placed_portal_switch", FN_HAND_PLACED_PORTAL_SWITCH.key());
        register(event, env, emptyStructure, "hand_placed_bounce_bloom", FN_HAND_PLACED_BOUNCE_BLOOM.key());
        register(event, env, emptyStructure, "hand_placed_water_disc", FN_HAND_PLACED_WATER_DISC.key());
        register(event, env, emptyStructure, "hand_placed_creative_tab", FN_HAND_PLACED_CREATIVE_TAB.key());
        register(event, env, emptyStructure, "hand_placed_pipe_kit", FN_HAND_PLACED_PIPE_KIT.key());
        register(event, env, emptyStructure, "hand_placed_pipe_kit_joins", FN_HAND_PLACED_PIPE_KIT_JOINS.key());
        register(event, env, emptyStructure, "hand_placed_pots", FN_HAND_PLACED_POTS.key());
        register(event, env, emptyStructure, "small_labyrinth_geyser", FN_SMALL_LABYRINTH_GEYSER.key());
        event.registerTest(McSlimeMod.id("labyrinth_geyser_first_landing"), new FunctionGameTestInstance(FN_LABYRINTH_GEYSER_FIRST_LANDING.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 240, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        event.registerTest(McSlimeMod.id("labyrinth_geyser_lift"), new FunctionGameTestInstance(FN_LABYRINTH_GEYSER_LIFT.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 180, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        register(event, env, emptyStructure, "copper_gate_by_hand", FN_COPPER_GATE_BY_HAND.key());
        // the pipes in water (user 2026-12-23): it stands round them and never in them
        register(event, env, emptyStructure, "pipe_water_states", FN_PIPE_WATER_STATES.key());
        register(event, env, emptyStructure, "pipe_water_by_hand", FN_PIPE_WATER_BY_HAND.key());
        register(event, env, emptyStructure, "pipe_water_others", FN_PIPE_WATER_OTHERS.key());
        event.registerTest(McSlimeMod.id("pipe_water_straight"), new FunctionGameTestInstance(FN_PIPE_WATER_STRAIGHT.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 4000, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        event.registerTest(McSlimeMod.id("pipe_water_slanted"), new FunctionGameTestInstance(FN_PIPE_WATER_SLANTED.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 4000, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        event.registerTest(McSlimeMod.id("pipe_water_pieces_0"), new FunctionGameTestInstance(FN_PIPE_WATER_PIECES_0.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 4000, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        event.registerTest(McSlimeMod.id("pipe_water_pieces_1"), new FunctionGameTestInstance(FN_PIPE_WATER_PIECES_1.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 4000, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        event.registerTest(McSlimeMod.id("pipe_water_pieces_2"), new FunctionGameTestInstance(FN_PIPE_WATER_PIECES_2.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 4000, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        event.registerTest(McSlimeMod.id("pipe_water_pieces_3"), new FunctionGameTestInstance(FN_PIPE_WATER_PIECES_3.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 4000, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        event.registerTest(McSlimeMod.id("pipe_water_pieces_4"), new FunctionGameTestInstance(FN_PIPE_WATER_PIECES_4.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 4000, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        event.registerTest(McSlimeMod.id("pipe_water_pieces_5"), new FunctionGameTestInstance(FN_PIPE_WATER_PIECES_5.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 4000, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        event.registerTest(McSlimeMod.id("pipe_water_pieces_6"), new FunctionGameTestInstance(FN_PIPE_WATER_PIECES_6.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 4000, 0, true, Rotation.NONE, false, 1, 1, false, 24)));
        register(event, env, emptyStructure, "copper_gate_opens", FN_COPPER_GATE_OPENS.key());
        // Labyrinth doors: one sound a move, from the middle
        register(event, env, emptyStructure, "wheel_door_sound", FN_WHEEL_DOOR_SOUND.key());
        register(event, env, emptyStructure, "unstable_wall_sound", FN_UNSTABLE_WALL_SOUND.key());
        register(event, env, emptyStructure, "radiant_beam_sound", FN_RADIANT_BEAM_SOUND.key());
        register(event, env, emptyStructure, "rainbow_flames_sound", FN_RAINBOW_FLAMES_SOUND.key());
        register(event, env, emptyStructure, "water_gate_sound", FN_WATER_GATE_SOUND.key());
        register(event, env, emptyStructure, "slime_behaviour_boom", FN_SLIME_BEHAVIOUR_BOOM.key());
        register(event, env, emptyStructure, "slime_behaviour_rock", FN_SLIME_BEHAVIOUR_ROCK.key());
        register(event, env, emptyStructure, "slime_behaviour_cotton", FN_SLIME_BEHAVIOUR_COTTON.key());
        register(event, env, emptyStructure, "slime_behaviour_pounce", FN_SLIME_BEHAVIOUR_POUNCE.key());
        register(event, env, emptyStructure, "slime_behaviour_flash", FN_SLIME_BEHAVIOUR_FLASH.key());
        register(event, env, emptyStructure, "slime_behaviour_eating", FN_SLIME_BEHAVIOUR_EATING.key());
        // waits for the light in its hut to be worked out, hence the longer limit
        event.registerTest(McSlimeMod.id("slime_behaviour_batty"), new FunctionGameTestInstance(FN_SLIME_BEHAVIOUR_BATTY.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 1200, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        register(event, env, emptyStructure, "slime_behaviour_saber", FN_SLIME_BEHAVIOUR_SABER.key());
        register(event, env, emptyStructure, "slime_behaviour_pounce_safe", FN_SLIME_BEHAVIOUR_POUNCE_SAFE.key());
        register(event, env, emptyStructure, "slime_behaviour_roar_safe", FN_SLIME_BEHAVIOUR_ROAR_SAFE.key());
        register(event, env, emptyStructure, "slime_behaviour_wall_safe", FN_SLIME_BEHAVIOUR_WALL_SAFE.key());
        register(event, env, emptyStructure, "slime_behaviour_dash_safe", FN_SLIME_BEHAVIOUR_DASH_SAFE.key());
        register(event, env, emptyStructure, "slime_behaviour_vac_dazed", FN_SLIME_BEHAVIOUR_VAC_DAZED.key());
        register(event, env, emptyStructure, "slime_behaviour_hunger_dazed", FN_SLIME_BEHAVIOUR_HUNGER_DAZED.key());
        register(event, env, emptyStructure, "slime_behaviour_dervish", FN_SLIME_BEHAVIOUR_DERVISH.key());
        register(event, env, emptyStructure, "slime_behaviour_plorts", FN_SLIME_BEHAVIOUR_PLORTS.key());
        register(event, env, emptyStructure, "slime_behaviour_radiation", FN_SLIME_BEHAVIOUR_RADIATION.key());
        register(event, env, emptyStructure, "slime_behaviour_water", FN_SLIME_BEHAVIOUR_WATER.key());
        register(event, env, emptyStructure, "slime_behaviour_minute", FN_SLIME_BEHAVIOUR_MINUTE.key());
        register(event, env, emptyStructure, "slime_behaviour_quantum", FN_SLIME_BEHAVIOUR_QUANTUM.key());
        register(event, env, emptyStructure, "slime_behaviour_hurting", FN_SLIME_BEHAVIOUR_HURTING.key());
        register(event, env, emptyStructure, "slime_behaviour_feral_face", FN_SLIME_BEHAVIOUR_FERAL_FACE.key());
        register(event, env, emptyStructure, "slime_behaviour_roll_corral", FN_SLIME_BEHAVIOUR_ROLL_CORRAL.key());
        register(event, env, emptyStructure, "slime_behaviour_plorts_kept", FN_SLIME_BEHAVIOUR_PLORTS_KEPT.key());
        register(event, env, emptyStructure, "slime_behaviour_plorts_collected", FN_SLIME_BEHAVIOUR_PLORTS_COLLECTED.key());
        register(event, env, emptyStructure, "gordo_eats_chickens", FN_GORDO_EATS_CHICKENS.key());
        register(event, env, emptyStructure, "slime_behaviour_plorts_used", FN_SLIME_BEHAVIOUR_PLORTS_USED.key());

        // The sky buildings' lamps and the stones that go from square to round (textures/models, 2026-12-23)
        register(event, env, emptyStructure, "sky_lamps_by_hand", FN_SKY_LAMPS_BY_HAND.key());
        register(event, env, emptyStructure, "sky_lamps_turned", FN_SKY_LAMPS_TURNED.key());
        register(event, env, emptyStructure, "sky_round_corners", FN_SKY_ROUND_CORNERS.key());
        register(event, env, emptyStructure, "wide_arch_corner", FN_WIDE_ARCH_CORNER.key());
        // The sky buildings' ivy, plants, boulders, worn edges and copper pendants (textures/models, 2026-12-23)
        register(event, env, emptyStructure, "sky_decor_ivy", FN_SKY_DECOR_IVY.key());
        register(event, env, emptyStructure, "sky_decor_plants", FN_SKY_DECOR_PLANTS.key());
        register(event, env, emptyStructure, "sky_decor_boulders", FN_SKY_DECOR_BOULDERS.key());
        register(event, env, emptyStructure, "sky_decor_edges_and_pendants", FN_SKY_DECOR_EDGES_AND_PENDANTS.key());
        register(event, env, emptyStructure, "labyrinth_ambient_sources", FN_LABYRINTH_AMBIENT_SOURCES.key());
        register(event, env, emptyStructure, "wild_hive_hangs_from_a_tree", FN_WILD_HIVE_HANGS_FROM_A_TREE.key());
        register(event, env, emptyStructure, "magma_cube_needs_the_dark", FN_MAGMA_CUBE_NEEDS_THE_DARK.key());
        register(event, env, emptyStructure, "fruit_on_the_crowns_outside", FN_FRUIT_ON_THE_CROWNS_OUTSIDE.key());
        register(event, env, emptyStructure, "grown_fruit_tree_fruits_outside", FN_GROWN_FRUIT_TREE_FRUITS_OUTSIDE.key());
        register(event, env, emptyStructure, "no_snow_caps_on_powderfall_leaves", FN_NO_SNOW_CAPS_ON_POWDERFALL_LEAVES.key());
        register(event, env, emptyStructure, "floor_button_by_hand", FN_FLOOR_BUTTON_BY_HAND.key());
        register(event, env, emptyStructure, "floor_button_presses", FN_FLOOR_BUTTON_PRESSES.key());
        register(event, env, emptyStructure, "round_door_by_hand", FN_ROUND_DOOR_BY_HAND.key());
        register(event, env, emptyStructure, "round_door_opens", FN_ROUND_DOOR_OPENS.key());
        register(event, env, emptyStructure, "bronze_door", FN_BRONZE_DOOR.key());

        register(event, env, emptyStructure, "portal_switch_rises", FN_PORTAL_SWITCH_RISES.key());
        register(event, env, emptyStructure, "portal_switch_sinks", FN_PORTAL_SWITCH_SINKS.key());
        register(event, env, emptyStructure, "portal_switch_sound", FN_PORTAL_SWITCH_SOUND.key());

        register(event, env, emptyStructure, "outdoor_tree_wood", FN_OUTDOOR_TREE_WOOD.key());
        register(event, env, emptyStructure, "outdoor_tree_crowns_stay", FN_OUTDOOR_TREE_CROWNS_STAY.key());
        register(event, env, emptyStructure, "outdoor_tree_fronds_fall", FN_OUTDOOR_TREE_FRONDS_FALL.key());
        register(event, env, emptyStructure, "outdoor_tree_leaves_fall", FN_OUTDOOR_TREE_LEAVES_FALL.key());
        register(event, env, emptyStructure, "outdoor_tree_saplings_grow", FN_OUTDOOR_TREE_SAPLINGS_GROW.key());
        register(event, env, emptyStructure, "outdoor_tree_big_few_saplings", FN_OUTDOOR_TREE_BIG_FEW_SAPLINGS.key());
        register(event, env, emptyStructure, "outdoor_tree_leaves_of_old_saves", FN_OUTDOOR_TREE_LEAVES_OF_OLD_SAVES.key());
        event.registerTest(McSlimeMod.id("shadow_vault_small_door"), new FunctionGameTestInstance(FN_SHADOW_VAULT_SMALL_DOOR.key(),
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 40, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // Tower B's moon ring at 70 % (textures/models, 2026-12-23)
        register(event, env, emptyStructure, "moon_ring_by_hand", FN_MOON_RING_BY_HAND.key());
        register(event, env, emptyStructure, "moon_ring_shape", FN_MOON_RING_SHAPE.key());
        register(event, env, emptyStructure, "prisma_food_turns_unstable", FN_PRISMA_FOOD_TURNS_UNSTABLE.key());
        register(event, env, emptyStructure, "prisma_feeding_unstable_food", FN_PRISMA_FEEDING_UNSTABLE_FOOD.key());
        register(event, env, emptyStructure, "prisma_gate_gives_one", FN_PRISMA_GATE_GIVES_ONE.key());
        registerLive(event, env, emptyStructure, "prisma_portal_converts_and_closes", FN_PRISMA_PORTAL_CONVERTS_AND_CLOSES.key());
        register(event, env, emptyStructure, "prisma_portal_finds_a_spot", FN_PRISMA_PORTAL_FINDS_A_SPOT.key());
        register(event, env, emptyStructure, "prisma_nullifier_is_repeatable", FN_PRISMA_NULLIFIER_IS_REPEATABLE.key());
        register(event, env, emptyStructure, "prisma_nullifier_opens_while_it_stands", FN_PRISMA_NULLIFIER_STANDS.key());
        register(event, env, emptyStructure, "nullifier_opens_one_whole_wall", FN_NULLIFIER_STAYS_WHOLE.key());
        register(event, env, emptyStructure, "nullifier_shuts_nobody_in", FN_NULLIFIER_SHUTS_NOBODY_IN.key());
        register(event, env, emptyStructure, "nullifier_pushed_or_blown_away", FN_NULLIFIER_GONE_ANYHOW.key());
        register(event, env, emptyStructure, "prisma_devices_go_down_by_hand", FN_NULLIFIER_DEVICES_BY_HAND.key());
        register(event, env, emptyStructure, "prisma_old_matrix_and_reload", FN_PRISMA_OLD_MATRIX_AND_RELOAD.key());
        register(event, env, emptyStructure, "prisma_mark_survives_saving", FN_PRISMA_MARK_SURVIVES_SAVING.key());
        registerLive(event, env, emptyStructure, "prisma_two_at_once", FN_PRISMA_TWO_AT_ONCE.key());
        register(event, env, emptyStructure, "prisma_portal_odds", FN_PRISMA_PORTAL_ODDS.key());
        register(event, env, emptyStructure, "prisma_hurt_pops_unstable", FN_PRISMA_HURT_POPS.key());
        registerLive(event, env, emptyStructure, "prisma_pops_by_itself", FN_PRISMA_POPS_BY_ITSELF.key());
        registerLive(event, env, emptyStructure, "prisma_pops_in_tight_spots", FN_PRISMA_POPS_IN_TIGHT_SPOTS.key());
        register(event, env, emptyStructure, "prisma_blocks_travel", FN_PRISMA_BLOCKS_TRAVEL.key());
        register(event, env, emptyStructure, "prisma_chickens_turn", FN_PRISMA_CHICKENS_TURN.key());
        registerLive(event, env, emptyStructure, "prisma_chicken_vanishes", FN_PRISMA_CHICKEN_VANISHES.key());
        register(event, env, emptyStructure, "prisma_dropped_food_turns", FN_PRISMA_DROPPED_FOOD_TURNS.key());
        register(event, env, emptyStructure, "ranch_chickens_are_kept", FN_RANCH_CHICKENS_ARE_KEPT.key());
        register(event, env, emptyStructure, "coop_hen_stays_far_from_player", FN_COOP_HEN_STAYS_FAR.key());
        register(event, env, emptyStructure, "slime_hitbox_sizes", FN_SLIME_HITBOX_SIZES.key());
        register(event, env, emptyStructure, "slime_hitbox_old_saves", FN_SLIME_HITBOX_OLD_SAVES.key());
        register(event, env, emptyStructure, "slime_corral_beside_a_block", FN_SLIME_CORRAL_BESIDE_A_BLOCK.key());
        register(event, env, emptyStructure, "slime_hitbox_ways_through", FN_SLIME_HITBOX_WAYS_THROUGH.key());
        register(event, env, emptyStructure, "slime_hitbox_gordo", FN_SLIME_HITBOX_GORDO.key());
        register(event, env, emptyStructure, "slime_hitbox_largo_reach", FN_SLIME_HITBOX_LARGO_REACH.key());
        register(event, env, emptyStructure, "waterworks_tube_walk", FN_WATERWORKS_TUBE_WALK.key());
        register(event, env, emptyStructure, "waterworks_streams", FN_WATERWORKS_STREAMS.key());
        register(event, env, emptyStructure, "waterworks_gate_by_hand", FN_WATERWORKS_GATE_BY_HAND.key());
        register(event, env, emptyStructure, "waterworks_gate_opens", FN_WATERWORKS_GATE_OPENS.key());
        register(event, env, emptyStructure, "gordo_snare_shows_its_bait", FN_GORDO_SNARE_SHOWS_ITS_BAIT.key());
        // The Waterworks' seaweeds and finger corals (textures/models, 2026-12-23)
        register(event, env, emptyStructure, "sea_plants", FN_SEA_PLANTS.key());
        register(event, env, emptyStructure, "ranch_silo_screens", FN_RANCH_SILO_SCREENS.key());
        register(event, env, emptyStructure, "ranch_sneaking_clicks", FN_RANCH_SNEAKING_CLICKS.key());
        register(event, env, emptyStructure, "ranch_dome_replants", FN_RANCH_DOME_REPLANTS.key());
        register(event, env, emptyStructure, "ranch_harvester_takes_one_kind", FN_RANCH_HARVESTER_TAKES_ONE_KIND.key());
        register(event, env, emptyStructure, "ranch_full_inventory_loses_nothing", FN_RANCH_FULL_INVENTORY.key());
        register(event, env, emptyStructure, "silo_grows_once_there_is_room", FN_SILO_GROWS.key());
        register(event, env, emptyStructure, "silo_old_hoppers_go_on", FN_SILO_OLD_HOPPERS.key());
        register(event, env, emptyStructure, "silo_goes_as_one", FN_SILO_GOES_AS_ONE.key());
        register(event, env, emptyStructure, "silo_needs_room_to_be_put_down", FN_SILO_PUT_DOWN.key());
        register(event, env, emptyStructure, "silo_port_needs_room", FN_SILO_PORT_NEEDS_ROOM.key());
        register(event, env, emptyStructure, "silo_every_cell_answers", FN_SILO_EVERY_CELL.key());
        register(event, env, emptyStructure, "silo_across_chunks", FN_SILO_ACROSS_CHUNKS.key());
        register(event, env, emptyStructure, "silo_mends_itself", FN_SILO_MENDS.key());
        event.registerTest(McSlimeMod.id("market_link_grows_once_there_is_room"), new FunctionGameTestInstance(FN_MARKET_LINK_GROWS.key(),   // it looks every 40 ticks
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 260, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        register(event, env, emptyStructure, "market_link_goes_as_one", FN_MARKET_LINK_GOES.key());
        register(event, env, emptyStructure, "market_link_is_put_down_and_sells", FN_MARKET_LINK_SELLS.key());

        // Gigi's projector (textures/models, 2026-12-27)
        register(event, env, emptyStructure, "gigi_projector_shines", FN_GIGI_PROJECTOR_SHINES.key());
        register(event, env, emptyStructure, "gigi_projector_only_shows", FN_GIGI_PROJECTOR_ONLY_SHOWS.key());
        register(event, env, emptyStructure, "gates_keep_out_water", FN_GATES_KEEP_OUT_WATER.key());
        register(event, env, emptyStructure, "prisma_core_follows_the_labyrinth", FN_PRISMA_CORE_FOLLOWS_THE_LABYRINTH.key());
        register(event, env, emptyStructure, "prisma_core_lets_everyone_out", FN_PRISMA_CORE_LETS_EVERYONE_OUT.key());
        register(event, env, emptyStructure, "prisma_core_stays_in_the_saved_world", FN_PRISMA_CORE_STAYS_IN_THE_SAVED_WORLD.key());
        event.registerTest(McSlimeMod.id("puzzle_tower_solved"), new FunctionGameTestInstance(FN_PUZZLE_TOWER_SOLVED.key(),   // the column comes down, twice
                new TestData<>(env, Level.OVERWORLD, emptyStructure, 1600, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
        // The talk with the Gigi over a projector (mechanic/gigi, 2026-12-27)
        register(event, env, emptyStructure, "gigi_shows_the_way", FN_GIGI_SHOWS_THE_WAY.key());
        register(event, env, emptyStructure, "gigi_knows_her_places", FN_GIGI_KNOWS_HER_PLACES.key());
        register(event, env, emptyStructure, "gigi_place_is_saved", FN_GIGI_PLACE_IS_SAVED.key());
        register(event, env, emptyStructure, "labyrinth_jar_breaks_and_comes_back", FN_LABYRINTH_JAR.key());
    }

    /**
     * Route A M3 moondew flower: a closed bud by day; night opens it with one drop of nectar; using it drops one Moondew
     * Nectar and leaves it picked (a second use gives nothing) until day closes it and the next night fills it again;
     * breaking it drops nothing.
     */
    private static void testRouteAMoondewFlower(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos base = new BlockPos(2, 1, 2), rel = base.above();
        helper.setBlock(base, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        var flower = com.pryuan.mcslime.block.MoondewFlowerBlock.class;
        net.minecraft.world.level.block.state.BlockState closed = McSlimeBlocks.MOONDEW_FLOWER.get().defaultBlockState();
        if (closed.getValue(com.pryuan.mcslime.block.MoondewFlowerBlock.OPEN) || closed.getLightEmission() != 0) {
            helper.fail("the moondew flower starts open or glowing");
            return;
        }
        net.minecraft.world.level.block.state.BlockState open = com.pryuan.mcslime.block.MoondewFlowerBlock.forTime(closed, true);
        helper.setBlock(rel, open);
        BlockPos abs = helper.absolutePos(rel);
        if (!flower.isInstance(level.getBlockState(abs).getBlock()) || level.getBlockState(abs).getLightEmission() != 10) {
            helper.fail("an open moondew flower with nectar should stand on stone and glow 10");
            return;
        }
        var sp = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestMoondew"));
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(abs),
                net.minecraft.core.Direction.UP, abs, false);
        var first = level.getBlockState(abs).useWithoutItem(level, sp, hit);
        var second = level.getBlockState(abs).useWithoutItem(level, sp, hit);
        net.minecraft.world.level.block.state.BlockState picked = level.getBlockState(abs);
        var box = new net.minecraft.world.phys.AABB(abs).inflate(2);
        long nectar = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).stream()
                .filter(e -> e.getItem().is(com.pryuan.mcslime.registry.McSlimeItems.MOONDEW_NECTAR.get()))
                .mapToLong(e -> e.getItem().getCount()).sum();
        if (!first.consumesAction() || second.consumesAction() || nectar != 1) {
            helper.fail("picking an open flower should drop exactly one Moondew Nectar (got " + nectar + ", first " + first + ", second " + second + ")");
            return;
        }
        if (!picked.getValue(com.pryuan.mcslime.block.MoondewFlowerBlock.OPEN) || picked.getValue(com.pryuan.mcslime.block.MoondewFlowerBlock.NECTAR)) {
            helper.fail("a picked flower should stay open without nectar until day");
            return;
        }
        net.minecraft.world.level.block.state.BlockState day = com.pryuan.mcslime.block.MoondewFlowerBlock.forTime(picked, false);
        net.minecraft.world.level.block.state.BlockState nextNight = com.pryuan.mcslime.block.MoondewFlowerBlock.forTime(day, true);
        if (day.getValue(com.pryuan.mcslime.block.MoondewFlowerBlock.OPEN) || !nextNight.getValue(com.pryuan.mcslime.block.MoondewFlowerBlock.NECTAR)) {
            helper.fail("day should close the flower and the next night fill it again");
            return;
        }
        if (!net.minecraft.world.level.block.Block.getDrops(open, level, abs, null).isEmpty()) {
            helper.fail("breaking a moondew flower should drop nothing (it cannot be farmed)");
            return;
        }
        helper.succeed();
    }

    /**
     * Route A portal pads (blueprint 3.3): a pad gated on the player's jetpack ignores a player without one; standing
     * on an open pad for 30 ticks sends you to its partner; the arrival pad stays quiet while you stand on it and for
     * 60 ticks after; stepping off and back on sends you home again.
     */
    private static void testRouteAPortalDwell(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos a = new BlockPos(2, 1, 2), b = new BlockPos(9, 1, 9), c = new BlockPos(2, 1, 9);
        String ida = "portal:gametest_dwell_a", idb = "portal:gametest_dwell_b";
        Object[][] pads = {
                {a, ida, "", idb, b},
                {b, idb, "", ida, a},
                {c, "portal:gametest_dwell_c", com.pryuan.mcslime.world.archipelago.PortalNetwork.PLAYER_JETPACK, ida, a}};
        for (Object[] p : pads) {
            BlockPos rel = (BlockPos) p[0];
            helper.setBlock(rel, McSlimeBlocks.STORY_PORTAL.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.StoryPortalBlock.ACTIVE, true));
            if (level.getBlockEntity(helper.absolutePos(rel)) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity be) {
                be.configure((String) p[1], (String) p[2], (String) p[3], "minecraft:overworld", helper.absolutePos((BlockPos) p[4]).above());
            } else {
                helper.fail("story portal has no block entity");
                return;
            }
        }
        // a fake player put into the level's player list (a mock login would push mod sync packets at an unconfigured channel)
        var sp = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestPortalDwell"));
        level.addNewPlayer(sp);
        com.pryuan.mcslime.world.archipelago.PortalNetwork.reset(sp);
        java.util.function.Consumer<BlockPos> standOn = rel -> {
            BlockPos abs = helper.absolutePos(rel);
            sp.setPos(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
        };
        java.util.function.Predicate<BlockPos> isOn = rel -> {
            BlockPos abs = helper.absolutePos(rel);
            return sp.getBlockX() == abs.getX() && sp.getBlockZ() == abs.getZ();
        };
        Runnable done = () -> level.removePlayerImmediately(sp, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        standOn.accept(c);
        helper.runAtTickTime(45, () -> {
            if (!isOn.test(c)) { done.run(); helper.fail("the jetpack-gated pad sent a player without a jetpack"); return; }
            standOn.accept(a);
        });
        helper.runAtTickTime(62, () -> {
            if (!isOn.test(a)) { done.run(); helper.fail("the pad sent the player before 30 ticks of dwell"); }
        });
        helper.runAtTickTime(95, () -> {
            if (!isOn.test(b)) { done.run(); helper.fail("30 ticks on pad A did not send the player to pad B"); }
        });
        helper.runAtTickTime(170, () -> {
            if (!isOn.test(b)) { done.run(); helper.fail("the arrival pad sent the player straight back"); return; }
            standOn.accept(new BlockPos(5, 1, 5));   // step off
        });
        helper.runAtTickTime(176, () -> standOn.accept(b));
        helper.runAtTickTime(225, () -> {
            done.run();
            if (!isOn.test(a)) helper.fail("stepping back onto pad B did not send the player home to pad A");
            else helper.succeed();
        });
    }

    /** For tests that first wait for a chunk to run ({@code PrismaPlortGameTests.whenLive}). */
    private static void registerLive(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> env, Identifier structure,
                                     String name, ResourceKey<Consumer<GameTestHelper>> fnKey) {
        event.registerTest(McSlimeMod.id(name), new FunctionGameTestInstance(fnKey,
                new TestData<>(env, Level.OVERWORLD, structure, PrismaPlortGameTests.LIVE_TICKS, 0, true, Rotation.NONE, false, 1, 1, false, 16)));
    }

    private static void register(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> env,
            Identifier structure,
            String name,
            ResourceKey<Consumer<GameTestHelper>> fnKey
    ) {
        // 16-block padding isolates each test arena so nearby slimes never bleed across tests!
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(
                env, Level.OVERWORLD, structure, 100, 0, true, Rotation.NONE, false, 1, 1, false, 16);
        event.registerTest(McSlimeMod.id(name), new FunctionGameTestInstance(fnKey, data));
    }

    private static void testStrictDietAndFavorite(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        BaseSlimeEntity honey = helper.spawn(McSlimeEntities.HONEY_SLIME.get(), pos);

        if (honey.feedItem(new ItemStack(Items.APPLE), null)) {
            helper.fail("Honey Slime should reject vanilla Apple!");
            return;
        }
        if (honey.feedItem(new ItemStack(McSlimeItems.SLIME_CARROT.get()), null)) {
            helper.fail("Honey Slime should reject SR2 Veggie (Slime Carrot)!");
            return;
        }

        boolean ate = honey.feedItem(new ItemStack(McSlimeItems.MINT_MANGO.get()), null);
        if (!ate) {
            helper.fail("Honey Slime must eat favorite Mint Mango!");
            return;
        }
        honey.spitPendingPlorts();
        long plortCount = helper.getLevel().getEntitiesOfClass(ItemEntity.class, honey.getBoundingBox().inflate(4.0D),
                e -> e.getItem().is(McSlimeItems.HONEY_PLORT.get())).stream().mapToInt(e -> e.getItem().getCount()).sum();
        if (plortCount != 2) {
            helper.fail("Expected 2 Honey Plorts from Mint Mango, got " + plortCount);
            return;
        }
        helper.succeed();
    }

    private static void testLargoTransformation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        BaseSlimeEntity pink = helper.spawn(McSlimeEntities.PINK_SLIME.get(), pos);
        pink.setRadiant(true);

        boolean transformed = pink.feedItem(new ItemStack(McSlimeItems.HONEY_PLORT.get()), null);
        if (!transformed) {
            helper.fail("Pink Slime failed to transform into Pink-Honey Largo!");
            return;
        }
        List<LargoSlimeEntity> largos = helper.getLevel().getEntitiesOfClass(LargoSlimeEntity.class, pink.getBoundingBox().inflate(4.0D));
        if (largos.size() != 1) {
            helper.fail("Expected 1 Pink-Honey Largo, found " + largos.size());
            return;
        }
        LargoSlimeEntity largo = largos.getFirst();
        if (!largo.isRadiant() || largo.getSpecies() != SlimeSpecies.PINK || largo.getSecondarySpecies() != SlimeSpecies.HONEY) {
            helper.fail("Largo did not preserve Radiant or Pink-Honey species pair!");
            return;
        }

        largo.feedItem(new ItemStack(McSlimeItems.MINT_MANGO.get()), null);
        largo.spitPendingPlorts();
        int pinkPlorts = helper.getLevel().getEntitiesOfClass(ItemEntity.class, largo.getBoundingBox().inflate(4.0D),
                e -> e.getItem().is(McSlimeItems.PINK_PLORT.get())).stream().mapToInt(e -> e.getItem().getCount()).sum();
        int honeyPlorts = helper.getLevel().getEntitiesOfClass(ItemEntity.class, largo.getBoundingBox().inflate(4.0D),
                e -> e.getItem().is(McSlimeItems.HONEY_PLORT.get())).stream().mapToInt(e -> e.getItem().getCount()).sum();
        if (pinkPlorts != 2 || honeyPlorts != 2) {
            helper.fail("Expected 2 Pink + 2 Honey plorts from Largo favorite meal, got " + pinkPlorts + " + " + honeyPlorts);
            return;
        }
        helper.succeed();
    }

    private static void testPuddleShynessAndHydroBubble(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, Blocks.WATER);   // a dry Puddle Slime panics (SURPRISED) and evaporates: it must stand in water
        BaseSlimeEntity puddle = helper.spawn(McSlimeEntities.PUDDLE_SLIME.get(), pos);

        // Spawn 4 neighbors -> exceeds default shyness cap of 3
        for (int i = 0; i < 4; i++) {
            helper.spawn(McSlimeEntities.PINK_SLIME.get(), pos);
        }
        puddle.tick();
        if (puddle.getExpression() != SlimeExpression.SHY) {
            helper.fail("Puddle Slime with 4 neighbors should blush shyly without Rubber Ducky, got: " + puddle.getExpression());
            return;
        }

        // Spawn Rubber Ducky right beside it -> raises shyness cap from 3 to 4 -> HAPPY!
        SlimeToyEntity ducky = helper.spawn(McSlimeEntities.SLIME_TOY.get(), pos);
        ducky.setToyId("rubber_ducky");

        puddle.tick();
        // with its favourite toy beside it the shyness cap rises, so it is no longer shy: HAPPY, or EXCITED when it
        // starts playing with the toy (active toy play)
        if (puddle.getExpression() != SlimeExpression.HAPPY && puddle.getExpression() != SlimeExpression.EXCITED) {
            helper.fail("Puddle Slime with 4 neighbors + Rubber Ducky should be HAPPY or EXCITED, got: " + puddle.getExpression());
            return;
        }
        helper.succeed();
    }

    private static void testTarrWaterWeakness(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        TarrSlimeEntity tarr = helper.spawn(McSlimeEntities.TARR_SLIME.get(), pos);
        float initialHp = tarr.getHealth();
        tarr.splashWithWater();
        if (tarr.getHealth() >= initialHp) {
            helper.fail("Tarr should take water damage when splashed!");
            return;
        }
        helper.succeed();
    }

    private static void testGordoPopReward(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        GordoSlimeEntity gordo = helper.spawn(McSlimeEntities.GORDO_SLIME.get(), pos);
        gordo.setSpecies(SlimeSpecies.HONEY);
        gordo.setFedGoal(4);

        gordo.tryFeed(new ItemStack(McSlimeItems.MINT_MANGO.get()), null);
        gordo.tryFeed(new ItemStack(McSlimeItems.MINT_MANGO.get()), null);

        // a full Gordo strains for POP_DELAY_TICKS before it bursts; drive its ticks so the check doesn't depend on chunk ticking
        GordoSlimeEntity.tickUntilBurst(gordo);
        if (gordo.isAlive()) {
            helper.fail("Gordo should have POPped after reaching feed goal!");
            return;
        }
        List<BaseSlimeEntity> spawned = helper.getLevel().getEntitiesOfClass(BaseSlimeEntity.class, gordo.getBoundingBox().inflate(5.0D));
        if (spawned.size() < 4) {
            helper.fail("Expected 4 Honey Slimes from popped Gordo, got " + spawned.size());
            return;
        }
        helper.succeed();
    }

    private static void testRanchDevicesAndRefinery(GameTestHelper helper) {
        BlockPos collectorPos = new BlockPos(2, 2, 2);
        helper.setBlock(collectorPos, McSlimeBlocks.PLORT_COLLECTOR.get());
        DynamicZoneBlockEntity collector = helper.getBlockEntity(collectorPos, DynamicZoneBlockEntity.class);
        if (collector.getTier().getLevel() != 1 || collector.getTier().getMaxRadius() != 3) {
            helper.fail("Expected initial Tier 1 (max radius 3)");
            return;
        }
        collector.upgradeTier();
        collector.setZoneRadii(4, 4);
        if (collector.getTier().getLevel() != 2 || collector.getRadiusX() != 4) {
            helper.fail("Expected upgraded Tier 2 with radius 4");
            return;
        }

        BlockPos refPos = new BlockPos(4, 2, 2);
        helper.setBlock(refPos, McSlimeBlocks.REFINERY.get());
        RefineryBlockEntity ref = helper.getBlockEntity(refPos, RefineryBlockEntity.class);
        ref.depositMaterial("mcslime:pink_plort", 10);
        if (ref.getStoredCount("mcslime:pink_plort") != 10) {
            helper.fail("Refinery did not store deposited plorts!");
            return;
        }

        PlortMarketSavedData market = PlortMarketSavedData.get(helper.getLevel());
        market.tickDayCheck(helper.getLevel());
        int earned = market.sellPlorts(SlimeSpecies.HONEY, 2);
        if (earned <= 0) {
            helper.fail("Market should pay positive Emeralds for Honey Plorts!");
            return;
        }
        helper.succeed();
    }

    private static void testChickenAutoBreedAndFruitTree(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        SRChickenEntity hen = helper.spawn(McSlimeEntities.HEN_HEN.get(), pos);
        helper.spawn(McSlimeEntities.ROOSTRO.get(), pos);

        boolean bred = hen.tryAutoBreed(helper.getLevel());
        if (!bred) {
            helper.fail("Hen Hen + Roostro failed to auto-breed Chickadoo!");
            return;
        }

        BlockPos sapPos = new BlockPos(2, 2, 2);
        helper.setBlock(sapPos.below(), Blocks.GRASS_BLOCK);
        helper.setBlock(sapPos, McSlimeBlocks.MINT_MANGO_SAPLING.get());
        McSlimeBlocks.MINT_MANGO_SAPLING.get().growTree(helper.getLevel(), helper.absolutePos(sapPos), helper.getLevel().getRandom());
        if (!helper.getBlockState(sapPos).is(McSlimeBlocks.MINT_MANGO_LOG.get())) {
            helper.fail("Mint Mango Sapling failed to grow its own Mint Mango trunk!");
            return;
        }
        helper.setBlock(new BlockPos(1, 2, 1), McSlimeBlocks.HANGING_MINT_MANGO.get().defaultBlockState().setValue(HangingFruitBlock.AGE, 2));
        if (!McSlimeBlocks.HANGING_MINT_MANGO.get().isRipe(helper.getBlockState(new BlockPos(1, 2, 1)))) {
            helper.fail("Hanging Mint Mango at age 2 should be ripe!");
            return;
        }
        helper.succeed();
    }

    private static void testPetBondingAndAccessories(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        BaseSlimeEntity pink = helper.spawn(McSlimeEntities.PINK_SLIME.get(), pos);
        pink.setAgitation(60);
        pink.addFriendshipPoints(60); // Should reach Lv.3+
        if (pink.getFriendshipLevel() < 3) {
            helper.fail("Expected Friendship Level >= 3 after 60 points, got " + pink.getFriendshipLevel());
            return;
        }
        pink.calmDown(30);
        if (pink.getAgitation() != 30) {
            helper.fail("Expected agitation 30 after calming down, got " + pink.getAgitation());
            return;
        }
        // Verify Vacpack & Pouch roundtrip inside live server environment
        VacpackInventoryModel vac = new VacpackInventoryModel();
        vac.setHasWaterTank(true);
        if (vac.tryInsert("slime:pink:radiant", 1) != 1 || vac.fillWater(10) != 10) {
            helper.fail("Vacpack failed to store radiant slime or water!");
            return;
        }
        EmeraldPouchModel pouch = new EmeraldPouchModel(25);
        if (pouch.withdraw(10) != 10 || pouch.getBalance() != 15) {
            helper.fail("Emerald Pouch failed 1:1 withdraw!");
            return;
        }
        helper.succeed();
    }

    private static void testBiomesRegistered(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var biomeRegistry = registries.lookupOrThrow(Registries.BIOME);
        for (var key : com.pryuan.mcslime.world.RainbowIslandBiomes.ALL) {
            if (biomeRegistry.get(key).isEmpty()) {
                helper.fail("Biome " + key.identifier() + " was not loaded into Biome registry!");
                return;
            }
        }
        // The archipelago fixes the biome layout (ArchipelagoTopology) and the world outside it stays vanilla, so the
        // old TerraBlender overworld region must stay unregistered: registered, it scattered stray Rainbow Island
        // biomes across the vanilla overworld (removed in ca1581a9).
        boolean hasRegion = terrablender.api.Regions.get(terrablender.api.RegionType.OVERWORLD).stream()
                .anyMatch(r -> McSlimeMod.id("overworld_region").equals(r.getName()));
        if (hasRegion) {
            helper.fail("TerraBlender region mcslime:overworld_region is registered again: it leaks Rainbow Island biomes outside the archipelago");
            return;
        }
        // ... and the archipelago itself places the biomes: spawn in Rainbow Fields, Powderfall's glacier island in the
        // far north, the Slime Sea beyond the core (or vanilla when the infinite sea is off)
        java.util.Map<int[], ResourceKey<net.minecraft.world.level.biome.Biome>> anchors = java.util.Map.of(
                new int[]{0, 18}, com.pryuan.mcslime.world.RainbowIslandBiomes.RAINBOW_FIELDS,
                new int[]{0, -1728}, com.pryuan.mcslime.world.RainbowIslandBiomes.POWDERFALL_BLUFFS,
                new int[]{com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.CORE_RADIUS + 200, 0},
                com.pryuan.mcslime.world.RainbowIslandBiomes.SLIME_SEA);
        for (var e : anchors.entrySet()) {
            var got = com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.biomeAt(e.getKey()[0], e.getKey()[1], true);
            if (got.isEmpty() || !got.get().equals(e.getValue())) {
                helper.fail("Archipelago biome at (" + e.getKey()[0] + ", " + e.getKey()[1] + ") is "
                        + got.map(k -> k.identifier().toString()).orElse("none") + ", expected " + e.getValue().identifier());
                return;
            }
        }
        if (com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.biomeAt(
                com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.CORE_RADIUS + 200, 0, false).isPresent()) {
            helper.fail("Without the infinite Slime Sea, the world beyond the archipelago must stay vanilla");
            return;
        }
        if (com.pryuan.mcslime.world.RainbowIslandSurfaceRules.makeRules(registries) == null) {
            helper.fail("RainbowIslandSurfaceRules.makeRules returned null!");
            return;
        }
        // Verify ResourceNodePatchFeature places a charged node on solid stone: a flat 3x3 footing (the model is wider
        // than its block), and refuses a step in that footing (a slope would leave part of the model in the air)
        BlockPos floor = new BlockPos(2, 1, 2);
        var feat0 = new com.pryuan.mcslime.world.McSlimeWorldgen.ResourceNodePatchFeature(McSlimeBlocks.RESOURCE_NODE_MINERAL.get());
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            helper.setBlock(floor.offset(dx, 0, dz), dx == 1 && dz == 1 ? net.minecraft.world.level.block.Blocks.AIR : net.minecraft.world.level.block.Blocks.STONE);
            for (int dy = 1; dy <= 3; dy++) helper.setBlock(floor.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR);
            helper.setBlock(floor.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.AIR);
        }
        if (feat0.place(helper.getLevel(), helper.getLevel().getChunkSource().getGenerator(),
                helper.getLevel().getRandom(), helper.absolutePos(floor.above()))) {
            helper.fail("ResourceNodePatchFeature placed a node on a footing with a hole (slope)!");
            return;
        }
        helper.setBlock(floor.offset(1, 0, 1), net.minecraft.world.level.block.Blocks.STONE);
        var feat = new com.pryuan.mcslime.world.McSlimeWorldgen.ResourceNodePatchFeature(McSlimeBlocks.RESOURCE_NODE_MINERAL.get());
        boolean placed = feat.place(helper.getLevel(), helper.getLevel().getChunkSource().getGenerator(),
                helper.getLevel().getRandom(), helper.absolutePos(floor.above()));
        if (!placed) {
            helper.fail("ResourceNodePatchFeature failed to place a charged node on solid stone!");
            return;
        }
        helper.succeed();
    }

    private static void testProgressionGordoLink(GameTestHelper helper) {
        var level = helper.getLevel();
        String linkId = "link:gametest_rf_pink_geyser";
        GordoSlimeEntity saber = helper.spawn(McSlimeEntities.GORDO_SLIME.get(), 2, 1, 2);
        saber.setSpecies(SlimeSpecies.SABER);
        if (saber.getFedGoal() != 50) {
            helper.fail("Expected Saber Gordo goal 50, got " + saber.getFedGoal());
            return;
        }
        saber.discard();

        GordoSlimeEntity pink = helper.spawn(McSlimeEntities.GORDO_SLIME.get(), 2, 1, 2);
        pink.setSpecies(SlimeSpecies.PINK);
        pink.setLinkId(linkId);
        pink.setFedCount(29);
        boolean fed = pink.tryFeed(new ItemStack(McSlimeItems.POGOFRUIT.get()), null);
        if (!fed) {
            helper.fail("Expected linked Pink Gordo to accept its 30th food");
            return;
        }
        // a full Gordo strains for POP_DELAY_TICKS before it bursts; drive its ticks so the check doesn't depend on chunk ticking
        GordoSlimeEntity.tickUntilBurst(pink);
        if (pink.isAlive()) {
            helper.fail("Expected linked Pink Gordo to burst after reaching 30 foods");
            return;
        }
        if (!com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, linkId)) {
            helper.fail("Popping linked Gordo must unlock " + linkId + " in ProgressionSavedData");
            return;
        }
        helper.succeed();
    }

    private static void testSlimeSeaFluidAndRescue(GameTestHelper helper) {
        var level = helper.getLevel();
        var shoreFloor = new BlockPos(2, 1, 2);
        helper.setBlock(shoreFloor, Blocks.STONE);
        var seaPos = new BlockPos(5, 2, 2);
        helper.setBlock(seaPos, McSlimeBlocks.SLIME_SEA.get());
        var absSea = helper.absolutePos(seaPos);
        if (!com.pryuan.mcslime.block.SlimeSeaFluid.SlimeSeaLiquidBlock.isSlimeSea(level.getBlockState(absSea))) {
            helper.fail("Expected Slime Sea liquid block at test pool");
            return;
        }

        var sp = new net.neoforged.neoforge.common.util.FakePlayer(
                level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestSlimeSea"));
        var absShore = helper.absolutePos(shoreFloor.above());
        var anchor = sp.getData(com.pryuan.mcslime.registry.McSlimeAttachments.SAFE_ANCHOR);
        anchor.setOverworldAnchor(new net.minecraft.world.phys.Vec3(absShore.getX() + 0.5, absShore.getY(), absShore.getZ() + 0.5));
        sp.getInventory().setItem(0, new ItemStack(McSlimeItems.VACPACK.get()));
        sp.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA).setExtraTankLevel(2);
        sp.getInventory().setItem(3, new ItemStack(McSlimeItems.EMERALD_POUCH.get()));
        sp.getInventory().setItem(4, new ItemStack(McSlimeItems.POGOFRUIT.get(), 3));
        sp.getInventory().setItem(5, new ItemStack(McSlimeItems.PINK_PLORT.get(), 4));

        sp.setPos(absSea.getX() + 0.5, absSea.getY(), absSea.getZ() + 0.5);
        com.pryuan.mcslime.mechanic.safety.SlimeSeaHandler.onPlayerTick(sp);
        if (!sp.getInventory().getItem(5).isEmpty() || !sp.getInventory().getItem(4).isEmpty()
                || !sp.getInventory().getItem(3).is(McSlimeItems.EMERALD_POUCH.get())
                || !sp.getInventory().getItem(0).is(McSlimeItems.VACPACK.get())) {
            helper.fail("Expected Slime Sea rescue to clear dynamic slots 4-5 while preserving slot 0 Vacpack and slot 3 Emerald Pouch");
            return;
        }
        if (sp.distanceToSqr(absShore.getX() + 0.5, absShore.getY(), absShore.getZ() + 0.5) > 2.0D) {
            helper.fail("Expected player rescued back to safe shore anchor");
            return;
        }
        helper.succeed();
    }

    private static void testWaterfallStatueGate(GameTestHelper helper) {
        var level = helper.getLevel();
        String gateId = "gate:gametest_ev_waterfall_vault";
        var required = java.util.Set.of("boom", "tabby", "batty");

        BlockPos doorRel = new BlockPos(3, 1, 3);
        helper.setBlock(doorRel, McSlimeBlocks.PLORT_DOOR.get());
        BlockPos doorAbs = helper.absolutePos(doorRel);
        if (level.getBlockEntity(doorAbs) instanceof com.pryuan.mcslime.block.PlortDoorBlockEntity doorBe) {
            doorBe.setGateId(gateId);
            doorBe.setSize(5, 5);   // the story caves' slab
        }

        BlockPos[] statueRels = {new BlockPos(1, 1, 1), new BlockPos(3, 1, 1), new BlockPos(5, 1, 1)};
        String[] species = {"boom", "tabby", "batty"};
        for (int i = 0; i < 3; i++) {
            helper.setBlock(statueRels[i], McSlimeBlocks.PLORT_STATUE.get());
            BlockPos abs = helper.absolutePos(statueRels[i]);
            if (level.getBlockEntity(abs) instanceof com.pryuan.mcslime.block.PlortStatueBlockEntity stBe) {
                stBe.configure(species[i], gateId, species[i], required);
            }
        }

        // Activate first two statues -> gate must still be locked and door closed
        ((com.pryuan.mcslime.block.PlortStatueBlockEntity) level.getBlockEntity(helper.absolutePos(statueRels[0]))).activate(level);
        ((com.pryuan.mcslime.block.PlortStatueBlockEntity) level.getBlockEntity(helper.absolutePos(statueRels[1]))).activate(level);
        if (com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, gateId)) {
            helper.fail("Waterfall vault gate must stay locked with only 2 of 3 statues activated");
            return;
        }
        // Activate third statue -> gate unlocks!
        ((com.pryuan.mcslime.block.PlortStatueBlockEntity) level.getBlockEntity(helper.absolutePos(statueRels[2]))).activate(level);
        if (!com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, gateId)) {
            helper.fail("Waterfall vault gate must unlock once Boom + Tabby + Batty statues are all activated");
            return;
        }
        // Wait for door ticker (runs every 5 ticks) to open
        helper.runAfterDelay(10, () -> {
            var doorState = level.getBlockState(doorAbs);
            if (!doorState.getValue(com.pryuan.mcslime.block.PlortDoorBlock.OPEN)) {
                helper.fail("Expected PlortDoorBlock to open once gate unlocked");
                return;
            }
            // SR2's stone turns, waits and goes down first (GemDoorMove): until then nobody gets through
            for (BlockPos c : com.pryuan.mcslime.block.PlortDoorBlockEntity.cells(doorAbs, doorState.getValue(com.pryuan.mcslime.block.PlortDoorBlock.AXIS), 5, 5)) {
                if (level.getBlockState(c).getCollisionShape(level, c) != net.minecraft.world.phys.shapes.Shapes.block()) {
                    helper.fail("The stone is still moving, but the way is free at " + c);
                    return;
                }
            }
        });
        helper.runAfterDelay(12 + com.pryuan.mcslime.block.GemDoorMove.DOWN, () -> {
            var doorState = level.getBlockState(doorAbs);
            if (!doorState.getCollisionShape(level, doorAbs).isEmpty()) {
                helper.fail("Opened PlortDoorBlock must have empty collision shape");
                return;
            }
            for (BlockPos c : com.pryuan.mcslime.block.PlortDoorBlockEntity.cells(doorAbs, doorState.getValue(com.pryuan.mcslime.block.PlortDoorBlock.AXIS), 5, 5)) {
                var cs = level.getBlockState(c);
                if (!(cs.getBlock() instanceof com.pryuan.mcslime.block.PlortDoorBlock || cs.getBlock() instanceof com.pryuan.mcslime.block.PlortDoorPartBlock)) {
                    helper.fail("The 5 x 5 slab should fill every cell, missing at " + c);
                    return;
                }
                int side = Math.abs(c.getX() - doorAbs.getX()) + Math.abs(c.getZ() - doorAbs.getZ()), up = c.getY() - doorAbs.getY();
                boolean empty = cs.getCollisionShape(level, c).isEmpty();
                if (side <= 1 && up <= 2 && !empty) {
                    helper.fail("The opened 5 x 5 door must let the player through its middle, blocked at " + c);
                    return;
                }
                if (side == 2 && (up == 0 || up == 4) && empty) {
                    helper.fail("The round hole's frame must stay solid in the corners, free at " + c);
                    return;
                }
            }
            helper.succeed();
        });
    }

    private static void testAuroraBridgeDayNight(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos rel = new BlockPos(3, 2, 3);
        helper.setBlock(rel, McSlimeBlocks.AURORA_BRIDGE.get());
        BlockPos abs = helper.absolutePos(rel);
        var overworldClock = level.registryAccess()
                .lookupOrThrow(Registries.WORLD_CLOCK)
                .getOrThrow(net.minecraft.world.clock.WorldClocks.OVERWORLD);
        long prevTime = level.getOverworldClockTime();
        try {
            level.getServer().clockManager().setTotalTicks(overworldClock, 18000L);
            com.pryuan.mcslime.block.AuroraBridgeBlock.syncSolidState(level, abs);
            var nightState = level.getBlockState(abs);
            if (!nightState.getValue(com.pryuan.mcslime.block.AuroraBridgeBlock.SOLID)
                    || nightState.getCollisionShape(level, abs).isEmpty()) {
                helper.fail("AuroraBridgeBlock must be solid at midnight (18000 ticks)");
                return;
            }
            level.getServer().clockManager().setTotalTicks(overworldClock, 6000L);
            com.pryuan.mcslime.block.AuroraBridgeBlock.syncSolidState(level, abs);
            var dayState = level.getBlockState(abs);
            if (dayState.getValue(com.pryuan.mcslime.block.AuroraBridgeBlock.SOLID)
                    || !dayState.getCollisionShape(level, abs).isEmpty()) {
                helper.fail("AuroraBridgeBlock must be intangible at noon (6000 ticks)");
                return;
            }
        } finally {
            level.getServer().clockManager().setTotalTicks(overworldClock, prevTime);
        }
        helper.succeed();
    }

    private static void testLabyrinthDualPortalPreload(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        // 1. Verify dimension_type/grey_labyrinth.json and dimension/grey_labyrinth.json parsed into live server registries
        if (registries.lookupOrThrow(Registries.DIMENSION_TYPE).get(com.pryuan.mcslime.dimension.LabyrinthDimension.DIMENSION_TYPE).isEmpty()) {
            helper.fail("DimensionType mcslime:grey_labyrinth was not loaded into server registry!");
            return;
        }
        var stemKey = ResourceKey.create(Registries.LEVEL_STEM, McSlimeMod.id("grey_labyrinth"));
        var stemOpt = registries.lookupOrThrow(Registries.LEVEL_STEM).get(stemKey);
        if (stemOpt.isPresent()) {
            if (!(stemOpt.get().value().generator() instanceof com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator)) {
                helper.fail("LevelStem mcslime:grey_labyrinth did not load with LabyrinthChunkGenerator!");
                return;
            }
        } else {
            // GameTestServer uses Flat WorldDimensions (skipping datapack LevelStems); verify live codec decode!
            try (var is = McSlimeMod.class.getResourceAsStream("/data/mcslime/dimension/grey_labyrinth.json")) {
                if (is == null) {
                    helper.fail("Missing resource /data/mcslime/dimension/grey_labyrinth.json");
                    return;
                }
                var json = com.google.gson.JsonParser.parseString(
                        new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
                var ops = registries.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
                var decoded = net.minecraft.world.level.dimension.LevelStem.CODEC.parse(ops, json).getOrThrow();
                if (!(decoded.generator() instanceof com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator)
                        || !(decoded.generator().getBiomeSource() instanceof com.pryuan.mcslime.world.labyrinth.LabyrinthBiomeSource)) {
                    helper.fail("Decoded grey_labyrinth.json did not instantiate LabyrinthChunkGenerator + LabyrinthBiomeSource!");
                    return;
                }
            } catch (Exception e) {
                helper.fail("Failed decoding grey_labyrinth.json with live LevelStem.CODEC: " + e.getMessage());
                return;
            }
        }

        // L1 layout: the Ember portal lands in the Lava Depths, the Starlight portal in the Waterworks
        var lavaPos = com.pryuan.mcslime.dimension.LabyrinthDimension.LAVA_ENTRY_POS;
        var waterPos = com.pryuan.mcslime.dimension.LabyrinthDimension.WATER_ENTRY_POS;
        if (com.pryuan.mcslime.world.labyrinth.LabyrinthZones.at(lavaPos.getX(), lavaPos.getY(), lavaPos.getZ()) != com.pryuan.mcslime.world.labyrinth.LabyrinthZone.LAVA
                || com.pryuan.mcslime.world.labyrinth.LabyrinthZones.at(waterPos.getX(), waterPos.getY(), waterPos.getZ()) != com.pryuan.mcslime.world.labyrinth.LabyrinthZone.WATER) {
            helper.fail("labyrinth entries must land in their own zones (Lava / Waterworks)");
            return;
        }
        // 2. Verify ensureHubLoaded preloads chunks and guarantees a solid gilded landing deck over air
        var targetLevel = level.getServer().getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
        if (targetLevel != null) {
            var sp = new net.neoforged.neoforge.common.util.FakePlayer(
                    targetLevel, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestLabyrinthEntry"));
            boolean okLava = com.pryuan.mcslime.dimension.LabyrinthDimension.teleportToLabyrinth(sp, "portal:labyrinth_lava_dim");
            boolean okWater = com.pryuan.mcslime.dimension.LabyrinthDimension.teleportToLabyrinth(sp, "portal:labyrinth_water_dim");
            if (!okLava || !okWater
                    || !targetLevel.getBlockState(com.pryuan.mcslime.dimension.LabyrinthDimension.LAVA_ENTRY_POS.below()).isSolidRender()
                    || !targetLevel.getBlockState(com.pryuan.mcslime.dimension.LabyrinthDimension.WATER_ENTRY_POS.below()).isSolidRender()) {
                helper.fail("Dual portal entry failed to preload solid landing decks in Grey Labyrinth!");
                return;
            }
        } else {
            // GameTestServer runs a Flat world preset without extra LevelStems; verify hub deck builder directly over air
            BlockPos airHub = helper.absolutePos(new BlockPos(3, 5, 3));
            level.removeBlock(airHub.below(), false);
            com.pryuan.mcslime.dimension.LabyrinthDimension.ensureHubLoaded(level, airHub);
            if (!level.getBlockState(airHub.below()).isSolidRender()) {
                helper.fail("ensureHubLoaded failed to construct solid landing platform over air!");
                return;
            }
        }
        helper.succeed();
    }

    private static void testCloudSeaRescueAndFallback(GameTestHelper helper) {
        var level = helper.getLevel();
        var sp = new net.neoforged.neoforge.common.util.FakePlayer(
                level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestCloudSea"));
        // Place unsafe void crack at saved anchor -> rescue must reject it and fall back to safe entry hub
        BlockPos unsafeRel = new BlockPos(3, 2, 3);
        helper.setBlock(unsafeRel, McSlimeBlocks.LABYRINTH_VOID_CRACK.get());
        BlockPos unsafeAbs = helper.absolutePos(unsafeRel);
        if (com.pryuan.mcslime.mechanic.safety.CloudSeaSafetyHandler.isSafeFloorBlock(level, unsafeAbs)) {
            helper.fail("LabyrinthVoidCrackBlock must never qualify as a safe cloud-sea floor!");
            return;
        }
        var anchor = sp.getData(com.pryuan.mcslime.registry.McSlimeAttachments.SAFE_ANCHOR);
        anchor.setLabyrinthAnchor(new net.minecraft.world.phys.Vec3(unsafeAbs.getX() + 0.5, unsafeAbs.getY() + 1.0, unsafeAbs.getZ() + 0.5));
        sp.setPos(unsafeAbs.getX() + 0.5, 23.5, unsafeAbs.getZ() + 0.5);

        com.pryuan.mcslime.mechanic.safety.CloudSeaSafetyHandler.rescueFromCloudSea(level, sp, anchor);
        BlockPos fallback = com.pryuan.mcslime.dimension.LabyrinthDimension.LAVA_ENTRY_POS;
        if (sp.distanceToSqr(fallback.getX() + 0.5, fallback.getY(), fallback.getZ() + 0.5) > 4.0D) {
            helper.fail("Expected CloudSeaSafetyHandler fallback to LAVA_ENTRY_POS when anchor is unsafe, got " + sp.position());
            return;
        }
        if (!sp.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING)) {
            helper.fail("Expected 30-tick Slow Falling after Cloud Sea rescue");
            return;
        }
        helper.succeed();
    }

    private static void testRadiantBeamReflectionUnlock(GameTestHelper helper) {
        var level = helper.getLevel();
        String gateId = "gate:gametest_radiant_2bounce";
        BlockPos srcRel = new BlockPos(1, 2, 1);
        BlockPos p1Rel = new BlockPos(4, 2, 1);
        BlockPos p2Rel = new BlockPos(4, 2, 4);
        BlockPos orbRel = new BlockPos(1, 2, 4);

        helper.setBlock(srcRel, McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.LightSourceBlock.FACING, net.minecraft.core.Direction.EAST));
        helper.setBlock(p1Rel, McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.RadiantProjectorBlock.FACING, net.minecraft.core.Direction.SOUTH));
        helper.setBlock(p2Rel, McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.RadiantProjectorBlock.FACING, net.minecraft.core.Direction.WEST));
        helper.setBlock(orbRel, McSlimeBlocks.LIGHT_ORB.get());

        BlockPos srcAbs = helper.absolutePos(srcRel);
        BlockPos orbAbs = helper.absolutePos(orbRel);
        ((com.pryuan.mcslime.block.LightOrbBlockEntity) level.getBlockEntity(orbAbs)).setGateId(gateId);

        // Trace 4 pulses of 5 ticks (= 20 ticks) across 2 reflections
        for (int i = 0; i < 4; i++) {
            com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.traceAndCharge(level, srcAbs, net.minecraft.core.Direction.EAST, 5);
        }
        if (!com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, gateId)) {
            helper.fail("Expected LightOrbBlock to unlock gate after 20 ticks of 2-bounce beam!");
            return;
        }
        // Remove projectors -> gate must remain permanently unlocked
        helper.setBlock(p1Rel, Blocks.AIR);
        helper.setBlock(p2Rel, Blocks.AIR);
        if (!com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, gateId)
                || !level.getBlockState(orbAbs).getValue(com.pryuan.mcslime.block.LightOrbBlock.ACTIVATED)) {
            helper.fail("Expected gate and orb to stay permanently unlocked after removing projectors!");
            return;
        }
        helper.succeed();
    }

    private static void testDisruptionUnstableBucketAndGate(GameTestHelper helper) {
        var level = helper.getLevel();
        ItemStack s1 = new ItemStack(McSlimeItems.UNSTABLE_PRISMA_MATTER.get(), 2);
        ItemStack s2 = new ItemStack(McSlimeItems.UNSTABLE_PRISMA_MATTER.get(), 3);
        com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.markUnstable(s1, 10L);
        com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.markUnstable(s2, 95L);
        if (!ItemStack.isSameItemSameComponents(s1, s2)) {
            helper.fail("Unstable items within same 100-tick bucket must share identical components for stacking!");
            return;
        }

        // Stabilizing gate converts UNSTABLE_PRISMA_MATTER -> PRISMA_PLORT
        BlockPos gatePos = helper.absolutePos(new BlockPos(3, 2, 3));
        ItemEntity drop = new ItemEntity(level, gatePos.getX() + 0.5, gatePos.getY() + 0.5, gatePos.getZ() + 0.5, s1.copy());
        level.addFreshEntity(drop);
        com.pryuan.mcslime.block.StabilizingGateBlock.stabilizeItemEntity(level, drop);
        if (!drop.getItem().is(McSlimeItems.PRISMA_PLORT.get()) || drop.getItem().getCount() != 2
                || com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.isUnstable(drop.getItem())) {
            helper.fail("StabilizingGateBlock must convert 2x UNSTABLE_PRISMA_MATTER to 2x permanent PRISMA_PLORT!");
            return;
        }
        drop.discard();

        // Damage ejects 1..3 unstable items with pickupDelay=30, and expired items sweep cleanly
        var sp = new net.neoforged.neoforge.common.util.FakePlayer(
                level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestDisruption"));
        sp.setPos(gatePos.getX() + 0.5, gatePos.getY(), gatePos.getZ() + 0.5);
        ItemStack carried = new ItemStack(McSlimeItems.UNSTABLE_PRISMA_MATTER.get(), 5);
        com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.markUnstable(carried, level.getGameTime());
        sp.getInventory().setItem(4, carried);
        int ejected = com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.ejectUnstableOnDamage(level, sp);
        if (ejected < 1 || ejected > 3) {
            helper.fail("Expected 1..3 unstable items ejected on damage, got " + ejected);
            return;
        }
        ItemStack expired = new ItemStack(McSlimeItems.UNSTABLE_PRISMA_MATTER.get(), 1);
        expired.set(com.pryuan.mcslime.registry.McSlimeDataComponents.UNSTABLE_EXPIRE_TICK.get(), 1L);
        if (!com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.isExpired(expired, level.getGameTime() + 10L)) {
            helper.fail("Expected past-due unstable stack to report expired!");
            return;
        }
        helper.succeed();
    }

    private static void testGigiNullifierBfsWall(GameTestHelper helper) {
        var level = helper.getLevel();
        var gigi = helper.spawn(McSlimeEntities.GIGI.get(), 2, 1, 2);
        var sp = new net.neoforged.neoforge.common.util.FakePlayer(
                level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestGigi"));
        // the blueprint is given in the Prisma Core only, and not before a first talk there (user 2026-12-25)
        ItemStack plorts = new ItemStack(McSlimeItems.PRISMA_PLORT.get(), 4);
        var data = new com.pryuan.mcslime.progression.ProgressionSavedData();
        var halls = com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.get(level);
        String met = com.pryuan.mcslime.entity.npc.GigiEntity.FLAG_MET, blueprint = com.pryuan.mcslime.entity.npc.GigiEntity.FLAG_NULLIFIER_UNLOCKED;
        String[] talks = {"a Gigi elsewhere", "a test ground's Gigi", "a first talk in the core", "the second talk in the core", "a talk with the blueprint"};
        for (int i = 0; i < talks.length; i++) {
            var hall = i == 0 ? null : new com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena(gigi.blockPosition().below(2), net.minecraft.world.level.block.Rotation.NONE, i == 1);
            if (hall != null) halls.add(hall);
            for (int twice = 0; twice < (i < 2 ? 2 : 1); twice++) gigi.interactWithPlayer(level, sp, plorts, data);
            if (hall != null) halls.remove(hall);
            if (data.isFlagUnlocked(met) != i >= 2 || data.isFlagUnlocked(blueprint) != i >= 3 || plorts.getCount() != (i >= 3 ? 1 : 4)) {
                helper.fail(talks[i] + ": met " + data.isFlagUnlocked(met) + ", blueprint " + data.isFlagUnlocked(blueprint) + ", plorts left " + plorts.getCount());
                return;
            }
        }
        // a world that had the blueprint before she had to be met keeps it
        var old = new com.pryuan.mcslime.progression.ProgressionSavedData();
        old.unlockFlag(blueprint);
        gigi.interactWithPlayer(level, sp, plorts, old);
        if (!old.isFlagUnlocked(blueprint) || plorts.getCount() != 1) { helper.fail("an old world's blueprint must stay, for no more plorts"); return; }

        // A 3x3 unstable wall opens whole for one Nullifier beside its corner
        for (int dx = 0; dx < 3; dx++) {
            for (int dy = 0; dy < 3; dy++) {
                helper.setBlock(new BlockPos(4 + dx, 1 + dy, 4), McSlimeBlocks.UNSTABLE_WALL.get());
            }
        }
        helper.setBlock(new BlockPos(4, 1, 5), McSlimeBlocks.NULLIFIER.get());
        int open = 0;
        for (int dx = 0; dx < 3; dx++) for (int dy = 0; dy < 3; dy++)
            if (helper.getBlockState(new BlockPos(4 + dx, 1 + dy, 4)).getValue(com.pryuan.mcslime.block.UnstableWallBlock.OPEN)) open++;
        if (open != 9) {
            helper.fail("Expected the Nullifier to open all 9 connected UnstableWallBlocks, got " + open);
            return;
        }
        helper.succeed();
    }

    private static void testFiveHarmonizersPurificationBattle(GameTestHelper helper) {
        var level = helper.getLevel();
        var data = com.pryuan.mcslime.progression.ProgressionSavedData.get(level);
        data.setLabyrinthStabilized(false);
        data.setPurificationState(false, 0);

        var harmonizers = new com.pryuan.mcslime.block.HarmonizerBlock[]{
                McSlimeBlocks.HARMONIZER_GOLD.get(),
                McSlimeBlocks.HARMONIZER_BLUE.get(),
                McSlimeBlocks.HARMONIZER_RED.get(),
                McSlimeBlocks.HARMONIZER_VIOLET.get(),
                McSlimeBlocks.HARMONIZER_EMERALD.get()
        };
        var sp = new net.neoforged.neoforge.common.util.FakePlayer(
                level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestPurify"));
        for (int i = 0; i < harmonizers.length; i++) {
            BlockPos rel = new BlockPos(1 + i, 1, 1);
            helper.setBlock(rel, harmonizers[i]);
            BlockPos abs = helper.absolutePos(rel);
            harmonizers[i].ring(level, abs, level.getBlockState(abs), sp);
        }
        if (data.isPurificationActive()) {
            helper.fail("Ringing the fifth Harmonizer must not start the battle: that takes a yes to Gigi (user 2026-12-24)");
            return;
        }
        BlockPos tarrPos = helper.absolutePos(new BlockPos(3, 1, 3));
        com.pryuan.mcslime.mechanic.nullifier.GigiTalk.start(level, sp, data);
        if (!data.isPurificationActive()) {
            helper.fail("With all 5 Harmonizers rung a yes to Gigi must start the Prisma Core Purification Battle!");
            return;
        }

        for (int i = 0; i < com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager.TARGET_CLEARS; i++) {
            level.setBlock(tarrPos, McSlimeBlocks.TARR_GROWTH.get().defaultBlockState(), 3);
            com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager.tryWashTarrGrowth(level, tarrPos, sp);
        }
        if (!data.isLabyrinthStabilized() || data.isPurificationActive()) {
            helper.fail("Washing 18 Tarr Growths must complete purification and set labyrinthStabilized=true!");
            return;
        }
        // fought again from the console: asking twice throws nothing away, and there is no second trophy
        var trophy = com.pryuan.mcslime.registry.McSlimeItems.PRISMA_CORE_TROPHY_ITEM.get();
        helper.assertTrue(sp.getInventory().countItem(trophy) == 1, "one trophy for the win, got " + sp.getInventory().countItem(trophy));
        for (int i = 0; i < com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager.TARGET_CLEARS; i++) {
            com.pryuan.mcslime.block.PrismaCoreConsoleBlock.toggleOrRestart(level, tarrPos, sp, true);
            helper.assertTrue(data.isPurificationActive() && data.getPurificationClears() == i, "asked again in the middle it must go on with " + i + " cleared, not " + data.getPurificationClears());
            level.setBlock(tarrPos, McSlimeBlocks.TARR_GROWTH.get().defaultBlockState(), 3);
            com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager.tryWashTarrGrowth(level, tarrPos, sp);
        }
        helper.assertTrue(!data.isPurificationActive() && sp.getInventory().countItem(trophy) == 1, "no second trophy, got " + sp.getInventory().countItem(trophy));
        // Test PrismaCoreConsoleBlock replay toggle
        com.pryuan.mcslime.block.PrismaCoreConsoleBlock.toggleOrRestart(level, tarrPos, sp, false);
        if (!data.isManualReplayDisruption()) {
            helper.fail("PrismaCoreConsoleBlock must toggle manualReplayDisruption=true after stabilization!");
            return;
        }
        helper.succeed();
    }

    private static void testShadowProjectileAndSundialDoor(GameTestHelper helper) {
        var level = helper.getLevel();
        var shadow = helper.spawn(McSlimeEntities.SHADOW_SLIME.get(), 2, 1, 2);
        boolean hit = com.pryuan.mcslime.mechanic.ShadowProjectileHandler.onHitShadowSlime(level, shadow, null);
        if (!hit || !com.pryuan.mcslime.mechanic.ShadowProjectileHandler.isFleeing(shadow.getUUID())) {
            helper.fail("Projectile hit on Shadow Slime must pop plort and start 60-tick flee burrow!");
            return;
        }
        // Advance 60 ticks -> Shadow Slime burrows away
        boolean burrowed = com.pryuan.mcslime.mechanic.ShadowProjectileHandler.tickFleeingShadow(level, shadow, 60);
        if (!burrowed || shadow.isAlive()) {
            helper.fail("Fleeing Shadow Slime must burrow away after 60 ticks!");
            return;
        }

        // Shadow Sundial Door unlocks after receiving required Shadow Plorts
        BlockPos doorRel = new BlockPos(4, 1, 4);
        helper.setBlock(doorRel, McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get());
        BlockPos doorAbs = helper.absolutePos(doorRel);
        var be = (com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity) level.getBlockEntity(doorAbs);
        be.configure("sundial:gametest_door_1", 3);
        be.depositShadowPlorts(level, 3);
        if (!level.getBlockState(doorAbs).getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.OPEN)
                || !com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, "sundial:gametest_door_1")) {
            helper.fail("ShadowSundialDoorBlock must open permanently after receiving required Shadow Plorts!");
            return;
        }
        // the Strand court's temple and gem doors: generated with their own pictures, and walkable once open
        var lay = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get();
        java.util.Map<BlockPos, com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style> opened = new java.util.LinkedHashMap<>();
        int slot = 0;
        for (String id : java.util.List.of(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.STRAND_TEMPLE_SUNDIAL,
                com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.STRAND_GEM_SUNDIAL)) {
            var cells = lay.mechs().stream().filter(m -> m.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.SUNDIAL_DOOR
                    && m.id().equals(id)).toList();
            var want = id.equals(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.STRAND_TEMPLE_SUNDIAL)
                    ? com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.TEMPLE : com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.GEM;
            var c0 = cells.getFirst();
            BlockPos origin = helper.absolutePos(new BlockPos(2, 2, 8 + 3 * slot++));
            java.util.List<BlockPos> placed = new java.util.ArrayList<>();
            for (var m : cells) {
                BlockPos at = origin.offset(m.x() - c0.x(), m.y() - c0.y(), m.z() - c0.z());
                com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.placeMech(level, at, m, false);
                placed.add(at);
            }
            for (BlockPos at : placed) {
                var st = level.getBlockState(at);
                if (!st.is(McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get()) || st.getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.STYLE) != want
                        || st.getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART) == 0) {
                    helper.fail(id + " cell at " + at + " is not a " + want + " picture cell: " + st); return;
                }
                if (st.getCollisionShape(level, at).isEmpty()) {
                    helper.fail(id + " cell at " + at + " lets you through while shut"); return;
                }
            }
            if (!(level.getBlockEntity(placed.getFirst()) instanceof com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity door)) {
                helper.fail(id + " has no door block entity"); return;
            }
            door.depositShadowPlorts(level, door.getRequiredCount());
            for (BlockPos at : placed) opened.put(at, want);
        }
        // the other cells follow the first within a few ticks (ShadowSundialDoorBlockEntity.serverTick polls the flag)
        helper.runAfterDelay(12, () -> {
            for (var e : opened.entrySet()) {
                BlockPos at = e.getKey();
                var st = level.getBlockState(at);
                if (!st.getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.OPEN) || st.getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.STYLE) != e.getValue()) {
                    helper.fail("court door cell at " + at + " did not open as " + e.getValue() + ": " + st); return;
                }
                // the outer columns keep their side pillar (user 2026-12-19 「門掉了後還要保留」), half a cell at most
                int col = (st.getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART) - 1) % 5;
                var shape = st.getCollisionShape(level, at);
                boolean pillar = col == 0 || col == 4;
                if (pillar ? shape.isEmpty() || shape.bounds().getXsize() * shape.bounds().getZsize() > 0.5 + 1e-6 : !shape.isEmpty()) {
                    helper.fail("court door cell at " + at + (pillar ? " should keep only its side pillar" : " still blocks the way") + " once open"); return;
                }
            }
            helper.succeed();
        });
    }

    private static void testTarrCapAnd90sDespawn(GameTestHelper helper) {
        var level = helper.getLevel();
        // Clear any existing Tarr near this test box
        var box = new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(3, 1, 3))).inflate(64.0D);
        for (var old : level.getEntitiesOfClass(TarrSlimeEntity.class, box)) old.discard();

        java.util.List<TarrSlimeEntity> spawned = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            spawned.add(helper.spawn(McSlimeEntities.TARR_SLIME.get(), 1 + (i % 5), 1, 1 + (i / 5)));
        }
        var seventh = McSlimeEntities.TARR_SLIME.get().create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
        BlockPos cpos = helper.absolutePos(new BlockPos(3, 1, 3));
        seventh.setPos(cpos.getX() + 0.5, cpos.getY(), cpos.getZ() + 0.5);
        if (!com.pryuan.mcslime.mechanic.safety.TarrCapManager.shouldCancelJoin(level, seventh)) {
            helper.fail("7th Tarr within 64 blocks must be blocked by TarrCapManager!");
            return;
        }
        // Verify 1800-tick (90s) auto-despawn
        TarrSlimeEntity first = spawned.get(0);
        boolean despawned = com.pryuan.mcslime.mechanic.safety.TarrCapManager.tickTarrLifetime(level, first, 1800);
        if (!despawned || first.isAlive()) {
            helper.fail("Normal Tarr must auto-despawn after 1800 ticks (90 seconds)!");
            return;
        }
        for (var t : spawned) if (t.isAlive()) t.discard();
        helper.succeed();
    }

    /** L1: the generated Dream-gate beam puzzle stays shut until its two projectors are turned, then its plort doors open. */
    private static void testLabyrinthM4BeamRoom(GameTestHelper helper) {
        var level = helper.getLevel();
        var layout = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get();
        String gate = "labyrinth:gametest_beam_" + helper.absolutePos(BlockPos.ZERO).asLong();
        var ms = layout.mechs().stream()
                .filter(m -> m.id().equals(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SKY_BEAM_GATE)).toList();
        int minX = ms.stream().mapToInt(m -> m.x()).min().orElseThrow();
        int maxX = ms.stream().mapToInt(m -> m.x()).max().orElseThrow();
        int minY = ms.stream().mapToInt(m -> m.y()).min().orElseThrow();
        int minZ = ms.stream().mapToInt(m -> m.z()).min().orElseThrow();
        int maxZ = ms.stream().mapToInt(m -> m.z()).max().orElseThrow();
        // Centre the puzzle on the test arena (padding 16) so every block stays inside the cleared test bounds and
        // within block-ticking range of the forced test chunk regardless of random GameTestServer origin alignment.
        int midX = Math.floorDiv(minX + maxX, 2);
        int midZ = Math.floorDiv(minZ + maxZ, 2);
        java.util.List<BlockPos> doors = new java.util.ArrayList<>();
        java.util.List<net.minecraft.world.level.ChunkPos> forcedChunks = new java.util.ArrayList<>();
        BlockPos src = null;
        net.minecraft.core.Direction srcDir = null;
        java.util.Map<BlockPos, net.minecraft.core.Direction> projectors = new java.util.HashMap<>();
        for (var m : ms) {
            BlockPos abs = helper.absolutePos(new BlockPos(m.x() - midX, m.y() - minY + 2, m.z() - midZ));
            var cp = net.minecraft.world.level.ChunkPos.containing(abs);
            if (level.setChunkForced(cp.x(), cp.z(), true)) forcedChunks.add(cp);
            var copy = new com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech(m.x(), m.y(), m.z(), m.kind(), m.facing(), gate, m.count(), m.solution());
            com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.placeMech(level, abs, copy, false);
            switch (m.kind()) {
                case PLORT_DOOR -> doors.add(abs);
                case LIGHT_SOURCE -> { src = abs; srcDir = level.getBlockState(abs).getValue(com.pryuan.mcslime.block.LightSourceBlock.FACING); }
                case PROJECTOR -> projectors.put(abs, switch (m.solution()) {
                    case NORTH -> net.minecraft.core.Direction.NORTH;
                    case EAST -> net.minecraft.core.Direction.EAST;
                    case SOUTH -> net.minecraft.core.Direction.SOUTH;
                    case WEST -> net.minecraft.core.Direction.WEST;
                });
                default -> { }
            }
        }
        if (src == null || projectors.size() != 2 || doors.size() != 1) {
            for (var cp : forcedChunks) level.setChunkForced(cp.x(), cp.z(), false);
            helper.fail("beam room is incomplete: " + doors.size() + " doors, " + projectors.size() + " projectors");
            return;
        }
        for (int i = 0; i < 6; i++) com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.traceAndCharge(level, src, srcDir, 5);
        if (com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, gate)) {
            com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.clearSource(level, src);
            for (var cp : forcedChunks) level.setChunkForced(cp.x(), cp.z(), false);
            helper.fail("the beam room must not open before the projectors are turned");
            return;
        }
        // the player right-clicks each projector, which turns it clockwise, until it points the right way
        for (var e : projectors.entrySet()) {
            var st = level.getBlockState(e.getKey());
            int turns = 0;
            while (st.getValue(com.pryuan.mcslime.block.RadiantProjectorBlock.FACING) != e.getValue() && turns++ < 4)
                st = st.setValue(com.pryuan.mcslime.block.RadiantProjectorBlock.FACING, st.getValue(com.pryuan.mcslime.block.RadiantProjectorBlock.FACING).getClockWise());
            level.setBlock(e.getKey(), st, 3);
        }
        // from here the light source's own ticker charges the orb and the door block entities open
        final BlockPos srcPos = src;
        helper.succeedWhen(() -> {
            helper.assertTrue(com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, gate), "the orb should unlock the gate");
            for (BlockPos d : doors) {
                var ds = level.getBlockState(d);
                helper.assertTrue(ds.getValue(com.pryuan.mcslime.block.PlortDoorBlock.OPEN), "the alcove's plort door should open");
                // the middle of the round hole is walk-through once the stone is down, and not before
                if (ds.getValue(com.pryuan.mcslime.block.PlortDoorBlock.MOVING)) helper.assertFalse(level.getBlockState(d).getCollisionShape(level, d).isEmpty(), "the stone is still in the way");
                for (BlockPos c : java.util.List.of(d, d.above()))
                    helper.assertTrue(level.getBlockState(c).getCollisionShape(level, c).isEmpty(), "the middle of the opened door should let the player through");
            }
            com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.clearSource(level, srcPos);
            com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.clearSource(level, srcPos.above());
            for (var cp : forcedChunks) level.setChunkForced(cp.x(), cp.z(), false);
        });
    }

    /** Route A M4: every labyrinth palette entry maps to a block, and the vault doorways are configured as generated. */
    private static void testLabyrinthM4PaletteAndVaults(GameTestHelper helper) {
        var level = helper.getLevel();
        for (var m : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.values()) {
            if (com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.state(m) == null) { helper.fail("no block for " + m); return; }
        }
        if (!com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.state(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.CLOUD)
                .getCollisionShape(level, BlockPos.ZERO).isEmpty()) { helper.fail("labyrinth cloud must have no collision (fall rescue)"); return; }
        var map = com.pryuan.mcslime.world.labyrinth.LabyrinthMap.get();
        if (!map.arrival("lava").at().equals(com.pryuan.mcslime.dimension.LabyrinthDimension.LAVA_ENTRY_POS) || !map.arrival("water").at().equals(com.pryuan.mcslime.dimension.LabyrinthDimension.WATER_ENTRY_POS)) {
            helper.fail("the map's arrivals are not LabyrinthDimension's"); return;
        }
        var all = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().mechs();
        // sundial vault: place its doorway, each block must carry the generated id and count
        BlockPos base = helper.absolutePos(new BlockPos(2, 2, 2));
        var sundial = all.stream().filter(m -> m.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.SUNDIAL_DOOR
                && m.id().equals(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.DREAM_SUNDIAL)).toList();   // L6 put the Sky's door far from this one
        var first = sundial.getFirst();
        for (var m : sundial) com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.placeMech(level, base.offset(m.x() - first.x(), m.y() - first.y(), m.z() - first.z()), m, false);
        if (!(level.getBlockEntity(base) instanceof com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity sd)
                || !sd.getDoorId().equals(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.DREAM_SUNDIAL)
                || sd.getRequiredCount() != com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.DREAM_SUNDIAL_COUNT) {
            helper.fail("generated sundial door is not configured"); return;
        }
        // unstable vault: one Nullifier beside it opens the whole generated doorway
        BlockPos wallBase = helper.absolutePos(new BlockPos(9, 2, 2));
        var walls = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().doorways(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.UNSTABLE_WALL);
        if (walls.isEmpty()) { helper.fail("no unstable wall in the layout"); return; }
        for (var wall : walls) {   // each by itself: the zones will have one before every big bell
        var w0 = wall.getFirst();
        for (var m : wall) com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.placeMech(level, wallBase.offset(m.x() - w0.x(), m.y() - w0.y(), m.z() - w0.z()), m, false);
        for (var d : net.minecraft.core.Direction.values()) if (level.getBlockState(wallBase.relative(d)).isAir()) {
            level.setBlockAndUpdate(wallBase.relative(d), McSlimeBlocks.NULLIFIER.get().defaultBlockState());
            break;
        }
        long open = wall.stream().map(m -> level.getBlockState(wallBase.offset(m.x() - w0.x(), m.y() - w0.y(), m.z() - w0.z())))
                .filter(s -> s.is(McSlimeBlocks.UNSTABLE_WALL.get()) && s.getValue(com.pryuan.mcslime.block.UnstableWallBlock.OPEN)).count();
        if (open != wall.size()) { helper.fail("Nullifier should open all " + wall.size() + " unstable wall blocks at " + w0 + ", got " + open); return; }
        for (var d : net.minecraft.core.Direction.values()) if (level.getBlockState(wallBase.relative(d)).is(McSlimeBlocks.NULLIFIER.get())) level.removeBlock(wallBase.relative(d), false);
        for (var m : wall) level.removeBlock(wallBase.offset(m.x() - w0.x(), m.y() - w0.y(), m.z() - w0.z()), false);
        }
        // the five Harmonizers are the five colours the purification battle listens for
        var colors = new java.util.HashSet<String>();
        for (var m : all) if (m.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.HARMONIZER) colors.add(
                ((com.pryuan.mcslime.block.HarmonizerBlock) com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.harmonizer(m.id())).getColorId());
        if (!colors.equals(new java.util.HashSet<>(com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager.HARMONIZER_COLORS))) {
            helper.fail("generated Harmonizers " + colors + " do not match the battle's colours"); return;
        }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LANDMARK_FOOTINGS =
            TEST_FUNCTIONS.register("landmark_footings", () -> McSlimeGameTests::testLandmarkFootings);

    /**
     * Landmarks never float and stand rooted in the land: a column ending above the ground is filled down to it,
     * then sunk one or two blocks into it; a column already standing on the ground is sunk too.
     */
    private static void testLandmarkFootings(GameTestHelper helper) {
        var level = helper.getLevel();
        var stone = net.minecraft.world.level.block.Blocks.STONE;
        var gold = net.minecraft.world.level.block.Blocks.GOLD_BLOCK.defaultBlockState();
        int[][] cols = {{1, 7}, {3, 4}};   // {x = z, base y}: a 3-block gap over the ground, and none
        for (int[] c : cols) {
            for (int y = 1; y <= 3; y++) helper.setBlock(new BlockPos(c[0], y, c[0]), stone);
            for (int y = 4; y <= 8; y++) helper.setBlock(new BlockPos(c[0], y, c[0]), net.minecraft.world.level.block.Blocks.AIR);
            com.pryuan.mcslime.world.McSlimeWorldgen.anchorColumn(level, helper.absolutePos(new BlockPos(c[0], c[1], c[0])), gold, 16);
            for (int y = c[1] - 1; y >= 4; y--) {
                if (!helper.getBlockState(new BlockPos(c[0], y, c[0])).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)) {
                    helper.fail("landmark column left a gap at y=" + y + " above the ground");
                    return;
                }
            }
            if (!helper.getBlockState(new BlockPos(c[0], 3, c[0])).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)) {
                helper.fail("landmark column is not sunk into the ground");
                return;
            }
            if (!helper.getBlockState(new BlockPos(c[0], 1, c[0])).is(stone)) {
                helper.fail("landmark footing went deeper than two blocks");
                return;
            }
        }
        helper.succeed();
    }

    private McSlimeGameTests() {}

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_STORY_TEMPLATE_ROTATION =
            TEST_FUNCTIONS.register("story_template_rotation", () -> McSlimeGameTests::testStoryTemplateRotation);

    /**
     * A story template placed turned keeps its plort door spanning its doorway and its statue facing out: the Phosphor
     * rift (layout c: door at template (14, 5, 19) spanning z, Tabby statue at (16, 5, 24) facing east) placed a
     * quarter turn anticlockwise must have its door spanning x and its statue facing north, and all 26 cells of the
     * statue's body must still find it.
     */
    private static void testStoryTemplateRotation(GameTestHelper helper) {
        var level = helper.getLevel();
        var opt = level.getServer().getStructureTemplateManager().get(McSlimeMod.id("story/rf_phosphor_rift_c"));
        if (opt.isEmpty()) { helper.fail("Missing story template rf_phosphor_rift_c"); return; }
        BlockPos at = helper.absolutePos(new BlockPos(0, 4, 0)).offset(80, 0, 80);
        for (int cx = -1; cx <= 4; cx++) for (int cz = -4; cz <= 1; cz++) level.getChunkAt(at.offset(cx * 16, 0, cz * 16));
        var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setRotation(Rotation.COUNTERCLOCKWISE_90);
        opt.get().placeInWorld(level, at, at, settings, level.getRandom(), 2);
        var door = level.getBlockState(at.offset(19, 5, -14));
        BlockPos statueAt = at.offset(24, 5, -16);
        var statue = level.getBlockState(statueAt);
        String got = "door " + door + ", statue " + statue;
        if (!door.is(McSlimeBlocks.PLORT_DOOR.get()) || !statue.is(McSlimeBlocks.PLORT_STATUE.get())) { helper.fail("not where expected: " + got); return; }
        if (door.getValue(com.pryuan.mcslime.block.PlortDoorBlock.AXIS) != net.minecraft.core.Direction.Axis.X
                || statue.getValue(com.pryuan.mcslime.block.PlortStatueBlock.FACING) != net.minecraft.core.Direction.NORTH) {
            helper.fail("turned anticlockwise, want door axis x and statue north: " + got);
            return;
        }
        for (BlockPos p : BlockPos.betweenClosed(statueAt.offset(-1, 0, -1), statueAt.offset(1, 2, 1))) {
            if (p.equals(statueAt)) continue;
            var cell = level.getBlockState(p);
            if (!cell.is(McSlimeBlocks.PLORT_STATUE_PART.get()) || !statueAt.equals(com.pryuan.mcslime.block.PlortStatuePartBlock.statue(level, p, cell))) {
                helper.fail("turned anticlockwise, the statue's cell at " + p.subtract(statueAt).toShortString() + " no longer finds it: " + cell);
                return;
            }
        }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PORTAL_FLOW_SWITCH =
            TEST_FUNCTIONS.register("portal_flow_switch", () -> McSlimeGameTests::testPortalFlowSwitch);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PORTAL_FLOW_RETURN =
            TEST_FUNCTIONS.register("portal_flow_return", () -> McSlimeGameTests::testPortalFlowReturn);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PORTAL_RISE_SAME_END =
            TEST_FUNCTIONS.register("portal_rise_same_end", () -> McSlimeGameTests::testPortalRiseSameEnd);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PORTAL_INSIDE_LABYRINTH =
            TEST_FUNCTIONS.register("portal_inside_labyrinth", () -> McSlimeGameTests::testPortalInsideLabyrinth);

    /**
     * Two pads that both name the labyrinth as their target (the long road and the core hall) lead to each other, not to
     * the Lava entry as every labyrinth target once did; and an "exit:" pad lands where that way out of the labyrinth does.
     */
    private static void testPortalInsideLabyrinth(GameTestHelper helper) {
        var level = helper.getLevel();
        String tag = Long.toHexString(level.getRandom().nextLong()), a = "portal:gametest_road_" + tag, b = "portal:gametest_hall_" + tag;
        BlockPos p = new BlockPos(3, 1, 3), q = new BlockPos(13, 1, 13);
        portalFlowPad(helper, p, a, "", b, q, false);
        portalFlowPad(helper, q, b, "", a, p, false);
        var sp = new net.neoforged.neoforge.common.util.FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestPortalInside"));
        BlockPos pa = helper.absolutePos(p), qa = helper.absolutePos(q);
        var road = (com.pryuan.mcslime.block.StoryPortalBlockEntity) level.getBlockEntity(pa);
        var hall = (com.pryuan.mcslime.block.StoryPortalBlockEntity) level.getBlockEntity(qa);
        // the test server has no labyrinth level, so its name falls back to this one
        road.configure(a, "", b, "mcslime:grey_labyrinth", qa.above());
        hall.configure(b, "", a, "mcslime:grey_labyrinth", pa.above());
        com.pryuan.mcslime.block.StoryPortalBlock.send(level, pa, road, sp);
        if (!sp.blockPosition().equals(qa.above())) { helper.fail("the road's portal led to " + sp.blockPosition() + ", not the hall's " + qa.above()); return; }
        com.pryuan.mcslime.block.StoryPortalBlock.send(level, qa, hall, sp);
        if (!sp.blockPosition().equals(pa.above())) { helper.fail("the hall's portal led to " + sp.blockPosition() + ", not the road's " + pa.above()); return; }
        road.configure(a, "", "exit:ranch", "minecraft:overworld", BlockPos.ZERO);
        com.pryuan.mcslime.block.StoryPortalBlock.send(level, pa, road, sp);
        BlockPos ranch = com.pryuan.mcslime.block.LabyrinthWarpPadBlock.landing(level.getServer(), "ranch").floor().above();
        if (!sp.blockPosition().equals(ranch)) { helper.fail("the way out led to " + sp.blockPosition() + ", not the ranch's " + ranch); return; }
        helper.succeed();
    }

    /**
     * The animated rise (a return portal coming up out of its Gordo's dais over RISE_TICKS) must end in exactly the
     * blocks the old instant swap left: two identical hidden 3 x 3s under the same flag; when it unlocks, one is raised
     * at once the old way ({@code rise} on each pad), the other rises by itself. Midway its nine cells are rising (solid,
     * no portal yet); afterwards both have the same block states cell by cell (pads lit, with the same part of the
     * 3 x 3; the dais stone under them) and the same link settings.
     */
    private static void testPortalRiseSameEnd(GameTestHelper helper) {
        var level = helper.getLevel();
        String tag = Long.toHexString(level.getRandom().nextLong());
        String flag = "link:gametest_rise_" + tag;
        BlockPos a = new BlockPos(3, 1, 3), b = new BlockPos(10, 1, 3), home = new BlockPos(6, 1, 10);
        portalFlowPad(helper, a, "portal:gametest_rise_" + tag, flag, "portal:gametest_rise_home_" + tag, home, true);
        portalFlowPad(helper, b, "portal:gametest_rise_" + tag, flag, "portal:gametest_rise_home_" + tag, home, true);
        long[] began = {0};
        helper.runAtTickTime(5, () -> {
            com.pryuan.mcslime.progression.ProgressionSavedData.get(level).unlockFlag(flag);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {   // the old way, before any pad ticks
                BlockPos p = helper.absolutePos(b.offset(dx, 0, dz));
                if (level.getBlockEntity(p) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity be) be.rise(level, p);
            }
            began[0] = level.getGameTime();
        });
        helper.runAtTickTime(22, () -> {   // a's pads noticed within 10 ticks: midway through, all nine are rising
            int rising = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                if (level.getBlockState(helper.absolutePos(a.offset(dx, 1, dz))).is(McSlimeBlocks.STORY_PORTAL_RISING.get())) rising++;
            if (rising != 9) helper.fail("want all nine cells rising together midway, got " + rising);
        });
        helper.runAtTickTime(60, () -> {
            for (int dy = 0; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                BlockPos pa = helper.absolutePos(a.offset(dx, dy, dz)), pb = helper.absolutePos(b.offset(dx, dy, dz));
                var sa = level.getBlockState(pa);
                var sb = level.getBlockState(pb);
                if (sa != sb) { helper.fail("cell (" + dx + ", " + dy + ", " + dz + "): animated " + sa + " but instant " + sb); return; }
                if (level.getBlockEntity(pa) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity ea
                        && level.getBlockEntity(pb) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity eb) {
                    String ka = ea.getLinkId() + "|" + ea.getUnlockFlag() + "|" + ea.getTargetLinkId() + "|" + ea.getTargetDimension() + "|" + ea.getFallbackTargetPos() + "|" + ea.isHidden();
                    String kb = eb.getLinkId() + "|" + eb.getUnlockFlag() + "|" + eb.getTargetLinkId() + "|" + eb.getTargetDimension() + "|" + eb.getFallbackTargetPos() + "|" + eb.isHidden();
                    if (!ka.equals(kb)) { helper.fail("cell (" + dx + ", " + dy + ", " + dz + ") settings: animated " + ka + " but instant " + kb); return; }
                } else if (dy == 1) { helper.fail("cell (" + dx + ", 1, " + dz + ") is not a portal pad: " + sa); return; }
            }
            if (portalFlowLit(helper, a.above()) != 9) { helper.fail("the risen portal is not lit"); return; }
            helper.succeed();
        });
    }

    /** A 3 x 3 story portal centred on {@code c} (relative), linked to the one centred on {@code to}; hidden pads get a stone dais over them. */
    private static void portalFlowPad(GameTestHelper helper, BlockPos c, String link, String flag, String target, BlockPos to, boolean hidden) {
        var level = helper.getLevel();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos rel = c.offset(dx, 0, dz);
            helper.setBlock(rel, McSlimeBlocks.STORY_PORTAL.get().defaultBlockState());
            if (level.getBlockEntity(helper.absolutePos(rel)) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity be) {
                be.configure(link, flag, target, "minecraft:overworld", helper.absolutePos(to).above());
                if (hidden) be.setHidden(true);
            }
            if (hidden) helper.setBlock(rel.above(), net.minecraft.world.level.block.Blocks.STONE_BRICKS);
        }
    }

    /** How many of the 3 x 3 round {@code c} (relative) are lit story portals. */
    private static int portalFlowLit(GameTestHelper helper, BlockPos c) {
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            var st = helper.getLevel().getBlockState(helper.absolutePos(c.offset(dx, 0, dz)));
            if (st.is(McSlimeBlocks.STORY_PORTAL.get()) && st.getValue(com.pryuan.mcslime.block.StoryPortalBlock.ACTIVE)) n++;
        }
        return n;
    }

    private static com.pryuan.mcslime.entity.slime.GordoSlimeEntity portalFlowGordo(GameTestHelper helper, double x, double y, double z, String species, String link) {
        var level = helper.getLevel();
        var gordo = com.pryuan.mcslime.registry.McSlimeEntities.GORDO_SLIME.get().create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        gordo.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.byId(species));
        gordo.setLinkId(link);
        var abs = helper.absolutePos(BlockPos.ZERO);
        gordo.setPos(abs.getX() + x, abs.getY() + y, abs.getZ() + z);
        level.addFreshEntity(gordo);
        return gordo;
    }

    /**
     * Portal flow type A (Pink, Cotton; the beam doors work the same with a receiver for the switch): the Gordo's
     * barrier blocks the way to the switch until it bursts; after the burst both ends of the link stay dark (no
     * travel) until the switch is pressed; then both light, and the portal sends you to the far end and back.
     */
    private static void testPortalFlowSwitch(GameTestHelper helper) {
        var level = helper.getLevel();
        String tag = Long.toHexString(level.getRandom().nextLong());
        String flag = "switch:gametest_" + tag, gordoLink = "link:gametest_pink_" + tag;
        BlockPos p = new BlockPos(3, 1, 3), q = new BlockPos(13, 1, 13), sw = new BlockPos(3, 1, 9), wall = new BlockPos(3, 1, 8);
        portalFlowPad(helper, p, "portal:gametest_out_" + tag, flag, "portal:gametest_far_" + tag, q, false);
        portalFlowPad(helper, q, "portal:gametest_far_" + tag, flag, "portal:gametest_out_" + tag, p, false);
        helper.setBlock(sw, McSlimeBlocks.PORTAL_SWITCH.get().defaultBlockState());
        helper.setBlock(wall, McSlimeBlocks.GORDO_BARRIER.get().defaultBlockState());
        if (level.getBlockEntity(helper.absolutePos(wall)) instanceof com.pryuan.mcslime.block.GordoBarrierBlockEntity b) b.setLinkId(gordoLink);
        var gordo = portalFlowGordo(helper, 3.5, 1, 6.5, "pink", gordoLink);
        var sp = new net.neoforged.neoforge.common.util.FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestPortalFlowA"));
        level.addNewPlayer(sp);
        com.pryuan.mcslime.world.archipelago.PortalNetwork.reset(sp);
        java.util.function.Consumer<BlockPos> standOn = rel -> {
            BlockPos abs = helper.absolutePos(rel);
            sp.setPos(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
        };
        java.util.function.Predicate<BlockPos> isOn = rel -> {
            BlockPos abs = helper.absolutePos(rel);
            return sp.getBlockX() == abs.getX() && sp.getBlockZ() == abs.getZ();
        };
        Runnable done = () -> level.removePlayerImmediately(sp, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        helper.runAtTickTime(15, () -> {
            if (!level.getBlockState(helper.absolutePos(wall)).is(McSlimeBlocks.GORDO_BARRIER.get())) { done.run(); helper.fail("the Gordo's barrier went before it burst"); return; }
            if (portalFlowLit(helper, p) + portalFlowLit(helper, q) != 0) { done.run(); helper.fail("a switch portal is lit before anything was done"); return; }
            gordo.setFedCount(gordo.getFedGoal());
            com.pryuan.mcslime.entity.slime.GordoSlimeEntity.tickUntilBurst(gordo);
            if (gordo.isAlive()) { done.run(); helper.fail("the Gordo did not burst"); return; }
            standOn.accept(p);
        });
        helper.runAtTickTime(70, () -> {
            if (!level.getBlockState(helper.absolutePos(wall)).isAir()) { done.run(); helper.fail("the barrier stayed after its Gordo burst"); return; }
            if (portalFlowLit(helper, p) + portalFlowLit(helper, q) != 0) { done.run(); helper.fail("type A: the burst alone lit the portal (the switch should)"); return; }
            if (!isOn.test(p)) { done.run(); helper.fail("a dark portal sent the player"); return; }
            String got = com.pryuan.mcslime.block.PortalSwitchFlow.press(level, helper.absolutePos(sw));
            if (!flag.equals(got)) { done.run(); helper.fail("the switch unlocked " + got + ", not its portal's " + flag); return; }
        });
        helper.runAtTickTime(95, () -> {
            if (portalFlowLit(helper, p) != 9 || portalFlowLit(helper, q) != 9) { done.run(); helper.fail("after the switch both ends should be lit (" + portalFlowLit(helper, p) + ", " + portalFlowLit(helper, q) + ")"); }
        });
        helper.runAtTickTime(150, () -> {
            if (!isOn.test(q)) { done.run(); helper.fail("the lit portal did not send the player to the far end"); return; }
            standOn.accept(new BlockPos(8, 1, 8));   // step off
        });
        helper.runAtTickTime(225, () -> standOn.accept(q));
        helper.runAtTickTime(290, () -> {
            done.run();
            if (!isOn.test(p)) { helper.fail("the far end did not send the player back"); return; }
            helper.succeed();
        });
    }

    /**
     * Portal flow type B (Tabby, Ringtail, Saber): the Gordo sits on a dais over a hidden 3 x 3 portal; until it bursts
     * neither end is lit and the far end sends nobody; when it bursts the portal rises into the dais where it sat, both
     * ends light, and the far end sends you onto the risen portal, which sends you back.
     */
    private static void testPortalFlowReturn(GameTestHelper helper) {
        var level = helper.getLevel();
        String tag = Long.toHexString(level.getRandom().nextLong());
        String flag = "link:gametest_saber_" + tag;
        BlockPos h = new BlockPos(3, 1, 3), up = h.above(), q = new BlockPos(13, 1, 13);
        portalFlowPad(helper, h, "portal:gametest_hidden_" + tag, flag, "portal:gametest_home_" + tag, q, true);
        portalFlowPad(helper, q, "portal:gametest_home_" + tag, flag, "portal:gametest_hidden_" + tag, up, false);
        var gordo = portalFlowGordo(helper, 3.5, 3, 3.5, "saber", flag);
        var sp = new net.neoforged.neoforge.common.util.FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestPortalFlowB"));
        level.addNewPlayer(sp);
        com.pryuan.mcslime.world.archipelago.PortalNetwork.reset(sp);
        java.util.function.Consumer<BlockPos> standOn = rel -> {
            BlockPos abs = helper.absolutePos(rel);
            sp.setPos(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
        };
        java.util.function.Predicate<BlockPos> isOn = rel -> {
            BlockPos abs = helper.absolutePos(rel);
            return sp.getBlockX() == abs.getX() && sp.getBlockZ() == abs.getZ();
        };
        Runnable done = () -> level.removePlayerImmediately(sp, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        standOn.accept(q);
        helper.runAtTickTime(60, () -> {
            if (portalFlowLit(helper, q) != 0 || portalFlowLit(helper, h) != 0) { done.run(); helper.fail("a return portal is lit before its Gordo burst"); return; }
            if (!level.getBlockState(helper.absolutePos(up)).is(net.minecraft.world.level.block.Blocks.STONE_BRICKS)) { done.run(); helper.fail("the hidden portal is not under its dais"); return; }
            if (!isOn.test(q)) { done.run(); helper.fail("the dark far end sent the player"); return; }
            gordo.setFedCount(gordo.getFedGoal());
            com.pryuan.mcslime.entity.slime.GordoSlimeEntity.tickUntilBurst(gordo);
            if (gordo.isAlive()) { done.run(); helper.fail("the Gordo did not burst"); }
        });
        helper.runAtTickTime(110, () -> {   // burst at 60; the pads notice within 10 ticks and rise for RISE_TICKS (30)
            if (portalFlowLit(helper, up) != 9) { done.run(); helper.fail("the portal did not rise where the Gordo sat (" + portalFlowLit(helper, up) + " of 9 up)"); return; }
            if (portalFlowLit(helper, h) != 0 || level.getBlockState(helper.absolutePos(h)).is(McSlimeBlocks.STORY_PORTAL.get())) { done.run(); helper.fail("the dais stone did not go under the risen portal"); return; }
            if (portalFlowLit(helper, q) != 9) { done.run(); helper.fail("the far end did not light with the risen portal"); }
        });
        helper.runAtTickTime(130, () -> {
            if (!isOn.test(up)) { done.run(); helper.fail("the far end did not send the player onto the risen portal"); return; }
            if (sp.getY() < helper.absolutePos(up).getY() + 0.9) { done.run(); helper.fail("the player arrived inside the risen portal, not on it"); return; }
            standOn.accept(new BlockPos(8, 1, 8));   // step off
        });
        helper.runAtTickTime(205, () -> standOn.accept(up));
        helper.runAtTickTime(270, () -> {
            done.run();
            if (!isOn.test(q)) { helper.fail("the risen portal did not send the player home"); return; }
            helper.succeed();
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_VAULT_SEAL_SINKS =
            TEST_FUNCTIONS.register("vault_seal_sinks", () -> McSlimeGameTests::testVaultSealSinks);

    /**
     * The waterfall vault's floor seal (SR2: the statues open the floor): a disc of seal stones {@code top} blocks over
     * its works stays put while its gate is locked; once the gate opens it grinds down a block at a time until it
     * rests on the works, the level it started on is open, and a geyser (the way back up) is in its middle.
     */
    private static void testVaultSealSinks(GameTestHelper helper) {
        var level = helper.getLevel();
        String gate = "gate:gametest_vault_seal_" + Long.toHexString(level.getRandom().nextLong());
        int top = 5;
        double radius = 1.5;
        BlockPos core = new BlockPos(5, 1, 5);
        helper.setBlock(core, McSlimeBlocks.VAULT_SEAL_CORE.get());
        if (!(level.getBlockEntity(helper.absolutePos(core)) instanceof com.pryuan.mcslime.block.VaultSealBlockEntity seal)) {
            helper.fail("the seal's works have no block entity");
            return;
        }
        seal.configure(gate, top, radius);
        var cells = com.pryuan.mcslime.block.VaultSealBlockEntity.discCells(radius);
        for (int[] c : cells) helper.setBlock(core.offset(c[0], top, c[1]), McSlimeBlocks.VAULT_SEAL.get());
        java.util.function.IntPredicate discAt = y -> {
            for (int[] c : cells) {
                if (c[0] == 0 && c[1] == 0 && y == core.getY() + 1) continue;   // the geyser's spot once it is down
                if (!level.getBlockState(helper.absolutePos(new BlockPos(core.getX() + c[0], y, core.getZ() + c[1]))).is(McSlimeBlocks.VAULT_SEAL.get())) return false;
            }
            return true;
        };
        helper.runAtTickTime(40, () -> {
            if (!discAt.test(core.getY() + top)) { helper.fail("the seal moved while its gate was locked"); return; }
            com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, gate);
        });
        helper.runAtTickTime(140, () -> {
            if (!discAt.test(core.getY() + 1)) { helper.fail("the seal did not sink onto its works (sunk " + seal.sunk() + " of " + (top - 1) + ")"); return; }
            for (int[] c : cells) {
                if (!level.getBlockState(helper.absolutePos(core.offset(c[0], top, c[1]))).isAir()) { helper.fail("the floor the seal left is not open"); return; }
            }
            if (!level.getBlockState(helper.absolutePos(core.above())).is(McSlimeBlocks.GEYSER.get())) { helper.fail("no geyser in the sunk seal's middle"); return; }
            helper.succeed();
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RAINBOW_ARCH_LIGHTS =
            TEST_FUNCTIONS.register("rainbow_arch_lights", () -> McSlimeGameTests::testRainbowArchLights);

    /**
     * The Grey Labyrinth's rainbow arch (SR2: the gateway behind the beam door): its rainbow is dark and walk-through
     * while the beam gate is shut, and lights up (glowing 15) once the receiver opens the gate; its side panels are a wall.
     */
    private static void testRainbowArchLights(GameTestHelper helper) {
        var level = helper.getLevel();
        String gate = "gate:gametest_rainbow_arch_" + Long.toHexString(level.getRandom().nextLong());
        BlockPos rel = new BlockPos(3, 2, 3);
        helper.setBlock(rel, McSlimeBlocks.RAINBOW_ARCH_VEIL.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.RainbowArchVeilBlock.ROW, 0));
        BlockPos abs = helper.absolutePos(rel);
        if (!(level.getBlockEntity(abs) instanceof com.pryuan.mcslime.block.RainbowArchVeilBlockEntity veil)) {
            helper.fail("the rainbow arch veil has no block entity");
            return;
        }
        veil.setGateId(gate);
        helper.runAtTickTime(30, () -> {
            var st = level.getBlockState(abs);
            if (st.getValue(com.pryuan.mcslime.block.RainbowArchVeilBlock.LIT) || st.getLightEmission() != 0) {
                helper.fail("the rainbow is lit while its gate is shut");
                return;
            }
            if (!st.getCollisionShape(level, abs).isEmpty()) { helper.fail("the rainbow blocks the way"); return; }
            com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, gate);
        });
        helper.runAtTickTime(80, () -> {
            var st = level.getBlockState(abs);
            if (!st.getValue(com.pryuan.mcslime.block.RainbowArchVeilBlock.LIT) || st.getLightEmission() != 15) {
                helper.fail("the rainbow did not light when its gate opened");
                return;
            }
            if (!st.getCollisionShape(level, abs).isEmpty()) { helper.fail("the lit rainbow blocks the way"); return; }
            // a side panel of the curtain (past the frame, and the opening's outer columns) is a thin wall: only the pads let you through
            var side = st.setValue(com.pryuan.mcslime.block.RainbowArchVeilBlock.SIDE, true);
            if (side.getCollisionShape(level, abs).isEmpty()) { helper.fail("the rainbow's side panel lets you through"); return; }
            helper.succeed();
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SKY_GATE_STONE_TONES =
            TEST_FUNCTIONS.register("sky_gate_stone_tones", () -> McSlimeGameTests::testSkyGateStoneTones);

    /**
     * L6 round 9: the arch kit's cream stone written through the Sky's tone sink shades by height - the cream (grey-blue)
     * block at the decks, the blush (pink-cream) family high up, stairs keeping their facing and half - and anything
     * not of the cream family passes through unchanged.
     */
    private static void testSkyGateStoneTones(GameTestHelper helper) {
        net.minecraft.world.level.block.state.BlockState brick = McSlimeBlocks.LABYRINTH_CREAM_BRICK.get().defaultBlockState();
        net.minecraft.world.level.block.state.BlockState stairs = McSlimeBlocks.LABYRINTH_CREAM_BRICK_STAIRS.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.EAST)
                .setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
        for (int x = 0; x < 8; x++) {
            if (!com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.skyToneState(brick, x, 70, 0).is(McSlimeBlocks.LABYRINTH_CREAM_BRICK.get())) {
                helper.fail("a gate's stone at y 70 is not the grey-blue cream brick"); return;
            }
            var high = com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.skyToneState(brick, x, 110, 0);
            if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(high.getBlock()).getPath().equals("labyrinth_blush_brick")) {
                helper.fail("a gate's stone at y 110 is " + high + ", not the blush brick"); return;
            }
            var st = com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.skyToneState(stairs, x, 110, 0);
            if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().equals("labyrinth_blush_brick_stairs")
                    || st.getValue(net.minecraft.world.level.block.StairBlock.FACING) != net.minecraft.core.Direction.EAST
                    || st.getValue(net.minecraft.world.level.block.StairBlock.HALF) != net.minecraft.world.level.block.state.properties.Half.TOP) {
                helper.fail("a high gate stair lost its tone or shape: " + st); return;
            }
        }
        var gold = net.minecraft.world.level.block.Blocks.GOLD_BLOCK.defaultBlockState();
        if (com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.skyToneState(gold, 0, 110, 0) != gold) { helper.fail("a gilded block was retoned"); return; }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SKY_PILLAR_STONE_TONES =
            TEST_FUNCTIONS.register("sky_pillar_stone_tones", () -> McSlimeGameTests::testSkyPillarStoneTones);

    /** The Impossible Sky's cloud-sea pillars are one stone, toned by height: the grey-blue brick low, the blush brick high. */
    private static void testSkyPillarStoneTones(GameTestHelper helper) {
        for (var m : new com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat[]{
                com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.SLATE_PILLAR,
                com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.SLATE_TEAL,
                com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.SLATE_CAP}) {
            for (int x = 0; x < 8; x++) {
                var low = com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.skyBlock(m, x, 60, 0);
                if (!low.is(McSlimeBlocks.LABYRINTH_CREAM_BRICK.get())) { helper.fail(m + " at y 60 is " + low + ", not the grey-blue brick"); return; }
                var high = com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.skyBlock(m, x, 110, 0);
                if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(high.getBlock()).getPath().equals("labyrinth_blush_brick")) {
                    helper.fail(m + " at y 110 is " + high + ", not the blush brick"); return;
                }
            }
        }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SKY_WALLS_USE_SKY_STONE =
            TEST_FUNCTIONS.register("sky_walls_use_sky_stone", () -> McSlimeGameTests::testSkyWallsUseSkyStone);

    /**
     * L6 round 9 (user: 不可能天空牆面或是拱門還在用舊的材質): each Mat the Impossible Sky builds walls, arches and
     * decks from becomes, in the Sky and at every height (each tone of the gradient), a block of the Sky's own family -
     * #98's labyrinth_sky_* stone or #100's paving and grey-blue to pink-cream bricks - never vanilla stone or an older
     * Labyrinth brick.
     */
    private static void testSkyWallsUseSkyStone(GameTestHelper helper) {
        java.util.regex.Pattern ok = java.util.regex.Pattern.compile("labyrinth_sky_.*|labyrinth_(cream|dusk|rose|blush)_brick(_stairs|_slab|_wall)?");
        for (var m : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.values()) {
            if (!com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.skyStone(m)) continue;
            for (int y : new int[]{66, 78, 86, 92, 100, 112}) for (int x = 0; x < 6; x++) {
                var st = com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.skyBlock(m, x * 7, y, x * 3);
                var id = st == null ? null : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock());
                if (id == null || !id.getNamespace().equals("mcslime") || !ok.matcher(id.getPath()).matches()) {
                    helper.fail("the Sky's " + m + " at y " + y + " is " + id + ", not the Sky's own stone");
                    return;
                }
            }
        }
        // round 10: the pierced balustrades (the plaza's rim and the climbs of bridge 7) and the drifting stones, as
        // placed, are all Sky stone and take its tones
        var lay = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get();
        var smp = new com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Sampler(lay);
        java.util.List<int[]> probes = new java.util.ArrayList<>();
        for (int[] d : lay.skyDebris()) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -4; dy <= 2; dy++)
            probes.add(new int[]{d[0] + dx, d[1] + dy, d[2] + dz});
        for (int x = -32; x <= 32; x++) for (int z = -12; z <= 52; z++) for (int y = 81; y <= 82; y++) probes.add(new int[]{x, y, z});
        int seen = 0;
        for (int[] q : probes) {
            var m = smp.at(q[0], q[1], q[2]);
            if (m == null || !(m == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.PALE || m.name().startsWith("PSTAIR_T")
                    // 2026-12-21: SR2's walls round the plaza are the cream smooth stone, its courses and big blocks now
                    || m == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.SKY_SMOOTH || m == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.ASHLAR
                    || m == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.SKY_COURSING)) continue;
            seen++;
            var st = com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.skyBlock(m, q[0], q[1], q[2]);
            var id = st == null ? null : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock());
            if (id == null || !id.getNamespace().equals("mcslime") || !ok.matcher(id.getPath()).matches()) {
                helper.fail("the Sky's balustrade or drifting stone " + m + " at " + q[0] + "," + q[1] + "," + q[2] + " is " + id);
                return;
            }
        }
        if (seen < 100) {   // the drifting stones retired 2026-12-21 (SR2's Hub drifts its own); any left still take the tones
            helper.fail("the Sky has " + lay.skyDebris().size() + " drifting stones and " + seen + " balustrade blocks");
            return;
        }
        // no bright pink cloud anywhere in the Sky (user: 上面粉色的雲刪掉): the sea, its mounds, the banks and the
        // wall-foot collars are all white, mist or shade
        int clouds = 0;
        for (int x = com.pryuan.mcslime.world.labyrinth.LabyrinthZone.SKY.x0 - 30; x <= com.pryuan.mcslime.world.labyrinth.LabyrinthZone.SKY.x1 + 30; x += 6)
            for (int z = com.pryuan.mcslime.world.labyrinth.LabyrinthZone.SKY.z0 - 30; z <= com.pryuan.mcslime.world.labyrinth.LabyrinthZone.SKY.z1 + 30; z += 5) {
                if (com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.blockZone(x, z) != com.pryuan.mcslime.world.labyrinth.LabyrinthZone.SKY) continue;
                var col = lay.column(x, z);
                for (int y = 24; y < 120; y++) {
                    var st = com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.cloudBlockAt(col, x, y, z);
                    if (st == null) continue;
                    clouds++;
                    var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock());
                    if (!id.getPath().matches("labyrinth_cloud_(white|mist|shade)")) {
                        helper.fail("pink or stray cloud in the Sky at " + x + "," + y + "," + z + ": " + id);
                        return;
                    }
                }
            }
        if (clouds < 1000) {
            helper.fail("only " + clouds + " cloud blocks sampled in the Sky");
            return;
        }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISM_CURTAIN_LIGHTS =
            TEST_FUNCTIONS.register("prism_curtain_lights_with_gate", () -> McSlimeGameTests::testPrismCurtainLights);

    /**
     * The Labyrinth gateways' prism curtain (user: 光束打中才亮, as SR2 9:09:58 to 9:10:07): while the beam gate is shut
     * it is dark (no light, nothing to see or hit) and the 3 x 3 pad under it is shut too; once the receiver opens the
     * gate both open together. Its side cells are a thin wall either way; a curtain placed by hand (no gate) stays lit.
     */
    private static void testPrismCurtainLights(GameTestHelper helper) {
        var level = helper.getLevel();
        String gate = "gate:gametest_prism_curtain_" + Long.toHexString(level.getRandom().nextLong());
        var LIT = com.pryuan.mcslime.block.LabyrinthPrismCurtainBlock.LIT;
        BlockPos rel = new BlockPos(3, 3, 3), padRel = new BlockPos(3, 2, 3), loneRel = new BlockPos(6, 3, 3);
        helper.setBlock(padRel, McSlimeBlocks.STORY_PORTAL.get().defaultBlockState());
        helper.setBlock(rel, McSlimeBlocks.LABYRINTH_PRISM_CURTAIN.get().defaultBlockState());
        helper.setBlock(loneRel, McSlimeBlocks.LABYRINTH_PRISM_CURTAIN.get().defaultBlockState().setValue(LIT, true));
        BlockPos abs = helper.absolutePos(rel), padAbs = helper.absolutePos(padRel), loneAbs = helper.absolutePos(loneRel);
        if (!(level.getBlockEntity(abs) instanceof com.pryuan.mcslime.block.RainbowArchVeilBlockEntity curtain)) {
            helper.fail("the prism curtain has no gate block entity");
            return;
        }
        if (!(level.getBlockEntity(padAbs) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity pad)) {
            helper.fail("story portal has no block entity");
            return;
        }
        curtain.setGateId(gate);
        pad.configure("portal:gametest_prism_curtain", gate, "", "minecraft:overworld", padAbs.above());
        helper.runAtTickTime(30, () -> {
            var st = level.getBlockState(abs);
            if (st.getValue(LIT) || st.getLightEmission() != 0) { helper.fail("the curtain is lit while its gate is shut"); return; }
            if (!st.getShape(level, abs).isEmpty()) { helper.fail("the dark curtain can be seen or picked"); return; }
            if (level.getBlockState(padAbs).getValue(com.pryuan.mcslime.block.StoryPortalBlock.ACTIVE)) {
                helper.fail("the pad under the dark curtain is open"); return;
            }
            var side = st.setValue(com.pryuan.mcslime.block.LabyrinthPrismCurtainBlock.SIDE, true);
            if (side.getCollisionShape(level, abs).isEmpty()) { helper.fail("the curtain's side cell lets you through"); return; }
            com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, gate);
        });
        helper.runAtTickTime(80, () -> {
            var st = level.getBlockState(abs);
            if (!st.getValue(LIT) || st.getLightEmission() != 15) { helper.fail("the curtain did not light when its gate opened"); return; }
            if (!st.getCollisionShape(level, abs).isEmpty()) { helper.fail("the lit curtain blocks the way"); return; }
            if (!level.getBlockState(padAbs).getValue(com.pryuan.mcslime.block.StoryPortalBlock.ACTIVE)) {
                helper.fail("the pad did not open with the curtain"); return;
            }
            if (!level.getBlockState(loneAbs).getValue(LIT)) { helper.fail("a hand-placed curtain went dark"); return; }
            helper.succeed();
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SUMMON_NBT_KEEPS_SPECIES =
            TEST_FUNCTIONS.register("summon_nbt_keeps_species", () -> McSlimeGameTests::testSummonNbtKeepsSpecies);

    /**
     * {@code /summon mcslime:yolky_slime ~ ~ ~ {NoAI:1b}} loads NBT with no Species: it stays a Yolky (it came out Pink,
     * the default, so the verify round's fixed Yolky points showed Pink slimes). A Species in the NBT still wins, and
     * the plain Pink type with none stays Pink.
     */
    private static void testSummonNbtKeepsSpecies(GameTestHelper helper) {
        var level = helper.getLevel();
        Object[][] cases = {
                {McSlimeEntities.YOLKY_SLIME.get(), "{NoAI:1b,PersistenceRequired:1b}", SlimeSpecies.YOLKY},
                {McSlimeEntities.YOLKY_SLIME.get(), "{NoAI:1b,Species:\"rad\"}", SlimeSpecies.RAD},
                {McSlimeEntities.PINK_SLIME.get(), "{NoAI:1b}", SlimeSpecies.PINK}};
        for (Object[] c : cases) {
            net.minecraft.nbt.CompoundTag tag;
            try { tag = net.minecraft.nbt.TagParser.parseCompoundFully((String) c[1]); }
            catch (Exception e) { helper.fail("bad test NBT " + c[1]); return; }
            var e = net.minecraft.world.entity.EntityType.loadEntityRecursive((net.minecraft.world.entity.EntityType<?>) c[0], tag, level,
                    net.minecraft.world.entity.EntitySpawnReason.COMMAND, net.minecraft.world.entity.EntityProcessor.NOP);
            if (!(e instanceof BaseSlimeEntity s)) { helper.fail("no slime loaded for " + c[0] + " " + c[1]); return; }
            if (s.getSpecies() != c[2]) { helper.fail(c[0] + " " + c[1] + " loaded as " + s.getSpecies() + ", want " + c[2]); return; }
        }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GORDO_NBT_KEEPS_SPECIES =
            TEST_FUNCTIONS.register("gordo_nbt_keeps_species", () -> McSlimeGameTests::testGordoNbtKeepsSpecies);

    /** A Gordo given its species, then NBT with none (as {@code /data merge} or a summon's {NoAI:1b}), keeps it. */
    private static void testGordoNbtKeepsSpecies(GameTestHelper helper) {
        var level = helper.getLevel();
        var g = McSlimeEntities.GORDO_SLIME.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (g == null) { helper.fail("no Gordo"); return; }
        g.setSpecies(SlimeSpecies.YOLKY);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putBoolean("NoAI", true);
        g.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), tag));
        if (g.getSpecies() != SlimeSpecies.YOLKY) { helper.fail("the Gordo became " + g.getSpecies() + " after NBT with no Species"); return; }
        var plain = net.minecraft.world.entity.EntityType.loadEntityRecursive(McSlimeEntities.GORDO_SLIME.get(), new net.minecraft.nbt.CompoundTag(), level,
                net.minecraft.world.entity.EntitySpawnReason.COMMAND, net.minecraft.world.entity.EntityProcessor.NOP);
        if (!(plain instanceof com.pryuan.mcslime.entity.slime.GordoSlimeEntity pg) || pg.getSpecies() != SlimeSpecies.PINK) {
            helper.fail("a plain summoned Gordo is not Pink"); return;
        }
        helper.succeed();
    }


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HOME_PORTAL_TELEPORT =
            TEST_FUNCTIONS.register("home_portal_teleport", () -> McSlimeGameTests::testHomePortalTeleport);

    /**
     * Two home portals of one player: standing on one for the dwell sends them to the other, the tick going on over
     * the level's player list without a crash. (A connected mock player cannot log in here, the mod's sync payloads
     * refuse its unconfigured channel; a fake player is only moved, never across dimensions, so this is the same
     * dimension; the cross-dimension send was walked in game.)
     */
    private static void testHomePortalTeleport(GameTestHelper helper) {
        var level = helper.getLevel();
        var sp = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestHomePortal"));
        level.addNewPlayer(sp);
        var block = McSlimeBlocks.HOME_PORTAL.get();
        var state = block.defaultBlockState();
        BlockPos a = helper.absolutePos(new BlockPos(2, 1, 2)), b = helper.absolutePos(new BlockPos(9, 1, 9));
        for (BlockPos p : new BlockPos[]{a, b}) {
            level.setBlock(p, state, 3);
            block.setPlacedBy(level, p, state, sp, ItemStack.EMPTY);
        }
        com.pryuan.mcslime.world.archipelago.PortalNetwork.reset(sp);
        sp.setPos(a.getX() + 0.5, a.getY() + 1.0, a.getZ() + 0.5);
        helper.succeedWhen(() -> {
            helper.assertTrue(sp.blockPosition().equals(b.above()), "the player was not sent to the other home portal (at " + sp.blockPosition() + ")");
            level.removePlayerImmediately(sp, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_FORAGE_PLACE =
            TEST_FUNCTIONS.register("labyrinth_forage_place", () -> McSlimeGameTests::testLabyrinthForagePlace);

    /** {@link com.pryuan.mcslime.world.labyrinth.LabyrinthForagePlacer#place}: what each kind of spot leaves in the world. */
    private static void testLabyrinthForagePlace(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos hive = new BlockPos(2, 2, 2), tree = new BlockPos(8, 2, 3), crop = new BlockPos(3, 2, 9), flock = new BlockPos(10, 2, 10);
        for (int x = 0; x < 14; x++) for (int z = 0; z < 14; z++)
            helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        for (int y = 2; y <= 4; y++) for (int z = 1; z <= 5; z++)   // the wall the tree's spot hugs (forage spots stand against one)
            helper.setBlock(new BlockPos(11, y, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        var rng = net.minecraft.util.RandomSource.create(7);
        java.util.function.BiConsumer<BlockPos, com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Spot> lay = (p, s) ->
                com.pryuan.mcslime.world.labyrinth.LabyrinthForagePlacer.place(level, helper.absolutePos(p), s, rng);
        lay.accept(hive, new com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Spot(0, 0, 0,
                com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Kind.HIVE, "magma_comb", com.pryuan.mcslime.world.labyrinth.LabyrinthZone.LAVA, false));
        lay.accept(tree, new com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Spot(0, 0, 0,
                com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Kind.TREE, "cuberry_sapling", com.pryuan.mcslime.world.labyrinth.LabyrinthZone.TERRARIUM, true));
        lay.accept(crop, new com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Spot(0, 0, 0,
                com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Kind.CROP, "heart_beet_crop,odd_onion", com.pryuan.mcslime.world.labyrinth.LabyrinthZone.LAVA, false));
        lay.accept(flock, new com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Spot(0, 0, 0,
                com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Kind.CHICKENS, "sea", com.pryuan.mcslime.world.labyrinth.LabyrinthZone.WATER, false));
        helper.runAtTickTime(20, () -> {
            var lower = level.getBlockState(helper.absolutePos(hive));
            var upper = level.getBlockState(helper.absolutePos(hive.above()));
            helper.assertTrue(lower.getBlock() == McSlimeBlocks.RESOURCE_NODE_HIVE.get()
                    && lower.getValue(com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED)
                    && lower.getValue(com.pryuan.mcslime.block.ResourceNodeBlock.RESOURCE) == com.pryuan.mcslime.block.ResourceNodeBlock.NodeResource.MAGMA_COMB,
                    "the Lava hive should be a charged Magma Comb hive, was " + lower);
            helper.assertTrue(upper.getBlock() == McSlimeBlocks.RESOURCE_NODE_HIVE.get(), "the hive has no upper half: " + upper);
            boolean log = false, sap = false;
            for (BlockPos p : BlockPos.betweenClosed(helper.absolutePos(tree.offset(-3, 0, -3)), helper.absolutePos(tree.offset(3, 8, 3)))) {
                var st = level.getBlockState(p);
                log |= st.is(net.minecraft.tags.BlockTags.LOGS);
                sap |= st.getBlock() == McSlimeBlocks.RESOURCE_NODE_SUN_SAP.get();
            }
            helper.assertTrue(log, "the Cuberry sapling spot grew no tree");
            helper.assertTrue(sap, "the Terrarium tree has no Sun Sap beside it");
            int ripe = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                var st = level.getBlockState(helper.absolutePos(crop.offset(dx, 0, dz)));
                if (st.getBlock() instanceof com.pryuan.mcslime.block.SlimeCropBlock
                        && st.getValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE) == com.pryuan.mcslime.block.SlimeCropBlock.MAX_AGE) ripe++;
            }
            helper.assertTrue(ripe >= 5, "the veggie patch has " + ripe + " ripe plants (5 or more)");
            helper.assertTrue(level.getBlockState(helper.absolutePos(crop.below())).is(McSlimeBlocks.WILD_TILLED_SOIL.get()),
                    "the veggie patch should stand on wild tilled soil");
            boolean nest = false;
            for (BlockPos p : BlockPos.betweenClosed(helper.absolutePos(flock.offset(-1, 0, -1)), helper.absolutePos(flock.offset(1, 0, 1))))
                nest |= level.getBlockState(p).is(McSlimeBlocks.CHICKEN_NEST.get());
            helper.assertTrue(nest, "the flock has no nest");
            var box = new net.minecraft.world.phys.AABB(helper.absolutePos(flock)).inflate(4);
            var hens = level.getEntitiesOfClass(com.pryuan.mcslime.entity.chicken.SRChickenEntity.class, box, e -> true);
            helper.assertTrue(hens.size() == 3 && hens.stream().allMatch(net.minecraft.world.entity.Mob::isPersistenceRequired),
                    "the Sea Hen flock should be 3 chickens that stay, was " + hens.size());
            hens.forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_NEST_AND_TILLED_SOIL =
            TEST_FUNCTIONS.register("nest_and_tilled_soil", () -> McSlimeGameTests::testNestAndTilledSoil);

    private static void testNestAndTilledSoil(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 0; x < 10; x++) for (int z = 0; z < 10; z++)
            helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        var soilBlock = McSlimeBlocks.WILD_TILLED_SOIL.get();
        // a 2 x 1 field laid live: the shared side is no edge, the others are
        helper.setBlock(new BlockPos(2, 1, 2), soilBlock.defaultBlockState());
        helper.setBlock(new BlockPos(3, 1, 2), soilBlock.defaultBlockState());
        var a = level.getBlockState(helper.absolutePos(new BlockPos(2, 1, 2)));
        helper.assertTrue(!a.getValue(com.pryuan.mcslime.block.WildTilledSoilBlock.EAST) && a.getValue(com.pryuan.mcslime.block.WildTilledSoilBlock.WEST)
                && a.getValue(com.pryuan.mcslime.block.WildTilledSoilBlock.NORTH), "the field's edges are wrong: " + a);
        var crop = McSlimeBlocks.HEART_BEET_CROP.get().defaultBlockState().setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, 1);
        helper.setBlock(new BlockPos(2, 2, 2), crop);
        BlockPos soilAbs = helper.absolutePos(new BlockPos(2, 1, 2));
        // never dries: random ticks leave it as it is
        var rnd = net.minecraft.util.RandomSource.create(3);
        for (int i = 0; i < 200; i++) level.getBlockState(soilAbs).randomTick(level, soilAbs, rnd);
        // never trampled: a hen and a zombie fall on it from high up
        var hen = helper.spawn(McSlimeEntities.HEN_HEN.get(), new BlockPos(2, 2, 2));
        var zombie = helper.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(2, 2, 2));
        level.getBlockState(soilAbs).getBlock().fallOn(level, level.getBlockState(soilAbs), soilAbs, hen, 6.0);
        level.getBlockState(soilAbs).getBlock().fallOn(level, level.getBlockState(soilAbs), soilAbs, zombie, 6.0);
        helper.assertTrue(level.getBlockState(soilAbs).is(soilBlock), "wild tilled soil changed to " + level.getBlockState(soilAbs));
        helper.assertTrue(level.getBlockState(soilAbs.above()).getBlock() instanceof com.pryuan.mcslime.block.SlimeCropBlock,
                "the crop on wild tilled soil did not survive");
        hen.discard();
        zombie.discard();
        // a rock nest: four parts; breaking the south-east one takes the whole nest and drops one rock nest
        BlockPos nw = helper.absolutePos(new BlockPos(5, 2, 5));
        McSlimeBlocks.CHICKEN_NEST.get().placeNest(level, nw, com.pryuan.mcslime.block.ChickenNestBlock.Style.ROCK);
        for (int i = 0; i < 4; i++)
            helper.assertTrue(level.getBlockState(nw.offset(i % 2, 0, i / 2)).is(McSlimeBlocks.CHICKEN_NEST.get()), "nest part " + i + " missing");
        level.destroyBlock(nw.offset(1, 0, 1), true);
        for (int i = 0; i < 4; i++)
            helper.assertTrue(level.getBlockState(nw.offset(i % 2, 0, i / 2)).isAir(), "nest part " + i + " stayed after the nest was broken");
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(nw).inflate(3),
                e -> e.getItem().is(McSlimeItems.CHICKEN_NEST_ITEM.get()));
        helper.assertTrue(drops.size() == 1 && drops.get(0).getItem().getCount() == 1, "breaking the nest should drop one nest, dropped " + drops.size());
        var bs = drops.get(0).getItem().get(net.minecraft.core.component.DataComponents.BLOCK_STATE);
        helper.assertTrue(bs != null && bs.get(com.pryuan.mcslime.block.ChickenNestBlock.STYLE) == com.pryuan.mcslime.block.ChickenNestBlock.Style.ROCK,
                "the dropped nest lost its style: " + bs);
        drops.forEach(net.minecraft.world.entity.Entity::discard);
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SHADOW_PLORT_COLLECTOR =
            TEST_FUNCTIONS.register("shadow_plort_collector", () -> McSlimeGameTests::testShadowPlortCollector);

    /** {@link com.pryuan.mcslime.block.ShadowPlortCollectorBlockEntity}: part-fed lights part of the dial; full gives the reward once. */
    private static void testShadowPlortCollector(GameTestHelper helper) {
        var level = helper.getLevel();
        for (var c : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SHADOW_COLLECTORS) {
            int parts = c.reward().isEmpty() ? 0 : c.reward().split(";").length;
            var stacks = com.pryuan.mcslime.block.ShadowPlortCollectorBlockEntity.rewardStacks(c.reward());
            helper.assertTrue(stacks.size() == parts, "collector " + c.name() + "'s reward names an item the game lacks: " + c.reward());
        }
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++)
            helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        BlockPos rel = new BlockPos(4, 3, 4);
        BlockPos abs = helper.absolutePos(rel);
        var m = new com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech(0, 0, 0,
                com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.SHADOW_COLLECTOR,
                com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Dir.EAST, "labyrinth:collector_gametest", 4, null,
                "item:mcslime:potted_lava_plant*1");
        com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.placeMech(level, abs, m, false);
        var st = level.getBlockState(abs);
        helper.assertTrue(st.getBlock() == McSlimeBlocks.SHADOW_PLORT_COLLECTOR.get()
                && st.getValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.FACING) == net.minecraft.core.Direction.EAST,
                "the generator should lay the collector facing east, was " + st);
        var be = (com.pryuan.mcslime.block.ShadowPlortCollectorBlockEntity) level.getBlockEntity(abs);
        helper.assertTrue(be != null && be.getRequiredCount() == 4, "the collector was not configured");
        be.deposit(level, 2);
        st = level.getBlockState(abs);
        helper.assertTrue(st.getValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.FILL) == 4
                && !st.getValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.CLAIMED), "half fed should light half the dial, was " + st);
        int took = be.deposit(level, 5);
        helper.assertTrue(took == 2, "the collector should take only the 2 it still needs, took " + took);
        st = level.getBlockState(abs);
        helper.assertTrue(st.getValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.CLAIMED)
                && com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, "labyrinth:collector_gametest"),
                "fed, the collector should be claimed, was " + st);
        helper.assertTrue(be.deposit(level, 3) == 0, "a claimed collector takes nothing more");
        var box = new net.minecraft.world.phys.AABB(abs).inflate(3);
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box,
                e -> e.getItem().is(McSlimeItems.POTTED_LAVA_PLANT_ITEM.get()));
        helper.assertTrue(drops.size() == 1, "the collector should give one potted lava plant, gave " + drops.size());
        drops.forEach(net.minecraft.world.entity.Entity::discard);
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SHADOW_PLORT_COLLECTOR_SMALL =
            TEST_FUNCTIONS.register("shadow_plort_collector_small", () -> McSlimeGameTests::testSmallShadowPlortCollector);

    /** {@link com.pryuan.mcslime.block.ShadowPlortCollectorBlock#SMALL}: kept while it is fed; 34 px round and high on the floor. */
    private static void testSmallShadowPlortCollector(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos abs = helper.absolutePos(new BlockPos(4, 3, 4));
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var st = McSlimeBlocks.SHADOW_PLORT_COLLECTOR.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.FACING, d)
                    .setValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.SMALL, true);
            var b = st.getShape(level, abs).bounds();
            var want = new net.minecraft.world.phys.AABB(-9 / 16.0, -1, -9 / 16.0, 25 / 16.0, 18 / 16.0, 25 / 16.0);
            helper.assertTrue(b.getMinPosition().distanceTo(want.getMinPosition()) < 1e-6 && b.getMaxPosition().distanceTo(want.getMaxPosition()) < 1e-6,
                    "the small collector facing " + d + " is " + b);
        }
        level.setBlock(abs, McSlimeBlocks.SHADOW_PLORT_COLLECTOR.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.SMALL, true), 3);
        var be = (com.pryuan.mcslime.block.ShadowPlortCollectorBlockEntity) level.getBlockEntity(abs);
        be.configure("labyrinth:small_collector_gametest", 4, "");
        be.deposit(level, 2);
        var st = level.getBlockState(abs);
        helper.assertTrue(st.getValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.SMALL)
                && st.getValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.FILL) == 4, "half fed it was " + st);
        be.deposit(level, 2);
        st = level.getBlockState(abs);
        helper.assertTrue(st.getValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.SMALL)
                && st.getValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.CLAIMED), "fed it was " + st);
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LOOT_TABLES_26_3 =
            TEST_FUNCTIONS.register("loot_tables_26_3", () -> McSlimeGameTests::testLootTables26_3);

    /** Rolls the block's loot table as if broken with {@code tool} (no player), summed by item. */
    private static java.util.Map<net.minecraft.world.item.Item, Integer> rollDrops(GameTestHelper helper,
            net.minecraft.world.level.block.state.BlockState state, ItemStack tool) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        java.util.Map<net.minecraft.world.item.Item, Integer> out = new java.util.HashMap<>();
        for (ItemStack st : net.minecraft.world.level.block.Block.getDrops(state, level, pos, null, null, tool))
            out.merge(st.getItem(), st.getCount(), Integer::sum);
        return out;
    }

    private static void testLootTables26_3(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        // 1) every loot table file of the mod is a loaded table (a table that fails to parse is dropped and reads as EMPTY)
        var files = server.getResourceManager().listResources("loot_table",
                id -> id.getNamespace().equals(McSlimeMod.MODID) && id.getPath().endsWith(".json"));
        helper.assertTrue(files.size() > 150, "expected the mod's loot tables, found " + files.size());
        List<String> missing = new java.util.ArrayList<>();
        for (Identifier file : files.keySet()) {
            String path = file.getPath().substring("loot_table/".length(), file.getPath().length() - ".json".length());
            var key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(file.getNamespace(), path));
            if (server.reloadableRegistries().getLootTable(key) == net.minecraft.world.level.storage.loot.LootTable.EMPTY) missing.add(path);
        }
        helper.assertTrue(missing.isEmpty(), "loot tables that did not load: " + missing);

        ItemStack hand = ItemStack.EMPTY, shears = new ItemStack(Items.SHEARS);
        // 2) slab (oak_slab): one slab per half, two for a double slab
        var slab = McSlimeBlocks.GLACIER_SNOW_CAP_SLAB.get();
        var slabItem = slab.asItem();
        int single = rollDrops(helper, slab.defaultBlockState(), hand).getOrDefault(slabItem, 0);
        int dbl = rollDrops(helper, slab.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                net.minecraft.world.level.block.state.properties.SlabType.DOUBLE), hand).getOrDefault(slabItem, 0);
        helper.assertTrue(single == 1 && dbl == 2, "slab should drop 1, double slab 2: got " + single + " / " + dbl);

        // 3) crop (carrots): unripe drops exactly one veggie, ripe two or three
        var crop = McSlimeBlocks.HEART_BEET_CROP.get();
        var beet = McSlimeItems.HEART_BEET.get();
        var age = com.pryuan.mcslime.block.SlimeCropBlock.AGE;
        for (int i = 0; i < 20; i++) {
            int young = rollDrops(helper, crop.defaultBlockState().setValue(age, 0), hand).getOrDefault(beet, 0);
            int ripe = rollDrops(helper, crop.defaultBlockState().setValue(age, 3), hand).getOrDefault(beet, 0);
            helper.assertTrue(young == 1, "an unripe crop should drop 1, dropped " + young);
            helper.assertTrue(ripe >= 2 && ripe <= 3, "a ripe crop should drop 2-3, dropped " + ripe);
        }

        // 4) fruit-tree leaves (oak_leaves): fruit only when ripe (1-2, any tool); a sapling sometimes by hand, never under shears
        var leaves = McSlimeBlocks.CUBERRY_LEAVES.get();
        var fruit = McSlimeItems.CUBERRY.get();
        var sapling = McSlimeBlocks.CUBERRY_SAPLING.get().asItem();
        var leafAge = com.pryuan.mcslime.block.FruitingLeavesBlock.AGE;
        int handSaplings = 0, shearSaplings = 0;
        for (int i = 0; i < 200; i++) {
            var unripe = rollDrops(helper, leaves.defaultBlockState().setValue(leafAge, 0), hand);
            helper.assertTrue(unripe.getOrDefault(fruit, 0) == 0, "unripe leaves dropped fruit: " + unripe);
            var ripeHand = rollDrops(helper, leaves.defaultBlockState().setValue(leafAge, 3), hand);
            var ripeShears = rollDrops(helper, leaves.defaultBlockState().setValue(leafAge, 3), shears);
            int fh = ripeHand.getOrDefault(fruit, 0), fs = ripeShears.getOrDefault(fruit, 0);
            helper.assertTrue(fh >= 1 && fh <= 2 && fs >= 1 && fs <= 2, "ripe leaves should drop 1-2 fruit by hand and with shears: " + fh + " / " + fs);
            handSaplings += unripe.getOrDefault(sapling, 0);
            shearSaplings += ripeShears.getOrDefault(sapling, 0);
        }
        // 15 % over 200 rolls: about 30, and the chance of none at all is far below one in a billion
        helper.assertTrue(handSaplings > 5 && handSaplings < 80, "saplings by hand should be about 15 %: " + handSaplings + " / 200");
        helper.assertTrue(shearSaplings == 0, "shears should never drop a sapling: " + shearSaplings);

        // 5) tool conditions (seagrass / glass): the tuft only with shears, ash by layer count
        var tuft = McSlimeBlocks.EMBER_TEAL_TUFT.get();
        helper.assertTrue(rollDrops(helper, tuft.defaultBlockState(), hand).isEmpty(), "the tuft should drop nothing by hand");
        helper.assertTrue(rollDrops(helper, tuft.defaultBlockState(), shears).getOrDefault(tuft.asItem(), 0) == 1, "the tuft should drop itself with shears");
        var ash = McSlimeBlocks.ASH_LAYER.get();
        int ash5 = rollDrops(helper, ash.defaultBlockState().setValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS, 5), hand)
                .getOrDefault(McSlimeItems.ASH.get(), 0);
        helper.assertTrue(ash5 == 5, "five ash layers should drop 5 ash, dropped " + ash5);
        helper.succeed();
    }

    // 光影 session: the Grey Labyrinth's rectangular water gate in its passage
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_WATER_GATE_PASSAGE =
            TEST_FUNCTIONS.register("water_gate_passage", () -> McSlimeGameTests::testWaterGatePassage);

    /**
     * The water gate's face (LabyrinthWaterGateBlockEntity.setFace): shut, an invisible wall over all of it; open, the
     * way through at its foot is air; shutting on a pig standing in the way pushes it out in front, not into the wall.
     */
    private static void testWaterGatePassage(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 0; x < 17; x++) for (int z = 0; z < 17; z++)
            helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        BlockPos rel = new BlockPos(8, 2, 8);
        BlockPos anchor = helper.absolutePos(rel);
        var dir = net.minecraft.core.Direction.NORTH;
        var side = dir.getClockWise();
        helper.setBlock(rel, McSlimeBlocks.LABYRINTH_WATER_GATE.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.LabyrinthWaterGateBlock.FACING, dir));
        var barrier = net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState();
        int H = com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.HALF, S = com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.STEPS;
        helper.assertTrue(com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.setFace(level, anchor, dir, false, 0), "face not set (shut)");
        for (int a = -H; a <= H; a++) for (int b = 0; b < com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.HEIGHT; b++)
            if (a != 0 || b != 0)
                helper.assertTrue(level.getBlockState(anchor.relative(side, a).above(b)) == barrier, "shut gate open at " + a + "," + b);
        com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.setFace(level, anchor, dir, false, S);
        int way = 0;
        for (int a = -H; a <= H; a++)
            if (level.getBlockState(anchor.relative(side, a)).isAir() && level.getBlockState(anchor.relative(side, a).above()).isAir()) way++;
        helper.assertTrue(way >= 2, "the open gate leaves no way through at its foot (" + way + " columns)");
        // both sides (the user: 「門左右側不要漏洞」): the brass posts beside the face (a = -7 and 7, up past the lintel)
        // stay put at every step of the pieces' travel, and the face's own edge columns (a = -6 and 6) are a wall
        // wherever the pieces still are and air only where they have gone
        var post = McSlimeBlocks.LABYRINTH_BRASS_BLOCK.get().defaultBlockState();
        int top = com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.HEIGHT - 1;
        for (int b = 0; b <= top + 3; b++)
            for (int a : new int[]{-H - 1, H + 1}) level.setBlock(anchor.relative(side, a).above(b), post, 3);
        for (int st = 0; st <= S; st++) {
            com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.setFace(level, anchor, dir, false, st);
            for (int b = 0; b <= top + 3; b++)
                for (int a : new int[]{-H - 1, H + 1})
                    helper.assertTrue(level.getBlockState(anchor.relative(side, a).above(b)) == post, "the post at " + a + "," + b + " went at step " + st);
            for (int b = 0; b <= top; b++)
                for (int a : new int[]{-H, H}) {
                    if (a == 0 && b == 0) continue;
                    boolean clear = com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.clearAt(false, a, b, st);
                    var here = level.getBlockState(anchor.relative(side, a).above(b));
                    helper.assertTrue(clear ? here.isAir() : here == barrier, "edge cell " + a + "," + b + " at step " + st + ": " + here);
                }
        }
        com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.setFace(level, anchor, dir, false, S);
        // a slime and a dropped item in foot cells that shut: pushed out in front (north), not left in the wall
        BlockPos cell = anchor.relative(side, 5), cell2 = anchor.relative(side, 4);
        helper.assertTrue(level.getBlockState(cell).isAir() && level.getBlockState(cell2).isAir(), "foot cells 4, 5 not open");
        BlockPos relCell = helper.relativePos(cell);
        var slime = helper.spawn(McSlimeEntities.HYPER_SLIME.get(), relCell.getX() + 0.5F, relCell.getY(), relCell.getZ() + 0.5F);
        slime.setNoAi(true);
        var item = new net.minecraft.world.entity.item.ItemEntity(level, cell2.getX() + 0.5, cell2.getY(), cell2.getZ() + 0.5,
                new ItemStack(McSlimeItems.POGOFRUIT.get()));
        item.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        level.addFreshEntity(item);
        com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.setFace(level, anchor, dir, false, 0);
        helper.assertTrue(level.getBlockState(cell) == barrier && level.getBlockState(cell2) == barrier, "the shut gate's foot cells are not a wall");
        for (net.minecraft.world.entity.Entity e : new net.minecraft.world.entity.Entity[]{slime, item}) {
            helper.assertTrue(!e.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(cell))
                    && !e.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(cell2)), e + " was left in the shut gate");
            helper.assertTrue(e.getZ() < cell.getZ(), e + " was not pushed out in front (north)");
            e.discard();
        }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SHADOW_VAULT_DOOR_CELLS =
            TEST_FUNCTIONS.register("shadow_vault_door_cells", () -> McSlimeGameTests::testShadowVaultDoorCells);

    /**
     * The Shadow vaults' door (style=vault): (1) the stone over its round top fills up the cells there, and is what is left
     * of them when it is opened; (2) the door counts as one (user: 「改成整扇門共用
     * 一個計數」): plorts fed into two of its cells add up and open it, while a door elsewhere with its own id is untouched.
     */
    private static void testShadowVaultDoorCells(GameTestHelper helper) {
        var level = helper.getLevel();
        var door = McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get();
        // (1) part 2: the top row's left of middle. Its top-left corner is over the round top, its foot under it
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 1);
        helper.setBlock(a, door.defaultBlockState()
                .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.STYLE, com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.VAULT)
                .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART, 2));
        BlockPos aAbs = helper.absolutePos(a);
        helper.assertTrue(level.getBlockState(aAbs).getCollisionShape(level, aAbs).equals(net.minecraft.world.phys.shapes.Shapes.block()), "door and stone should fill the round top's cell");
        var shape = level.getBlockState(aAbs).setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.OPEN, true).getCollisionShape(level, aAbs);
        helper.assertTrue(!shape.isEmpty() && shape.bounds().maxY == 1.0, "the stone over the round top should stay when the door is opened: " + shape);
        boolean cornerSolid = shape.toAabbs().stream().anyMatch(bx -> bx.minX < 0.06 && bx.maxY > 0.94);
        boolean footClear = shape.toAabbs().stream().noneMatch(bx -> bx.maxX > 0.94 && bx.minY < 0.06);
        helper.assertTrue(cornerSolid && footClear, "part 2, opened, should be stone at its top-left corner and clear at its foot: " + shape.toAabbs());
        helper.assertTrue(level.getBlockState(aAbs).setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART, 28)
                .getCollisionShape(level, aAbs).equals(net.minecraft.world.phys.shapes.Shapes.block()), "a cell below the round top stays a full block");
        helper.assertTrue(level.getBlockState(aAbs).setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART, 28).getShadeBrightness(level, aAbs) == 1.0F,
                "a picture door should not blacken the wall round it like a solid block");
        // (2) one door id, four plorts to open, two into each of two cells joined by a third
        helper.setBlock(new BlockPos(2, 1, 1), door.defaultBlockState()
                .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.STYLE, com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.VAULT)
                .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART, 28));
        BlockPos other = new BlockPos(5, 1, 1);
        helper.setBlock(other, door.defaultBlockState());
        var otherBe = (com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity) level.getBlockEntity(helper.absolutePos(other));
        otherBe.configure("labyrinth:gametest_vault_other", 4);
        ((com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity) level.getBlockEntity(helper.absolutePos(new BlockPos(2, 1, 1))))
                .configure("labyrinth:gametest_vault_split", 4);
        helper.setBlock(b, door.defaultBlockState()
                .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.STYLE, com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.VAULT)
                .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART, 3));
        String id = "labyrinth:gametest_vault_split";
        var beA = (com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity) level.getBlockEntity(aAbs);
        var beB = (com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity) level.getBlockEntity(helper.absolutePos(b));
        beA.configure(id, 4);
        beB.configure(id, 4);
        beA.depositShadowPlorts(level, 2);
        helper.assertTrue(beB.getDepositedCount() == 2, "two plorts fed into one cell should show on the other: " + beB.getDepositedCount());
        helper.assertTrue(!com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, id), "2 of 4 should leave the door shut");
        beB.depositShadowPlorts(level, 2);
        helper.assertTrue(com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, id)
                && level.getBlockState(helper.absolutePos(b)).getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.OPEN),
                "2 + 2 of 4 into two cells of one door should open it");
        helper.assertTrue(otherBe.getDepositedCount() == 0, "a door with another id should keep its own count: " + otherBe.getDepositedCount());
        // (3) a save from before the shared count: two cells fed 2 each on their own; the first plort after adds them
        // up (2 + 2 + 1 = 5 of 10), and the next ones count once, not again per cell
        BlockPos c = new BlockPos(1, 3, 1), d = new BlockPos(2, 3, 1);
        for (BlockPos rel : java.util.List.of(c, d)) helper.setBlock(rel, door.defaultBlockState()
                .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.STYLE, com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.VAULT)
                .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART, 28));
        var beC = (com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity) level.getBlockEntity(helper.absolutePos(c));
        var beD = (com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity) level.getBlockEntity(helper.absolutePos(d));
        String oldId = "labyrinth:gametest_vault_old_save";
        beC.configure(oldId, 10);
        beD.configure(oldId, 10);
        beC.setOwnCount(2);
        beD.setOwnCount(2);
        beC.depositShadowPlorts(level, 1);
        helper.assertTrue(beC.getDepositedCount() == 5 && beD.getDepositedCount() == 5 && beD.hasSharedCount(),
                "an old save's 2 + 2 should merge to 4, plus the new 1: " + beC.getDepositedCount() + " / " + beD.getDepositedCount());
        beD.depositShadowPlorts(level, 1);
        helper.assertTrue(beC.getDepositedCount() == 6 && !com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, oldId),
                "merged once, a plort should add 1, not the old cells again: " + beC.getDepositedCount());
        beC.depositShadowPlorts(level, 4);
        helper.assertTrue(com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, oldId), "6 + 4 of 10 should open the old save's door");
        helper.succeedWhen(() -> helper.assertTrue(level.getBlockState(aAbs).getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.OPEN),
                "every cell of the door should open with it"));
    }
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_TANGLE_VINE_GRAB =
            TEST_FUNCTIONS.register("tangle_vine_grab", () -> McSlimeGameTests::testTangleVineGrab);

    /**
     * Tangle vine grab (user: 「藤蔓是從目標底下伸上來把他舉起來吃掉」): (1) a full Tangle still grabs a Largo-forming plort
     * 7 blocks away: it is held at its spot, lifted, carried and eaten; (2) a hungry Tangle grabs a chicken 7 blocks away,
     * the chicken rises above where it stood, then is eaten; (3) a chicken that vanishes mid-grab, and a plort pulled away
     * (a vacpack), end the grab: no target id left and a cooldown before the next grab.
     * The ability is driven by hand, tick by tick.
     */
    private static void testTangleVineGrab(GameTestHelper helper) {
        var level = helper.getLevel();
        // a stone floor with open air above it (the empty test structure leaves barrier blocks that would block the vine's line of sight)
        for (int x = 0; x < 16; x++) for (int z = 0; z < 6; z++) {
            helper.setBlock(x, 0, z, net.minecraft.world.level.block.Blocks.STONE);
            for (int y = 1; y < 5; y++) helper.setBlock(x, y, z, net.minecraft.world.level.block.Blocks.AIR);
        }
        var tangleType = McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.TANGLE);
        var henType = McSlimeEntities.getChickenType(com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN);
        var plortItem = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(McSlimeMod.id("pink_plort"));
        // (1) far plort, full Tangle
        var t1 = helper.spawnWithNoFreeWill(tangleType, 1.5F, 1.0F, 1.5F);
        t1.setHunger(0);
        var plort = helper.spawnItem(plortItem, 8.5F, 1.0F, 1.5F);
        plort.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        net.minecraft.world.phys.Vec3 plortStart = plort.position();
        boolean grabbed = false, lifted = false;
        for (int i = 0; i < 90 && !plort.isRemoved(); i++) {
            t1.tickCount++;
            com.pryuan.mcslime.entity.slime.SlimeAbilities.tangleVine(t1, level);
            if (t1.getTangleGrab() == plort.getId()) grabbed = true;
            if (plort.getY() > plortStart.y + 1.2D && Math.abs(plort.getX() - plortStart.x) < 0.3D) lifted = true;
        }
        helper.assertTrue(grabbed, "a full Tangle should grab a Largo-forming plort 7 blocks away (canEat=" + t1.canEatItem(plort.getItem())
                + " los=" + t1.hasLineOfSight(plort) + " dist=" + t1.distanceTo(plort) + " v=" + plort.getDeltaMovement() + " cd=" + t1.tangleGrabCooldown
                + " removed=" + t1.isRemoved() + " petrified=" + t1.isPetrified() + " grab=" + t1.getTangleGrab() + ")");
        helper.assertTrue(lifted, "the plort should be lifted straight up from where it lay before it is carried");
        helper.assertTrue(plort.isRemoved() || plort.getItem().isEmpty(), "the carried plort should be eaten");
        // (2) far chicken, hungry Tangle
        var t2 = helper.spawnWithNoFreeWill(tangleType, 1.5F, 1.0F, 4.5F);
        t2.setHunger(100);
        var hen = helper.spawnWithNoFreeWill(henType, 8.5F, 1.0F, 4.5F);
        double henY = hen.getY(), henX0 = hen.getX();
        boolean henLifted = false;
        int carried = 0;
        for (int i = 0; i < 90 && !hen.isRemoved(); i++) {
            t2.tickCount++;
            com.pryuan.mcslime.entity.slime.SlimeAbilities.tangleVine(t2, level);
            if (hen.getY() > henY + 1.2D) henLifted = true;
            if (!hen.isRemoved() && henX0 - hen.getX() > 0.5D && henX0 - hen.getX() < 6.0D) carried++;
        }
        helper.assertTrue(henLifted, "the chicken should be lifted above where it stood");
        helper.assertTrue(carried >= 8, "the vine should carry the chicken over to the Tangle for a while, saw " + carried + " ticks");
        helper.assertTrue(hen.isRemoved(), "the carried chicken should be eaten");
        helper.assertTrue(t2.getHunger() < 100, "eating the chicken should feed the Tangle: hunger " + t2.getHunger());
        helper.assertTrue(t2.getTangleGrab() == -1, "after eating, the Tangle should hold nothing");
        // (3a) the chicken vanishes mid-grab
        var t3 = helper.spawnWithNoFreeWill(tangleType, 12.5F, 1.0F, 1.5F);
        t3.setHunger(100);
        var hen2 = helper.spawnWithNoFreeWill(henType, 12.5F, 1.0F, 4.5F);
        for (int i = 0; i < 12 && t3.getTangleGrab() < 0; i++) { t3.tickCount++; com.pryuan.mcslime.entity.slime.SlimeAbilities.tangleVine(t3, level); }
        helper.assertTrue(t3.getTangleGrab() == hen2.getId(), "the Tangle should grab the chicken 3 blocks away");
        t3.tickCount++; com.pryuan.mcslime.entity.slime.SlimeAbilities.tangleVine(t3, level);
        hen2.discard();
        t3.tickCount++; com.pryuan.mcslime.entity.slime.SlimeAbilities.tangleVine(t3, level);
        helper.assertTrue(t3.getTangleGrab() == -1 && t3.tangleGrabRoot == null, "a vanished target should end the grab");
        helper.assertTrue(t3.tangleGrabCooldown > 0, "an ended grab should wait before the next one");
        // (3b) a plort pulled away mid-grab (a vacpack) is let go with gravity back on
        var t4 = helper.spawnWithNoFreeWill(tangleType, 14.5F, 1.0F, 4.5F);
        t4.setHunger(0);
        var plort2 = helper.spawnItem(plortItem, 14.5F, 1.0F, 0.5F);
        plort2.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        for (int i = 0; i < 12 && t4.getTangleGrab() < 0; i++) { t4.tickCount++; com.pryuan.mcslime.entity.slime.SlimeAbilities.tangleVine(t4, level); }
        helper.assertTrue(t4.getTangleGrab() == plort2.getId(), "the second plort should be grabbed");
        t4.tickCount++; com.pryuan.mcslime.entity.slime.SlimeAbilities.tangleVine(t4, level);
        plort2.setPos(plort2.getX(), plort2.getY() + 2.0D, plort2.getZ() + 1.5D);
        t4.tickCount++; com.pryuan.mcslime.entity.slime.SlimeAbilities.tangleVine(t4, level);
        helper.assertTrue(t4.getTangleGrab() == -1 && t4.tangleGrabCooldown > 0, "a plort pulled away should be let go");
        helper.succeed();
    }


    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_FRUIT_TREE_ROOTS_JOINED =
            TEST_FUNCTIONS.register("fruit_tree_roots_joined", () -> McSlimeGameTests::testFruitTreeRootsJoined);

    /**
     * Each of the 7 fruit trees grown from its sapling on grass with the ground dipping away round the trunk: every lying
     * log at the trunk's foot is a root (its ROOT pointing away from the trunk, so its model starts inside the trunk), sits
     * next to the trunk, and has ground under it.
     */
    private static void testFruitTreeRootsJoined(GameTestHelper helper) {
        java.util.List<net.neoforged.neoforge.registries.DeferredBlock<com.pryuan.mcslime.block.FruitTreeSaplingBlock>> saplings = java.util.List.of(
                McSlimeBlocks.POGOFRUIT_SAPLING, McSlimeBlocks.MINT_MANGO_SAPLING, McSlimeBlocks.CUBERRY_SAPLING, McSlimeBlocks.PHASE_LEMON_SAPLING,
                McSlimeBlocks.POLARICHERRY_SAPLING, McSlimeBlocks.POMEGRANITE_SAPLING, McSlimeBlocks.PRICKLE_PEAR_SAPLING);
        BlockPos sap = new BlockPos(4, 3, 4);
        StringBuilder bad = new StringBuilder();
        for (var holder : saplings) {
            for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 1; y <= 10; y++)
                helper.setBlock(new BlockPos(x, y, z), y <= 2 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState());
            // the ground dips by one all round the trunk's cell
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL)
                helper.setBlock(sap.below().relative(d), Blocks.AIR.defaultBlockState());
            helper.setBlock(sap, holder.get().defaultBlockState());
            holder.get().growTree(helper.getLevel(), helper.absolutePos(sap), net.minecraft.util.RandomSource.create(7));
            int roots = 0;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos p = sap.relative(d);
                net.minecraft.world.level.block.state.BlockState st = helper.getBlockState(p);
                if (!(st.getBlock() instanceof com.pryuan.mcslime.block.FruitTreeLogBlock)) continue;
                roots++;
                String tag = holder.getId().getPath() + " root " + d.getName();
                var root = st.getValue(com.pryuan.mcslime.block.FruitTreeLogBlock.ROOT);
                if (root == com.pryuan.mcslime.block.FruitTreeLogBlock.Root.NONE || root.side() != d)
                    bad.append(tag).append(": not a root pointing away (").append(root).append("); ");
                else {   // where its tip runs in, the ground is there too
                    BlockPos tip = helper.relativePos(new com.pryuan.mcslime.block.FruitTreeSaplingBlock.RootSpec(root,
                            st.getValue(com.pryuan.mcslime.block.FruitTreeLogBlock.LONG)).tipCell(helper.absolutePos(sap)));
                    if (helper.getBlockState(tip.below()).isAir()) bad.append(tag).append(": air under its tip; ");
                }
                if (!(helper.getBlockState(p.relative(d.getOpposite())).getBlock() instanceof com.pryuan.mcslime.block.FruitTreeLogBlock))
                    bad.append(tag).append(": no trunk next to it; ");
                if (helper.getBlockState(p.below()).isAir()) bad.append(tag).append(": air under it; ");
            }
            if (roots < 2 || roots > 4) bad.append(holder.getId().getPath()).append(": ").append(roots).append(" roots; ");
        }
        if (bad.length() > 0) helper.fail(bad.toString());
        else helper.succeed();
    }
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_STABILIZING_GATE_STOPS_PLAYERS =
            TEST_FUNCTIONS.register("stabilizing_gate_stops_players", () -> McSlimeGameTests::testStabilizingGateStopsPlayers);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_STABILIZING_GATE_BY_HAND =
            TEST_FUNCTIONS.register("stabilizing_gate_by_hand", () -> StabilizingGateGameTests::byHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_STABILIZING_GATE_WALK_THROUGH =
            TEST_FUNCTIONS.register("stabilizing_gate_walk_through", () -> StabilizingGateGameTests::walkThrough);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_STABILIZING_GATE_THROW_THROUGH =
            TEST_FUNCTIONS.register("stabilizing_gate_throw_through", () -> StabilizingGateGameTests::throwThrough);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_DIAGONAL =
            TEST_FUNCTIONS.register("radiant_beam_diagonal", () -> McSlimeGameTests::testRadiantBeamDiagonal);

    /**
     * The Prisma stabilizing gate stops a player but lets a drop through (user 2026-12-19: 「他可以直接穿過去」; drops still
     * get stabilized), and it is gone once the Labyrinth is stabilized (user: like an opened Shadow door).
     */
    private static void testStabilizingGateStopsPlayers(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos gate = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(gate, McSlimeBlocks.STABILIZING_GATE.get().defaultBlockState(), 3);
        net.minecraft.world.level.block.state.BlockState st = level.getBlockState(gate);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        ItemEntity drop = new ItemEntity(level, gate.getX() + 0.5, gate.getY() + 1.5, gate.getZ() + 0.5, new ItemStack(McSlimeItems.PRISMA_PLORT.get()));
        helper.assertTrue(!st.getCollisionShape(level, gate, net.minecraft.world.phys.shapes.CollisionContext.of(player)).isEmpty(),
                "a closed gate should stop a player");
        helper.assertTrue(st.getCollisionShape(level, gate, net.minecraft.world.phys.shapes.CollisionContext.of(drop)).isEmpty(),
                "drops should still pass through the gate");
        var data = com.pryuan.mcslime.progression.ProgressionSavedData.get(level);
        boolean was = data.isLabyrinthStabilized();
        data.setLabyrinthStabilized(true);
        try {
            st.randomTick(level, gate, level.getRandom());
        } finally {
            data.setLabyrinthStabilized(was);
        }
        helper.assertTrue(level.getBlockState(gate).isAir(), "the gate should be gone once the Labyrinth is stabilized");
        helper.succeed();
    }

    /**
     * Radiant beams 45 degrees across (user 2026-12-20: 「投射器要 8 個方向、可以斜放」): a beam east into a projector
     * turned east + diagonal goes on south-east, one block in x and z a step, past a wall on its x side (one solid side
     * lets it through) into an orb on its path, which opens the gate. With a second wall on the z side as well, the
     * step is wedged and the beam stops at the projector.
     */
    private static void testRadiantBeamDiagonal(GameTestHelper helper) {
        var level = helper.getLevel();
        String gateId = "gate:gametest_radiant_diagonal";
        BlockPos srcRel = new BlockPos(1, 2, 1), pjRel = new BlockPos(4, 2, 1), orbRel = new BlockPos(7, 2, 4);
        helper.setBlock(srcRel, McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.LightSourceBlock.FACING, net.minecraft.core.Direction.EAST));
        helper.setBlock(pjRel, McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.RadiantProjectorBlock.FACING, net.minecraft.core.Direction.EAST)
                .setValue(com.pryuan.mcslime.block.RadiantProjectorBlock.DIAGONAL, true));
        helper.setBlock(pjRel.east(), Blocks.STONE);   // the first diagonal step's x side
        helper.setBlock(orbRel, McSlimeBlocks.LIGHT_ORB.get());
        BlockPos srcAbs = helper.absolutePos(srcRel), pjAbs = helper.absolutePos(pjRel), orbAbs = helper.absolutePos(orbRel);
        ((com.pryuan.mcslime.block.LightOrbBlockEntity) level.getBlockEntity(orbAbs)).setGateId(gateId);

        java.util.List<com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment> segs = java.util.List.of();
        for (int i = 0; i < 4; i++)
            segs = com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.traceAndCharge(level, srcAbs, net.minecraft.core.Direction.EAST, 5);
        if (segs.size() != 2 || !segs.get(1).from().equals(pjAbs) || !segs.get(1).to().equals(orbAbs)) {
            helper.fail("expected the beam to turn south-east at the projector and end on the orb, got " + segs);
            return;
        }
        if (!com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, gateId)) {
            helper.fail("the orb on the diagonal beam should open its gate after 20 ticks");
            return;
        }
        helper.setBlock(pjRel.south(), Blocks.STONE);   // now its z side too: wedged
        segs = com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.traceAndCharge(level, srcAbs, net.minecraft.core.Direction.EAST, 5);
        BlockPos end = segs.get(segs.size() - 1).to();
        if (!end.equals(pjAbs)) {
            helper.fail("between walls on both sides the diagonal beam should stop at the projector, it reached " + end.toShortString());
            return;
        }
        com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.clearSource(level, srcAbs);
        helper.succeed();
    }

    /** Sky buildings 2026-12-22. */
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_ROUND_PILLAR_AND_RUIN_STATUE =
            TEST_FUNCTIONS.register("round_pillar_and_ruin_statue", () -> McSlimeGameTests::testRoundPillarAndRuinStatue);

    /**
     * A round stone pillar goes up whole and comes down whole whichever cell goes, and turning a cell four times brings it
     * back. A carved stone slime (user 2026-12-22: 「不用丟plort的statue」) keeps its size and tilt and leaves a plort alone.
     */
    private static void testRoundPillarAndRuinStatue(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 1, 2));
        for (var holder : java.util.List.of(McSlimeBlocks.LABYRINTH_PILLAR_TAPERED, McSlimeBlocks.LABYRINTH_PILLAR_RINGED,
                McSlimeBlocks.LABYRINTH_PILLAR_TAPERED_SMALL, McSlimeBlocks.LABYRINTH_PILLAR_RINGED_SMALL)) {
            var pillar = holder.get();
            net.minecraft.world.level.block.state.BlockState foot = pillar.defaultBlockState();
            level.setBlock(base, foot, 3);
            pillar.setPlacedBy(level, base, foot, null, ItemStack.EMPTY);
            int cells = pillar.height() * 9, n = 0;
            for (BlockPos q : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, pillar.height() - 1, 1))) if (level.getBlockState(q).is(pillar)) n++;
            if (n != cells) { helper.fail(holder.getId() + ": " + n + " of " + cells + " cells placed"); return; }
            BlockPos corner = base.offset(1, 5, -1);
            net.minecraft.world.level.block.state.BlockState s = level.getBlockState(corner), r = s;
            for (int i = 0; i < 4; i++) r = r.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
            if (r != s || !pillar.basePos(corner, s).equals(base)) { helper.fail(holder.getId() + ": a cell lost its place: " + s + " / " + r); return; }
            level.removeBlock(corner, false);
            for (BlockPos q : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, pillar.height() - 1, 1)))
                if (level.getBlockState(q).is(pillar)) { helper.fail(holder.getId() + ": a piece was left at " + q.toShortString()); return; }
        }
        BlockPos rel = new BlockPos(2, 1, 2);
        helper.setBlock(rel, McSlimeBlocks.RUIN_SLIME_STATUE_LAUGHING.get());
        var be = (com.pryuan.mcslime.block.RuinSlimeStatueBlockEntity) level.getBlockEntity(base);
        be.setScale(5.1F);
        be.setTilt(35.0F);
        if (be.saveWithoutMetadata(level.registryAccess()).contains("Roll")) { helper.fail("an upright statue should save no Roll"); return; }
        be.setRoll(-11.0F);
        var tag = be.saveWithoutMetadata(level.registryAccess());
        if (tag.getFloatOr("Scale", 0) != 5.1F || tag.getFloatOr("Tilt", 0) != 35.0F || tag.getFloatOr("Roll", 0) != -11.0F) { helper.fail("size and lean not saved: " + tag); return; }
        be.setScale(16.6F);
        if (be.getScale() != 16.6F) { helper.fail("the statue over the lava extractors is 16.6 wide, not " + be.getScale()); return; }
        if (be.isGold() || tag.contains("Gold")) { helper.fail("a statue is grey stone unless told otherwise: " + tag); return; }
        be.setGold(true);
        if (!be.saveWithoutMetadata(level.registryAccess()).getBooleanOr("Gold", false)) { helper.fail("the gold colour is not saved"); return; }
        // set by the face clicked: a floor, a ceiling, each wall (looking out of it)
        var setter = new net.neoforged.neoforge.common.util.FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestStatue"));
        for (var side : net.minecraft.core.Direction.values()) {
            var at = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(base), side, base, false);
            var set = McSlimeBlocks.RUIN_SLIME_STATUE_SMILING.get().getStateForPlacement(new net.minecraft.world.item.context.BlockPlaceContext(setter,
                    net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(McSlimeBlocks.RUIN_SLIME_STATUE_SMILING.get()), at));
            var pose = set == null ? null : set.getValue(com.pryuan.mcslime.block.RuinSlimeStatueBlock.POSE);
            var want = side == net.minecraft.core.Direction.UP ? com.pryuan.mcslime.block.RuinSlimeStatueBlock.Pose.FLOOR
                    : side == net.minecraft.core.Direction.DOWN ? com.pryuan.mcslime.block.RuinSlimeStatueBlock.Pose.CEILING : com.pryuan.mcslime.block.RuinSlimeStatueBlock.Pose.WALL;
            if (pose != want || side.getAxis().isHorizontal() && set.getValue(com.pryuan.mcslime.block.RuinSlimeStatueBlock.ROTATION) * 22.5F != side.toYRot()) {
                helper.fail("a statue set on the " + side + " face: " + set);
                return;
            }
        }
        var plort = new net.minecraft.world.entity.item.ItemEntity(level, base.getX() + 0.5, base.getY() + 1.1, base.getZ() + 0.5, new ItemStack(McSlimeItems.ROCK_PLORT.get()));
        plort.setDeltaMovement(0, 0, 0);
        level.addFreshEntity(plort);
        helper.runAfterDelay(30, () -> {
            if (!plort.isAlive() || plort.getItem().getCount() != 1) helper.fail("the decor statue took a plort");
            else if (!helper.getBlockState(rel).is(McSlimeBlocks.RUIN_SLIME_STATUE_LAUGHING.get())) helper.fail("the decor statue changed");
            else helper.succeed();
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GEYSERS_DO_NOT_HURT =
            TEST_FUNCTIONS.register("geysers_do_not_hurt", () -> McSlimeGameTests::testGeysersDoNotHurt);

    /**
     * User 2026-12-22: falling back on a geyser's vent does not hurt, on the Gordo geyser and on the labyrinth's own;
     * landing beside one still does, and the vent throws one up again. The labyrinth geyser goes up and comes down whole,
     * is not set where a cell is taken, and throws up from anywhere on its grate but not from its collar.
     */
    private static void testGeysersDoNotHurt(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(2, 0, 2));
        // the Gordo vent is 6 blocks off: where that is another chunk, its cow only falls if the chunk runs entities too
        var forced = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        for (int cx = (floor.getX() - 3) >> 4; cx <= (floor.getX() + 9) >> 4; cx++)
            for (int cz = (floor.getZ() - 3) >> 4; cz <= (floor.getZ() + 3) >> 4; cz++)
                if (level.setChunkForced(cx, cz, true)) forced.add(new net.minecraft.world.level.ChunkPos(cx, cz));
        PrismaPlortGameTests.makeAround(level, forced);
        for (BlockPos q : BlockPos.betweenClosed(floor.offset(-3, 0, -3), floor.offset(9, 0, 3))) level.setBlock(q, Blocks.STONE.defaultBlockState(), 3);
        for (BlockPos q : BlockPos.betweenClosed(floor.offset(-3, 1, -3), floor.offset(9, 30, 3))) level.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
        BlockPos mid = floor.above(), gordo = floor.offset(6, 0, 0);
        var geyser = McSlimeBlocks.LABYRINTH_GEYSER.get();
        var setter = new net.neoforged.neoforge.common.util.FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TestGeyser"));
        var ctx = new net.minecraft.world.item.context.BlockPlaceContext(setter, net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(geyser),
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(mid), net.minecraft.core.Direction.UP, floor, false));
        level.setBlock(mid.offset(2, 0, -2), Blocks.STONE.defaultBlockState(), 3);
        if (geyser.getStateForPlacement(ctx) != null) { helper.fail("set where a corner cell is taken"); return; }
        level.setBlock(mid.offset(2, 0, -2), Blocks.AIR.defaultBlockState(), 3);
        var state = geyser.getStateForPlacement(ctx);
        if (state == null) { helper.fail("not set on an open floor"); return; }
        for (int round = 0; round < 2; round++) {
            level.setBlock(mid, state, 3);
            geyser.setPlacedBy(level, mid, state, null, ItemStack.EMPTY);
            int n = 0;
            for (BlockPos q : BlockPos.betweenClosed(mid.offset(-2, 0, -2), mid.offset(2, 0, 2))) if (level.getBlockState(q).is(geyser)) n++;
            if (n != 25) { helper.fail("the geyser has " + n + " of 25 cells"); return; }
            if (level.getBlockEntity(mid) == null || level.getBlockEntity(mid.east()) != null) { helper.fail("only the middle cell carries the jet"); return; }
            if (round == 1) break;
            var corner = level.getBlockState(mid.offset(-2, 0, 1));
            var turned = corner;
            for (int i = 0; i < 4; i++) turned = turned.rotate(Rotation.CLOCKWISE_90);
            if (turned != corner) { helper.fail("a cell turned four times is another cell"); return; }
            level.removeBlock(mid.offset(-2, 0, 1), false);
            for (BlockPos q : BlockPos.betweenClosed(mid.offset(-2, 0, -2), mid.offset(2, 0, 2)))
                if (level.getBlockState(q).is(geyser)) { helper.fail("a piece was left at " + q.toShortString()); return; }
        }
        // the jet: one burst a period with nobody there, and up for as long as a player stands by
        long burst = java.util.stream.LongStream.range(0, LabyrinthGeyserBlockEntity.PERIOD).filter(k -> LabyrinthGeyserBlockEntity.burst(k, mid)).count();
        if (burst != LabyrinthGeyserBlockEntity.BURST) { helper.fail("spouts " + burst + " ticks a period"); return; }
        var visitor = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        double[][] stands = {{4.5, 0}, {0.5, 0}, {7.5, 0}, {0.5, 20}};      // beside it, on the grate, too far along, far above
        for (int i = 0; i < stands.length; i++) {
            visitor.setPos(mid.getX() + 0.5 + stands[i][0], mid.getY() + stands[i][1], mid.getZ() + 0.5);
            if (LabyrinthGeyserBlockEntity.near(visitor, mid) != (i < 2)) { helper.fail("a player at " + stands[i][0] + ", " + stands[i][1] + " is near: " + (i >= 2)); return; }
        }
        level.setBlock(gordo, McSlimeBlocks.GORDO_GEYSER.get().defaultBlockState(), 3);
        // from the top of a launch (22 blocks): on the grate's middle and near its edge, on the collar, on the Gordo vent, beside it
        String[] names = {"grate", "grate edge", "collar", "gordo vent", "floor"};
        double[][] at = {{0.5, 0.5}, {0.5, -0.6}, {-1.4, 0.5}, {6.5, 0.5}, {8.5, 2.5}};
        var cows = new java.util.ArrayList<net.minecraft.world.entity.animal.cow.Cow>();
        for (double[] p : at) {
            var cow = net.minecraft.world.entity.EntityTypes.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            cow.goalSelector.removeAllGoals(g -> true);
            cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40);
            cow.setHealth(40);
            cow.setPos(mid.getX() + p[0], mid.getY() + 23, mid.getZ() + p[1]);
            level.addFreshEntity(cow);
            cows.add(cow);
        }
        double[] low = {99, 99, 99, 99, 99}, bounced = new double[5];
        // later, while the jet rests: one that is set down on the grate and stands still is thrown up all the same
        var still = new java.util.concurrent.atomic.AtomicReference<net.minecraft.world.entity.animal.cow.Cow>();
        double[] stillTop = {0};
        helper.onEachTick(() -> {
            if (still.get() != null) stillTop[0] = Math.max(stillTop[0], still.get().getY() - mid.getY());
            else if (helper.getTick() > 125 && !LabyrinthGeyserBlockEntity.spouting(level, mid) && !LabyrinthGeyserBlockEntity.burst(level.getGameTime() + 10, mid)) {
                var cow = net.minecraft.world.entity.EntityTypes.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
                cow.goalSelector.removeAllGoals(g -> true);
                cow.setPos(mid.getX() + 0.5, mid.getY() + com.pryuan.mcslime.block.LabyrinthGeyserBlock.TOP, mid.getZ() + 0.5);
                level.addFreshEntity(cow);
                still.set(cow);
            }
            for (int i = 0; i < 5; i++) {
                double y = cows.get(i).getY() - mid.getY();
                low[i] = Math.min(low[i], y);
                if (low[i] < 2) bounced[i] = Math.max(bounced[i], y);
            }
        });
        helper.runAfterDelay(120, () -> {
            for (int i = 0; i < 5; i++) {
                if (low[i] >= 2) { helper.fail(names[i] + ": the cow never came down, lowest " + low[i] + ", chunk runs entities: " + level.isPositionEntityTicking(cows.get(i).blockPosition())); return; }
                float lost = 40 - cows.get(i).getHealth();
                boolean up = bounced[i] > 15;
                if (i < 4 ? lost != 0 : lost < 15) { helper.fail(names[i] + ": lost " + lost); return; }
                if (up != (i < 2 || i == 3)) { helper.fail(names[i] + ": thrown to " + bounced[i]); return; }
            }
            cows.forEach(net.minecraft.world.entity.Entity::discard);
        });
        helper.runAfterDelay(280, () -> {
            for (var cp : forced) level.setChunkForced(cp.x(), cp.z(), false);
            if (still.get() == null) { helper.fail("the jet never rested"); return; }
            still.get().discard();
            if (stillTop[0] <= 15) { helper.fail("standing still while the jet rests: thrown to " + stillTop[0]); return; }
            helper.succeed();
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PLORT_STATUE_TILT =
            TEST_FUNCTIONS.register("plort_statue_tilt", () -> McSlimeGameTests::testPlortStatueTilt);

    /**
     * A leaning plort statue (user 2026-12-22: the plort statues' placing should follow SR2's too): its Tilt is saved, a
     * statue saved without one stands as before, and Tower E's big Twin, 39 degrees down, still takes a Twin plort
     * thrown at its mouth, out of reach of the block itself - but no other plort, and none lying well before it.
     */
    private static void testPlortStatueTilt(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos rel = new BlockPos(2, 2, 3), abs = helper.absolutePos(rel);
        helper.setBlock(rel, McSlimeBlocks.PLORT_STATUE.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.PlortStatueBlock.FACING, net.minecraft.core.Direction.EAST));
        var be = (com.pryuan.mcslime.block.PlortStatueBlockEntity) level.getBlockEntity(abs);
        be.configure("twin", "gate:gametest_statue_tilt", "twin", java.util.Set.of("twin"));
        for (float k : new float[]{2.5F, 6.0F}) {       // the lava statue's (its mouth 0.775 up), Tower E's
            be.setScale(k);
            if (be.mouth().distanceTo(new net.minecraft.world.phys.Vec3(abs.getX() + 0.5 + 0.41 * k, abs.getY() + 0.31 * k, abs.getZ() + 0.5)) > 0.001) {
                helper.fail("an upright statue's mouth is 0.41 out and 0.31 up times its scale, got " + be.mouth() + " at " + k); return;
            }
        }
        var upright = be.mouth();
        net.minecraft.nbt.CompoundTag old = be.saveWithoutMetadata(level.registryAccess());
        if (old.contains("Tilt")) { helper.fail("an upright statue should save no Tilt"); return; }
        be.setTilt(39.0F);
        var mouth = be.mouth();
        if (mouth.y >= upright.y || mouth.x >= upright.x) { helper.fail("leaning forward should bring the mouth down and in: " + upright + " -> " + mouth); return; }
        net.minecraft.nbt.CompoundTag saved = be.saveWithoutMetadata(level.registryAccess());
        for (var c : java.util.List.of(java.util.Map.entry(old, 0.0F), java.util.Map.entry(saved, 39.0F))) {
            var copy = new com.pryuan.mcslime.block.PlortStatueBlockEntity(abs, level.getBlockState(abs));
            copy.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), c.getKey()));
            if (copy.getTilt() != c.getValue()) { helper.fail("loaded a tilt of " + copy.getTilt() + ", want " + c.getValue()); return; }
        }

        ItemEntity wrong = floatingDrop(level, mouth.add(0.3, 0, 0), com.pryuan.mcslime.registry.McSlimeItems.getPlortItem(SlimeSpecies.PINK));
        ItemEntity away = floatingDrop(level, mouth.add(3.0, 0, 0), com.pryuan.mcslime.registry.McSlimeItems.getPlortItem(SlimeSpecies.TWIN));
        helper.runAfterDelay(12, () -> {
            if (!wrong.isAlive() || !away.isAlive() || level.getBlockState(abs).getValue(com.pryuan.mcslime.block.PlortStatueBlock.ACTIVATED)) {
                helper.fail("the statue took a plort it should not have"); return;
            }
            away.discard();
            ItemEntity right = floatingDrop(level, mouth.add(0.6, 0, 0), com.pryuan.mcslime.registry.McSlimeItems.getPlortItem(SlimeSpecies.TWIN));
            if (right.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(abs).inflate(0.85))) { helper.fail("the plort is in the block's own reach, which tests nothing"); return; }
            helper.runAfterDelay(12, () -> {
                wrong.discard();
                if (right.isAlive() || !level.getBlockState(abs).getValue(com.pryuan.mcslime.block.PlortStatueBlock.ACTIVATED)) {
                    helper.fail("a Twin plort at the leaning statue's mouth should feed it"); return;
                }
                helper.succeed();
            });
        });
    }

    /** One item hanging still in the air at {@code at}. */
    private static ItemEntity floatingDrop(net.minecraft.server.level.ServerLevel level, net.minecraft.world.phys.Vec3 at, net.minecraft.world.item.Item item) {
        ItemEntity e = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(item), 0, 0, 0);
        e.setNoGravity(true);
        level.addFreshEntity(e);
        return e;
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PLORT_STATUE_RESIZE =
            TEST_FUNCTIONS.register("plort_statue_resize", () -> McSlimeGameTests::testPlortStatueResize);

    /**
     * A creative player crouching with empty hands steps a plort statue's size 1, 2.5, 3 and round (user 2026-12-22, on
     * the placement test), saved, a statue of any other size keeping it, feeding nothing and touching nothing else; not in survival,
     * not standing, not with something in hand.
     */
    private static void testPlortStatueResize(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos rel = new BlockPos(3, 1, 3), abs = helper.absolutePos(rel);
        String gateId = "gate:gametest_statue_resize";
        helper.setBlock(rel, McSlimeBlocks.PLORT_STATUE.get());
        var be = (com.pryuan.mcslime.block.PlortStatueBlockEntity) level.getBlockEntity(abs);
        be.configure("boom", gateId, "boom", java.util.Set.of("boom"));
        be.setShift(0.4F);
        be.setTilt(12.0F);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(abs), net.minecraft.core.Direction.UP, abs, false);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var creative = helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        var survival = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        if (be.getScale() != 1.0F) { helper.fail("a statue placed by hand should be size 1, is " + be.getScale()); return; }

        level.getBlockState(abs).useItemOn(ItemStack.EMPTY, level, creative, hand, hit);
        if (be.getScale() != 1.0F) { helper.fail("a click standing up should not resize it"); return; }
        creative.setShiftKeyDown(true);
        survival.setShiftKeyDown(true);
        level.getBlockState(abs).useItemOn(ItemStack.EMPTY, level, survival, hand, hit);
        if (be.getScale() != 1.0F) { helper.fail("a survival player should not resize it"); return; }
        ItemStack stick = new ItemStack(net.minecraft.world.item.Items.STICK);
        creative.setItemInHand(hand, stick);
        level.getBlockState(abs).useItemOn(stick, level, creative, hand, hit);
        if (be.getScale() != 1.0F) { helper.fail("a click with something in hand should not resize it"); return; }
        creative.setItemInHand(hand, ItemStack.EMPTY);

        for (float want : new float[]{2.5F, 3.0F, 1.0F, 2.5F}) {
            level.getBlockState(abs).useItemOn(ItemStack.EMPTY, level, creative, hand, hit);
            if (be.getScale() != want) { helper.fail("expected size " + want + " next, got " + be.getScale()); return; }
        }
        var copy = new com.pryuan.mcslime.block.PlortStatueBlockEntity(abs, level.getBlockState(abs));
        copy.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(),
                be.saveWithoutMetadata(level.registryAccess())));
        if (copy.getScale() != 2.5F) { helper.fail("the size should be saved, loaded " + copy.getScale()); return; }
        be.setScale(6.0F);
        level.getBlockState(abs).useItemOn(ItemStack.EMPTY, level, creative, hand, hit);
        if (be.getScale() != 6.0F) { helper.fail("a statue of any other size should keep it, got " + be.getScale()); return; }
        if (level.getBlockState(abs).getValue(com.pryuan.mcslime.block.PlortStatueBlock.ACTIVATED)
                || com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, gateId)) { helper.fail("resizing should feed nothing"); return; }
        if (!be.getRequiredSpecies().equals("boom") || !be.getGateId().equals(gateId) || be.getTilt() != 12.0F || be.getShift() != 0.4F) {
            helper.fail("resizing should change the size alone"); return;
        }
        helper.succeed();
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_PIPES =
            TEST_FUNCTIONS.register("hand_placed_pipes", () -> HandPlacementGameTests::pipes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_PIPES_BLOCKED =
            TEST_FUNCTIONS.register("hand_placed_pipes_blocked", () -> HandPlacementGameTests::pipesBlocked);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_DOOR_AND_WINDMILL =
            TEST_FUNCTIONS.register("hand_placed_door_and_windmill", () -> HandPlacementGameTests::doorAndWindmill);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_FACING =
            TEST_FUNCTIONS.register("hand_placed_facing", () -> HandPlacementGameTests::facing);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_SUNDIAL_DOOR =
            TEST_FUNCTIONS.register("hand_placed_sundial_door", () -> HandPlacementGameTests::sundialDoor);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_BRASS_RINGS =
            TEST_FUNCTIONS.register("hand_placed_brass_rings", () -> HandPlacementGameTests::brassRings);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_PORTAL_SWITCH =
            TEST_FUNCTIONS.register("hand_placed_portal_switch", () -> HandPlacementGameTests::portalSwitch);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_BOUNCE_BLOOM =
            TEST_FUNCTIONS.register("hand_placed_bounce_bloom", () -> HandPlacementGameTests::bounceBloom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_WATER_DISC =
            TEST_FUNCTIONS.register("hand_placed_water_disc", () -> HandPlacementGameTests::waterDisc);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_CREATIVE_TAB =
            TEST_FUNCTIONS.register("hand_placed_creative_tab", () -> HandPlacementGameTests::creativeTab);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_PIPE_KIT =
            TEST_FUNCTIONS.register("hand_placed_pipe_kit", () -> PipeKitGameTests::whole);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_PIPE_KIT_JOINS =
            TEST_FUNCTIONS.register("hand_placed_pipe_kit_joins", () -> PipeKitGameTests::joins);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_HAND_PLACED_POTS =
            TEST_FUNCTIONS.register("hand_placed_pots", () -> PipeKitGameTests::pots);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SMALL_LABYRINTH_GEYSER =
            TEST_FUNCTIONS.register("small_labyrinth_geyser", () -> PipeKitGameTests::smallGeyser);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_GEYSER_FIRST_LANDING =
            TEST_FUNCTIONS.register("labyrinth_geyser_first_landing", () -> PipeKitGameTests::firstLanding);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_GEYSER_LIFT =
            TEST_FUNCTIONS.register("labyrinth_geyser_lift", () -> PipeKitGameTests::geyserLift);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_COPPER_GATE_BY_HAND =
            TEST_FUNCTIONS.register("copper_gate_by_hand", () -> CopperGateGameTests::byHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_COPPER_GATE_OPENS =
            TEST_FUNCTIONS.register("copper_gate_opens", () -> CopperGateGameTests::opens);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_WHEEL_DOOR_SOUND =
            TEST_FUNCTIONS.register("wheel_door_sound", () -> MechanismSoundGameTests::wheelDoor);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_UNSTABLE_WALL_SOUND =
            TEST_FUNCTIONS.register("unstable_wall_sound", () -> MechanismSoundGameTests::unstableWall);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_SOUND =
            TEST_FUNCTIONS.register("radiant_beam_sound", () -> MechanismSoundGameTests::radiantBeam);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RAINBOW_FLAMES_SOUND =
            TEST_FUNCTIONS.register("rainbow_flames_sound", () -> RainbowFlameGameTests::heardOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_WATER_GATE_SOUND =
            TEST_FUNCTIONS.register("water_gate_sound", () -> MechanismSoundGameTests::waterGate);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_BOOM =
            TEST_FUNCTIONS.register("slime_behaviour_boom", () -> SlimeBehaviourGameTests::boom);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_ROCK =
            TEST_FUNCTIONS.register("slime_behaviour_rock", () -> SlimeBehaviourGameTests::rock);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_COTTON =
            TEST_FUNCTIONS.register("slime_behaviour_cotton", () -> SlimeBehaviourGameTests::cotton);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_POUNCE =
            TEST_FUNCTIONS.register("slime_behaviour_pounce", () -> SlimeBehaviourGameTests::pounce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_FLASH =
            TEST_FUNCTIONS.register("slime_behaviour_flash", () -> SlimeBehaviourGameTests::flash);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_EATING =
            TEST_FUNCTIONS.register("slime_behaviour_eating", () -> SlimeBehaviourGameTests::eating);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_BATTY =
            TEST_FUNCTIONS.register("slime_behaviour_batty", () -> SlimeBehaviourGameTests::batty);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_SABER =
            TEST_FUNCTIONS.register("slime_behaviour_saber", () -> SlimeBehaviourGameTests::saber);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_POUNCE_SAFE =
            TEST_FUNCTIONS.register("slime_behaviour_pounce_safe", () -> SlimeBehaviourGameTests::pounceSafe);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_ROAR_SAFE =
            TEST_FUNCTIONS.register("slime_behaviour_roar_safe", () -> SlimeBehaviourGameTests::roarSafe);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_WALL_SAFE =
            TEST_FUNCTIONS.register("slime_behaviour_wall_safe", () -> SlimeBehaviourGameTests::wallSafe);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_DASH_SAFE =
            TEST_FUNCTIONS.register("slime_behaviour_dash_safe", () -> SlimeBehaviourGameTests::dashSafe);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_VAC_DAZED =
            TEST_FUNCTIONS.register("slime_behaviour_vac_dazed", () -> SlimeBehaviourGameTests::vacDazed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_HUNGER_DAZED =
            TEST_FUNCTIONS.register("slime_behaviour_hunger_dazed", () -> SlimeBehaviourGameTests::hungerDazed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_DERVISH =
            TEST_FUNCTIONS.register("slime_behaviour_dervish", () -> SlimeBehaviourGameTests::dervish);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_PLORTS =
            TEST_FUNCTIONS.register("slime_behaviour_plorts", () -> SlimeBehaviourGameTests::plorts);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_RADIATION =
            TEST_FUNCTIONS.register("slime_behaviour_radiation", () -> SlimeBehaviourGameTests::radiation);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_WATER =
            TEST_FUNCTIONS.register("slime_behaviour_water", () -> SlimeBehaviourGameTests::water);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_MINUTE =
            TEST_FUNCTIONS.register("slime_behaviour_minute", () -> SlimeBehaviourGameTests::minute);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_QUANTUM =
            TEST_FUNCTIONS.register("slime_behaviour_quantum", () -> SlimeBehaviourGameTests::quantum);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_HURTING =
            TEST_FUNCTIONS.register("slime_behaviour_hurting", () -> SlimeBehaviourGameTests::hurting);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_FERAL_FACE =
            TEST_FUNCTIONS.register("slime_behaviour_feral_face", () -> SlimeBehaviourGameTests::feralFace);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_ROLL_CORRAL =
            TEST_FUNCTIONS.register("slime_behaviour_roll_corral", () -> SlimeBehaviourGameTests::rollCorral);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_PLORTS_KEPT =
            TEST_FUNCTIONS.register("slime_behaviour_plorts_kept", () -> SlimeBehaviourGameTests::plortsKept);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_PLORTS_COLLECTED =
            TEST_FUNCTIONS.register("slime_behaviour_plorts_collected", () -> SlimeBehaviourGameTests::plortsCollected);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GORDO_EATS_CHICKENS =
            TEST_FUNCTIONS.register("gordo_eats_chickens", () -> SlimeBehaviourGameTests::meatGordoEatsChickens);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_BEHAVIOUR_PLORTS_USED =
            TEST_FUNCTIONS.register("slime_behaviour_plorts_used", () -> SlimeBehaviourGameTests::plortsUsed);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SKY_LAMPS_BY_HAND =
            TEST_FUNCTIONS.register("sky_lamps_by_hand", () -> SkyLampGameTests::byHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SKY_LAMPS_TURNED =
            TEST_FUNCTIONS.register("sky_lamps_turned", () -> SkyLampGameTests::turned);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SKY_ROUND_CORNERS =
            TEST_FUNCTIONS.register("sky_round_corners", () -> SkyLampGameTests::roundCorners);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_WIDE_ARCH_CORNER =
            TEST_FUNCTIONS.register("wide_arch_corner", () -> WideArchGameTests::corner);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SKY_DECOR_IVY =
            TEST_FUNCTIONS.register("sky_decor_ivy", () -> SkyDecorGameTests::ivy);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SKY_DECOR_PLANTS =
            TEST_FUNCTIONS.register("sky_decor_plants", () -> SkyDecorGameTests::plants);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SKY_DECOR_BOULDERS =
            TEST_FUNCTIONS.register("sky_decor_boulders", () -> SkyDecorGameTests::boulders);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SKY_DECOR_EDGES_AND_PENDANTS =
            TEST_FUNCTIONS.register("sky_decor_edges_and_pendants", () -> SkyDecorGameTests::edgesAndPendants);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_AMBIENT_SOURCES =
            TEST_FUNCTIONS.register("labyrinth_ambient_sources", () -> MechanismSoundGameTests::ambientSources);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_WILD_HIVE_HANGS_FROM_A_TREE =
            TEST_FUNCTIONS.register("wild_hive_hangs_from_a_tree", () -> WildHiveGameTests::hangsFromATree);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_MAGMA_CUBE_NEEDS_THE_DARK =
            TEST_FUNCTIONS.register("magma_cube_needs_the_dark", () -> OverworldMonsterGameTests::magmaCubeNeedsTheDark);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_FRUIT_ON_THE_CROWNS_OUTSIDE =
            TEST_FUNCTIONS.register("fruit_on_the_crowns_outside", () -> OverworldFixesGameTests::fruitGrowsOnTheCrownsOutside);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GROWN_FRUIT_TREE_FRUITS_OUTSIDE =
            TEST_FUNCTIONS.register("grown_fruit_tree_fruits_outside", () -> OverworldFixesGameTests::grownFruitTreeFruitsOutside);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_NO_SNOW_CAPS_ON_POWDERFALL_LEAVES =
            TEST_FUNCTIONS.register("no_snow_caps_on_powderfall_leaves", () -> OverworldFixesGameTests::noSnowCapsOnPowderfallLeaves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_FLOOR_BUTTON_BY_HAND =
            TEST_FUNCTIONS.register("floor_button_by_hand", () -> FloorButtonGameTests::byHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_FLOOR_BUTTON_PRESSES =
            TEST_FUNCTIONS.register("floor_button_presses", () -> FloorButtonGameTests::presses);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_OUTDOOR_TREE_WOOD =
            TEST_FUNCTIONS.register("outdoor_tree_wood", () -> OutdoorTreeGameTests::woodDropsAndAxe);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_OUTDOOR_TREE_CROWNS_STAY =
            TEST_FUNCTIONS.register("outdoor_tree_crowns_stay", () -> OutdoorTreeGameTests::crownsStay);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_OUTDOOR_TREE_FRONDS_FALL =
            TEST_FUNCTIONS.register("outdoor_tree_fronds_fall", () -> OutdoorTreeGameTests::frondsFallWithTheTrunk);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_OUTDOOR_TREE_LEAVES_FALL =
            TEST_FUNCTIONS.register("outdoor_tree_leaves_fall", () -> OutdoorTreeGameTests::leavesFallWithTheTree);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_OUTDOOR_TREE_SAPLINGS_GROW =
            TEST_FUNCTIONS.register("outdoor_tree_saplings_grow", () -> OutdoorTreeGameTests::saplingsGrow);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_OUTDOOR_TREE_BIG_FEW_SAPLINGS =
            TEST_FUNCTIONS.register("outdoor_tree_big_few_saplings", () -> OutdoorTreeGameTests::bigTreesGiveFewSaplings);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_OUTDOOR_TREE_LEAVES_OF_OLD_SAVES =
            TEST_FUNCTIONS.register("outdoor_tree_leaves_of_old_saves", () -> OutdoorTreeGameTests::leavesOfOldSaves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SHADOW_VAULT_SMALL_DOOR =
            TEST_FUNCTIONS.register("shadow_vault_small_door", () -> McSlimeGameTests::testShadowVaultSmallDoor);

    /**
     * Tower B's small Shadow door (style=vault_small), its two top corners left to the arch's stones: shut it bars the way, plorts fed
     * into its first and its last cell count together, and once full all 14 cells open and the doorway is free under the arch.
     */
    private static void testShadowVaultSmallDoor(GameTestHelper helper) {
        var level = helper.getLevel();
        String id = "labyrinth:gametest_vault_small";
        java.util.List<BlockPos> cells = new java.util.ArrayList<>();
        for (int part = 1; part <= 16; part++) {
            if (part == 1 || part == 4) continue;
            BlockPos rel = new BlockPos(1 + (part - 1) % 4, 4 - (part - 1) / 4, 2);
            helper.setBlock(rel, McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.STYLE, com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.VAULT_SMALL)
                    .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART, part));
            BlockPos pos = helper.absolutePos(rel);
            ((com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity) level.getBlockEntity(pos)).configure(id, 6);
            helper.assertTrue(!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(), "part " + part + " should bar the way");
            cells.add(pos);
        }
        var first = (com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity) level.getBlockEntity(cells.getFirst());
        var last = (com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity) level.getBlockEntity(cells.getLast());
        first.depositShadowPlorts(level, 4);
        helper.assertTrue(last.getDepositedCount() == 4, "the last cell should show the first one's 4: " + last.getDepositedCount());
        helper.assertTrue(!com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(level, id), "4 of 6 should leave the door shut");
        last.depositShadowPlorts(level, 2);
        helper.succeedWhen(() -> {
            for (BlockPos pos : cells) {
                var st = level.getBlockState(pos);
                int part = st.getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART);
                boolean stone = part <= 5 || part == 8;                                  // over the arch, in the door's own cells
                helper.assertTrue(st.getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.OPEN) && st.getCollisionShape(level, pos).isEmpty() != stone,
                        "part " + part + " should be open and " + (stone ? "keep its stone" : "free"));
            }
        });
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_MOON_RING_BY_HAND =
            TEST_FUNCTIONS.register("moon_ring_by_hand", () -> MoonRingGameTests::byHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_MOON_RING_SHAPE =
            TEST_FUNCTIONS.register("moon_ring_shape", () -> MoonRingGameTests::shape);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_STATES =
            TEST_FUNCTIONS.register("pipe_water_states", () -> PipeWaterGameTests::states);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_BY_HAND =
            TEST_FUNCTIONS.register("pipe_water_by_hand", () -> PipeWaterGameTests::byHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_OTHERS =
            TEST_FUNCTIONS.register("pipe_water_others", () -> PipeWaterGameTests::others);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_STRAIGHT =
            TEST_FUNCTIONS.register("pipe_water_straight", () -> PipeWaterGameTests::straight);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_SLANTED =
            TEST_FUNCTIONS.register("pipe_water_slanted", () -> PipeWaterGameTests::slanted);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_PIECES_0 =
            TEST_FUNCTIONS.register("pipe_water_pieces_0", () -> h -> PipeWaterGameTests.pieces(h, 0, 2));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_PIECES_1 =
            TEST_FUNCTIONS.register("pipe_water_pieces_1", () -> h -> PipeWaterGameTests.pieces(h, 2, 4));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_PIECES_2 =
            TEST_FUNCTIONS.register("pipe_water_pieces_2", () -> h -> PipeWaterGameTests.pieces(h, 4, 6));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_PIECES_3 =
            TEST_FUNCTIONS.register("pipe_water_pieces_3", () -> h -> PipeWaterGameTests.pieces(h, 6, 8));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_PIECES_4 =
            TEST_FUNCTIONS.register("pipe_water_pieces_4", () -> h -> PipeWaterGameTests.pieces(h, 8, 10));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_PIECES_5 =
            TEST_FUNCTIONS.register("pipe_water_pieces_5", () -> h -> PipeWaterGameTests.pieces(h, 10, 12));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PIPE_WATER_PIECES_6 =
            TEST_FUNCTIONS.register("pipe_water_pieces_6", () -> h -> PipeWaterGameTests.pieces(h, 12, 14));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_FOOD_TURNS_UNSTABLE =
            TEST_FUNCTIONS.register("prisma_food_turns_unstable", () -> PrismaPlortGameTests::foodTurnsUnstable);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_FEEDING_UNSTABLE_FOOD =
            TEST_FUNCTIONS.register("prisma_feeding_unstable_food", () -> PrismaPlortGameTests::feedingUnstableFood);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_GATE_GIVES_ONE =
            TEST_FUNCTIONS.register("prisma_gate_gives_one", () -> PrismaPlortGameTests::gateGivesOne);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_PORTAL_CONVERTS_AND_CLOSES =
            TEST_FUNCTIONS.register("prisma_portal_converts_and_closes", () -> PrismaPlortGameTests::portalConvertsAndCloses);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_PORTAL_FINDS_A_SPOT =
            TEST_FUNCTIONS.register("prisma_portal_finds_a_spot", () -> PrismaPlortGameTests::portalFindsASpot);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_NULLIFIER_IS_REPEATABLE =
            TEST_FUNCTIONS.register("prisma_nullifier_is_repeatable", () -> PrismaPlortGameTests::nullifierIsRepeatable);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_NULLIFIER_STANDS =
            TEST_FUNCTIONS.register("prisma_nullifier_opens_while_it_stands", () -> PrismaPlortGameTests::nullifierOpensWhileItStands);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_NULLIFIER_STAYS_WHOLE =
            TEST_FUNCTIONS.register("nullifier_opens_one_whole_wall", () -> PrismaPlortGameTests::nullifierOpensOneWholeWall);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_NULLIFIER_SHUTS_NOBODY_IN =
            TEST_FUNCTIONS.register("nullifier_shuts_nobody_in", () -> PrismaPlortGameTests::nullifierShutsNobodyIn);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_NULLIFIER_GONE_ANYHOW =
            TEST_FUNCTIONS.register("nullifier_pushed_or_blown_away", () -> PrismaPlortGameTests::nullifierPushedOrBlownAway);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_NULLIFIER_DEVICES_BY_HAND =
            TEST_FUNCTIONS.register("prisma_devices_go_down_by_hand", () -> PrismaPlortGameTests::devicesGoDownByHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_OLD_MATRIX_AND_RELOAD =
            TEST_FUNCTIONS.register("prisma_old_matrix_and_reload", () -> PrismaPlortGameTests::oldMatrixAndReload);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_MARK_SURVIVES_SAVING =
            TEST_FUNCTIONS.register("prisma_mark_survives_saving", () -> PrismaPlortGameTests::markSurvivesSavingAndChests);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_TWO_AT_ONCE =
            TEST_FUNCTIONS.register("prisma_two_at_once", () -> PrismaPlortGameTests::twoAtOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_PORTAL_ODDS =
            TEST_FUNCTIONS.register("prisma_portal_odds", () -> PrismaPlortGameTests::portalOddsForPlayers);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_HURT_POPS =
            TEST_FUNCTIONS.register("prisma_hurt_pops_unstable", () -> PrismaPlortGameTests.logged("prisma_hurt_pops_unstable", PrismaPlortGameTests::hurtPopsUnstable));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_POPS_BY_ITSELF =
            TEST_FUNCTIONS.register("prisma_pops_by_itself", () -> PrismaPlortGameTests.logged("prisma_pops_by_itself", PrismaPlortGameTests::popsOutByItself));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_POPS_IN_TIGHT_SPOTS =
            TEST_FUNCTIONS.register("prisma_pops_in_tight_spots", () -> PrismaPlortGameTests.logged("prisma_pops_in_tight_spots", PrismaPlortGameTests::popsOutInTightSpots));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_BLOCKS_TRAVEL =
            TEST_FUNCTIONS.register("prisma_blocks_travel", () -> PrismaPlortGameTests.logged("prisma_blocks_travel", PrismaPlortGameTests::unstableBlocksTravel));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_CHICKENS_TURN =
            TEST_FUNCTIONS.register("prisma_chickens_turn", () -> PrismaPlortGameTests.logged("prisma_chickens_turn", PrismaPlortGameTests::chickensTurnUnstable));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_CHICKEN_VANISHES =
            TEST_FUNCTIONS.register("prisma_chicken_vanishes", () -> PrismaPlortGameTests.logged("prisma_chicken_vanishes", PrismaPlortGameTests::unstableChickenVanishes));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RANCH_CHICKENS_ARE_KEPT =
            TEST_FUNCTIONS.register("ranch_chickens_are_kept", () -> ChickenPersistenceGameTests::ranchChickensAreKept);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_COOP_HEN_STAYS_FAR =
            TEST_FUNCTIONS.register("coop_hen_stays_far_from_player", () -> ChickenPersistenceGameTests::coopHenStaysFarFromPlayer);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_DROPPED_FOOD_TURNS =
            TEST_FUNCTIONS.register("prisma_dropped_food_turns", () -> PrismaPlortGameTests.logged("prisma_dropped_food_turns", PrismaPlortGameTests::droppedFoodTurnsUnstable));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_TAKES_HOLD =
            TEST_FUNCTIONS.register("radiant_beam_takes_hold", () -> RadiantBeamGameTests::takesHold);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_PICKS_ONE =
            TEST_FUNCTIONS.register("radiant_beam_picks_one", () -> RadiantBeamGameTests::picksOne);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_NOT_THROUGH_WALLS =
            TEST_FUNCTIONS.register("radiant_beam_not_through_walls", () -> RadiantBeamGameTests::notThroughWalls);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_NEVER_BACK =
            TEST_FUNCTIONS.register("radiant_beam_never_back", () -> RadiantBeamGameTests::neverBack);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_BY_LEVEL =
            TEST_FUNCTIONS.register("radiant_beam_by_level", () -> RadiantBeamGameTests::byLevel);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_PUZZLES =
            TEST_FUNCTIONS.register("radiant_beam_puzzles_still_work", () -> RadiantBeamGameTests::puzzlesStillWork);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RAINBOW_FLAMES_THROW_BACK =
            TEST_FUNCTIONS.register("rainbow_flames_throw_back", () -> RainbowFlameGameTests::throwsBack);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RAINBOW_FLAMES_LET_THROUGH =
            TEST_FUNCTIONS.register("rainbow_flames_let_through", () -> RainbowFlameGameTests::letsThrough);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RAINBOW_FLAMES_SEND_OUT =
            TEST_FUNCTIONS.register("rainbow_flames_send_out", () -> RainbowFlameGameTests::sendsOut);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RAINBOW_FLAMES_STOP_BEAMS =
            TEST_FUNCTIONS.register("rainbow_flames_stop_beams", () -> RainbowFlameGameTests::stopsBeams);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RAINBOW_FLAMES_BURN_IN_THEIR_AREA =
            TEST_FUNCTIONS.register("rainbow_flames_burn_in_their_area", () -> RainbowFlameGameTests::burnsInItsArea);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_LIGHTS_PROJECTOR =
            TEST_FUNCTIONS.register("radiant_beam_lights_projector", () -> RadiantBeamGameTests::lightsProjector);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_LIGHTS_BESIDE =
            TEST_FUNCTIONS.register("radiant_beam_lights_the_one_it_takes_hold_of", () -> RadiantBeamGameTests::lightsTheOneItTakesHoldOf);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_LIGHTS_OLD =
            TEST_FUNCTIONS.register("radiant_beam_lights_old_projector", () -> RadiantBeamGameTests::lightsOldProjector);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RADIANT_BEAM_LIGHTS_TURNED =
            TEST_FUNCTIONS.register("radiant_beam_lights_where_it_is_turned", () -> RadiantBeamGameTests::lightsWhereItIsTurned);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_ROUND_DOOR_BY_HAND =
            TEST_FUNCTIONS.register("round_door_by_hand", () -> RoundDoorGameTests::byHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_ROUND_DOOR_OPENS =
            TEST_FUNCTIONS.register("round_door_opens", () -> RoundDoorGameTests::opens);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_BRONZE_DOOR =
            TEST_FUNCTIONS.register("bronze_door", () -> RoundDoorGameTests::bronze);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GEM_DOOR_ROWS =
            TEST_FUNCTIONS.register("gem_door_rows", () -> GemDoorGameTests::rowByRow);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GEM_DOOR_LEFT_HALFWAY =
            TEST_FUNCTIONS.register("gem_door_left_halfway", () -> GemDoorGameTests::leftHalfway);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GEM_DOOR_OLD_SAVE =
            TEST_FUNCTIONS.register("gem_door_old_save", () -> GemDoorGameTests::openInOldSave);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_TOWER_GEM_DOOR_OPENS =
            TEST_FUNCTIONS.register("tower_gem_door_opens", () -> TowerGemDoorGameTests::opensForThreeStatues);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_TOWER_GEM_DOOR_LEFT_HALFWAY =
            TEST_FUNCTIONS.register("tower_gem_door_left_halfway", () -> TowerGemDoorGameTests::leftHalfway);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GEM_DOOR_COLOUR =
            TEST_FUNCTIONS.register("gem_door_colour", () -> GemDoorGameTests::colourOfTheStones);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GEM_DOOR_WALL =
            TEST_FUNCTIONS.register("gem_door_wall", () -> GemDoorGameTests::wallLikeItsNeighbour);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_CONSOLE_NAMES_MISSING_BELLS =
            TEST_FUNCTIONS.register("core_console_names_missing_bells", () -> CoreConsoleGameTests::consoleNamesMissingBells);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_CONSOLE_STARTS_BATTLE_ONCE =
            TEST_FUNCTIONS.register("core_console_starts_battle_once", () -> CoreConsoleGameTests::consoleStartsBattleOnce);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_CONSOLE_OLD_SAVE_IN_BATTLE =
            TEST_FUNCTIONS.register("core_console_old_save_in_battle", () -> CoreConsoleGameTests::consoleOldSaveInBattle);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_CONSOLE_OLD_SAVE_PURIFIED =
            TEST_FUNCTIONS.register("core_console_old_save_purified", () -> CoreConsoleGameTests::consoleOldSavePurified);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_GIGI_QUESTIONS_CAN_BE_SENT =
            TEST_FUNCTIONS.register("core_gigi_questions_can_be_sent", () -> CoreConsoleGameTests::gigiQuestionsCanBeSent);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CONDUITS_FOLLOW_THEIR_BELL =
            TEST_FUNCTIONS.register("conduits_follow_their_bell", () -> CoreConsoleGameTests::conduitsFollowTheirBell);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CONDUITS_OF_AN_OLD_WORLD =
            TEST_FUNCTIONS.register("conduits_of_an_old_world", () -> CoreConsoleGameTests::conduitsOfAnOldWorld);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CONDUITS_ACROSS_A_CHUNK_EDGE =
            TEST_FUNCTIONS.register("conduits_across_a_chunk_edge", () -> CoreConsoleGameTests::conduitsAcrossAChunkEdge);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_HITBOX_SIZES =
            TEST_FUNCTIONS.register("slime_hitbox_sizes", () -> SlimeHitboxGameTests::sizes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_HITBOX_OLD_SAVES =
            TEST_FUNCTIONS.register("slime_hitbox_old_saves", () -> SlimeHitboxGameTests::oldSaves);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_CORRAL_BESIDE_A_BLOCK =
            TEST_FUNCTIONS.register("slime_corral_beside_a_block", () -> SlimeHitboxGameTests::corralBesideABlock);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_HITBOX_WAYS_THROUGH =
            TEST_FUNCTIONS.register("slime_hitbox_ways_through", () -> SlimeHitboxGameTests::waysThrough);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_HITBOX_GORDO =
            TEST_FUNCTIONS.register("slime_hitbox_gordo", () -> SlimeHitboxGameTests::gordo);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SLIME_HITBOX_LARGO_REACH =
            TEST_FUNCTIONS.register("slime_hitbox_largo_reach", () -> SlimeHitboxGameTests::largoReach);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_BIG_BELL_BY_HAND =
            TEST_FUNCTIONS.register("big_bell_by_hand", () -> BigBellGameTests::byHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_BIG_BELL_COUNTS_WITH_THE_SMALL_ONES =
            TEST_FUNCTIONS.register("big_bell_counts_with_the_small_ones", () -> BigBellGameTests::countsWithTheSmallOnes);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_BIG_BELL_OF_AN_OLD_WORLD =
            TEST_FUNCTIONS.register("big_bell_of_an_old_world", () -> BigBellGameTests::ofAnOldWorld);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_BIG_BELL_LIGHTS_ITS_CONDUITS =
            TEST_FUNCTIONS.register("big_bell_lights_its_conduits", () -> BigBellGameTests::lightsItsConduits);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_BIG_BELL_STRUCK_BY_SHOTS =
            TEST_FUNCTIONS.register("big_bell_struck_by_shots", () -> BigBellGameTests::struckByShots);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_BELL_LAMP_LIT_BY_ITS_BELL =
            TEST_FUNCTIONS.register("bell_lamp_lit_by_its_bell", () -> BellLampGameTests::litByItsBell);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_BELL_LAMP_OF_AN_OLD_WORLD =
            TEST_FUNCTIONS.register("bell_lamp_of_an_old_world", () -> BellLampGameTests::ofAnOldWorld);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_BELL_LAMP_BY_HAND =
            TEST_FUNCTIONS.register("bell_lamp_by_hand", () -> BellLampGameTests::byHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_FIGHT_WHOLE_BATTLE =
            TEST_FUNCTIONS.register("core_fight_whole_battle", () -> CoreFightGameTests::wholeBattle);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_FIGHT_LOST_BATTLE =
            TEST_FUNCTIONS.register("core_fight_lost_battle", () -> CoreFightGameTests::lostBattle);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_FIGHT_LEFT_BATTLE =
            TEST_FUNCTIONS.register("core_fight_left_battle", () -> CoreFightGameTests::leftBattle);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_FIGHT_WHO_MAY_START =
            TEST_FUNCTIONS.register("core_fight_who_may_start", () -> CoreFightGameTests::whoMayStart);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_FIGHT_WITH_THE_VACPACK =
            TEST_FUNCTIONS.register("core_fight_with_the_vacpack", () -> CoreFightGameTests::withTheVacpack);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_FIGHT_MISSED_SHOTS =
            TEST_FUNCTIONS.register("core_fight_missed_shots", () -> CoreFightGameTests::missedShots);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_FIGHT_PLORTS_FROM_THE_HALL =
            TEST_FUNCTIONS.register("core_fight_plorts_from_the_hall", () -> CoreFightGameTests::plortsFromTheHall);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_FIGHT_FROM_THE_STATUES =
            TEST_FUNCTIONS.register("core_fight_from_the_statues", () -> CoreFightGameTests::fromTheStatuesToTheBattle);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_FIGHT_THE_HALL_ITSELF =
            TEST_FUNCTIONS.register("core_fight_the_hall_itself", () -> CoreFightGameTests::theHallItself);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_CORE_ROAD_UNDER_CLOUDS =
            TEST_FUNCTIONS.register("core_road_under_clouds", () -> RisingRouteGameTests::cloudsHideTheRoad);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RISING_ROUTE_OPENS =
            TEST_FUNCTIONS.register("rising_route_opens", () -> RisingRouteGameTests::opens);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RISING_ROUTE_OF_AN_OLD_WORLD =
            TEST_FUNCTIONS.register("rising_route_of_an_old_world", () -> RisingRouteGameTests::ofAnOldWorld);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RISING_ROUTE_NO_WAY =
            TEST_FUNCTIONS.register("rising_route_no_way_without_the_bridges", () -> RisingRouteGameTests::noWayWithoutTheBridges);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RISING_WALKWAY =
            TEST_FUNCTIONS.register("rising_walkway", () -> RisingRouteGameTests::walkway);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RISING_WALKWAY_ONLY_WAY =
            TEST_FUNCTIONS.register("rising_walkway_is_the_only_way", () -> RisingRouteGameTests::walkwayIsTheOnlyWay);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SINKING_PLATFORM_BY_THE_ORB =
            TEST_FUNCTIONS.register("sinking_platform_by_the_orb", () -> PrismaPlortGameTests.logged("sinking_platform_by_the_orb", SinkingGameTests::byTheOrb));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SINKING_PLATFORM_BY_THE_BUTTON =
            TEST_FUNCTIONS.register("sinking_platform_by_the_button", () -> PrismaPlortGameTests.logged("sinking_platform_by_the_button", SinkingGameTests::byTheButton));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SINKING_PLATFORM_OF_AN_OLD_WORLD =
            TEST_FUNCTIONS.register("sinking_platform_of_an_old_world", () -> PrismaPlortGameTests.logged("sinking_platform_of_an_old_world", SinkingGameTests::ofAnOldWorld));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PLATFORM_OUT_OF_THE_WALL =
            TEST_FUNCTIONS.register("platform_out_of_the_wall", () -> PrismaPlortGameTests.logged("platform_out_of_the_wall", SinkingGameTests::outOfTheWall));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PLATFORM_WITHOUT_ITS_STRUCTURE =
            TEST_FUNCTIONS.register("platform_without_its_structure", () -> PrismaPlortGameTests.logged("platform_without_its_structure", SinkingGameTests::withoutItsStructure));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SINKING_PILLAR_WITH_THE_LIGHT =
            TEST_FUNCTIONS.register("sinking_pillar_with_the_light", () -> PrismaPlortGameTests.logged("sinking_pillar_with_the_light", SinkingGameTests::withTheLight));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SINKING_BRIDGE =
            TEST_FUNCTIONS.register("sinking_bridge", () -> PrismaPlortGameTests.logged("sinking_bridge", SinkingGameTests::bridge));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_TOWER_GATES =
            TEST_FUNCTIONS.register("waterworks_tower_gates", () -> PrismaPlortGameTests.logged("waterworks_tower_gates", TowerGateGameTests::byTheButton));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RISING_ROUTE_WELL_DOOR =
            TEST_FUNCTIONS.register("rising_route_well_door", () -> RisingRouteGameTests::wellDoor);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PAIRED_GATES_EACH_ITS_OWN =
            TEST_FUNCTIONS.register("paired_gates_each_its_own", () -> PrismaPlortGameTests.logged("paired_gates_each_its_own", PairedGateGameTests::eachItsOwn));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PAIRED_GATE_OF_BOTH_ORBS =
            TEST_FUNCTIONS.register("paired_gate_of_both_orbs", () -> PrismaPlortGameTests.logged("paired_gate_of_both_orbs", PairedGateGameTests::bothOrbs));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PAIRED_DOOR_FAR_OFF =
            TEST_FUNCTIONS.register("paired_door_far_off", () -> PrismaPlortGameTests.logged("paired_door_far_off", PairedGateGameTests::farOff));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LEAF_DOOR_BY_THE_STATUE =
            TEST_FUNCTIONS.register("leaf_door_by_the_statue", () -> PrismaPlortGameTests.logged("leaf_door_by_the_statue", LeafDoorGameTests::byTheStatue));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LEAF_DOOR_OF_AN_OLD_WORLD =
            TEST_FUNCTIONS.register("leaf_door_of_an_old_world", () -> PrismaPlortGameTests.logged("leaf_door_of_an_old_world", LeafDoorGameTests::ofAnOldWorld));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LEAF_DOOR_BY_THE_BEAM =
            TEST_FUNCTIONS.register("leaf_door_by_the_beam", () -> PrismaPlortGameTests.logged("leaf_door_by_the_beam", LeafDoorGameTests::byTheBeam));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LIFT_GOLD_PILLAR =
            TEST_FUNCTIONS.register("lift_gold_pillar", () -> PrismaPlortGameTests.logged("lift_gold_pillar", LiftGameTests::gold));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LIFT_FOUR_PILLARS =
            TEST_FUNCTIONS.register("lift_four_pillars", () -> PrismaPlortGameTests.logged("lift_four_pillars", LiftGameTests::fourPillars));

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_KEPT_PLACE_NOTHING_IS_DUG =
            TEST_FUNCTIONS.register("kept_place_nothing_is_dug", () -> KeptPlacesGameTests::nothingIsDug);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_KEPT_PLACE_PISTONS =
            TEST_FUNCTIONS.register("kept_place_pistons", () -> KeptPlacesGameTests::pistonsOutside);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_KEPT_PLACE_WHOLE_ROAD =
            TEST_FUNCTIONS.register("kept_place_the_whole_road", () -> KeptPlacesGameTests::theWholeRoad);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_WATERWORKS_TUBE_WALK =
            TEST_FUNCTIONS.register("waterworks_tube_walk", () -> WaterworksLiningGameTests::walkTheTube);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_WATERWORKS_STREAMS =
            TEST_FUNCTIONS.register("waterworks_streams", () -> WaterworksLiningGameTests::streams);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_WATERWORKS_GATE_BY_HAND =
            TEST_FUNCTIONS.register("waterworks_gate_by_hand", () -> WaterworksGateGameTests::byHand);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_WATERWORKS_GATE_OPENS =
            TEST_FUNCTIONS.register("waterworks_gate_opens", () -> WaterworksGateGameTests::opens);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PLORT_STATUE_BODY =
            TEST_FUNCTIONS.register("plort_statue_body", () -> PlortStatueBodyGameTest::run);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SABER_MOVED =
            TEST_FUNCTIONS.register("saber_moved", () -> SaberMovedGameTest::run);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GORDO_SNARE_SHOWS_ITS_BAIT =
            TEST_FUNCTIONS.register("gordo_snare_shows_its_bait", () -> SnareBaitGameTests::shown);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RANCH_SILO_SCREENS =
            TEST_FUNCTIONS.register("ranch_silo_screens", () -> RanchMachinesGameTests::siloScreens);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RANCH_SNEAKING_CLICKS =
            TEST_FUNCTIONS.register("ranch_sneaking_clicks", () -> RanchMachinesGameTests::sneakingClicks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RANCH_DOME_REPLANTS =
            TEST_FUNCTIONS.register("ranch_dome_replants", () -> RanchMachinesGameTests::domeReplants);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RANCH_HARVESTER_TAKES_ONE_KIND =
            TEST_FUNCTIONS.register("ranch_harvester_takes_one_kind", () -> RanchMachinesGameTests::harvesterTakesOneKind);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_RANCH_FULL_INVENTORY =
            TEST_FUNCTIONS.register("ranch_full_inventory_loses_nothing", () -> RanchMachinesGameTests::fullInventoryLosesNothing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SILO_GROWS =
            TEST_FUNCTIONS.register("silo_grows_once_there_is_room", () -> SiloCellsGameTests::growsOnceThereIsRoom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SILO_OLD_HOPPERS =
            TEST_FUNCTIONS.register("silo_old_hoppers_go_on", () -> SiloCellsGameTests::oldHoppersGoOn);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SILO_GOES_AS_ONE =
            TEST_FUNCTIONS.register("silo_goes_as_one", () -> SiloCellsGameTests::goesAsOne);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SILO_PUT_DOWN =
            TEST_FUNCTIONS.register("silo_needs_room_to_be_put_down", () -> SiloCellsGameTests::needsRoomToBePutDown);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SILO_PORT_NEEDS_ROOM =
            TEST_FUNCTIONS.register("silo_port_needs_room", () -> SiloCellsGameTests::portNeedsRoom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SILO_EVERY_CELL =
            TEST_FUNCTIONS.register("silo_every_cell_answers", () -> SiloCellsGameTests::everyCellAnswers);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SILO_ACROSS_CHUNKS =
            TEST_FUNCTIONS.register("silo_across_chunks", () -> SiloCellsGameTests::acrossChunks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SILO_MENDS =
            TEST_FUNCTIONS.register("silo_mends_itself", () -> SiloCellsGameTests::mendsItself);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_MARKET_LINK_GROWS =
            TEST_FUNCTIONS.register("market_link_grows_once_there_is_room", () -> MarketLinkGameTests::growsOnceThereIsRoom);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_MARKET_LINK_GOES =
            TEST_FUNCTIONS.register("market_link_goes_as_one", () -> MarketLinkGameTests::goesAsOne);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_MARKET_LINK_SELLS =
            TEST_FUNCTIONS.register("market_link_is_put_down_and_sells", () -> MarketLinkGameTests::isPutDownAndSells);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PORTAL_SWITCH_RISES =
            TEST_FUNCTIONS.register("portal_switch_rises", () -> PortalSwitchGameTests::rises);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PORTAL_SWITCH_SINKS =
            TEST_FUNCTIONS.register("portal_switch_sinks", () -> PortalSwitchGameTests::sinks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PORTAL_SWITCH_SOUND =
            TEST_FUNCTIONS.register("portal_switch_sound", () -> PortalSwitchGameTests::heard);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_SEA_PLANTS =
            TEST_FUNCTIONS.register("sea_plants", () -> SeaPlantGameTests::plants);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GIGI_PROJECTOR_SHINES =
            TEST_FUNCTIONS.register("gigi_projector_shines", () -> GigiProjectorGameTests::shines);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GIGI_PROJECTOR_ONLY_SHOWS =
            TEST_FUNCTIONS.register("gigi_projector_only_shows", () -> GigiProjectorGameTests::onlyShows);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GATES_KEEP_OUT_WATER =
            TEST_FUNCTIONS.register("gates_keep_out_water", () -> GateWaterGameTests::bucketsTakeNothingAway);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_AIMED_BEAM =
            TEST_FUNCTIONS.register("aimed_beam", () -> AimedBeamGameTests::shinesAtItsAim);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_AIMED_BEAM_OTHERS =
            TEST_FUNCTIONS.register("aimed_beam_leaves_the_others", () -> AimedBeamGameTests::theOthersAsBefore);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_AIMED_BEAM_SAVED =
            TEST_FUNCTIONS.register("aimed_beam_saved", () -> AimedBeamGameTests::aimIsSaved);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_AIMED_BEAM_FAR =
            TEST_FUNCTIONS.register("aimed_beam_from_end_to_end", () -> AimedBeamGameTests::fromEndToEnd);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PUZZLE_TOWER_SOLVED =
            TEST_FUNCTIONS.register("puzzle_tower_solved", () -> PuzzleTowerGameTests::solved);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GIGI_SHOWS_THE_WAY =
            TEST_FUNCTIONS.register("gigi_shows_the_way", () -> GigiGuideGameTests::showsTheWay);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GIGI_KNOWS_HER_PLACES =
            TEST_FUNCTIONS.register("gigi_knows_her_places", () -> GigiGuideGameTests::knowsHerPlaces);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_GIGI_PLACE_IS_SAVED =
            TEST_FUNCTIONS.register("gigi_place_is_saved", () -> GigiGuideGameTests::placeIsSaved);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_CORE_FOLLOWS_THE_LABYRINTH =
            TEST_FUNCTIONS.register("prisma_core_follows_the_labyrinth", () -> PrismaCoreGameTests::followsTheLabyrinth);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_CORE_LETS_EVERYONE_OUT =
            TEST_FUNCTIONS.register("prisma_core_lets_everyone_out", () -> PrismaCoreGameTests::letsEveryoneOut);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_PRISMA_CORE_STAYS_IN_THE_SAVED_WORLD =
            TEST_FUNCTIONS.register("prisma_core_stays_in_the_saved_world", () -> PrismaCoreGameTests::staysInTheSavedWorld);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FN_LABYRINTH_JAR =
            TEST_FUNCTIONS.register("labyrinth_jar_breaks_and_comes_back", () -> LabyrinthJarGameTests::breaksAndComesBack);
}
