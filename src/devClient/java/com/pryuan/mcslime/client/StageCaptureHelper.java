package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.render.SlimeBodyRenderer;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeExpression;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * Automated in-game screenshot studio activated ONLY when -Dmcslime.captureStage=<stage> is passed.
 * Zero side effects during normal gameplay.
 */
public final class StageCaptureHelper {
    static com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone BURN_ZONE;
    private static final String CAPTURE_STAGE = System.getProperty("mcslime.captureStage",
            System.getenv().getOrDefault("MCSLIME_CAPTURE_STAGE", ""));
    private static boolean worldLaunched = false;
    private static boolean sceneBuilt = false;
    private static int ticksInWorld = 0;
    private static int targetSlimeId = -1;
    private static int groundY = 65;

    private StageCaptureHelper() {}

    private static String lastScreenName = "";
    private static boolean createClicked = false;
    private static boolean confirmedExperimental = false;

    private static Object pressedOnboarding;

    public static void onClientTick(Minecraft mc) {
        if (CAPTURE_STAGE.isEmpty()) return;

        Object curScreen = mc.gui.screen();
        String sname = curScreen == null ? "null" : curScreen.getClass().getName();
        if (!sname.equals(lastScreenName)) {
            lastScreenName = sname;
            McSlimeMod.LOGGER.info("[StageCapture] Screen changed -> {}", sname);
        }

        // a fresh run folder opens on the accessibility onboarding screen first: press its Continue
        if (curScreen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen onboarding) {
            if (onboarding == pressedOnboarding) return;   // its close runs over a few ticks; press once
            pressedOnboarding = onboarding;
            McSlimeMod.LOGGER.info("[StageCapture] Pressing Continue on the accessibility onboarding screen");
            onboarding.onClose();
            return;
        }

        if (!worldLaunched && curScreen instanceof TitleScreen) {
            worldLaunched = true;
            McSlimeMod.LOGGER.info("[StageCapture] Launching flat test world for stage '{}'", CAPTURE_STAGE);
            if ("check_biomes".equals(CAPTURE_STAGE) || "real_biomes".equals(CAPTURE_STAGE) || "review_ambience".equals(CAPTURE_STAGE) || "review_weather".equals(CAPTURE_STAGE) || "review_labyrinth".equals(CAPTURE_STAGE)
                    || "labyrinth_sky_light".equals(CAPTURE_STAGE) /* Sky-lighting session: L6 light (night plan C) */ || "archipelago_terrain".equals(CAPTURE_STAGE) || "story_anchors".equals(CAPTURE_STAGE) || "review_gordo_homes".equals(CAPTURE_STAGE) || "labyrinth_dim".equals(CAPTURE_STAGE)
                    || "labyrinth_forage".equals(CAPTURE_STAGE) /* labyrinth resources: forage spots */
                    || "nest_soil".equals(CAPTURE_STAGE) /* chicken nests + wild tilled soil */
                    || "gordo_walls".equals(CAPTURE_STAGE) /* terrain: Gordo caves' flat walls */
                    || "crop_sway_distance".equals(CAPTURE_STAGE) /* crops sway near, still far (GPU grass on) */
                    || "fruit_growth".equals(CAPTURE_STAGE) /* fruit trees growing a stage, smoothly (GPU grass on) */
                    || "route_a_rf".equals(CAPTURE_STAGE) || "route_a_m2".equals(CAPTURE_STAGE) || "route_a_m3".equals(CAPTURE_STAGE) || "review_terrainkit".equals(CAPTURE_STAGE) || "route_a_m4".equals(CAPTURE_STAGE) || "labyrinth_l1".equals(CAPTURE_STAGE) || "archkit_samples".equals(CAPTURE_STAGE) || "archkit_world".equals(CAPTURE_STAGE) || "rf_reshape".equals(CAPTURE_STAGE) || "ev_reshape".equals(CAPTURE_STAGE) || "cave_skin".equals(CAPTURE_STAGE) || "ss_reshape".equals(CAPTURE_STAGE) || "grass_blades".equals(CAPTURE_STAGE) || "plant_sway".equals(CAPTURE_STAGE) || "pb_ctm".equals(CAPTURE_STAGE) || "review_pb_trees".equals(CAPTURE_STAGE) || "review_terrain_fixes4".equals(CAPTURE_STAGE) || "review_sea_coast".equals(CAPTURE_STAGE) || "review_water_fix".equals(CAPTURE_STAGE) || "review_teleport_swirl".equals(CAPTURE_STAGE) || "labyrinth_spawn".equals(CAPTURE_STAGE) || "night_audit".equals(CAPTURE_STAGE) || "review_story_sites".equals(CAPTURE_STAGE) || "review_region_map".equals(CAPTURE_STAGE)
                    || "showcase".equals(CAPTURE_STAGE) /* coordinator: /mcslime showcase test world */
                    || "overworld_light".equals(CAPTURE_STAGE) /* 光影 session: overworld soft light + god rays */) CreateWorldScreen.openFresh(mc, () -> {});   // normal (non-flat) world
            else CreateWorldScreen.testWorld(mc, () -> {});
            return;
        }

        if (!createClicked && curScreen instanceof CreateWorldScreen cws) {
            createClicked = true;
            String fixedSeed = System.getenv("MCSLIME_CAPTURE_SEED");   // same world for before/after shots
            if (fixedSeed != null && !fixedSeed.isBlank()) cws.getUiState().setSeed(fixedSeed.trim());
            McSlimeMod.LOGGER.info("[StageCapture] Triggering CreateWorldScreen.onCreate()");
            try {
                java.lang.reflect.Method m = CreateWorldScreen.class.getDeclaredMethod("onCreate");
                m.setAccessible(true);
                m.invoke(cws);
            } catch (Exception ex) {
                McSlimeMod.LOGGER.error("[StageCapture] Failed to invoke onCreate()", ex);
            }
            return;
        }

        if (!confirmedExperimental && curScreen instanceof net.minecraft.client.gui.screens.ConfirmScreen confirm) {
            confirmedExperimental = true;
            McSlimeMod.LOGGER.info("[StageCapture] Auto-confirming ConfirmScreen (Experimental Settings)");
            try {
                java.lang.reflect.Field f = net.minecraft.client.gui.screens.ConfirmScreen.class.getDeclaredField("callback");
                f.setAccessible(true);
                it.unimi.dsi.fastutil.booleans.BooleanConsumer cb = (it.unimi.dsi.fastutil.booleans.BooleanConsumer) f.get(confirm);
                cb.accept(true);
            } catch (Exception ex) {
                McSlimeMod.LOGGER.error("[StageCapture] Failed to confirm screen", ex);
            }
            return;
        }

        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
            return;
        }

        // Captures run unattended: never let a focus change pause the game or cover the shot
        mc.options.pauseOnLostFocus = false;
        if (curScreen instanceof net.minecraft.client.gui.screens.PauseScreen) {
            mc.gui.setScreen(null);
        }

        IntegratedServer server = mc.getSingleplayerServer();
        ticksInWorld++;

        if (!sceneBuilt && ticksInWorld >= 40) {
            sceneBuilt = true;
            mc.gui.hud.toggle();
            mc.options.fov().set(48);
            SlimeBodyRenderer.debugSetSnapFace(true);
            if ("stage6_wave3".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioStage6Wave3(server));
            } else if ("review_quantum".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioQuantum(server));
            } else if ("review_vacpack".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacpack(server));
            } else if ("review_chickens".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioAllChickens(server));
            } else if ("review_hen".equals(CAPTURE_STAGE) || "review_roostro".equals(CAPTURE_STAGE)
                    || "review_chickadoo".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioHen(server));
            } else if ("review_chicks".equals(CAPTURE_STAGE) || "review_adults".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioChicks(server));
            } else if ("review_toys".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioToys(server));
            } else if ("review_resource_detector".equals(CAPTURE_STAGE)) {   /* 光影 session: Resource Detector toy */
                server.execute(() -> setupStudioResourceDetector(server));
            } else if ("review_grey_portal".equals(CAPTURE_STAGE)) {   /* 光影 session: Grey Labyrinth Portal */
                server.execute(() -> setupStudioGreyPortal(server));
            } else if ("review_tp_palettes".equals(CAPTURE_STAGE)) {   /* 光影 session: teleporter palettes, frozen */
                server.execute(() -> setupStudioTpPalettes(server));
            } else if ("review_whiskers".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioWhiskers(server));
            } else if ("review_vacuum".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_fx".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioFx(server));
            } else if ("review_vachud".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacHud(server));
            } else if ("review_ranchui".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioRanchUi(server));
            } else if ("review_eat".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioEat(server));
            } else if ("review_hop".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioHop(server));
            } else if ("review_biomes_sr2".equals(CAPTURE_STAGE)) {
                mc.options.fov().set(68);
                server.execute(() -> setupStudioBiomesSr2(server));
            } else if ("review_angles".equals(CAPTURE_STAGE)) {
                mc.options.fov().set(70);
                server.execute(() -> setupStudioAngles(server));
            } else if ("review_terrainkit".equals(CAPTURE_STAGE)) {
                mc.options.fov().set(70);   // kits are sculpted in tickStageTerrainKit
            } else if ("real_biomes".equals(CAPTURE_STAGE) || "review_ambience".equals(CAPTURE_STAGE) || "review_weather".equals(CAPTURE_STAGE) || "review_labyrinth".equals(CAPTURE_STAGE)
                    || "labyrinth_sky_light".equals(CAPTURE_STAGE)
                    || "archipelago_terrain".equals(CAPTURE_STAGE) || "story_anchors".equals(CAPTURE_STAGE) || "review_gordo_homes".equals(CAPTURE_STAGE) || "labyrinth_dim".equals(CAPTURE_STAGE)
                    || "labyrinth_forage".equals(CAPTURE_STAGE) /* labyrinth resources: forage spots */
                    || "nest_soil".equals(CAPTURE_STAGE) /* chicken nests + wild tilled soil */
                    || "gordo_walls".equals(CAPTURE_STAGE) /* terrain: Gordo caves' flat walls */
                    || "crop_sway_distance".equals(CAPTURE_STAGE) /* crops sway near, still far (GPU grass on) */
                    || "fruit_growth".equals(CAPTURE_STAGE) /* fruit trees growing a stage, smoothly (GPU grass on) */
                    || "route_a_rf".equals(CAPTURE_STAGE) || "route_a_m2".equals(CAPTURE_STAGE) || "route_a_m3".equals(CAPTURE_STAGE)
                    || "route_a_m4".equals(CAPTURE_STAGE) || "labyrinth_l1".equals(CAPTURE_STAGE) || "archkit_samples".equals(CAPTURE_STAGE) || "archkit_world".equals(CAPTURE_STAGE)
                    || "rf_reshape".equals(CAPTURE_STAGE) || "ev_reshape".equals(CAPTURE_STAGE) || "cave_skin".equals(CAPTURE_STAGE) || "ss_reshape".equals(CAPTURE_STAGE)
                    || "grass_blades".equals(CAPTURE_STAGE) || "plant_sway".equals(CAPTURE_STAGE) || "pb_ctm".equals(CAPTURE_STAGE)
                    || "review_pb_trees".equals(CAPTURE_STAGE) || "review_terrain_fixes4".equals(CAPTURE_STAGE)
                    || "review_sea_coast".equals(CAPTURE_STAGE) || "review_water_fix".equals(CAPTURE_STAGE) || "review_teleport_swirl".equals(CAPTURE_STAGE) || "night_audit".equals(CAPTURE_STAGE) || "review_story_sites".equals(CAPTURE_STAGE) || "review_region_map".equals(CAPTURE_STAGE)
                    || "overworld_light".equals(CAPTURE_STAGE)) {
                mc.options.fov().set(70);   // real terrain: nothing to build
            } else if ("review_slope".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioSlope(server));
            } else if ("review_vacsound".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_vacblock".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_prism_curtain".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // material session: Labyrinth entry portal prism curtain
            } else if ("review_violet_cave".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // material session: violet-blue Ember cave rock
            } else if ("review_brass_frame".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // material session: shared Labyrinth brass frames
            } else if ("review_brass_crest".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // material session: brass crest frames d5/d7/d9
            } else if ("review_brass_crest17".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // material session: brass crest frames d11..d17
            } else if ("review_refinery".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_vachotbar".equals(CAPTURE_STAGE) || "review_pedia".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_fly".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_shotfx".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_swim".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_tornado".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_swirl_medallion".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // material session: Labyrinth waterworks medallion
            } else if ("review_liquid".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_shelf_fungus".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // material session: Labyrinth shelf fungus on a cave wall
            } else if ("review_tangle".equals(CAPTURE_STAGE) || "review_nodes".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_nodes_ground".equals(CAPTURE_STAGE) || "review_nodes_ores".equals(CAPTURE_STAGE)
                    || "review_nodes_others".equals(CAPTURE_STAGE) || "review_nodes_sap".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_hanging_kelp".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // material session: Labyrinth waterworks hanging kelp
            } else if ("review_lilypads".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("review_labyrinth_l3".equals(CAPTURE_STAGE) || "review_labyrinth_l3_walls".equals(CAPTURE_STAGE) || "review_sky_stone".equals(CAPTURE_STAGE)
                    || "review_sky_paving".equals(CAPTURE_STAGE) || "review_zone_plants".equals(CAPTURE_STAGE)
                    || "review_gate_bricks".equals(CAPTURE_STAGE) || "review_entry_blocks".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // material session: L3 labyrinth blocks beside vanilla
            } else if ("review_windmill".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // material session: Labyrinth windmill blades
            } else if ("review_models".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("mosaic_look".equals(CAPTURE_STAGE) || "mosaic_largos".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: Mosaic glass-tile body
            } else if ("trait_look".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: per-species body look, 5 angles + Largo + Gordo
            } else if ("sloomber_sleep".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: Sloomber asleep, day + night, + Largo + Gordo
            } else if ("boom_cycle".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: Boom rest → warning glow → blast → charred, day + night
            } else if ("trait_flicker".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 外觀審核 session: z-fighting orbit, near + ~8 blocks, 3 frames per view
            } else if ("trait_twin".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: Twin pink + blue side by side
            } else if ("trait_stone".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: Ringtail stone statue + turning to stone
            } else if ("trait_jelly".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: jelly body + attachments (jump, land, rebound; low ceiling + wall)
            } else if ("trait_tangle".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: Tangle vine grabs a far chicken, then a far plort
            } else if ("trait_spin".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: flicker check, camera circles one slime (MCSLIME_SPIN_SPECIES)
            } else if ("trait_whirl".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: Dervish whirl skill, big tornado funnel
            } else if ("review_shrine".equals(CAPTURE_STAGE) || "review_newslimes".equals(CAPTURE_STAGE) || "review_ringtail".equals(CAPTURE_STAGE) || "review_gordo2".equals(CAPTURE_STAGE) || "audit_all".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));
            } else if ("faces_all".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session：每種史萊姆的 10 個表情
            } else if ("review_map_node_height".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: hologram height A (current) vs B (low, SR2)
            } else if ("review_plort_statues".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // terrain session: statues that look like their slime
            } else if ("review_portal_switch".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // 材質 session: the portal switch off, switching on, on
            } else if ("review_plort_door_big".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // review session: 5 x 5 / 3 x 3 plort doors sinking open
            } else if ("review_statue_feedback".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioVacuum(server));   // terrain session: statue icon, feeding hint, sinking door
            } else if ("review_mount".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioMount(server));
            } else if ("fruit_trees".equals(CAPTURE_STAGE)
                    || "fruit_roots".equals(CAPTURE_STAGE)) {   /* fruit_roots: the same row, plus each tree's roots before / after */
                server.execute(() -> setupFruitTrees(server));   // fruit trees in SR2's shape: a row of species and a row of planted gardens
            } else if ("review_garden".equals(CAPTURE_STAGE) || "review_harvester".equals(CAPTURE_STAGE) || "review_scarecrow".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioGarden(server));
            } else if ("review_intake".equals(CAPTURE_STAGE) || "review_pod".equals(CAPTURE_STAGE) || "review_silo".equals(CAPTURE_STAGE) || "review_refinery3d".equals(CAPTURE_STAGE) || "review_market".equals(CAPTURE_STAGE) || "review_pond".equals(CAPTURE_STAGE) || "review_coop".equals(CAPTURE_STAGE) || "review_roofs".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioIntake(server));
            } else if ("review_corral".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioCorral(server));
            } else if ("stage5_farm".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioStage5Farm(server));
            } else if ("review_closeup".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioCloseup(server));
            } else if ("batch4_slimes".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioBatch4(server));
            } else if ("batch3_slimes".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioBatch3(server));
            } else if ("batch2_slimes".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioBatch2(server));
            } else if ("batch1_slimes".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioBatch1(server));
            } else if ("4_chickens".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioChickens(server));
            } else if ("3_radiant_gordo".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioRadiant(server));
            } else if ("3_largo".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioLargo(server));
            } else if ("3_tarr".equals(CAPTURE_STAGE)) {
                server.execute(() -> setupStudioTarr(server));
            } else {
                server.execute(() -> setupStudioSlime(server,
                        "3_puddle".equals(CAPTURE_STAGE) ? McSlimeEntities.PUDDLE_SLIME.get()
                        : ("3_honey".equals(CAPTURE_STAGE) ? McSlimeEntities.HONEY_SLIME.get() : McSlimeEntities.PINK_SLIME.get())));
            }
            return;
        }

        if (!sceneBuilt) return;

        // Keep studio slime grounded & facing South (+Z) cleanly on client
        BaseSlimeEntity clientSlime = null;
        if (targetSlimeId >= 0) {
            Entity ce = mc.level.getEntity(targetSlimeId);
            if (ce instanceof BaseSlimeEntity slime) {
                clientSlime = slime;
                slime.setOnGround(true);
                slime.setYBodyRot(0.0F);
                slime.yBodyRotO = 0.0F;
            } else if (ce instanceof com.pryuan.mcslime.entity.slime.TarrSlimeEntity tarr) {
                tarr.setOnGround(true);
                tarr.setYBodyRot(0.0F);
                tarr.yBodyRotO = 0.0F;
            }
        }

        int t = ticksInWorld - 40;
        if ("stage6_wave3".equals(CAPTURE_STAGE)) {
            tickStage6Wave3(mc, server, t);
        } else if ("review_quantum".equals(CAPTURE_STAGE)) {
            tickStageQuantum(mc, server, t);
        } else if ("review_vacpack".equals(CAPTURE_STAGE)) {
            tickStageVacpack(mc, server, t);
        } else if ("review_chickens".equals(CAPTURE_STAGE)) {
            tickStageAllChickens(mc, server, t);
        } else if ("review_hen".equals(CAPTURE_STAGE) || "review_roostro".equals(CAPTURE_STAGE)
                || "review_chickadoo".equals(CAPTURE_STAGE)) {
            tickStageHen(mc, server, t);
        } else if ("review_chicks".equals(CAPTURE_STAGE) || "review_adults".equals(CAPTURE_STAGE)) {
            tickStageChicks(mc, server, t);
        } else if ("review_toys".equals(CAPTURE_STAGE)) {
            tickStageToys(mc, server, t);
        } else if ("review_resource_detector".equals(CAPTURE_STAGE)) {
            tickStageResourceDetector(mc, server, t);
        } else if ("review_grey_portal".equals(CAPTURE_STAGE)) {
            tickStageGreyPortal(mc, server, t);
        } else if ("review_tp_palettes".equals(CAPTURE_STAGE)) {
            tickStageTpPalettes(mc, server, t);
        } else if ("review_whiskers".equals(CAPTURE_STAGE)) {
            tickStageWhiskers(mc, server, t);
        } else if ("review_vacuum".equals(CAPTURE_STAGE)) {
            tickStageVacuum(mc, server, t);
        } else if ("review_fx".equals(CAPTURE_STAGE)) {
            tickStageFx(mc, server, t);
        } else if ("review_vachud".equals(CAPTURE_STAGE)) {
            tickStageVacHud(mc, server, t);
        } else if ("review_ranchui".equals(CAPTURE_STAGE)) {
            tickStageRanchUi(mc, server, t);
        } else if ("review_eat".equals(CAPTURE_STAGE)) {
            tickStageEat(mc, server, t);
        } else if ("review_hop".equals(CAPTURE_STAGE)) {
            tickStageHop(mc, server, t);
        } else if ("review_slope".equals(CAPTURE_STAGE)) {
            tickStageSlope(mc, server, t);
        } else if ("review_ambience".equals(CAPTURE_STAGE)) {
            tickStageAmbience(mc, server, t);
        } else if ("review_weather".equals(CAPTURE_STAGE)) {
            tickStageWeather(mc, server, t);
        } else if ("review_gordo".equals(CAPTURE_STAGE)) {
            tickStageGordoSound(mc, server, t);
        } else if ("review_pod".equals(CAPTURE_STAGE)) {
            tickStageTreasurePod(mc, server, t);
        } else if ("review_teleport".equals(CAPTURE_STAGE)) {
            tickStageTeleport(mc, server, t);
        } else if ("review_vacsound".equals(CAPTURE_STAGE)) {
            tickStageVacSound(mc, t);
        } else if ("review_vacpitch".equals(CAPTURE_STAGE)) {
            tickStageVacPitch(mc, server, t);
        } else if ("review_facility".equals(CAPTURE_STAGE)) {
            tickStageFacilitySounds(mc, server, t);
        } else if ("review_vacextra".equals(CAPTURE_STAGE)) {
            tickStageVacExtra(mc, server, t);
        } else if ("review_puzzlesounds".equals(CAPTURE_STAGE)) {
            tickStagePuzzleSounds(mc, server, t);
        } else if ("review_gameplaysounds".equals(CAPTURE_STAGE)) {
            tickStageGameplaySounds(mc, server, t);
        } else if ("review_steps".equals(CAPTURE_STAGE)) {
            tickStageSteps(mc, server, t);
        } else if ("review_vacblock".equals(CAPTURE_STAGE)) {
            tickStageVacBlock(mc, server, t);
        } else if ("review_prism_curtain".equals(CAPTURE_STAGE)) {
            tickStagePrismCurtain(mc, server, t);  // material session: the prism curtain in a 5 x 8 stepped portal opening
        } else if ("review_violet_cave".equals(CAPTURE_STAGE)) {
            tickStageVioletCave(mc, server, t);  // material session: violet-blue Ember cave rock, after then before
        } else if ("review_brass_frame".equals(CAPTURE_STAGE)) {
            tickStageBrassFrame(mc, server, t);  // material session: brass ring doors d3/d4/d5, hoops, blade loop
        } else if ("review_brass_crest".equals(CAPTURE_STAGE)) {
            tickStageBrassCrest(mc, server, t);  // material session: brass crest frames d5/d7/d9 around round door holes
        } else if ("review_brass_crest17".equals(CAPTURE_STAGE)) {
            tickStageBrassCrest17(mc, server, t);  // material session: brass crest frames d11/d13/d15/d17
        } else if ("review_refinery".equals(CAPTURE_STAGE)) {
            tickStageRefinery(mc, server, t);
        } else if ("review_vachotbar".equals(CAPTURE_STAGE)) {
            tickStageVacHotbar(mc, server, t);
        } else if ("review_pedia".equals(CAPTURE_STAGE)) {
            tickStagePedia(mc, server, t);
        } else if ("review_fly".equals(CAPTURE_STAGE)) {
            tickStageFly(mc, server, t);
        } else if ("review_shotfx".equals(CAPTURE_STAGE)) {
            tickStageShotFx(mc, server, t);
        } else if ("review_swim".equals(CAPTURE_STAGE)) {
            tickStageSwim(mc, server, t);
        } else if ("review_tornado".equals(CAPTURE_STAGE)) {
            tickStageTornado(mc, server, t);
        } else if ("review_liquid".equals(CAPTURE_STAGE)) {
            tickStageLiquid(mc, server, t);
        } else if ("review_tangle".equals(CAPTURE_STAGE)) {
            tickStageTangle(mc, server, t);
        } else if ("review_swirl_medallion".equals(CAPTURE_STAGE)) {
            tickStageSwirlMedallion(mc, server, t);  // material session: verdigris swirl medallions on lilac walls
        } else if ("review_nodes".equals(CAPTURE_STAGE)) {
            tickStageNodes(mc, server, t);
        } else if ("review_nodes_ground".equals(CAPTURE_STAGE)) {
            tickStageNodesGround(mc, server, t);     // terrain session: SR2-sized nodes tinted by the ground under them
        } else if ("review_hanging_kelp".equals(CAPTURE_STAGE)) {
            tickStageHangingKelp(mc, server, t);     // material session: waterworks kelp hanging from a ledge and an arch
        } else if ("review_lilypads".equals(CAPTURE_STAGE)) {
            tickStageLilypads(mc, server, t);        // terrain session: flat SR2 lily pads, 4 kinds and the 2×2 big pad
        } else if ("review_labyrinth_l3".equals(CAPTURE_STAGE)) {
            tickStageLabyrinthL3(mc, server, t);     // material session: L3 labyrinth blocks beside their vanilla anchors
        } else if ("review_labyrinth_l3_walls".equals(CAPTURE_STAGE)) {
            tickStageLabyrinthL3Walls(mc, server, t);   // material session: big L3 walls and floors (tiling and variants)
        } else if ("review_shelf_fungus".equals(CAPTURE_STAGE)) {
            tickStageShelfFungus(mc, server, t);     // material session: Labyrinth shelf fungus clusters on a dark wall, day and night
        } else if ("review_ember_rock".equals(CAPTURE_STAGE)) {
            tickStageEmberRock(mc, server, t);       // material session: the Lava Depths cave rock in the real labyrinth, close + wide
        } else if ("review_sky_stone".equals(CAPTURE_STAGE)) {
            tickStageSkyStone(mc, server, t);        // material session: L6 cream-pink stone family as a test wall
        } else if ("review_windmill".equals(CAPTURE_STAGE)) {
            tickStageWindmill(mc, server, t);        // material session: Labyrinth windmill hub + turning blades on towers
        } else if ("review_zone_plants".equals(CAPTURE_STAGE)) {
            tickStageZonePlants(mc, server, t);      // material session: terrarium moss, lilac moss, cobalt grass, ruby grass
        } else if ("review_gate_bricks".equals(CAPTURE_STAGE)) {
            tickStageGateBricks(mc, server, t);
        } else if ("review_entry_blocks".equals(CAPTURE_STAGE)) {
            tickStageEntryBlocks(mc, server, t);     // material session: Labyrinth entry-route blocks (capsule lamp) on a brick wall      // material session: lilac vs ember gate brick, same lightness
        } else if ("review_sky_paving".equals(CAPTURE_STAGE)) {
            tickStageSkyPaving(mc, server, t);       // material session: L6 grey-blue paving deck (full, slab, stairs) and teal moss
        } else if ("review_lab_bricks".equals(CAPTURE_STAGE)) {
            tickStageLabBricks(mc, server, t);       // material session: each zone's brick wall in the real labyrinth, close + wide
        } else if ("review_nodes_ores".equals(CAPTURE_STAGE)) {
            tickStageNodesOres(mc, server, t);       // one 3/4 close-up per mineral ore (SR2 side-by-side sheets)
        } else if ("review_nodes_others".equals(CAPTURE_STAGE)) {
            tickStageNodesOthers(mc, server, t);     // SR2-sized geysers (every resource) and hives (frame + hanging)
        } else if ("review_nodes_sap".equals(CAPTURE_STAGE)) {
            tickStageNodesSap(mc, server, t);        // sun sap nodes on a redwood trunk + the four SR2 hive colours
        } else if ("review_gordo2".equals(CAPTURE_STAGE)) {
            tickStageGordo2(mc, server, t);
        } else if ("review_ringtail".equals(CAPTURE_STAGE)) {
            tickStageRingtail(mc, server, t);
        } else if ("review_map_node_height".equals(CAPTURE_STAGE)) {
            tickStageMapNodeHeight(mc, server, t);
        } else if ("review_plort_statues".equals(CAPTURE_STAGE)) {
            tickStagePlortStatues(mc, server, t);
        } else if ("review_portal_switch".equals(CAPTURE_STAGE)) {
            tickStagePortalSwitch(mc, server, t);
        } else if ("review_plort_door_big".equals(CAPTURE_STAGE)) {
            tickStagePlortDoorBig(mc, server, t);
        } else if ("review_statue_feedback".equals(CAPTURE_STAGE)) {
            tickStageStatueFeedback(mc, server, t);
        } else if ("review_newslimes".equals(CAPTURE_STAGE)) {
            tickStageNewSlimes(mc, server, t);
        } else if ("faces_all".equals(CAPTURE_STAGE)) {
            tickStageFacesAll(mc, server, t);
        } else if ("mosaic_look".equals(CAPTURE_STAGE)) {
            tickStageMosaicLook(mc, server, t);
        } else if ("trait_look".equals(CAPTURE_STAGE)) {
            tickStageTraitLook(mc, server, t);
        } else if ("showcase".equals(CAPTURE_STAGE)) {
            tickStageShowcase(mc, server, t);
        } else if ("sloomber_sleep".equals(CAPTURE_STAGE)) {
            tickStageSloomberSleep(mc, server, t);
        } else if ("boom_cycle".equals(CAPTURE_STAGE)) {
            tickStageBoomCycle(mc, server, t);
        } else if ("trait_flicker".equals(CAPTURE_STAGE)) {
            tickStageTraitFlicker(mc, server, t);
        } else if ("trait_twin".equals(CAPTURE_STAGE)) {
            tickStageTraitTwin(mc, server, t);
        } else if ("trait_stone".equals(CAPTURE_STAGE)) {
            tickStageTraitStone(mc, server, t);
        } else if ("trait_jelly".equals(CAPTURE_STAGE)) {
            tickStageTraitJelly(mc, server, t);
        } else if ("trait_tangle".equals(CAPTURE_STAGE)) {
            tickStageTraitTangle(mc, server, t);
        } else if ("trait_spin".equals(CAPTURE_STAGE)) {
            if (t == 18) setTime(server, 6000);
            String sp = System.getenv().getOrDefault("MCSLIME_SPIN_SPECIES", "tangle");
            if (t >= 20) tickSpin(mc, server, t - 20 + 220, com.pryuan.mcslime.slime.SlimeSpecies.valueOf(sp.toUpperCase(java.util.Locale.ROOT)), sp);
        } else if ("trait_whirl".equals(CAPTURE_STAGE)) {
            tickStageTraitWhirl(mc, server, t);
        } else if ("mosaic_largos".equals(CAPTURE_STAGE)) {
            tickStageMosaicLargos(mc, server, t);
        } else if ("audit_all".equals(CAPTURE_STAGE)) {
            tickStageAuditAll(mc, server, t);
        } else if ("review_hyperlaunch".equals(CAPTURE_STAGE)) {
            tickStageHyperLaunch(mc, server, t);
        } else if ("review_models".equals(CAPTURE_STAGE)) {
            tickStageModels(mc, server, t);
        } else if ("review_terrainkit".equals(CAPTURE_STAGE)) {
            tickStageTerrainKit(mc, server, t);
        } else if ("review_shrine".equals(CAPTURE_STAGE)) {
            tickStageShrine(mc, server, t);
        } else if ("review_biomes_sr2".equals(CAPTURE_STAGE)) {
            tickStageBiomesSr2(mc, server, t);
        } else if ("review_angles".equals(CAPTURE_STAGE)) {
            tickStageAngles(mc, server, t);
        } else if ("dump_biomes".equals(CAPTURE_STAGE)) {
            if (t == 20) { dumpOverworldPreset(); mc.stop(); }
        } else if ("real_biomes".equals(CAPTURE_STAGE)) {
            tickStageRealBiomes(mc, server, t);
        } else if ("review_labyrinth".equals(CAPTURE_STAGE)) {
            tickStageLabyrinth(mc, server, t);
        } else if ("archipelago_terrain".equals(CAPTURE_STAGE)) {
            tickStageArchipelagoTerrain(mc, server, t);
        } else if ("route_a_rf".equals(CAPTURE_STAGE)) {
            tickStageRouteARainbow(mc, server, t);   // terrain session: route A M1 (MCSLIME_CAPTURE_STAGE=route_a_rf)
        } else if ("route_a_m2".equals(CAPTURE_STAGE)) {
            tickStageRouteAM2(mc, server, t);        // terrain session: route A M2 (MCSLIME_CAPTURE_STAGE=route_a_m2)
        } else if ("route_a_m3".equals(CAPTURE_STAGE)) {
            tickStageRouteAM3(mc, server, t);        // terrain session: route A M3 (MCSLIME_CAPTURE_STAGE=route_a_m3)
        } else if ("labyrinth_sky_light".equals(CAPTURE_STAGE)) {
            tickStageSkyLight(mc, server, t);        // Sky-lighting session: L6 haze, height tint, other zones unchanged
        } else if ("route_a_m4".equals(CAPTURE_STAGE) || "labyrinth_l1".equals(CAPTURE_STAGE)) {
            tickStageRouteAM4(mc, server, t);        // terrain session: route A M4 Grey Labyrinth (MCSLIME_CAPTURE_STAGE=route_a_m4)
        } else if ("archkit_samples".equals(CAPTURE_STAGE)) {
            tickStageArchkit(mc, server, t);         // terrain session: architecture spec samples (MCSLIME_CAPTURE_STAGE=archkit_samples)
        } else if ("archkit_world".equals(CAPTURE_STAGE)) {
            tickStageArchkitWorld(mc, server, t);    // terrain session: arch kit in real worldgen (MCSLIME_CAPTURE_STAGE=archkit_world)
        } else if ("fruit_growth".equals(CAPTURE_STAGE)) {
            tickStageFruitGrowth(mc, server, t);   // fruit trees growing a stage, smoothly, with the GPU grass on
        } else if ("crop_sway_distance".equals(CAPTURE_STAGE)) {
            tickStageCropSwayDistance(mc, server, t);   // crops sway near the camera and stand still far off
        } else if ("plant_sway".equals(CAPTURE_STAGE)) {
            tickStagePlantSway(mc, server, t);       // terrain session: swaying garden crops (MCSLIME_CAPTURE_STAGE=plant_sway)
        } else if ("grass_blades".equals(CAPTURE_STAGE)) {
            tickStageGrassBlades(mc, server, t);     // grass blades session: GPU grass blades (MCSLIME_CAPTURE_STAGE=grass_blades)
        } else if ("rf_reshape".equals(CAPTURE_STAGE)) {
            tickStageRfReshape(mc, server, t);       // terrain session: Rainbow Fields reshape (MCSLIME_CAPTURE_STAGE=rf_reshape)
        } else if ("ev_reshape".equals(CAPTURE_STAGE)) {
            tickStageEvReshape(mc, server, t);       // terrain session: Ember Valley reshape (MCSLIME_CAPTURE_STAGE=ev_reshape)
        } else if ("cave_skin".equals(CAPTURE_STAGE)) {
            tickStageCaveSkin(mc, server, t);        // texture session: SR2 cave rock in every cave (MCSLIME_CAPTURE_STAGE=cave_skin)
        } else if ("ss_reshape".equals(CAPTURE_STAGE)) {
            tickStageSsReshape(mc, server, t);
        } else if ("review_teleport_swirl".equals(CAPTURE_STAGE)) {
            tickStageTeleportSwirl(mc, server, t);   // the SR2 teleport swirl for each destination zone
        } else if ("review_story_sites".equals(CAPTURE_STAGE)) {
            tickStageStorySites(mc, server, t);      // 材質 session: every map data node and story portal where the world put it
        } else if ("review_region_map".equals(CAPTURE_STAGE)) {
            tickStageRegionMap(mc, server, t);       // the M region map: none / two / all nodes revealed, clouds clearing, labyrinth map
        } else if ("review_water_fix".equals(CAPTURE_STAGE)) {
            tickStageWaterFix(mc, server, t);        // overworld water / node fix: before-after (MCSLIME_CAPTURE_SEED=777, MCSLIME_WF_TAG, MCSLIME_WF_SPOTS)
        } else if ("review_sea_coast".equals(CAPTURE_STAGE)) {
            tickStageSeaCoast(mc, server, t);        // 材質 session: Slime Sea depth colour on the real Rainbow Fields shores (MCSLIME_CAPTURE_SEED=777)
        } else if ("night_audit".equals(CAPTURE_STAGE)) {
            NightAuditStage.tick(mc, server, t);     // 夜間檢查 session：故事結構以外的生成物（MCSLIME_CAPTURE_SEED=777）
        } else if ("overworld_light".equals(CAPTURE_STAGE)) {
            OverworldLightStage.tick(mc, server, t); // 光影 session：主世界柔光＋god rays（MCSLIME_CAPTURE_SEED=777，MCSLIME_OWL_TIME／TAG／EXTRA）
        } else if ("review_terrain_fixes4".equals(CAPTURE_STAGE)) {
            tickStageTerrainFixes4(mc, server, t);   // 地形 session：海床、資源點間距、遺跡地基、盆景櫻（MCSLIME_CAPTURE_SEED=777）
        } else if ("review_pb_trees".equals(CAPTURE_STAGE)) {
            tickStagePbTrees(mc, server, t);         // 材質 session: Powderfall SR2 trees + sun sap on them
        } else if ("pb_ctm".equals(CAPTURE_STAGE)) {
            tickStagePbCtm(mc, server, t);           // terrain session: Powderfall connected textures (MCSLIME_CAPTURE_STAGE=pb_ctm)       // terrain session: Starlight Strand reshape (MCSLIME_CAPTURE_STAGE=ss_reshape)
        } else if ("gordo_walls".equals(CAPTURE_STAGE)) {
            tickStageGordoWalls(mc, server, t);      // terrain session: the Gordo caves' flat walls (MCSLIME_CAPTURE_STAGE=gordo_walls)
        } else if ("review_gordo_homes".equals(CAPTURE_STAGE)) {
            tickStageGordoHomes(mc, server, t);      // terrain session: every Gordo's own home (MCSLIME_CAPTURE_STAGE=review_gordo_homes)
        } else if ("story_anchors".equals(CAPTURE_STAGE)) {
            tickStageStoryAnchors(mc, server, t);
        } else if ("nest_soil".equals(CAPTURE_STAGE)) {
            tickStageNestSoil(mc, server, t);   // chicken nests + wild tilled soil in the overworld, and the chicken count (MCSLIME_CAPTURE_STAGE=nest_soil)
        } else if ("labyrinth_forage".equals(CAPTURE_STAGE)) {
            tickStageLabyrinthForage(mc, server, t);   // labyrinth resources: nodes, food and chickens per area (MCSLIME_CAPTURE_STAGE=labyrinth_forage)
        } else if ("labyrinth_dim".equals(CAPTURE_STAGE)) {
            tickStageLabyrinthDim(mc, server, t);
        } else if ("labyrinth_spawn".equals(CAPTURE_STAGE)) {
            tickStageLabyrinthSpawn(mc, server, t);  // L2: 1 min in each labyrinth zone, slime census + shot; shadow_pot
        } else if ("check_biomes".equals(CAPTURE_STAGE)) {
            if (t == 20) server.execute(() -> {
                ServerLevel level = server.overworld();
                for (String b : new String[]{"rainbow_fields", "starlight_strand"}) {
                    var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, McSlimeMod.id(b));
                    var found = level.findClosestBiome3d(h -> h.is(key), net.minecraft.core.BlockPos.ZERO.atY(64), 6400, 32, 64);
                    McSlimeMod.LOGGER.info("[BiomeCheck] {} -> {}", b, found == null ? "NOT FOUND within 6400" : found.getFirst());
                }
            });
            if (t == 1300) server.execute(() -> {
                ServerPlayer pl = server.getPlayerList().getPlayers().getFirst();
                java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
                for (BaseSlimeEntity b : server.overworld().getEntitiesOfClass(BaseSlimeEntity.class, pl.getBoundingBox().inflate(96)))
                    counts.merge(b.getSpecies().getId(), 1, Integer::sum);
                McSlimeMod.LOGGER.info("[SpawnCheck] biome at player={} slimes within 96: {}",
                        server.overworld().getBiome(pl.blockPosition()).unwrapKey().map(k -> k.identifier().toString()).orElse("?"), counts);
            });
            if (t == 1310) mc.stop();
        } else if ("review_mount".equals(CAPTURE_STAGE)) {
            tickStageMount(mc, server, t);
        } else if ("fruit_trees".equals(CAPTURE_STAGE)) {
            tickStageFruitTrees(mc, server, t);
        } else if ("fruit_roots".equals(CAPTURE_STAGE)) {
            tickStageFruitRoots(mc, server, t);
        } else if ("review_garden".equals(CAPTURE_STAGE)) {
            tickStageGarden(mc, server, t);
        } else if ("review_harvester".equals(CAPTURE_STAGE) || "review_scarecrow".equals(CAPTURE_STAGE)) {
            tickStageHarvester(mc, server, t);
        } else if ("review_intake".equals(CAPTURE_STAGE)) {
            tickStageIntake(mc, server, t);
        } else if ("review_pod".equals(CAPTURE_STAGE)) {
            tickStagePod(mc, server, t);
        } else if ("review_silo".equals(CAPTURE_STAGE)) {
            tickStageSilo(mc, server, t);
        } else if ("review_refinery3d".equals(CAPTURE_STAGE)) {
            tickStageRefinery3d(mc, server, t);
        } else if ("review_market".equals(CAPTURE_STAGE)) {
            tickStageMarket(mc, server, t);
        } else if ("review_pond".equals(CAPTURE_STAGE)) {
            tickStagePond(mc, server, t);
        } else if ("review_coop".equals(CAPTURE_STAGE)) {
            tickStageCoop(mc, server, t);
        } else if ("review_roofs".equals(CAPTURE_STAGE)) {
            tickStageRoofs(mc, server, t);
        } else if ("review_corral".equals(CAPTURE_STAGE)) {
            tickStageCorral(mc, server, t);
            if (t == 150) server.execute(() -> {   // corral devices: buy feeder + collector, drop plorts, check
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                com.pryuan.mcslime.network.McSlimeNetwork.handleCorralAction(p, corralId, 5);
                com.pryuan.mcslime.network.McSlimeNetwork.handleCorralAction(p, corralId, 6);
                for (int i = 0; i < 3; i++) server.overworld().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(server.overworld(),
                        -1.5 + i, groundY + 0.3, 2.0, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get())));
            });
            if (t == 199) server.execute(() -> {
                var zone = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(server.overworld()).find(corralId).orElse(null);
                var f = zone == null ? null : com.pryuan.mcslime.ranch.CorralDevices.find(server.overworld(), zone, com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER);
                var c = zone == null ? null : com.pryuan.mcslime.ranch.CorralDevices.find(server.overworld(), zone, com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR);
                int stored = 0;
                if (c != null && server.overworld().getBlockEntity(c) instanceof com.pryuan.mcslime.block.DynamicZoneBlockEntity be)
                    for (int i = 0; i < be.getContainerSize(); i++) stored += be.getItem(i).getCount();
                McSlimeMod.LOGGER.info("[DevCheck] feeder at {} collector at {} plorts collected {}", f, c, stored);
            });
        } else if ("stage5_farm".equals(CAPTURE_STAGE)) {
            tickStage5Farm(mc, server, t);
        } else if ("review_closeup".equals(CAPTURE_STAGE)) {
            tickStageCloseup(mc, server, t);
        } else if ("batch4_slimes".equals(CAPTURE_STAGE)) {
            tickStageBatch4(mc, server, t);
        } else if ("batch3_slimes".equals(CAPTURE_STAGE)) {
            tickStageBatch3(mc, server, t);
        } else if ("batch2_slimes".equals(CAPTURE_STAGE)) {
            tickStageBatch2(mc, server, t);
        } else if ("batch1_slimes".equals(CAPTURE_STAGE)) {
            tickStageBatch1(mc, server, t);
        } else if ("4_chickens".equals(CAPTURE_STAGE)) {
            tickStage4Chickens(mc, server, t);
        } else if ("3_radiant_gordo".equals(CAPTURE_STAGE)) {
            tickStage3RadiantGordo(mc, server, t);
        } else if ("3_largo".equals(CAPTURE_STAGE)) {
            tickStage3Largo(mc, server, t);
        } else if ("3_tarr".equals(CAPTURE_STAGE)) {
            tickStage3Tarr(mc, server, t);
        } else if ("3_puddle".equals(CAPTURE_STAGE)) {
            tickStage3Puddle(mc, server, t);
        } else if ("v6_feral".equals(CAPTURE_STAGE)) {
            tickStageV6Feral(mc, server, t);
        } else if ("3_honey".equals(CAPTURE_STAGE)) {
            tickStage3Honey(mc, server, t);
        } else if ("2b".equals(CAPTURE_STAGE)) {
            tickStage2b(mc, server, t);
        } else if ("2".equals(CAPTURE_STAGE)) {
            tickStage2(mc, server, clientSlime, t);
        } else {
            tickStage1(mc, server, clientSlime, t);
        }
    }

    // Partner：審核用特寫（劍齒、雙子、火焰的臉與體型），-Dmcslime.captureStage=review_closeup
    private static void setupStudioStage6Wave3(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                for (int dy = 0; dy <= 6; dy++) {
                    level.setBlock(new BlockPos(dx, groundY + dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        // 1. Left: Partner's Garden Plot (5x5 Nutrient Soil + outer garden_rail ring + front-right garden_dome + crops)
        int gx0 = -10, gz0 = -2;
        var soilState = com.pryuan.mcslime.registry.McSlimeBlocks.NUTRIENT_SOIL.get().defaultBlockState();
        var railBlock = com.pryuan.mcslime.registry.McSlimeBlocks.GARDEN_RAIL.get();
        var crops = new com.pryuan.mcslime.block.SlimeCropBlock[]{
                com.pryuan.mcslime.registry.McSlimeBlocks.WATER_LETTUCE_CROP.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.HEART_BEET_CROP.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.OCA_OCA_CROP.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.ODD_ONION_CROP.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.SILVER_PARSNIP_CROP.get()
        };
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                BlockPos p = new BlockPos(gx0 + dx, groundY - 1, gz0 + dz);
                boolean edgeX = Math.abs(dx) == 3;
                boolean edgeZ = Math.abs(dz) == 3;
                if (edgeX || edgeZ) {
                    net.minecraft.core.Direction f;
                    if (dz == 3) f = net.minecraft.core.Direction.NORTH;
                    else if (dz == -3) f = net.minecraft.core.Direction.SOUTH;
                    else if (dx == 3) f = net.minecraft.core.Direction.WEST;
                    else f = net.minecraft.core.Direction.EAST;
                    level.setBlock(p, railBlock.defaultBlockState()
                            .setValue(com.pryuan.mcslime.block.GardenRailBlock.FACING, f), 3);
                } else {
                    level.setBlock(p, soilState, 3);
                    level.setBlock(p.above(), crops[(dx + 2) % crops.length].defaultBlockState()
                            .setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, 3), 3);
                }
            }
        }
        // Front-right corner Depositor Dome sitting on the corner paver!
        level.setBlock(new BlockPos(gx0 + 3, groundY, gz0 + 3),
                com.pryuan.mcslime.registry.McSlimeBlocks.GARDEN_DOME.get().defaultBlockState()
                        .setValue(com.pryuan.mcslime.block.GardenDomeBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);

        // 2. Center: Diagonal Pentagon Corral + Pink & Honey Slimes inside
        var corralData = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level);
        var pentagon = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(
                java.util.List.of(
                        new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(-2.5, 1.5),
                        new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(2.5, 1.5),
                        new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(3.5, -2.5),
                        new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(0.0, -5.0),
                        new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(-3.5, -2.5)
                ), groundY, 1, false, false, false);
        corralData.addZone(pentagon);
        spawnStudioSlime(level, McSlimeEntities.PINK_SLIME.get(), -0.8, groundY, -1.5, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.HONEY_SLIME.get(), 1.0, groundY, -1.8, SlimeExpression.HAPPY);

        // 3. Right: Smooth Circular Corral + Cotton & Tabby Slimes inside
        var circle = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.circle(8.5, -1.5, 3.2, groundY, 1, false, false, false);
        corralData.addZone(circle);
        spawnStudioSlime(level, McSlimeEntities.COTTON_SLIME.get(), 7.6, groundY, -1.4, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.TABBY_SLIME.get(), 9.4, groundY, -1.6, SlimeExpression.HAPPY);

        com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(level);

        // 4. Front-left: Partner's complete 3x2x4 roofed Village Plort Market Stall (3x1 connected board)
        com.pryuan.mcslime.world.VillagePlortStallBuilder.placeStall(level, new BlockPos(-10, groundY, 5), net.minecraft.core.Direction.SOUTH);

        // 5. Right of Stall: Partner's 3x2 Giant Connected Plort Market Wall (21 plorts per page, all 24 across 2 pages!)
        for (int x = -5; x <= -3; x++) {
            for (int y = 0; y <= 2; y++) {
                level.setBlock(new BlockPos(x, groundY + y, 4), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            }
            for (int y = 1; y <= 2; y++) {
                level.setBlock(new BlockPos(x, groundY + y, 5), com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_MARKET_BOARD.get().defaultBlockState()
                        .setValue(com.pryuan.mcslime.block.PlortMarketBoardBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
            }
        }
        com.pryuan.mcslime.block.PlortMarketBoardBlock.refreshConnectedGroup(level, new BlockPos(-5, groundY + 2, 5));

        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
    }

    private static void tickStage6Wave3(Minecraft mc, IntegratedServer server, int t) {
        if (t == 20) {
            setTime(server, 6000);
            setCamera(server, -3.5, groundY + 2.0, 9.2, 180.0F, 6.0F);
        } else if (t == 46) {
            grab(mc, "stage7_big_board_3x2.png");
        } else if (t == 54) {
            setCamera(server, -7.2, groundY + 2.6, 11.4, 180.0F, 14.0F);
        } else if (t == 78) {
            grab(mc, "stage7_village_stall_and_board.png");
        } else if (t == 88) {
            mc.stop();
        }
    }

    private static void setupStudioStage5Farm(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        // Clear showcase pad
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                for (int dy = 0; dy <= 7; dy++) {
                    level.setBlock(new BlockPos(dx, groundY + dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        // 1. Left: Nutrient Soil rows with all 5 Partner veggie crops at mature stage (age=3)
        var crops = new com.pryuan.mcslime.block.SlimeCropBlock[]{
                com.pryuan.mcslime.registry.McSlimeBlocks.WATER_LETTUCE_CROP.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.HEART_BEET_CROP.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.OCA_OCA_CROP.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.ODD_ONION_CROP.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.SILVER_PARSNIP_CROP.get()
        };
        for (int i = 0; i < crops.length; i++) {
            int cx = -6 + i;
            for (int cz = -1; cz <= 1; cz++) {
                level.setBlock(new BlockPos(cx, groundY - 1, cz), com.pryuan.mcslime.registry.McSlimeBlocks.NUTRIENT_SOIL.get().defaultBlockState(), 3);
                level.setBlock(new BlockPos(cx, groundY, cz), crops[i].defaultBlockState().setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, 3), 3);
            }
        }

        // 2. Center: Build 3x3x3 Multiblock Refinery and ACTUALLY TRANSFORM it into the 3D SR2 Spherical Refinery!
        BlockPos refCenter = new BlockPos(0, groundY + 1, -1);
        BlockPos refTerminal = refCenter.offset(0, 0, 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(refCenter.offset(dx, -1, dz), com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY_BASE.get().defaultBlockState(), 3);
                if (dx == 0 && dz == 0) {
                    level.setBlock(refCenter, Blocks.AIR.defaultBlockState(), 3);
                } else if (dx == 0 && dz == 1) {
                    level.setBlock(refTerminal, com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY.get().defaultBlockState()
                            .setValue(com.pryuan.mcslime.block.RefineryBlock.FACING, net.minecraft.core.Direction.SOUTH)
                            .setValue(com.pryuan.mcslime.block.RefineryBlock.FORMED, false), 3);
                } else {
                    level.setBlock(refCenter.offset(dx, 0, dz), com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY_CASING.get().defaultBlockState(), 3);
                }
                if (Math.abs(dx) + Math.abs(dz) <= 1) {
                    level.setBlock(refCenter.offset(dx, 1, dz), com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY_CASING.get().defaultBlockState(), 3);
                }
            }
        }
        com.pryuan.mcslime.block.RefineryBlock.formStructure(level, refTerminal, net.minecraft.core.Direction.SOUTH);

        // 3. Right: Partner's Plort Market Stall with LIVE BER prices/icons + 3x 1x1x3 Upgrade Towers + Sprinkler & Treasure Pod
        String[] boardSpecies = {"pink", "honey", "crystal"};
        int[] boardPrices = {2, 5, 11};
        int[] boardTrends = {1, -1, 1};
        for (int i = 0; i < 3; i++) {
            int x = 3 + i;
            for (int y = 0; y <= 2; y++) {
                level.setBlock(new BlockPos(x, groundY + y, -1), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            }
            BlockPos bp = new BlockPos(x, groundY + 1, 0);
            level.setBlock(bp, com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_MARKET_BOARD.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.PlortMarketBoardBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
            if (level.getBlockEntity(bp) instanceof com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity be) {
                be.setDisplaySnapshot(boardSpecies[i], boardPrices[i], boardTrends[i]);
            }
        }
        level.setBlock(new BlockPos(3, groundY, 0), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), 3);
        level.setBlock(new BlockPos(4, groundY, 0), com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_INTAKE.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.PlortIntakeBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
        level.setBlock(new BlockPos(5, groundY, 0), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), 3);
        BlockPos signL = new BlockPos(3, groundY, 1);
        level.setBlock(signL, com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_PRICE_SIGN.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.PlortPriceSignBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
        if (level.getBlockEntity(signL) instanceof com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity be) {
            be.setDisplaySnapshot("pink", 2, 0);
        }
        BlockPos signR = new BlockPos(5, groundY, 1);
        level.setBlock(signR, com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_PRICE_SIGN.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.PlortPriceSignBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
        if (level.getBlockEntity(signR) instanceof com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity be) {
            be.setDisplaySnapshot("honey", 5, 1);
        }
        // 3D Sprinkler, Treasure Pod, and ALL 3 1x1x3 Upgrade Towers!
        level.setBlock(new BlockPos(-4, groundY, 2), com.pryuan.mcslime.registry.McSlimeBlocks.SPRINKLER.get().defaultBlockState(), 3);
        level.setBlock(new BlockPos(7, groundY, 1), com.pryuan.mcslime.registry.McSlimeBlocks.TREASURE_POD.get().defaultBlockState(), 3);
        com.pryuan.mcslime.block.DynamicZoneBlock.placeTower(level, new BlockPos(7, groundY, -2),
                com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_COLLECTOR.get(), net.minecraft.core.Direction.SOUTH);
        com.pryuan.mcslime.block.DynamicZoneBlock.placeTower(level, new BlockPos(9, groundY, -2),
                com.pryuan.mcslime.registry.McSlimeBlocks.AUTO_FEEDER.get(), net.minecraft.core.Direction.SOUTH);
        com.pryuan.mcslime.block.DynamicZoneBlock.placeTower(level, new BlockPos(11, groundY, -2),
                com.pryuan.mcslime.registry.McSlimeBlocks.SLIME_MUSIC_BOX.get(), net.minecraft.core.Direction.SOUTH);

        // 4. Back row: 4 distinct Partner 4-5 block slender-trunk fruit trees (Pogofruit, Cuberry, Mint Mango, Polaricherry)
        com.pryuan.mcslime.registry.McSlimeBlocks.POGOFRUIT_SAPLING.get().growTree(level, new BlockPos(-6, groundY, -5), level.getRandom());
        com.pryuan.mcslime.registry.McSlimeBlocks.CUBERRY_SAPLING.get().growTree(level, new BlockPos(-2, groundY, -5), level.getRandom());
        com.pryuan.mcslime.registry.McSlimeBlocks.MINT_MANGO_SAPLING.get().growTree(level, new BlockPos(2, groundY, -5), level.getRandom());
        com.pryuan.mcslime.registry.McSlimeBlocks.POLARICHERRY_SAPLING.get().growTree(level, new BlockPos(6, groundY, -5), level.getRandom());

        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
    }

    private static void tickStage5Farm(Minecraft mc, IntegratedServer server, int t) {
        if (t == 20) {
            setTime(server, 6000);
            setCamera(server, 2.2, groundY + 3.4, 11.4, 180.0F, 17.0F);
        } else if (t == 46) {
            grab(mc, "stage5_farm_overview.png");
        } else if (t == 54) {
            setCamera(server, 4.0, groundY + 1.4, 4.2, 180.0F, 10.0F);
        } else if (t == 78) {
            grab(mc, "stage5_crops_closeup.png");
        } else if (t == 86) {
            setCamera(server, 9.0, groundY + 2.3, 4.6, 180.0F, 12.0F);
        } else if (t == 110) {
            grab(mc, "stage5_machines_closeup.png");
        } else if (t == 120) {
            mc.stop();
        }
    }

    private static void setupStudioCloseup(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        spawnStudioSlime(level, McSlimeEntities.SABER_SLIME.get(), -1.35, groundY, 1.50, SlimeExpression.NEUTRAL);
        spawnStudioSlime(level, McSlimeEntities.TWIN_SLIME.get(),   0.00, groundY, 1.50, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.FIRE_SLIME.get(),   1.35, groundY, 1.50, SlimeExpression.HAPPY);
    }

    private static void tickStageCloseup(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY - 0.05, 4.60, 180.0F, 4.0F);
        } else if (t == 42) {
            grab(mc, "closeup_front.png");
        } else if (t == 48) {
            setCamera(server, 2.20, groundY + 0.05, 4.20, 155.0F, 6.0F);
        } else if (t == 72) {
            grab(mc, "closeup_3q.png");
        } else if (t == 80) {
            mc.stop();
        }
    }

    // Partner：Quantum 殘影審核：一隻往右滑行、一隻原地起跳，-Dmcslime.captureStage=review_quantum
    private static void setupStudioQuantum(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        spawnStudioSlime(level, McSlimeEntities.QUANTUM_SLIME.get(), -2.5, groundY, 0.0, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.QUANTUM_SLIME.get(), 1.8, groundY, 0.0, SlimeExpression.HAPPY);
    }

    private static void tickStageQuantum(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY + 1.2, 7.0, 180.0F, 10.0F);
        }
        if (t >= 30 && t <= 70) {
            server.execute(() -> {
                java.util.List<BaseSlimeEntity> qs = new java.util.ArrayList<>();
                for (Entity e : server.overworld().getAllEntities()) if (e instanceof BaseSlimeEntity b) qs.add(b);
                qs.sort(java.util.Comparator.comparingDouble(Entity::getX));
                if (qs.size() >= 2) {
                    BaseSlimeEntity mover = qs.get(0), jumper = qs.get(1);
                    mover.setPos(mover.getX() + 0.09, mover.getY(), mover.getZ());           // 往右滑
                    if (t == 52) jumper.setDeltaMovement(0, 0.55, 0);                          // 原地跳
                }
            });
        }
        if (t == 60) {
            grab(mc, "quantum_trail.png");
        } else if (t == 66) {
            grab(mc, "quantum_trail_later.png");
        } else if (t == 90) {
            grab(mc, "quantum_idle.png");
        } else if (t == 96) {
            mc.stop();
        }
    }

    // Partner：SR2 樣式牧場選單、繪製預覽、菜園，-Dmcslime.captureStage=review_ranchui
    private static void setupStudioRanchUi(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        var data = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level);
        for (var z : java.util.List.copyOf(data.getZones())) data.removeZone(z.id());
        var zone = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.circle(20.5, 0.5, 4.0, groundY, 1, false, false, false);
        data.addZone(zone);
        corralId = zone.id();
        com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(level);
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.RANCH_ZONING_TOOL.get()));
        player.getInventory().setSelectedSlot(0);
        player.getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH).deposit(80);
        player.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
        sceneBuilt = true;
    }

    private static void tickStageRanchUi(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, groundY + 1.0, 6.5, 180.0F, 38.0F);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        } else if (t == 30) {
            com.pryuan.mcslime.client.ClientScreenOpener.openRanchMenu.run();
        } else if (t == 42) {
            grab(mc, "ranch_menu_build.png");
        } else if (t == 44) {
            mc.gui.setScreen(null);
            com.pryuan.mcslime.client.render.ZoningPreviewRenderer.setDraft(0, java.util.List.of(
                    new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(-3.0, -2.0),
                    new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(3.5, -3.0),
                    new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(4.5, 2.5)), groundY);
        } else if (t == 56) {
            grab(mc, "ranch_preview_polygon.png");
        } else if (t == 58) {
            com.pryuan.mcslime.client.render.ZoningPreviewRenderer.setDraft(1, java.util.List.of(
                    new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(0.5, 0.5)), groundY);
        } else if (t == 70) {
            grab(mc, "ranch_preview_circle.png");
        } else if (t == 72) {
            com.pryuan.mcslime.client.render.ZoningPreviewRenderer.setDraft(2, java.util.List.of(), groundY);
        } else if (t == 84) {
            grab(mc, "ranch_preview_garden.png");
        } else if (t == 86) {
            server.execute(() -> com.pryuan.mcslime.item.RanchZoningToolItem.buildGarden(server.overworld(),
                    server.getPlayerList().getPlayers().getFirst(), new net.minecraft.core.BlockPos(0, (int) groundY - 1, 0)));
        } else if (t == 100) {
            grab(mc, "ranch_garden_built.png");
            // close look at the south-east L corner, from outside
            setCamera(server, 7.0, groundY + 0.2, 7.0, 135.0F, 40.0F);
            server.execute(() -> server.getPlayerList().getPlayers().getFirst().getInventory().setItem(0, net.minecraft.world.item.ItemStack.EMPTY));
        } else if (t == 102) {
            com.pryuan.mcslime.client.render.ZoningPreviewRenderer.setDraft(-1, java.util.List.of(), groundY);
        } else if (t == 103) {
            grab(mc, "ranch_garden_corner.png");
            server.execute(() -> server.getPlayerList().getPlayers().getFirst().getInventory().setItem(0,
                    new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.RANCH_ZONING_TOOL.get())));
        } else if (t == 104) {
            setCamera(server, 20.5, groundY, 0.5, 180.0F, 20.0F);
        } else if (t == 118) {
            com.pryuan.mcslime.client.ClientScreenOpener.openRanchMenu.run();
        } else if (t == 130) {
            grab(mc, "ranch_menu_corral.png");
        } else if (t == 136) {
            mc.stop();
        }
    }

    // Partner：SR2 樣式真空槍格子（取代 hotbar）、裝備、射出方塊放置，-Dmcslime.captureStage=review_vachud
    private static void setupStudioVacHud(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.getInventory().setItem(2, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get()));
        player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 5));
        player.getInventory().setSelectedSlot(0);
        var vac = player.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
        for (int i = 0; i < 4; i++) vac.getSlot(i).clear();
        vac.getSlot(0).entryId = "item:mcslime:cotton_plort"; vac.getSlot(0).count = 8;
        vac.getSlot(1).entryId = "slime:pink"; vac.getSlot(1).count = 3;
        vac.getSlot(3).entryId = "item:minecraft:oak_planks"; vac.getSlot(3).count = 50;
        vac.setSelectedSlot(3);
        player.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
        sceneBuilt = true;
    }

    private static void tickStageVacHud(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, groundY, 0.5, 180.0F, 35.0F);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        } else if (t == 30) {
            grab(mc, "vachud_not_equipped.png");
        } else if (t == 34) {
            server.execute(() -> com.pryuan.mcslime.item.VacpackItem.toggleEquip(server.getPlayerList().getPlayers().getFirst()));
        } else if (t == 50) {
            grab(mc, "vachud_equipped.png");
        } else if (t == 54 || t == 58 || t == 62) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.setYRot(180.0F + (t - 58) * 6.0F);
                com.pryuan.mcslime.item.VacpackItem.shootFromVacpack(server.overworld(), p);
            });
        } else if (t == 66) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA).setSelectedSlot(0);
                p.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
            });
        } else if (t == 80) {
            grab(mc, "vachud_placed_blocks.png");
        } else if (t == 84) {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        } else if (t == 100) {
            grab(mc, "vachud_thirdperson.png");
        } else if (t == 106) {
            mc.stop();
        }
    }

    // Partner：可升級圍欄＋管理介面，-Dmcslime.captureStage=review_corral
    private static String corralId = null;

    private static void setupStudioCorral(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        var data = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level);
        for (var z : java.util.List.copyOf(data.getZones())) data.removeZone(z.id());
        var zone = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.circle(0.5, 0.5, 4.0, groundY, 1, false, false, false);
        data.addZone(zone);
        corralId = zone.id();
        com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(level);
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.RANCH_ZONING_TOOL.get()));
        player.getInventory().setSelectedSlot(0);
        net.minecraft.world.entity.EntityType<?>[] kinds = {McSlimeEntities.PHOSPHOR_SLIME.get(), McSlimeEntities.BATTY_SLIME.get(),
                McSlimeEntities.FLUTTER_SLIME.get(), McSlimeEntities.PINK_SLIME.get(), McSlimeEntities.PINK_SLIME.get()};
        for (int i = 0; i < kinds.length; i++) {
            @SuppressWarnings("unchecked")
            net.minecraft.world.entity.EntityType<BaseSlimeEntity> type = (net.minecraft.world.entity.EntityType<BaseSlimeEntity>) kinds[i];
            BaseSlimeEntity s = type.create(level, EntitySpawnReason.COMMAND);
            if (s != null) {
                double a = i * Math.PI * 2 / kinds.length;
                s.setPos(0.5 + Math.cos(a) * 1.8, groundY, 0.5 + Math.sin(a) * 1.8);
                level.addFreshEntity(s);
            }
        }
        sceneBuilt = true;
    }

    // 雙膠囊 Plort 收集器裝在圍欄外：五種任意形狀的圍欄各自自動安裝（MCSLIME_CAPTURE_STAGE=review_mount）
    private static final int MOUNT_OZ = -70;
    private static final java.util.List<double[]> MOUNT_SHOTS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final java.util.List<double[]> FEEDER_SHOTS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final java.util.List<com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone> MOUNT_ZONES = new java.util.concurrent.CopyOnWriteArrayList<>();

    private static void setupStudioMount(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        var cmd = server.getCommands();
        var src = server.createCommandSourceStack().withSuppressedOutput();
        for (int x0 = -24; x0 < 72; x0 += 24) {   // flat sand pad, nothing standing on it
            cmd.performPrefixedCommand(src, "fill " + x0 + " " + (groundY - 1) + " " + (MOUNT_OZ - 14) + " " + (x0 + 23) + " " + (groundY - 1) + " " + (MOUNT_OZ + 14) + " minecraft:sand");
            cmd.performPrefixedCommand(src, "fill " + x0 + " " + groundY + " " + (MOUNT_OZ - 14) + " " + (x0 + 23) + " " + (groundY + 8) + " " + (MOUNT_OZ + 14) + " minecraft:air");
        }
        var data = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level);
        for (var z : java.util.List.copyOf(data.getZones())) data.removeZone(z.id());
        java.util.function.BiFunction<Double, Double, com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D> V =
                (x, z) -> new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(x, MOUNT_OZ + z);
        java.util.List<com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone> zones = java.util.List.of(
                // L shape (concave), off-grid vertices
                com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(-14.3, -4.6), V.apply(-5.8, -4.2),
                        V.apply(-6.1, -0.2), V.apply(-10.2, 0.1), V.apply(-9.9, 4.7), V.apply(-14.1, 4.4)), groundY, 1, false, false, false),
                // triangle
                com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(1.0, -4.0), V.apply(8.2, -2.6),
                        V.apply(3.6, 4.6)), groundY, 1, false, false, false),
                // diamond (all edges diagonal)
                com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(18.0, -4.5), V.apply(22.5, 0.0),
                        V.apply(18.0, 4.5), V.apply(13.5, 0.0)), groundY, 1, false, false, false),
                com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.circle(34.5, MOUNT_OZ + 0.5, 4.0, groundY, 1, false, false, false),
                // star (concave)
                com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(51.0, -5.5), V.apply(52.6, -1.4),
                        V.apply(57.0, -1.2), V.apply(53.7, 1.6), V.apply(55.2, 5.6), V.apply(51.0, 3.0), V.apply(46.8, 5.6),
                        V.apply(48.3, 1.6), V.apply(45.0, -1.2), V.apply(49.4, -1.4)), groundY, 1, false, false, false));
        net.minecraft.world.item.Item[] plorts = {com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get(), com.pryuan.mcslime.registry.McSlimeItems.HONEY_PLORT.get(),
                com.pryuan.mcslime.registry.McSlimeItems.TABBY_PLORT.get(), com.pryuan.mcslime.registry.McSlimeItems.PHOSPHOR_PLORT.get()};
        int[] tiers = {1, 2, 3, 2, 1};
        MOUNT_SHOTS.clear();
        FEEDER_SHOTS.clear();
        MOUNT_ZONES.clear();
        for (int i = 0; i < zones.size(); i++) {
            var zone = zones.get(i);
            data.addZone(zone);
            var kind = com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR;
            boolean ok = com.pryuan.mcslime.ranch.CorralDevices.place(level, zone, kind);
            if (i == 0) com.pryuan.mcslime.ranch.CorralDevices.place(level, zone, kind);   // a second collector on another corner
            java.util.List<double[]> outline = new java.util.ArrayList<>();
            for (var v : com.pryuan.mcslime.ranch.CorralZoneSavedData.postPoints(zone)) outline.add(new double[]{v.x(), v.z()});
            var all = com.pryuan.mcslime.ranch.CorralDevices.findAll(level, zone, kind);
            if (all.isEmpty()) {
                McSlimeMod.LOGGER.info("[MountCheck] corral {} placed={} but no collector found", i, ok);
            }
            for (BlockPos base : all) {
                for (int k = 1; k < tiers[i]; k++) com.pryuan.mcslime.ranch.CorralDevices.upgrade(level, zone, base);
                if (i != 0 && i != 4 && level.getBlockEntity(base) instanceof com.pryuan.mcslime.block.DynamicZoneBlockEntity be) {
                    for (int k = 0; k < 2; k++) be.setItem(k, new net.minecraft.world.item.ItemStack(plorts[k + (i % 2) * 2], 3 + 7 * k));
                    be.syncToClients();
                }
                var bst = level.getBlockState(base);
                var facing = bst.getValue(com.pryuan.mcslime.block.DynamicZoneBlock.FACING);
                boolean twin = bst.getValue(com.pryuan.mcslime.block.DynamicZoneBlock.TWIN);
                var shape = twin ? com.pryuan.mcslime.ranch.CorralMount.Shape.STRAIGHT : com.pryuan.mcslime.ranch.CorralMount.Shape.CORNER;
                boolean clear = com.pryuan.mcslime.ranch.CorralMount.footprintClear(outline.toArray(new double[0][]),
                        base.getX(), base.getZ(), facing.getStepX(), facing.getStepZ(), shape);
                McSlimeMod.LOGGER.info("[MountCheck] corral {} collector at {} facing {} {} tier {} outsideFence={}", i, base, facing,
                        twin ? "side-by-side" : "corner", tiers[i], clear);
                MOUNT_SHOTS.add(new double[]{base.getX() + 0.5, base.getY(), base.getZ() + 0.5, facing.getStepX(), facing.getStepZ(), twin ? 0 : 1});
                // vac aim: from 3 blocks out, at each capsule's porthole, then at empty air
                double fx = facing.getStepX(), fz = facing.getStepZ(), rx = fz, rz = -fx;
                double[][] aims = twin
                        ? new double[][]{{-0.56, 0.1, 1, 0}, {0.56, 0.1, 1, 0}, {2.2, 0.1, 1, 0}}
                        : new double[][]{{0.0, 0.19, 1, 0}, {1.19, -1.0, 0, 1}, {-1.6, 0.1, 1, 0}};   // u, w, then the view direction (d, r)
                for (double[] aim : aims) {
                    double ox = fx * aim[2] + rx * aim[3], oz = fz * aim[2] + rz * aim[3];
                    net.minecraft.world.phys.Vec3 target = new net.minecraft.world.phys.Vec3(base.getX() + 0.5 + rx * aim[0] + fx * aim[1], base.getY() + 0.6,
                            base.getZ() + 0.5 + rz * aim[0] + fz * aim[1]);
                    net.minecraft.world.phys.Vec3 eye = target.add(ox * 3.0, 1.0, oz * 3.0);
                    var hit = com.pryuan.mcslime.item.VacpackItem.twinCollectorOnRay(level, eye, eye.add(target.subtract(eye).scale(2.0)));
                    McSlimeMod.LOGGER.info("[MountCheck] corral {} vac aim u {} w {} -> {}", i, aim[0], aim[1],
                            hit == null ? "nothing" : hit.device().getBlockPos() + " capsule " + hit.capsule());
                }
            }
            if (i == 0) {   // 4 plort types dropped into the corral: 2 collectors, 2 types each
                for (int k = 0; k < 4; k++) {
                    var drop = new net.minecraft.world.entity.item.ItemEntity(level, -12.0 + (k % 2) * 1.2, groundY + 0.5, MOUNT_OZ - 2.5 + (k / 2) * 1.2,
                            new net.minecraft.world.item.ItemStack(plorts[k], 4 + k));
                    drop.setDeltaMovement(0, 0, 0);
                    level.addFreshEntity(drop);
                }
            }
            // the SR2-style Auto-Feeder on the same corral (Lv.2: launches one carrot every 120 ticks over the fence)
            var fk = com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER;
            com.pryuan.mcslime.ranch.CorralDevices.place(level, zone, fk);
            BlockPos fb = com.pryuan.mcslime.ranch.CorralDevices.find(level, zone, fk);
            if (fb != null) {
                com.pryuan.mcslime.ranch.CorralDevices.upgrade(level, zone, fb);
                if (level.getBlockEntity(fb) instanceof com.pryuan.mcslime.block.DynamicZoneBlockEntity fbe) {
                    if (i != 4) fbe.insertFood(new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.SLIME_CARROT.get(), 12));
                }
                var ff = level.getBlockState(fb).getValue(com.pryuan.mcslime.block.DynamicZoneBlock.FACING);
                double[] fo = com.pryuan.mcslime.block.DynamicZoneBlock.outward(level.getBlockState(fb));
                boolean fdiag = level.getBlockState(fb).getValue(com.pryuan.mcslime.block.DynamicZoneBlock.DIAG);
                boolean fclear = com.pryuan.mcslime.ranch.CorralMount.footprintClear(outline.toArray(new double[0][]),
                        fb.getX(), fb.getZ(), (int) Math.signum(Math.round(fo[0] * 2)), (int) Math.signum(Math.round(fo[1] * 2)),
                        fdiag ? com.pryuan.mcslime.ranch.CorralMount.Shape.DIAG : com.pryuan.mcslime.ranch.CorralMount.Shape.STRAIGHT);
                McSlimeMod.LOGGER.info("[MountCheck] corral {} feeder at {} facing {} diag={} outsideFence={}", i, fb, ff, fdiag, fclear);
                FEEDER_SHOTS.add(new double[]{fb.getX() + 0.5, fb.getY(), fb.getZ() + 0.5, fo[0], fo[1]});
            } else {
                McSlimeMod.LOGGER.info("[MountCheck] corral {} feeder NOT placed", i);
            }
            // the SR2-style Music Box on the same corral
            var mk = com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX;
            com.pryuan.mcslime.ranch.CorralDevices.place(level, zone, mk);
            BlockPos mb = com.pryuan.mcslime.ranch.CorralDevices.find(level, zone, mk);
            if (mb != null) {
                for (int k = 1; k < tiers[i]; k++) com.pryuan.mcslime.ranch.CorralDevices.upgrade(level, zone, mb);
                var mf = level.getBlockState(mb).getValue(com.pryuan.mcslime.block.DynamicZoneBlock.FACING);
                double[] mo = com.pryuan.mcslime.block.DynamicZoneBlock.outward(level.getBlockState(mb));
                boolean mdiag = level.getBlockState(mb).getValue(com.pryuan.mcslime.block.DynamicZoneBlock.DIAG);
                boolean mclear = com.pryuan.mcslime.ranch.CorralMount.footprintClear(outline.toArray(new double[0][]),
                        mb.getX(), mb.getZ(), (int) Math.signum(Math.round(mo[0] * 2)), (int) Math.signum(Math.round(mo[1] * 2)),
                        mdiag ? com.pryuan.mcslime.ranch.CorralMount.Shape.DIAG : com.pryuan.mcslime.ranch.CorralMount.Shape.STRAIGHT);
                McSlimeMod.LOGGER.info("[MountCheck] corral {} music box at {} facing {} diag={} tier {} outsideFence={}", i, mb, mf, mdiag, tiers[i], mclear);
                FEEDER_SHOTS.add(new double[]{mb.getX() + 0.5, mb.getY(), mb.getZ() + 0.5, mo[0], mo[1]});
            } else {
                McSlimeMod.LOGGER.info("[MountCheck] corral {} music box NOT placed", i);
            }
            MOUNT_ZONES.add(zone);
        }
        // high-angle views of corner collectors (flag 2): the L hugging the corner post is clearest from above
        java.util.List<double[]> high = new java.util.ArrayList<>();
        for (double[] sh : MOUNT_SHOTS) if (sh[5] > 0.5 && high.size() < 3) high.add(new double[]{sh[0], sh[1], sh[2], sh[3], sh[4], 2});
        MOUNT_SHOTS.addAll(high);
        com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(level);
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        sceneBuilt = true;
    }

    // 花園設施：三座 9×9 花園，灑水器 Lv1／Lv2／Lv3 裝在東北角（MCSLIME_CAPTURE_STAGE=review_garden）
    private static final int GARDEN_OZ = -110;
    private static final java.util.List<double[]> GARDEN_SHOTS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final java.util.List<double[]> DOME_SHOTS = new java.util.concurrent.CopyOnWriteArrayList<>();

    private static void setupStudioGarden(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        var cmd = server.getCommands();
        var src = server.createCommandSourceStack().withSuppressedOutput();
        cmd.performPrefixedCommand(src, "fill -12 " + (groundY - 1) + " " + (GARDEN_OZ - 12) + " 44 " + (groundY - 1) + " " + (GARDEN_OZ + 12) + " minecraft:grass_block");
        cmd.performPrefixedCommand(src, "fill -12 " + groundY + " " + (GARDEN_OZ - 12) + " 44 " + (groundY + 8) + " " + (GARDEN_OZ + 12) + " minecraft:air");
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        GARDEN_SHOTS.clear();
        DOME_SHOTS.clear();
        HARV_SHOTS.clear();
        for (int i = 0; i < 3; i++) {
            BlockPos center = new BlockPos(i * 16, groundY - 1, GARDEN_OZ);
            player.teleportTo(center.getX() - 9.0, groundY, center.getZ() - 9.0);   // dome goes on the north-west corner
            com.pryuan.mcslime.item.RanchZoningToolItem.buildGarden(level, player, center);
            var rec = com.pryuan.mcslime.ranch.GardenPlotSavedData.get(level).findContaining(center.above());
            if (rec == null) { McSlimeMod.LOGGER.info("[GardenCheck] garden {} not built", i); continue; }
            BlockPos dp = rec.domePos();
            var df = level.getBlockState(dp).getValue(com.pryuan.mcslime.block.GardenDomeBlock.FACING);
            if (i > 0 && level.getBlockEntity(dp) instanceof com.pryuan.mcslime.block.GardenDomeBlockEntity dbe) {
                dbe.updateDisplay(new net.minecraft.world.item.ItemStack(i == 1 ? net.minecraft.world.item.Items.CARROT
                        : com.pryuan.mcslime.registry.McSlimeItems.SLIME_CARROT.get()), i == 1 ? 16 : 49, 49);
            }
            McSlimeMod.LOGGER.info("[GardenCheck] garden {} dome at {} facing {}", i, dp, df);
            DOME_SHOTS.add(new double[]{dp.getX() + 0.5, dp.getY(), dp.getZ() + 0.5, df.getStepX(), df.getStepZ()});
            var sk = com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.SPRINKLER;
            com.pryuan.mcslime.ranch.GardenDevices.place(level, rec, sk);
            BlockPos sp = com.pryuan.mcslime.ranch.GardenDevices.find(level, center, sk);
            if (sp == null) { McSlimeMod.LOGGER.info("[GardenCheck] garden {} sprinkler NOT placed", i); continue; }
            for (int k = 0; k < i; k++) com.pryuan.mcslime.ranch.GardenDevices.upgrade(level, sp, sk);
            var f = level.getBlockState(sp).getValue(com.pryuan.mcslime.block.DynamicZoneBlock.FACING);
            McSlimeMod.LOGGER.info("[GardenCheck] garden {} sprinkler at {} facing {} state {}", i, sp, f, level.getBlockState(sp));
            // carrots on the soil so the spray has something to water
            for (int dx = -3; dx <= 3; dx += 2) for (int dz = -3; dz <= 3; dz += 2)
                cmd.performPrefixedCommand(src, "setblock " + (center.getX() + dx) + " " + (center.getY() + 1) + " " + (center.getZ() + dz) + " minecraft:carrots[age=5]");
            GARDEN_SHOTS.add(new double[]{sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, center.getX() + 0.5, center.getZ() + 0.5});
            boolean scare = "review_scarecrow".equals(CAPTURE_STAGE);
            if ("review_harvester".equals(CAPTURE_STAGE) || scare) {   // a harvester / scarecrow too (Lv1 in garden 0, Lv2 after)
                var hk = scare ? com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.SCARECROW
                        : com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.HARVESTER;
                com.pryuan.mcslime.ranch.GardenDevices.place(level, rec, hk);
                BlockPos hp = com.pryuan.mcslime.ranch.GardenDevices.find(level, center, hk);
                if (hp == null) { McSlimeMod.LOGGER.info("[GardenCheck] garden {} harvester NOT placed", i); continue; }
                if (i > 0) com.pryuan.mcslime.ranch.GardenDevices.upgrade(level, hp, hk);
                var hf = level.getBlockState(hp).getValue(com.pryuan.mcslime.block.DynamicZoneBlock.FACING);
                McSlimeMod.LOGGER.info("[GardenCheck] garden {} harvester at {} facing {} state {}", i, hp, hf, level.getBlockState(hp));
                if (i < 2 && !scare) {
                    for (int k = 0; k < 3 + i * 9; k++) {
                        var drop = new net.minecraft.world.entity.item.ItemEntity(level, center.getX() + 0.5 + (k % 5) - 2, center.getY() + 1.2,
                                center.getZ() + 0.5 + (k / 5) - 1, new net.minecraft.world.item.ItemStack(i == 0
                                ? com.pryuan.mcslime.registry.McSlimeItems.SLIME_CARROT.get() : switch (k % 4) {
                                    case 0 -> com.pryuan.mcslime.registry.McSlimeItems.POGOFRUIT.get();
                                    case 1 -> com.pryuan.mcslime.registry.McSlimeItems.CUBERRY.get();
                                    case 2 -> com.pryuan.mcslime.registry.McSlimeItems.MINT_MANGO.get();
                                    default -> com.pryuan.mcslime.registry.McSlimeItems.SLIME_CARROT.get();
                                }, i == 0 ? 1 : 1 + k));
                        level.addFreshEntity(drop);
                    }
                }
                HARV_SHOTS.add(new double[]{hp.getX() + 0.5, hp.getY(), hp.getZ() + 0.5, hf.getStepX(), hf.getStepZ()});
            }
        }
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        sceneBuilt = true;
    }

    // 果樹樹形（MCSLIME_CAPTURE_STAGE=fruit_trees）：七種果樹排一排（每棵各拍一張近景），再蓋四座相鄰的花園各種一棵，
    // 看樹冠伸出營養土多少。[TreeCheck] 記下每座花園伸出土外的葉子數。
    private static final int FT_OZ = -150;
    private static final java.util.List<double[]> FT_SHOTS = new java.util.concurrent.CopyOnWriteArrayList<>();

    private static void setupFruitTrees(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        var cmd = server.getCommands();
        var src = server.createCommandSourceStack().withSuppressedOutput();
        cmd.performPrefixedCommand(src, "fill -12 " + (groundY - 1) + " " + (FT_OZ - 18) + " 64 " + (groundY - 1) + " " + (GARDEN_OZ + 14) + " minecraft:grass_block");
        cmd.performPrefixedCommand(src, "fill -12 " + groundY + " " + (FT_OZ - 18) + " 64 " + (groundY + 12) + " " + (GARDEN_OZ + 14) + " minecraft:air");
        com.pryuan.mcslime.block.FruitTreeSaplingBlock[] saps = {
                com.pryuan.mcslime.registry.McSlimeBlocks.POGOFRUIT_SAPLING.get(), com.pryuan.mcslime.registry.McSlimeBlocks.MINT_MANGO_SAPLING.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.CUBERRY_SAPLING.get(), com.pryuan.mcslime.registry.McSlimeBlocks.PHASE_LEMON_SAPLING.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.POMEGRANITE_SAPLING.get(), com.pryuan.mcslime.registry.McSlimeBlocks.PRICKLE_PEAR_SAPLING.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.POLARICHERRY_SAPLING.get()};
        FT_SHOTS.clear();
        if ("fruit_roots".equals(CAPTURE_STAGE))   // each tree's own patch of grass, cleared above (a fill of the whole row is too big)
            for (int i = 0; i < saps.length; i++) for (int row = -1; row <= 1; row++)
                for (int dx = -4; dx <= 4; dx++) for (int dz = -5; dz <= 5; dz++) for (int dy = -2; dy <= 9; dy++)
                    level.setBlock(new BlockPos(i * 8 + dx, groundY + dy, FT_OZ + row * 12 + dz),
                            dy < 0 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        for (int i = 0; i < saps.length; i++) {   // the row, 8 apart
            BlockPos p = new BlockPos(i * 8, groundY, FT_OZ);
            saps[i].growTree(level, p, "fruit_roots".equals(CAPTURE_STAGE) ? net.minecraft.util.RandomSource.create(i) : level.getRandom());
            FT_SHOTS.add(new double[]{p.getX() + 0.5, p.getY(), p.getZ() + 0.5});
            if ("fruit_roots".equals(CAPTURE_STAGE)) {
                // the same tree 12 further north, its roots set back to plain lying logs (as they were before the fix)
                BlockPos q = p.north(12);
                saps[i].growTree(level, q, net.minecraft.util.RandomSource.create(i));
                for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    var st = level.getBlockState(q.relative(d));
                    if (st.hasProperty(com.pryuan.mcslime.block.FruitTreeLogBlock.ROOT))
                        level.setBlock(q.relative(d), st.setValue(com.pryuan.mcslime.block.FruitTreeLogBlock.ROOT, com.pryuan.mcslime.block.FruitTreeLogBlock.Root.NONE), 2);
                }
                // and one more of each where the ground dips away round the trunk (roots must still reach the ground)
                BlockPos w = p.south(12);
                for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    level.setBlock(w.below().relative(d), Blocks.AIR.defaultBlockState(), 2);
                    level.setBlock(w.below().relative(d).relative(d), Blocks.AIR.defaultBlockState(), 2);
                }
                saps[i].growTree(level, w, net.minecraft.util.RandomSource.create(i));
            }
        }
        // four gardens side by side (beds 1 apart), one tree each in the middle of its bed
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        for (int i = 0; i < 4; i++) {
            BlockPos center = new BlockPos(i * 10, groundY - 1, GARDEN_OZ);
            player.teleportTo(center.getX() - 9.0, groundY, center.getZ() - 9.0);
            com.pryuan.mcslime.item.RanchZoningToolItem.buildGarden(level, player, center);
            BlockPos sap = center.above();
            level.setBlock(sap, saps[i].defaultBlockState(), 3);
            saps[i].growTree(level, sap, level.getRandom());
            int out = 0, leaves = 0;
            for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) for (int dy = 0; dy <= 8; dy++) {
                BlockPos q = sap.offset(dx, dy, dz);
                if (!(level.getBlockState(q).getBlock() instanceof com.pryuan.mcslime.block.FruitingLeavesBlock)) continue;
                leaves++;
                if (!(level.getBlockState(new BlockPos(q.getX(), center.getY(), q.getZ())).getBlock() instanceof com.pryuan.mcslime.block.NutrientSoilBlock)) out++;
            }
            McSlimeMod.LOGGER.info("[TreeCheck] garden {} {}: {} leaves, {} past the soil, trunk {}", i, saps[i], leaves, out, level.getBlockState(sap));
        }
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        sceneBuilt = true;
    }

    private static void ftAim(IntegratedServer server, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        setCamera(server, x, y, z, yaw, pitch);
    }

    /** Each tree's foot from low and angled: before (12 north, plain logs), after, after on dipping ground (12 south). */
    private static void tickStageFruitRoots(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) setTime(server, 6000);
        if (t < 20) return;
        int k = (t - 20) / 30, at = (t - 20) % 30, n = FT_SHOTS.size();
        String[] kinds = {"before", "after", "dip"};
        if (k < n * 3) {
            double[] s = FT_SHOTS.get(k / 3);
            double z = s[2] + (k % 3 == 0 ? -12 : k % 3 == 2 ? 12 : 0);
            if (at == 0) ftAim(server, s[0] + 3.6, s[1] + 3.0, z + 5.6, s[0], s[1] + 0.6, z);
            if (at == 26) grab(mc, String.format("fruit_roots_%d_%s.png", k / 3 + 1, kinds[k % 3]));
        } else if (k < n * 3 + 24) {
            // flicker check (user 2026-12-18 「不要讓方塊會有閃爍的問題」): Pogofruit and Prickle Pear, round each in 6 steps,
            // close (2.6 out) and 8 out, two frames at each stop
            int j = k - n * 3, tree = j < 12 ? 0 : 5, step = j % 6;
            boolean near = (j % 12) < 6;
            double[] s = FT_SHOTS.get(tree);
            // (under the crown when close; off the row's line when far, where the next trees stand 8 apart)
            double ang = Math.toRadians(new int[]{0, 35, 145, 180, 215, 325}[step]), r = near ? 1.9 : 8.0;
            if (at == 0) ftAim(server, s[0] + Math.sin(ang) * r, s[1] + (near ? 1.15 - 1.62 : 3.2), s[2] + Math.cos(ang) * r,   // (the camera is at the eye, 1.62 over the feet)
                    s[0] + Math.sin(ang) * (near ? 0.3 : 0), s[1] + (near ? -0.3 : 0.2), s[2] + Math.cos(ang) * (near ? 0.3 : 0));
            if (at == 22 || at == 25) grab(mc, String.format("fruit_roots_flicker_%s_%s_%03d_%c.png", tree == 0 ? "pogo" : "pear",
                    near ? "near" : "far8", new int[]{0, 35, 145, 180, 215, 325}[step], at == 22 ? 'a' : 'b'));
        } else if (k < n * 3 + 24 + n * 2) {
            // fruit close-ups (user 2026-12-18 「那個薄荷果實沒有連到樹葉」): eye level with the crown's underside, from the
            // south-east and the north-west, to see where each fruit joins the leaves
            int j = k - n * 3 - 24;
            double[] s = FT_SHOTS.get(j / 2);
            double sx = j % 2 == 0 ? 2.6 : -2.6, sz = j % 2 == 0 ? 3.0 : -3.0;
            if (at == 0) ftAim(server, s[0] + sx, s[1] + 2.5 - 1.62, s[2] + sz, s[0], s[1] + 2.9, s[2]);
            if (at == 26) grab(mc, String.format("fruit_roots_fruit_%d_%s.png", j / 2 + 1, j % 2 == 0 ? "se" : "nw"));
        } else if (k == n * 3 + 24 + n * 2 && at == 0) mc.stop();
    }

    private static void tickStageFruitTrees(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) setTime(server, 6000);
        int k = (t - 20) / 40, at = (t - 20) % 40;
        if (t < 20) return;
        int n = FT_SHOTS.size();
        if (k < n) {   // each tree: eye level from the south-east, 8 out
            double[] s = FT_SHOTS.get(k);
            if (at == 0) ftAim(server, s[0] + 4.5, s[1] + 2.2, s[2] + 7.5, s[0], s[1] + 3.0, s[2]);
            if (at == 36) grab(mc, String.format("fruit_trees_%02d.png", k + 1));
        } else if (k == n) {
            if (at == 0) ftAim(server, 24.5, groundY + 7, FT_OZ + 22, 24.5, groundY + 2, FT_OZ);
            if (at == 36) grab(mc, "fruit_trees_row.png");
        } else if (k == n + 1) {
            if (at == 0) ftAim(server, 15.5, groundY + 20, GARDEN_OZ + 20, 15.5, groundY, GARDEN_OZ);
            if (at == 36) grab(mc, "fruit_trees_gardens_top.png");
        } else if (k == n + 2) {
            if (at == 0) ftAim(server, 15.5, groundY + 3, GARDEN_OZ + 15, 15.5, groundY + 3, GARDEN_OZ);
            if (at == 36) grab(mc, "fruit_trees_gardens_eye.png");
        } else if (k == n + 3 && at == 0) mc.stop();
    }

    // 採收機（MCSLIME_CAPTURE_STAGE=review_harvester）：每座花園一台（0＝Lv1、1/2＝Lv2），先從外面看螢幕，再從花園裡看吸入口
    private static final java.util.List<double[]> HARV_SHOTS = new java.util.concurrent.CopyOnWriteArrayList<>();

    private static void tickStageHarvester(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 16.5, groundY + 18, GARDEN_OZ + 22, 180.0F, 35.0F);
        } else if (t == 90) {
            grab(mc, "review_scarecrow".equals(CAPTURE_STAGE) ? "scarecrow_overview.png" : "harvester_overview.png");
        } else if (t >= 94 && (t - 94) / 30 < HARV_SHOTS.size() * 2 + 1) {
            int i = (t - 94) / 30;
            boolean night = i == HARV_SHOTS.size() * 2;
            double[] s = HARV_SHOTS.get(night ? 1 : i / 2);
            if ((t - 94) % 30 == 0) {
                // i even: outside, the screen (FACING); i odd: inside the garden, the mouth; last: night, the mouth
                double fx = s[3], fz = s[4], side = i % 2 == 0 ? 0.7 : -0.7;
                boolean scare = "review_scarecrow".equals(CAPTURE_STAGE);
                double d = i % 2 == 0 && !night || night && scare ? 1.9 : -1.9;
                double cx = s[0] + fx * d + (-fz) * side, cz = s[2] + fz * d + fx * side;
                if (night) setTime(server, 18000);
                lookAt(server, cx, s[1] + (scare ? 1.25 : 0.95), cz, s[0], s[1] + (scare ? 0.85 : 0.5), s[2]);
            } else if ((t - 94) % 30 == 26) {
                String pre = "review_scarecrow".equals(CAPTURE_STAGE) ? "scarecrow_" : "harvester_";
                grab(mc, night ? pre + "night.png" : pre + i + ".png");
            }
        } else if (t == 94 + 30 * (HARV_SHOTS.size() * 2 + 1) + 4) {
            mc.stop();
        }
    }

    private static void tickStageGarden(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 16.5, groundY + 18, GARDEN_OZ + 22, 180.0F, 35.0F);
        } else if (t == 60) {
            grab(mc, "garden_overview.png");
        } else if (t >= 64 && (t - 64) / 30 < GARDEN_SHOTS.size() * 2) {
            int i = (t - 64) / 30;
            double[] s = GARDEN_SHOTS.get(i / 2);
            if ((t - 64) % 30 == 0) {
                // the corner device from outside the garden (i even), then from inside looking out at it (i odd)
                double ox = s[0] - s[3], oz = s[2] - s[4];
                double len = Math.hypot(ox, oz);
                ox /= len; oz /= len;
                double d = i % 2 == 0 ? 3.2 : -3.6;
                double cx = s[0] + ox * d + (-oz) * 0.9, cz = s[2] + oz * d + ox * 0.9;
                double cy = s[1] + (i % 2 == 0 ? 1.6 : 1.9);
                float yaw = (float) Math.toDegrees(Math.atan2(-(s[0] - cx), s[2] - cz));
                float pitch = (float) Math.toDegrees(Math.atan2(cy - (s[1] + 0.4), Math.hypot(s[0] - cx, s[2] - cz)));
                setCamera(server, cx, cy, cz, yaw, pitch);
            } else if ((t - 64) % 30 == 26) {
                grab(mc, "garden_sprinkler_" + i + ".png");
            }
        } else if (t == 64 + 30 * GARDEN_SHOTS.size() * 2 && !GARDEN_SHOTS.isEmpty()) {
            // spray frames: the Lv3 sprinkler (three nozzles) from above and outside its corner
            double[] s = GARDEN_SHOTS.get(GARDEN_SHOTS.size() - 1);
            double ox = s[0] - s[3], oz = s[2] - s[4];
            double len = Math.hypot(ox, oz);
            double cx = s[0] + ox / len * 4.0, cz = s[2] + oz / len * 4.0, cy = s[1] + 3.2;
            setCamera(server, cx, cy, cz, (float) Math.toDegrees(Math.atan2(-(s[3] - cx), s[4] - cz)),
                    (float) Math.toDegrees(Math.atan2(cy - s[1], Math.hypot(s[3] - cx, s[4] - cz))));
        } else if (t > 64 + 30 * GARDEN_SHOTS.size() * 2 + 20 && t <= 64 + 30 * GARDEN_SHOTS.size() * 2 + 100
                && (t - 64) % 5 == 0) {
            grab(mc, "garden_spray_" + (t - 64 - 30 * GARDEN_SHOTS.size() * 2) + ".png");
        } else if (t >= 64 + 30 * GARDEN_SHOTS.size() * 2 + 110
                && (t - 174 - 30 * GARDEN_SHOTS.size() * 2) / 30 < DOME_SHOTS.size() * 2) {
            int i = (t - 174 - 30 * GARDEN_SHOTS.size() * 2) / 30;
            double[] s = DOME_SHOTS.get(i / 2);
            if ((t - 174 - 30 * GARDEN_SHOTS.size() * 2) % 30 == 0) {
                // the dome from the front (i even: close, eye level; i odd: further back and to the side)
                double fx = s[3], fz = s[4];
                double d = i % 2 == 0 ? 1.9 : 3.4, side = i % 2 == 0 ? 0.0 : 1.8;
                double cx = s[0] + fx * d + (-fz) * side, cz = s[2] + fz * d + fx * side;
                double eye = 1.62;   // setCamera places the feet
                double cy = s[1] + (i % 2 == 0 ? 0.75 : 1.6) - eye;
                double ly = s[1] + 0.7 - eye;
                setCamera(server, cx, cy, cz, (float) Math.toDegrees(Math.atan2(-(s[0] - cx), s[2] - cz)),
                        (float) Math.toDegrees(Math.atan2(cy - ly, Math.hypot(s[0] - cx, s[2] - cz))));
            } else if ((t - 174 - 30 * GARDEN_SHOTS.size() * 2) % 30 == 26) {
                grab(mc, "garden_dome_" + i + ".png");
            }
        } else if (t == 64 + 30 * GARDEN_SHOTS.size() * 2 + 120 + 30 * DOME_SHOTS.size() * 2 && !DOME_SHOTS.isEmpty()) {
            // close front view of the first dome's blinking slime-eye LEDs (ranch_led_eye.png: a 31-tick cycle)
            double[] s = DOME_SHOTS.get(0);
            double cx = s[0] + s[3] * 1.5, cz = s[2] + s[4] * 1.5, cy = s[1] + 1.2 - 1.62;
            setCamera(server, cx, cy, cz, (float) Math.toDegrees(Math.atan2(-(s[0] - cx), s[2] - cz)), 0.0F);
        } else if (t >= 64 + 30 * GARDEN_SHOTS.size() * 2 + 120 + 30 * DOME_SHOTS.size() * 2 + 20
                && t < 64 + 30 * GARDEN_SHOTS.size() * 2 + 120 + 30 * DOME_SHOTS.size() * 2 + 52) {
            int k = t - (64 + 30 * GARDEN_SHOTS.size() * 2 + 120 + 30 * DOME_SHOTS.size() * 2 + 20);
            grab(mc, "garden_blink_" + (k < 10 ? "0" : "") + k + ".png");   // one frame per tick
        } else if (t == 64 + 30 * GARDEN_SHOTS.size() * 2 + 120 + 30 * DOME_SHOTS.size() * 2 + 60) {
            mc.stop();
        }
    }

    // 晶粉入口（SR2 市場那台，白殼藍帶同收集器）：兩台不同朝向＋一台在市場看板下面（MCSLIME_CAPTURE_STAGE=review_intake）
    private static final int INTAKE_OZ = -140;

    private static void setupStudioIntake(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        var cmd = server.getCommands();
        var src = server.createCommandSourceStack().withSuppressedOutput();
        cmd.performPrefixedCommand(src, "fill -8 " + (groundY - 1) + " " + (INTAKE_OZ - 8) + " 20 " + (groundY - 1) + " " + (INTAKE_OZ + 10) + " minecraft:grass_block");
        cmd.performPrefixedCommand(src, "fill -8 " + groundY + " " + (INTAKE_OZ - 8) + " 20 " + (groundY + 8) + " " + (INTAKE_OZ + 10) + " minecraft:air");
        var intake = com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_INTAKE.get().defaultBlockState();
        var F = com.pryuan.mcslime.block.PlortIntakeBlock.FACING;
        level.setBlock(new BlockPos(0, groundY, INTAKE_OZ), intake.setValue(F, net.minecraft.core.Direction.SOUTH), 3);
        level.setBlock(new BlockPos(4, groundY, INTAKE_OZ), intake.setValue(F, net.minecraft.core.Direction.EAST), 3);
        // like SR2's market: the intake in the middle under the price board
        String[] sp = {"pink", "honey", "crystal"};
        for (int i = 0; i < 3; i++) {
            int x = 9 + i;
            for (int y = 0; y <= 2; y++) level.setBlock(new BlockPos(x, groundY + y, INTAKE_OZ - 1), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            BlockPos bp = new BlockPos(x, groundY + 2, INTAKE_OZ);
            level.setBlock(bp, com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_MARKET_BOARD.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.PlortMarketBoardBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
            if (level.getBlockEntity(bp) instanceof com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity be) be.setDisplaySnapshot(sp[i], 2 + i * 4, 1);
        }
        level.setBlock(new BlockPos(10, groundY, INTAKE_OZ), intake.setValue(F, net.minecraft.core.Direction.SOUTH), 3);
        // SR2-style treasure pods (review_pod): one facing south on grass, one facing east among some rocks
        var pod = com.pryuan.mcslime.registry.McSlimeBlocks.TREASURE_POD.get().defaultBlockState();
        var PF = com.pryuan.mcslime.block.TreasurePodBlock.FACING;
        level.setBlock(new BlockPos(15, groundY, INTAKE_OZ), pod.setValue(PF, net.minecraft.core.Direction.SOUTH), 3);
        level.setBlock(new BlockPos(18, groundY, INTAKE_OZ - 2), pod.setValue(PF, net.minecraft.core.Direction.EAST), 3);
        level.setBlock(new BlockPos(18, groundY, INTAKE_OZ - 3), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(17, groundY, INTAKE_OZ - 3), Blocks.STONE.defaultBlockState(), 3);
        if ("review_silo".equals(CAPTURE_STAGE)) setupSilos(level);
        if ("review_refinery3d".equals(CAPTURE_STAGE)) setupRefinery3d(level);
        if ("review_market".equals(CAPTURE_STAGE)) setupMarket(level);
        if ("review_pond".equals(CAPTURE_STAGE)) setupPond(level);
        if ("review_coop".equals(CAPTURE_STAGE)) setupCoop(level);
        if ("review_roofs".equals(CAPTURE_STAGE)) setupRoofs(level);
        player.teleportTo(5.5, groundY, INTAKE_OZ + 6.5);
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        sceneBuilt = true;
    }

    /** Camera with its eye at (ex, ey, ez) looking at (lx, ly, lz). setCamera places the feet (eye = feet + 1.62). */
    private static void lookAt(IntegratedServer server, double ex, double ey, double ez, double lx, double ly, double lz) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(lx - ex), lz - ez));
        float pitch = (float) Math.toDegrees(Math.atan2(ey - ly, Math.hypot(lx - ex, lz - ez)));
        setCamera(server, ex, ey - 1.62, ez, yaw, pitch);
    }

    private static void tickStageIntake(Minecraft mc, IntegratedServer server, int t) {
        double g = groundY, oz = INTAKE_OZ + 0.5;
        if (t == 18) {
            setTime(server, 6000);
            lookAt(server, 5.5, g + 4.0, oz + 7.5, 5.5, g + 0.6, oz);
        } else if (t == 50) {
            grab(mc, "intake_overview.png");
        } else if (t == 54) {
            lookAt(server, 0.5, g + 0.9, oz + 2.0, 0.5, g + 0.8, oz);      // front, eye level
        } else if (t == 84) {
            grab(mc, "intake_front.png");
        } else if (t == 88) {
            lookAt(server, 2.3, g + 1.9, oz + 2.2, 0.5, g + 0.7, oz);      // three-quarter from above
        } else if (t == 118) {
            grab(mc, "intake_threequarter.png");
        } else if (t == 122) {
            lookAt(server, 6.6, g + 1.3, oz + 1.4, 4.5, g + 0.8, oz);      // the one facing east
        } else if (t == 152) {
            grab(mc, "intake_east.png");
        } else if (t == 156) {
            lookAt(server, 10.5, g + 1.6, oz + 4.2, 10.5, g + 1.4, oz);    // under the market board
        } else if (t == 186) {
            grab(mc, "intake_market.png");
        } else if (t == 190) {
            setTime(server, 18000);
            lookAt(server, 0.5, g + 1.0, oz + 2.3, 0.5, g + 0.8, oz);
        } else if (t == 226) {
            grab(mc, "intake_night.png");
        } else if (t == 232) {
            mc.stop();
        }
    }

    // SR2 倉庫（2 格高塔＋側邊面板，MCSLIME_CAPTURE_STAGE=review_silo）：出口 1～4 個各一座朝南，放一些東西，選不同格子
    private static final int SILO_OZ = INTAKE_OZ - 8;

    private static void setupSilos(ServerLevel level) {
        int g = (int) groundY;
        var items = new net.minecraft.world.item.Item[]{com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get(),
                com.pryuan.mcslime.registry.McSlimeItems.POGOFRUIT.get(), com.pryuan.mcslime.registry.McSlimeItems.FIRE_PLORT.get(),
                com.pryuan.mcslime.registry.McSlimeItems.HONEY_PLORT.get(), com.pryuan.mcslime.registry.McSlimeItems.CRYSTAL_PLORT.get()};
        for (int n = 1; n <= 4; n++) {
            BlockPos sp = new BlockPos((n - 1) * 3, g, SILO_OZ);
            com.pryuan.mcslime.block.SiloBlock.placeWhole(level, sp, net.minecraft.core.Direction.SOUTH, n);
            if (level.getBlockEntity(sp) instanceof com.pryuan.mcslime.block.SiloBlockEntity be) {
                for (int s = 0; s < be.slotCount(); s += 2) be.insertInto(s, new net.minecraft.world.item.ItemStack(items[(s / 2 + n) % items.length], 7 + 13 * s));
                be.select(Math.min(be.slotCount() - 1, n));
            }
        }
        // the panel-button click maths: south silo, port 0 (south) top button and port 1 (west) middle button, and the upper half
        BlockPos sp = new BlockPos(9, g, SILO_OZ);
        net.minecraft.world.level.block.state.BlockState st = level.getBlockState(sp);
        var hit0 = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(9.5, g + 15.5 / 16.0, SILO_OZ + 1.0), net.minecraft.core.Direction.SOUTH, sp, false);
        var hit1 = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(9.0, g + 11.5 / 16.0, SILO_OZ + 0.5), net.minecraft.core.Direction.WEST, sp, false);
        var hit2 = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(9.5, g + 7.5 / 16.0, SILO_OZ + 1.0), net.minecraft.core.Direction.SOUTH, sp, false);
        var hitT = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(9.5, g + 1.2, SILO_OZ + 0.95), net.minecraft.core.Direction.SOUTH, sp.above(), false);
        McSlimeMod.LOGGER.info("[mcslime capture] silo click slots: port0 top={} (want 0) port1 middle={} (want 4) port0 bottom={} (want 2) upper tank={} (want -1) upperHalf={}",
                com.pryuan.mcslime.block.SiloBlock.clickedSlot(st, sp, hit0), com.pryuan.mcslime.block.SiloBlock.clickedSlot(st, sp, hit1),
                com.pryuan.mcslime.block.SiloBlock.clickedSlot(st, sp, hit2), com.pryuan.mcslime.block.SiloBlock.clickedSlot(level.getBlockState(sp.above()), sp.above(), hitT),
                level.getBlockState(sp.above()));
    }

    // SR2 精煉廠（3×3×3 多方塊成形後的球體，MCSLIME_CAPTURE_STAGE=review_refinery3d）：中心 (-4, g+1, INTAKE_OZ-4)，終端機朝南
    private static void setupRefinery3d(ServerLevel level) {
        BlockPos c = new BlockPos(-4, (int) groundY + 1, INTAKE_OZ - 4);
        BlockPos term = c.offset(0, 0, 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(c.offset(dx, -1, dz), com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY_BASE.get().defaultBlockState(), 3);
                if (dx == 0 && dz == 0) {
                    level.setBlock(c, Blocks.AIR.defaultBlockState(), 3);
                } else if (dx == 0 && dz == 1) {
                    level.setBlock(term, com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY.get().defaultBlockState()
                            .setValue(com.pryuan.mcslime.block.RefineryBlock.FACING, net.minecraft.core.Direction.SOUTH)
                            .setValue(com.pryuan.mcslime.block.RefineryBlock.FORMED, false), 3);
                } else {
                    level.setBlock(c.offset(dx, 0, dz), com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY_CASING.get().defaultBlockState(), 3);
                }
                if (Math.abs(dx) + Math.abs(dz) <= 1) {
                    level.setBlock(c.offset(dx, 1, dz), com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY_CASING.get().defaultBlockState(), 3);
                }
            }
        }
        com.pryuan.mcslime.block.RefineryBlock.formStructure(level, term, net.minecraft.core.Direction.SOUTH);
    }

    // 市場看板＋攤位價格牌（牧場白藍配色，MCSLIME_CAPTURE_STAGE=review_market）：收集口上方原本的 3×1 看板之外，
    // 再放一塊 3×2 看板（x -6～-4）、一塊單格看板（x 7）、一個價格牌（x 13），都朝南
    private static void setupMarket(ServerLevel level) {
        int g = (int) groundY;
        var board = com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_MARKET_BOARD.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.PlortMarketBoardBlock.FACING, net.minecraft.core.Direction.SOUTH);
        java.util.List<BlockPos> boards = new java.util.ArrayList<>();
        for (int x = -6; x <= -4; x++) for (int y = 0; y <= 1; y++) boards.add(new BlockPos(x, g + y, INTAKE_OZ));
        boards.add(new BlockPos(7, g, INTAKE_OZ));
        for (BlockPos p : boards) level.setBlock(p, board, 3);
        for (BlockPos p : boards) level.setBlock(p, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), 3);
        if (level.getBlockEntity(new BlockPos(7, g, INTAKE_OZ)) instanceof com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity be) be.setDisplaySnapshot("honey", 7, 1);
        BlockPos sign = new BlockPos(13, g, INTAKE_OZ);
        level.setBlock(sign, com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_PRICE_SIGN.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.PlortPriceSignBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
        if (level.getBlockEntity(sign) instanceof com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity be) be.setDisplaySnapshot("pink", 3, -1);
    }

    // SR2 池塘（MCSLIME_CAPTURE_STAGE=review_pond）：6×6 的池塘區塊，x -7～-1、z INTAKE_OZ-7～INTAKE_OZ-1
    private static void setupPond(ServerLevel level) {
        var V = (java.util.function.BiFunction<Double, Double, com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D>) com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D::new;
        double z0 = INTAKE_OZ - 7.0, z1 = INTAKE_OZ - 1.0;
        int g = (int) groundY;
        for (int x = -23; x <= 3; x++) for (int z = INTAKE_OZ - 11; z <= INTAKE_OZ + 3; z++) {   // 草地（SR2 池塘在草上），上方清空
            level.setBlock(new BlockPos(x, g - 2, z), Blocks.DIRT.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x, g - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            if (x < -11) for (int y = g; y <= g + 4; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        var pond = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(-7.0, z0), V.apply(-1.0, z0), V.apply(-1.0, z1), V.apply(-7.0, z1)),
                groundY, 1, false, false, false).withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.POND, true);
        com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level).addZone(pond);
        com.pryuan.mcslime.ranch.PondSpace.fill(level, pond);
        // 第二個池塘（x -19～-13）裝粉晶收集器：SR2 角落藍柱＋綠燈、綠色屏障（fandom_SR2PondPlortCollector.jpg）
        var pond2 = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(-19.0, z0), V.apply(-13.0, z0), V.apply(-13.0, z1), V.apply(-19.0, z1)),
                groundY, 1, false, false, false).withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.POND, true);
        com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level).addZone(pond2);
        com.pryuan.mcslime.ranch.PondSpace.fill(level, pond2);
        boolean placed = com.pryuan.mcslime.ranch.CorralDevices.place(level, pond2, com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR);
        McSlimeMod.LOGGER.info("[StageCapture] pond collector placed: {}", placed);
        com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(level);   // 客戶端要收到區塊才會畫石框、幫浦、睡蓮
    }

    // SR2 雞舍（MCSLIME_CAPTURE_STAGE=review_coop）：x -7～-1 全升級（春草、Vitamizer、Elder Collector），x -19～-13 預設
    private static void setupCoop(ServerLevel level) {
        var V = (java.util.function.BiFunction<Double, Double, com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D>) com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D::new;
        double z0 = INTAKE_OZ - 7.0, z1 = INTAKE_OZ - 1.0;
        int g = (int) groundY;
        for (int x = -23; x <= 3; x++) for (int z = INTAKE_OZ - 11; z <= INTAKE_OZ + 3; z++) {
            level.setBlock(new BlockPos(x, g - 2, z), Blocks.DIRT.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x, g - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            if (x < -11) for (int y = g; y <= g + 4; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        var full = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(-7.0, z0), V.apply(-1.0, z0), V.apply(-1.0, z1), V.apply(-7.0, z1)),
                        groundY, 1, false, false, false)
                .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.COOP, true)
                .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.SPRING_GRASS, true)
                .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.VITAMIZER, true)
                .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.ELDER_COLLECTOR, true)
                .withElderStored(2);
        var plain = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(-19.0, z0), V.apply(-13.0, z0), V.apply(-13.0, z1), V.apply(-19.0, z1)),
                groundY, 1, false, false, false).withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.COOP, true);
        var d = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level);
        d.addZone(full); d.addZone(plain);
        String[] vs = {com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN, com.pryuan.mcslime.entity.chicken.SRChickenEntity.ROOSTRO,
                com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN};
        for (int i = 0; i < vs.length; i++) {
            var ch = McSlimeEntities.getChickenType(vs[i]).create(level, EntitySpawnReason.COMMAND);
            if (ch == null) continue;
            ch.setVariant(vs[i]); ch.setNoAi(true);
            ch.setPos(-5.6 + i * 1.5, groundY, INTAKE_OZ - 2.6 - (i % 2) * 0.7); ch.setYRot(150.0F + i * 30); ch.setYBodyRot(150.0F + i * 30); ch.setYHeadRot(150.0F + i * 30);
            level.addFreshEntity(ch);
        }
        com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(level);
    }

    // SR2 roof upgrades (MCSLIME_CAPTURE_STAGE=review_roofs, GOAL G5): x -7..-1 air net, x -19..-13 solar shield
    private static void setupRoofs(ServerLevel level) {
        var V = (java.util.function.BiFunction<Double, Double, com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D>) com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D::new;
        double z0 = INTAKE_OZ - 7.0, z1 = INTAKE_OZ - 1.0;
        int g = (int) groundY;
        for (int x = -23; x <= 3; x++) for (int z = INTAKE_OZ - 11; z <= INTAKE_OZ + 3; z++) {
            level.setBlock(new BlockPos(x, g - 2, z), Blocks.DIRT.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x, g - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            if (x < -11) for (int y = g; y <= g + 4; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        var net = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(-7.0, z0), V.apply(-1.0, z0), V.apply(-1.0, z1), V.apply(-7.0, z1)),
                groundY, 1, false, true, false);
        var sun = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(-19.0, z0), V.apply(-13.0, z0), V.apply(-13.0, z1), V.apply(-19.0, z1)),
                groundY, 1, false, false, true);
        var d = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level);
        d.addZone(net); d.addZone(sun);
        // GOAL G4 gadgets in a row north of the solar corral, lenses facing north (the camera side)
        level.setBlock(new BlockPos(-18, g, INTAKE_OZ - 9), com.pryuan.mcslime.registry.McSlimeBlocks.TELEPORTER.get().defaultBlockState(), 3);
        level.setBlock(new BlockPos(-16, g, INTAKE_OZ - 9), com.pryuan.mcslime.registry.McSlimeBlocks.MARKET_LINK.get().defaultBlockState(), 3);
        level.setBlock(new BlockPos(-14, g, INTAKE_OZ - 9), com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY_LINK.get().defaultBlockState(), 3);
        com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(level);
    }

    private static void tickStageRoofs(Minecraft mc, IntegratedServer server, int t) {
        double g = groundY, cz = INTAKE_OZ - 4.0;
        if (t == 18) {
            setTime(server, 6000);
            lookAt(server, -4.0 + 5.0, g + 5.5, cz + 7.5, -4.0, g + 1.0, cz);      // air net, three-quarter from above
        } else if (t == 60) {
            grab(mc, "roof_airnet.png");
        } else if (t == 64) {
            lookAt(server, -4.0 + 1.0, g + 0.6, cz + 1.0, -4.0 + 0.2, g + 3.0, cz); // air net from inside, looking up
        } else if (t == 94) {
            grab(mc, "roof_airnet_up.png");
        } else if (t == 98) {
            lookAt(server, -16.0 + 5.0, g + 5.5, cz + 7.5, -16.0, g + 1.0, cz);    // solar shield
        } else if (t == 128) {
            grab(mc, "roof_solar.png");
        } else if (t == 132) {
            lookAt(server, -16.0 + 1.0, g + 0.6, cz + 1.0, -16.0 + 0.2, g + 3.0, cz);
        } else if (t == 162) {
            grab(mc, "roof_solar_up.png");
        } else if (t == 166) {
            lookAt(server, -16.0 + 1.6, g + 2.0, INTAKE_OZ - 12.6, -16.0, g + 0.4, INTAKE_OZ - 9.0);
        } else if (t == 196) {
            grab(mc, "gadgets_g4.png");
        } else if (t == 200) {
            mc.stop();
        }
    }

    private static void tickStageCoop(Minecraft mc, IntegratedServer server, int t) {
        double g = groundY, cx = -4.0, cz = INTAKE_OZ - 4.0;
        if (t == 18) {
            setTime(server, 6000);
            lookAt(server, cx + 4.5, g + 4.2, cz + 7.0, cx, g + 0.6, cz);        // full upgrades, from the elder collector side
        } else if (t == 60) {
            grab(mc, "coop_front.png");
        } else if (t == 64) {
            lookAt(server, cx - 4.5, g + 4.2, cz - 7.0, cx, g + 0.6, cz);        // from the vitamizer side
        } else if (t == 94) {
            grab(mc, "coop_back.png");
        } else if (t == 98) {
            lookAt(server, cx + 0.8, g + 1.7, cz + 5.6, cx, g + 1.0, cz + 3.0);  // elder collector close up (outside)
        } else if (t == 128) {
            grab(mc, "coop_elder.png");
        } else if (t == 132) {
            lookAt(server, cx - 0.8, g + 1.9, cz - 5.8, cx, g + 1.0, cz - 3.0);  // vitamizer close up (outside)
        } else if (t == 162) {
            grab(mc, "coop_vitamizer.png");
        } else if (t == 166) {
            lookAt(server, cx + 1.4, g + 1.6, cz + 1.4, cx, g + 0.1, cz);        // nest close up
        } else if (t == 196) {
            grab(mc, "coop_nest.png");
        } else if (t == 200) {
            lookAt(server, -16.0 + 4.5, g + 4.2, cz + 7.0, -16.0, g + 0.4, cz);  // default coop
        } else if (t == 230) {
            grab(mc, "coop_default.png");
        } else if (t == 234) {
            setTime(server, 18000);
            lookAt(server, cx + 4.5, g + 4.2, cz + 7.0, cx, g + 0.6, cz);
        } else if (t == 270) {
            grab(mc, "coop_night.png");
        } else if (t == 274) {
            mc.stop();
        }
    }

    private static void tickStagePond(Minecraft mc, IntegratedServer server, int t) {
        double g = groundY, cx = -4.0, cz = INTAKE_OZ - 4.0;
        if (t == 18) {
            setTime(server, 6000);
            lookAt(server, cx, g + 5.0, cz + 7.0, cx, g, cz);                 // front, from above
        } else if (t == 60) {
            grab(mc, "pond_front.png");
        } else if (t == 64) {
            lookAt(server, cx + 5.5, g + 3.4, cz + 5.5, cx, g, cz);           // corner three-quarter
        } else if (t == 94) {
            grab(mc, "pond_angle.png");
        } else if (t == 98) {
            lookAt(server, cx - 5.5, g + 3.4, cz - 5.5, cx, g, cz);           // opposite corner (other sides, pump)
        } else if (t == 128) {
            grab(mc, "pond_back.png");
        } else if (t == 132) {
            lookAt(server, cx, g + 1.4, cz + 4.2, cx, g, cz + 2.0);           // rim close up
        } else if (t == 162) {
            grab(mc, "pond_rim.png");
        } else if (t == 166) {
            lookAt(server, cx + 0.01, g + 8.5, cz + 0.6, cx, g, cz);          // top down
        } else if (t == 196) {
            grab(mc, "pond_top.png");
        } else if (t == 200) {
            setTime(server, 18000);
            lookAt(server, cx + 5.5, g + 3.4, cz + 5.5, cx, g, cz);
        } else if (t == 236) {
            grab(mc, "pond_night.png");
        } else if (t == 240) {
            setTime(server, 6000);
            lookAt(server, -16.0 + 5.5, g + 3.6, cz + 6.0, -16.0, g + 0.4, cz);   // pond + Plort Collector
        } else if (t == 280) {
            grab(mc, "pond_collector.png");
        } else if (t == 284) {
            lookAt(server, -13.0 + 1.4, g + 1.5, cz + 5.2, -13.0, g + 0.8, cz + 3.2);   // corner pillar close up
        } else if (t == 314) {
            grab(mc, "pond_collector_pillar.png");
        } else if (t == 318) {
            setTime(server, 18000);
            lookAt(server, -16.0 + 5.5, g + 3.6, cz + 6.0, -16.0, g + 0.4, cz);
        } else if (t == 354) {
            grab(mc, "pond_collector_night.png");
        } else if (t == 358) {
            mc.stop();
        }
    }

    private static void tickStageMarket(Minecraft mc, IntegratedServer server, int t) {
        double g = groundY, oz = INTAKE_OZ + 0.5;
        if (t == 18) {
            setTime(server, 6000);
            lookAt(server, 10.5, g + 2.4, oz + 4.2, 10.5, g + 1.9, oz);        // 3×1 board over the intake
        } else if (t == 50) {
            grab(mc, "market_3x1.png");
        } else if (t == 54) {
            lookAt(server, -4.5, g + 1.4, oz + 4.4, -4.5, g + 1.0, oz);        // 3×2 board
        } else if (t == 84) {
            grab(mc, "market_3x2.png");
        } else if (t == 88) {
            lookAt(server, 13.5, g + 0.7, oz + 1.9, 13.5, g + 0.5, oz);        // stall price sign
        } else if (t == 118) {
            grab(mc, "market_sign.png");
        } else if (t == 122) {
            lookAt(server, 7.5, g + 0.7, oz + 1.9, 7.5, g + 0.5, oz);          // single board
        } else if (t == 152) {
            grab(mc, "market_single.png");
        } else if (t == 156) {
            lookAt(server, 14.0, g + 3.2, oz + 5.0, 10.5, g + 1.8, oz);        // three-quarter (frame depth, back panel)
        } else if (t == 186) {
            grab(mc, "market_angle.png");
        } else if (t == 192) {
            mc.stop();
        }
    }

    private static void tickStageRefinery3d(Minecraft mc, IntegratedServer server, int t) {
        double g = groundY, x = -3.5, z = INTAKE_OZ - 3.5, y = g + 1.6;
        if (t == 18) {
            setTime(server, 6000);
            lookAt(server, x, g + 2.4, z + 5.4, x, y, z);                  // front
        } else if (t == 50) {
            grab(mc, "ref3d_front.png");
        } else if (t == 54) {
            lookAt(server, x + 3.4, g + 3.4, z + 3.6, x, y - 0.1, z);      // three-quarter from above
        } else if (t == 84) {
            grab(mc, "ref3d_angle.png");
        } else if (t == 88) {
            lookAt(server, x - 4.2, g + 2.0, z - 3.0, x, y, z);            // back-left
        } else if (t == 118) {
            grab(mc, "ref3d_back.png");
        } else if (t == 122) {
            lookAt(server, x + 1.0, g + 1.0, z + 2.8, x, g + 0.4, z);      // legs and base close up
        } else if (t == 152) {
            grab(mc, "ref3d_base.png");
        } else if (t == 158) {
            mc.stop();
        }
    }

    private static void tickStageSilo(Minecraft mc, IntegratedServer server, int t) {
        double g = groundY, oz = SILO_OZ + 0.5;
        if (t == 18) {
            setTime(server, 6000);
            lookAt(server, 4.5, g + 2.6, oz + 7.5, 4.8, g + 1.0, oz);          // all four, front
        } else if (t == 50) {
            grab(mc, "silo_overview.png");
        } else if (t == 54) {
            lookAt(server, 0.5, g + 0.75, oz + 1.6, 0.5, g + 0.65, oz + 0.5);   // 1-port silo panel close up
        } else if (t == 84) {
            grab(mc, "silo_panel.png");
        } else if (t == 88) {
            lookAt(server, 12.4, g + 2.4, oz + 3.2, 9.5, g + 1.0, oz);         // 4-port silo, three-quarter
        } else if (t == 118) {
            grab(mc, "silo_p4.png");
        } else if (t == 122) {
            lookAt(server, 1.6, g + 3.0, oz - 3.6, 3.0, g + 0.9, oz);          // from behind (east/north panels)
        } else if (t == 152) {
            grab(mc, "silo_back.png");
        } else if (t == 156) {
            setTime(server, 18000);
            lookAt(server, 4.5, g + 2.6, oz + 7.5, 4.8, g + 1.0, oz);
        } else if (t == 192) {
            grab(mc, "silo_night.png");
        } else if (t == 198) {
            mc.stop();
        }
    }

    private static void tickStagePod(Minecraft mc, IntegratedServer server, int t) {
        double g = groundY, oz = INTAKE_OZ + 0.5;
        if (t == 18) {
            setTime(server, 6000);
            lookAt(server, 15.5, g + 0.75, oz + 1.9, 15.5, g + 0.65, oz);   // front, eye level
        } else if (t == 50) {
            grab(mc, "pod_front.png");
        } else if (t == 54) {
            lookAt(server, 17.2, g + 1.8, oz + 1.9, 15.5, g + 0.6, oz);     // three-quarter from above
        } else if (t == 84) {
            grab(mc, "pod_threequarter.png");
        } else if (t == 88) {
            lookAt(server, 21.0, g + 1.6, oz + 0.5, 18.5, g + 0.5, oz - 2);  // the east-facing one by the rocks
        } else if (t == 118) {
            grab(mc, "pod_east.png");
        } else if (t == 122) {
            lookAt(server, 13.0, g + 3.2, oz + 5.0, 16.5, g + 0.4, oz - 1);  // both, with a player-sized view
        } else if (t == 152) {
            grab(mc, "pod_overview.png");
        } else if (t == 156) {
            setTime(server, 18000);
            lookAt(server, 15.5, g + 0.9, oz + 2.1, 15.5, g + 0.6, oz);
        } else if (t == 192) {
            grab(mc, "pod_night.png");
        } else if (t == 198) {
            mc.stop();
        }
    }

    private static void tickStageMount(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 21.0, groundY + 52, MOUNT_OZ + 0.01, 180.0F, 90.0F);
        } else if (t == 70) {
            grab(mc, "mount_overhead.png");
        } else if (t == 74) {
            setCamera(server, 21.0, groundY + 22, MOUNT_OZ + 34, 180.0F, 30.0F);
        } else if (t == 110) {
            grab(mc, "mount_overview.png");
        } else if (t >= 114 && (t - 114) / 30 < MOUNT_SHOTS.size() + FEEDER_SHOTS.size()) {
            int i = (t - 114) / 30;
            boolean feeder = i >= MOUNT_SHOTS.size();
            double[] s = feeder ? FEEDER_SHOTS.get(i - MOUNT_SHOTS.size()) : MOUNT_SHOTS.get(i);
            if ((t - 114) % 30 == 0) {
                // stand out front and a little to the side, looking back at the device and the corral behind it
                double dx = s[3], dz = s[4];
                double cx, cz, lookX = s[0], lookZ = s[2];
                float pitch = 16.0F;
                double camY = s[1] + 2.4;
                if (s.length > 5 && s[5] > 0.5) {   // corner collector: look at the elbow from out along the corner's bisector
                    double rx = dz, rz = -dx;
                    lookX = s[0] + rx * 0.55 - dx * 0.35;
                    lookZ = s[2] + rz * 0.55 - dz * 0.35;
                    double back = s[5] > 1.5 ? 2.2 : 3.3;
                    cx = lookX + (dx * 0.8 + rx * 1.2) * back;
                    cz = lookZ + (dz * 0.8 + rz * 1.2) * back;
                    if (s[5] > 1.5) { camY = s[1] + 6.5; pitch = 58.0F; }
                } else {
                    cx = s[0] + dx * 4.2 + (-dz) * 1.6;
                    cz = s[2] + dz * 4.2 + dx * 1.6;
                }
                float yaw = (float) Math.toDegrees(Math.atan2(-(lookX - cx), lookZ - cz));
                setCamera(server, cx, camY, cz, yaw, pitch);
            } else if ((t - 114) % 30 == 24) {
                grab(mc, feeder ? "mount_feeder_" + (i - MOUNT_SHOTS.size()) + ".png" : "mount_close_" + i + ".png");
            }
        } else if (t == 114 + 30 * Math.max(1, MOUNT_SHOTS.size() + FEEDER_SHOTS.size()) + 2) {
            server.execute(() -> {   // where did the launched food land? (must be inside its corral)
                ServerLevel lv = server.overworld();
                for (int k = 0; k < MOUNT_ZONES.size(); k++) {   // what each collector holds (corral 0: 4 types over 2 collectors)
                    for (BlockPos b : com.pryuan.mcslime.ranch.CorralDevices.findAll(lv, MOUNT_ZONES.get(k),
                            com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR)) {
                        if (lv.getBlockEntity(b) instanceof com.pryuan.mcslime.block.DynamicZoneBlockEntity be) {
                            StringBuilder sb = new StringBuilder();
                            for (var e : be.getDisplayEntries()) sb.append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.icon().getItem()).getPath()).append(" x").append(e.count()).append("; ");
                            McSlimeMod.LOGGER.info("[MountCheck] corral {} collector {} holds {}", k, b, sb);
                        }
                    }
                }
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(-40, groundY - 4, MOUNT_OZ - 30, 90, groundY + 10, MOUNT_OZ + 30))) {
                    String in = "outside every corral";
                    for (int k = 0; k < MOUNT_ZONES.size(); k++) {
                        if (com.pryuan.mcslime.ranch.CorralZoneSavedData.isInsideHorizontally(MOUNT_ZONES.get(k), e.getX(), e.getZ())) in = "inside corral " + k;
                    }
                    McSlimeMod.LOGGER.info("[MountCheck] food {} at {} {} -> {}", e.getItem().getHoverName().getString(),
                            String.format("%.1f", e.getX()), String.format("%.1f", e.getZ()), in);
                }
            });
        } else if (t == 114 + 30 * Math.max(1, MOUNT_SHOTS.size() + FEEDER_SHOTS.size()) + 8) {
            setCamera(server, 21.0, groundY + 22, MOUNT_OZ - 34, 0.0F, 30.0F);
        } else if (t == 114 + 30 * Math.max(1, MOUNT_SHOTS.size() + FEEDER_SHOTS.size()) + 40) {
            grab(mc, "mount_overview_back.png");
        } else if (t == 114 + 30 * Math.max(1, MOUNT_SHOTS.size() + FEEDER_SHOTS.size()) + 46 && FEEDER_SHOTS.size() > 1) {
            double[] s = FEEDER_SHOTS.get(1);   // corral 0's music box: a close front view of its speakers
            double cx = s[0] + s[3] * 2.1, cz = s[2] + s[4] * 2.1;
            setCamera(server, cx, s[1] + 0.4, cz, (float) Math.toDegrees(Math.atan2(-(s[0] - cx), s[2] - cz)), 0.0F);   // eye ~2 blocks up
        } else if (t >= 114 + 30 * Math.max(1, MOUNT_SHOTS.size() + FEEDER_SHOTS.size()) + 70
                && t < 114 + 30 * Math.max(1, MOUNT_SHOTS.size() + FEEDER_SHOTS.size()) + 110) {
            int k = t - (114 + 30 * Math.max(1, MOUNT_SHOTS.size() + FEEDER_SHOTS.size()) + 70);
            grab(mc, "mount_music_anim_" + (k < 10 ? "0" : "") + k + ".png");   // one frame per tick: 2 s of the song
            double[] s = FEEDER_SHOTS.get(1);
            if (mc.level != null && mc.level.getBlockEntity(BlockPos.containing(s[0], s[1], s[2]))
                    instanceof com.pryuan.mcslime.block.DynamicZoneBlockEntity mbe) {
                long start = mbe.getMusicStartTick();
                float sec = (mc.level.getGameTime() - start) / 20.0F;
                McSlimeMod.LOGGER.info("[MusicSync] frame {} song {} s kick {} hat {}", k, String.format("%.2f", sec),
                        String.format("%.2f", com.pryuan.mcslime.client.render.MusicBoxBeats.pump(com.pryuan.mcslime.client.render.MusicBoxBeats.KICK, sec)),
                        String.format("%.2f", com.pryuan.mcslime.client.render.MusicBoxBeats.pump(com.pryuan.mcslime.client.render.MusicBoxBeats.HAT, sec)));
            }
        } else if (t == 114 + 30 * Math.max(1, MOUNT_SHOTS.size() + FEEDER_SHOTS.size()) + 116) {
            mc.stop();
        }
    }

    private static void tickStageCorral(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, groundY + 3.2, 10.5, 180.0F, 24.0F);
        } else if (t >= 40 && t <= 120 && t % 20 == 0) {
            grab(mc, "corral_lv1_" + t + ".png");
        } else if (t == 124) {
            setCamera(server, 0.5, groundY, 0.5, 180.0F, 10.0F);
        } else if (t == 134) {
            com.pryuan.mcslime.client.ClientScreenOpener.openNearestCorral.getAsBoolean();
        } else if (t == 146) {
            grab(mc, "corral_ui_lv1.png");
        } else if (t == 150) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                com.pryuan.mcslime.network.McSlimeNetwork.handleCorralAction(p, corralId, 0);
                com.pryuan.mcslime.network.McSlimeNetwork.handleCorralAction(p, corralId, 0);
                com.pryuan.mcslime.network.McSlimeNetwork.handleCorralAction(p, corralId, 2);
                com.pryuan.mcslime.network.McSlimeNetwork.handleCorralAction(p, corralId, 3);
            });
        } else if (t == 162) {
            grab(mc, "corral_ui_upgraded.png");
        } else if (t == 166) {
            mc.gui.setScreen(null);
            setCamera(server, 0.5, groundY + 3.2, 10.5, 180.0F, 24.0F);
        } else if (t >= 190 && t <= 250 && t % 20 == 10) {
            grab(mc, "corral_lv3_" + t + ".png");
        } else if (t == 256) {
            mc.stop();
        }
    }

    // Partner：自製粒子、液態雲／蛋白、跳躍移動、能力審核，-Dmcslime.captureStage=review_fx
    private static void setupStudioFx(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity
                    || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        // close-up pair: Yolky & Sloomber
        spawnStudioSlime(level, McSlimeEntities.YOLKY_SLIME.get(), -0.9, groundY, 0.0, SlimeExpression.NEUTRAL);
        spawnStudioSlime(level, McSlimeEntities.SLOOMBER_SLIME.get(), 0.9, groundY, 0.0, SlimeExpression.SLEEPING);
        // particle row (display slimes keep their ambience)
        net.minecraft.world.entity.EntityType<?>[] row = {McSlimeEntities.FIRE_SLIME.get(), McSlimeEntities.RAD_SLIME.get(),
                McSlimeEntities.CRYSTAL_SLIME.get(), McSlimeEntities.DERVISH_SLIME.get(), McSlimeEntities.QUANTUM_SLIME.get(),
                McSlimeEntities.PHOSPHOR_SLIME.get(), McSlimeEntities.HONEY_SLIME.get(), McSlimeEntities.BOOM_SLIME.get()};
        for (int i = 0; i < row.length; i++) {
            @SuppressWarnings("unchecked")
            net.minecraft.world.entity.EntityType<BaseSlimeEntity> type = (net.minecraft.world.entity.EntityType<BaseSlimeEntity>) row[i];
            spawnStudioSlime(level, type, -5.25 + i * 1.5, groundY, -6.0, SlimeExpression.NEUTRAL);
        }
        // hoppers (with AI) far to the side
        for (int i = 0; i < 4; i++) {
            BaseSlimeEntity s = McSlimeEntities.PINK_SLIME.get().create(level, EntitySpawnReason.COMMAND);
            if (s != null) {
                s.setPos(12.0 + i * 1.6, groundY, -2.0 + (i % 2));
                level.addFreshEntity(s);
            }
        }
        sceneBuilt = true;
    }

    private static void tickStageFx(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY - 0.4, 3.0, 180.0F, 14.0F);
        } else if (t == 44) {
            grab(mc, "fx_yolky_sloomber.png");
        } else if (t == 50) {
            setCamera(server, -0.9, groundY - 0.9, 1.7, 180.0F, 18.0F);
        } else if (t == 70) {
            grab(mc, "fx_yolky_close.png");
        } else if (t == 74) {
            setCamera(server, 0.9, groundY - 0.9, 1.7, 180.0F, 18.0F);
        } else if (t == 94) {
            grab(mc, "fx_sloomber_close.png");
        } else if (t == 100) {
            setCamera(server, 0.0, groundY - 0.2, -1.5, 180.0F, 12.0F);
        } else if (t == 130) {
            grab(mc, "fx_particles_row.png");
        } else if (t == 132) {
            server.execute(() -> {
                for (Entity e : server.overworld().getAllEntities()) {
                    if (e instanceof BaseSlimeEntity b && b.getSpecies() == com.pryuan.mcslime.slime.SlimeSpecies.BOOM) {
                        com.pryuan.mcslime.entity.slime.SlimeAbilities.boomShockwave(b, server.overworld());
                    }
                    if (e instanceof BaseSlimeEntity b && b.getSpecies() == com.pryuan.mcslime.slime.SlimeSpecies.DERVISH) {
                        com.pryuan.mcslime.entity.slime.SlimeAbilities.dervishWhirl(b, server.overworld());
                    }
                }
            });
        } else if (t == 135) {
            grab(mc, "fx_boom_dervish.png");
        } else if (t == 139) {
            grab(mc, "fx_dervish_tornado.png");
        } else if (t == 140) {
            setTime(server, 18000);
        } else if (t == 166) {
            grab(mc, "fx_particles_night.png");
        } else if (t == 170) {
            setTime(server, 6000);
            setCamera(server, 14.4, groundY + 0.2, 4.5, 180.0F, 10.0F);
        } else if (t >= 196 && t <= 216 && t % 4 == 0) {
            grab(mc, "fx_hop_" + t + ".png");
        } else if (t == 224) {
            mc.stop();
        }
    }

    // Partner：真空槍＝快捷欄 6-9（卡片分頁、史萊姆蛋鎖定、丟出變回史萊姆、背包外框），-Dmcslime.captureStage=review_vachotbar
    private static String hotbarDump(ServerPlayer p) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 9; i++) {
            var st = p.getInventory().getItem(i);
            sb.append(i + 1).append('=').append(st.isEmpty() ? "-" : com.pryuan.mcslime.vacpack.VacHotbar.entryOf(st) + "x" + st.getCount()).append(' ');
        }
        return sb.toString();
    }

    private static void tickStageVacHotbar(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            setCamera(server, 0.5, groundY, 3.5, 180.0F, 15.0F);
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 3));
                p.getInventory().setItem(2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 12));
                p.getInventory().setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
                p.setHealth(13.0F);
                p.getFoodData().setFoodLevel(15);
            });
        } else if (t == 24) {
            server.execute(() -> com.pryuan.mcslime.item.VacpackItem.toggleEquip(server.getPlayerList().getPlayers().getFirst()));
        } else if (t == 30) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                spawnStudioSlime(level, McSlimeEntities.PINK_SLIME.get(), 0.5, groundY, 0.8, SlimeExpression.HAPPY);
                for (Entity e : level.getAllEntities()) if (e instanceof BaseSlimeEntity b) b.setNoAi(false);
                for (int i = 0; i < 2; i++) {
                    var it = new net.minecraft.world.entity.item.ItemEntity(level, 0.2 + i * 0.6, groundY + 0.2, 1.4,
                            new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get()));
                    it.setDeltaMovement(0, 0, 0);
                    level.addFreshEntity(it);
                }
            });
        }
        if (t >= 34 && t <= 70 && t % 4 == 0) vacPulse(server);
        if (t == 76) {
            server.execute(() -> McSlimeMod.LOGGER.info("[VHCheck] after vacuum: {}", hotbarDump(server.getPlayerList().getPlayers().getFirst())));
            grab(mc, "vh_page1.png");
        } else if (t == 78) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                var vac = p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
                vac.setPage(1); vac.setSelectedSlot(1);
                p.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
            });
        } else if (t == 80) {
            McSlimeClientConfig.VAC_HUD_SIDE.set(McSlimeClientConfig.Side.RIGHT);
        } else if (t == 84) {
            grab(mc, "vh_page2.png");
            McSlimeClientConfig.VAC_HUD_SIDE.set(McSlimeClientConfig.Side.LEFT);
        } else if (t == 86) {
            server.execute(() -> {   // a stored slime egg forced into slot 3 must go back to 6-9
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.getInventory().setItem(2, com.pryuan.mcslime.vacpack.VacHotbar.toStack("slime:honey", 2));
            });
        } else if (t == 100) {
            server.execute(() -> McSlimeMod.LOGGER.info("[VHCheck] after stray egg: {}", hotbarDump(server.getPlayerList().getPlayers().getFirst())));
            server.execute(() -> {   // drop a stored egg: it should hop out as a slime
                ServerLevel level = server.overworld();
                long before = level.getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-10, groundY - 3, -10, 10, groundY + 5, 10)).size();
                level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, 0.5, groundY + 0.5, 0.5,
                        com.pryuan.mcslime.vacpack.VacHotbar.toStack("slime:tabby", 1)));
                long after = level.getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-10, groundY - 3, -10, 10, groundY + 5, 10)).size();
                long eggs = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(-10, groundY - 3, -10, 10, groundY + 5, 10),
                        e -> com.pryuan.mcslime.vacpack.VacHotbar.isLocked(e.getItem())).size();
                McSlimeMod.LOGGER.info("[VHCheck] drop egg: slimes {} -> {}, egg items on ground {}", before, after, eggs);
            });
        } else if (t == 104) {
            server.execute(() -> com.pryuan.mcslime.item.VacpackItem.toggleEquip(server.getPlayerList().getPlayers().getFirst()));
        } else if (t == 110) {
            grab(mc, "vh_unequipped.png");
            mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        } else if (t == 118) {
            grab(mc, "vh_inventory.png");
        } else if (t == 124) {
            mc.stop();
        }
    }

    /**
     * Dev tool (-Dmcslime.captureStage=dump_biomes): writes data/minecraft/worldgen/world_preset/normal.json with the
     * vanilla overworld climate table, where Sunflower Plains -> mcslime:rainbow_fields and warm beaches ->
     * mcslime:starlight_strand, so new worlds generate our biomes (no TerraBlender needed).
     */
    private static void dumpOverworldPreset() {
        var params = net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList.knownPresets()
                .get(net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD);
        com.google.gson.JsonArray biomes = new com.google.gson.JsonArray();
        int rainbow = 0, strand = 0;
        for (var pair : params.values()) {
            var point = pair.getFirst();
            String id = pair.getSecond().identifier().toString();
            if (id.equals("minecraft:sunflower_plains")) { id = "mcslime:rainbow_fields"; rainbow++; }
            else if (id.equals("minecraft:beach") && point.temperature().min() >= net.minecraft.world.level.biome.Climate.quantizeCoord(0.2F)) {
                id = "mcslime:starlight_strand"; strand++;
            }
            com.google.gson.JsonObject e = new com.google.gson.JsonObject();
            e.addProperty("biome", id);
            e.add("parameters", net.minecraft.world.level.biome.Climate.ParameterPoint.CODEC
                    .encodeStart(com.mojang.serialization.JsonOps.INSTANCE, point).getOrThrow());
            biomes.add(e);
        }
        String json = "{\"dimensions\":{"
                + "\"minecraft:overworld\":{\"type\":\"minecraft:overworld\",\"generator\":{\"type\":\"minecraft:noise\","
                + "\"biome_source\":{\"type\":\"minecraft:multi_noise\",\"biomes\":" + biomes + "},\"settings\":\"minecraft:overworld\"}},"
                + "\"minecraft:the_end\":{\"type\":\"minecraft:the_end\",\"generator\":{\"type\":\"minecraft:noise\",\"biome_source\":{\"type\":\"minecraft:the_end\"},\"settings\":\"minecraft:end\"}},"
                + "\"minecraft:the_nether\":{\"type\":\"minecraft:the_nether\",\"generator\":{\"type\":\"minecraft:noise\",\"biome_source\":{\"type\":\"minecraft:multi_noise\",\"preset\":\"minecraft:nether\"},\"settings\":\"minecraft:nether\"}}"
                + "}}";
        try {
            java.nio.file.Path out = java.nio.file.Path.of(System.getProperty("mcslime.dumpOut", "normal_preset.json"));
            java.nio.file.Files.writeString(out, json);
            McSlimeMod.LOGGER.info("[BiomeDump] wrote {} entries ({} rainbow_fields, {} starlight_strand) to {}", biomes.size(), rainbow, strand, out.toAbsolutePath());
        } catch (Exception ex) {
            McSlimeMod.LOGGER.error("[BiomeDump] failed", ex);
        }
    }

    // Phase 0 地形工具包：五區樣品並排，每區一張空拍＋一張平視，MCSLIME_CAPTURE_STAGE=review_terrainkit
    private static final long KIT_SEED = Long.getLong("mcslime.kitSeed", 20261208L);
    private static final int KIT_R = 96, KIT_SPACING = 700;
    private static volatile boolean kitsBuilt = false;
    private static volatile int[] kitEyeY;
    private static int kitStart = -1, kitSea = 63;

    private static void tickStageTerrainKit(Minecraft mc, IntegratedServer server, int t) {
        var zones = com.pryuan.mcslime.world.terrain.TerrainKits.Zone.values();
        if (t == 10) {
            setTime(server, 6000);
            // a fresh normal world starts in survival: the camera would fall while chunks load
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamemode creative @a"));
            server.execute(() -> {
                ServerLevel level = server.overworld();
                kitSea = level.getSeaLevel();
                int[] eye = new int[zones.length * 3];
                for (int k = 0; k < zones.length; k++) {
                    int cx = k * KIT_SPACING, cz = 0;
                    int[] focus = zones[k].focus(KIT_SEED);
                    var res = com.pryuan.mcslime.world.terrain.TerrainKitBuilder.build(level, zones[k], KIT_SEED,
                            cx, cz, KIT_R, cx - focus[0], cz - focus[1]);
                    // eye-level spot: first dry land along the diagonal toward the centre
                    int ex = cx - 36, ez = cz - 36, ey = kitSea + 4;
                    for (int d = 36; d >= -36; d -= 2) {
                        int x = cx - d, z = cz - d;
                        int h = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                        if (level.getFluidState(new net.minecraft.core.BlockPos(x, h - 1, z)).isEmpty()) { ex = x; ez = z; ey = h; break; }
                    }
                    eye[3 * k] = ex; eye[3 * k + 1] = ey; eye[3 * k + 2] = ez;
                    McSlimeMod.LOGGER.info("[StageCapture] terrainkit {} built at focus {},{}: {} blocks in {} ms",
                            zones[k].id(), focus[0], focus[1], res.changed(), res.millis());
                }
                kitEyeY = eye;
                kitsBuilt = true;
            });
            return;
        }
        if (!kitsBuilt) return;
        if (kitStart < 0) kitStart = t;
        int rel = t - kitStart;
        int k = rel / 280, phase = rel % 280;
        if (k >= zones.length) {
            if (phase == 10) mc.stop();
            return;
        }
        double cx = k * KIT_SPACING, cz = 0;
        String id = zones[k].id();
        if (phase == 0) {
            setCamera(server, cx - 110, kitSea + 78, cz - 110, -45.0F, 32.0F);
        } else if (phase == 200) {
            grab(mc, "terrainkit_" + id + "_aerial.png");
        } else if (phase == 205) {
            setCamera(server, kitEyeY[3 * k] + 0.5, kitEyeY[3 * k + 1] + 2.5, kitEyeY[3 * k + 2] + 0.5, -45.0F, 4.0F);
        } else if (phase == 265) {
            grab(mc, "terrainkit_" + id + "_eye.png");
        }
    }

    // Partner：Gordo 神殿（新 4 座＋改版舊神殿），-Dmcslime.captureStage=review_shrine
    private static final String[] SHRINES = {"rad", "fire", "mosaic", "yolky", "twin", "sloomber"};

    private static void tickStageShrine(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        int gyi = (int) groundY;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                ServerLevel level = server.overworld();
                for (Entity e : level.getAllEntities()) if (e instanceof BaseSlimeEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
                for (int i = 0; i < SHRINES.length; i++) {
                    var tpl = server.getStructureTemplateManager().get(McSlimeMod.id("gordo_shrine_" + SHRINES[i])).orElse(null);
                    if (tpl == null) continue;
                    net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(i * 20 - 50, gyi - 2, 0);
                    tpl.placeInWorld(level, at, at, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), level.getRandom(), 2);
                }
                for (Entity e : level.getAllEntities()) if (e instanceof net.minecraft.world.entity.Mob m) m.setNoAi(true);
            });
        }
        int k = (t - 40) / 24;
        if (t >= 40 && (t - 40) % 24 == 0 && k >= 0 && k < SHRINES.length) {
            double cx = k * 20 - 50 + 6.5;
            setCamera(server, cx + 7.0, gy + 2.2, -5.0, 22.0F, 20.0F);   // from the north-east, looking at the crater
        } else if (t >= 40 && (t - 40) % 24 == 14 && (t - 40) / 24 < SHRINES.length) {
            grab(mc, "shrine_" + SHRINES[(t - 40) / 24] + ".png");
        } else if (t == 40 + 24 * SHRINES.length + 6) {
            mc.stop();
        }
    }

    // Partner：Sloomber / Twin Gordo 外形，-Dmcslime.captureStage=review_gordo2
    private static void tickStageGordo2(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                var sp = new com.pryuan.mcslime.slime.SlimeSpecies[]{com.pryuan.mcslime.slime.SlimeSpecies.SLOOMBER, com.pryuan.mcslime.slime.SlimeSpecies.TWIN};
                for (int i = 0; i < 2; i++) {
                    var g = McSlimeEntities.GORDO_SLIME.get().create(server.overworld(), EntitySpawnReason.COMMAND);
                    if (g == null) continue;
                    g.setSpecies(sp[i]);
                    g.setFedCount(20);
                    g.setPos(-3.0 + i * 6.0, groundY, 0.5);
                    g.setYRot(0.0F); g.setYBodyRot(0.0F); g.setYHeadRot(0.0F);
                    server.overworld().addFreshEntity(g);
                }
            });
            server.execute(() -> {
                for (int i = 0; i < 2; i++) {
                    spawnStudioSlime(server.overworld(), McSlimeEntities.TWIN_SLIME.get(), -0.7 + i * 1.4, groundY, 4.0, SlimeExpression.HAPPY);
                }
                var tw = server.overworld().getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(0, groundY, 4, 0, groundY, 4).inflate(3));
                for (int i = 0; i < tw.size(); i++) tw.get(i).setTwinBlue(i % 2 == 1);
            });
            setCamera(server, 0.0, gy + 0.6, 9.0, 180.0F, 6.0F);
        } else if (t == 60) {
            grab(mc, "gordo2_front.png");
            server.execute(() -> {
                for (BaseSlimeEntity b : server.overworld().getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(0, groundY, 4, 0, groundY, 4).inflate(3)))
                    if (b.getSpecies() == com.pryuan.mcslime.slime.SlimeSpecies.TWIN) b.setTwinBlue(!b.isTwinBlue());
            });
        } else if (t == 66) {
            grab(mc, "gordo2_mid.png");
        } else if (t == 70) {
            setCamera(server, 6.0, gy + 0.6, 5.0, 140.0F, 6.0F);
        } else if (t == 90) {
            grab(mc, "gordo2_side.png");
        } else if (t == 96) {
            mc.stop();
        }
    }

    // Partner：Ringtail 漸進石化（曬太陽後每隔約 1 秒一張），-Dmcslime.captureStage=review_ringtail
    private static void tickStageRingtail(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                spawnStudioSlime(server.overworld(), McSlimeEntities.RINGTAIL_SLIME.get(), 0.5, groundY, 0.5, SlimeExpression.NEUTRAL);
                for (BaseSlimeEntity b : server.overworld().getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(0.5, groundY, 0.5, 0.5, groundY, 0.5).inflate(3))) b.setNoAi(false);
            });
            server.execute(() -> {
                var g = McSlimeEntities.GORDO_SLIME.get().create(server.overworld(), EntitySpawnReason.COMMAND);
                if (g != null) {
                    g.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.RINGTAIL);
                    g.setPos(0.5, groundY, -5.0);
                    g.setYRot(0.0F); g.setYBodyRot(0.0F); g.setYHeadRot(0.0F);
                    server.overworld().addFreshEntity(g);
                }
            });
            setCamera(server, 0.5, gy + 0.6, 6.0, 180.0F, 8.0F);
        } else if (t == 24 || t == 44 || t == 64 || t == 84 || t == 104 || t == 124 || t == 164) {
            grab(mc, "ringtail_t" + t + ".png");
        } else if (t == 170) {
            mc.stop();
        }
    }

    // Partner：Shadow / Hyper 外觀（正面、側面），-Dmcslime.captureStage=review_newslimes
    private static void tickStageNewSlimes(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                spawnStudioSlime(server.overworld(), McSlimeEntities.SHADOW_SLIME.get(), -0.6, groundY, 0.5, SlimeExpression.NEUTRAL);
                spawnStudioSlime(server.overworld(), McSlimeEntities.HYPER_SLIME.get(), 0.6, groundY, 0.5, SlimeExpression.EXCITED);
                ServerLevel lv = server.overworld();
                                com.pryuan.mcslime.slime.SlimeSpecies[] seconds = {com.pryuan.mcslime.slime.SlimeSpecies.SHADOW, com.pryuan.mcslime.slime.SlimeSpecies.HYPER};
                for (int i = 0; i < 2; i++) {
                    com.pryuan.mcslime.entity.slime.LargoSlimeEntity lg = McSlimeEntities.LARGO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                    if (lg == null) continue;
                    lg.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.PINK);
                    lg.setSecondarySpecies(seconds[i]);
                    lg.setExpression(SlimeExpression.NEUTRAL);
                    lg.setPos(-1.5 + i * 3.0, groundY, -2.0);
                    lg.setNoAi(true);
                    lg.setYRot(0.0F); lg.setYBodyRot(0.0F); lg.setYHeadRot(0.0F);
                    lv.addFreshEntity(lg);
                }
            });
            setCamera(server, 0.0, gy - 0.4, 3.2, 180.0F, 10.0F);
        } else if (t == 50) {
            grab(mc, "newslimes_front.png");
            setCamera(server, 2.6, gy - 0.4, 2.0, 130.0F, 10.0F);
        } else if (t == 72) {
            grab(mc, "newslimes_side.png");
        } else if (t == 78) {
            mc.stop();
        }
    }

    // 材質 session：每種史萊姆的 10 個表情（MCSLIME_CAPTURE_STAGE=faces_all；MCSLIME_AUDIT_ONLY=pink,tabby 只拍部分；
    // MCSLIME_AUDIT_TIME=18000 拍夜景）。每種一排 10 隻，拍兩張：faces_<id>_a（平常／開心／興奮／餓／進食）、
    // faces_<id>_b（驚訝／害羞／生氣／睡覺／野化）。
    private static void tickStageFacesAll(Minecraft mc, IntegratedServer server, int t) {
        var allSp = com.pryuan.mcslime.slime.SlimeSpecies.values();
        String only = System.getenv("MCSLIME_AUDIT_ONLY");
        var all = (only == null || only.isBlank()) ? allSp
                : java.util.Arrays.stream(allSp).filter(x -> java.util.Arrays.asList(only.split(",")).contains(x.getId())).toArray(com.pryuan.mcslime.slime.SlimeSpecies[]::new);
        String at = System.getenv("MCSLIME_AUDIT_TIME");
        String tag = at == null || at.isBlank() ? "" : "_t" + at.trim();
        final int STEP = 30, T0 = 20;
        if (t == 18) setTime(server, at == null || at.isBlank() ? 6000 : Integer.parseInt(at.trim()));
        if (t < T0) return;
        int idx = (t - T0) / STEP, ph = (t - T0) % STEP;
        if (idx >= all.length) { if (idx == all.length && ph == 0) mc.stop(); return; }
        var sp = all[idx];
        double gy = groundY;
        if (ph == 0) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) e.discard();
                SlimeExpression[] ex = SlimeExpression.values();
                for (int k = 0; k < ex.length; k++)
                    spawnStudioSlime(lv, McSlimeEntities.getSlimeType(sp), (k < 5 ? -3.2 : 7.2) + (k % 5) * 1.6, groundY, 0.0, ex[k]);
            });
            setCamera(server, 0.0, gy + 0.2, 4.2, 180.0F, 6.0F);
        } else if (ph == 14) {
            grab(mc, "faces_" + sp.getId() + tag + "_a.png");
            setCamera(server, 10.4, gy + 0.2, 4.2, 180.0F, 6.0F);
        } else if (ph == 24) {
            grab(mc, "faces_" + sp.getId() + tag + "_b.png");
        }
    }

    // 材質 session：單一物種的外觀（MCSLIME_CAPTURE_STAGE=trait_look；MCSLIME_AUDIT_ONLY=hunter,tabby 指定物種；
    // MCSLIME_AUDIT_TIME=18000 拍夜景）。每種拍：正面、斜前、側面、背面、上方、Largo（物種主＋Pink、Pink 主＋物種）、Gordo。
    // Gordo 等五個角度拍完才生（放在身後 14 格，早生的話正面看得到它從頭頂後面冒出來）。
    // 材質 session（使用者「boom 一般花紋不會這麼亮，只有要爆炸時才會特別亮」）：MCSLIME_CAPTURE_STAGE=boom_cycle。
    // 白天、夜晚各一輪：平常（正面、斜前）→ 送出爆炸預警（裂紋漸亮 3 張）→ 爆炸 → 爆炸後焦黑＋大圓眼（3 張）。
    private static void tickStageBoomCycle(Minecraft mc, IntegratedServer server, int t) {
        final int T0 = 120, STEP = 170;
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 3.0, gy - 0.75, -0.7, 90.0F, 8.0F);
        } else if (t == 60) {
            setCamera(server, -1.5, gy - 0.55, 1.5, 225.0F, 20.0F);   // 斜前改左側（右側被 Pink 擋住）
        }
        if (t < T0) return;
        int idx = (t - T0) / STEP, ph = (t - T0) % STEP;
        if (idx >= 2) { if (idx == 2 && ph == 0) mc.stop(); return; }
        String tod = idx == 0 ? "day" : "night";
        java.util.function.Consumer<java.util.function.Consumer<BaseSlimeEntity>> withBoom = f -> server.execute(() -> {
            for (var e : server.overworld().getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-2, gy - 2, -2, 2, gy + 3, 2))) if (e.hasSpecies(com.pryuan.mcslime.slime.SlimeSpecies.BOOM)) f.accept(e);
        });
        if (ph == 0) {
            setTime(server, idx == 0 ? 6000 : 18000);
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) e.discard();
                spawnStudioSlime(lv, McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.BOOM), 0.0, groundY, 0.0, SlimeExpression.NEUTRAL);
                spawnStudioSlime(lv, McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.PINK), 1.1, groundY, 0.9, SlimeExpression.NEUTRAL);   // 被炸到的鄰居（使用者：也會很震驚）
            });
            setCamera(server, 0.0, gy - 0.9, 2.1, 180.0F, 8.0F);
        } else if (ph == 20) {
            grab(mc, "boom_" + tod + "_1rest_front.png");
            setCamera(server, -1.5, gy - 0.55, 1.5, 225.0F, 20.0F);   // 斜前改左側（右側被 Pink 擋住）
        } else if (ph == 32) {
            grab(mc, "boom_" + tod + "_2rest_q34.png");
            setCamera(server, 0.0, gy - 0.9, 2.1, 180.0F, 8.0F);
        } else if (ph == 40) {
            withBoom.accept(e -> server.overworld().broadcastEntityEvent(e, BaseSlimeEntity.EVENT_BOOM_CHARGE));
        } else if (ph == 50 || ph == 60 || ph == 68) {
            grab(mc, "boom_" + tod + "_3charge_" + (ph == 50 ? 1 : ph == 60 ? 2 : 3) + ".png");
        } else if (ph == 70) {
            withBoom.accept(e -> com.pryuan.mcslime.entity.slime.SlimeAbilities.boomShockwave(e, server.overworld()));
        } else if (ph == 73) {
            grab(mc, "boom_" + tod + "_4blast.png");
        } else if (ph == 95) {
            setCamera(server, 0.55, gy - 0.6, 3.6, 180.0F, 8.0F);   // 拉遠：看被炸到的 Pink 的震驚臉
        } else if (ph == 99) {
            grab(mc, "boom_" + tod + "_6shock_wide.png");
            setCamera(server, 0.0, gy - 0.9, 2.1, 180.0F, 8.0F);
        } else if (ph == 92 || ph == 115 || ph == 150) {
            grab(mc, "boom_" + tod + "_5after_" + (ph == 92 ? 1 : ph == 115 ? 2 : 3) + ".png");
        }
    }

    // 材質 session（使用者「我想看 sloomber slime 的睡眠樣子」）：MCSLIME_CAPTURE_STAGE=sloomber_sleep。
    // 白天一組、夜晚一組：小 Sloomber 睡著（正面連 3 幀看呼吸、雲、星星／Zz）、斜前、側面、近照，Largo（Sloomber×Pink、Pink×Sloomber）睡著，Gordo。
    private static void tickStageSloomberSleep(Minecraft mc, IntegratedServer server, int t) {
        final int STEP = 110, T0 = 120;
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 3.0, gy - 0.75, -0.7, 90.0F, 8.0F);
        } else if (t == 50) {
            setCamera(server, 0.0, gy - 0.5, -3.9, 0.0F, 10.0F);
        } else if (t == 80) {
            setCamera(server, 1.5, gy - 0.55, 1.5, 135.0F, 20.0F);
        }
        if (t < T0) return;
        int idx = (t - T0) / STEP, ph = (t - T0) % STEP;
        if (idx >= 2) { if (idx == 2 && ph == 0) mc.stop(); return; }
        String tod = idx == 0 ? "day" : "night";
        if (ph > 2) server.execute(() -> {   // 一直睡著
            for (var e : server.overworld().getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40)))
                if (e.getExpression() != SlimeExpression.SLEEPING) e.setExpression(SlimeExpression.SLEEPING);
        });
        if (ph == 0) {
            setTime(server, idx == 0 ? 6000 : 18000);
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) e.discard();
                var S = com.pryuan.mcslime.slime.SlimeSpecies.SLOOMBER;
                var P = com.pryuan.mcslime.slime.SlimeSpecies.PINK;
                spawnStudioSlime(lv, McSlimeEntities.getSlimeType(S), 0.0, groundY, 0.0, SlimeExpression.SLEEPING);
                com.pryuan.mcslime.slime.SlimeSpecies[][] pairs = {{S, P}, {P, S}};
                for (int i = 0; i < pairs.length; i++) {
                    com.pryuan.mcslime.entity.slime.LargoSlimeEntity lg = McSlimeEntities.LARGO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                    if (lg == null) continue;
                    lg.setSpecies(pairs[i][0]);
                    lg.setSecondarySpecies(pairs[i][1]);
                    lg.setExpression(SlimeExpression.SLEEPING);
                    lg.setPos(6.0 + i * 3.0, groundY, 0.0);
                    lg.setNoAi(true);
                    lg.setYRot(0.0F); lg.setYBodyRot(0.0F); lg.setYHeadRot(0.0F);
                    lv.addFreshEntity(lg);
                }
                var g = McSlimeEntities.GORDO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                if (g != null) {
                    g.setSpecies(S); g.setFedCount(0);
                    g.setPos(0.0, groundY, -14.0);
                    g.setNoAi(true);
                    g.setYRot(0.0F); g.setYBodyRot(0.0F); g.setYHeadRot(0.0F);
                    lv.addFreshEntity(g);
                }
            });
            setCamera(server, 0.0, gy - 0.9, 2.1, 180.0F, 8.0F);
        } else if (ph == 20 || ph == 30 || ph == 40) {
            grab(mc, "sleep_sloomber_" + tod + "_front_f" + ((ph - 10) / 10) + ".png");
            if (ph == 40) setCamera(server, 1.5, gy - 0.55, 1.5, 135.0F, 20.0F);
        } else if (ph == 50) {
            grab(mc, "sleep_sloomber_" + tod + "_q34.png");
            setCamera(server, 3.0, gy - 0.75, -0.7, 90.0F, 8.0F);
        } else if (ph == 60) {
            grab(mc, "sleep_sloomber_" + tod + "_side.png");
            setCamera(server, 0.0, gy - 1.0, 1.25, 180.0F, 4.0F);
        } else if (ph == 70) {
            grab(mc, "sleep_sloomber_" + tod + "_close.png");
            setCamera(server, 7.5, gy - 0.5, 4.6, 180.0F, 10.0F);
        } else if (ph == 82) {
            grab(mc, "sleep_sloomber_" + tod + "_largo.png");
            setCamera(server, 0.0, gy + 0.9, -6.5, 180.0F, 8.0F);
        } else if (ph == 96) {
            grab(mc, "sleep_sloomber_" + tod + "_gordo.png");
        }
    }

    private static void tickStageTraitLook(Minecraft mc, IntegratedServer server, int t) {
        var allSp = com.pryuan.mcslime.slime.SlimeSpecies.values();
        String only = System.getenv("MCSLIME_AUDIT_ONLY");
        var all = (only == null || only.isBlank()) ? allSp
                : java.util.Arrays.stream(allSp).filter(x -> java.util.Arrays.asList(only.split(",")).contains(x.getId())).toArray(com.pryuan.mcslime.slime.SlimeSpecies[]::new);
        String at = System.getenv("MCSLIME_AUDIT_TIME");
        String tag = at == null || at.isBlank() ? "" : "_t" + at.trim();
        // 第一隻之前先暖機約 5 秒，鏡頭轉過側面、背面、斜前，等遠處地形載完。
        // 不然第一隻（Pink）這三個角度的地平線下還是灰藍色，審核工具會把側面那條算成身體（「左 +18」）。
        final int STEP = 90, T0 = 120;
        if (t == 18) {
            setTime(server, at == null || at.isBlank() ? 6000 : Integer.parseInt(at.trim()));
            setCamera(server, 3.0, groundY - 0.75, -0.7, 90.0F, 8.0F);
        } else if (t == 50) {
            setCamera(server, 0.0, groundY - 0.5, -3.9, 0.0F, 10.0F);
        } else if (t == 80) {
            setCamera(server, 1.5, groundY - 0.55, 1.5, 135.0F, 20.0F);
        }
        if (t < T0) return;
        int idx = (t - T0) / STEP, ph = (t - T0) % STEP;
        if (idx >= all.length) { if (idx == all.length && ph == 0) mc.stop(); return; }
        var sp = all[idx];
        String id = sp.getId() + tag;
        double gy = groundY;
        if (ph > 2) server.execute(() -> {   // 表情固定成平常，拍出來才能逐版比較
            for (var e : server.overworld().getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40)))
                if (e.getExpression() != SlimeExpression.NEUTRAL) e.setExpression(SlimeExpression.NEUTRAL);
        });
        if (ph == 0) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) e.discard();
                spawnStudioSlime(lv, McSlimeEntities.getSlimeType(sp), 0.0, groundY, 0.0, SlimeExpression.NEUTRAL);
                com.pryuan.mcslime.slime.SlimeSpecies P = com.pryuan.mcslime.slime.SlimeSpecies.PINK;
                com.pryuan.mcslime.slime.SlimeSpecies[][] pairs = {{sp, P}, {P, sp}};
                // MCSLIME_AUDIT_LARGO=tabby,rock,…（材質 session）：Largo 那張改拍「物種主＋這幾隻」排成一排；沒設就照舊配 Pink
                String lpl = System.getenv("MCSLIME_AUDIT_LARGO");
                final boolean largoRow = lpl != null && !lpl.isBlank();
                if (largoRow) pairs = java.util.Arrays.stream(lpl.split(","))
                        .map(s -> new com.pryuan.mcslime.slime.SlimeSpecies[]{sp, com.pryuan.mcslime.slime.SlimeSpecies.byId(s.trim())})
                        .toArray(com.pryuan.mcslime.slime.SlimeSpecies[][]::new);
                for (int i = 0; i < pairs.length; i++) {
                    com.pryuan.mcslime.entity.slime.LargoSlimeEntity lg = McSlimeEntities.LARGO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                    if (lg == null || pairs[i][0] == pairs[i][1]) continue;
                    lg.setSpecies(pairs[i][0]);
                    lg.setSecondarySpecies(pairs[i][1]);
                    lg.setExpression(SlimeExpression.NEUTRAL);
                    lg.setPos(6.0 + i * 3.0, groundY, 0.0);
                    if (largoRow) lg.setPos(9.0 + (i - (pairs.length - 1) / 2.0) * 2.2, groundY, 0.0);
                    lg.setNoAi(true);
                    lg.setYRot(0.0F); lg.setYBodyRot(0.0F); lg.setYHeadRot(0.0F);
                    lv.addFreshEntity(lg);
                }
            });
            setCamera(server, 0.0, gy - 0.9, 2.1, 180.0F, 8.0F);   // 座標是腳的位置，眼睛高 1.62
        } else if (ph == 16) {
            grab(mc, "trait_" + id + "_front.png");
            setCamera(server, 1.5, gy - 0.55, 1.5, 135.0F, 20.0F);
        } else if (ph == 26) {
            grab(mc, "trait_" + id + "_q34.png");
            setCamera(server, 3.0, gy - 0.75, -0.7, 90.0F, 8.0F);
        } else if (ph == 36) {
            grab(mc, "trait_" + id + "_side.png");
            setCamera(server, 0.0, gy - 0.5, -3.9, 0.0F, 10.0F);
        } else if (ph == 46) {
            grab(mc, "trait_" + id + "_back.png");
            setCamera(server, 0.0, gy + 1.4, 1.3, 180.0F, 60.0F);
        } else if (ph == 56) {
            grab(mc, "trait_" + id + "_top.png");
            setCamera(server, 7.5, gy - 0.5, 4.6, 180.0F, 10.0F);
            String lpc = System.getenv("MCSLIME_AUDIT_LARGO");
            if (lpc != null && !lpc.isBlank()) setCamera(server, 9.0, gy - 0.3, 5.0 + 0.7 * (lpc.split(",").length - 2), 180.0F, 6.0F);
        } else if (ph == 58) {
            server.execute(() -> {   // Gordo：五個角度都拍完了才生，Largo、Gordo 那兩張照舊看得到它
                ServerLevel lv = server.overworld();
                var g = McSlimeEntities.GORDO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                if (g != null) {
                    g.setSpecies(sp); g.setFedCount(0);
                    g.setPos(0.0, groundY, -14.0);
                    g.setNoAi(true);
                    g.setYRot(0.0F); g.setYBodyRot(0.0F); g.setYHeadRot(0.0F);
                    lv.addFreshEntity(g);
                }
            });
        } else if (ph == 66) {
            grab(mc, "trait_" + id + "_largo.png");
            setCamera(server, 0.0, gy + 0.9, -6.5, 180.0F, 8.0F);
        } else if (ph == 78) {
            grab(mc, "trait_" + id + "_gordo.png");
        }
    }

    // 材質 session：果凍身體和飾件的彈跳（MCSLIME_CAPTURE_STAGE=trait_jelly；MCSLIME_AUDIT_ONLY=cotton,tabby 指定物種，最多 2 種）。
    // 兩隻並排（NoAI）拍三輪：側身、斜前、矮處（頭上 2 格高有石頭天花板、左邊貼牆，抬到碰天花板）。
    // 每輪：靜止 → 抬到空中（拉長）→ 放回地面 → 落地壓扁、回彈 → 穩定。
    // 材質 session：Tangle 藤蔓抓取（MCSLIME_CAPTURE_STAGE=trait_tangle）。側面看：
    // A 餓的 Tangle（x=-3.5）和 7.5 格外不動的雞（x=4）；B 不餓的 Tangle 和 7.5 格外的 Pink plort（可以變 Largo，不餓也抓）。
    // 每 3 tick 拍一張 tangle_<a|b>_<tick>.png。
    private static void tickStageTraitTangle(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) setTime(server, 6000);
        if (t == 20 || t == 120) {
            final boolean chick = t == 20;
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                var box = new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40);
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box)) e.discard();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) e.discard();
                BaseSlimeEntity s = McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.TANGLE).create(lv, EntitySpawnReason.COMMAND);
                if (s == null) return;
                s.setPos(-3.5, gy, 0.0);
                s.setYRot(-90.0F); s.setYBodyRot(-90.0F); s.setYHeadRot(-90.0F);
                s.setHunger(chick ? 100 : 0);
                lv.addFreshEntity(s);
                if (chick) {
                    var ch = McSlimeEntities.getChickenType(com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN).create(lv, EntitySpawnReason.COMMAND);
                    if (ch != null) {
                        ch.setVariant(com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN);
                        ch.setNoAi(true);
                        ch.setPos(4.0, gy, 0.0); ch.setYRot(90.0F); ch.setYBodyRot(90.0F); ch.setYHeadRot(90.0F);
                        lv.addFreshEntity(ch);
                    }
                } else {
                    var st = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(McSlimeMod.id("pink_plort")));
                    var it = new net.minecraft.world.entity.item.ItemEntity(lv, 4.0, gy, 0.0, st);
                    it.setDeltaMovement(0, 0, 0);
                    it.setPickUpDelay(400);
                    lv.addFreshEntity(it);
                }
            });
            setCamera(server, 0.3, gy + 0.6, 8.2, 180.0F, 6.0F);
        } else if ((t > 20 && t <= 110 || t > 120 && t <= 210) && t % 3 == 0) {
            grab(mc, String.format("tangle_%s_%03d.png", t < 120 ? "a" : "b", t < 120 ? t - 20 : t - 120));
        } else if (t >= 220) {
            tickSpin(mc, server, t, com.pryuan.mcslime.slime.SlimeSpecies.TANGLE, "tangle");
        }
    }

    /** 閃爍檢查（t 從 220 起）：一隻靜止的史萊姆，相機繞一圈（近 2.4 格、遠 8 格），每個角度連拍 3 張 <name>_spin_<near|far>_<角度>_<k>.png。 */
    private static void tickSpin(Minecraft mc, IntegratedServer server, int t, com.pryuan.mcslime.slime.SlimeSpecies species, String name) {
        double gy = groundY;
        if (t == 220) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                var box = new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40);
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box)) e.discard();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) e.discard();
                BaseSlimeEntity s = McSlimeEntities.getSlimeType(species).create(lv, EntitySpawnReason.COMMAND);
                if (s == null) return;
                s.setNoAi(true);
                s.setHunger(0);
                s.setPos(0.0, gy, 0.0);
                lv.addFreshEntity(s);
            });
        } else if (t >= 230 && t < 326) {
            int k = (t - 230) / 8, ph = (t - 230) % 8;
            boolean far = k >= 6;
            float yaw = (k % 6) * 60.0F + 15.0F;
            double d = far ? 8.0 : 2.4, eye = far ? 2.6 : 1.9;   // setCamera 放的是腳，眼睛再高 1.62
            if (ph == 0) setCamera(server, Math.sin(Math.toRadians(yaw)) * d, gy + eye - 1.62, -Math.cos(Math.toRadians(yaw)) * d, yaw, far ? 12.0F : 24.0F);
            else if (ph >= 4 && ph <= 6) grab(mc, String.format("%s_spin_%s_%03d_%d.png", name, far ? "far" : "near", (int) yaw, ph - 4));
        } else if (t == 330) {
            mc.stop();
        }
    }

    private static void tickStageTraitJelly(Minecraft mc, IntegratedServer server, int t) {
        String only = System.getenv("MCSLIME_AUDIT_ONLY");
        String[] ids = (only == null || only.isBlank()) ? new String[]{"pink", "cotton"} : only.split(",");
        double gy = groundY;
        final int T0 = 20, SEQ = 60;
        float[] yaws = {-90.0F, -35.0F, -90.0F};
        String[] views = {"side", "q34", "lowroom"};
        if (t == 18) setTime(server, 6000);
        if (t < T0) return;
        int idx = (t - T0) / SEQ, ph = (t - T0) % SEQ;
        if (idx >= yaws.length) { if (idx == yaws.length && ph == 0) mc.stop(); return; }
        final float yaw = yaws[idx];
        final String v = views[idx];
        final boolean low = "lowroom".equals(v);
        if (ph == 0) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) e.discard();
                if (low) {   // 2 格高的矮處：天花板在地面上 2 格，左邊一道牆
                    for (int x = -4; x <= 4; x++) for (int z = -2; z <= 1; z++)
                        lv.setBlock(new BlockPos(x, groundY + 2, z), Blocks.STONE.defaultBlockState(), 3);
                    for (int y = 0; y <= 2; y++) for (int z = -2; z <= 1; z++)
                        lv.setBlock(new BlockPos(-4, groundY + y, z), Blocks.STONE.defaultBlockState(), 3);
                }
                for (int i = 0; i < Math.min(2, ids.length); i++) {
                    com.pryuan.mcslime.slime.SlimeSpecies sp = null;
                    for (var x : com.pryuan.mcslime.slime.SlimeSpecies.values()) if (x.getId().equals(ids[i].trim())) sp = x;
                    if (sp == null) continue;
                    BaseSlimeEntity s = McSlimeEntities.getSlimeType(sp).create(lv, EntitySpawnReason.COMMAND);
                    if (s == null) continue;
                    s.setPos(low ? (i == 0 ? -2.45 : 1.7) : (i == 0 ? -1.7 : 1.7), gy, 0.0);
                    s.setNoAi(true);
                    s.setExpression(SlimeExpression.NEUTRAL);
                    s.setYRot(yaw); s.setYBodyRot(yaw); s.setYHeadRot(yaw);
                    lv.addFreshEntity(s);
                }
            });
            setCamera(server, 0.0, gy - (low ? 0.6 : 0.3), 4.6, 180.0F, low ? 0.0F : 6.0F);
        } else if (ph == 14) {
            grab(mc, "jelly_" + v + "_0rest.png");
        } else if (ph == 16 || ph == 24) {
            final boolean up = ph == 16;
            server.execute(() -> {
                for (var e : server.overworld().getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) {
                    double top = low ? gy + 2 - e.getBbHeight() : gy + 0.9;   // 矮處：碰撞箱剛好頂到天花板
                    e.setOnGround(!up);
                    e.setDeltaMovement(0, 0, 0);
                    e.teleportTo(e.getX(), up ? top : gy, e.getZ());
                }
            });
        } else if (ph == 22) {
            grab(mc, "jelly_" + v + "_1air.png");
        } else if (ph == 25) {
            grab(mc, "jelly_" + v + "_2land.png");
        } else if (ph == 27) {
            grab(mc, "jelly_" + v + "_3land.png");
        } else if (ph == 30) {
            grab(mc, "jelly_" + v + "_4rebound.png");
        } else if (ph == 36) {
            grab(mc, "jelly_" + v + "_5settle.png");
        } else if (ph == 58 && low) {
            server.execute(() -> {   // 拆掉矮處
                ServerLevel lv = server.overworld();
                for (int x = -4; x <= 4; x++) for (int z = -2; z <= 1; z++) for (int y = 0; y <= 2; y++)
                    lv.setBlock(new BlockPos(x, groundY + y, z), Blocks.AIR.defaultBlockState(), 3);
            });
        }
    }

    // 材質 session：Twin（MCSLIME_CAPTURE_STAGE=trait_twin）。粉紅版（x=-1.6）和藍版（x=+1.6）並排，NoAI：
    // 白天正面、斜前、兩側、背面、上方，再換成晚上（灰色迷宮是暗的）拍正面和背面；最後 Twin Gordo。
    private static void tickStageTraitTwin(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) setTime(server, 6000);
        if (t == 20) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) e.discard();
                var type = McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.TWIN);
                for (int i = 0; i < 2; i++) {
                    BaseSlimeEntity s = type.create(lv, EntitySpawnReason.COMMAND);
                    if (s == null) continue;
                    s.setPos(i == 0 ? -1.6 : 1.6, groundY, 0.0);
                    s.setNoAi(true);
                    s.setTwinBlue(i == 1);
                    s.setExpression(SlimeExpression.NEUTRAL);
                    s.setYRot(0.0F); s.setYBodyRot(0.0F); s.setYHeadRot(0.0F);
                    lv.addFreshEntity(s);
                }
                var g = McSlimeEntities.GORDO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                if (g != null) {
                    g.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.TWIN); g.setFedCount(0);
                    g.setPos(0.0, groundY, -16.0);
                    g.setNoAi(true);
                    g.setYRot(0.0F); g.setYBodyRot(0.0F); g.setYHeadRot(0.0F);
                    lv.addFreshEntity(g);
                }
            });
            setCamera(server, 0.0, gy - 0.5, 4.2, 180.0F, 6.0F);
        } else if (t == 40) {
            grab(mc, "twin_look_front.png");
            setCamera(server, 3.6, gy - 0.4, 3.2, 135.0F, 12.0F);
        } else if (t == 48) {
            grab(mc, "twin_look_q34.png");
            setCamera(server, 4.4, gy - 0.6, -0.4, 90.0F, 6.0F);
        } else if (t == 56) {
            grab(mc, "twin_look_side.png");    // 藍版的左側（粉紅版在後面）
            setCamera(server, -4.4, gy - 0.6, -0.4, 270.0F, 6.0F);
        } else if (t == 64) {
            grab(mc, "twin_look_side2.png");   // 粉紅版的右側
            setCamera(server, 0.0, gy - 0.4, -4.4, 0.0F, 8.0F);
        } else if (t == 72) {
            grab(mc, "twin_look_back.png");
            setCamera(server, 0.0, gy + 1.6, 1.4, 180.0F, 62.0F);
        } else if (t == 80) {
            grab(mc, "twin_look_top.png");
            setTime(server, 18000);
            setCamera(server, 0.0, gy - 0.5, 4.2, 180.0F, 6.0F);
        } else if (t == 92) {
            grab(mc, "twin_look_night.png");
            setCamera(server, 0.0, gy - 0.4, -4.4, 0.0F, 8.0F);
        } else if (t == 100) {
            grab(mc, "twin_look_nightback.png");
            setTime(server, 6000);
            setCamera(server, 0.0, gy + 0.9, -8.5, 180.0F, 8.0F);
        } else if (t == 112) {
            grab(mc, "twin_look_gordo.png");
        } else if (t == 116) {
            mc.stop();
        }
    }

    // 材質 session：Ringtail 石化（MCSLIME_CAPTURE_STAGE=trait_stone）。正午太陽下：
    // 中間一隻直接設成石像（拍正面、斜前、側面、背面、上方）；x=5 一隻有 AI 的在太陽下慢慢變石頭（拍 3 個階段）；
    // z=-14 一隻 Ringtail Gordo（有 AI 才會石化）。
    private static void tickStageTraitStone(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) setTime(server, 6000);
        if (t == 20) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) e.discard();
                var type = McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.RINGTAIL);
                spawnStudioSlime(lv, type, 0.0, groundY, 0.0, SlimeExpression.SLEEPING);
                for (var e : lv.getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-1, gy - 1, -1, 1, gy + 2, 1))) e.setPetrified(true);
                var g = McSlimeEntities.GORDO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                if (g != null) {
                    g.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.RINGTAIL); g.setFedCount(0);
                    g.setPos(0.0, groundY, -14.0);
                    g.setYRot(0.0F); g.setYBodyRot(0.0F); g.setYHeadRot(0.0F);
                    lv.addFreshEntity(g);
                }
                // 對照：x=-12 一隻頭上有石頭擋太陽的 Ringtail Gordo（不會石化）
                var g2 = McSlimeEntities.GORDO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                if (g2 != null) {
                    g2.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.RINGTAIL); g2.setFedCount(0);
                    g2.setPos(-12.0, groundY, -14.0);
                    g2.setYRot(0.0F); g2.setYBodyRot(0.0F); g2.setYHeadRot(0.0F);
                    lv.addFreshEntity(g2);
                    lv.setBlockAndUpdate(net.minecraft.core.BlockPos.containing(-12.0, groundY + 16.0, -14.0), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                }
                // 石化的 Ringtail Largo（x=-20..-26）：Ringtail＋Pink、Pink＋Ringtail、Ringtail＋Rock
                com.pryuan.mcslime.slime.SlimeSpecies R = com.pryuan.mcslime.slime.SlimeSpecies.RINGTAIL;
                com.pryuan.mcslime.slime.SlimeSpecies[][] lp = {{R, com.pryuan.mcslime.slime.SlimeSpecies.PINK},
                        {com.pryuan.mcslime.slime.SlimeSpecies.PINK, R}, {R, com.pryuan.mcslime.slime.SlimeSpecies.ROCK}};
                for (int i = 0; i < lp.length; i++) {
                    com.pryuan.mcslime.entity.slime.LargoSlimeEntity lg = McSlimeEntities.LARGO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                    if (lg == null) continue;
                    lg.setSpecies(lp[i][0]);
                    lg.setSecondarySpecies(lp[i][1]);
                    lg.setPos(-20.0 - i * 3.0, groundY, 0.0);
                    lg.setNoAi(true);
                    lg.setYRot(0.0F); lg.setYBodyRot(0.0F); lg.setYHeadRot(0.0F);
                    lv.addFreshEntity(lg);
                    lg.setPetrified(true);
                }
            });
            setCamera(server, 0.0, gy - 0.9, 2.1, 180.0F, 8.0F);
        } else if (t == 40) {
            grab(mc, "stone_ringtail_front.png");
            setCamera(server, 1.5, gy - 0.55, 1.5, 135.0F, 20.0F);
        } else if (t == 50) {
            grab(mc, "stone_ringtail_q34.png");
            setCamera(server, 3.0, gy - 0.75, -0.7, 90.0F, 8.0F);
        } else if (t == 60) {
            grab(mc, "stone_ringtail_side.png");
            setCamera(server, 0.0, gy - 0.5, -3.9, 0.0F, 10.0F);
        } else if (t == 70) {
            grab(mc, "stone_ringtail_back.png");
            setCamera(server, 0.0, gy + 1.4, 1.3, 180.0F, 60.0F);
        } else if (t == 80) {
            grab(mc, "stone_ringtail_top.png");
            server.execute(() -> {   // 變石頭的過程：有 AI 的一隻放在 x=5，鏡頭從斜前方看
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-1, gy - 1, -1, 1, gy + 2, 1))) e.discard();
                BaseSlimeEntity s = McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.RINGTAIL).create(lv, EntitySpawnReason.COMMAND);
                if (s != null) {
                    s.setPos(5.0, groundY, 0.0);
                    s.setYRot(0.0F); s.setYBodyRot(0.0F); s.setYHeadRot(0.0F);
                    var spd = s.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                    if (spd != null) spd.setBaseValue(0.0);   // 留在鏡頭裡
                    lv.addFreshEntity(s);
                }
            });
            setCamera(server, 6.4, gy - 0.6, 1.9, 145.0F, 12.0F);
        } else if (t == 82 || t == 102 || t == 122 || t == 158) {   // 鏡頭跟著那隻會跳的史萊姆
            var ents = server.overworld().getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-1, gy - 2, -12, 16, gy + 4, 12));
            if (!ents.isEmpty()) {
                var e = ents.get(0);
                setCamera(server, e.getX() + 1.4, gy - 0.6, e.getZ() + 1.9, 145.0F, 12.0F);
            }
        } else if (t == 84 || t == 104 || t == 124 || t == 160) {
            grab(mc, "stone_ringtail_turn" + (t - 80) + ".png");
            if (t == 160) setCamera(server, 0.0, gy + 0.9, -6.5, 180.0F, 8.0F);
        } else if (t == 175) {
            grab(mc, "stone_ringtail_gordo.png");
            setCamera(server, 5.3, gy + 0.6, -8.7, 135.0F, 10.0F);
        } else if (t == 182) {
            grab(mc, "stone_ringtail_gordoq34.png");
            setCamera(server, 7.5, gy + 0.6, -15.0, 90.0F, 8.0F);
        } else if (t == 189) {
            grab(mc, "stone_ringtail_gordoside.png");
            setCamera(server, -12.0, gy + 0.9, -6.5, 180.0F, 8.0F);
        } else if (t == 196) {
            grab(mc, "stone_ringtail_gordolive.png");
            setCamera(server, -6.7, gy + 0.6, -8.7, 135.0F, 10.0F);
        } else if (t == 203) {
            grab(mc, "stone_ringtail_gordoliveq34.png");
            setCamera(server, -21.5, gy + 0.4, 6.5, 167.0F, 10.0F);
        } else if (t == 210) {
            grab(mc, "stone_ringtail_largos.png");
        } else if (t == 214) {
            mc.stop();
        }
    }

    // 材質 session：Mosaic 玻璃磁磚身體（MCSLIME_CAPTURE_STAGE=mosaic_look）。
    // 和 Pink／Tabby 並排比大小；Largo（Mosaic 主、Mosaic 副、無 Mosaic 對照）；Mosaic 特寫四個角度；
    // 水裡、水池前、玻璃牆後；最後一張夜景。
    private static void tickStageMosaicLook(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                int g = groundY;
                // 水池 x 8..12、z -2..2：兩格深（地面那層也挖成水），上面一圈玻璃擋水
                for (int x = 7; x <= 13; x++) for (int z = -3; z <= 3; z++) {
                    boolean rim = x == 7 || x == 13 || z == -3 || z == 3;
                    if (rim) lv.setBlock(new net.minecraft.core.BlockPos(x, g, z), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
                    else {
                        lv.setBlock(new net.minecraft.core.BlockPos(x, g - 1, z), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);
                        lv.setBlock(new net.minecraft.core.BlockPos(x, g, z), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);
                    }
                }
                // 玻璃牆 x 15..21、z 1，兩格高
                for (int x = 15; x <= 21; x++) for (int y = 0; y < 2; y++)
                    lv.setBlock(new net.minecraft.core.BlockPos(x, g + y, 1), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
            });
        } else if (t == 18) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                spawnStudioSlime(lv, McSlimeEntities.PINK_SLIME.get(), -2.0, groundY, 0.0, SlimeExpression.NEUTRAL);
                spawnStudioSlime(lv, McSlimeEntities.TABBY_SLIME.get(), 0.0, groundY, 0.0, SlimeExpression.NEUTRAL);
                spawnStudioSlime(lv, McSlimeEntities.MOSAIC_SLIME.get(), 2.0, groundY, 0.0, SlimeExpression.HAPPY);
                com.pryuan.mcslime.slime.SlimeSpecies P = com.pryuan.mcslime.slime.SlimeSpecies.PINK, M = com.pryuan.mcslime.slime.SlimeSpecies.MOSAIC;
                com.pryuan.mcslime.slime.SlimeSpecies[][] pairs = {{M, P}, {P, M}, {com.pryuan.mcslime.slime.SlimeSpecies.HUNTER, P}};
                for (int i = 0; i < pairs.length; i++) {
                    com.pryuan.mcslime.entity.slime.LargoSlimeEntity lg = McSlimeEntities.LARGO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                    if (lg == null) continue;
                    lg.setSpecies(pairs[i][0]);
                    lg.setSecondarySpecies(pairs[i][1]);
                    lg.setExpression(SlimeExpression.NEUTRAL);
                    lg.setPos(-2.6 + i * 2.6, groundY, -3.0);
                    lg.setNoAi(true);
                    lg.setYRot(0.0F); lg.setYBodyRot(0.0F); lg.setYHeadRot(0.0F);
                    lv.addFreshEntity(lg);
                }
                spawnStudioSlime(lv, McSlimeEntities.MOSAIC_SLIME.get(), 10.0, groundY - 1, 0.0, SlimeExpression.NEUTRAL);   // 水裡
                spawnStudioSlime(lv, McSlimeEntities.MOSAIC_SLIME.get(), 10.0, groundY, 4.4, SlimeExpression.NEUTRAL);      // 水池前
                spawnStudioSlime(lv, McSlimeEntities.MOSAIC_SLIME.get(), 17.5, groundY, 0.0, SlimeExpression.NEUTRAL);      // 玻璃牆後
                spawnStudioSlime(lv, McSlimeEntities.PINK_SLIME.get(), 19.5, groundY, 0.0, SlimeExpression.NEUTRAL);
            });
            setCamera(server, 0.0, gy - 0.3, 4.6, 180.0F, 8.0F);
        } else if (t == 50) {
            grab(mc, "mosaic_lineup_front.png");
            setCamera(server, 4.6, gy + 0.6, 3.6, 135.0F, 18.0F);
        } else if (t == 60) {
            grab(mc, "mosaic_lineup_q34.png");
            setCamera(server, 0.0, gy + 0.2, -8.0, 0.0F, 10.0F);
        } else if (t == 70) {
            grab(mc, "mosaic_lineup_back.png");
            setCamera(server, 2.0, gy - 0.9, 1.7, 180.0F, 8.0F);
        } else if (t == 80) {
            grab(mc, "mosaic_close_front.png");
            setCamera(server, 3.8, gy - 0.9, 0.0, 90.0F, 8.0F);
        } else if (t == 90) {
            grab(mc, "mosaic_close_side.png");
            setCamera(server, 2.0, gy + 0.6, 0.9, 180.0F, 62.0F);
        } else if (t == 100) {
            grab(mc, "mosaic_close_top.png");
            setCamera(server, 2.0, gy - 0.9, -1.7, 0.0F, 8.0F);
        } else if (t == 110) {
            grab(mc, "mosaic_close_back.png");
            setCamera(server, 10.0, gy - 0.2, 7.2, 180.0F, 14.0F);
        } else if (t == 120) {
            grab(mc, "mosaic_water.png");
            setCamera(server, 10.0, gy + 0.9, 3.4, 180.0F, 48.0F);
        } else if (t == 130) {
            grab(mc, "mosaic_in_water.png");
            setCamera(server, 18.5, gy - 0.3, 4.0, 180.0F, 8.0F);
        } else if (t == 140) {
            grab(mc, "mosaic_glass.png");
            setTime(server, 18000);
            setCamera(server, 0.0, gy - 0.3, 4.6, 180.0F, 8.0F);
        } else if (t == 160) {
            grab(mc, "mosaic_lineup_night.png");
        } else if (t == 166) {
            mc.stop();
        }
    }

    // 材質 session：別的史萊姆套用 Mosaic 特徵（MCSLIME_CAPTURE_STAGE=mosaic_largos）。
    // 第一排 x -6.5..6.5：Mosaic 當副種族（Tabby、Hunter、Boom、Honey、Rock、Phosphor）；
    // 第二排 x 21..31：Mosaic 當主種族（×Tabby、×Batty、×Rock、×Flutter、×Cotton）；x 46：Mosaic Gordo。
    private static void tickStageMosaicLargos(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        com.pryuan.mcslime.slime.SlimeSpecies M = com.pryuan.mcslime.slime.SlimeSpecies.MOSAIC;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                com.pryuan.mcslime.slime.SlimeSpecies[] a = {com.pryuan.mcslime.slime.SlimeSpecies.TABBY, com.pryuan.mcslime.slime.SlimeSpecies.HUNTER,
                        com.pryuan.mcslime.slime.SlimeSpecies.BOOM, com.pryuan.mcslime.slime.SlimeSpecies.HONEY,
                        com.pryuan.mcslime.slime.SlimeSpecies.ROCK, com.pryuan.mcslime.slime.SlimeSpecies.PHOSPHOR};
                com.pryuan.mcslime.slime.SlimeSpecies[] b = {com.pryuan.mcslime.slime.SlimeSpecies.TABBY, com.pryuan.mcslime.slime.SlimeSpecies.BATTY,
                        com.pryuan.mcslime.slime.SlimeSpecies.ROCK, com.pryuan.mcslime.slime.SlimeSpecies.FLUTTER,
                        com.pryuan.mcslime.slime.SlimeSpecies.COTTON};
                for (int i = 0; i < a.length + b.length; i++) {
                    com.pryuan.mcslime.entity.slime.LargoSlimeEntity lg = McSlimeEntities.LARGO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                    if (lg == null) continue;
                    boolean first = i < a.length;
                    lg.setSpecies(first ? a[i] : M);
                    lg.setSecondarySpecies(first ? M : b[i - a.length]);
                    lg.setExpression(SlimeExpression.NEUTRAL);
                    lg.setPos(first ? -6.5 + i * 2.6 : 21.0 + (i - a.length) * 2.6, groundY, 0.0);
                    lg.setNoAi(true);
                    lg.setYRot(0.0F); lg.setYBodyRot(0.0F); lg.setYHeadRot(0.0F);
                    lv.addFreshEntity(lg);
                }
                var g = McSlimeEntities.GORDO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                if (g != null) {
                    g.setSpecies(M); g.setFedCount(0);
                    g.setPos(46.0, groundY, 0.0);
                    g.setNoAi(true);
                    g.setYRot(0.0F); g.setYBodyRot(0.0F); g.setYHeadRot(0.0F);
                    lv.addFreshEntity(g);
                }
            });
            setCamera(server, 0.0, gy + 0.4, 8.6, 180.0F, 10.0F);
        } else if (t == 50) {
            grab(mc, "mosaic_largo_sec_all.png");
            setCamera(server, -3.9, gy - 0.1, 4.4, 180.0F, 8.0F);
        } else if (t == 60) {
            grab(mc, "mosaic_largo_sec_left.png");
            setCamera(server, 3.9, gy - 0.1, 4.4, 180.0F, 8.0F);
        } else if (t == 70) {
            grab(mc, "mosaic_largo_sec_right.png");
            setCamera(server, 5.0, gy + 1.6, 6.4, 145.0F, 20.0F);
        } else if (t == 80) {
            grab(mc, "mosaic_largo_sec_q34.png");
            setCamera(server, 26.2, gy + 0.4, 8.0, 180.0F, 10.0F);
        } else if (t == 90) {
            grab(mc, "mosaic_largo_pri_all.png");
            setCamera(server, 23.6, gy - 0.1, 4.4, 180.0F, 8.0F);
        } else if (t == 100) {
            grab(mc, "mosaic_largo_pri_left.png");
            setCamera(server, 29.7, gy - 0.1, 4.4, 180.0F, 8.0F);
        } else if (t == 110) {
            grab(mc, "mosaic_largo_pri_right.png");
            setCamera(server, 46.0, gy + 0.6, 8.5, 180.0F, 6.0F);
        } else if (t == 120) {
            grab(mc, "mosaic_largo_gordo.png");
        } else if (t == 126) {
            mc.stop();
        }
    }

    // Partner：全物種外觀核對（每種：史萊姆正面 + Gordo 正面），-Dmcslime.captureStage=audit_all
    private static void tickStageAuditAll(Minecraft mc, IntegratedServer server, int t) {
        var allSp = com.pryuan.mcslime.slime.SlimeSpecies.values();
        String only = System.getenv("MCSLIME_AUDIT_ONLY");
        var all = (only == null || only.isBlank()) ? allSp
                : java.util.Arrays.stream(allSp).filter(x -> java.util.Arrays.asList(only.split(",")).contains(x.getId())).toArray(com.pryuan.mcslime.slime.SlimeSpecies[]::new);
        final int STEP = 28, T0 = 20;
        String at = System.getenv("MCSLIME_AUDIT_TIME");   // optional: e.g. 18000 for a night shot
        if (t == 18) setTime(server, at == null || at.isBlank() ? 6000 : Integer.parseInt(at.trim()));
        // 單獨核對 Crystal 時，提早放幾叢地上晶簇方塊（區塊重建需要時間）
        if (t == 4 && all.length <= 3 && java.util.Arrays.asList(all).contains(com.pryuan.mcslime.slime.SlimeSpecies.CRYSTAL)) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (double[] o : new double[][]{{-2.4, -0.6}, {-0.8, -0.9}, {0.8, -0.6}, {2.4, -0.9}})
                    lv.setBlock(net.minecraft.core.BlockPos.containing(o[0], groundY, o[1]),
                            com.pryuan.mcslime.registry.McSlimeBlocks.CRYSTAL_SPIKE.get().defaultBlockState(), 3);
            });
        }
        if (BURN_ZONE != null && t > 4 && t % 40 == 0) server.execute(() -> {
            ServerLevel lv = server.overworld();
            var c = com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorPos(lv, BURN_ZONE);
            int items = lv.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, com.pryuan.mcslime.ranch.IncineratorSpace.bounds(BURN_ZONE)).size();
            try { java.nio.file.Files.writeString(java.nio.file.Path.of("/tmp/burntest.log"), "[BURNTEST] t=" + t + " items=" + items + " be=" + (lv.getBlockEntity(c) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity b ? b.getAshStored() + "/" + b.getAshLayers() : "none") + "\n", java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND); } catch (Exception ex) {}
        });
        // 單獨核對 Fire 時，旁邊擺焚化爐＋灰燼槽（有灰燼）
        if (t == 4 && all.length <= 3 && java.util.Arrays.asList(all).contains(com.pryuan.mcslime.slime.SlimeSpecies.FIRE)) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                // 焚化空間：方形圍欄升級成焚化爐（中央焚化爐柱＋餘燼地板＋白藍矮牆），裡面放一個灰燼槽
                boolean incMinimal = System.getenv("MCSLIME_INC_MINIMAL") != null;
                var zone = incMinimal
                        ? com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.circle(4.2, -6.0, 3.6, groundY, 2, false, false, false)
                                .withIncinerator(true).withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.DECOR_MODE, true)
                        : com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(
                                new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(0.8, -9.0),
                                new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(7.5, -9.0),
                                new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(7.5, -3.0),
                                new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(0.8, -3.0)), groundY, 2, false, false, false).withIncinerator(true);
                if (System.getenv("MCSLIME_INC_SHAPE") != null) {   // irregular shape: L with a slanted wall, on a stepped floor
                    zone = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(
                            new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(0.8, -9.3), new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(7.6, -9.3),
                            new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(7.6, -5.6), new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(4.3, -3.2),
                            new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(0.8, -3.2)), groundY, 2, false, false, false).withIncinerator(true);
                    for (int sz = -10; sz <= -9; sz++) for (int sx = 0; sx <= 1; sx++)   // a rise under the north-west post, so the curb height varies
                        lv.setBlock(net.minecraft.core.BlockPos.containing(sx + 0.5, groundY, sz + 0.5), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 3);
                    for (int sx = 1; sx <= 2; sx++) for (int sz = -8; sz <= -7; sz++)
                        lv.setBlock(net.minecraft.core.BlockPos.containing(sx + 0.5, groundY, sz + 0.5), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 3);   // a one-block rise inside
                }
                com.pryuan.mcslime.ranch.CorralZoneSavedData.get(lv).addZone(zone);
                com.pryuan.mcslime.ranch.IncineratorSpace.placeCenter(lv, zone);
                if (System.getenv("MCSLIME_INC_ASH") != null && lv.getBlockEntity(com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorPos(lv, zone)) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity ibe)
                    ibe.addAsh(Integer.parseInt(System.getenv("MCSLIME_INC_ASH")));
                if (incMinimal) {
                    for (int gx = 1; gx <= 7; gx++) {
                        for (int gz = -9; gz <= -3; gz++) {
                            double d = Math.hypot(gx + 0.5 - 4.2, gz + 0.5 + 6.0);
                            if (d > 1.1 && d < 2.8) {
                                int layers = 2 + ((Math.abs(gx * 7 + gz * 13)) % 4);
                                var ap = net.minecraft.core.BlockPos.containing(gx + 0.5, groundY, gz + 0.5);
                                for (int k = 0; k < layers; k++) com.pryuan.mcslime.block.AshLayerBlock.addLayer(lv, ap, com.pryuan.mcslime.registry.McSlimeBlocks.ASH_LAYER.get());
                            }
                        }
                    }
                }
                if (System.getenv("MCSLIME_INC_COLLECTOR") != null)   // SR2 variant with the Plort Collector
                    com.pryuan.mcslime.ranch.CorralDevices.place(lv, zone, com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR);
                if (System.getenv("MCSLIME_INC_BURN") != null) {   // end-to-end: food lying on the ember floor must burn into ash layers
                    int n = Integer.parseInt(System.getenv("MCSLIME_INC_BURN"));
                    for (int i = 0; i < n; i++)
                        lv.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(lv, 2.5 + (i % 4) * 1.2, groundY + 1.0, -8.0 + (i / 4) * 1.2,
                                new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.POGOFRUIT.get(), 8)));
                    BURN_ZONE = zone;
                }
                // ash on the ground just outside the curb: layers 1..4 and a full block
                for (int i = 0; i < 4; i++) {
                    var ap = net.minecraft.core.BlockPos.containing(-1.0 + i, groundY, -1.0);
                    for (int k = 0; k < new int[]{1, 4, 9, 16}[i]; k++) com.pryuan.mcslime.block.AshLayerBlock.addLayer(lv, ap, com.pryuan.mcslime.registry.McSlimeBlocks.ASH_LAYER.get());
                }
                com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(lv);
            });
        }
        // 第 3 步牧場建築：左邊雞舍（春草＋維他命燈＋長老收集器）、右邊池塘、中間筒倉，MCSLIME_RANCH3=1
        // Step 4/5 review: three Gordo Snares (empty / baited), Tangles with pods, a feral Hunter Largo. MCSLIME_STEP45=1
        if (t == 4 && System.getenv("MCSLIME_STEP45") != null) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                var snares = java.util.List.of(com.pryuan.mcslime.registry.McSlimeBlocks.NOVICE_GORDO_SNARE.get(),
                        com.pryuan.mcslime.registry.McSlimeBlocks.ADVANCED_GORDO_SNARE.get(), com.pryuan.mcslime.registry.McSlimeBlocks.MASTER_GORDO_SNARE.get());
                for (int i = 0; i < 3; i++) {
                    var p = net.minecraft.core.BlockPos.containing(-1.5 + i * 1.5, groundY, -1.5);
                    lv.setBlock(p, snares.get(i).defaultBlockState().setValue(com.pryuan.mcslime.block.GordoSnareBlock.BAITED, i > 0), 3);
                }
                for (int[] ap : new int[][]{{-2, -3, 1}, {-1, -3, 4}, {0, -3, 9}, {1, -3, 16}, {-1, -2, 2}, {0, -2, 6}})   // ash layers: x, z, height
                    for (int k = 0; k < ap[2]; k++) com.pryuan.mcslime.block.AshLayerBlock.addLayer(lv, net.minecraft.core.BlockPos.containing(ap[0] + 0.5, groundY, ap[1] + 0.5), com.pryuan.mcslime.registry.McSlimeBlocks.ASH_LAYER.get());
                lv.setBlock(net.minecraft.core.BlockPos.containing(2.5, groundY, -2.5), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);   // a wall beside the 16-high ash
                lv.setBlock(net.minecraft.core.BlockPos.containing(-2.5, groundY - 1, -2.5), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);   // a step down beside the 1-high ash
                for (int i = 0; i < 3; i++) {
                    BaseSlimeEntity tg = McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.TANGLE).create(lv, EntitySpawnReason.COMMAND);
                    if (tg == null) continue;
                    tg.setPos(-2.6 + i * 2.6, groundY, -5.0); tg.setNoAi(true); tg.setHunger(0);
                    tg.setYRot(0.0F); tg.setYBodyRot(0.0F); tg.setYHeadRot(0.0F);
                    tg.setTangleBud(i + 1);
                    lv.addFreshEntity(tg);
                }
                var largo = McSlimeEntities.LARGO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                if (largo != null) {
                    largo.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.HUNTER);
                    largo.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.PINK);
                    largo.setPos(4.5, groundY, -8.5); largo.setNoAi(true); largo.setFeral(true);
                    largo.setExpression(SlimeExpression.FERAL);
                    largo.setYRot(0.0F); largo.setYBodyRot(0.0F); largo.setYHeadRot(0.0F);
                    lv.addFreshEntity(largo);
                }
            });
        }
        if (System.getenv("MCSLIME_STEP45") != null) {
            double g = groundY;
            switch (t) {
                case 30 -> setCamera(server, 0.0, g + 1.1, 1.6, 180.0F, 28.0F);
                case 42 -> { grab(mc, "step45_snares.png"); setCamera(server, 0.0, g + 1.4, -1.0, 180.0F, 14.0F); }
                case 54 -> { grab(mc, "step45_tangle.png"); setCamera(server, 4.5, g + 1.5, -4.4, 180.0F, 12.0F); }
                case 66 -> grab(mc, "step45_feral.png");
                case 68 -> mc.stop();
                default -> { }
            }
            if (t > 4) return;
        }
        if (t == 4 && System.getenv("MCSLIME_RANCH3") != null) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                var V = (java.util.function.BiFunction<Double, Double, com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D>) com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D::new;
                var coop = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(-8.5, -10.0), V.apply(-1.5, -10.0), V.apply(-1.5, -3.0), V.apply(-8.5, -3.0)),
                                groundY, 1, false, false, false)
                        .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.COOP, true)
                        .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.SPRING_GRASS, true)
                        .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.VITAMIZER, true)
                        .withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.ELDER_COLLECTOR, true)
                        .withElderStored(3);
                var pond = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(java.util.List.of(V.apply(0.8, -10.0), V.apply(7.5, -10.0), V.apply(7.5, -3.0), V.apply(0.8, -3.0)),
                        groundY, 1, false, false, false).withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.POND, true);
                var d = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(lv);
                d.addZone(coop); d.addZone(pond);
                com.pryuan.mcslime.ranch.PondSpace.fill(lv, pond);
                String[] vs = {com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN, com.pryuan.mcslime.entity.chicken.SRChickenEntity.ROOSTRO,
                        com.pryuan.mcslime.entity.chicken.SRChickenEntity.CHICKADOO, com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN};
                for (int i = 0; i < vs.length; i++) {
                    var ch = McSlimeEntities.getChickenType(vs[i]).create(lv, EntitySpawnReason.COMMAND);
                    if (ch == null) continue;
                    ch.setVariant(vs[i]); ch.setNoAi(true);
                    ch.setPos(-6.8 + i * 1.2, groundY, -4.6 - (i % 2) * 0.8); ch.setYRot(180.0F); ch.setYBodyRot(180.0F); ch.setYHeadRot(180.0F);
                    lv.addFreshEntity(ch);
                }
                var sp = net.minecraft.core.BlockPos.containing(-0.4, groundY, -9.0);
                com.pryuan.mcslime.block.SiloBlock.placeWhole(lv, sp, net.minecraft.core.Direction.SOUTH, 4);
                if (lv.getBlockEntity(sp) instanceof com.pryuan.mcslime.block.SiloBlockEntity silo) {
                    silo.insert(new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get(), 64));
                    silo.insert(new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get(), 23));
                    for (int k = 0; k < 3; k++) silo.insert(new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.POGOFRUIT.get(), 10));
                }
                com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(lv);
            });
        }
        if (System.getenv("MCSLIME_INCSHOT") != null) {   // close shots of the incinerator space (with MCSLIME_AUDIT_ONLY=fire)
            double g = groundY;
            switch (t) {
                case 30 -> setCamera(server, 4.15, g + 0.9, -1.9, 180.0F, 4.0F);
                case 42 -> { grab(mc, "inc_column.png"); setCamera(server, 4.15, g + 2.4, -3.2, 180.0F, 40.0F); }
                case 54 -> { grab(mc, "inc_floor.png"); setCamera(server, 4.75, g + 1.1, -4.0, 158.0F, 24.0F); }
                case 60 -> { grab(mc, "inc_base1.png"); setCamera(server, 3.4, g + 0.8, -4.3, 202.0F, 20.0F); }
                case 61 -> { grab(mc, "inc_base2.png"); setCamera(server, 4.15, g + 0.55, -4.4, 180.0F, 18.0F); }
                case 62 -> { grab(mc, "inc_base3.png"); setCamera(server, 8.6, g + 2.2, -1.3, 141.0F, 20.0F); }
                case 66 -> { grab(mc, "inc_wide.png"); setCamera(server, 6.6, g + 1.2, -3.6, 141.0F, 30.0F); }
                case 70 -> grab(mc, "inc_legs.png");
                case 72 -> mc.stop();
                default -> { }
            }
            return;
        }
        if (System.getenv("MCSLIME_RANCH3") != null) {   // own camera path for the ranch buildings
            double g = groundY;
            switch (t) {
                case 30 -> setCamera(server, -0.3, g + 6.5, 3.5, 180.0F, 38.0F);
                case 52 -> { grab(mc, "ranch3_overview.png"); setCamera(server, -5.0, g + 2.6, -0.6, 180.0F, 22.0F); }
                case 74 -> { grab(mc, "ranch3_coop.png"); setCamera(server, -0.5, g - 0.7, -6.3, 180.0F, 14.0F); }
                case 96 -> { grab(mc, "ranch3_silo.png"); setCamera(server, 4.2, g + 3.0, -0.8, 180.0F, 30.0F); }
                case 118 -> { grab(mc, "ranch3_pond.png"); setCamera(server, -5.0, g - 0.5, -6.2, 0.0F, 6.0F); }
                case 134 -> grab(mc, "ranch3_tv1.png");
                case 142 -> grab(mc, "ranch3_tv2.png");
                case 146 -> mc.stop();
                default -> { }
            }
            return;
        }
        int idx = (t - T0) / STEP, ph = (t - T0) % STEP;
        if (t < T0) return;
        if (idx >= all.length) { if (idx == all.length && ph == 0) mc.stop(); return; }
        var sp = all[idx];
        String id = sp.getId();
        double gy = groundY;
        if (ph == 0) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) e.discard();
                if (System.getenv("MCSLIME_AUDIT_FACES") != null) {
                    // 表情對照列：平常／開心／進食張嘴／驚訝／生氣
                    SlimeExpression[] ex = {SlimeExpression.NEUTRAL, SlimeExpression.HAPPY, SlimeExpression.FEEDING, SlimeExpression.SURPRISED, SlimeExpression.AGITATED};
                    for (int k = 0; k < ex.length; k++)
                        spawnStudioSlime(lv, McSlimeEntities.getSlimeType(sp), -3.2 + k * 1.6, groundY, 0.0, ex[k]);
                } else
                spawnStudioSlime(lv, McSlimeEntities.getSlimeType(sp), 0.0, groundY, 0.0, SlimeExpression.NEUTRAL);
                var g = McSlimeEntities.GORDO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                if (g != null) {
                    g.setSpecies(sp); g.setFedCount(0);
                    g.setPos(0.0, groundY, -14.0);
                    g.setNoAi(true);
                    g.setYRot(0.0F); g.setYBodyRot(0.0F); g.setYHeadRot(0.0F);
                    lv.addFreshEntity(g);
                }
            });
            if (System.getenv("MCSLIME_AUDIT_FACES") != null) setCamera(server, 0.0, gy + 0.2, 4.2, 180.0F, 6.0F);
            else if (System.getenv("MCSLIME_AUDIT_CLOSE") != null) setCamera(server, 0.0, gy + 0.3, 2.3, 180.0F, 14.0F);
            else if (System.getenv("MCSLIME_TANGLE_VINE") != null) setCamera(server, 2.5, gy + 0.95, 2.9, 136.0F, 22.0F);
            else setCamera(server, 0.0, gy - 0.1, 2.6, 180.0F, 6.0F);
        } else if (ph >= 6 && ph < 14 && System.getenv("MCSLIME_TANGLE_VINE") != null && mc.level != null) {
            for (var s : mc.level.getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-4, gy - 2, -4, 4, gy + 4, 4))) {
                s.clientTangleVineTicks = 10; // hold exact peak reach across render frames before grab
            }
        } else if (ph == 14) {
            grab(mc, "audit_" + id + "_slime.png");
            setCamera(server, 0.0, gy + 0.9, -6.5, 180.0F, 8.0F);
        } else if (ph == 26) {
            grab(mc, "audit_" + id + "_gordo.png");
        }
    }

    // Partner：Hyper 發射飛行（蓄力 → 飛行 → 落地、旁邊的朋友轉頭看），-Dmcslime.captureStage=review_hyperlaunch
    private static BaseSlimeEntity hyperFlyer;
    private static double hyperStartX, hyperStartZ, hyperMaxDist;
    private static boolean hyperInFlight;

    private static void tickStageHyperLaunch(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (int i = 0; i < 3; i++) {
                    BaseSlimeEntity f = McSlimeEntities.PINK_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                    if (f == null) continue;
                    f.setPos(-2.5 + i * 2.5, groundY, 3.0);
                    f.setYRot(0.0F);
                    lv.addFreshEntity(f);
                }
                BaseSlimeEntity h = McSlimeEntities.HYPER_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                if (h != null) { h.setPos(0.0, groundY, 0.0); h.setYRot(0.0F); lv.addFreshEntity(h); hyperFlyer = h; }
            });
            setCamera(server, 0.0, gy + 2.0, 9.0, 180.0F, 14.0F);
        } else if (t == 40) {
            server.execute(() -> { if (hyperFlyer != null) { hyperStartX = hyperFlyer.getX(); hyperStartZ = hyperFlyer.getZ(); hyperFlyer.hyperChargeTicks = 14; hyperFlyer.setYRot(0.0F);
                server.overworld().broadcastEntityEvent(hyperFlyer, BaseSlimeEntity.EVENT_HYPER_CHARGE); } });
        } else if (t == 50) {
            grab(mc, "hyperlaunch_charge.png");
        } else if (t >= 54 && t <= 100) {
            server.execute(() -> { if (hyperFlyer != null) { if (hyperFlyer.hyperFlightTicks > 0 && !hyperInFlight) { hyperInFlight = true; hyperStartX = hyperFlyer.getX(); hyperStartZ = hyperFlyer.getZ(); } else if (hyperInFlight && hyperFlyer.hyperFlightTicks == 0) { hyperInFlight = false; hyperMaxDist = Math.hypot(hyperFlyer.getX() - hyperStartX, hyperFlyer.getZ() - hyperStartZ); } } });
            if (t == 60) grab(mc, "hyperlaunch_fly1.png");
            if (t == 66) grab(mc, "hyperlaunch_fly2.png");
            if (t == 74) grab(mc, "hyperlaunch_land.png");
        } else if (t == 104) {
            System.out.println("HYPERLAUNCH maxDist=" + hyperMaxDist + " endpos=" + (hyperFlyer == null ? "null" : hyperFlyer.position().toString()));
            mc.stop();
        }
    }

    // Partner：資源點（各內容物＋空殼）、Giant Egg、果樹樹幹，-Dmcslime.captureStage=review_nodes
    private static void tickStageNodes(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                var R = com.pryuan.mcslime.block.ResourceNodeBlock.RESOURCE;
                var C = com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED;
                var N = com.pryuan.mcslime.block.ResourceNodeBlock.NodeResource.class;
                Object[][] row1 = {
                        {com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_MINERAL.get(), "JELLYSTONE", true},
                        {com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_MINERAL.get(), "LAVA_DUST", true},
                        {com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_MINERAL.get(), "RADIANT_ORE", false},
                        {com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_GEYSER.get(), "DEEP_BRINE", true},
                        {com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_GEYSER.get(), "PRIMORDY_OIL", true},
                        {com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_GEYSER.get(), "DEEP_BRINE", false},
                        {com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_HIVE.get(), "WILD_HONEY", true},
                        {com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_HIVE.get(), "ROYAL_JELLY", true},
                        {com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_HIVE.get(), "WILD_HONEY", false},
                };
                for (int i = 0; i < row1.length; i++) {
                    var b = (net.minecraft.world.level.block.Block) row1[i][0];
                    var st = b.defaultBlockState().setValue(R, Enum.valueOf(N, (String) row1[i][1])).setValue(C, (Boolean) row1[i][2]);
                    lv.setBlock(new BlockPos(-8 + i * 2, g, -2), st, 3);
                }
                var egg = com.pryuan.mcslime.registry.McSlimeBlocks.GIANT_EGG.get();
                for (int i = 0; i <= 6; i++) {
                    lv.setBlock(new BlockPos(-6 + i * 2, g, -5),
                            egg.defaultBlockState().setValue(com.pryuan.mcslime.block.GiantEggBlock.VARIANT, i), 3);
                }
                String[] logs = {"cuberry", "mint_mango", "pogofruit", "phase_lemon", "polaricherry", "pomegranite", "prickle_pear", "kookadoba"};
                for (int i = 0; i < logs.length; i++) {
                    var log = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(logs[i] + "_log"));
                    for (int y = 0; y < 3; y++) lv.setBlock(new BlockPos(-7 + i * 2, g + y, -8), log.defaultBlockState(), 3);
                }
            });
            setCamera(server, 0.5, gy + 2.2, 4.5, 180.0F, 22.0F);
        } else if (t == 60) {
            grab(mc, "nodes_overview.png");
            setCamera(server, -3.5, gy + 0.6, 0.6, 180.0F, 14.0F);
        } else if (t == 84) {
            grab(mc, "nodes_closeup_minerals.png");
            setCamera(server, 4.5, gy + 0.6, 0.6, 180.0F, 14.0F);
        } else if (t == 108) {
            grab(mc, "nodes_closeup_hives.png");
            setCamera(server, 0.5, gy + 1.5, -2.2, 180.0F, 8.0F);
        } else if (t == 132) {
            grab(mc, "nodes_eggs_logs.png");
        } else if (t == 140) {
            mc.stop();
        }
    }

    // Partner：Tangle 花苞特寫（前、斜上、側、後），-Dmcslime.captureStage=review_tangle
    private static void tickStageTangle(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> spawnStudioSlime(server.overworld(), McSlimeEntities.TANGLE_SLIME.get(), 0.5, groundY, 0.5, SlimeExpression.HAPPY));
            setCamera(server, 0.5, gy - 0.5, 2.4, 180.0F, 12.0F);
        } else if (t == 40) {
            grab(mc, "tangle_front.png");
            setCamera(server, 0.5, gy + 0.9, 1.6, 180.0F, 52.0F);
        } else if (t == 62) {
            grab(mc, "tangle_top.png");
            setCamera(server, 2.4, gy - 0.5, 0.5, 90.0F, 10.0F);
        } else if (t == 84) {
            grab(mc, "tangle_side.png");
            setCamera(server, 0.5, gy - 0.5, -1.4, 0.0F, 12.0F);
        } else if (t == 106) {
            grab(mc, "tangle_back.png");
        } else if (t == 112) {
            mc.stop();
        }
    }

    // Partner：液態史萊姆（Puddle / Fire / Yolky）無嘴巴、像蝸牛一樣拖曳爬行，-Dmcslime.captureStage=review_liquid
    private static final java.util.List<BaseSlimeEntity> liquids = new java.util.ArrayList<>();
    private static final java.util.Map<BaseSlimeEntity, double[]> liquidStats = new java.util.HashMap<>();   // {peak, dist, lastX, lastZ}

    private static void tickStageLiquid(Minecraft mc, IntegratedServer server, int t) {
        int g = (int) groundY;
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, g + 0.3, 3.2, 180.0F, 8.0F);
            server.execute(() -> {
                ServerLevel level = server.overworld();
                net.minecraft.world.entity.EntityType<BaseSlimeEntity>[] types = new net.minecraft.world.entity.EntityType[]{
                        McSlimeEntities.PUDDLE_SLIME.get(), McSlimeEntities.FIRE_SLIME.get(), McSlimeEntities.YOLKY_SLIME.get()};
                SlimeExpression[] exprs = {SlimeExpression.SHY, SlimeExpression.HAPPY, SlimeExpression.SURPRISED};
                for (int i = 0; i < 3; i++) {   // static face check row (display slimes, fixed expression)
                    spawnStudioSlime(level, types[i], -1.6 + i * 1.6, groundY, -1.2, exprs[i]);
                }
                for (int i = 0; i < 3; i++) {   // crawlers with AI
                    BaseSlimeEntity b = types[i].create(level, EntitySpawnReason.COMMAND);
                    b.setPos(-1.6 + i * 1.6, groundY, 1.2);
                    b.setHunger(0);
                    level.addFreshEntity(b);
                    liquids.add(b);
                    liquidStats.put(b, new double[]{0, 0, b.getX(), b.getZ()});
                }
            });
        } else if (t == 40) {
            grab(mc, "liquid_faces.png");
        }
        if (t > 20 && t < 260) server.execute(() -> {
            for (BaseSlimeEntity b : liquids) {
                double[] st = liquidStats.get(b);
                st[0] = Math.max(st[0], b.getY() - groundY);
                st[1] += Math.hypot(b.getX() - st[2], b.getZ() - st[3]);
                st[2] = b.getX(); st[3] = b.getZ();
            }
        });
        if (t == 120 || t == 200) grab(mc, "liquid_crawl_" + t + ".png");
        if (t == 260) {
            server.execute(() -> { for (BaseSlimeEntity b : liquids) {
                double[] st = liquidStats.get(b);
                McSlimeMod.LOGGER.info("[LiquidCheck] {} peak={} distance={}", b.getSpecies().getId(), String.format("%.2f", st[0]), String.format("%.1f", st[1]));
            } });
        } else if (t == 266) {
            mc.stop();
        }
    }

    // Partner：Dervish 龍捲風把自己和附近生物捲高，-Dmcslime.captureStage=review_tornado
    private static void logLiving(IntegratedServer server, String tag) {
        server.execute(() -> {
            for (Entity e : server.overworld().getAllEntities()) {
                if (e instanceof net.minecraft.world.entity.LivingEntity le && !(e instanceof ServerPlayer)) {
                    McSlimeMod.LOGGER.info("[TornadoCheck] {} {} height={} hp={}", tag, e.getType().toShortString(),
                            String.format("%.2f", e.getY() - groundY), le.getHealth());
                }
            }
        });
    }

    private static void tickStageTornado(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, groundY + 0.5, 8.0, 180.0F, 4.0F);
            server.execute(() -> {
                ServerLevel level = server.overworld();
                spawnStudioSlime(level, McSlimeEntities.DERVISH_SLIME.get(), 0.5, groundY, 0.5, SlimeExpression.EXCITED);
                var pig = net.minecraft.world.entity.EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
                pig.setPos(2.0, groundY, 0.5);
                level.addFreshEntity(pig);
                spawnStudioSlime(level, McSlimeEntities.PINK_SLIME.get(), -1.2, groundY, 1.2, SlimeExpression.SURPRISED);
                for (Entity e : level.getAllEntities()) if (e instanceof net.minecraft.world.entity.Mob m) m.setNoAi(false);
            });
        } else if (t == 30) {
            server.execute(() -> {
                for (Entity e : server.overworld().getAllEntities()) {
                    if (e instanceof BaseSlimeEntity b && b.getSpecies() == com.pryuan.mcslime.slime.SlimeSpecies.DERVISH) {
                        com.pryuan.mcslime.entity.slime.SlimeAbilities.dervishWhirl(b, server.overworld());
                    }
                }
            });
        } else if (t == 38 || t == 44 || t == 50) {
            grab(mc, "tornado_" + t + ".png");
            logLiving(server, "t=" + t);
        } else if (t == 100) {
            logLiving(server, "after");
        } else if (t == 104) {
            mc.stop();
        }
    }

    // Partner：Puddle 在水裡游泳衝刺、偏愛淺水，-Dmcslime.captureStage=review_swim
    private static BaseSlimeEntity swimmer;
    private static int swimShallow, swimDeep;
    private static double swimDist;
    private static net.minecraft.world.phys.Vec3 swimLast;

    private static void tickStageSwim(Minecraft mc, IntegratedServer server, int t) {
        int g = (int) groundY;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                ServerLevel level = server.overworld();
                // pool: x -6..-1 shallow (1 deep), x 0..6 deep (4 deep), z -4..4
                for (int x = -6; x <= 6; x++) for (int z = -4; z <= 4; z++) {
                    int depth = x < 0 ? 1 : 4;
                    for (int d = 1; d <= 5; d++) {
                        var bp = new net.minecraft.core.BlockPos(x, g - d, z);
                        level.setBlockAndUpdate(bp, d <= depth ? net.minecraft.world.level.block.Blocks.WATER.defaultBlockState()
                                : net.minecraft.world.level.block.Blocks.SAND.defaultBlockState());
                    }
                }
                swimmer = McSlimeEntities.PUDDLE_SLIME.get().create(level, EntitySpawnReason.COMMAND);
                swimmer.setPos(3.5, g - 1.5, 0.5);
                level.addFreshEntity(swimmer);
                swimLast = swimmer.position();
            });
            setCamera(server, 0.5, g + 3, 9.0, 180.0F, 30.0F);
        }
        if (t > 30 && t < 630) server.execute(() -> {
            if (swimmer == null) return;
            if (swimmer.getX() < 0) swimShallow++; else swimDeep++;
            swimDist += swimmer.position().distanceTo(swimLast);
            swimLast = swimmer.position();
        });
        if (t == 200) grab(mc, "swim_mid.png");
        if (t == 630) server.execute(() -> McSlimeMod.LOGGER.info("[SwimCheck] ticks in shallow={} deep={} distance swum={} inWater={}",
                swimShallow, swimDeep, String.format("%.1f", swimDist), swimmer.isInWater()));
        if (t == 636) mc.stop();
    }

    // Partner：射進市場收購口／精煉爐會看到物品飛進洞裡、吸的一圈圈螺旋、射出螺旋、潑水，-Dmcslime.captureStage=review_shotfx
    private static void shoot(IntegratedServer server) {
        server.execute(() -> com.pryuan.mcslime.item.VacpackItem.shootFromVacpack(server.overworld(), server.getPlayerList().getPlayers().getFirst()));
    }

    private static void selectCard(IntegratedServer server, int card) {
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            var vac = p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
            vac.setPage(0); vac.setSelectedSlot(card);
            p.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
        });
    }

    private static void tickStageShotFx(Minecraft mc, IntegratedServer server, int t) {
        int g = (int) groundY;
        if (t == 18) {
            setTime(server, 6000);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            server.execute(() -> {
                ServerLevel level = server.overworld();
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(0, g, -3), com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_INTAKE.get().defaultBlockState());
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(3, g, -3), com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY.get().defaultBlockState());
                var vac = p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
                vac.setHasWaterTank(true); vac.setWaterAmount(20);
                p.getInventory().setItem(5, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get(), 5));
                p.getInventory().setItem(6, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.HONEY_PLORT.get(), 5));
                p.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
                com.pryuan.mcslime.item.VacpackItem.toggleEquip(p);
            });
            setCamera(server, 0.5, g, 1.5, 180.0F, 18.0F);        // facing the intake
        } else if (t == 30) {
            server.execute(() -> {   // migrated tabby from the studio setup sits in slot 6; put the plorts on cards 1-2
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.getInventory().setItem(5, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get(), 5));
                p.getInventory().setItem(6, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.HONEY_PLORT.get(), 5));
            });
            selectCard(server, 0);
        } else if (t == 34) {
            shoot(server);
        } else if (t == 37) {
            grab(mc, "shot_intake_flying.png");
        } else if (t == 50) {
            grab(mc, "shot_intake_done.png");
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                int em = 0;
                for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(net.minecraft.world.item.Items.EMERALD)) em += p.getInventory().getItem(i).getCount();
                McSlimeMod.LOGGER.info("[ShotCheck] emeralds after selling one pink plort: {}", em);
            });
            setCamera(server, 0.5, g, 1.5, 225.0F, 15.0F);         // turn toward the refinery
            selectCard(server, 1);
        } else if (t == 58) {
            shoot(server);
        } else if (t == 61) {
            grab(mc, "shot_refinery_flying.png");
        } else if (t == 76) {
            server.execute(() -> McSlimeMod.LOGGER.info("[ShotCheck] refinery stored: {}",
                    server.overworld().getBlockEntity(new net.minecraft.core.BlockPos(3, g, -3)) instanceof com.pryuan.mcslime.block.RefineryBlockEntity r ? r.getStoredMaterials() : "none"));
            setCamera(server, 0.5, g, 1.5, 150.0F, 10.0F);
        }
        if (t >= 80 && t <= 96 && t % 4 == 0) vacPulse(server);
        if (t == 93) grab(mc, "suck_rings.png");
        if (t == 100) { selectCard(server, 4); }
        if (t == 104) shoot(server);
        if (t == 106) grab(mc, "water_spray.png");
        if (t == 112) { selectCard(server, 0); }
        if (t == 116) shoot(server);
        if (t == 117) grab(mc, "shoot_spiral.png");
        if (t == 124) mc.stop();
    }

    // Partner：有翅膀的史萊姆會飛一陣子再下來休息，-Dmcslime.captureStage=review_fly
    private static BaseSlimeEntity flyer;
    private static int flyAir, flyTicksSeen;
    private static double flyMax;

    private static void tickStageFly(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, groundY + 0.5, 7.0, 180.0F, 6.0F);
            server.execute(() -> {
                flyer = McSlimeEntities.FLUTTER_SLIME.get().create(server.overworld(), EntitySpawnReason.COMMAND);
                flyer.setPos(0.5, groundY, 0.5);
                server.overworld().addFreshEntity(flyer);
            });
        }
        if (t > 20 && t < 620) server.execute(() -> {
            if (flyer == null) return;
            double h = flyer.getY() - groundY;
            flyMax = Math.max(flyMax, h);
            flyTicksSeen++;
            if (h > 0.9) flyAir++;
            if (t % 40 == 0) McSlimeMod.LOGGER.info("[FlyCheck] t={} height={}", t, String.format("%.2f", h));
        });
        if (t == 300) grab(mc, "fly_mid.png");
        if (t == 620) {
            server.execute(() -> McSlimeMod.LOGGER.info("[FlyCheck] max height={} ticks above 0.9 = {} of {}",
                    String.format("%.2f", flyMax), flyAir, flyTicksSeen));
        } else if (t == 626) {
            mc.stop();
        }
    }

    // Partner：精煉廠新介面（輪播、需要的粉晶、缺什麼、已擁有），-Dmcslime.captureStage=review_refinery
    private static final net.minecraft.core.BlockPos REF_POS = new net.minecraft.core.BlockPos(0, 120, 0);

    private static com.pryuan.mcslime.block.RefineryBlockEntity refinery(IntegratedServer server) {
        return server.overworld().getBlockEntity(REF_POS) instanceof com.pryuan.mcslime.block.RefineryBlockEntity r ? r : null;
    }

    private static void tickStageRefinery(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                server.overworld().setBlockAndUpdate(REF_POS, com.pryuan.mcslime.registry.McSlimeBlocks.REFINERY.get().defaultBlockState());
                var r = refinery(server);
                if (r != null) r.depositMaterial("mcslime:pink_plort", 8);
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH).deposit(40);
                p.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
            });
        } else if (t == 30) {
            mc.gui.setScreen(new com.pryuan.mcslime.client.screen.RefineryScreen(REF_POS));
        } else if (t == 40) {
            grab(mc, "refinery_water_tank.png");
            pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);   // missing puddle plorts
        } else if (t == 44) {
            grab(mc, "refinery_missing.png");
        } else if (t == 46) {
            server.execute(() -> { var r = refinery(server); if (r != null) r.depositMaterial("mcslime:puddle_plort", 4); });
        } else if (t == 56) {
            pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
        } else if (t == 70) {
            grab(mc, "refinery_bought.png");
            server.execute(() -> McSlimeMod.LOGGER.info("[RefCheck] water tank={} balance={} stored={}",
                    server.getPlayerList().getPlayers().getFirst().getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA).hasWaterTank(),
                    server.getPlayerList().getPlayers().getFirst().getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH).getBalance(),
                    refinery(server) == null ? null : refinery(server).getStoredMaterials()));
            pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT);
        } else if (t == 76) {
            grab(mc, "refinery_next.png");
        } else if (t == 82) {
            mc.stop();
        }
    }

    // Partner：SR2 風格圖鑑（9 分頁 + 懸浮卡）與 HUD（目標卡、錢包／日期、真空槍分頁），英文與繁中各一輪。
    // -Dmcslime.captureStage=review_pedia
    private static final String[] PEDIA_TABS = {"slimes", "plorts", "food", "toys", "chickens", "ranch", "tech", "world", "guides"};

    private static void tickStagePedia(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            setCamera(server, 0.5, groundY, 1.9, 180.0F, 32.0F);
            server.execute(() -> {
                ServerLevel level = server.overworld();
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.setHealth(15.0F);
                p.getFoodData().setFoodLevel(17);
                p.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.SLIMEPEDIA.get()));
                p.getInventory().setItem(5, com.pryuan.mcslime.vacpack.VacHotbar.toStack("item:mcslime:pink_plort", 12));
                p.getInventory().setItem(6, com.pryuan.mcslime.vacpack.VacHotbar.toStack("slime:honey", 2));
                p.getInventory().setItem(7, com.pryuan.mcslime.vacpack.VacHotbar.toStack("item:mcslime:pogofruit", 6));
                p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH).deposit(1250);
                p.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH);
                spawnStudioSlime(level, McSlimeEntities.PINK_SLIME.get(), 0.5, groundY, 0.2, SlimeExpression.HAPPY);
                for (Entity e : level.getAllEntities()) if (e instanceof BaseSlimeEntity b) { b.setHunger(45); b.setAgitation(20); }
            });
            setLanguage(mc, "en_us");
        } else if (t == 300) {
            setLanguage(mc, "zh_tw");
        }
        int base = t >= 400 ? 400 : t >= 100 ? 100 : -1;
        if (base < 0) return;
        String lang = base == 100 ? "en" : "zh";
        int u = t - base;
        if (u == 0) mc.gui.setScreen(null);
        else if (u == 4) grab(mc, "pedia_hud_normal_" + lang + ".png");
        else if (u == 6) server.execute(() -> com.pryuan.mcslime.item.VacpackItem.toggleEquip(server.getPlayerList().getPlayers().getFirst()));
        else if (u == 16) grab(mc, "pedia_hud_vac_" + lang + ".png");
        else if (u == 18) {
            server.execute(() -> com.pryuan.mcslime.item.VacpackItem.toggleEquip(server.getPlayerList().getPlayers().getFirst()));
            mc.gui.setScreen(new com.pryuan.mcslime.client.screen.SlimepediaScreen(com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog.Tab.SLIMES));
        } else if (u >= 24 && u < 24 + PEDIA_TABS.length * 8) {
            int k = (u - 24) / 8, step = (u - 24) % 8;
            if (step == 0 && k > 0) pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_TAB);
            if (step == 2 && k % 2 == 1) pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT);
            if (step == 3 && mc.gui.screen() instanceof com.pryuan.mcslime.client.screen.SlimepediaScreen ps) {
                int[] c = ps.cellCenter(k % 3 + 4);   // hover a cell on the second grid row
                moveMouse(mc, c[0], c[1]);
            }
            if (step == 6) grab(mc, "pedia_" + PEDIA_TABS[k] + "_" + lang + ".png");
        } else if (base == 400 && u == 24 + PEDIA_TABS.length * 8 + 4) {
            mc.options.save();   // ends on zh_tw, this run folder's language
            mc.stop();
        }
    }

    private static void setLanguage(Minecraft mc, String code) {
        mc.gui.setScreen(null);
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.reloadResourcePacks();
    }

    /** Puts the (GUI-scaled) mouse at (x, y) for hover shots. */
    private static void moveMouse(Minecraft mc, int x, int y) {
        double scale = mc.getWindow().getScreenWidth() / (double) mc.getWindow().getGuiScaledWidth();
        double sx = (x + 0.5) * scale, sy = (y + 0.5) * scale;
        try {
            var fx = net.minecraft.client.MouseHandler.class.getDeclaredField("xpos");
            var fy = net.minecraft.client.MouseHandler.class.getDeclaredField("ypos");
            fx.setAccessible(true);
            fy.setAccessible(true);
            fx.setDouble(mc.mouseHandler, sx);
            fy.setDouble(mc.mouseHandler, sy);
        } catch (ReflectiveOperationException e) {
            McSlimeMod.LOGGER.warn("[PediaCheck] could not move mouse: {}", e.toString());
        }
    }

    private static void pressKey(Minecraft mc, int key) {
        if (mc.gui.screen() != null) mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(key, 0, 0));
    }

    // Partner：真空槍吸物品進槍（不進背包）、吸方塊、HUD 卡片在原版快捷欄上方，-Dmcslime.captureStage=review_vacblock
    /** Overworld zone biomes the ambience / music stage visits (current sub-biome names). */
    private static final String[] AMB_BIOMES = {"rainbow_fields", "starlight_strand_blue", "ember_valley_basin", "powderfall_bluffs"};
    private static final BlockPos[] ambBiomePos = new BlockPos[AMB_BIOMES.length];
    /** Stage plan: {kind, arg, ticks}. kind 0 = zone surface (arg = AMB_BIOMES index), 1 = zone 0 underground,
     *  2 = zone 0 surface at night, 3 = Grey Labyrinth spot (arg = LAB_SPOTS index), 4 = back to the overworld zone surface. */
    private static final int[][] AMB_PLAN = {{0, 0, 120}, {0, 1, 120}, {0, 2, 120}, {0, 3, 120}, {1, 0, 120}, {2, 0, 340}, {3, 2, 160}, {3, 4, 160}, {4, 0, 160}};

    /**
     * Zone ambience + zone music check (real worldgen): visits each zone's surface, goes underground, waits out a
     * night switch, then visits two Grey Labyrinth sub-zones, logging {@link ZoneAmbienceClient#debugState()} and
     * {@link ZoneMusicClient#debugState()} so the cross-fades show up.
     */
    private static void tickStageAmbience(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            server.getPlayerList().getPlayers().getFirst().setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1000");
            ServerLevel level = server.overworld();
            for (int i = 0; i < AMB_BIOMES.length; i++) {
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, McSlimeMod.id(AMB_BIOMES[i]));
                var found = level.findClosestBiome3d(h -> h.is(key), BlockPos.ZERO.atY(64), 6400, 32, 64);
                ambBiomePos[i] = found == null ? null : found.getFirst();
                McSlimeMod.LOGGER.info("[Ambience] {} -> {}", AMB_BIOMES[i], ambBiomePos[i]);
            }
        });
        if (t < 20) return;
        int i = 0, local = t - 20;
        while (i < AMB_PLAN.length && local >= AMB_PLAN[i][2]) local -= AMB_PLAN[i++][2];
        if (i >= AMB_PLAN.length) {
            mc.stop();
            return;
        }
        final int kind = AMB_PLAN[i][0], arg = AMB_PLAN[i][1];
        if (local == 0) {
            if (kind == 3) {
                int x = LAB_SPOTS[arg][0], z = LAB_SPOTS[arg][1];
                server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                        "execute in mcslime:grey_labyrinth run tp @a " + x + " 170 " + (z + 50) + " 180 30"));
                McSlimeMod.LOGGER.info("[Ambience] t={} go labyrinth {}", t, LAB_NAMES[arg]);
            } else {
                BlockPos at = ambBiomePos[arg];
                if (at == null) return;
                server.execute(() -> {
                    if (kind == 2) server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 18000");
                    if (kind == 4) server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                            "execute in minecraft:overworld run tp @a " + at.getX() + " 200 " + at.getZ());
                    ServerLevel level = server.overworld();
                    level.getChunk(at.getX() >> 4, at.getZ() >> 4);   // generate it first
                    // Scan for the real top block: the archipelago kit writes terrain after the heightmap is built.
                    int top = level.getMaxY();
                    while (top > level.getMinY() && level.getBlockState(new BlockPos(at.getX(), top, at.getZ())).isAir()) top--;
                    double y = kind == 1 ? top - 20 : top + 2;
                    setCamera(server, at.getX() + 0.5, y, at.getZ() + 0.5, 0.0F, 10.0F);
                    McSlimeMod.LOGGER.info("[Ambience] t={} go {} {} at y={}", t, AMB_BIOMES[arg], kind == 1 ? "UNDERGROUND" : kind == 2 ? "NIGHT" : kind == 4 ? "RETURN" : "surface", y);
                });
            }
        }
        if (local % 10 == 5) McSlimeMod.LOGGER.info("[Ambience] t={} {} | {}", t, ZoneAmbienceClient.debugState(), ZoneMusicClient.debugState());
    }

    /** Weather plan: {tick, command}; each pattern gets ~7 s (rain eases in over 10 s), with a forced bolt in the storm. */
    private static final Object[][] WX_PLAN = {{60, "mcslime weather rain 1"}, {200, "mcslime weather rain 3"},
            {340, "mcslime weather storm 3"}, {440, "summon minecraft:lightning_bolt ~6 ~-1 ~4"},
            {540, "mcslime weather wind 3"}, {680, "mcslime weather pollen 3"}, {820, "mcslime weather slimefall 2"},
            {960, "mcslime weather clear"}};
    /** Screenshot ticks for the weather stage (each just before the next change). */
    private static final int[] WX_SHOTS = {90, 190, 230, 330, 370, 442, 530, 570, 670, 710, 810, 850, 950, 1150};

    /**
     * Weather audio check (real worldgen): stands on the Rainbow Fields surface and runs through every SR2 weather,
     * logging the weather beds, the ducked zone bed, the music key and every weather / lightning sound played.
     */
    private static void tickStageWeather(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            server.getPlayerList().getPlayers().getFirst().setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1000");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "mcslime weather clear");
            ServerLevel level = server.overworld();
            var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, McSlimeMod.id("rainbow_fields"));
            var found = level.findClosestBiome3d(h -> h.is(key), BlockPos.ZERO.atY(64), 6400, 32, 64);
            if (found == null) return;
            BlockPos at = found.getFirst();
            level.getChunk(at.getX() >> 4, at.getZ() >> 4);
            int top = level.getMaxY();
            while (top > level.getMinY() && level.getBlockState(new BlockPos(at.getX(), top, at.getZ())).isAir()) top--;
            setCamera(server, at.getX() + 0.5, top + 2, at.getZ() + 0.5, 0.0F, 10.0F);
            McSlimeMod.LOGGER.info("[Weather] at {} y={}", at, top + 2);
        });
        if (t == 20 && mc.gui.hud.isHidden()) mc.gui.hud.toggle();   // show the weather badge in the shots
        if (t == 18) mc.getSoundManager().addListener((sound, weighed, range) -> {
            String id = sound.getIdentifier().toString();
            if (id.contains("weather") || id.contains("lightning")) McSlimeMod.LOGGER.info("[Weather] t={} play {}", ticksInWorld, id);
        });
        for (Object[] step : WX_PLAN) {
            if ((int) step[0] != t) continue;
            String cmd = (String) step[1];
            server.execute(() -> server.getCommands().performPrefixedCommand(
                    server.createCommandSourceStack().withSuppressedOutput().withEntity(server.getPlayerList().getPlayers().getFirst())
                            .withPosition(server.getPlayerList().getPlayers().getFirst().position()), cmd));
            McSlimeMod.LOGGER.info("[Weather] t={} run {}", t, cmd);
        }
        if (t >= 40 && t % 20 == 0) McSlimeMod.LOGGER.info("[Weather] t={} {} | {} | {} | {}", t, WeatherAudioClient.debugState(),
                WeatherSkyClient.debugState(), ZoneAmbienceClient.debugState(), ZoneMusicClient.debugState());
        for (int k = 0; k < WX_SHOTS.length; k++) {
            if (t == WX_SHOTS[k]) grab(mc, "review_weather_" + k + "_t" + t + ".png");
        }
        if (t >= 1160) mc.stop();
    }

    /** Live suction-hum instance (captured from the sound listener) and its last logged state. */
    private static net.minecraft.client.resources.sounds.SoundInstance vacSoundLoop = null;
    private static int vacSoundEndCount = 0;

    /**
     * Audio check for Vacpack suction start / stop: drives the real use key (hold, quick tap, hold) and logs
     * every mcslime vacpack sound the client plays plus the hum's fade-out volume, tagged with the stage tick.
     */
    private static com.pryuan.mcslime.entity.slime.GordoSlimeEntity stageGordo = null;

    /**
     * Gordo feeding audio check (flat world): spawns a Pink Gordo needing 12 foods, feeds one Pogofruit every 5 ticks,
     * and logs every slime / gordo sound the client plays with its tick, so the gulp-only bites, spaced strain groans
     * and the ~2 s hold before the burst show up. -> MCSLIME_CAPTURE_STAGE=review_gordo
     */
    private static void tickStageGordoSound(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            mc.getSoundManager().addListener((sound, weighed, range) -> {
                String id = sound.getIdentifier().toString();
                if (!id.contains("gordo") && !id.contains("slime")) return;
                McSlimeMod.LOGGER.info("[GordoSound] t={} play {}", ticksInWorld, id);
            });
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) -> {
                if (e.getEntity() instanceof BaseSlimeEntity) McSlimeMod.LOGGER.info("[GordoSound] t={} slime hurt by {}", ticksInWorld, e.getSource().getMsgId());
            });
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition e) -> {
                if (e.getSound() == null) return;
                String id = e.getSound().value().location().toString();
                if (id.contains("gordo") || id.contains("slime")) McSlimeMod.LOGGER.info("[GordoSound] t={} server {} client={}", ticksInWorld, id, e.getLevel().isClientSide());
            });
        }
        if (t == 100) {   // the player spawns mid-air and needs a few seconds to land; Gordos don't fall
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = (ServerLevel) player.level();
                var g = McSlimeEntities.GORDO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
                if (g == null) return;
                g.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.PINK);
                g.setFedGoal(12);
                g.setPos(player.getX() + 4, player.getY(), player.getZ());
                level.addFreshEntity(g);
                stageGordo = g;
            });
        }
        if (t >= 110 && t < 180 && (t - 110) % 5 == 0) server.execute(() -> {
            if (stageGordo == null) return;
            boolean ate = stageGordo.tryFeed(new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.POGOFRUIT.get()), null);
            McSlimeMod.LOGGER.info("[GordoSound] t={} feed ate={} fed={}/{}", ticksInWorld, ate, stageGordo.getFedCount(), stageGordo.getFedGoal());
        });
        if (t > 175 && t % 5 == 0 && stageGordo != null) McSlimeMod.LOGGER.info("[GordoSound] t={} alive={}", ticksInWorld, stageGordo.isAlive());
        if (t == 280) mc.stop();
    }

    private static BlockPos stagePod = null;
    private static BlockPos stageHome = null;

    /**
     * Portal travel sounds: a linked teleporter pair, a story portal into the Grey Labyrinth and one back out; logs
     * every portal / teleporter sound the client plays with the stage tick. -> MCSLIME_CAPTURE_STAGE=review_teleport
     */
    private static void tickStageTeleport(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) mc.getSoundManager().addListener((sound, weighed, range) -> {
            String id = sound.getIdentifier().toString();
            if (id.contains("portal") || id.contains("teleport")) {
                McSlimeMod.LOGGER.info("[Teleport] t={} play {} vol={} at {} {} {}", ticksInWorld, id, sound.getVolume(),
                        (int) sound.getX(), (int) sound.getY(), (int) sound.getZ());
            }
        });
        java.util.function.Consumer<java.util.function.BiConsumer<ServerPlayer, ServerLevel>> run = f -> server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().getFirst();
            f.accept(sp, (ServerLevel) sp.level());
        });
        if (t == 100) run.accept((sp, sl) -> {   // teleporter pair, 30 blocks apart, same channel
            stageHome = sp.blockPosition();
            BlockPos a = sp.blockPosition().south(2), b = a.east(30);
            var data = com.pryuan.mcslime.ranch.TeleporterSavedData.get(sl);
            for (BlockPos p : new BlockPos[]{a, b}) {
                sl.setBlock(p, com.pryuan.mcslime.registry.McSlimeBlocks.TELEPORTER.get().defaultBlockState(), 3);
                data.register(0, sl.dimension().identifier().toString(), p);
            }
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(a), net.minecraft.core.Direction.UP, a, false);
            var r = sl.getBlockState(a).useWithoutItem(sl, sp, hit);
            McSlimeMod.LOGGER.info("[Teleport] t={} teleporter use -> {} now at {}", ticksInWorld, r, sp.blockPosition());
        });
        if (t == 220) run.accept((sp, sl) -> {   // story portal into the Grey Labyrinth
            BlockPos p = sp.blockPosition().north(2);
            sl.setBlock(p, com.pryuan.mcslime.registry.McSlimeBlocks.STORY_PORTAL.get().defaultBlockState(), 3);
            if (sl.getBlockEntity(p) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity be) {
                be.configure("stage_out", "", "", "mcslime:grey_labyrinth", BlockPos.ZERO);
                com.pryuan.mcslime.block.StoryPortalBlock.send(sl, p, be, sp);
            }
            McSlimeMod.LOGGER.info("[Teleport] t={} story portal -> {} {}", ticksInWorld, sp.level().dimension().identifier(), sp.blockPosition());
        });
        if (t == 400) run.accept((sp, sl) -> {   // and a story portal back to the overworld
            BlockPos p = sp.blockPosition().north(2);
            sl.setBlock(p, com.pryuan.mcslime.registry.McSlimeBlocks.STORY_PORTAL.get().defaultBlockState(), 3);
            if (sl.getBlockEntity(p) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity be) {
                be.configure("stage_back", "", "", "minecraft:overworld", stageHome == null ? BlockPos.ZERO.atY(80) : stageHome);
                com.pryuan.mcslime.block.StoryPortalBlock.send(sl, p, be, sp);
            }
            McSlimeMod.LOGGER.info("[Teleport] t={} story portal -> {} {}", ticksInWorld, sp.level().dimension().identifier(), sp.blockPosition());
        });
        if (t >= 560) mc.stop();
    }

    private static final int POD_OPEN_AT = 120;
    private static final int[] POD_SHOTS = {-5, 4, 20, 40, 52, 58, 61, 64, 72};

    /**
     * Treasure pod opening: places a pod in front of the camera, opens it and screenshots the latch, the wobble,
     * the swell and the burst; logs the sounds and the loot that comes out. -> MCSLIME_CAPTURE_STAGE=review_pod
     */
    private static void tickStageTreasurePod(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            mc.getSoundManager().addListener((sound, weighed, range) -> {
                String id = sound.getIdentifier().toString();
                if (id.contains("treasure") || id.contains("item.pickup")) McSlimeMod.LOGGER.info("[PodSound] t={} play {}", ticksInWorld, id);
            });
        }
        if (t == 100) server.execute(() -> {   // the player spawns mid-air; place once landed
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = (ServerLevel) player.level();
            BlockPos at = player.blockPosition().south(3);
            level.setBlock(at, com.pryuan.mcslime.registry.McSlimeBlocks.TREASURE_POD.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.TreasurePodBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
            stagePod = at;
            setCamera(server, at.getX() + 0.5, at.getY() + 0.4, at.getZ() - 4.2, 0.0F, 12.0F);
            McSlimeMod.LOGGER.info("[PodSound] pod at {}", at);
        });
        if (t == POD_OPEN_AT && stagePod != null) server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = (ServerLevel) player.level();
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(stagePod), net.minecraft.core.Direction.NORTH, stagePod, false);
            var r = level.getBlockState(stagePod).useWithoutItem(level, player, hit);
            McSlimeMod.LOGGER.info("[PodSound] t={} open -> {}", ticksInWorld, r);
        });
        for (int k = 0; k < POD_SHOTS.length; k++) {
            if (t == POD_OPEN_AT + POD_SHOTS[k]) grab(mc, "review_pod_" + k + "_t" + POD_SHOTS[k] + ".png");
        }
        if (stagePod != null && t >= POD_OPEN_AT && t <= POD_OPEN_AT + 80 && (t - POD_OPEN_AT) % 10 == 0) {
            var st = mc.level.getBlockState(stagePod);
            int items = mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(stagePod).inflate(4)).size();
            int ticks = mc.level.getBlockEntity(stagePod) instanceof com.pryuan.mcslime.block.TreasurePodBlockEntity be ? be.openTicks : -99;
            McSlimeMod.LOGGER.info("[PodSound] t={} +{} state={} clientTicks={} items={}", ticksInWorld, t - POD_OPEN_AT, st, ticks, items);
        }
        if (t == POD_OPEN_AT + 100) mc.stop();
    }

    /**
     * Vacpack rising pitch: sucks up a trail of items one after another, then fires a volley, logging the pitch of
     * every pickup / shot sound. -> MCSLIME_CAPTURE_STAGE=review_vacpitch
     */
    /**
     * SR2 facility sounds: opens a resource node, shatters and grows a crystal spike, launches off both geysers and
     * lets a hydro turret fire at a tarr; logs every sound the client plays. -> MCSLIME_CAPTURE_STAGE=review_facility
     */
    private static void tickStageFacilitySounds(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) mc.getSoundManager().addListener((sound, weighed, range) -> {
            String id = sound.getIdentifier().toString();
            if (id.startsWith("mcslime:block.") || id.contains("crystal") || id.contains("amethyst") || id.contains("bubble") || id.contains("splash")) {
                McSlimeMod.LOGGER.info("[Facility] t={} play {} vol={} pitch={}", ticksInWorld, id,
                        String.format("%.2f", sound.getVolume()), String.format("%.2f", sound.getPitch()));
            }
        });
        java.util.function.Consumer<java.util.function.BiConsumer<ServerPlayer, ServerLevel>> run = f -> server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().getFirst();
            f.accept(sp, (ServerLevel) sp.level());
        });
        if (t == 100) run.accept((sp, sl) -> {
            BlockPos p = sp.blockPosition().south(2);
            var node = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_GEYSER.get();
            sl.setBlock(p, node.defaultBlockState().setValue(com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED, true), 3);
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p), net.minecraft.core.Direction.NORTH, p, false);
            McSlimeMod.LOGGER.info("[Facility] t={} resource node use -> {}", ticksInWorld, sl.getBlockState(p).useWithoutItem(sl, sp, hit));
        });
        if (t == 140) run.accept((sp, sl) -> {
            BlockPos p = sp.blockPosition().east(3);
            sl.setBlock(p, com.pryuan.mcslime.registry.McSlimeBlocks.CRYSTAL_SPIKE.get().defaultBlockState(), 3);
            McSlimeMod.LOGGER.info("[Facility] t={} crystal shatter -> {}", ticksInWorld, com.pryuan.mcslime.block.CrystalSpikeBlock.shatter(sl, p));
            var crystal = com.pryuan.mcslime.registry.McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.CRYSTAL)
                    .create(sl, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (crystal != null) {
                crystal.setPos(sp.getX() + 3, sp.getY(), sp.getZ() - 3);
                sl.addFreshEntity(crystal);
                McSlimeMod.LOGGER.info("[Facility] t={} crystal grow -> {}", ticksInWorld, com.pryuan.mcslime.block.CrystalSpikeBlock.tryGrowNear(sl, crystal));
                crystal.discard();
            }
        });
        if (t == 180) run.accept((sp, sl) -> {
            BlockPos p = sp.blockPosition().below();
            sl.setBlock(p, com.pryuan.mcslime.registry.McSlimeBlocks.GEYSER.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.GeyserBlock.ERUPTING, true), 3);
            sp.setDeltaMovement(0, 0, 0);
            sl.getBlockState(p).getBlock().stepOn(sl, p, sl.getBlockState(p), sp);
            McSlimeMod.LOGGER.info("[Facility] t={} geyser stepOn vy={}", ticksInWorld, sp.getDeltaMovement().y);
        });
        if (t == 260) run.accept((sp, sl) -> {
            BlockPos p = BlockPos.containing(sp.getX() + 6, sp.getY() - 1, sp.getZ());
            sl.setBlock(p, com.pryuan.mcslime.registry.McSlimeBlocks.GORDO_GEYSER.get().defaultBlockState(), 3);
            var pig = net.minecraft.world.entity.EntityTypes.PIG.create(sl, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            pig.setPos(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5);
            sl.addFreshEntity(pig);
            sl.getBlockState(p).getBlock().stepOn(sl, p, sl.getBlockState(p), pig);
            McSlimeMod.LOGGER.info("[Facility] t={} gordo geyser stepOn vy={}", ticksInWorld, pig.getDeltaMovement().y);
        });
        if (t == 300) run.accept((sp, sl) -> {
            BlockPos p = sp.blockPosition().west(4);
            sl.setBlock(p, com.pryuan.mcslime.registry.McSlimeBlocks.HYDRO_TURRET.get().defaultBlockState(), 3);
            var tarr = com.pryuan.mcslime.registry.McSlimeEntities.TARR_SLIME.get().create(sl, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            tarr.setPos(p.getX() - 4, p.getY(), p.getZ());
            tarr.setNoAi(true);
            sl.addFreshEntity(tarr);
            McSlimeMod.LOGGER.info("[Facility] t={} turret + tarr placed", ticksInWorld);
        });
        if (t >= 380) mc.stop();
    }

    /**
     * Vacpack side sounds: equip / put away, water tank refill and spray, shooting a chicken and an item; logs every
     * sound the client plays. -> MCSLIME_CAPTURE_STAGE=review_vacextra
     */
    private static void tickStageVacExtra(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) mc.getSoundManager().addListener((sound, weighed, range) -> McSlimeMod.LOGGER.info("[VacExtra] t={} play {} vol={} pitch={}",
                ticksInWorld, sound.getIdentifier(), String.format("%.2f", sound.getVolume()), String.format("%.2f", sound.getPitch())));
        java.util.function.Consumer<java.util.function.BiConsumer<ServerPlayer, ServerLevel>> run = f -> server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().getFirst();
            f.accept(sp, (ServerLevel) sp.level());
        });
        if (t == 100) run.accept((sp, sl) -> {
            sp.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get()));
            sp.getInventory().setSelectedSlot(0);
            McSlimeMod.LOGGER.info("[VacExtra] t={} -- equip", ticksInWorld);
            com.pryuan.mcslime.item.VacpackItem.toggleEquip(sp);
        });
        if (t == 130) run.accept((sp, sl) -> {
            McSlimeMod.LOGGER.info("[VacExtra] t={} -- refill", ticksInWorld);
            var vac = sp.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
            vac.setHasWaterTank(true);
            BlockPos w = BlockPos.containing(sp.getEyePosition().add(sp.getLookAngle().scale(2.5)));
            sl.setBlock(w, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);
            com.pryuan.mcslime.item.VacpackItem.vacuumPulse(sl, sp, false);
            McSlimeMod.LOGGER.info("[VacExtra] water now {}", vac.getWaterAmount());
        });
        if (t == 160) run.accept((sp, sl) -> {
            McSlimeMod.LOGGER.info("[VacExtra] t={} -- spray", ticksInWorld);
            var vac = sp.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
            vac.fillWater(20);
            vac.setSelectedSlot(vac.getWaterSlotIndex());
            com.pryuan.mcslime.item.VacpackItem.shootFromVacpack(sl, sp);
            vac.setSelectedSlot(0);
        });
        if (t == 190) run.accept((sp, sl) -> {
            McSlimeMod.LOGGER.info("[VacExtra] t={} -- shoot chicken", ticksInWorld);
            var vac = sp.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
            int hb = com.pryuan.mcslime.vacpack.VacHotbar.selectedHotbarIndex(sp, vac);
            McSlimeMod.LOGGER.info("[VacExtra] tryInsert chicken -> {}", com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(sp, "chicken:hen", 1));
            com.pryuan.mcslime.item.VacpackItem.shootFromVacpack(sl, sp);
        });
        if (t == 220) run.accept((sp, sl) -> {
            McSlimeMod.LOGGER.info("[VacExtra] t={} -- shoot bread", ticksInWorld);
            var vac = sp.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
            sp.getInventory().setItem(com.pryuan.mcslime.vacpack.VacHotbar.selectedHotbarIndex(sp, vac), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 4));
            com.pryuan.mcslime.item.VacpackItem.shootFromVacpack(sl, sp);
        });
        if (t == 250) run.accept((sp, sl) -> {
            McSlimeMod.LOGGER.info("[VacExtra] t={} -- put away", ticksInWorld);
            com.pryuan.mcslime.item.VacpackItem.toggleEquip(sp);
        });
        if (t >= 290) mc.stop();
    }

    /**
     * The SR2 swaps for hens, chicks, crops, shadow slimes, tarr growth, jetpack booster, toys and phosphor slimes:
     * plays each event at the player and logs whether the sound manager resolved it.
     * -> MCSLIME_CAPTURE_STAGE=review_gameplaysounds
     */
    private static void tickStageGameplaySounds(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) mc.getSoundManager().addListener((sound, weighed, range) -> {
            if ("mcslime".equals(sound.getIdentifier().getNamespace()))
                McSlimeMod.LOGGER.info("[Gameplay] play {} -> {}", sound.getIdentifier(), sound.getSound() == null ? "?" : sound.getSound().getLocation());
        });
        net.minecraft.sounds.SoundEvent[] events = {
                com.pryuan.mcslime.registry.McSlimeSounds.HEN_IDLE.get(), com.pryuan.mcslime.registry.McSlimeSounds.CHICK_IDLE.get(),
                com.pryuan.mcslime.registry.McSlimeSounds.CROP_PLUCK.get(), com.pryuan.mcslime.registry.McSlimeSounds.SLIME_SHADOW_VANISH.get(),
                com.pryuan.mcslime.registry.McSlimeSounds.TARR_GROWTH_WASH.get(), com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(),
                com.pryuan.mcslime.registry.McSlimeSounds.toyHit("beach_ball"), com.pryuan.mcslime.registry.McSlimeSounds.PHOSPHOR_SIZZLE.get()};
        int i = (t - 60) / 25;
        if (t >= 60 && (t - 60) % 25 == 0 && i < events.length) {
            net.minecraft.sounds.SoundEvent e = events[i];
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayers().getFirst();
                sp.level().playSound(null, sp.blockPosition(), e, net.minecraft.sounds.SoundSource.BLOCKS, 0.9F, 1.0F);
            });
        }
        if (t >= 60 + events.length * 25 + 40) mc.stop();
    }

    private static final net.minecraft.world.level.block.Block[] STEP_ROWS = {
            net.minecraft.world.level.block.Blocks.GRASS_BLOCK, net.minecraft.world.level.block.Blocks.STONE,
            net.minecraft.world.level.block.Blocks.GLASS, net.minecraft.world.level.block.Blocks.SNOW_BLOCK,
            net.minecraft.world.level.block.Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE), net.minecraft.world.level.block.Blocks.MOSS_BLOCK,
            net.minecraft.world.level.block.Blocks.OAK_PLANKS, net.minecraft.world.level.block.Blocks.IRON_BLOCK,
            net.minecraft.world.level.block.Blocks.DIRT, net.minecraft.world.level.block.Blocks.DIRT,
            net.minecraft.world.level.block.Blocks.DIRT, net.minecraft.world.level.block.Blocks.DIRT};

    /**
     * SR2 footsteps and environment: sprints over rows of grass / stone / glass / snow / wool / moss / iron / sand /
     * planks, jumps, drops from 6 blocks, then builds a waterfall and a lava pool and boxes the player in to hear cave
     * drips; logs every step / jump / land / ambient sound. -> MCSLIME_CAPTURE_STAGE=review_steps
     */
    private static void tickStageSteps(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) mc.getSoundManager().addListener((sound, weighed, range) -> {
            String id = sound.getIdentifier().toString();
            if (id.contains("step") || id.contains("jump") || id.contains("land") || id.contains("ambient.mcslime") || id.contains("lava")) {
                McSlimeMod.LOGGER.info("[Steps] t={} play {} vol={} at z={} y={}", ticksInWorld, id, String.format("%.2f", sound.getVolume()),
                        String.format("%.1f", mc.player.getZ()), String.format("%.1f", mc.player.getY()));
            }
        });
        java.util.function.Consumer<java.util.function.BiConsumer<ServerPlayer, ServerLevel>> run = f -> server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().getFirst();
            f.accept(sp, (ServerLevel) sp.level());
        });
        int g = (int) groundY;
        if (t == 60) run.accept((sp, sl) -> {
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            for (int i = 0; i < STEP_ROWS.length; i++) {
                for (int dz = 0; dz < 4; dz++) for (int x = -1; x <= 1; x++) {
                    sl.setBlock(new BlockPos(x, g - 1, -i * 4 - dz), STEP_ROWS[i].defaultBlockState(), 3);
                }
            }
            sp.teleportTo(sl, 0.5, g, 1.5, java.util.Set.of(), 180.0F, 10.0F, false);
        });
        if (t >= 80 && t < 190) {
            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
            if (t % 10 == 0) McSlimeMod.LOGGER.info("[Steps] t={} z={} on {}", ticksInWorld, String.format("%.1f", mc.player.getZ()),
                    mc.level.getBlockState(BlockPos.containing(mc.player.getX(), mc.player.getY() - 0.2, mc.player.getZ())).getBlock());
        }
        if (t == 190) {
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
        }
        if (t == 215) mc.options.keyJump.setDown(true);
        if (t == 218) mc.options.keyJump.setDown(false);
        if (t == 260) run.accept((sp, sl) -> {
            McSlimeMod.LOGGER.info("[Steps] t={} -- drop 6 blocks onto stone", ticksInWorld);
            sp.teleportTo(sl, 0.5, g + 6, -5.5, java.util.Set.of(), 180.0F, 10.0F, false);
        });
        if (t == 320) run.accept((sp, sl) -> {
            McSlimeMod.LOGGER.info("[Steps] t={} -- waterfall + lava pool", ticksInWorld);
            sl.setBlock(new BlockPos(9, g + 7, -6), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            sl.setBlock(new BlockPos(9, g + 6, -6), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);
            sl.setBlock(new BlockPos(-9, g + 7, -6), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            sl.setBlock(new BlockPos(-9, g + 6, -6), net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState(), 3);
            for (int x = -12; x <= -10; x++) for (int z = -8; z <= -4; z++)
                sl.setBlock(new BlockPos(x, g - 1, z), net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState(), 3);
        });
        if (t == 420) run.accept((sp, sl) -> McSlimeMod.LOGGER.info("[Steps] t={} nearest waterfall {} lava fall {}", ticksInWorld,
                com.pryuan.mcslime.client.EnvironmentAudioClient.nearestFall(sl, sp.position(), true),
                com.pryuan.mcslime.client.EnvironmentAudioClient.nearestFall(sl, sp.position(), false)));
        if (t == 440) run.accept((sp, sl) -> {
            McSlimeMod.LOGGER.info("[Steps] t={} -- boxed in (cave)", ticksInWorld);
            BlockPos c = sp.blockPosition();
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -1; dy <= 4; dy++) {
                boolean shell = Math.abs(dx) == 3 || Math.abs(dz) == 3 || dy == -1 || dy == 4;
                sl.setBlock(c.offset(dx, dy, dz), shell ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()
                        : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
        });
        if (t == 470) McSlimeMod.LOGGER.info("[Steps] t={} outdoor={}", ticksInWorld, com.pryuan.mcslime.client.ZoneAmbienceClient.outdoor());
        if (t >= 1000) mc.stop();
    }

    private static final String[] PUZZLE_SOUNDS = {"block.mcslime.plort_door.open", "block.mcslime.shadow_door.open",
            "block.mcslime.shadow_door.deposit", "block.mcslime.stabilizing_gate.stabilize", "block.mcslime.unstable_wall.crumble",
            "block.mcslime.map_node.uncover", "block.mcslime.energy_link.connect", "block.mcslime.prisma_barrier.start",
            "entity.mcslime.gigi.award", "block.mcslime.harmonizer.activate", "block.mcslime.plort_statue.activate",
            "block.mcslime.radiant_projector.rotate", "block.mcslime.sea_fog_lamp.on", "block.mcslime.sea_fog_lamp.off",
            "entity.mcslime.prisma.pop"};

    /**
     * SR2 door / gate / puzzle sounds: plays each new event once (every clip must load), then really uses a
     * Radiant Projector and a Sea Fog Lamp. -> MCSLIME_CAPTURE_STAGE=review_puzzlesounds
     */
    private static void tickStagePuzzleSounds(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) mc.getSoundManager().addListener((sound, weighed, range) -> {
            String id = sound.getIdentifier().toString();
            if (id.startsWith("mcslime:")) McSlimeMod.LOGGER.info("[Puzzle] t={} play {} file={}", ticksInWorld, id,
                    sound.getSound() == null ? "?" : sound.getSound().getLocation());
        });
        for (int i = 0; i < PUZZLE_SOUNDS.length; i++) {
            if (t == 100 + i * 12) {
                String id = PUZZLE_SOUNDS[i];
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayers().getFirst();
                    var ev = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("mcslime", id));
                    if (ev == null) McSlimeMod.LOGGER.warn("[Puzzle] not registered: {}", id);
                    else sp.level().playSound(null, sp.blockPosition(), ev, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 1.0F);
                });
            }
        }
        java.util.function.BiConsumer<net.minecraft.world.level.block.Block, Integer> use = (block, dx) -> server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().getFirst();
            ServerLevel sl = (ServerLevel) sp.level();
            BlockPos p = sp.blockPosition().east(dx);
            sl.setBlock(p, block.defaultBlockState(), 3);
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p), net.minecraft.core.Direction.UP, p, false);
            McSlimeMod.LOGGER.info("[Puzzle] t={} use {} -> {}", ticksInWorld, block, sl.getBlockState(p).useWithoutItem(sl, sp, hit));
        });
        if (t == 300) use.accept(com.pryuan.mcslime.registry.McSlimeBlocks.RADIANT_PROJECTOR.get(), 2);
        if (t == 320) use.accept(com.pryuan.mcslime.registry.McSlimeBlocks.SEA_FOG_LAMP.get(), 3);
        if (t == 360) use.accept(com.pryuan.mcslime.registry.McSlimeBlocks.SEA_FOG_LAMP.get(), 3);
        if (t >= 400) mc.stop();
    }

    private static final net.minecraft.world.item.Item[] TRAIL = {   // all different, so the items do not merge
            net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.APPLE, net.minecraft.world.item.Items.CARROT,
            net.minecraft.world.item.Items.POTATO, net.minecraft.world.item.Items.BEETROOT, net.minecraft.world.item.Items.COOKIE,
            net.minecraft.world.item.Items.MELON_SLICE, net.minecraft.world.item.Items.SWEET_BERRIES, net.minecraft.world.item.Items.GLOW_BERRIES,
            net.minecraft.world.item.Items.PUMPKIN_PIE, net.minecraft.world.item.Items.BAKED_POTATO, net.minecraft.world.item.Items.DRIED_KELP,
            net.minecraft.world.item.Items.HONEY_BOTTLE, net.minecraft.world.item.Items.GOLDEN_CARROT};

    private static void tickStageVacPitch(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            server.execute(() -> server.getPlayerList().getPlayers().getFirst().getInventory()
                    .setItem(0, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get())));
            mc.player.getInventory().setSelectedSlot(0);
            mc.getSoundManager().addListener((sound, weighed, range) -> {
                String id = sound.getIdentifier().toString();
                if (id.contains("item_acquire") || id.contains("shoot_pop")) {
                    McSlimeMod.LOGGER.info("[VacPitch] t={} play {} pitch={}", ticksInWorld, id, String.format("%.3f", sound.getPitch()));
                }
            });
            setCamera(server, 0.5, groundY, 1.5, 180.0F, 10.0F);
        }
        if (t == 30) server.execute(() -> {   // a trail of single items straight ahead, so they arrive one by one
            ServerLevel level = server.overworld();
            for (int i = 0; i < 14; i++) {
                var it = new net.minecraft.world.entity.item.ItemEntity(level, 0.5, groundY + 0.2, -1.5 - i * 0.55,
                        new net.minecraft.world.item.ItemStack(TRAIL[i % TRAIL.length]));
                it.setDeltaMovement(0, 0, 0);
                level.addFreshEntity(it);
            }
        });
        if (t >= 40 && t <= 130) mc.options.keyUse.setDown(t < 130);
        if (t == 140) server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            var vac = p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
            int hb = com.pryuan.mcslime.vacpack.VacHotbar.selectedHotbarIndex(p, vac);
            p.getInventory().setItem(hb, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 16));
            McSlimeMod.LOGGER.info("[VacPitch] volley from hotbar slot {}", hb);
        });
        if (t >= 150 && t < 150 + 14 * 5 && (t - 150) % 5 == 0) server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            com.pryuan.mcslime.item.VacpackItem.shootFromVacpack((ServerLevel) p.level(), p);
        });
        if (t == 260) server.execute(() -> {   // after a pause the chain starts over
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            com.pryuan.mcslime.item.VacpackItem.shootFromVacpack((ServerLevel) p.level(), p);
        });
        if (t >= 280) mc.stop();
    }

    private static void tickStageVacSound(Minecraft mc, int t) {
        if (t == 18) {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.player.getInventory().setSelectedSlot(0);
            mc.getSoundManager().addListener((sound, weighed, range) -> {
                String id = sound.getIdentifier().toString();
                if (!id.contains("vacpack")) return;
                if (id.endsWith(".sustained")) vacSoundLoop = sound;
                if (id.endsWith(".end")) vacSoundEndCount++;
                McSlimeMod.LOGGER.info("[VacSound] t={} play {} vol={} pitch={}", ticksInWorld, id,
                        String.format("%.2f", sound.getVolume()), String.format("%.2f", sound.getPitch()));
            });
        }
        boolean hold = (t >= 30 && t < 70) || (t >= 80 && t < 83) || (t >= 100 && t < 140);
        if (t >= 30 && t <= 150) mc.options.keyUse.setDown(hold);
        if (vacSoundLoop != null && t >= 30 && t <= 150
                && ((t >= 68 && t <= 76) || (t >= 81 && t <= 88) || (t >= 138 && t <= 146))) {
            McSlimeMod.LOGGER.info("[VacSound] t={} using={} hum vol={} stopped={}", ticksInWorld,
                    mc.player.isUsingItem(), String.format("%.3f", vacSoundLoop.getVolume()),
                    ((net.minecraft.client.resources.sounds.TickableSoundInstance) vacSoundLoop).isStopped());
        }
        if (t == 160) {
            McSlimeMod.LOGGER.info("[VacSound] done: end sound played {} time(s) for 3 releases (expected 0)", vacSoundEndCount);
            mc.stop();
        }
    }

    private static void tickStageVacBlock(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            server.execute(() -> {
                ServerLevel level = server.overworld();
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 3));
                p.getInventory().setItem(2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 12));
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(0, (int) groundY, -2), net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState());
            });
            // stand at (0.5, z=1.5) looking at the cobblestone at z=-2 (slightly down)
            setCamera(server, 0.5, groundY, 1.5, 180.0F, 18.0F);
        } else if (t == 30) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                for (int i = 0; i < 3; i++) {
                    net.minecraft.world.entity.item.ItemEntity it = new net.minecraft.world.entity.item.ItemEntity(level, 0.5 + (i - 1) * 0.6, groundY + 0.2, -0.8,
                            new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get()));
                    it.setDeltaMovement(0, 0, 0);
                    level.addFreshEntity(it);
                }
            });
        }
        if (t >= 34 && t <= 70 && t % 4 == 0) vacPulse(server);
        if (t > 70 && t <= 120 && t % 4 == 0) server.execute(() -> com.pryuan.mcslime.item.VacpackItem.vacuumPulse(server.overworld(),
                server.getPlayerList().getPlayers().getFirst(), t <= 98));   // Shift-suction for a while, then plain suction
        if (t == 40) grab(mc, "vacblock_mining.png");
        if (t == 104 && mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        if (t == 104) server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        });
        if (t == 124) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                int invPlorts = 0;
                for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                    if (p.getInventory().getItem(i).is(com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get())) invPlorts += p.getInventory().getItem(i).getCount();
                }
                var vac = p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < 4; i++) sb.append(vac.getSlot(i).entryId).append('x').append(vac.getSlot(i).count).append(' ');
                McSlimeMod.LOGGER.info("[VacCheck] server mode={} client mode={}", p.gameMode(),
                        mc.gameMode == null ? null : mc.gameMode.getPlayerMode());
                McSlimeMod.LOGGER.info("[VacCheck] plorts in inventory={} cobble still there={} vac=[{}]", invPlorts,
                        !server.overworld().getBlockState(new net.minecraft.core.BlockPos(0, (int) groundY, -2)).isAir(), sb);
            });
            grab(mc, "vacblock_hud.png");
        } else if (t == 130) {
            mc.stop();
        }
    }

    // Partner：圍欄跟著地形（柱子各自站在不同高度的地面上）、Cotton w 嘴，-Dmcslime.captureStage=review_slope
    private static void setupStudioSlope(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        int g = (int) groundY;
        // terraces: x >= 1 one block up, x >= 3 two blocks up
        for (int x = -6; x <= 8; x++) for (int z = -6; z <= 6; z++) {
            int h = x >= 3 ? 2 : (x >= 1 ? 1 : 0);
            for (int y = 0; y < h; y++) level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, g + y, z),
                    net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
        }
        var data = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level);
        for (var z : java.util.List.copyOf(data.getZones())) data.removeZone(z.id());
        java.util.List<com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D> pts = java.util.List.of(
                new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(-3.5, -3.5),
                new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(5.5, -3.5),
                new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(5.5, 3.5),
                new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(-3.5, 3.5));
        data.addZone(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(pts, groundY, 1, false, false, false));
        com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZones(level);
        spawnStudioSlime(level, McSlimeEntities.COTTON_SLIME.get(), -1.5, groundY, 0.5, SlimeExpression.NEUTRAL);
        BaseSlimeEntity hi = McSlimeEntities.PINK_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        hi.setPos(4.5, groundY + 2, 0.5);
        level.addFreshEntity(hi);   // AI on: must stay inside on the high terrace
        hopIdle = hi;
        sceneBuilt = true;
    }

    private static void tickStageSlope(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 1.0, groundY + 3.5, 13.0, 180.0F, 22.0F);
        } else if (t == 50) {
            grab(mc, "slope_corral.png");
        } else if (t == 54) {
            setCamera(server, -1.5, groundY - 0.9, 2.2, 180.0F, 8.0F);
        } else if (t == 80) {
            grab(mc, "cotton_w_mouth.png");
        } else if (t == 84) {
            setCamera(server, 13.0, groundY + 3.0, 0.5, 90.0F, 18.0F);
        } else if (t == 110) {
            grab(mc, "slope_corral_side.png");
        } else if (t == 600) {
            server.execute(() -> McSlimeMod.LOGGER.info("[SlopeCheck] high pink at x={} y={} z={} inside={}",
                    String.format("%.2f", hopIdle.getX()), String.format("%.2f", hopIdle.getY()), String.format("%.2f", hopIdle.getZ()),
                    hopIdle.getX() > -3.5 && hopIdle.getX() < 5.5 && hopIdle.getZ() > -3.5 && hopIdle.getZ() < 3.5));
        } else if (t == 606) {
            mc.stop();
        }
    }

    // Partner：跳躍高度與爬一格（idle 原地跳、0.85 格高；前方有一格方塊時才跳高），-Dmcslime.captureStage=review_hop
    private static BaseSlimeEntity hopIdle, hopClimb;
    private static double hopBaseY, hopPeak, hopStartX, hopStartZ, hopMaxDrift;
    private static int hopCount, hopInPlace;
    private static boolean hopWasGround = true;

    private static void setupStudioHop(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        // 1-block step at x=6..8 with food on top for the climbing slime
        for (int x = 6; x <= 8; x++) for (int z = -1; z <= 1; z++) {
            level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, (int) groundY, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        }
        hopIdle = McSlimeEntities.PINK_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        hopIdle.setPos(-3.5, groundY, 0.5);
        hopIdle.setHunger(0);
        level.addFreshEntity(hopIdle);
        hopClimb = McSlimeEntities.HONEY_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        hopClimb.setPos(4.5, groundY, 0.5);
        hopClimb.setHunger(90);
        level.addFreshEntity(hopClimb);
        hopBaseY = groundY;
        hopStartX = -3.0; hopStartZ = 0.5;
        sceneBuilt = true;
    }

    private static void tickStageHop(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 1.0, groundY + 0.5, 8.0, 180.0F, 14.0F);
        } else if (t == 30) {
            server.execute(() -> {
                net.minecraft.world.entity.item.ItemEntity food = new net.minecraft.world.entity.item.ItemEntity(server.overworld(),
                        7.5, groundY + 1.1, 0.5, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.MINT_MANGO.get()));
                food.setDeltaMovement(0, 0, 0);
                food.setPickUpDelay(32767);
                server.overworld().addFreshEntity(food);
            });
        }
        if (t > 30 && t < 640) {
            server.execute(() -> {
                if (hopIdle == null || hopClimb == null) return;
                hopPeak = Math.max(hopPeak, hopIdle.getY() - hopBaseY);
                boolean ground = hopIdle.onGround();
                if (hopWasGround && !ground) {
                    hopCount++;
                    hopStartX = hopIdle.getX(); hopStartZ = hopIdle.getZ();
                }
                if (!hopWasGround && ground) {
                    double moved = Math.hypot(hopIdle.getX() - hopStartX, hopIdle.getZ() - hopStartZ);
                    if (moved < 0.05) hopInPlace++;
                    McSlimeMod.LOGGER.info("[HopCheck] hop #{} peak={} moved={}", hopCount, String.format("%.3f", hopPeak), String.format("%.3f", moved));
                    hopPeak = 0;
                }
                hopWasGround = ground;
            });
        }
        if (t == 200) grab(mc, "hop_mid.png");
        if (t == 640) {
            server.execute(() -> McSlimeMod.LOGGER.info("[HopCheck] idle hops={} inPlace={} climber y={} (step top={}) ate={}",
                    hopCount, hopInPlace, String.format("%.2f", hopClimb.getY()), groundY + 1,
                    server.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(5, groundY, -2, 10, groundY + 3, 3),
                            e -> e.getItem().is(com.pryuan.mcslime.registry.McSlimeItems.MINT_MANGO.get())).isEmpty()));
            grab(mc, "hop_end.png");
        } else if (t == 650) {
            mc.stop();
        }
    }

    // Partner：史萊姆吃東西（吞下→脹大→吐出粉晶）與地上的立體粉晶，-Dmcslime.captureStage=review_eat
    private static void setupStudioEat(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity
                    || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        spawnStudioSlime(level, McSlimeEntities.HONEY_SLIME.get(), 0.5, groundY, 0.5, SlimeExpression.HAPPY);
        sceneBuilt = true;
    }

    private static void tickStageEat(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 2.2, groundY - 0.75, 3.6, 155.0F, 9.0F);
        } else if (t == 40) {
            server.execute(() -> {
                for (Entity e : server.overworld().getAllEntities()) {
                    if (e instanceof BaseSlimeEntity s) s.feedItem(new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.MINT_MANGO.get()), null);
                }
            });
        }
        int k = t - 40;
        if (k == 2 || k == 4 || k == 7 || k == 12 || k == 20 || k == 24 || k == 25 || k == 26 || k == 27 || k == 29 || k == 33 || k == 45) {
            grab(mc, String.format("eat_%02d.png", k));
        }
        if (t == 90) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                for (Entity e : level.getAllEntities()) {
                    if (e instanceof BaseSlimeEntity || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
                }
                String[] ids = {"pink", "honey", "tabby", "boom", "rad", "crystal", "phosphor", "mosaic", "twin", "quantum", "saber", "angler"};
                for (int i = 0; i < ids.length; i++) {
                    net.minecraft.world.item.Item it = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(McSlimeMod.id(ids[i] + "_plort"));
                    double x = (i % 6 - 2.5) * 0.55 + 0.5, z = (i / 6) * 0.7;
                    net.minecraft.world.entity.item.ItemEntity p = new net.minecraft.world.entity.item.ItemEntity(level, x, groundY + 0.05, z, new net.minecraft.world.item.ItemStack(it));
                    p.setDeltaMovement(0, 0, 0);
                    p.setNoGravity(false);
                    level.addFreshEntity(p);
                }
            });
            setCamera(server, 0.5, groundY + 0.3, 2.6, 180.0F, 36.0F);
        } else if (t == 120) {
            grab(mc, "plorts_ground.png");
        } else if (t == 124) {
            setCamera(server, 0.0, groundY - 0.8, 1.5, 180.0F, 28.0F);
        } else if (t == 146) {
            grab(mc, "plorts_ground_close.png");
        } else if (t == 150) {
            setTime(server, 18000);
            setCamera(server, 0.5, groundY + 0.3, 2.6, 180.0F, 36.0F);
        } else if (t == 172) {
            grab(mc, "plorts_ground_night.png");
        } else if (t == 178) {
            mc.stop();
        }
    }

    // Partner：真空槍吸入過程（史萊姆、雞、結晶依序被吸）與格子圖示，-Dmcslime.captureStage=review_vacuum
    private static void setupStudioVacuum(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity
                    || e instanceof net.minecraft.world.entity.item.ItemEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get()));
        player.getInventory().setSelectedSlot(0);
        com.pryuan.mcslime.vacpack.VacpackInventoryModel vac = player.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
        for (int i = 0; i < 4; i++) vac.getSlot(i).clear();
        vac.tryInsert("slime:tabby:radiant", 3);
        player.syncData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
        sceneBuilt = true;
    }

    /** Vacuum targets need physics (no-AI display mobs would not fly toward the nozzle). */
    private static void wakeVacTargets(IntegratedServer server) {
        for (Entity e : server.overworld().getAllEntities()) {
            if (e instanceof net.minecraft.world.entity.Mob m) m.setNoAi(false);
        }
    }

    private static void vacPulse(IntegratedServer server) {
        server.execute(() -> {
            if (server.getPlayerList().getPlayers().isEmpty()) return;
            com.pryuan.mcslime.item.VacpackItem.vacuumPulse(server.overworld(), server.getPlayerList().getPlayers().getFirst());
        });
    }

    private static void tickStageVacuum(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, groundY + 0.4, 5.0, 180.0F, 14.0F);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        } else if (t == 30) {
            server.execute(() -> { spawnStudioSlime(server.overworld(), McSlimeEntities.PINK_SLIME.get(), 0.5, groundY, -0.5, SlimeExpression.HAPPY); wakeVacTargets(server); });
        } else if (t == 70) {
            server.execute(() -> { spawnReviewChicken(server.overworld(), "hen_hen", 0.0, -0.8); wakeVacTargets(server); });
        } else if (t == 110) {
            server.execute(() -> {
                net.minecraft.world.entity.item.ItemEntity plort = new net.minecraft.world.entity.item.ItemEntity(server.overworld(),
                        0.5, groundY + 0.2, -0.5, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get()));
                plort.setDeltaMovement(0, 0, 0);
                server.overworld().addFreshEntity(plort);
            });
        }
        // suction pulses (holding right click repeats every ~4 ticks)
        if ((t >= 40 && t <= 64) || (t >= 80 && t <= 104) || (t >= 120 && t <= 144)) {
            if (t % 3 == 0) vacPulse(server);
        }
        for (int base : new int[] {40, 80, 120}) {
            int k = t - base;
            if (k == 3 || k == 6 || k == 9 || k == 12 || k == 15) {
                String what = base == 40 ? "slime" : (base == 80 ? "chicken" : "plort");
                grab(mc, "vacuum_" + what + "_" + (k / 3) + ".png");
            }
        }
        if (t == 156) {
            grab(mc, "vacuum_hud.png");
        } else if (t == 160) {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            server.execute(() -> { spawnStudioSlime(server.overworld(), McSlimeEntities.PINK_SLIME.get(), 0.5, groundY, -0.5, SlimeExpression.HAPPY); wakeVacTargets(server); });
        } else if (t > 170 && t <= 190 && t % 3 == 0) {
            vacPulse(server);
            if (t == 177 || t == 183) grab(mc, "vacuum_thirdperson_" + t + ".png");
        } else if (t == 200) {
            mc.stop();
        }
    }

    // Partner：SR2 全部雞種審核（前排成雞 10 種、後排小雞 7 種），-Dmcslime.captureStage=review_chickens
    private static void setupStudioAllChickens(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        java.util.List<String> adults = com.pryuan.mcslime.entity.chicken.SRChickenBreed.adultVariants();
        java.util.List<String> chicks = new java.util.ArrayList<>();
        for (String v : com.pryuan.mcslime.entity.chicken.SRChickenBreed.allVariants()) {
            if (!adults.contains(v)) chicks.add(v);
        }
        for (int i = 0; i < adults.size(); i++) {
            spawnReviewChicken(level, adults.get(i), (i - (adults.size() - 1) / 2.0) * 0.95, -0.4);
        }
        for (int i = 0; i < chicks.size(); i++) {
            spawnReviewChicken(level, chicks.get(i), (i - (chicks.size() - 1) / 2.0) * 0.95, 1.0);
        }
        sceneBuilt = true;
    }

    private static void spawnReviewChicken(ServerLevel level, String variant, double x, double z) {
        com.pryuan.mcslime.entity.chicken.SRChickenEntity c =
                McSlimeEntities.getChickenType(variant).create(level, EntitySpawnReason.COMMAND);
        if (c == null) return;
        c.setVariant(variant);
        c.setPos(x + 0.5, groundY, z + 0.5);
        c.setNoAi(true);
        c.setYRot(0.0F); c.setYBodyRot(0.0F); c.setYHeadRot(0.0F);
        level.addFreshEntity(c);
    }

    private static void tickStageAllChickens(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, groundY - 0.2, 6.4, 180.0F, 14.0F);
        } else if (t == 42) {
            grab(mc, "chickens_all_front.png");
        } else if (t == 48) {
            setCamera(server, -1.9, groundY - 0.9, 3.3, 180.0F, 10.0F);
        } else if (t == 72) {
            grab(mc, "chickens_left_close.png");
        } else if (t == 78) {
            setCamera(server, 2.9, groundY - 0.9, 3.3, 180.0F, 10.0F);
        } else if (t == 102) {
            grab(mc, "chickens_right_close.png");
        } else if (t == 108) {
            setCamera(server, 6.6, groundY - 0.4, 3.6, 125.0F, 14.0F);
        } else if (t == 132) {
            grab(mc, "chickens_side.png");
        } else if (t == 138) {
            setCamera(server, 0.5, groundY - 0.2, -5.0, 0.0F, 16.0F);
        } else if (t == 162) {
            grab(mc, "chickens_back.png");
        } else if (t == 168) {
            // Thundercluck close-up (it is the 8th adult: x = (7 - 4.5) * 0.95 + 0.5)
            setCamera(server, 4.2, groundY - 0.95, 1.5, 135.0F, 8.0F);
        } else if (t == 192) {
            grab(mc, "chickens_thundercluck_close.png");
        } else if (t == 200) {
            mc.stop();
        }
    }

    // SR2 圓胖雞的審核：review_hen＝雞雞在中間、後面放公雞；review_roostro＝公雞在中間、後面放雞雞；
    // review_chickadoo＝小雞在中間、後面放雞雞；粉紅史萊姆比大小
    private static void setupStudioHen(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        boolean rooster = "review_roostro".equals(CAPTURE_STAGE);
        boolean chick = "review_chickadoo".equals(CAPTURE_STAGE);
        spawnReviewChicken(level, rooster ? com.pryuan.mcslime.entity.chicken.SRChickenEntity.ROOSTRO
                : chick ? com.pryuan.mcslime.entity.chicken.SRChickenEntity.CHICKADOO
                : com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN, 0.0, 0.0);
        spawnReviewChicken(level, rooster || chick ? com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN
                : com.pryuan.mcslime.entity.chicken.SRChickenEntity.ROOSTRO, 1.4, -2.5);
        BaseSlimeEntity pink = McSlimeEntities.PINK_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (pink != null) {
            pink.setExpression(SlimeExpression.HAPPY);
            pink.setPos(-0.9, groundY, -2.0);
            pink.setNoAi(true);
            pink.setYRot(0.0F); pink.setYBodyRot(0.0F); pink.setYHeadRot(0.0F);
            level.addFreshEntity(pink);
        }
        sceneBuilt = true;
    }

    private static void tickStageHen(Minecraft mc, IntegratedServer server, int t) {
        boolean chick = "review_chickadoo".equals(CAPTURE_STAGE);
        String pre = "review_roostro".equals(CAPTURE_STAGE) ? "roostro_" : chick ? "chickadoo_" : "hen_";
        double k = "review_roostro".equals(CAPTURE_STAGE) ? 1.3 : chick ? 0.7 : 1.0;   // rooster taller, chick smaller
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, groundY - 1.15, 0.5 + (3.0 - 0.5) * k, 180.0F, 5.0F);
        } else if (t == 42) {
            grab(mc, pre + "front.png");
        } else if (t == 48) {
            setCamera(server, 0.5 + (2.3 - 0.5) * k, groundY - 1.1, 0.5 + (2.3 - 0.5) * k, 135.0F, 8.0F);
        } else if (t == 72) {
            grab(mc, pre + "3q.png");
        } else if (t == 78) {
            setCamera(server, 0.5 + (2.6 - 0.5) * k, groundY - 1.1, 0.5, 90.0F, 8.0F);
        } else if (t == 102) {
            grab(mc, pre + "side.png");
        } else if (t == 108) {
            setCamera(server, 0.5 + (-1.05 - 0.5) * k, groundY - 0.95, 0.5 + (-1.05 - 0.5) * k, -45.0F, 16.0F);
        } else if (t == 132) {
            grab(mc, pre + "back.png");
        } else if (t == 138) {
            setCamera(server, 0.5, groundY - 0.6, 4.6, 180.0F, 12.0F);
        } else if (t == 162) {
            grab(mc, pre + "with_others.png");
        } else if (t == 170) {
            mc.stop();
        }
    }

    // 七隻小雞排一排（review_chicks）：Chickadoo、荊棘、糖果、彩繪、海、石頭、雷電，旁邊放雞雞比大小
    // 八隻成雞排一排（review_adults）：石頭、海、荊棘、彩繪、糖果、雷電、老母雞、老公雞，最左邊放雞雞
    private static void setupStudioChicks(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        if ("review_adults".equals(CAPTURE_STAGE)) {
            String[] adults = {"hen_hen", "stony_hen", "sea_hen", "briar_hen", "painted_hen", "candied_hen", "thundercluck", "elder_hen", "elder_roostro"};
            for (int i = 0; i < adults.length; i++) {
                spawnReviewChicken(level, adults[i], (i - 4) * 1.5, 0.0);
            }
            sceneBuilt = true;
            return;
        }
        String[] chicks = {"chickadoo", "briar_chick", "candied_chick", "painted_chick", "sea_chick", "stony_chick", "thunder_chick"};
        for (int i = 0; i < chicks.length; i++) {
            spawnReviewChicken(level, chicks[i], (i - 3) * 0.6, 0.0);
        }
        spawnReviewChicken(level, com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN, 2.6, -0.6);
        sceneBuilt = true;
    }

    private static void tickStageChicks(Minecraft mc, IntegratedServer server, int t) {
        boolean adults = "review_adults".equals(CAPTURE_STAGE);
        String pre = adults ? "adults_" : "chicks_";
        double k = adults ? 2.6 : 1.0;   // the adult row is longer: step back
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5 + (0.5 - 0.5) * k, groundY - 1.2 + (k - 1) * 0.5, 0.5 + (3.0 - 0.5) * k, 180.0F, 10.0F);
        } else if (t == 42) {
            grab(mc, pre + "front.png");
        } else if (t == 48) {
            setCamera(server, 0.5 + (2.9 - 0.5) * k, groundY - 1.15 + (k - 1) * 0.5, 0.5 + (2.6 - 0.5) * k, 135.0F, 12.0F);
        } else if (t == 72) {
            grab(mc, pre + "3q_right.png");
        } else if (t == 78) {
            setCamera(server, 0.5 + (-1.9 - 0.5) * k, groundY - 1.15 + (k - 1) * 0.5, 0.5 + (2.6 - 0.5) * k, -135.0F, 12.0F);
        } else if (t == 102) {
            grab(mc, pre + "3q_left.png");
        } else if (t == 108) {
            setCamera(server, 0.5 + (2.9 - 0.5) * k, groundY - 1.0 + (k - 1) * 0.5, 0.5 + (-1.6 - 0.5) * k, 45.0F, 16.0F);
        } else if (t == 132) {
            grab(mc, pre + "back.png");
        } else if (!adults && t == 140) {
            mc.stop();
        } else if (adults && t >= 140) {
            // one close 3/4 shot per adult (row x = -6..6 step 1.5, left to right)
            int i = (t - 140) / 30, r = (t - 140) % 30;
            if (i >= 9) {
                mc.stop();
            } else if (r == 0) {
                setCamera(server, (i - 4) * 1.5 + 0.5 + 0.7, groundY - 1.1, 0.5 + 1.6, 156.4F, 10.0F);
            } else if (r == 24) {
                grab(mc, "adult_close_" + i + ".png");
            }
        }
    }

    // 光影 session: Resource Detector toy (MCSLIME_CAPTURE_STAGE=review_resource_detector). Grass floor, three nodes
    // north of the player (charged Jellystone 14 blocks away, a harvested one nearer, a charged hive further), the
    // detector in the main hand (HUD + trail) and one lying on the ground for the model close-ups.
    private static void setupStudioResourceDetector(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof ServerPlayer)) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        int g = groundY;
        for (int bx = -12; bx <= 12; bx++) {
            for (int bz = -26; bz <= 8; bz++) {
                level.setBlock(new BlockPos(bx, g - 1, bz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                for (int by = 0; by < 4; by++) {
                    level.setBlock(new BlockPos(bx, g + by, bz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        var R = com.pryuan.mcslime.block.ResourceNodeBlock.RESOURCE;
        var C = com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED;
        var N = com.pryuan.mcslime.block.ResourceNodeBlock.NodeResource.class;
        level.setBlock(new BlockPos(-3, g, -12), com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_MINERAL.get()
                .defaultBlockState().setValue(R, Enum.valueOf(N, "JELLYSTONE")).setValue(C, true), 3);
        level.setBlock(new BlockPos(3, g, -6), com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_MINERAL.get()
                .defaultBlockState().setValue(R, Enum.valueOf(N, "JELLYSTONE")).setValue(C, false), 3);
        level.setBlock(new BlockPos(6, g, -22), com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_HIVE.get()
                .defaultBlockState().setValue(R, Enum.valueOf(N, "WILD_HONEY")).setValue(C, true), 3);
        com.pryuan.mcslime.entity.toy.SlimeToyEntity ent = McSlimeEntities.SLIME_TOY.get().create(level, EntitySpawnReason.COMMAND);
        if (ent != null) {
            ent.setToyId("resource_detector");
            ent.setPos(6.5, g, 4.5);
            ent.setNoAi(true);
            ent.setYRot(0.0F);
            ent.setYBodyRot(0.0F);
            ent.setYHeadRot(0.0F);
            level.addFreshEntity(ent);
        }
        if (!server.getPlayerList().getPlayers().isEmpty()) {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.RESOURCE_DETECTOR.get()));
            player.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.POWER_CELL.get()));
            player.getInventory().setItem(2, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.TRASH_CAN.get()));
            player.getInventory().setSelectedSlot(0);
        }
        sceneBuilt = true;
    }

    // 光影 session: the 8 teleporter colours and the home portal on one quartz floor, frozen at one game time, for a
    // pixel-for-pixel check of PlayerTeleporterRenderer before / after a change (MCSLIME_CAPTURE_STAGE=review_tp_palettes).
    // /tick freeze holds the partial tick at 1.0 (DeltaTracker), and the game time is pinned on server and client, so
    // the rings' phase is the same on every run.
    private static void setupStudioTpPalettes(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof ServerPlayer)) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        int g = groundY;
        for (int bx = -15; bx <= 15; bx++) {
            for (int bz = -15; bz <= 15; bz++) {
                level.setBlock(new BlockPos(bx, g - 1, bz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                for (int by = 0; by < 10; by++) {
                    level.setBlock(new BlockPos(bx, g + by, bz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        for (int i = 0; i < 9; i++) {
            BlockPos p = new BlockPos((i % 3 - 1) * 3, g, (i / 3 - 1) * 3);
            level.setBlock(p, i < 8
                    ? com.pryuan.mcslime.registry.McSlimeBlocks.TELEPORTER.get().defaultBlockState()
                            .setValue(com.pryuan.mcslime.block.TeleporterBlock.CHANNEL, i)
                    : com.pryuan.mcslime.registry.McSlimeBlocks.HOME_PORTAL.get().defaultBlockState(), 3);
        }
        sceneBuilt = true;
    }

    private static void pinTpTime(Minecraft mc, IntegratedServer server) {
        server.execute(() -> ((net.minecraft.world.level.storage.ServerLevelData) server.overworld().getLevelData()).setGameTime(1000L));
        if (mc.level != null && mc.level.getLevelData() instanceof net.minecraft.client.multiplayer.ClientLevel.ClientLevelData d) {
            d.setGameTime(1000L);
        }
        mc.particleEngine.clearParticles();
    }

    /** Holds the client camera still (position, look and the last tick's values the frame interpolates from). */
    private static void pinTpCamera(Minecraft mc, double x, double y, double z, float yRot, float xRot) {
        var p = mc.player;
        if (p == null) return;
        p.getAbilities().flying = true;
        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        p.setPos(x, y, z);
        p.xo = x; p.yo = y; p.zo = z;
        p.xOld = x; p.yOld = y; p.zOld = z;
        p.setYRot(yRot); p.setXRot(xRot); p.yRotO = yRot; p.xRotO = xRot;
        p.setYHeadRot(yRot); p.yHeadRotO = yRot;
    }

    private static void tickStageTpPalettes(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t > 40 && t <= 100) pinTpCamera(mc, 0.5, gy + 7.0, 9.5, 180.0F, 40.0F);
        else if (t > 100 && t <= 140) pinTpCamera(mc, 0.5, gy + 2.2, 8.5, 180.0F, 12.0F);
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear"));
            setCamera(server, 0.5, gy + 7.0, 9.5, 180.0F, 40.0F);
        } else if (t == 40) {
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "tick freeze"));
        } else if (t == 60 || t == 90 || t == 125) {
            pinTpTime(mc, server);
        } else if (t == 70) {
            grab(mc, "tp_palettes_a.png");
        } else if (t == 100) {
            grab(mc, "tp_palettes_b.png");
            setCamera(server, 0.5, gy + 2.2, 8.5, 180.0F, 12.0F);
        } else if (t == 135) {
            grab(mc, "tp_palettes_side.png");
        } else if (t == 145) {
            mc.stop();
        }
    }

    // 光影 session: SR2's Grey Labyrinth Portal (MCSLIME_CAPTURE_STAGE=review_grey_portal). On grass, facing south,
    // a home portal and a pink teleporter beside it for scale; the item and the blueprint in the hotbar; then the player
    // stands on the pad for the dwell and is sent to the Impossible Sky landing.
    private static void setupStudioGreyPortal(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof ServerPlayer)) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        int g = groundY;
        for (int bx = -12; bx <= 12; bx++) {
            for (int bz = -12; bz <= 12; bz++) {
                level.setBlock(new BlockPos(bx, g - 1, bz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                for (int by = 0; by < 6; by++) {
                    level.setBlock(new BlockPos(bx, g + by, bz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        level.setBlock(new BlockPos(0, g, 0), com.pryuan.mcslime.registry.McSlimeBlocks.GREY_LABYRINTH_PORTAL.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.GreyLabyrinthPortalBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
        level.setBlock(new BlockPos(5, g, 0), com.pryuan.mcslime.registry.McSlimeBlocks.HOME_PORTAL.get().defaultBlockState(), 3);
        level.setBlock(new BlockPos(-5, g, 0), com.pryuan.mcslime.registry.McSlimeBlocks.TELEPORTER.get().defaultBlockState(), 3);
        if (!server.getPlayerList().getPlayers().isEmpty()) {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.GREY_LABYRINTH_PORTAL.get()));
            player.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.GREY_LABYRINTH_PORTAL_BLUEPRINT.get()));
            player.getInventory().setItem(2, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.HOME_PORTAL_ITEM.get()));
            player.getInventory().setSelectedSlot(0);
        }
        sceneBuilt = true;
    }

    private static int glpLanded = -1;

    private static void tickStageGreyPortal(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear"));
            setCamera(server, 0.5, gy + 1.3, 5.2, 180.0F, 20.0F);
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "tick unfreeze"));
        } else if (t == 60) {
            grab(mc, "glp_front.png");
            setCamera(server, 4.2, gy + 2.6, 4.2, 135.0F, 32.0F);
        } else if (t == 85) {
            grab(mc, "glp_iso.png");
            setCamera(server, 0.5, gy + 4.6, 0.6, 180.0F, 89.0F);
        } else if (t == 110) {
            grab(mc, "glp_top.png");
            setCamera(server, 0.5, gy + 2.0, 11.0, 180.0F, 10.0F);
        } else if (t == 135) {
            grab(mc, "glp_scale.png");
            setCamera(server, 0.0, gy + 1.4, 4.0, 160.0F, 8.0F);
            mc.gui.hud.toggle();
        } else if (t == 165) {
            grab(mc, "glp_hotbar.png");
            mc.gui.hud.toggle();
            setCamera(server, 0.5, gy + 0.32, 0.5, 180.0F, 0.0F);   // onto the pad for the dwell (30 ticks)
        } else if (t > 200 && glpLanded < 0 && mc.level != null
                && com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL.equals(mc.level.dimension())) {
            glpLanded = t;   // the labyrinth's landing chunks can take a while to generate on the first send
            McSlimeMod.LOGGER.info("[GreyPortal] t={} arrived in {} at {}", t, mc.level.dimension().identifier(),
                    mc.player == null ? "?" : mc.player.blockPosition());
        } else if (glpLanded > 0 && t == glpLanded + 80) {
            grab(mc, "glp_landing.png");
        } else if ((glpLanded > 0 && t == glpLanded + 90) || t == 2400) {
            if (glpLanded < 0) McSlimeMod.LOGGER.info("[GreyPortal] never left {}", mc.level == null ? "?" : mc.level.dimension().identifier());
            mc.stop();
        }
    }

    private static void tickStageResourceDetector(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            if (mc.player != null) mc.player.getInventory().setSelectedSlot(0);
            mc.gui.hud.toggle();                                  // HUD back on for the held shots
            setCamera(server, 0.5, gy, 4.5, 180.0F, 6.0F);
        } else if (t == 70) {
            grab(mc, "rd_held_hud.png");
            setCamera(server, -1.0, gy, -3.0, 200.0F, 10.0F);    // closer, the node off to the side
        } else if (t == 110) {
            grab(mc, "rd_held_near.png");
            mc.gui.hud.toggle();
            setCamera(server, 6.5, gy - 1.1, 7.4, 180.0F, 14.0F);
        } else if (t == 140) {
            grab(mc, "rd_ground_front.png");
            setCamera(server, 8.6, gy - 0.9, 6.6, 135.0F, 18.0F);
        } else if (t == 165) {
            grab(mc, "rd_ground_iso.png");
            setCamera(server, 6.5, gy - 1.1, 1.6, 0.0F, 14.0F);
        } else if (t == 190) {
            grab(mc, "rd_ground_back.png");
            setCamera(server, 3.8, gy - 1.1, 4.5, -90.0F, 12.0F);
        } else if (t == 215) {
            grab(mc, "rd_ground_side.png");
        } else if (t == 225) {
            mc.stop();
        }
    }

    // 25 3D Slime Toys Showcase (-Dmcslime.captureStage=review_toys)
    private static void setupStudioToys(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof ServerPlayer)) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        // Clean flat quartz stage platform (x in -5..5, z in -5..5)
        for (int bx = -5; bx <= 5; bx++) {
            for (int bz = -5; bz <= 5; bz++) {
                level.setBlock(new BlockPos(bx, groundY - 1, bz),
                        net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                level.setBlock(new BlockPos(bx, groundY, bz),
                        net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
        }
        java.util.List<com.pryuan.mcslime.item.SlimeToyItem> toys = new java.util.ArrayList<>();
        com.pryuan.mcslime.registry.McSlimeItems.getAllToyItems().forEach(t -> toys.add(t.get()));
        for (int i = 0; i < toys.size(); i++) {
            com.pryuan.mcslime.entity.toy.SlimeToyEntity ent =
                    McSlimeEntities.SLIME_TOY.get().create(level, EntitySpawnReason.COMMAND);
            if (ent == null) continue;
            ent.setToyId(toys.get(i).getToyId());
            int col = i % 5;
            int row = i / 5;
            double x = (col - 2.0) * 1.45 + 0.5;
            double z = (row - 2.0) * 1.45 + 0.5;
            ent.setPos(x, groundY, z);
            ent.setNoAi(true);
            ent.setYRot(15.0F);
            ent.setYBodyRot(15.0F);
            ent.setYHeadRot(15.0F);
            level.addFreshEntity(ent);
        }
        sceneBuilt = true;
    }

    private static void tickStageToys(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, groundY + 1.58, 7.6, 180.0F, 24.0F);
        } else if (t == 42) {
            grab(mc, "toys_all_front.png");
        } else if (t == 48) {
            setCamera(server, 0.5, groundY - 0.12, 4.6, 180.0F, 18.0F);
        } else if (t == 72) {
            grab(mc, "toys_front_rows_close.png");
        } else if (t == 78) {
            setCamera(server, 0.5, groundY - 0.02, 1.2, 180.0F, 20.0F);
        } else if (t == 102) {
            grab(mc, "toys_back_rows_close.png");
        } else if (t == 108) {
            setCamera(server, 5.2, groundY - 1.17, 1.0, 100.0F, 5.0F);
        } else if (t == 132) {
            grab(mc, "toys_ground_side.png");
        } else if (t == 142) {
            mc.stop();
        }
    }

    // Tabby & Hunter Whiskers Verification (-Dmcslime.captureStage=review_whiskers)
    private static void setupStudioWhiskers(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof ServerPlayer)) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        spawnStudioSlime(level, McSlimeEntities.TABBY_SLIME.get(), -1.2, groundY, 0.5, SlimeExpression.NEUTRAL);
        spawnStudioSlime(level, McSlimeEntities.HUNTER_SLIME.get(), 1.2, groundY, 0.5, SlimeExpression.NEUTRAL);
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity l1 = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (l1 != null) {
            l1.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.PINK);
            l1.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.TABBY);
            l1.setExpression(SlimeExpression.HAPPY);
            l1.setPos(-1.6, groundY, -2.0);
            l1.setNoAi(true);
            l1.setYRot(0.0F); l1.setYBodyRot(0.0F); l1.setYHeadRot(0.0F);
            level.addFreshEntity(l1);
        }
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity l2 = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (l2 != null) {
            l2.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.HONEY);
            l2.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.HUNTER);
            l2.setExpression(SlimeExpression.NEUTRAL);
            l2.setPos(1.6, groundY, -2.0);
            l2.setNoAi(true);
            l2.setYRot(0.0F); l2.setYBodyRot(0.0F); l2.setYHeadRot(0.0F);
            level.addFreshEntity(l2);
        }
        sceneBuilt = true;
    }

    private static void tickStageWhiskers(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY - 0.65, 3.6, 180.0F, 8.0F);
        } else if (t == 42) {
            grab(mc, "whiskers_front.png");
        } else if (t == 48) {
            setCamera(server, 2.4, groundY - 0.65, 2.6, 140.0F, 8.0F);
        } else if (t == 72) {
            grab(mc, "whiskers_3q.png");
        } else if (t == 80) {
            mc.stop();
        }
    }

    // Partner：真空槍審核（第一人稱手持、物品欄圖示、丟在地上），-Dmcslime.captureStage=review_vacpack
    private static void setupStudioVacpack(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get()));
        player.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.PINK_PLORT.get()));
        player.getInventory().setSelectedSlot(0);
        spawnStudioSlime(level, McSlimeEntities.PINK_SLIME.get(), 0.0, groundY, -3.0, SlimeExpression.HAPPY);
    }

    private static void tickStageVacpack(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY + 0.2, 1.5, 180.0F, 12.0F);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        } else if (t == 60) {
            grab(mc, "vacpack_thirdperson.png");
        } else if (t == 62) {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        } else if (t == 64) {
            setCamera(server, 0.0, groundY + 0.2, 1.5, 120.0F, 12.0F);
        } else if (t == 88) {
            grab(mc, "vacpack_thirdperson_back.png");
        } else if (t == 89) {
            grab(mc, "vacpack_thirdperson_back2.png");
        } else if (t == 90) {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        } else if (t == 100) {
            grab(mc, "vacpack_firstperson.png");
        } else if (t == 104) {
            if (mc.player != null) mc.player.getInventory().setSelectedSlot(1);
        } else if (t == 124) {
            grab(mc, "plort_firstperson.png");
        } else if (t == 130) {
            mc.stop();
        }
    }

    private static void setupStudioBatch4(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);

        // Front row (z = 1.60): 5 Pure Batch 4 Slimes (Fire, Quantum, Dervish, Tangle, Mosaic)
        spawnStudioSlime(level, McSlimeEntities.FIRE_SLIME.get(),     -3.00, groundY,  1.60, SlimeExpression.NEUTRAL);
        spawnStudioSlime(level, McSlimeEntities.QUANTUM_SLIME.get(),  -1.50, groundY,  1.60, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.DERVISH_SLIME.get(),   0.00, groundY,  1.60, SlimeExpression.EXCITED);
        spawnStudioSlime(level, McSlimeEntities.TANGLE_SLIME.get(),    1.50, groundY,  1.60, SlimeExpression.NEUTRAL);
        spawnStudioSlime(level, McSlimeEntities.MOSAIC_SLIME.get(),    3.00, groundY,  1.60, SlimeExpression.EXCITED);

        // Middle row (z = -1.20): 4 Pure Batch 4 Slimes (Saber, Yolky, Twin, Sloomber)
        spawnStudioSlime(level, McSlimeEntities.SABER_SLIME.get(),    -2.25, groundY, -1.20, SlimeExpression.NEUTRAL);
        spawnStudioSlime(level, McSlimeEntities.YOLKY_SLIME.get(),    -0.75, groundY, -1.20, SlimeExpression.NEUTRAL);
        spawnStudioSlime(level, McSlimeEntities.TWIN_SLIME.get(),      0.75, groundY, -1.20, SlimeExpression.EXCITED);
        spawnStudioSlime(level, McSlimeEntities.SLOOMBER_SLIME.get(),  2.25, groundY, -1.20, SlimeExpression.SLEEPING);

        // Back row (z = -6.00): 2 Composable Batch 4 Largos (Tangle×Dervish + Saber×Mosaic)
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity largo1 = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (largo1 != null) {
            largo1.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.TANGLE);
            largo1.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.DERVISH);
            largo1.setExpression(SlimeExpression.HAPPY);
            largo1.setPos(-1.65, groundY, -6.00);
            largo1.setNoAi(true);
            largo1.setYRot(0.0F); largo1.setYBodyRot(0.0F); largo1.setYHeadRot(0.0F);
            level.addFreshEntity(largo1);
        }
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity largo2 = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (largo2 != null) {
            largo2.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.SABER);
            largo2.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.MOSAIC);
            largo2.setExpression(SlimeExpression.HAPPY);
            largo2.setPos(1.65, groundY, -6.00);
            largo2.setNoAi(true);
            largo2.setYRot(0.0F); largo2.setYBodyRot(0.0F); largo2.setYHeadRot(0.0F);
            level.addFreshEntity(largo2);
        }

        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
    }

    private static void tickStageBatch4(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY + 1.05, 7.80, 180.0F, 18.0F);
        } else if (t == 42) {
            grab(mc, "batch4_day_front.png");
        } else if (t == 48) {
            setCamera(server, 4.60, groundY + 0.45, -3.60, 46.0F, 16.0F);
        } else if (t == 72) {
            grab(mc, "batch4_day_3q.png");
        } else if (t == 78) {
            setTime(server, 18000);
            setCamera(server, 0.0, groundY + 1.05, 7.80, 180.0F, 18.0F);
        } else if (t == 104) {
            grab(mc, "batch4_night.png");
        } else if (t == 110) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY - 0.10, -1.35, 180.0F, 10.0F);
        } else if (t == 134) {
            grab(mc, "batch4_largo.png");
        } else if (t == 140) {
            // 純背面視角（BATCH4_FOLLOWUP.md 驗收要求：相機放在背面、yRot 0）
            setCamera(server, 0.0, groundY + 0.85, -4.40, 0.0F, 16.0F);
        } else if (t == 164) {
            grab(mc, "batch4_back.png");
        } else if (t == 174) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Batch 4 Slimes screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void setupStudioBatch3(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);

        // Front row: 4 Pure Batch 3 Slimes (Boom, Rad, Crystal, Hunter)
        spawnStudioSlime(level, McSlimeEntities.BOOM_SLIME.get(),    -2.25, groundY, 0.50, SlimeExpression.NEUTRAL);
        spawnStudioSlime(level, McSlimeEntities.RAD_SLIME.get(),     -0.75, groundY, 0.50, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.CRYSTAL_SLIME.get(),  0.75, groundY, 0.50, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.HUNTER_SLIME.get(),   2.25, groundY, 0.50, SlimeExpression.HAPPY);

        // Back row: 2 Composable Batch 3 Largos (Rock×Crystal interleaved crown + Hunter×Rad glowing aura!)
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity largo1 = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (largo1 != null) {
            largo1.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.CRYSTAL);
            largo1.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.ROCK);
            largo1.setExpression(SlimeExpression.HAPPY);
            largo1.setPos(-1.55, groundY, -4.70);
            largo1.setNoAi(true);
            largo1.setYRot(0.0F); largo1.setYBodyRot(0.0F); largo1.setYHeadRot(0.0F);
            level.addFreshEntity(largo1);
        }
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity largo2 = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (largo2 != null) {
            largo2.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.HUNTER);
            largo2.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.RAD);
            largo2.setExpression(SlimeExpression.HAPPY);
            largo2.setPos(1.55, groundY, -4.70);
            largo2.setNoAi(true);
            largo2.setYRot(0.0F); largo2.setYBodyRot(0.0F); largo2.setYHeadRot(0.0F);
            level.addFreshEntity(largo2);
        }

        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
    }

    private static void tickStageBatch3(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY - 0.55, 5.85, 180.0F, 9.0F);
        } else if (t == 42) {
            grab(mc, "batch3_day_front.png");
        } else if (t == 48) {
            // 背面 3/4 視角：清楚展示 Hunter 環繞面罩與山貓尾、Crystal 晶簇、Rad 輻射球殼、Boom 熔岩裂紋！
            setCamera(server, 3.05, groundY - 0.10, -2.70, 42.0F, 15.0F);
        } else if (t == 72) {
            grab(mc, "batch3_day_3q.png");
        } else if (t == 78) {
            setTime(server, 18000);
            setCamera(server, 0.0, groundY - 0.55, 5.85, 180.0F, 9.0F);
        } else if (t == 104) {
            grab(mc, "batch3_night.png");
        } else if (t == 110) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY - 0.20, -0.25, 180.0F, 10.0F);
        } else if (t == 134) {
            grab(mc, "batch3_largo.png");
        } else if (t == 144) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Batch 3 Slimes screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void setupStudioBatch2(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);

        // Front row: 4 Pure Batch 2 SR2 Slimes (Angler, Batty, Flutter, Ringtail)
        spawnStudioSlime(level, McSlimeEntities.ANGLER_SLIME.get(),   -2.15, groundY, 0.50, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.BATTY_SLIME.get(),    -0.72, groundY, 0.50, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.FLUTTER_SLIME.get(),   0.72, groundY, 0.50, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.RINGTAIL_SLIME.get(),  2.15, groundY, 0.50, SlimeExpression.HAPPY);

        // Back row: 2 Composable Batch 2 Largos (Pink×Flutter tinted butterfly wings + Ringtail×Angler!)
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity largo1 = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (largo1 != null) {
            largo1.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.PINK);
            largo1.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.FLUTTER);
            largo1.setExpression(SlimeExpression.HAPPY);
            largo1.setPos(-1.45, groundY, -4.60);
            largo1.setNoAi(true);
            largo1.setYRot(0.0F); largo1.setYBodyRot(0.0F); largo1.setYHeadRot(0.0F);
            level.addFreshEntity(largo1);
        }
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity largo2 = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (largo2 != null) {
            largo2.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.RINGTAIL);
            largo2.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.ANGLER);
            largo2.setExpression(SlimeExpression.HAPPY);
            largo2.setPos(1.45, groundY, -4.60);
            largo2.setNoAi(true);
            largo2.setYRot(0.0F); largo2.setYBodyRot(0.0F); largo2.setYHeadRot(0.0F);
            level.addFreshEntity(largo2);
        }

        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
    }

    private static void tickStageBatch2(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY - 0.60, 5.65, 180.0F, 9.0F);
        } else if (t == 42) {
            grab(mc, "batch2_day_front.png");
        } else if (t == 48) {
            // 背面 3/4 視角：清楚展示 Ringtail 巨大環紋尾、Flutter 帝王蝶翼、Batty 蝙蝠翼、Angler 背鰭＋尾鰭！
            setCamera(server, 2.95, groundY - 0.10, -2.65, 42.0F, 15.0F);
        } else if (t == 72) {
            grab(mc, "batch2_day_3q.png");
        } else if (t == 78) {
            setTime(server, 18000);
            setCamera(server, 0.0, groundY - 0.60, 5.65, 180.0F, 9.0F);
        } else if (t == 104) {
            grab(mc, "batch2_night.png");
        } else if (t == 110) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY - 0.25, -0.30, 180.0F, 10.0F);
        } else if (t == 134) {
            grab(mc, "batch2_largo.png");
        } else if (t == 144) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Batch 2 Slimes screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void setupStudioBatch1(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);

        // Front row: 4 Pure Batch 1 SR2 Slimes
        spawnStudioSlime(level, McSlimeEntities.TABBY_SLIME.get(),    -2.10, groundY, 0.50, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.ROCK_SLIME.get(),     -0.70, groundY, 0.50, SlimeExpression.NEUTRAL);
        spawnStudioSlime(level, McSlimeEntities.PHOSPHOR_SLIME.get(),  0.70, groundY, 0.50, SlimeExpression.HAPPY);
        spawnStudioSlime(level, McSlimeEntities.COTTON_SLIME.get(),    2.10, groundY, 0.50, SlimeExpression.HAPPY);

        // Back row: 2 Composable Batch 1 Largos (Cotton×Phosphor + Rock×Honey)
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity largo1 = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (largo1 != null) {
            largo1.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.COTTON);
            largo1.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.PHOSPHOR);
            largo1.setExpression(SlimeExpression.HAPPY);
            largo1.setPos(-1.35, groundY, -4.50);
            largo1.setNoAi(true);
            largo1.setYRot(0.0F); largo1.setYBodyRot(0.0F); largo1.setYHeadRot(0.0F);
            level.addFreshEntity(largo1);
        }
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity largo2 = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (largo2 != null) {
            largo2.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.ROCK);
            largo2.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.HONEY);
            largo2.setExpression(SlimeExpression.HAPPY);
            largo2.setPos(1.35, groundY, -4.50);
            largo2.setNoAi(true);
            largo2.setYRot(0.0F); largo2.setYBodyRot(0.0F); largo2.setYHeadRot(0.0F);
            level.addFreshEntity(largo2);
        }

        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
    }

    private static void spawnStudioSlime(ServerLevel level, net.minecraft.world.entity.EntityType<BaseSlimeEntity> type,
                                         double x, double y, double z, SlimeExpression expr) {
        BaseSlimeEntity s = type.create(level, EntitySpawnReason.COMMAND);
        if (s != null) {
            s.setExpression(expr);
            s.setPos(x, y, z);
            s.setNoAi(true);
            s.setYRot(0.0F); s.setYBodyRot(0.0F); s.setYHeadRot(0.0F);
            level.addFreshEntity(s);
        }
    }

    private static void tickStageBatch1(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY - 0.65, 5.45, 180.0F, 9.0F);
        } else if (t == 42) {
            grab(mc, "batch1_day_front.png");
        } else if (t == 48) {
            // 背面 3/4 視角：清楚展示 Tabby 條紋長尾 與 Cotton 圓滾滾棉花球尾！
            setCamera(server, 2.85, groundY - 0.15, -2.55, 42.0F, 15.0F);
        } else if (t == 72) {
            grab(mc, "batch1_day_3q.png");
        } else if (t == 78) {
            setTime(server, 18000);
            setCamera(server, 0.0, groundY - 0.65, 5.45, 180.0F, 9.0F);
        } else if (t == 104) {
            grab(mc, "batch1_night.png");
        } else if (t == 110) {
            setTime(server, 6000);
            setCamera(server, 0.0, groundY - 0.25, -0.35, 180.0F, 10.0F);
        } else if (t == 134) {
            grab(mc, "batch1_largo.png");
        } else if (t == 144) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Batch 1 Slimes screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void setupStudioChickens(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.chicken.SRChickenEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);

        // 1. Left: Hen Hen
        com.pryuan.mcslime.entity.chicken.SRChickenEntity hen = McSlimeEntities.HEN_HEN.get().create(level, EntitySpawnReason.COMMAND);
        if (hen != null) {
            hen.setVariant(com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN);
            hen.setPos(-1.15, groundY, 0.5);
            hen.setNoAi(true);
            hen.setYRot(0.0F); hen.setYBodyRot(0.0F); hen.setYHeadRot(0.0F);
            level.addFreshEntity(hen);
        }
        // 2. Center: Roostro
        com.pryuan.mcslime.entity.chicken.SRChickenEntity roostro = McSlimeEntities.ROOSTRO.get().create(level, EntitySpawnReason.COMMAND);
        if (roostro != null) {
            roostro.setVariant(com.pryuan.mcslime.entity.chicken.SRChickenEntity.ROOSTRO);
            roostro.setPos(0.25, groundY, 0.5);
            roostro.setNoAi(true);
            roostro.setYRot(0.0F); roostro.setYBodyRot(0.0F); roostro.setYHeadRot(0.0F);
            level.addFreshEntity(roostro);
        }
        // 3. Right: Chickadoo
        com.pryuan.mcslime.entity.chicken.SRChickenEntity chick = McSlimeEntities.CHICKADOO.get().create(level, EntitySpawnReason.COMMAND);
        if (chick != null) {
            chick.setVariant(com.pryuan.mcslime.entity.chicken.SRChickenEntity.CHICKADOO);
            chick.setPos(1.55, groundY, 0.55);
            chick.setNoAi(true);
            chick.setYRot(0.0F); chick.setYBodyRot(0.0F); chick.setYHeadRot(0.0F);
            level.addFreshEntity(chick);
        }
        // 4. Far right reference: 1.0x Pink Slime for scale!
        BaseSlimeEntity refPink = McSlimeEntities.PINK_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (refPink != null) {
            refPink.setExpression(SlimeExpression.HAPPY);
            refPink.setPos(2.85, groundY, 0.45);
            refPink.setNoAi(true);
            refPink.setYRot(0.0F); refPink.setYBodyRot(0.0F); refPink.setYHeadRot(0.0F);
            level.addFreshEntity(refPink);
            targetSlimeId = refPink.getId();
        }
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
    }

    private static void tickStage4Chickens(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.65, groundY - 0.85, 4.60, 180.0F, 9.0F);
        } else if (t == 42) {
            grab(mc, "stage4_chickens_front.png");
        } else if (t == 48) {
            setCamera(server, 2.55, groundY - 0.35, 3.60, 146.0F, 18.0F);
        } else if (t == 72) {
            grab(mc, "stage4_chickens_3q_right.png");
        } else if (t == 78) {
            setCamera(server, -2.05, groundY - 0.35, 3.40, -142.0F, 18.0F);
        } else if (t == 102) {
            grab(mc, "stage4_chickens_3q_left.png");
        } else if (t == 108) {
            setTime(server, 18000);
            setCamera(server, 0.65, groundY - 0.85, 4.60, 180.0F, 9.0F);
        } else if (t == 134) {
            grab(mc, "stage4_chickens_night.png");
        } else if (t == 144) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Stage 4 Chickens screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void setupStudioRadiant(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.slime.TarrSlimeEntity
                    || e instanceof com.pryuan.mcslime.entity.slime.GordoSlimeEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);

        // 1. Radiant ★ Pink
        BaseSlimeEntity rPink = McSlimeEntities.PINK_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (rPink != null) {
            rPink.setRadiant(true);
            rPink.setExpression(SlimeExpression.HAPPY);
            rPink.setPos(-2.2, groundY, 0.5);
            rPink.setNoAi(true);
            rPink.setYRot(0.0F); rPink.setYBodyRot(0.0F); rPink.setYHeadRot(0.0F);
            level.addFreshEntity(rPink);
        }
        // 2. Radiant ★ Honey (body-matched lavender crown!)
        BaseSlimeEntity rHoney = McSlimeEntities.HONEY_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (rHoney != null) {
            rHoney.setRadiant(true);
            rHoney.setExpression(SlimeExpression.HAPPY);
            rHoney.setPos(-0.6, groundY, 0.5);
            rHoney.setNoAi(true);
            rHoney.setYRot(0.0F); rHoney.setYBodyRot(0.0F); rHoney.setYHeadRot(0.0F);
            level.addFreshEntity(rHoney);
        }
        // 3. Radiant ★ Puddle (periwinkle #9CA4FF!)
        BaseSlimeEntity rPuddle = McSlimeEntities.PUDDLE_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (rPuddle != null) {
            rPuddle.setRadiant(true);
            rPuddle.setExpression(SlimeExpression.SHY);
            rPuddle.setPos(1.0, groundY, 0.5);
            rPuddle.setNoAi(true);
            rPuddle.setYRot(0.0F); rPuddle.setYBodyRot(0.0F); rPuddle.setYHeadRot(0.0F);
            level.addFreshEntity(rPuddle);
        }
        // 4. Pink-Honey Largo (with body-matched rosy-pink honeycomb crown!)
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity largo = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (largo != null) {
            largo.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.PINK);
            largo.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.HONEY);
            largo.setExpression(SlimeExpression.HAPPY);
            largo.setPos(2.9, groundY, 0.3);
            largo.setNoAi(true);
            largo.setYRot(0.0F); largo.setYBodyRot(0.0F); largo.setYHeadRot(0.0F);
            level.addFreshEntity(largo);
            targetSlimeId = largo.getId();
        }
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
    }

    private static void setupStudioGordo(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.slime.TarrSlimeEntity
                    || e instanceof com.pryuan.mcslime.entity.slime.GordoSlimeEntity) e.discard();
        }
        // Left: Giant Pink Gordo (3.2x deformable jelly)
        com.pryuan.mcslime.entity.slime.GordoSlimeEntity pinkGordo = McSlimeEntities.GORDO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (pinkGordo != null) {
            pinkGordo.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.PINK);
            pinkGordo.setFedCount(15);
            pinkGordo.setPos(-1.6, groundY, 0.5);
            pinkGordo.setYRot(0.0F); pinkGordo.setYBodyRot(0.0F); pinkGordo.setYHeadRot(0.0F);
            level.addFreshEntity(pinkGordo);
        }
        // Right: Giant Honey Gordo (3.2x deformable jelly + giant honeycomb crown)
        com.pryuan.mcslime.entity.slime.GordoSlimeEntity honeyGordo = McSlimeEntities.GORDO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (honeyGordo != null) {
            honeyGordo.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.HONEY);
            honeyGordo.setFedCount(25); // FEEDING expression + swollen
            honeyGordo.setPos(2.1, groundY, 0.5);
            honeyGordo.setYRot(0.0F); honeyGordo.setYBodyRot(0.0F); honeyGordo.setYHeadRot(0.0F);
            level.addFreshEntity(honeyGordo);
        }
        // Front center reference: 1.0x Pink Slime for dramatic scale comparison!
        BaseSlimeEntity refPink = McSlimeEntities.PINK_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (refPink != null) {
            refPink.setExpression(SlimeExpression.HAPPY);
            refPink.setPos(0.25, groundY, 2.35);
            refPink.setNoAi(true);
            refPink.setYRot(0.0F); refPink.setYBodyRot(0.0F); refPink.setYHeadRot(0.0F);
            level.addFreshEntity(refPink);
            targetSlimeId = refPink.getId();
        }
    }

    private static void tickStage3RadiantGordo(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.35, groundY - 0.50, 6.20, 180.0F, 9.0F);
        } else if (t == 42) {
            grab(mc, "stage3_radiant_day.png");
        } else if (t == 48) {
            setTime(server, 18000);
        } else if (t == 72) {
            grab(mc, "stage3_radiant_night.png");
        } else if (t == 78) {
            server.execute(() -> setupStudioGordo(server));
            setTime(server, 6000);
        } else if (t == 94) {
            setCamera(server, 0.25, groundY + 0.40, 8.20, 180.0F, 11.0F);
        } else if (t == 118) {
            grab(mc, "stage3_gordo_day.png");
        } else if (t == 124) {
            setTime(server, 18000);
        } else if (t == 148) {
            grab(mc, "stage3_gordo_night.png");
        } else if (t == 158) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Stage 3.5 Radiant & Gordo screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void setupStudioLargo(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.slime.TarrSlimeEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);

        // Center: Pink-Honey Largo (1.85x)
        com.pryuan.mcslime.entity.slime.LargoSlimeEntity largo = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (largo != null) {
            largo.setSpecies(com.pryuan.mcslime.slime.SlimeSpecies.PINK);
            largo.setSecondarySpecies(com.pryuan.mcslime.slime.SlimeSpecies.HONEY);
            largo.setExpression(SlimeExpression.HAPPY);
            largo.setPos(0.5, groundY, 0.5);
            largo.setNoAi(true);
            largo.setYRot(0.0F);
            largo.setYBodyRot(0.0F);
            largo.setYHeadRot(0.0F);
            level.addFreshEntity(largo);
            targetSlimeId = largo.getId();
        }
        // Left reference: 1.0x Pink Slime
        BaseSlimeEntity pinkRef = McSlimeEntities.PINK_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (pinkRef != null) {
            pinkRef.setExpression(SlimeExpression.HAPPY);
            pinkRef.setPos(-1.65, groundY, 0.70);
            pinkRef.setNoAi(true);
            pinkRef.setYRot(0.0F);
            pinkRef.setYBodyRot(0.0F);
            pinkRef.setYHeadRot(0.0F);
            level.addFreshEntity(pinkRef);
        }
        // Right reference: 1.0x Honey Slime
        BaseSlimeEntity honeyRef = McSlimeEntities.HONEY_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (honeyRef != null) {
            honeyRef.setExpression(SlimeExpression.HAPPY);
            honeyRef.setPos(2.65, groundY, 0.70);
            honeyRef.setNoAi(true);
            honeyRef.setYRot(0.0F);
            honeyRef.setYBodyRot(0.0F);
            honeyRef.setYHeadRot(0.0F);
            level.addFreshEntity(honeyRef);
        }
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
    }

    private static void tickStage3Largo(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setCamera(server, 0.5, groundY - 0.50, 5.10, 180.0F, 9.0F);
        } else if (t == 42) {
            grab(mc, "stage3_largo_lineup.png");
        } else if (t == 48) {
            setCamera(server, 0.5, groundY - 0.60, 3.45, 180.0F, 8.0F);
        } else if (t == 70) {
            grab(mc, "stage3_largo_front.png");
        } else if (t == 76) {
            setCamera(server, 2.35, groundY + 0.15, 2.95, 142.5F, 22.0F);
        } else if (t == 98) {
            grab(mc, "stage3_largo_3q.png");
        } else if (t == 104) {
            setTime(server, 18000);
            setCamera(server, 2.35, groundY + 0.15, 2.95, 142.5F, 22.0F);
        } else if (t == 130) {
            grab(mc, "stage3_largo_night.png");
        } else if (t == 140) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Stage 3.4 Largo screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void setupStudioTarr(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof BaseSlimeEntity || e instanceof com.pryuan.mcslime.entity.slime.TarrSlimeEntity) e.discard();
        }
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        com.pryuan.mcslime.entity.slime.TarrSlimeEntity tarr = McSlimeEntities.TARR_SLIME.get().create(level, EntitySpawnReason.COMMAND);
        if (tarr != null) {
            tarr.setPos(0.5, groundY, 0.5);
            tarr.setNoAi(true);
            tarr.setYRot(0.0F);
            tarr.setYBodyRot(0.0F);
            tarr.setYHeadRot(0.0F);
            level.addFreshEntity(tarr);
            targetSlimeId = tarr.getId();
        }
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
        player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
    }

    private static void setTarrBiteTicks(IntegratedServer server, int ticks) {
        server.execute(() -> {
            Entity e = server.overworld().getEntity(targetSlimeId);
            if (e instanceof com.pryuan.mcslime.entity.slime.TarrSlimeEntity tarr) {
                tarr.setBiteTicks(ticks);
            }
        });
    }

    private static void tickStage3Tarr(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setTarrBiteTicks(server, 0);
            setCamera(server, 0.5, groundY - 0.60, 3.45, 180.0F, 9.0F);
        } else if (t == 40) {
            grab(mc, "stage3_tarr_day_front.png");
        } else if (t == 46) {
            setTarrBiteTicks(server, 8); // peak wide-open chomp (biteOpen = 1.0)
        } else if (t == 66) {
            grab(mc, "stage3_tarr_bite_front.png");
        } else if (t == 72) {
            setCamera(server, 2.55, groundY + 0.15, 3.10, 142.5F, 22.0F);
        } else if (t == 94) {
            grab(mc, "stage3_tarr_bite_3q.png");
        } else if (t == 100) {
            setTime(server, 18000);
            setCamera(server, 0.5, groundY - 0.60, 3.45, 180.0F, 9.0F);
        } else if (t == 126) {
            grab(mc, "stage3_tarr_bite_night.png");
        } else if (t == 136) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Stage 3.3 Tarr bite screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void tickStage3Puddle(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            setSlimeExpr(server, SlimeExpression.NEUTRAL);
            setCamera(server, 0.5, groundY - 1.15, 2.45, 180.0F, 9.0F);
        } else if (t == 40) {
            grab(mc, "stage3_puddle_day_front.png");
        } else if (t == 46) {
            setSlimeExpr(server, SlimeExpression.SHY);
        } else if (t == 62) {
            grab(mc, "stage3_puddle_day_shy.png");
        } else if (t == 68) {
            setSlimeExpr(server, SlimeExpression.FERAL);
        } else if (t == 84) {
            grab(mc, "stage3_puddle_day_feral.png");
        } else if (t == 90) {
            setSlimeExpr(server, SlimeExpression.SHY);
            setCamera(server, 1.85, groundY - 0.50, 2.25, 142.5F, 24.0F);
        } else if (t == 112) {
            grab(mc, "stage3_puddle_day_3q.png");
        } else if (t == 118) {
            setTime(server, 18000);
            setSlimeExpr(server, SlimeExpression.SHY);
        } else if (t == 142) {
            grab(mc, "stage3_puddle_night_3q.png");
        } else if (t == 152) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Stage 3.2 Puddle Slime screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void tickStageV6Feral(Minecraft mc, IntegratedServer server, int t) {
        if (t == 15) {
            setTime(server, 6000);
            setSlimeExpr(server, SlimeExpression.FERAL);
            setCamera(server, 0.5, groundY - 1.12, 2.40, 180.0F, 6.0F);
        } else if (t == 38) {
            grab(mc, "v6_pink_feral_day.png");
        } else if (t == 44) {
            setTime(server, 18000);
        } else if (t == 66) {
            grab(mc, "v6_pink_feral_night.png");
        } else if (t == 72) {
            server.execute(() -> setupStudioSlime(server, McSlimeEntities.HONEY_SLIME.get()));
            setTime(server, 6000);
        } else if (t == 86) {
            setSlimeExpr(server, SlimeExpression.FERAL);
            setCamera(server, 0.5, groundY - 1.12, 2.40, 180.0F, 6.0F);
        } else if (t == 108) {
            grab(mc, "v6_honey_feral_day.png");
        } else if (t == 114) {
            setTime(server, 18000);
        } else if (t == 136) {
            grab(mc, "v6_honey_feral_night.png");
        } else if (t == 146) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] v6 Feral screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void tickStage3Honey(Minecraft mc, IntegratedServer server, int t) {
        if (t == 20) {
            setSlimeExpr(server, SlimeExpression.NEUTRAL);
            setCamera(server, 0.5, groundY - 1.12, 2.50, 180.0F, 6.0F);
        } else if (t == 42) {
            grab(mc, "stage3_honey_day_front.png");
        } else if (t == 48) {
            setSlimeExpr(server, SlimeExpression.EXCITED);
        } else if (t == 62) {
            grab(mc, "stage3_honey_day_excited.png");
        } else if (t == 68) {
            setSlimeExpr(server, SlimeExpression.HAPPY);
        } else if (t == 82) {
            grab(mc, "stage3_honey_day_happy.png");
        } else if (t == 88) {
            setSlimeExpr(server, SlimeExpression.FERAL);
        } else if (t == 102) {
            grab(mc, "stage3_honey_day_feral.png");
        } else if (t == 108) {
            setSlimeExpr(server, SlimeExpression.NEUTRAL);
            setCamera(server, 1.80, groundY - 0.56, 2.22, 142.5F, 21.0F);
        } else if (t == 130) {
            grab(mc, "stage3_honey_day_3q.png");
        } else if (t == 136) {
            setTime(server, 18000);
            setSlimeExpr(server, SlimeExpression.HAPPY);
        } else if (t == 162) {
            grab(mc, "stage3_honey_night_3q.png");
        } else if (t == 172) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Stage 3.1 Honey Slime screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void tickStage2b(Minecraft mc, IntegratedServer server, int t) {
        if (t == 20) {
            setSlimeExpr(server, SlimeExpression.NEUTRAL);
            setCamera(server, 0.5, groundY - 1.15, 2.45, 180.0F, 5.0F);
        } else if (t == 42) {
            grab(mc, "stage2_day_front_neutral.png");
        } else if (t == 48) {
            setSlimeExpr(server, SlimeExpression.SURPRISED);
        } else if (t == 62) {
            grab(mc, "stage2_day_front_surprised.png");
        } else if (t == 68) {
            setSlimeExpr(server, SlimeExpression.FERAL);
        } else if (t == 84) {
            grab(mc, "stage2_day_front_feral.png");
        } else if (t == 90) {
            setCamera(server, 1.80, groundY - 0.58, 2.20, 142.5F, 21.0F);
        } else if (t == 110) {
            grab(mc, "stage2_day_3q_feral.png");
        } else if (t == 116) {
            setTime(server, 18000);
        } else if (t == 140) {
            grab(mc, "stage2_night_3q_feral.png");
        } else if (t == 152) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] Stage 2c hue-shifted & white-dominant Feral screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void tickStage1(Minecraft mc, IntegratedServer server, BaseSlimeEntity slime, int t) {
        if (t == 30) {
            setCamera(server, 0.5, groundY - 1.15, 2.55, 180.0F, 6.0F);
        } else if (t == 55) {
            grab(mc, "stage1_day_front.png");
        } else if (t == 65) {
            setCamera(server, 1.85, groundY - 0.55, 2.25, 145.0F, 22.0F);
        } else if (t == 90) {
            grab(mc, "stage1_day_3q.png");
        } else if (t == 100 && slime != null) {
            SlimeBodyRenderer.debugSetHoldLand(slime, true);
        } else if (t == 112) {
            grab(mc, "stage1_day_land.png");
        } else if (t == 115 && slime != null) {
            SlimeBodyRenderer.debugSetHoldLand(slime, false);
        } else if (t == 125) {
            setTime(server, 18000);
            setCamera(server, 0.5, groundY - 1.15, 2.55, 180.0F, 6.0F);
        } else if (t == 150) {
            grab(mc, "stage1_night_front.png");
        } else if (t == 160) {
            setCamera(server, 1.85, groundY - 0.55, 2.25, 145.0F, 22.0F);
        } else if (t == 185) {
            grab(mc, "stage1_night_3q.png");
        } else if (t == 200) {
            mc.stop();
        }
    }

    private static void tickStage2(Minecraft mc, IntegratedServer server, BaseSlimeEntity slime, int t) {
        // Front camera showcases all 8 daytime expressions + smirk-on-right verification
        if (t == 25) {
            setSlimeExpr(server, SlimeExpression.NEUTRAL);
            setCamera(server, 0.5, groundY - 1.15, 2.45, 180.0F, 5.0F);
        } else if (t == 45) {
            grab(mc, "stage2_day_front_neutral.png");
        } else if (t == 50) {
            setSlimeExpr(server, SlimeExpression.HAPPY);
        } else if (t == 62) {
            grab(mc, "stage2_day_front_happy.png");
        } else if (t == 67) {
            setSlimeExpr(server, SlimeExpression.EXCITED);
        } else if (t == 79) {
            grab(mc, "stage2_day_front_excited.png");
        } else if (t == 84) {
            setSlimeExpr(server, SlimeExpression.HUNGRY);
        } else if (t == 96) {
            grab(mc, "stage2_day_front_hungry.png");
        } else if (t == 101) {
            setSlimeExpr(server, SlimeExpression.FEEDING);
        } else if (t == 113) {
            grab(mc, "stage2_day_front_feeding.png");
        } else if (t == 118) {
            setSlimeExpr(server, SlimeExpression.SURPRISED);
        } else if (t == 130) {
            grab(mc, "stage2_day_front_surprised.png");
        } else if (t == 135) {
            setSlimeExpr(server, SlimeExpression.SHY);
        } else if (t == 147) {
            grab(mc, "stage2_day_front_shy.png");
        } else if (t == 152) {
            setSlimeExpr(server, SlimeExpression.AGITATED);
        } else if (t == 164) {
            grab(mc, "stage2_day_front_agitated.png");
        } else if (t == 169) {
            setSlimeExpr(server, SlimeExpression.FERAL);
        } else if (t == 181) {
            grab(mc, "stage2_day_front_feral.png");
        } else if (t == 186) {
            // Daytime 3/4 view (NEUTRAL smirk wrapping smoothly onto rounded front!)
            setSlimeExpr(server, SlimeExpression.NEUTRAL);
            setCamera(server, 1.80, groundY - 0.58, 2.20, 142.5F, 21.0F);
        } else if (t == 208) {
            grab(mc, "stage2_day_3q_neutral.png");
        } else if (t == 213) {
            // Daytime 3/4 EXCITED + Landing Squash (LAND_SAG = 0.20f)
            setSlimeExpr(server, SlimeExpression.EXCITED);
            if (slime != null) SlimeBodyRenderer.debugSetHoldLand(slime, true);
        } else if (t == 228) {
            grab(mc, "stage2_day_3q_land020.png");
        } else if (t == 232) {
            if (slime != null) SlimeBodyRenderer.debugSetHoldLand(slime, false);
            // Nighttime Front (SLEEPING + brightened rim halo)
            setTime(server, 18000);
            setSlimeExpr(server, SlimeExpression.SLEEPING);
            setCamera(server, 0.5, groundY - 1.15, 2.45, 180.0F, 5.0F);
        } else if (t == 258) {
            grab(mc, "stage2_night_front_sleeping.png");
        } else if (t == 264) {
            // Nighttime 3/4 (HAPPY + brightened rim halo)
            setSlimeExpr(server, SlimeExpression.HAPPY);
            setCamera(server, 1.80, groundY - 0.58, 2.20, 142.5F, 21.0F);
        } else if (t == 288) {
            grab(mc, "stage2_night_3q_happy.png");
        } else if (t == 296) {
            // Nighttime 3/4 (NEUTRAL + brightened rim halo, for direct comparison with preview_slime.png!)
            setSlimeExpr(server, SlimeExpression.NEUTRAL);
        } else if (t == 312) {
            grab(mc, "stage2_night_3q_neutral.png");
        } else if (t == 325) {
            SlimeBodyRenderer.debugSetSnapFace(false);
            McSlimeMod.LOGGER.info("[StageCapture] All Stage 2 screenshots captured! Stopping client.");
            mc.stop();
        }
    }

    private static void setupStudioSlime(IntegratedServer server, net.minecraft.world.entity.EntityType<BaseSlimeEntity> slimeType) {
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level == null) return;
        ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().getFirst();
        if (player == null) return;

        groundY = 65;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                level.setBlockAndUpdate(new BlockPos(dx, groundY - 1, dz), Blocks.GRASS_BLOCK.defaultBlockState());
                for (int dy = 0; dy <= 6; dy++) {
                    level.setBlockAndUpdate(new BlockPos(dx, groundY + dy, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }

        for (BaseSlimeEntity old : level.getEntitiesOfClass(BaseSlimeEntity.class, player.getBoundingBox().inflate(32.0))) {
            old.discard();
        }

        setTime(server, 6000);
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "weather clear");

        BaseSlimeEntity slime = slimeType.create(level, EntitySpawnReason.COMMAND);
        if (slime != null) {
            slime.setPos(0.5, groundY, 0.5);
            slime.setNoAi(true);
            slime.setOnGround(true);
            slime.setExpression(SlimeExpression.NEUTRAL);
            slime.setYRot(0.0F);
            slime.yRotO = 0.0F;
            slime.setYBodyRot(0.0F);
            slime.yBodyRotO = 0.0F;
            slime.setYHeadRot(0.0F);
            slime.yHeadRotO = 0.0F;
            level.addFreshEntity(slime);
            targetSlimeId = slime.getId();
        }

        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(0.5, groundY - 1.15, 2.45);
        player.connection.teleport(0.5, groundY - 1.15, 2.45, 180.0F, 5.0F);
    }

    private static void setSlimeExpr(IntegratedServer server, SlimeExpression expr) {
        server.execute(() -> {
            ServerLevel level = server.getLevel(Level.OVERWORLD);
            if (level == null || targetSlimeId < 0) return;
            Entity e = level.getEntity(targetSlimeId);
            if (e instanceof BaseSlimeEntity slime) {
                slime.setExpression(expr);
            }
        });
    }

    private static void setTime(IntegratedServer server, int time) {
        server.execute(() -> server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack(), "time set " + time));
    }

    private static void setupStudioBiomesSr2(IntegratedServer server) {
        ServerLevel level = server.overworld();
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, 0, 0);
        net.minecraft.util.RandomSource rng = net.minecraft.util.RandomSource.create(20261207L);
        var gen = level.getChunkSource().getGenerator();

        // Helper: clear & pave a 36x36 showcase pad centered at (cx, 0)
        // 1. Rainbow Fields (cx = 0): smooth quartz + calcite mountain arch + clustered birch grove
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                level.setBlock(new BlockPos(dx, groundY - 1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
        new com.pryuan.mcslime.world.McSlimeWorldgen.RainbowCalciteArchFeature()
                .place(level, gen, rng, new BlockPos(0, groundY, 0));
        new com.pryuan.mcslime.world.McSlimeWorldgen.RainbowGroveFeature()
                .place(level, gen, rng, new BlockPos(-11, groundY, -6));

        // 2. Starlight Strand (cx = 80): peach-pink left half, sky-blue right half, Giant Dual-Tone Tree on seam
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                var st = (dx < 0)
                        ? com.pryuan.mcslime.registry.McSlimeBlocks.STARLIGHT_PINK_GRASS.get().defaultBlockState()
                        : com.pryuan.mcslime.registry.McSlimeBlocks.STARLIGHT_BLUE_GRASS.get().defaultBlockState();
                level.setBlock(new BlockPos(80 + dx, groundY - 1, dz), st, 2);
            }
        }
        new com.pryuan.mcslime.world.McSlimeWorldgen.StarlightGreatTreeFeature()
                .place(level, gen, rng, new BlockPos(80, groundY, 0));
        new com.pryuan.mcslime.world.McSlimeWorldgen.StarlightZoneTreeFeature()
                .place(level, gen, rng, new BlockPos(69, groundY, -5));
        new com.pryuan.mcslime.world.McSlimeWorldgen.StarlightZoneTreeFeature()
                .place(level, gen, rng, new BlockPos(91, groundY, -5));
        new com.pryuan.mcslime.world.McSlimeWorldgen.StarlightCrystalSpireFeature()
                .place(level, gen, rng, new BlockPos(87, groundY, 7));

        // 3. Ember Valley (cx = 160): earthy burnt-orange grass + stacked pale-tan boulders + flame cypress + geothermal pool
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                level.setBlock(new BlockPos(160 + dx, groundY - 1, dz),
                        com.pryuan.mcslime.registry.McSlimeBlocks.EMBER_GRASS.get().defaultBlockState(), 2);
            }
        }
        new com.pryuan.mcslime.world.McSlimeWorldgen.EmberBoulderStackFeature()
                .place(level, gen, rng, new BlockPos(157, groundY, -2));
        new com.pryuan.mcslime.world.McSlimeWorldgen.EmberBoulderStackFeature()
                .place(level, gen, rng, new BlockPos(167, groundY, -4));
        new com.pryuan.mcslime.world.McSlimeWorldgen.GeothermalPoolFeature()
                .place(level, gen, rng, new BlockPos(161, groundY - 1, 8));

        // 4. Powderfall Bluffs (cx = 240): frozen stone ground + hollow sculpted ice mountain + large frozen stone cubes
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                var st = ((dx + dz) % 7 == 0)
                        ? com.pryuan.mcslime.registry.McSlimeBlocks.ICY_GLACIER_STONE.get().defaultBlockState()
                        : com.pryuan.mcslime.registry.McSlimeBlocks.FROZEN_STONE.get().defaultBlockState();
                level.setBlock(new BlockPos(240 + dx, groundY - 1, dz), st, 2);
                if ((dx * dx + dz * dz) % 5 == 0) {
                    level.setBlock(new BlockPos(240 + dx, groundY, dz), Blocks.SNOW.defaultBlockState(), 2);
                }
            }
        }
        new com.pryuan.mcslime.world.McSlimeWorldgen.GlacialIceSpireFeature()
                .place(level, gen, rng, new BlockPos(240, groundY, -2));
        new com.pryuan.mcslime.world.McSlimeWorldgen.FrozenCubeBoulderFeature()
                .place(level, gen, rng, new BlockPos(230, groundY, 7));
        new com.pryuan.mcslime.world.McSlimeWorldgen.FrozenCubeBoulderFeature()
                .place(level, gen, rng, new BlockPos(249, groundY, 6));

        // 5. The Grey Labyrinth (cx = 320): natural tuff/andesite terrain + editable .nbt masonry structures
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                var st = ((dx * 3 + dz) % 5 == 0)
                        ? Blocks.ANDESITE.defaultBlockState()
                        : Blocks.TUFF.defaultBlockState();
                level.setBlock(new BlockPos(320 + dx, groundY - 1, dz), st, 2);
            }
        }
        var sm = level.getStructureTemplateManager();
        var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings();
        sm.get(McSlimeMod.id("grey_labyrinth/pillar_colonnade"))
                .ifPresent(tpl -> tpl.placeInWorld(level, new BlockPos(310, groundY, -4), new BlockPos(310, groundY, -4), settings, rng, 2));
        sm.get(McSlimeMod.id("grey_labyrinth/broken_archway"))
                .ifPresent(tpl -> tpl.placeInWorld(level, new BlockPos(322, groundY, -5), new BlockPos(322, groundY, -5), settings, rng, 2));
        sm.get(McSlimeMod.id("grey_labyrinth/prism_obelisk"))
                .ifPresent(tpl -> tpl.placeInWorld(level, new BlockPos(317, groundY, 7), new BlockPos(317, groundY, 7), settings, rng, 2));
    }

    private static void tickStageBiomesSr2(Minecraft mc, IntegratedServer server, int t) {
        double g = groundY;
        switch (t) {
            case 20 -> setCamera(server, 0.0, g + 10.5, 25.0, 180.0F, 15.0F);
            case 48 -> { grab(mc, "biome_1_rainbow_fields.png"); setCamera(server, 80.0, g + 12.0, 26.0, 180.0F, 16.0F); }
            case 84 -> { grab(mc, "biome_2_starlight_strand.png"); setCamera(server, 161.0, g + 10.5, 24.0, 180.0F, 16.0F); }
            case 120 -> { grab(mc, "biome_3_ember_valley.png"); setCamera(server, 240.0, g + 11.5, 25.0, 180.0F, 14.0F); }
            case 156 -> { grab(mc, "biome_4_powderfall_bluffs.png"); setCamera(server, 320.0, g + 10.5, 24.0, 180.0F, 17.0F); }
            case 192 -> grab(mc, "biome_5_grey_labyrinth.png");
            case 200 -> mc.stop();
            default -> { }
        }
    }

    // Partner：真實世界生成的 5 個生態系（平地為主＋地標隆起），-Dmcslime.captureStage=real_biomes
    private static final String[] REAL_BIOMES = {"rainbow_fields", "starlight_strand", "ember_valley", "powderfall_bluffs", "grey_labyrinth"};
    private static final BlockPos[] realBiomePos = new BlockPos[REAL_BIOMES.length];
    private static final int REAL_STEP = 420;

    private static net.minecraft.world.level.block.Block realLandmarkMarker(int i) {
        return switch (i) {
            case 0 -> Blocks.SMOOTH_QUARTZ;
            case 1 -> Blocks.STRIPPED_BIRCH_LOG;
            case 2 -> com.pryuan.mcslime.registry.McSlimeBlocks.EMBER_CYPRESS_LEAVES.get();
            case 3 -> Blocks.BLUE_ICE;
            default -> Blocks.TUFF_BRICKS;
        };
    }

    private static void tickStageRealBiomes(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            ServerPlayer pl = server.getPlayerList().getPlayers().getFirst();
            pl.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            ServerLevel level = server.overworld();
            for (int i = 0; i < REAL_BIOMES.length; i++) {
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, McSlimeMod.id(REAL_BIOMES[i]));
                var found = level.findClosestBiome3d(h -> h.is(key), BlockPos.ZERO.atY(64), 6400, 32, 64);
                realBiomePos[i] = found == null ? null : found.getFirst();
                McSlimeMod.LOGGER.info("[RealBiomes] {} -> {}", REAL_BIOMES[i], realBiomePos[i]);
            }
        });
        if (t < 20) return;
        int i = (t - 20) / REAL_STEP;
        int local = (t - 20) % REAL_STEP;
        if (i >= REAL_BIOMES.length) {
            if (local == 0) mc.stop();
            return;
        }
        BlockPos at = realBiomePos[i];
        if (at == null) return;
        final int idx = i;
        // 1. hover high above the biome so the surrounding chunks generate
        if (local == 0) setCamera(server, at.getX() + 0.5, 230.0, at.getZ() + 120.5, 180.0F, 42.0F);
        if (local == 200) grab(mc, "realfix_" + (idx + 1) + "_" + REAL_BIOMES[idx] + "_aerial.png");
        // 2. find the nearest signature landmark and frame it from the south
        if (local == 210) server.execute(() -> {
            ServerLevel level = server.overworld();
            var marker = realLandmarkMarker(idx);
            BlockPos best = null;
            double bestD = Double.MAX_VALUE;
            for (int dx = -72; dx <= 72; dx++) {
                for (int dz = -72; dz <= 72; dz++) {
                    int x = at.getX() + dx, z = at.getZ() + dz;
                    int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                    for (int y = top; y > top - 28; y--) {
                        if (level.getBlockState(new BlockPos(x, y, z)).is(marker)) {
                            double d = dx * dx + dz * dz;
                            if (d < bestD) { bestD = d; best = new BlockPos(x, y, z); }
                            break;
                        }
                    }
                }
            }
            McSlimeMod.LOGGER.info("[RealBiomes] {} landmark marker {} -> {}", REAL_BIOMES[idx], marker, best);
            int gx = best != null ? best.getX() : at.getX();
            int gz = best != null ? best.getZ() : at.getZ();
            int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx, gz + 30);
            setCamera(server, gx + 0.5, Math.max(gy, best != null ? best.getY() - 6 : gy) + 12.0, gz + 30.5, 180.0F, 14.0F);
        });
        if (local == 380) grab(mc, "realfix_" + (idx + 1) + "_" + REAL_BIOMES[idx] + "_landmark.png");
    }

    // SR2 zone terrain fields inside the 2,400-radius archipelago, -Dmcslime.captureStage=archipelago_terrain
    private static final String[] ARCH_NAMES = {"rainbow_fields", "ember_valley", "starlight_strand", "powderfall", "starlight_pink", "starlight_great_tree", "starlight_north", "starlight_giant_wall", "powderfall_oasis", "powderfall_summit", "rainbow_highland", "rainbow_ravine_bridge", "ember_north", "ember_volcano"};
    private static final int[][] ARCH_SPOTS = {{0, -250}, {-1000, -500}, {1300, 900}, {-260, -1640}, {820, 1320}, {1240, 900}, {1100, 300}, {1075, 1700}, {0, -1450}, {8, -1640}, {-300, -300}, {-150, -150}, {-900, -1350}, {-1560, -980}};
    private static final int ARCH_STEP = 1900;
    private static int extraLogged = 0;
    private static long hitchLast = 0;

    /** Recon: logs client tick gaps over 700 ms and the server's mean / worst tick every 100 ticks (Powderfall freeze hunt). */
    private static void logHitches(Minecraft mc, IntegratedServer server, int t) {
        long now = System.nanoTime();
        if (hitchLast != 0 && now - hitchLast > 700_000_000L) McSlimeMod.LOGGER.info("[Hitch] client tick gap {} ms at t={} pos={}", (now - hitchLast) / 1_000_000L, t, mc.player == null ? "-" : mc.player.blockPosition().toShortString());
        hitchLast = now;
        if (t % 100 == 0) {
            long[] tt = server.getTickTimesNanos();
            long worst = 0;
            for (long v : tt) worst = Math.max(worst, v);
            McSlimeMod.LOGGER.info("[Hitch] t={} mspt avg={} worst={} pos={} time={}", t, server.getAverageTickTimeNanos() / 1_000_000.0, worst / 1_000_000L, mc.player == null ? "-" : mc.player.blockPosition().toShortString(), mc.level == null ? -1 : mc.level.getOverworldClockTime() % 24000L);
        }
    }

    // 地形 session：13 隻 Gordo 各自的家（MCSLIME_CAPTURE_STAGE=review_gordo_homes）。每隻先找到 Gordo 本體，
    // 再朝最空曠的方向拍一張外觀（遠、高）與一張近景（洞內或平台上），並記錄腳下方塊。
    private static final String[] GH_NAMES = {"pink", "cotton", "phosphor", "tabby", "rock", "batty", "crystal", "boom",
            "ringtail", "flutter", "honey", "angler", "hunter"};
    private static final int[][] GH_CHUNKS = {{-14, -12}, {14, 14}, {-16, 16}, {31, 1}, {-46, -24}, {-82, -52}, {-64, -76},
            {-112, -44}, {58, 54}, {96, 98}, {94, 56}, {50, 78}, {69, 91}};
    private static final int GH_STEP = 700;
    private static volatile double[] ghGordo = null, ghDir = null;
    private static volatile double ghFree = 0;

    private static void tickStageGordoHomes(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        if (t < 40) return;
        int k = (t - 40) / GH_STEP, local = (t - 40) % GH_STEP;
        // MCSLIME_GH_ONLY=tabby,honey re-shoots only those homes
        String only = System.getenv("MCSLIME_GH_ONLY");
        int[] order = only == null || only.isBlank() ? java.util.stream.IntStream.range(0, GH_NAMES.length).toArray()
                : java.util.Arrays.stream(only.split(",")).mapToInt(n -> java.util.Arrays.asList(GH_NAMES).indexOf(n.trim())).filter(n -> n >= 0).toArray();
        if (k >= order.length) {
            if (local == 0) mc.stop();
            return;
        }
        int i = order[k];
        double sx = GH_CHUNKS[i][0] * 16 + 8, sz = GH_CHUNKS[i][1] * 16 + 8;
        String name = String.format("gordo_home_%02d_%s", i + 1, GH_NAMES[i]);
        if (local == 0) {
            ghGordo = null;
            ghDir = null;
            rfrAim(server, sx, 150, sz + 45, sx, 80, sz);
        }
        if (local == 260) server.execute(() -> ghFind(server.overworld(), GH_NAMES[i], sx, sz));
        if (local == 280) {
            if (ghGordo == null) rfrAim(server, sx + 20, 120, sz + 40, sx, 75, sz);
            else if (i == 3) rfrAim(server, ghGordo[0] + ghDir[0] * 14, ghGordo[1] - 4, ghGordo[2] + ghDir[1] * 14, ghGordo[0], ghGordo[1] - 9, ghGordo[2]);   // Tabby: the stack's side down to the sea (sea fog is thick)
            else rfrAim(server, ghGordo[0] + ghDir[0] * 24, ghGordo[1] + 11, ghGordo[2] + ghDir[1] * 24, ghGordo[0], ghGordo[1] - 2, ghGordo[2]);   // (sea fog hides the stack from farther out)
        }
        if (local == 460) grab(mc, name + "_outside.png");
        if (local == 470 && ghGordo != null) {
            double d = Math.max(2.5, Math.min(8, ghFree - 0.5));   // stay inside the cave (a spectator in rock sees through it)
            rfrAim(server, ghGordo[0] + ghDir[0] * d, ghGordo[1] + 1.7, ghGordo[2] + ghDir[1] * d, ghGordo[0], ghGordo[1] + 1.2, ghGordo[2]);
        }
        if (local == 690 && ghGordo != null) grab(mc, name + "_close.png");
    }

    // 地形 session：Gordo 洞穴「有一面太平的牆」（MCSLIME_CAPTURE_STAGE=gordo_walls）。洞穴型的家各拍外面四方向、洞內四方向，
    // 並量出洞內最大的平面牆（同一平面上的牆面數）和外面筆直的斷崖。MCSLIME_GH_ONLY=honey,angler 只拍那幾個。
    private static final int[] GW_HOMES = {0, 1, 2, 4, 5, 6, 8, 10, 11, 12};
    private static final int GW_STEP = 1800;

    private static void tickStageGordoWalls(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        if (t < 40) return;
        String only = System.getenv("MCSLIME_GH_ONLY");
        int[] order = only == null || only.isBlank() ? GW_HOMES
                : java.util.Arrays.stream(only.split(",")).mapToInt(n -> java.util.Arrays.asList(GH_NAMES).indexOf(n.trim())).filter(n -> n >= 0).toArray();
        int k = (t - 40) / GW_STEP, local = (t - 40) % GW_STEP;
        if (k >= order.length) {
            if (local == 0) mc.stop();
            return;
        }
        int i = order[k];
        double sx = GH_CHUNKS[i][0] * 16 + 8, sz = GH_CHUNKS[i][1] * 16 + 8;
        String name = String.format("gordo_walls_%02d_%s", i + 1, GH_NAMES[i]);
        if (local == 0) {
            ghGordo = null;
            rfrAim(server, sx, 150, sz + 45, sx, 80, sz);
        }
        if (local == 260) server.execute(() -> {
            ghFind(server.overworld(), GH_NAMES[i], sx, sz);
            if (ghGordo != null) gwScan(server.overworld(), GH_NAMES[i], BlockPos.containing(ghGordo[0], ghGordo[1], ghGordo[2]));
        });
        String[] side = {"n", "e", "s", "w"};
        double[][] dir = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int v = 0; v < 4; v++) {
            int at = 300 + v * 200;
            if (local == at && ghGordo != null) {
                double[] g = ghGordo, d = dir[v];
                rfrAim(server, g[0] + d[0] * 30, g[1] + 12, g[2] + d[1] * 30, g[0], g[1] + 2, g[2]);
            }
            if (local == at + 180 && ghGordo != null) grab(mc, name + "_out_" + side[v] + ".png");
        }
        for (int v = 0; v < 4; v++) {
            int at = 1100 + v * 100;
            if (local == at && ghGordo != null) {
                double[] g = ghGordo, d = dir[v];
                rfrAim(server, g[0] - d[0] * 0.5, g[1] + 1.7, g[2] - d[1] * 0.5, g[0] + d[0] * 10, g[1] + 1.6, g[2] + d[1] * 10);   // eye level: higher, low roofs put the camera in the rock
            }
            if (local == at + 90 && ghGordo != null) grab(mc, name + "_in_" + side[v] + ".png");
        }
        // from above: the whole home and the land round it, high over its south side looking down on the Gordo
        if (local == 1520 && ghGordo != null) {
            double[] g = ghGordo;
            rfrAim(server, g[0] - 6, g[1] + 48, g[2] + 22, g[0] - 6, g[1], g[2]);
        }
        if (local == 1720 && ghGordo != null) grab(mc, name + "_top.png");
    }

    /**
     * Flat walls round a Gordo: walks the cave's air from the Gordo (16 out, 10 up or down) and counts the wall faces on
     * each plane (a face: air next to a solid block); a plane with many faces filling most of its box is a flat wall.
     * Outside, finds straight cliffs: the ground's height stepping 4 or more along one line of x or z for 8 or more.
     */
    private static void gwScan(ServerLevel lv, String name, BlockPos g) {
        java.util.Map<String, int[]> planes = new java.util.HashMap<>();   // key dir:coord -> {count, a0, a1, b0, b1}
        java.util.Set<Long> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> q = new java.util.ArrayDeque<>();
        BlockPos start = g.above();
        q.add(start);
        seen.add(start.asLong());
        net.minecraft.core.Direction[] dirs = net.minecraft.core.Direction.values();
        while (!q.isEmpty() && seen.size() < 30000) {
            BlockPos c = q.poll();
            for (net.minecraft.core.Direction d : dirs) {
                BlockPos n = c.relative(d);
                if (Math.abs(n.getX() - g.getX()) > 16 || Math.abs(n.getZ() - g.getZ()) > 16 || Math.abs(n.getY() - g.getY()) > 10) continue;
                var st = lv.getBlockState(n);
                if (st.isSolidRender()) {
                    if (d == net.minecraft.core.Direction.DOWN) continue;   // floors are meant to be flat
                    int coord = d.getAxis().choose(n.getX(), n.getY(), n.getZ());
                    int a = d.getAxis() == net.minecraft.core.Direction.Axis.X ? n.getZ() : n.getX();
                    int b = d.getAxis() == net.minecraft.core.Direction.Axis.Y ? n.getZ() : n.getY();
                    int[] e = planes.computeIfAbsent(d.getSerializedName() + ":" + coord, kk -> new int[]{0, a, a, b, b});
                    e[0]++;
                    e[1] = Math.min(e[1], a); e[2] = Math.max(e[2], a); e[3] = Math.min(e[3], b); e[4] = Math.max(e[4], b);
                } else if (st.getCollisionShape(lv, n).isEmpty() && seen.add(n.asLong())) {
                    q.add(n);
                }
            }
        }
        McSlimeMod.LOGGER.info("[GordoWalls] {} cave air {} cells", name, seen.size());
        planes.entrySet().stream().filter(e -> e.getValue()[0] >= 24)
                .sorted((x, y) -> y.getValue()[0] - x.getValue()[0]).limit(6).forEach(e -> {
                    int[] v = e.getValue();
                    int area = (v[2] - v[1] + 1) * (v[4] - v[3] + 1);
                    McSlimeMod.LOGGER.info("[GordoWalls] {} plane {} faces {} span {}..{} x {}..{} fill {}%", name, e.getKey(), v[0],
                            v[1], v[2], v[3], v[4], 100 * v[0] / Math.max(1, area));
                });
        // straight cliffs outside: surface steps of 4+ along one line for 8+ blocks
        int r = 30;
        int[][] h = new int[2 * r + 1][2 * r + 1];
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++)
            h[dx + r][dz + r] = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, g.getX() + dx, g.getZ() + dz);
        for (int axis = 0; axis < 2; axis++) {
            for (int line = -r; line < r; line++) {
                int run = 0, runStart = 0, best = 0, bestStart = 0, bestStep = 0;
                for (int u = -r; u <= r; u++) {
                    int a = axis == 0 ? h[line + r][u + r] : h[u + r][line + r];
                    int b = axis == 0 ? h[line + r + 1][u + r] : h[u + r][line + r + 1];
                    if (Math.abs(a - b) >= 4) {
                        if (run == 0) runStart = u;
                        run++;
                        if (run > best) { best = run; bestStart = runStart; bestStep = Math.abs(a - b); }
                    } else run = 0;
                }
                if (best >= 8) McSlimeMod.LOGGER.info("[GordoWalls] {} cliff between {}={} and {}, along {} {}..{} ({} long, step {})", name,
                        axis == 0 ? "x" : "z", (axis == 0 ? g.getX() : g.getZ()) + line, (axis == 0 ? g.getX() : g.getZ()) + line + 1,
                        axis == 0 ? "z" : "x", (axis == 0 ? g.getZ() : g.getX()) + bestStart, (axis == 0 ? g.getZ() : g.getX()) + bestStart + best - 1, best, bestStep);
            }
        }
    }

    /** Finds the Gordo near a home, logs where it stands, and picks the most open of 16 directions round it. */
    private static void ghFind(ServerLevel lv, String name, double sx, double sz) {
        var box = new net.minecraft.world.phys.AABB(sx - 56, 30, sz - 56, sx + 56, 160, sz + 56);
        var found = lv.getEntitiesOfClass(com.pryuan.mcslime.entity.slime.GordoSlimeEntity.class, box, e -> true);
        McSlimeMod.LOGGER.info("[GordoHomes] {} near ({}, {}): {} Gordo(s) {}", name, (int) sx, (int) sz, found.size(),
                found.stream().map(e -> e.blockPosition().toShortString()).toList());
        if (found.isEmpty()) return;
        var g = found.getFirst();
        BlockPos at = g.blockPosition();
        McSlimeMod.LOGGER.info("[GordoHomes] {} stands on {} (at {}), in {}", name, lv.getBlockState(at.below()), at.toShortString(), lv.getBlockState(at));
        // what is over the Gordo (a cave roof or open sky?) and which structures claim the spot
        StringBuilder col = new StringBuilder();
        for (int dy = 1; dy <= 18; dy++) {
            var st = lv.getBlockState(at.above(dy));
            col.append(st.isAir() ? "." : st.getBlock().builtInRegistryHolder().key().identifier().getPath().substring(0, Math.min(6, st.getBlock().builtInRegistryHolder().key().identifier().getPath().length()))).append(' ');
        }
        McSlimeMod.LOGGER.info("[GordoHomes] {} column over it: {} | surface y {}", name, col,
                lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
        lv.structureManager().getAllStructuresAt(at).forEach((st, refs) -> McSlimeMod.LOGGER.info("[GordoHomes] {} inside structure {}",
                name, lv.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(st)));
        var start = lv.structureManager().getStructureWithPieceAt(at, s -> true);
        if (start.isValid()) McSlimeMod.LOGGER.info("[GordoHomes] {} piece box {}", name, start.getBoundingBox());
        double best = -1, bx = 0, bz = 1;
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8, dx = Math.cos(a), dz = Math.sin(a);
            int run = 0;
            for (int r = 2; r <= 26; r++) {
                BlockPos p = BlockPos.containing(g.getX() + dx * r, g.getY() + 1, g.getZ() + dz * r);
                if (!lv.getBlockState(p).isAir() || !lv.getBlockState(p.above()).isAir()) break;
                run = r;
            }
            if (run > best) {
                best = run;
                bx = dx;
                bz = dz;
            }
        }
        ghFree = best;
        ghDir = new double[]{bx, bz};
        ghGordo = new double[]{g.getX(), g.getY(), g.getZ()};
        McSlimeMod.LOGGER.info("[GordoHomes] {} most open way ({}, {}) free {}", name, String.format("%.2f", bx), String.format("%.2f", bz), (int) best);
    }

    // Recon: are the story structures buried by the zone terrain? -> MCSLIME_CAPTURE_STAGE=story_anchors
    // (no Conservatory any more; the Honey cave added for its two Phosphor doors). Per station: high, eye (an open
    // spot found round the structure), inside (from just within its way in) and up to two of its plort doors.
    private static final int[][] STORY_CHUNKS = {{-14, -12}, {14, 14}, {-16, 16}, {-46, -24}, {-82, -52}, {-64, -76}, {-112, -44}, {58, 54}, {96, 98}, {0, -108}, {94, 56}, {63, 108},
            // the Tabby plateau (Ember), the Angler and Hunter caves, Rainbow Fields' own map node (every story site gets its shots)
            {-54, -66}, {50, 78}, {69, 91}, {-1, -4},
            // the switch portals' far ends (portal flow type A)
            {-52, -30}, {52, 50}};
    private static final int STORY_STEP = 2000;
    /** MCSLIME_CAPTURE_STORY_ONLY=3,11: shoot only those stations (1-based), for a quick reshoot. */
    private static final int[] STORY_ONLY = System.getenv("MCSLIME_CAPTURE_STORY_ONLY") == null ? null
            : java.util.Arrays.stream(System.getenv("MCSLIME_CAPTURE_STORY_ONLY").split(",")).map(String::trim)
                    .mapToInt(v -> Integer.parseInt(v) - 1).toArray();
    private static volatile String storyName = "unknown";
    private static volatile double[] storyEye = null, storyHigh = null, storyInside = null, storyTop = null;
    private static volatile java.util.List<double[]> storyDoors = java.util.List.of();
    /** The station's close shots after "inside": each door from the front and at an angle, then each map node (name suffix, camera). */
    private static volatile java.util.List<Object[]> storyShots = java.util.List.of();

    private static void tickStageStoryAnchors(Minecraft mc, IntegratedServer server, int t) {
        logHitches(mc, server, t);
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode creative @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_weather false");
        });
        if (t == 15) server.execute(() -> server.getPlayerList().getPlayers().getFirst()
                .setGameMode(net.minecraft.world.level.GameType.SPECTATOR));
        if (t < 20) return;
        int slot = (t - 20) / STORY_STEP, local = (t - 20) % STORY_STEP;
        int[] only = STORY_ONLY;
        int i = only == null ? slot : slot < only.length ? only[slot] : STORY_CHUNKS.length;
        if (slot >= (only == null ? STORY_CHUNKS.length : only.length)) {
            if (local == 0) mc.stop();
            return;
        }
        int cx = STORY_CHUNKS[i][0], cz = STORY_CHUNKS[i][1];
        String n = "story_" + (i + 1) + "_";
        if (local == 0) {
            storyEye = null;
            storyHigh = null;
            storyTop = null;
            storyInside = null;
            storyDoors = java.util.List.of();
            storyShots = java.util.List.of();
            storyFlowShots = java.util.List.of();
            storyFlowAfter = java.util.List.of();
            storyFlowBox = null;
            storyFlowPortalShots = java.util.List.of();
            setCamera(server, cx * 16 + 8.5, 170.0, cz * 16 + 70.5, 180.0F, 35.0F);
        }
        if (local == 220) server.execute(() -> storyReport(server.overworld(), i, cx, cz));
        if (local == 240 && storyHigh != null) setCamera(server, storyHigh[0], storyHigh[1], storyHigh[2], 180.0F, 32.0F);
        if (local == 420) grab(mc, n + storyName + "_high.png");
        if (local == 430 && storyEye != null) setCamera(server, storyEye[0], storyEye[1], storyEye[2], (float) storyEye[3], (float) storyEye[4]);
        if (local == 610 && storyEye != null) grab(mc, n + storyName + "_eye.png");
        if (local == 620 && storyInside != null) setCamera(server, storyInside[0], storyInside[1], storyInside[2], (float) storyInside[3], (float) storyInside[4]);
        if (local == 800 && storyInside != null) grab(mc, n + storyName + "_inside.png");
        if (STORY_EXTRA != null) {   // L6 routes B3/B4: fixed extra cameras (seed-bound world coordinates) instead of the door/flow shots
            for (int d = 0; d < Math.min(5, STORY_EXTRA.size()); d++) {
                double[] v = (double[]) STORY_EXTRA.get(d)[1];
                if (local == 810 + d * 190) setCamera(server, v[0], v[1], v[2], (float) v[3], (float) v[4]);
                if (local == 990 + d * 190) grab(mc, n + storyName + "_" + STORY_EXTRA.get(d)[0] + ".png");
            }
            return;
        }
        if (STORY_FLOW) {   // portal flow shots: before, the Gordos burst, after
            tickStoryFlow(mc, server, n, local);
            return;
        }
        java.util.List<Object[]> shots = storyShots;
        for (int d = 0; d < Math.min(5, shots.size()); d++) {
            double[] v = (double[]) shots.get(d)[1];
            if (local == 810 + d * 190) setCamera(server, v[0], v[1], v[2], (float) v[3], (float) v[4]);
            if (local == 990 + d * 190) grab(mc, n + storyName + "_" + shots.get(d)[0] + ".png");
        }
        double[] top = storyTop;
        if (local == 1800 && top != null) setCamera(server, top[0], top[1], top[2], 180.0F, 90.0F);
        if (local == 1980 && top != null) grab(mc, n + storyName + "_top.png");
    }

    /** A camera {x, y, z, yaw, pitch} at {@code eye} looking at {@code at}. */
    private static double[] storyLook(double ex, double ey, double ez, double ax, double ay, double az) {
        double dx = ax - ex, dy = ay - ey, dz = az - ez;
        return new double[]{ex, ey, ez, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
    }

    /** Solid blocks a straight look from (ex, ey, ez) to (ax, ay, az) passes through (leaves and plants count half). */
    private static double storyBlocked(ServerLevel lv, double ex, double ey, double ez, double ax, double ay, double az) {
        double len = Math.sqrt((ax - ex) * (ax - ex) + (ay - ey) * (ay - ey) + (az - ez) * (az - ez));
        int steps = (int) Math.ceil(len * 2);
        double hit = 0;
        for (int k = 1; k < steps - 2; k++) {
            double f = k / (double) steps;
            var st = lv.getBlockState(BlockPos.containing(ex + (ax - ex) * f, ey + (ay - ey) * f, ez + (az - ez) * f));
            if (st.isAir()) continue;
            hit += st.isSolidRender() || st.is(net.minecraft.tags.BlockTags.LEAVES) || st.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock ? 1 : 0.5;
        }
        return hit / 2;
    }

    /**
     * Picks the station's eye, inside and door cameras round the structure box {@code bb}: the eye is the open spot on
     * a ring round it (sky above, ground under) whose look at the box is least blocked; inside is a covered air cell
     * near the cave's way in, looking at the middle of the covered air; each door looks at the slab from its open side.
     */
    private static void storyCameras(ServerLevel lv, net.minecraft.world.level.levelgen.structure.BoundingBox bb) {
        double mx = (bb.minX() + bb.maxX()) / 2.0 + 0.5, mz = (bb.minZ() + bb.maxZ()) / 2.0 + 0.5;
        int ground = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) mx, (int) mz);
        double ty = Math.min(ground, bb.maxY()) - 2.0;
        // eye: rings of candidates, least blocked look at the box middle
        double best = Double.MAX_VALUE;
        for (double r : new double[]{18, 24, 30, 38}) for (int k = 0; k < 24; k++) {
            double a = k * Math.PI * 2 / 24, x = mx + Math.cos(a) * r, z = mz + Math.sin(a) * r;
            int gy = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            if (!lv.getBlockState(new BlockPos(bx, gy - 1, bz)).getFluidState().isEmpty()) continue;   // no shots from the water
            double ey = gy + 1.7;
            boolean clear = true;   // the camera stands in the open: no leaves or rock round its head
            for (int ox = -1; ox <= 1 && clear; ox++) for (int oz = -1; oz <= 1 && clear; oz++) for (int oy = 1; oy <= 2 && clear; oy++)
                clear = lv.getBlockState(new BlockPos(bx + ox, gy + oy, bz + oz)).getCollisionShape(lv, new BlockPos(bx + ox, gy + oy, bz + oz)).isEmpty()
                        && !(lv.getBlockState(new BlockPos(bx + ox, gy + oy, bz + oz)).getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)
                        && !lv.getBlockState(new BlockPos(bx + ox, gy + oy, bz + oz)).is(net.minecraft.tags.BlockTags.LEAVES);
            if (!clear) continue;
            double score = storyBlocked(lv, x, ey, z, mx, Math.max(ty, ey - 12), mz) * 10 + r * 0.05 + Math.abs(ey - ty) * 0.15;
            if (score < best) {
                best = score;
                storyEye = storyLook(x, ey, z, mx, Math.max(ty, ey - 12), mz);
            }
        }
        // inside: covered air cells (no sky, floor under, head room) in and round the box
        java.util.List<int[]> covered = new java.util.ArrayList<>();
        for (int x = bb.minX() - 14; x <= bb.maxX() + 14; x++) for (int z = bb.minZ() - 14; z <= bb.maxZ() + 14; z++) {
            for (int y = bb.minY(); y <= Math.min(bb.maxY() + 10, lv.getMaxY()); y++) {
                BlockPos p = new BlockPos(x, y, z);
                if (!lv.getBlockState(p).isAir() || !lv.getBlockState(p.above()).isAir() || !lv.getBlockState(p.above(2)).isAir()) continue;
                if (lv.getBlockState(p.below()).isAir() || lv.canSeeSky(p.above(2))) continue;
                covered.add(new int[]{x, y, z});
            }
        }
        if (covered.size() > 30) {
            double sx = 0, sy = 0, sz = 0;
            for (int[] c : covered) { sx += c[0]; sy += c[1]; sz += c[2]; }
            double gx = sx / covered.size() + 0.5, gyy = sy / covered.size() + 1.5, gz = sz / covered.size() + 0.5;
            double far = -1;
            for (int[] c : covered) {
                double d = Math.hypot(c[0] + 0.5 - gx, c[2] + 0.5 - gz);
                if (d > 16 || d <= far) continue;
                if (storyBlocked(lv, c[0] + 0.5, c[1] + 1.6, c[2] + 0.5, gx, gyy, gz) > 0) continue;
                far = d;
                storyInside = storyLook(c[0] + 0.5, c[1] + 1.6, c[2] + 0.5, gx, gyy, gz);
            }
        }
        // doors: from the open side of each slab, 7 out, level with its middle
        java.util.List<double[]> doors = new java.util.ArrayList<>();
        java.util.List<Object[]> shots = new java.util.ArrayList<>();
        for (int x = bb.minX() - 6; x <= bb.maxX() + 6 && doors.size() < 2; x++) for (int z = bb.minZ() - 6; z <= bb.maxZ() + 6 && doors.size() < 2; z++)
            for (int y = bb.minY() - 2; y <= bb.maxY() + 2 && doors.size() < 2; y++) {
                BlockPos p = new BlockPos(x, y, z);
                if (!(lv.getBlockEntity(p) instanceof com.pryuan.mcslime.block.PlortDoorBlockEntity be)) continue;
                var st = lv.getBlockState(p);
                boolean alongX = st.getValue(com.pryuan.mcslime.block.PlortDoorBlock.AXIS) == net.minecraft.core.Direction.Axis.X;
                double cxx = x + 0.5, cyy = y + be.height() / 2.0, czz = z + 0.5;
                // the farthest open spot in a cone before either face of the slab with a clear look at it, so the
                // shot shows the frame round the door and not only the slab
                double[] pick = null;
                // the room's side first (toward the structure's middle): where the player stands to open it
                int room = (alongX ? (bb.minZ() + bb.maxZ()) / 2.0 - czz : (bb.minX() + bb.maxX()) / 2.0 - cxx) >= 0 ? 1 : -1;
                // the door's outer side, where its statues stand and the player comes to it (the user: shoot it from outside)
                double statueSide = 0;
                for (BlockPos sp : BlockPos.betweenClosed(x - 12, y - 3, z - 12, x + 12, y + 3, z + 12)) {
                    if (lv.getBlockEntity(sp) instanceof com.pryuan.mcslime.block.PlortStatueBlockEntity sbe && be.getGateId().equals(sbe.getGateId()))
                        statueSide += alongX ? sp.getZ() + 0.5 - czz : sp.getX() + 0.5 - cxx;
                }
                if (statueSide != 0) room = statueSide > 0 ? 1 : -1;
                // square on first (straight out along the normal, as far as is open), then a little to either side
                for (int side : new int[]{room, -room}) for (double lat : new double[]{0, 1.5, -1.5, 3, -3})
                    for (double d = 8.5; d >= (lat == 0 ? 3.5 : 2.5) && pick == null; d -= 1) for (double up : new double[]{0.4, 1.6}) {
                        if (pick != null) break;
                        double ex = alongX ? cxx + lat : cxx + side * d, ez = alongX ? czz + side * d : czz + lat, ey = cyy + up;
                        BlockPos q = BlockPos.containing(ex, ey, ez);
                        if (!lv.getBlockState(q).getCollisionShape(lv, q).isEmpty() || !lv.getFluidState(q).isEmpty()
                                || !lv.getBlockState(q.above()).getCollisionShape(lv, q.above()).isEmpty()) continue;
                        if (storyBlocked(lv, ex, ey, ez, cxx, cyy, czz) >= 1) continue;   // a plant or hidden light on the way is fine
                        pick = storyLook(ex, ey, ez, cxx, cyy, czz);
                    }
                // and a close look at an angle (the rock frame round the opening): 4 out, 3 to one side
                double[] side = null;
                for (int sd : new int[]{room, -room}) for (double lat : new double[]{3.5, -3.5, 2.5, -2.5}) {
                    if (side != null) break;
                    double ex = alongX ? cxx + lat : cxx + sd * 4.5, ez = alongX ? czz + sd * 4.5 : czz + lat, ey = cyy + 0.6;
                    BlockPos q = BlockPos.containing(ex, ey, ez);
                    if (!lv.getBlockState(q).getCollisionShape(lv, q).isEmpty() || !lv.getFluidState(q).isEmpty()) continue;
                    if (storyBlocked(lv, ex, ey, ez, cxx, cyy, czz) >= 1) continue;
                    side = storyLook(ex, ey, ez, cxx, cyy, czz);
                }
                if (side != null) shots.add(new Object[]{"door" + (doors.size() + 1) + "_side", side});
                McSlimeMod.LOGGER.info("[Story] door {} at ({}, {}, {}) axis {} size {}x{} open {} gate {}", doors.size() + 1, x, y, z,
                        alongX ? "x" : "z", be.width(), be.height(), st.getValue(com.pryuan.mcslime.block.PlortDoorBlock.OPEN), be.getGateId());
                McSlimeMod.LOGGER.info("[Story] door {} camera side {} (statues {}) pick {} angle {}", doors.size() + 1, room, statueSide,
                        pick == null ? "none" : String.format("%.1f %.1f %.1f yaw %.0f", pick[0], pick[1], pick[2], pick[3]),
                        side == null ? "none" : String.format("%.1f %.1f %.1f", side[0], side[1], side[2]));
                if (pick != null) {
                    doors.add(pick);
                    shots.add(shots.size() - (side != null ? 1 : 0), new Object[]{"door" + doors.size(), pick});
                }
            }
        storyDoors = doors;
        // map nodes: from 5 out and 3 up at whichever side sees it, its ruin and the place round it in the frame
        for (int x = bb.minX() - 2; x <= bb.maxX() + 2; x++) for (int z = bb.minZ() - 2; z <= bb.maxZ() + 2; z++)
            for (int y = bb.minY() - 1; y <= bb.maxY() + 1; y++) {
                BlockPos p = new BlockPos(x, y, z);
                if (!lv.getBlockState(p).is(com.pryuan.mcslime.registry.McSlimeBlocks.MAP_DATA_NODE.get())) continue;
                double nx = x + 0.5, ny = y + 0.5, nz = z + 0.5;
                double[] nodeCam = null;
                for (double up : new double[]{1.6, 2.6}) for (double r : new double[]{6, 5, 4, 3}) for (int k = 0; k < 16 && nodeCam == null; k++) {
                    double a = k * Math.PI / 8, ex = nx + Math.cos(a) * r, ez = nz + Math.sin(a) * r, ey = ny + up;
                    BlockPos q = BlockPos.containing(ex, ey, ez);
                    if (!lv.getBlockState(q).getCollisionShape(lv, q).isEmpty() || !lv.getFluidState(q).isEmpty()
                            || lv.getBlockState(q).is(net.minecraft.tags.BlockTags.LEAVES) || lv.getBlockState(q.above()).is(net.minecraft.tags.BlockTags.LEAVES)
                            || !lv.getBlockState(q.above()).getCollisionShape(lv, q.above()).isEmpty()) continue;
                    if (storyBlocked(lv, ex, ey, ez, nx, ny - 0.5, nz) >= 1) continue;
                    nodeCam = storyLook(ex, ey, ez, nx, ny - 0.5, nz);
                }
                McSlimeMod.LOGGER.info("[Story] node at ({}, {}, {}) camera {}", x, y, z, nodeCam != null);
                if (nodeCam != null) shots.add(new Object[]{"node", nodeCam});
            }
        storyShots = shots;
    }

    /** Logs each story structure near the chunk: box, air share, columns whose ground rises over the box, and air the outside cannot reach. */
    private static void storyReport(ServerLevel lv, int i, int cx, int cz) {
        var reg = lv.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        boolean any = false;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            var chunk = lv.getChunk(cx + dx, cz + dz);
            for (var e : chunk.getAllStarts().entrySet()) {
                var st = e.getValue();
                if (st == null || !st.isValid()) continue;
                String id = String.valueOf(reg.getKey(e.getKey()));
                if (!id.contains("story_") || !seen.add(id)) continue;
                any = true;
                var bb = st.getBoundingBox();
                storyName = id.substring(id.indexOf("story_") + 6);
                long vol = 0, air = 0, buried = 0, cols = 0;
                for (int x = bb.minX(); x <= bb.maxX(); x++) for (int z = bb.minZ(); z <= bb.maxZ(); z++) {
                    cols++;
                    int h = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                    if (h > bb.maxY()) buried++;
                    for (int y = bb.minY(); y <= bb.maxY(); y++) {
                        vol++;
                        if (lv.getBlockState(new BlockPos(x, y, z)).isAir()) air++;
                    }
                }
                // flood the air from outside the box (box + 2 margin) and count the box's air it reaches
                int x0 = bb.minX() - 2, y0 = bb.minY() - 2, z0 = bb.minZ() - 2;
                int sx = bb.getXSpan() + 4, sy = bb.getYSpan() + 4, sz = bb.getZSpan() + 4;
                long reached = 0;
                if ((long) sx * sy * sz <= 2_000_000L) {
                    boolean[] vis = new boolean[sx * sy * sz];
                    java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
                    for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) {
                        boolean edge = x == 0 || y == 0 || z == 0 || x == sx - 1 || y == sy - 1 || z == sz - 1;
                        if (!edge) continue;
                        if (!lv.getBlockState(new BlockPos(x0 + x, y0 + y, z0 + z)).isAir()) continue;
                        vis[(x * sy + y) * sz + z] = true;
                        q.add(new int[]{x, y, z});
                    }
                    int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
                    while (!q.isEmpty()) {
                        int[] c = q.poll();
                        if (bb.isInside(x0 + c[0], y0 + c[1], z0 + c[2])) reached++;
                        for (int[] d : dirs) {
                            int nx = c[0] + d[0], ny = c[1] + d[1], nz = c[2] + d[2];
                            if (nx < 0 || ny < 0 || nz < 0 || nx >= sx || ny >= sy || nz >= sz) continue;
                            int k = (nx * sy + ny) * sz + nz;
                            if (vis[k]) continue;
                            if (!lv.getBlockState(new BlockPos(x0 + nx, y0 + ny, z0 + nz)).isAir()) continue;
                            vis[k] = true;
                            q.add(new int[]{nx, ny, nz});
                        }
                    }
                }
                McSlimeMod.LOGGER.info("[Story] #{} {} box=({},{},{})..({},{},{}) air={}/{} ({}%) groundOverBox={}/{} cols ({}%) sealedAir={} ({}% of box air)",
                        i + 1, id, bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ(), air, vol, air * 100 / Math.max(1, vol),
                        buried, cols, buried * 100 / Math.max(1, cols), air - reached, (air - reached) * 100 / Math.max(1, air));
                double mx = (bb.minX() + bb.maxX()) / 2.0 + 0.5;
                storyHigh = new double[]{mx, bb.maxY() + 28.0, bb.maxZ() + 38.5};
                // straight down on it from high enough to see its edges and the ground round them (cliffs, cleared ground)
                double span = Math.max(bb.maxX() - bb.minX(), bb.maxZ() - bb.minZ()) + 24;
                storyTop = new double[]{mx, bb.maxY() + Math.max(30.0, span * 0.95), (bb.minZ() + bb.maxZ()) / 2.0 + 0.5};
                storyCameras(lv, bb);
                if (STORY_FLOW) storyFlowCameras(lv, bb);
            }
        }
        if (!any) McSlimeMod.LOGGER.info("[Story] #{} chunk {},{}: no story structure start within 3 chunks", i + 1, cx, cz);
    }

    // ---- portal flow capture (docs/collab/portal_flow.md): MCSLIME_CAPTURE_FLOW=1 with the story_anchors stage ----
    /** Shoot each station's Gordo before and after it bursts, its 3 x 3 portals close up and its map node, instead of the door shots. */
    private static final boolean STORY_FLOW = "1".equals(System.getenv("MCSLIME_CAPTURE_FLOW"));
    /**
     * L6 routes B3/B4: MCSLIME_STORY_EXTRA="name@ex,ey,ez,ax,ay,az;..." - up to 5 fixed cameras (eye, then the point looked
     * at) shot after the inside shot instead of the door/flow shots, to frame a structure's part the stock cameras miss.
     */
    private static final java.util.List<Object[]> STORY_EXTRA = storyExtra(System.getenv("MCSLIME_STORY_EXTRA"));

    private static java.util.List<Object[]> storyExtra(String env) {
        if (env == null || env.isBlank()) return null;
        java.util.List<Object[]> out = new java.util.ArrayList<>();
        for (String part : env.split(";")) {
            String[] nv = part.split("@");
            String[] c = nv[1].split(",");
            double[] v = new double[6];
            for (int k = 0; k < 6; k++) v[k] = Double.parseDouble(c[k].trim());
            out.add(new Object[]{nv[0].trim(), storyLook(v[0], v[1], v[2], v[3], v[4], v[5])});
        }
        return out;
    }
    /** Flow shots before the burst (name suffix, camera), at most 2: the Gordos, the map node; the Gordo cameras are shot again after it. */
    private static volatile java.util.List<Object[]> storyFlowShots = java.util.List.of();
    private static volatile java.util.List<Object[]> storyFlowAfter = java.util.List.of();
    private static volatile net.minecraft.world.level.levelgen.structure.BoundingBox storyFlowBox = null;

    private static void tickStoryFlow(Minecraft mc, IntegratedServer server, String n, int local) {
        java.util.List<Object[]> shots = storyFlowShots, after = storyFlowAfter;
        for (int d = 0; d < Math.min(2, shots.size()); d++) {   // before: the Gordos, the map node
            double[] v = (double[]) shots.get(d)[1];
            if (local == 810 + d * 190) setCamera(server, v[0], v[1], v[2], (float) v[3], (float) v[4]);
            if (local == 990 + d * 190) grab(mc, n + storyName + "_" + shots.get(d)[0] + ".png");
        }
        // a Ringtail is stone by day (SR2: it wakes at night) and a stone Gordo cannot burst: night for its burst only
        if ((local == 1100 || local == 1265) && storyFlowBox != null) server.execute(() -> {
            var box = net.minecraft.world.phys.AABB.of(storyFlowBox).inflate(4);
            boolean ringtail = !server.overworld().getEntitiesOfClass(com.pryuan.mcslime.entity.slime.GordoSlimeEntity.class, box,
                    g -> g.getSpecies() == com.pryuan.mcslime.slime.SlimeSpecies.RINGTAIL).isEmpty();
            if (ringtail || local == 1265) server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    "time set " + (local == 1100 ? 18000 : 6000));
        });
        if (local == 1185 && storyFlowBox != null) server.execute(() -> {   // and every beam receiver is lit: its beam door opens, its rainbow arch lights
            var lv = server.overworld();
            var vb = storyFlowBox;
            for (BlockPos p : BlockPos.betweenClosed(vb.minX(), vb.minY(), vb.minZ(), vb.maxX(), vb.maxY(), vb.maxZ())) {
                if (lv.getBlockEntity(p) instanceof com.pryuan.mcslime.block.LightOrbBlockEntity orb && !orb.getGateId().isEmpty()) {
                    McSlimeMod.LOGGER.info("[StoryFlow] opening {} (receiver at {})", orb.getGateId(), p.toShortString());
                    com.pryuan.mcslime.progression.LinkNodeManager.unlock(lv, orb.getGateId());
                }
            }
        });
        if (local == 1190 && storyFlowBox != null) server.execute(() -> {   // feed every Gordo in the station full: it strains, then bursts
            var lv = server.overworld();
            var box = net.minecraft.world.phys.AABB.of(storyFlowBox).inflate(4);
            var vb = storyFlowBox;   // and a vault seal's statues are fed: its gate opens and the seal sinks
            for (BlockPos p : BlockPos.betweenClosed(vb.minX(), vb.minY(), vb.minZ(), vb.maxX(), vb.maxY(), vb.maxZ())) {
                if (lv.getBlockEntity(p) instanceof com.pryuan.mcslime.block.VaultSealBlockEntity seal) {
                    McSlimeMod.LOGGER.info("[StoryFlow] opening {} (seal at {})", seal.getGateId(), p.toShortString());
                    com.pryuan.mcslime.progression.LinkNodeManager.unlock(lv, seal.getGateId());
                }
            }
            for (var g : lv.getEntitiesOfClass(com.pryuan.mcslime.entity.slime.GordoSlimeEntity.class, box)) {
                McSlimeMod.LOGGER.info("[StoryFlow] bursting {} ({})", g.getSpecies(), g.getLinkId());
                g.setFedCount(g.getFedGoal());
                com.pryuan.mcslime.entity.slime.GordoSlimeEntity.tickUntilBurst(g);
            }
        });
        if (STORY_RISE) {   // the portal coming up out of the dais, frame by frame, instead of the after shots
            tickStoryRise(mc, server, n, local);
            return;
        }
        if (local == 1260) server.execute(() -> {   // after: the portals (risen ones too), with no Gordo in the way
            storyFlowState(server.overworld());
            storyFlowPortals(server.overworld());
        });
        java.util.List<Object[]> post = new java.util.ArrayList<>(after);
        post.addAll(storyFlowPortalShots);
        for (int d = 0; d < Math.min(3, post.size()); d++) {
            double[] v = (double[]) post.get(d)[1];
            boolean gordo = d < after.size();
            // L6 routes A2: the level shot stands only 5-7 out in the narrow halls, so it opens the lens to get the
            // frame floor to lintel in without tilting
            boolean wideLens = "arch_level".equals(post.get(d)[0]);
            if (local == 1270 + d * 175) {
                if (wideLens) mc.options.fov().set(110);
                setCamera(server, v[0], v[1], v[2], (float) v[3], (float) v[4]);
            }
            if (local == 1440 + d * 175) {
                grab(mc, n + storyName + "_" + post.get(d)[0] + (gordo ? "_after" : "") + ".png");
                if (wideLens) mc.options.fov().set(70);
            }
        }
        double[] top = storyTop;
        if (local == 1800 && top != null) setCamera(server, top[0], top[1], top[2], 180.0F, 90.0F);
        if (local == 1980 && top != null) grab(mc, n + storyName + "_top.png");
    }

    private static volatile java.util.List<Object[]> storyFlowPortalShots = java.util.List.of();

    /**
     * MCSLIME_CAPTURE_RISE=1 (with MCSLIME_CAPTURE_FLOW=1, story_anchors; MCSLIME_CAPTURE_STORY_ONLY=13,8,10 for the
     * Tabby, Ringtail and Saber): the hidden return portal under the station's Gordo, shot every 3 ticks from just
     * before the burst until the beam stands (the rise is StoryPortalRisingBlockEntity.RISE_TICKS, the beam grows 30).
     */
    private static final boolean STORY_RISE = "1".equals(System.getenv("MCSLIME_CAPTURE_RISE"));
    private static volatile double[] storyRiseCam = null;

    private static void tickStoryRise(Minecraft mc, IntegratedServer server, String n, int local) {
        if (local == 1150) server.execute(() -> {
            storyRiseCam = null;
            var lv = server.overworld();
            var bb = storyFlowBox;
            if (bb == null) return;
            double sx = 0, sy = 0, sz = 0;
            int k = 0;
            for (BlockPos p : BlockPos.betweenClosed(bb.minX() - 2, bb.minY() - 2, bb.minZ() - 2, bb.maxX() + 2, bb.maxY() + 2, bb.maxZ() + 2)) {
                if (lv.getBlockEntity(p) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity be && be.isHidden()) {
                    sx += p.getX(); sy += p.getY(); sz += p.getZ(); k++;
                }
            }
            if (k == 0) { McSlimeMod.LOGGER.info("[StoryRise] {}: no hidden pad", storyName); return; }
            double ax = sx / k + 0.5, ay = sy / k + 1.5, az = sz / k + 0.5;
            storyRiseCam = storyFlowLook(lv, ax, ay, az, new double[]{4.0, 5.0, 6.0}, new double[]{2.4, 3.2, 1.8});
            McSlimeMod.LOGGER.info("[StoryRise] {}: {} hidden pads round ({}, {}, {}) camera {}", storyName, k, (int) ax, (int) ay, (int) az, storyRiseCam != null);
        });
        double[] c = storyRiseCam;
        if (local == 1160 && c != null) setCamera(server, c[0], c[1], c[2], (float) c[3], (float) c[4]);
        if (c != null && local >= 1188 && local <= 1272 && (local - 1188) % 3 == 0) {
            grab(mc, n + storyName + String.format("_rise_%02d.png", (local - 1188) / 3));
        }
        if (local == 1300 && c != null) grab(mc, n + storyName + "_rise_end.png");
    }

    /** Close shots of the station's visible portals (each 3 x 3's middle), taken after the burst. */
    private static void storyFlowPortals(ServerLevel lv) {
        var bb = storyFlowBox;
        java.util.List<Object[]> shots = new java.util.ArrayList<>();
        if (bb != null) for (BlockPos p : BlockPos.betweenClosed(bb.minX() - 2, bb.minY() - 1, bb.minZ() - 2, bb.maxX() + 2, bb.maxY() + 1, bb.maxZ() + 2)) {
            if (!(lv.getBlockEntity(p) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity be) || be.isHidden()) continue;
            if (com.pryuan.mcslime.block.StoryPortalBlock.partAt(lv, p) != com.pryuan.mcslime.block.StoryPortalBlock.Part.CENTER) continue;
            double[] cam = storyFlowLook(lv, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, new double[]{6, 7.5, 5, 4, 3.5}, new double[]{3.0, 4.0, 2.2});
            McSlimeMod.LOGGER.info("[StoryFlow] portal {} at {} camera {}", be.getLinkId(), p.toShortString(), cam != null);
            if (cam != null) shots.add(new Object[]{"portal_" + be.getLinkId().substring(be.getLinkId().indexOf(':') + 1), cam});
        }
        storyFlowPortalShots = shots;
    }

    /** Logs the station's portals after the burst: lit cells, hidden cells, barriers left. */
    private static void storyFlowState(ServerLevel lv) {
        var bb = storyFlowBox;
        if (bb == null) return;
        int lit = 0, dark = 0, hidden = 0, barriers = 0;
        for (BlockPos p : BlockPos.betweenClosed(bb.minX() - 4, bb.minY() - 2, bb.minZ() - 4, bb.maxX() + 4, bb.maxY() + 2, bb.maxZ() + 4)) {
            var st = lv.getBlockState(p);
            if (st.is(com.pryuan.mcslime.registry.McSlimeBlocks.GORDO_BARRIER.get())) barriers++;
            if (!(lv.getBlockEntity(p) instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity be)) continue;
            if (be.isHidden()) hidden++;
            else if (st.getValue(com.pryuan.mcslime.block.StoryPortalBlock.ACTIVE)) lit++;
            else dark++;
        }
        McSlimeMod.LOGGER.info("[StoryFlow] {} after the burst: portal cells lit {} dark {} hidden {}, barriers left {}", storyName, lit, dark, hidden, barriers);
    }

    /** An open camera spot round (ax, ay, az): rings of radius {@code rs}, {@code up} over the target; least blocked, no leaves near. */
    private static double[] storyFlowLook(ServerLevel lv, double ax, double ay, double az, double[] rs, double[] ups) {
        double best = Double.MAX_VALUE;
        double[] cam = null;
        for (double r : rs) for (double up : ups) for (int k = 0; k < 24; k++) {
            double a = k * Math.PI / 12, ex = ax + Math.cos(a) * r, ez = az + Math.sin(a) * r, ey = ay + up;
            BlockPos q = BlockPos.containing(ex, ey, ez);
            if (!lv.getBlockState(q).getCollisionShape(lv, q).isEmpty() || !lv.getFluidState(q).isEmpty()
                    || !lv.getBlockState(q.above()).getCollisionShape(lv, q.above()).isEmpty()) continue;
            double leaves = 0;   // leaves round the camera and along the first half of the look (the user: keep fruit trees out of the shot)
            for (BlockPos l : BlockPos.betweenClosed(q.offset(-2, -1, -2), q.offset(2, 2, 2))) if (lv.getBlockState(l).is(net.minecraft.tags.BlockTags.LEAVES)) leaves++;
            for (int f = 1; f <= 6; f++) {
                double t = f / 12.0;
                BlockPos m = BlockPos.containing(ex + (ax - ex) * t, ey + (ay - ey) * t, ez + (az - ez) * t);
                for (BlockPos l : BlockPos.betweenClosed(m.offset(-1, -1, -1), m.offset(1, 1, 1))) if (lv.getBlockState(l).is(net.minecraft.tags.BlockTags.LEAVES)) leaves += 0.5;
            }
            double score = storyBlocked(lv, ex, ey, ez, ax, ay, az) * 10 + leaves * 2 + r * 0.05;
            if (score < best) {
                best = score;
                cam = storyLook(ex, ey, ez, ax, ay, az);
            }
        }
        return cam;
    }

    /** The flow shots for a station: each Gordo (before; shot again after it bursts), each visible portal's middle, each map node. */
    private static void storyFlowCameras(ServerLevel lv, net.minecraft.world.level.levelgen.structure.BoundingBox bb) {
        storyFlowBox = bb;
        java.util.List<Object[]> shots = new java.util.ArrayList<>(), after = new java.util.ArrayList<>();
        var box = net.minecraft.world.phys.AABB.of(bb).inflate(4);
        for (var g : lv.getEntitiesOfClass(com.pryuan.mcslime.entity.slime.GordoSlimeEntity.class, box)) {
            double h = g.getBbHeight();
            double[] cam = storyFlowLook(lv, g.getX(), g.getY() + h * 0.5, g.getZ(), new double[]{h + 5, h + 7, h + 3}, new double[]{0.6, 2.0});
            McSlimeMod.LOGGER.info("[StoryFlow] gordo {} at ({}, {}, {}) camera {}", g.getSpecies(), (int) g.getX(), (int) g.getY(), (int) g.getZ(), cam != null);
            if (cam == null) continue;
            String name = "gordo_" + g.getSpecies().toString().toLowerCase(java.util.Locale.ROOT);
            shots.add(new Object[]{name, cam});
            after.add(new Object[]{name, cam});
        }
        for (BlockPos p : BlockPos.betweenClosed(bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {   // a vault seal, before and after it sinks
            if (!(lv.getBlockEntity(p) instanceof com.pryuan.mcslime.block.VaultSealBlockEntity seal)) continue;
            double[] cam = storyFlowLook(lv, p.getX() + 0.5, p.getY() + seal.top() + 0.5, p.getZ() + 0.5, new double[]{5, 6, 4}, new double[]{3.0, 4.0});
            McSlimeMod.LOGGER.info("[StoryFlow] seal at {} camera {}", p.toShortString(), cam != null);
            if (cam != null) {
                shots.add(new Object[]{"seal", cam});
                after.add(new Object[]{"seal", cam});
            }
        }
        double[][] arch = storyArchCams(lv, bb);   // a rainbow arch (LabyrinthGateway): from the room before and after it lights, then close
        if (arch != null) {   // (these three go first after it: the station's three after-shots)
            shots.add(new Object[]{"arch", arch[0]});
            after.addAll(0, java.util.List.of(new Object[]{"arch", arch[0]}, new Object[]{"arch_stair", arch[4]}, new Object[]{"arch_wide", arch[3]},
                    new Object[]{"arch_close", arch[1]}, new Object[]{"arch_out", arch[2]}));
            double[] level = ARCH_LEVEL ? storyArchLevel(lv, arch) : null;   // L6 routes A2: the frame head-on, level, first
            if (level != null) after.add(0, new Object[]{"arch_level", level});
        }
        for (BlockPos p : BlockPos.betweenClosed(bb.minX() - 2, bb.minY() - 1, bb.minZ() - 2, bb.maxX() + 2, bb.maxY() + 1, bb.maxZ() + 2)) {
            if (!lv.getBlockState(p).is(com.pryuan.mcslime.registry.McSlimeBlocks.MAP_DATA_NODE.get())) continue;
            double[] cam = storyFlowLook(lv, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, new double[]{6, 7, 5}, new double[]{2.6, 3.6});
            if (cam != null) shots.add(new Object[]{"node", cam});
        }
        storyFlowShots = shots;
        storyFlowAfter = after;
    }

    /**
     * Cameras on a rainbow arch in the box (its walk-through veil cells): {far, close, out, wide, stair}; null if none (the
     * flow shoots three after it: far, stair, wide). Far: 6 out in front of it, a little low,
     * eye height; close: 2.6 out, a little to the side, looking up into the rainbow; out: from the gateway's mouth back
     * the way the traveller came, through the open beam door.
     */
    private static double[][] storyArchCams(ServerLevel lv, net.minecraft.world.level.levelgen.structure.BoundingBox bb) {
        double sx = 0, sy = 0, sz = 0;
        int n = 0, foot = Integer.MAX_VALUE, x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {
            var vs = lv.getBlockState(p);   // the walk-through only (the side panels run on to the hall's walls)
            if (!(vs.is(com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_ARCH_VEIL.get()) || vs.is(com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_PRISM_CURTAIN.get())) || vs.getValue(com.pryuan.mcslime.block.RainbowArchVeilBlock.SIDE)) continue;
            sx += p.getX() + 0.5; sy += p.getY() + 0.5; sz += p.getZ() + 0.5; n++;
            foot = Math.min(foot, p.getY());
            x0 = Math.min(x0, p.getX()); x1 = Math.max(x1, p.getX()); z0 = Math.min(z0, p.getZ()); z1 = Math.max(z1, p.getZ());
        }
        if (n == 0) return null;
        double cx = sx / n, cy = sy / n, cz = sz / n;
        boolean alongX = x1 - x0 >= z1 - z0;   // the sheet's cells spread across the arch
        int nx = alongX ? 0 : 1, nz = alongX ? 1 : 0;
        int[] open = new int[2];   // the room in front is open well out; behind it, the backing wall
        for (int k = 0; k < 2; k++) for (int dist = 3; dist <= 5; dist++) for (int h = 0; h <= 2; h++) {
            int sg = k == 0 ? 1 : -1;
            if (lv.getBlockState(BlockPos.containing(cx + sg * dist * nx, foot + h, cz + sg * dist * nz)).isAir()) open[k]++;
        }
        int sign = open[0] >= open[1] ? 1 : -1;
        // the gate stands free (open both sides): its keystone, on the front face, says which way it faces
        for (BlockPos p : BlockPos.betweenClosed(bb.minX(), bb.minY(), bb.minZ(), bb.maxX(), bb.maxY(), bb.maxZ())) {
            if (!lv.getBlockState(p).is(com.pryuan.mcslime.registry.McSlimeBlocks.CHISELED_LABYRINTH_BRICK.get())) continue;
            double along = (p.getX() + 0.5 - cx) * nx + (p.getZ() + 0.5 - cz) * nz;
            if (along != 0) sign = along > 0 ? 1 : -1;
            break;
        }
        double fx = nx * sign, fz = nz * sign, ax = nz, az = nx;
        McSlimeMod.LOGGER.info("[StoryFlow] arch at ({}, {}, {}) facing ({}, {}) open {}/{}", (int) cx, foot, (int) cz, fx, fz, open[0], open[1]);
        double[] far = storyLook(cx + fx * 6.5, foot + 3.0, cz + fz * 6.5, cx, foot + 4.3, cz);   // the whole gate, crown to plinth, from the walkway short of the door
        double[] close = storyLook(cx + fx * 2.6 + ax * 1.4, foot + 1.2, cz + fz * 2.6 + az * 1.4, cx, cy + 0.6, cz);
        // out: standing just out of the rainbow, looking down the room to the beam door (its lamps are on the floor)
        double[] out = storyLook(cx + fx * 0.7, foot + 1.6, cz + fz * 0.7, cx + fx * 8, foot - 1.5, cz + fz * 8);
        // wide: high over the walkway by the door, the whole hall: the gate, the curtain either side, the glow behind
        double wy = foot + 6.0;   // as high as the hall's ceiling lets it
        while (wy > foot + 2.0 && !(lv.getBlockState(BlockPos.containing(cx + fx * 6.0, wy, cz + fz * 6.0)).isAir()
                && lv.getBlockState(BlockPos.containing(cx + fx * 6.0, wy + 0.8, cz + fz * 6.0)).isAir())) wy -= 0.5;
        double[] wide = storyLook(cx + fx * 6.0, wy, cz + fz * 6.0, cx - fx * 1.0, foot + 2.6, cz - fz * 1.0);
        // stair: close under one of the opening's top corners, a rainbow-filled stair (RainbowStairBlock)
        double[] stair = storyLook(cx + fx * 1.9 + ax * 1.1, foot + 5.0, cz + fz * 1.9 + az * 1.1, cx + ax * 1.8, foot + 6.1, cz + az * 1.8);
        return new double[][]{far, close, out, wide, stair};
    }

    /**
     * L6 routes A2 (MCSLIME_STORY_ARCH_LEVEL=1): the portal frame as SR2 shows it (7:40:36, 9:10:14) - straight in front,
     * level (pitch 0), 9-10 blocks out, the eye half way up so the paving and the lintel's crown both show. The frame's
     * middle, foot and facing come back out of {@link #storyArchCams}'s far and out cameras; the first spot back from 10
     * to 7 with air at the eye and under it.
     */
    private static final boolean ARCH_LEVEL = "1".equals(System.getenv("MCSLIME_STORY_ARCH_LEVEL"));

    private static double[] storyArchLevel(ServerLevel lv, double[][] arch) {
        double[] far = arch[0], out = arch[2];
        double fx = (far[0] - out[0]) / 5.8, fz = (far[2] - out[2]) / 5.8;
        double cx = out[0] - fx * 0.7, cz = out[2] - fz * 0.7, foot = far[1] - 3.0;
        // farthest first, eye half way up the opening; the whole sight line to the frame's face must be open (a spot
        // out past the hall's wall would look at the wall), so step in, and lower the eye, until it is
        for (double ey = foot + 5.5; ey >= foot + 3.5; ey -= 0.5) for (double d = 10.0; d >= 5.0; d -= 0.5) {
            double ex = cx + fx * d, ez = cz + fz * d;
            boolean clear = true;
            for (double t = 1.2; t <= d && clear; t += 0.4) {
                BlockPos q = BlockPos.containing(cx + fx * t, ey, cz + fz * t);
                if (!lv.getBlockState(q).getCollisionShape(lv, q).isEmpty()) clear = false;
            }
            if (clear && lv.getBlockState(BlockPos.containing(ex, ey - 1, ez)).getCollisionShape(lv, BlockPos.containing(ex, ey - 1, ez)).isEmpty()) {
                McSlimeMod.LOGGER.info("[StoryFlow] arch level camera {} out, eye {} over the foot", d, ey - foot);
                return storyLook(ex, ey, ez, cx, ey, cz);
            }
        }
        McSlimeMod.LOGGER.info("[StoryFlow] arch level camera: no clear spot");
        return null;
    }

    // Recon: does the Grey Labyrinth dimension generate its six sub-areas? -> MCSLIME_CAPTURE_STAGE=labyrinth_dim
    private static final int[][] LAB_SPOTS = {{8, 8}, {8 * 16 + 8, 8 * 16 + 8}, {8, 22 * 16 + 8}, {-22 * 16 + 8, 8}, {22 * 16 + 8, 8}, {8, -22 * 16 + 8}};
    private static final String[] LAB_NAMES = {"prismacore", "impossible_sky", "waterworks", "lava_depths", "dream_land", "terrarium"};
    private static volatile double[] labEye = null;

    // 雞窩＋耕地 session：找出生點附近的雞窩和野生耕地各拍幾張，並數雞：在窩旁邊的（窩帶來的）和其他的（生怪表生的）。
    private static java.util.List<BlockPos> nsNests, nsFields;
    private static final int NS_STEP = 240;

    private static void tickStageNestSoil(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "gamemode spectator @a"));
        if (t == 400) server.execute(() -> {
            ServerLevel lv = server.overworld();
            var pl = server.getPlayerList().getPlayers().get(0);
            int pcx = pl.blockPosition().getX() >> 4, pcz = pl.blockPosition().getZ() >> 4, chunks = 0;
            java.util.List<BlockPos> nests = new java.util.ArrayList<>(), fields = new java.util.ArrayList<>();
            int soil = 0;
            for (int cx = pcx - 10; cx <= pcx + 10; cx++) for (int cz = pcz - 10; cz <= pcz + 10; cz++) {
                if (!lv.hasChunk(cx, cz)) continue;
                chunks++;
                var ch = lv.getChunk(cx, cz);
                for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                    int top = ch.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                    for (int y = top - 4; y <= top + 1; y++) {
                        BlockPos q = new BlockPos((cx << 4) + x, y, (cz << 4) + z);
                        var st = ch.getBlockState(q);
                        if (st.is(com.pryuan.mcslime.registry.McSlimeBlocks.CHICKEN_NEST.get()) && st.getValue(com.pryuan.mcslime.block.ChickenNestBlock.PART) == 0) nests.add(q);
                        if (st.is(com.pryuan.mcslime.registry.McSlimeBlocks.WILD_TILLED_SOIL.get())) {
                            soil++;
                            if (st.getValue(com.pryuan.mcslime.block.WildTilledSoilBlock.NORTH) && st.getValue(com.pryuan.mcslime.block.WildTilledSoilBlock.WEST)) fields.add(q);
                        }
                    }
                }
            }
            var hens = lv.getEntitiesOfClass(com.pryuan.mcslime.entity.chicken.SRChickenEntity.class, new net.minecraft.world.phys.AABB(pl.blockPosition()).inflate(176), e -> true);
            int atNest = 0;
            for (var h : hens) for (BlockPos n : nests) if (h.distanceToSqr(n.getX() + 1.0, n.getY(), n.getZ() + 1.0) < 36) { atNest++; break; }
            McSlimeMod.LOGGER.info("[NestSoil] {} chunks: {} nests, {} tilled fields ({} soil blocks); chickens {} (at a nest {}, from the spawn tables {})",
                    chunks, nests.size(), fields.size(), soil, hens.size(), atNest, hens.size() - atNest);
            java.util.Map<String, Integer> styles = new java.util.TreeMap<>();
            for (BlockPos n : nests) styles.merge(lv.getBlockState(n).getValue(com.pryuan.mcslime.block.ChickenNestBlock.STYLE).getSerializedName(), 1, Integer::sum);
            McSlimeMod.LOGGER.info("[NestSoil] nest styles {}", styles);
            java.util.Comparator<BlockPos> near = java.util.Comparator.comparingDouble(b -> b.distSqr(pl.blockPosition()));
            nests.sort(near);
            fields.sort(near);
            nsNests = new java.util.ArrayList<>(nests.subList(0, Math.min(4, nests.size())));
            nsFields = new java.util.ArrayList<>(fields.subList(0, Math.min(4, fields.size())));
        });
        if (t < 440 || nsNests == null) return;
        int i = (t - 440) / NS_STEP, local = (t - 440) % NS_STEP;
        int n = nsNests.size() + nsFields.size();
        if (i >= n) {
            if (local == 0) mc.stop();
            return;
        }
        boolean isNest = i < nsNests.size();
        BlockPos at = isNest ? nsNests.get(i) : nsFields.get(i - nsNests.size());
        String name = String.format("nest_soil_%02d_%s", i + 1, isNest ? "nest" : "field");
        double tx = at.getX() + (isNest ? 1.0 : 2.0), tz = at.getZ() + (isNest ? 1.0 : 2.0), ty = at.getY() + (isNest ? 0.3 : 1.2);
        if (local == 0) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "tp @a " + tx + " " + (ty + 6) + " " + tz));
        if (local == 100) {
            ServerLevel lv = server.overworld();
            // from the side whose line of sight is clear (no leaves, logs or hill in between)
            double ex = tx - 3.2, ez = tz - 3.6, ey = ty + (isNest ? 2.3 : 3.4), dist = isNest ? 3.4 : 4.8;
            for (int k = 0; k < 8; k++) {
                double a = Math.PI / 4 * k + Math.PI / 8, cx = tx + Math.cos(a) * dist, cz = tz + Math.sin(a) * dist;
                boolean clear = true;
                for (double f = 0.45; f <= 1.0 && clear; f += 0.1)
                    clear = lv.getBlockState(BlockPos.containing(tx + (cx - tx) * f, ty + (ey - ty) * f, tz + (cz - tz) * f)).getCollisionShape(lv, BlockPos.ZERO).isEmpty()
                            && !lv.getBlockState(BlockPos.containing(tx + (cx - tx) * f, ty + (ey - ty) * f, tz + (cz - tz) * f)).is(net.minecraft.tags.BlockTags.LEAVES);
                if (clear) { ex = cx; ez = cz; break; }
            }
            rfrAim(server, ex, ey, ez, tx, ty, tz);
            McSlimeMod.LOGGER.info("[NestSoil] {} at {}: {}, biome {}", name, at.toShortString(), lv.getBlockState(at),
                    lv.getBiome(at).unwrapKey().map(k -> k.identifier().toString()).orElse("?"));
        }
        if (local == 220) grab(mc, name + ".png");
    }

    // 迷宮資源 session：每區挑幾個資源點／食物／雞群拍近景（MCSLIME_CAPTURE_STAGE=labyrinth_forage），並記下該點實際放了什麼。
    private static java.util.List<com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Spot> lfShots;
    private static final int LF_STEP = 260;
    private static int lfSideFrom = Integer.MAX_VALUE;

    private static void tickStageLabyrinthForage(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
        });
        if (lfShots == null) {
            // per area: the first of each kind, so every kind of spot of every area is seen once
            lfShots = new java.util.ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (var sp : com.pryuan.mcslime.world.labyrinth.LabyrinthForage.get())
                if (seen.add(sp.zone() + ":" + sp.kind())) lfShots.add(sp);
            lfSideFrom = lfShots.size();   // then every area's fruit tree again, side on at eye level from farther off
            for (var sp : new java.util.ArrayList<>(lfShots))
                if (sp.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Kind.TREE) lfShots.add(sp);
            McSlimeMod.LOGGER.info("[LabForage] {} shots of {} spots", lfShots.size(), com.pryuan.mcslime.world.labyrinth.LabyrinthForage.get().size());
        }
        if (t < 20) return;
        int i = (t - 20) / LF_STEP, local = (t - 20) % LF_STEP;
        if (i >= lfShots.size()) {
            if (local == 0) mc.stop();
            return;
        }
        var sp = lfShots.get(i);
        boolean sideOn = i >= lfSideFrom;
        String name = String.format("lab_forage_%02d_%s_%s%s", i + 1, sp.zone().name().toLowerCase(java.util.Locale.ROOT), sp.what().split(",")[0],
                sideOn ? "_side" : "");
        if (local == 0) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "execute in mcslime:grey_labyrinth run tp @a " + sp.x() + " " + (sp.y() + 3) + " " + sp.z()));
        if (local == 120) {
            // stand off from the spot on its most open side, a little above, looking at it
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            if (lv == null) return;
            double best = -1, bx = 1, bz = 0;
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4, dx = Math.cos(a), dz = Math.sin(a);
                int run = 0;
                for (int r = 1; r <= (sideOn ? 10 : 7); r++) {
                    BlockPos p = BlockPos.containing(sp.x() + 0.5 + dx * r, sp.y() + 1.5, sp.z() + 0.5 + dz * r);
                    if (!lv.getBlockState(p).isAir() || !lv.getBlockState(p.above()).isAir()) break;
                    run = r;
                }
                if (run > best) { best = run; bx = dx; bz = dz; }
            }
            double d = Math.max(3.0, Math.min(6.0, best)) - 0.5;
            if (sideOn) {
                d = Math.max(4.0, Math.min(9.0, best)) - 0.5;
                rfrAim(server, sp.x() + 0.5 + bx * d, sp.y() + 1.6, sp.z() + 0.5 + bz * d, sp.x() + 0.5, sp.y() + 2.4, sp.z() + 0.5);
            } else
            rfrAim(server, sp.x() + 0.5 + bx * d, sp.y() + 2.6, sp.z() + 0.5 + bz * d, sp.x() + 0.5, sp.y() + 0.7, sp.z() + 0.5);
            var at = lv.getBlockState(new BlockPos(sp.x(), sp.y(), sp.z()));
            var under = lv.getBlockState(new BlockPos(sp.x(), sp.y() - 1, sp.z()));
            int hens = lv.getEntitiesOfClass(com.pryuan.mcslime.entity.chicken.SRChickenEntity.class,
                    new net.minecraft.world.phys.AABB(new BlockPos(sp.x(), sp.y(), sp.z())).inflate(6), e -> true).size();
            boolean nest = false;
            for (BlockPos q : BlockPos.betweenClosed(sp.x() - 3, sp.y() - 1, sp.z() - 3, sp.x() + 3, sp.y() + 1, sp.z() + 3))
                nest |= lv.getBlockState(q).is(com.pryuan.mcslime.registry.McSlimeBlocks.CHICKEN_NEST.get());
            McSlimeMod.LOGGER.info("[LabForage] {} at {} {} {}: {} on {}, chickens near {}, nest {}", name, sp.x(), sp.y(), sp.z(), at, under, hens, nest);
        }
        if (local == 240) grab(mc, name + ".png");
    }

    private static void tickStageLabyrinthDim(Minecraft mc, IntegratedServer server, int t) {
        logHitches(mc, server, t);
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
        });
        if (t < 20) return;
        int i = (t - 20) / 720, local = (t - 20) % 720;
        if (i >= LAB_SPOTS.length) {
            if (local == 0) mc.stop();
            return;
        }
        int x = LAB_SPOTS[i][0], z = LAB_SPOTS[i][1];
        String name = "lab_" + (i + 1) + "_" + LAB_NAMES[i];
        if (local == 0) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "execute in mcslime:grey_labyrinth run tp @a " + x + " 170 " + (z + 50) + " 180 30"));
        if (local == 300) server.execute(() -> {
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            if (lv == null) { McSlimeMod.LOGGER.info("[LabDim] {} dimension NOT loaded", name); return; }
            java.util.Map<String, Integer> census = new java.util.TreeMap<>();
            int solid = 0, cols = 0, minTop = 999, maxTop = -999;
            for (int dx = -32; dx < 32; dx += 2) for (int dz = -32; dz < 32; dz += 2) {
                cols++;
                int top = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz) - 1;
                if (top > lv.getMinY()) { minTop = Math.min(minTop, top); maxTop = Math.max(maxTop, top); }
                for (int y = lv.getMinY(); y < lv.getMaxY(); y += 2) {
                    var st = lv.getBlockState(new BlockPos(x + dx, y, z + dz));
                    if (st.isAir()) continue;
                    solid++;
                    census.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath(), 1, Integer::sum);
                }
            }
            var top6 = census.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(8).toList();
            var biome = lv.getBiome(new BlockPos(x, 80, z)).unwrapKey().map(k -> k.identifier().getPath()).orElse("?");
            McSlimeMod.LOGGER.info("[LabDim] {} biome@y80={} solidSamples={} cols={} topY {}..{} blocks {}", name, biome, solid, cols, minTop, maxTop, top6);
            // plants left hanging over air, a bottom slab, a stair or a wall top (user: GPU草的放置處不要懸空)
            int plants = 0, floating = 0;
            java.util.List<String> where = new java.util.ArrayList<>();
            BlockPos.MutableBlockPos pp = new BlockPos.MutableBlockPos(), pb = new BlockPos.MutableBlockPos();
            for (int dx = -40; dx < 40; dx++) for (int dz = -40; dz < 40; dz++) for (int y = lv.getMinY() + 1; y < lv.getMaxY(); y++) {
                var st = lv.getBlockState(pp.set(x + dx, y, z + dz));
                if (!(st.getBlock() instanceof net.minecraft.world.level.block.VegetationBlock) && !(st.getBlock() instanceof net.minecraft.world.level.block.CarpetBlock)) continue;
                if (st.getBlock() instanceof net.minecraft.world.level.block.LilyPadBlock) continue;
                if (st.hasProperty(net.minecraft.world.level.block.DoublePlantBlock.HALF) && st.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) continue;
                if (!st.getFluidState().isEmpty()) continue;
                plants++;
                pb.set(x + dx, y - 1, z + dz);
                if (lv.getBlockState(pb).isFaceSturdy(lv, pb, net.minecraft.core.Direction.UP, net.minecraft.world.level.block.SupportType.CENTER)) continue;
                floating++;
                if (where.size() < 6) where.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath() + "@" + pp.toShortString()
                        + " on " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lv.getBlockState(pb).getBlock()).getPath());
            }
            McSlimeMod.LOGGER.info("[LabFloat] {} plants={} floating={} genDropped={} e.g. {}", name, plants, floating,
                    com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.DROPPED_PLANTS.get(), where);
            int gy = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z + 14);
            labEye = new double[]{x + 0.5, Math.max(gy, 40) + 1.7, z + 14.5};
        });
        if (local == 320 && mc.player != null) McSlimeMod.LOGGER.info("[LabDim] {} client dim={} y={}", name, mc.level == null ? "-" : mc.level.dimension().identifier(), mc.player.getY());
        if (local == 480) grab(mc, name + "_high.png");
        if (local == 490 && labEye != null) setCamera(server, labEye[0], labEye[1], labEye[2], 180.0F, 2.0F);
        if (local == 700) grab(mc, name + "_eye.png");
    }

    // L2 (labyrinth spawning): stand 1 minute on a spawn anchor in each zone, log the slimes within 48 blocks by
    // species, then walk up to the biggest group and take an eye-level shot of it from the ground; then shadow pots in
    // an open, dark alcove (no glass), and one bursting. MCSLIME_CAPTURE_STAGE=labyrinth_spawn
    private static final int LS_STAY = 1200, LS_SLOT = 1500;
    private static final com.pryuan.mcslime.world.labyrinth.LabyrinthZone[] LS_ZONES = {
            com.pryuan.mcslime.world.labyrinth.LabyrinthZone.CORE, com.pryuan.mcslime.world.labyrinth.LabyrinthZone.SKY,
            com.pryuan.mcslime.world.labyrinth.LabyrinthZone.WATER, com.pryuan.mcslime.world.labyrinth.LabyrinthZone.LAVA,
            com.pryuan.mcslime.world.labyrinth.LabyrinthZone.DREAM, com.pryuan.mcslime.world.labyrinth.LabyrinthZone.TERRARIUM};
    private static final String[] LS_NAMES = {"prismacore", "impossible_sky", "waterworks", "lava_depths", "dream_land", "terrarium"};
    private static volatile BlockPos lsSpot = null;
    private static volatile double[] lsCam = null;

    private static void tickStageLabyrinthSpawn(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode creative @a");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
        });
        if (t < 20) return;
        int slot = (t - 20) / LS_SLOT, local = (t - 20) % LS_SLOT;
        // MCSLIME_L2_ONLY=6,6 re-shoots just those zones (1-based), each slot its own file, and skips the pots
        String only = System.getenv("MCSLIME_L2_ONLY");
        int[] order = only == null || only.isBlank() ? null : java.util.Arrays.stream(only.split(",")).mapToInt(v -> Integer.parseInt(v.trim()) - 1).toArray();
        int slots = order == null ? LS_ZONES.length : order.length;
        if (slot == slots && order == null) { tickShadowPotShots(mc, server, local); return; }
        if (slot >= slots) { if (local == 0 || slot > slots) mc.stop(); return; }
        int i = order == null ? slot : order[slot];
        String name = "l2_" + (i + 1) + "_" + LS_NAMES[i] + (order != null && slot > 0 ? "_" + (char) ('a' + slot) : "");
        var zone = LS_ZONES[i];
        if (local == 0) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "execute in mcslime:grey_labyrinth run tp @a " + zone.centreX() + " " + (zone.floor + 2) + " " + zone.centreZ()));
        if (local == 100) server.execute(() -> {
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            if (lv == null) return;
            // the zone's spawn anchor (L1) with the most other anchors 16-48 blocks away, so the spawner has room to
            // work; the Prismacore has none, so its floor at the centre
            lsSpot = null;
            var lay = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get();
            int best = -1;
            for (var a : lay.spawnAnchors(zone)) {
                int n = lay.spawnAnchorsNear(a.x() + 0.5, a.y(), a.z() + 0.5, 16, 48).size();
                if (n > best) { best = n; lsSpot = new BlockPos(a.x(), a.y(), a.z()); }
            }
            McSlimeMod.LOGGER.info("[L2Spawn] {} anchors in zone {}, best spot has {} in the 16-48 ring", name, lay.spawnAnchors(zone).size(), best);
            if (lsSpot == null) {
                for (int y = zone.yMin; y < zone.yMax && lsSpot == null; y++) {
                    BlockPos p = new BlockPos(zone.centreX(), y, zone.centreZ());
                    if (com.pryuan.mcslime.world.labyrinth.spawn.GroundScanPointSource.isStandable(lv, p)) lsSpot = p;
                }
            }
            ServerPlayer pl = server.getPlayerList().getPlayers().getFirst();
            pl.getAbilities().flying = false;
            pl.onUpdateAbilities();
            BlockPos sp = lsSpot != null ? lsSpot : new BlockPos(zone.centreX(), zone.floor + 1, zone.centreZ());
            pl.teleportTo(lv, sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, java.util.Set.of(), 0F, 0F, true);
            McSlimeMod.LOGGER.info("[L2Spawn] {} standing at {} (anchor={})", name, sp, lsSpot != null);
        });
        if (local == 100 + LS_STAY) server.execute(() -> {
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            ServerPlayer pl = server.getPlayerList().getPlayers().getFirst();
            java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
            var near = lv.getEntitiesOfClass(BaseSlimeEntity.class, pl.getBoundingBox().inflate(48), b -> b.distanceTo(pl) <= 48);
            int unstable = 0;
            for (BaseSlimeEntity b : near) {
                counts.merge(b.getSpecies().getId() + "@" + lv.getBiome(b.blockPosition()).unwrapKey().map(k -> k.identifier().getPath().replace("labyrinth_", "")).orElse("?")
                        + "/" + com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnTable.SubZone.at(b.getBlockX(), b.getBlockZ()), 1, Integer::sum);
                if (com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner.isUnstable(b)) unstable++;
            }
            McSlimeMod.LOGGER.info("[L2Spawn] {} after 60 s: {} slimes within 48 {} unstable={} night={}", name, near.size(), counts, unstable,
                    com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner.isNight(lv));
            java.util.Map<String, Integer> why = new java.util.TreeMap<>();
            var ws = com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner.pointSource();
            for (var pt : ws.candidates(lv, pl, lv.getRandom())) {
                String r = com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner.rejectReason(lv, pl, pt);
                why.merge(r == null ? "ok" : r, 1, Integer::sum);
            }
            McSlimeMod.LOGGER.info("[L2Spawn] {} candidate points now: {} last failure '{}'", name, why,
                    com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner.lastFailure);
            lsCam = groupShot(lv, pl, near);
            McSlimeMod.LOGGER.info("[L2Spawn] {} camera {}", name, lsCam == null ? "none" : java.util.Arrays.toString(lsCam));
        });
        if (local == 110 + LS_STAY) {
            double[] c = lsCam;
            if (c != null) setCamera(server, c[0], c[1], c[2], (float) c[3], (float) c[4]);
            else if (lsSpot != null) setCamera(server, lsSpot.getX() + 0.5, lsSpot.getY(), lsSpot.getZ() + 0.5, 180F, 5F);
        }
        if (local == 180 + LS_STAY) grab(mc, name + ".png");
    }

    /**
     * An eye-level camera {x, feetY, z, yaw, pitch} on the ground 4-7 blocks from the biggest group of slimes, with a
     * clear line of sight to it; the group is frozen (NoAI) so it holds still for the shot. Null if no group can be seen.
     */
    private static double[] groupShot(ServerLevel lv, ServerPlayer pl, java.util.List<BaseSlimeEntity> near) {
        BaseSlimeEntity hub = null;
        java.util.List<BaseSlimeEntity> group = java.util.List.of();
        for (BaseSlimeEntity b : near) {
            var g = near.stream().filter(o -> o.distanceTo(b) <= 6).toList();
            if (g.size() > group.size()) { group = g; hub = b; }
        }
        if (hub == null) return null;
        double mx = 0, my = 0, mz = 0;
        for (BaseSlimeEntity b : group) { mx += b.getX(); my += b.getY(); mz += b.getZ(); b.setNoAi(true); b.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); }
        mx /= group.size(); my /= group.size(); mz /= group.size();
        net.minecraft.world.phys.Vec3 target = new net.minecraft.world.phys.Vec3(mx, my + 0.5, mz);
        for (double dist : new double[]{5, 6, 4, 7}) {
            for (int k = 0; k < 16; k++) {
                double a = Math.atan2(pl.getZ() - mz, pl.getX() - mx) + k * Math.PI / 8;   // start from the player's side
                int bx = (int) Math.floor(mx + Math.cos(a) * dist), bz = (int) Math.floor(mz + Math.sin(a) * dist);
                for (int dy = 0; dy <= 4; dy++) for (int sgn : new int[]{1, -1}) {
                    BlockPos feet = new BlockPos(bx, (int) Math.floor(my) + dy * sgn, bz);
                    if (!com.pryuan.mcslime.world.labyrinth.spawn.GroundScanPointSource.isStandable(lv, feet)) continue;
                    net.minecraft.world.phys.Vec3 eye = new net.minecraft.world.phys.Vec3(bx + 0.5, feet.getY() + 1.62, bz + 0.5);
                    var hit = lv.clip(new net.minecraft.world.level.ClipContext(eye, target, net.minecraft.world.level.ClipContext.Block.VISUAL,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, pl));
                    if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
                    double dx = mx - eye.x, dz = mz - eye.z;
                    float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                    float pitch = (float) Math.toDegrees(Math.atan2(eye.y - target.y, Math.hypot(dx, dz)));
                    return new double[]{eye.x, feet.getY(), eye.z, yaw, pitch};
                }
            }
        }
        return null;
    }

    private static void tickShadowPotShots(Minecraft mc, IntegratedServer server, int local) {
        // an open alcove in Lava Depths (dark, no glass): cleared 11x6x11, brick floor and back wall, one lantern
        var zone = com.pryuan.mcslime.world.labyrinth.LabyrinthZone.LAVA;
        BlockPos base = new BlockPos(zone.centreX(), zone.yMax - 12, zone.centreZ());
        if (local == 0) server.execute(() -> {
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            for (BaseSlimeEntity b : lv.getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(base).inflate(40))) b.discard();
            var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            var brick = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState();
            for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
                lv.setBlockAndUpdate(base.offset(dx, -1, dz), brick);
                for (int dy = 0; dy <= 5; dy++) lv.setBlockAndUpdate(base.offset(dx, dy, dz), dz == 5 ? brick : air);
            }
            for (int k = 0; k < 3; k++) lv.setBlockAndUpdate(base.offset(k * 2 - 2, 0, 3), com.pryuan.mcslime.registry.McSlimeBlocks.SHADOW_POT.get().defaultBlockState());
            lv.setBlockAndUpdate(base.offset(4, 0, 4), net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState());
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 18000");
        });
        // close-up: eye level, 2 blocks in front of the middle pot
        if (local == 20) setCamera(server, base.getX() + 0.5, base.getY() - 0.4, base.getZ() + 1.2, 0F, 18F);
        if (local == 100) grab(mc, "l2_shadow_pot_close.png");
        if (local == 110) setCamera(server, base.getX() + 3.5, base.getY(), base.getZ() + 0.5, 45F, 15F);
        if (local == 180) grab(mc, "l2_shadow_pot_angle.png");
        if (local == 190) setCamera(server, base.getX() + 0.5, base.getY(), base.getZ() - 2.5, 0F, 10F);
        if (local == 200) server.execute(() -> {
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            BlockPos p = base.offset(0, 0, 3);
            int n = com.pryuan.mcslime.block.ShadowPotBlock.release(lv, p, null);
            lv.destroyBlock(p, false);
            McSlimeMod.LOGGER.info("[L2Spawn] shadow_pot released {} Shadows", n);
        });
        if (local == 206) grab(mc, "l2_shadow_pot_burst.png");
        if (local == 300) mc.stop();
    }

    // ---- terrain session: SR2 architecture kit samples, MCSLIME_CAPTURE_STAGE=archkit_samples
    // {x, yAboveGround, z, yaw, pitch}; MCSLIME_ARCH_SHOTS=1,5,... picks a subset.
    private static final double[][] AKIT_SHOTS = {
            {2048.5, 12, 2062.5, 145, 16}, {2030.5, 3, 2059.5, 180, -2}, {2033.5, 7, 2032.5, 163, -4}, {2030.5, 30, 2053.5, 180, 60},
            {2090.5, -3, 2068.5, 180, -4}, {2112.5, 10, 2060.5, 132, 18}, {2074.5, 4.6, 2040.5, -90, 5}, {2084.5, -7, 2053.5, 180, -22},
            {2145.5, 4, 2011.5, 0, -8}, {2145.5, 3, 2030.5, 0, -35}, {2141.5, 5, 2027.5, -90, 5}, {2172.5, 15, 2003.5, 45, 12},
            {2222.5, 10, 2066.5, 140, 9}, {2200.5, 3, 2064.5, 180, 3}, {2203.5, 3, 2048.5, 152, -12}, {2200.5, 2, 2046.5, 180, -55},
            {2030.5, 8, 2035.5, 180, 0}};
    private static final String[] AKIT_NAMES = {"portal_overview", "portal_front", "portal_gate_close", "portal_top",
            "bridge_side", "bridge_oblique", "bridge_deck", "bridge_under_arch",
            "arcade_entrance", "arcade_ribs", "arcade_wall_layers", "arcade_exterior",
            "ecodome_outside", "ecodome_entrance", "ecodome_inside", "ecodome_ribs", "portal_gate_straight"};
    private static volatile int archReadyTick = -1;

    private static void tickStageArchkit(Minecraft mc, IntegratedServer server, int t) {
        int G = com.pryuan.mcslime.world.archkit.ArchSamples.G;
        // the test ground sits far offshore: keep the route A sea-fog barrier off so the samples read clearly
        com.pryuan.mcslime.world.archipelago.SeaFog.clientEnabled = false;
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
        });
        if (t == 10) setCamera(server, 2110.5, G + 40, 2040.5, 0, 60);
        if (t == 80) server.execute(() -> {
            long t0 = System.currentTimeMillis();
            com.pryuan.mcslime.world.archkit.ArchSamples.build(server.overworld());
            McSlimeMod.LOGGER.info("[Arch] samples built in {} ms", System.currentTimeMillis() - t0);
            archReadyTick = -2;
        });
        if (archReadyTick == -2) archReadyTick = t;
        if (archReadyTick < 0 || t < archReadyTick + 100) return;
        String sel = System.getenv("MCSLIME_ARCH_SHOTS");
        java.util.List<Integer> order = new java.util.ArrayList<>();
        if (sel == null || sel.isBlank()) for (int k = 0; k < AKIT_SHOTS.length; k++) order.add(k);
        else for (String part : sel.split(",")) order.add(Integer.parseInt(part.trim()) - 1);
        final int step = 200;
        int n = (t - archReadyTick - 100) / step, local = (t - archReadyTick - 100) % step;
        if (n >= order.size()) {
            if (local == 0) mc.stop();
            return;
        }
        int i = order.get(n);
        double[] c = AKIT_SHOTS[i];
        if (local == 0) setCamera(server, c[0], G + c[1], c[2], (float) c[3], (float) c[4]);
        if (local == 150) setCamera(server, c[0], G + c[1], c[2], (float) c[3], (float) c[4]);
        if (local == 190) grab(mc, "archkit_" + String.format("%02d", i + 1) + "_" + AKIT_NAMES[i] + ".png");
    }

    // ---- terrain session: arch kit in real worldgen, MCSLIME_CAPTURE_STAGE=archkit_world
    // Plans the overworld ruin sites around each zone, picks one of each kind, then tours the labyrinth's kit parts.
    // Each shot: {labyrinth 0/1, x, y, z, yaw, pitch}; MCSLIME_ARCH_SHOTS=1,5,... picks a subset.
    private static final java.util.List<double[]> AW_SHOTS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final java.util.List<String> AW_NAMES = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static volatile int awReadyTick = -1;
    private static final int AW_STEP = 420;

    private static volatile boolean awSkylineLog;

    /** An overworld shot at a set time of day (the tour sets it as it moves there). */
    /**
     * An eye-level viewpoint {x, y, z, lookX, lookY, lookZ} on one of 16 directions around a skyline piece, 12-20
     * blocks clear of its box: level ground (within 4 of the piece's foot) and no terrain over the sight line.
     */
    private static double[] awFindView(com.pryuan.mcslime.world.terrain.IceSculpture w) {
        int B = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.BASE_Y;
        double cx = (w.minX + w.maxX) / 2.0, cz = (w.minZ + w.maxZ) / 2.0;
        double r0 = Math.max(w.maxX - w.minX, w.maxZ - w.minZ) / 2.0;
        int foot = B + w.minY;
        for (double extra : new double[]{12, 16, 20}) {
            for (int k = 0; k < 16; k++) {
                double a = k * Math.PI / 8 + 0.3;
                double x = cx + Math.cos(a) * (r0 + extra), z = cz + Math.sin(a) * (r0 + extra);
                int g = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.kitGround((int) Math.floor(x), (int) Math.floor(z));
                if (g == Integer.MIN_VALUE || Math.abs(g - foot) > 4) continue;
                double eye = g + 1.62, ty = foot + 4;
                boolean clear = true;
                for (int t = 1; t < 20 && clear; t++) {
                    double f = t / 20.0, sx = x + (cx - x) * f, sz = z + (cz - z) * f;
                    if (sx > w.minX - 1 && sx < w.maxX + 1 && sz > w.minZ - 1 && sz < w.maxZ + 1) break;   // reached the piece
                    int sg = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.kitGround((int) Math.floor(sx), (int) Math.floor(sz));
                    if (sg != Integer.MIN_VALUE && sg + 1 > eye + (ty - eye) * f) clear = false;
                }
                if (clear) return new double[]{Math.floor(x) + 0.5, eye, Math.floor(z) + 0.5, cx, ty, cz};
            }
        }
        return null;
    }

    private static void awShotAt(String name, int time, double fx, double fy, double fz, double tx, double ty, double tz) {
        awShot(name, 0, fx, fy, fz, tx, ty, tz);
        double[] c = AW_SHOTS.remove(AW_SHOTS.size() - 1);
        AW_SHOTS.add(new double[]{c[0], c[1], c[2], c[3], c[4], c[5], time});
    }

    private static void awShot(String name, int lab, double fx, double fy, double fz, double tx, double ty, double tz) {
        if (lab == 0) {
            // keep overworld cameras out of the hills: at least 4 above the terrain under them
            int g = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.kitGround((int) Math.floor(fx), (int) Math.floor(fz));
            if (g != Integer.MIN_VALUE && fy < g + 4) fy = g + 4;
        }
        double dx = tx - fx, dy = ty - fy, dz = tz - fz;
        double yaw = Math.toDegrees(Math.atan2(-dx, dz)), pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        AW_SHOTS.add(new double[]{lab, fx, fy, fz, yaw, pitch});
        AW_NAMES.add(name);
    }

    private static void planArchkitWorld(IntegratedServer server) {
        long seed = server.overworld().getSeed(), t0 = System.currentTimeMillis();
        // ---- Powderfall's glacier skyline only (MCSLIME_AW_SKYLINE=1): A night from the basin, B wide from a mid
        // terrace, C first person on the ice path, D the aurora bridge day -> night -> day (FPS / MSPT logged)
        if ("1".equals(System.getenv("MCSLIME_AW_SKYLINE"))) {
            var sky = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.glacierSkyline();
            java.util.function.Function<String, com.pryuan.mcslime.world.terrain.IceSculpture> find = nm ->
                    sky.stream().filter(q -> q.name().equals(nm)).findFirst().orElse(null);
            final int B = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.BASE_Y;
            var wave = find.apply("wave_arch");
            var fang = find.apply("fang");
            if (wave != null) {
                double wx = (wave.minX + wave.maxX) / 2.0, wz = (wave.minZ + wave.maxZ) / 2.0;
                // above the basin's treetops: ground there + 28
                int ag = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.kitGround((int) wx + 120, (int) wz + 30);
                double ay = Math.max(72, ag == Integer.MIN_VALUE ? 72 : ag + 28);
                awShotAt("A_wave_arch_night", 18000, wx + 120, ay, wz + 30, wx, B + 95, wz);
                awShotAt("A_wave_arch_day", 6000, wx + 120, ay, wz + 30, wx, B + 95, wz);
                awShotAt("A_wave_arch_under", 18000, wx + 70, 92, wz + 22, wx + 30, B + 90, wz);
            }
            if (fang != null) {
                double fx = (fang.minX + fang.maxX) / 2.0, fz = (fang.minZ + fang.maxZ) / 2.0;
                int fg = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.kitGround((int) fx - 150, (int) fz - 10);
                double fy = Math.max(100, fg == Integer.MIN_VALUE ? 100 : fg + 28);
                awShotAt("A_fang_rib_night", 18000, fx - 150, fy, fz - 10, fx, B + 80, fz);
                awShotAt("A_fang_rib_day", 6000, fx - 150, fy, fz - 10, fx, B + 80, fz);
            }
            if (wave != null) {   // the wave over the basin at dusk, from above the basin's middle (the fang is ~550
                // blocks east, beyond a 16-chunk render distance from any spot that also sees the wave)
                double wx = (wave.minX + wave.maxX) / 2.0, wz = (wave.minZ + wave.maxZ) / 2.0;
                awShotAt("A_basin_wave_dusk", 13200, wx + 170, 130, wz + 60, wx, B + 70, wz);
            }
            java.util.List<com.pryuan.mcslime.world.terrain.IceSculpture> peaks = sky.stream().filter(q -> q.name().startsWith("peak_")).toList();
            java.util.List<com.pryuan.mcslime.world.terrain.IceSculpture> walls = sky.stream().filter(q -> q.name().startsWith("wall_")).toList();
            if (!peaks.isEmpty()) {
                double px = 0, pz = 0;
                for (var q : peaks) { px += (q.minX + q.maxX) / 2.0 / peaks.size(); pz += (q.minZ + q.maxZ) / 2.0 / peaks.size(); }
                double span = 0;
                for (var q : peaks) span = Math.max(span, Math.abs((q.minX + q.maxX) / 2.0 - px) + (q.maxX - q.minX) / 2.0);
                double back = Math.min(170, Math.max(120, span * 1.1));   // both peaks inside 16 chunks
                awShotAt("B_terrace_twin_peaks_night", 18000, px, 160, pz + back, px, B + 75, pz);
                awShotAt("B_terrace_twin_peaks_day", 6000, px, 160, pz + back, px, B + 75, pz);
            }
            // C: first person beside a retaining wall, then two of the stepped path blocks, each from a spot found
            // around it with level ground and a clear line of sight
            java.util.List<com.pryuan.mcslime.world.terrain.IceSculpture> cTargets = new java.util.ArrayList<>();
            walls.stream().findFirst().ifPresent(cTargets::add);
            sky.stream().filter(q -> q.name().startsWith("block_") && q.maxX - q.minX >= 10)
                    .sorted(java.util.Comparator.comparingDouble(q -> Math.hypot((q.minX + q.maxX) / 2.0, (q.minZ + q.maxZ) / 2.0 + 1450)))
                    .limit(4).forEach(cTargets::add);
            int c = 0;
            for (var w : cTargets) {
                if (c >= 3) break;
                double[] v = awFindView(w);
                if (v == null) continue;
                awShotAt("C_path_blocks_" + (++c), 6000, v[0], v[1], v[2], v[3], v[4], v[5]);
                if (c == 1) {
                    awShotAt("C_path_blocks_1_night", 18000, v[0], v[1], v[2], v[3], v[4] - 2, v[5]);
                    if (w.glows().size() > 3) {   // straight at the seam along the wall's foot, close up
                        int[] gl = w.glows().get(w.glows().size() - 3);
                        int gy = B + gl[1];
                        awShotAt("C_aurora_seam_night", 18000, gl[0] + 6.5, gy + 4, gl[2] + 6.5, gl[0] + 0.5, gy, gl[2] + 0.5);
                    }
                }
            }
            // D: beside the southern aurora bridge (same spot as route_a_m2 07), facing west
            awShotAt("D1_bridge_day", 6000, 22.5, 101, -1592.5, 8.5, 96, -1606.5);
            awShotAt("D2_bridge_night", 18000, 22.5, 101, -1592.5, 8.5, 96, -1606.5);
            awShotAt("D3_bridge_day_again", 6000, 22.5, 101, -1592.5, 8.5, 96, -1606.5);
            awShotAt("D4_bridge_night_along", 18000, 20.5, 92, -1545.5, 8.5, 104, -1610.5);
            awSkylineLog = true;
            McSlimeMod.LOGGER.info("[AW] planned {} skyline shots: {}", AW_SHOTS.size(), sky.stream().map(q -> q.name() + "@" + q.minX + "," + q.minZ).toList());
            return;
        }
        // ---- overworld ruins: search each zone for the kinds we want to see
        int[][] centres = {{-280, -280}, {0, 0}, {-700, -500}, {-1100, -800}, {900, 900}, {0, -1500}};
        String[] zoneNames = {"rf_highland", "rf", "ember", "ember2", "starlight", "powderfall"};
        var rfKit = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.rainbow();
        double[] rb = rfKit == null ? null : rfKit.ruinBridgeSite();
        if (rb != null) {
            StringBuilder sb = new StringBuilder();
            for (int u = -20; u <= 20; u += 4)
                sb.append(u).append(':').append(com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.kitGround(
                        (int) Math.floor(rb[0] + rb[2] * u), (int) Math.floor(rb[1] + rb[3] * u))).append(' ');
            McSlimeMod.LOGGER.info("[AW] ravine bridge site {} {} across {} {} grounds {}", (int) rb[0], (int) rb[1], rb[2], rb[3], sb);
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int zi = 0; zi < centres.length; zi++) {
            var sites = com.pryuan.mcslime.world.archkit.ArchRuins.sitesAround(seed, centres[zi][0], centres[zi][1], 3);
            McSlimeMod.LOGGER.info("[AW] zone {} planned {} sites ({} ms so far)", zoneNames[zi], sites.size(), System.currentTimeMillis() - t0);
            for (var site : sites) {
                McSlimeMod.LOGGER.info("[AW]   {} {} at {} {} {} facing {}", site.kind(), site.palette().name(), site.x(), site.y(), site.z(), site.front());
                String key = zoneNames[zi] + ":" + site.kind();
                if (site.kind() == com.pryuan.mcslime.world.archkit.ArchRuins.Kind.BRIDGE) key = "bridge";
                if (!seen.add(key)) continue;
                var fr = site.front();
                var side = fr.getClockWise();
                double cx = site.x() + 0.5, cy = site.y(), cz = site.z() + 0.5;
                String nm = "ow_" + zoneNames[zi] + "_" + site.kind().name().toLowerCase(java.util.Locale.ROOT);
                switch (site.kind()) {
                    case BRIDGE -> {
                        awShot("ow_bridge_side", 0, cx + fr.getStepX() * 34, cy - 3, cz + fr.getStepZ() * 34, cx, cy - 3, cz);
                        awShot("ow_bridge_oblique", 0, cx + fr.getStepX() * 26 + side.getStepX() * 22, cy + 10, cz + fr.getStepZ() * 26 + side.getStepZ() * 22, cx, cy, cz);
                    }
                    case SEAT -> {
                        awShot(nm, 0, cx + fr.getStepX() * 32 + side.getStepX() * 12, cy + 14, cz + fr.getStepZ() * 32 + side.getStepZ() * 12, cx, cy + 2, cz);
                        awShot(nm + "_gate", 0, cx + fr.getStepX() * 6, cy + 4, cz + fr.getStepZ() * 6, cx - fr.getStepX() * 18, cy + 7, cz - fr.getStepZ() * 18);
                    }
                    default -> awShot(nm, 0, cx + fr.getStepX() * 22 + side.getStepX() * 10, cy + 9, cz + fr.getStepZ() * 22 + side.getStepZ() * 10, cx, cy + 5, cz);
                }
            }
        }
        // ---- labyrinth parts (MCSLIME_AW_OVERWORLD_ONLY=1 skips them)
        if ("1".equals(System.getenv("MCSLIME_AW_OVERWORLD_ONLY"))) {
            McSlimeMod.LOGGER.info("[AW] planned {} shots in {} ms", AW_SHOTS.size(), System.currentTimeMillis() - t0);
            return;
        }
        for (var g : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().bridgeGates()) {
            int fx = -g.front().dx, fz = -g.front().dz;   // along the bridge, away from the gate's front
            awShot("lab_sky_gate_front", 1, g.x() - fx * 15 + 2.5 * fz, g.y() + 3.6, g.z() - fz * 15 + 2.5 * fx, g.x() + fx * 2 + 0.5, g.y() + 6, g.z() + fz * 2 + 0.5);
            awShot("lab_sky_gate_side", 1, g.x() + fx * 2 + 26 * fz + 0.5, g.y() + 5, g.z() + fz * 2 + 26 * fx + 0.5, g.x() + fx * 2 + 0.5, g.y() + 3, g.z() + fz * 2 + 0.5);
            break;
        }
        for (int[] fr : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().fragments()) {
            if (fr.length > 4 && fr[4] == 1) continue;
            awShot("lab_fragment_pillar", 1, fr[0] + 14.5, fr[1] + 8, fr[2] + 14.5, fr[0] + 0.5, fr[1] + 5, fr[2] + 0.5);
            break;
        }
        McSlimeMod.LOGGER.info("[AW] planned {} shots in {} ms", AW_SHOTS.size(), System.currentTimeMillis() - t0);
    }

    private static void tickStageArchkitWorld(Minecraft mc, IntegratedServer server, int t) {
        com.pryuan.mcslime.world.archipelago.SeaFog.clientEnabled = false;
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
        });
        if (t == 30) server.execute(() -> {
            planArchkitWorld(server);
            awReadyTick = -2;
        });
        if (awReadyTick == -2) awReadyTick = t;
        if (awReadyTick < 0 || t < awReadyTick + 20) return;
        String sel = System.getenv("MCSLIME_ARCH_SHOTS");
        java.util.List<Integer> order = new java.util.ArrayList<>();
        if (sel == null || sel.isBlank()) for (int k = 0; k < AW_SHOTS.size(); k++) order.add(k);
        else for (String part : sel.split(",")) order.add(Integer.parseInt(part.trim()) - 1);
        int n = (t - awReadyTick - 20) / AW_STEP, local = (t - awReadyTick - 20) % AW_STEP;
        if (n >= order.size()) {
            if (local == 0) mc.stop();
            return;
        }
        final int i = order.get(n);
        if (i < 0 || i >= AW_SHOTS.size()) return;
        double[] c = AW_SHOTS.get(i);
        String dim = c[0] == 1 ? "mcslime:grey_labyrinth" : "minecraft:overworld";
        String name = "archkit_world_" + String.format("%02d", i + 1) + "_" + AW_NAMES.get(i);
        if (local == 0) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                String.format(java.util.Locale.ROOT, "execute in %s run tp @a %.1f %.1f %.1f %.1f %.1f", dim, c[1], c[2], c[3], c[4], c[5])));
        if (c.length > 6 && local == 300) server.execute(() -> server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), "time set " + (int) c[6]));
        if (awSkylineLog) {
            logHitches(mc, server, t);
            if (local >= 300 && local <= 400 && local % 10 == 0)
                McSlimeMod.LOGGER.info("[AuroraD] {} local={} fps={} mspt={}", AW_NAMES.get(i), local, mc.getFps(), server.getAverageTickTimeNanos() / 1_000_000.0);
        }
        if (local == 340) setCamera(server, c[1], c[2], c[3], (float) c[4], (float) c[5]);
        if (local == 400) grab(mc, name + ".png");
    }

    // ---- terrain session: route A M4 Grey Labyrinth rebuild, MCSLIME_CAPTURE_STAGE=route_a_m4
    // {x, y, z, yaw, pitch} inside mcslime:grey_labyrinth; MCSLIME_M4_SHOTS=1,5,... picks a subset.
    private static final double[][] M4_SHOTS = {
            {8.5, 72, 29.5, 180, 18}, {20.5, 63.6, 8.5, -90, 6}, {62.5, 92, 62.5, 135, 20},
            {16.5, 84, 170.5, 175, 4}, {-80.5, 90, 10.5, 136, 18}, {-115.5, 73.6, -20.5, 180, 8},
            {-269.5, 78, 8.5, 90, 8}, {-215.5, 73.6, 8.5, 90, 0}, {8.5, 86, 263.5, 0, 12},
            {270.5, 95, 8.5, -90, 5}, {8.5, 88, -257.5, 180, 0}, {50.5, 120, -229.5, 135, 22},
            {-30.5, 81.6, 288.5, -90, 5}, {296.5, 89.6, 30.5, 0, 5},
            {-250.5, 100, 60.5, 144, 17}};
    private static final String[] M4_NAMES = {"core_hall", "core_niche_violet", "core_exterior", "sky_bridge", "sky_island",
            "sky_beam_room", "lava_hub", "lava_gallery", "waterworks_hub", "dream_hub", "terrarium_inside", "terrarium_outside",
            "waterworks_gate_vault", "dream_sundial_vault", "lava_hub_exterior"};
    private static final int M4_STEP = 380;
    // Grey Labyrinth L1 skeleton, MCSLIME_CAPTURE_STAGE=labyrinth_l1 (same driver; MCSLIME_M4_SHOTS picks a subset)
    private static final double[][] L1_SHOTS = {
            {300.5, 75, 243.5, 180, 12}, {-139.5, 83, 453.5, 180, 12}, {300.5, 74, 150.5, 180, 4}, {-139.5, 81, 380.5, 180, 4},
            {312.5, 68, 32.5, 135, 15}, {-124.5, 82, 281.5, 135, 16}, {100.5, 86, 20.5, -90, 6}, {45.5, 112, 65.5, 135, 30},
            {0.5, 104, -24.5, 180, 24}, {0.5, 64, -200.5, 180, 10}, {-195.5, 118, 55.5, 135, 26}, {-255.5, 128, -185.5, 135, 26},
            {-345.5, 122, 75.5, 135, 26}, {150.5, 85, -68.5, 180, 10}, {245.5, 118, -150.5, 135, 26}, {205.5, 91, -190.5, 90, 6},
            {-139.5, 101, 75.5, 0, 10}, {0.5, 120, -150.5, 180, 30},
            {306.5, 66, 26.5, 135, 38}, {-133.5, 80, 455.5, 51, 29}, {28.5, 90, 24.5, 135, -4},
            // arrival caves (22-27): from the arrival point toward the mouth, mid-cave, the half-buried arch
            {300.5, 72, 241.5, 180, 4}, {305.5, 73, 230.5, 140, 8}, {300.5, 72, 216.5, 180, -10},
            {-139.5, 80, 451.5, 180, 4}, {-134.5, 81, 440.5, 140, 8}, {-139.5, 80, 426.5, 180, -10},
            // Lava Depths caves (28-32): tunnel into the great cave, the cave, the lava river and bridge, the statue
            // door and statues, the exit to the Impossible Sky seen from bridge 3 (28 is 1 west and 2 forward of where it
            // was: #114's step blocked its right)
            {299.5, 64, 44.5, -177, 4}, {318.5, 69, 38.5, 135, 18}, {311.5, 63, 21.5, 120, 14},
            {297.5, 63, 31.5, 70, 6}, {140.5, 84, 23.5, -100, 4}};
    private static final String[] L1_NAMES = {"lava_entry_cave", "water_entry_cave", "lava_corridor", "water_corridor",
            "lava_hub", "water_hub", "sky_bridge_east", "sky_plaza", "core_approach", "core_hall", "dream_central", "dream_north",
            "dream_west", "four_pipe_building", "terrarium_outside", "terrarium_inside", "dream_waterworks_shortcut", "core_exterior",
            "veg_lava_flame_grass", "veg_water_coral_lily", "veg_sky_cypress",
            "cave_lava_arrival", "cave_lava_middle", "cave_lava_arch", "cave_water_arrival", "cave_water_middle", "cave_water_arch",
            "lava_depths_entry", "lava_depths_great_cave", "lava_depths_river_bridge", "lava_depths_statue_door", "lava_depths_sky_exit"};

    /** A camera at (x, y, z) looking at (tx, ty, tz): {x, y, z, yaw, pitch}. */
    /** The direction (unit x, z) within 90 degrees of {@code want} with the longest clear view at eye height (cap 24). */
    private static double[] clearLook(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Sampler s, double ex, double ey, double ez, double want) {
        double best = want; int bestD = -1;
        for (int k = 0; k <= 8; k++) {
            double a = want + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * Math.PI / 8;
            int d = 0;
            while (d < 24) {
                double x = ex + Math.cos(a) * (d + 0.5), z = ez + Math.sin(a) * (d + 0.5);
                var m = s.at((int) Math.floor(x), (int) Math.floor(ey), (int) Math.floor(z));
                var m2 = s.at((int) Math.floor(x), (int) Math.floor(ey + 0.6), (int) Math.floor(z));   // a canopy at the lens's top
                if (m != null && !m.passable() || m2 != null && !m2.passable()) break;
                d++;
            }
            if (d > bestD + (k == 0 ? 0 : 3)) { bestD = d; best = a; }   // the intended look unless another sees much further
            if (k == 0 && d >= 14) break;
        }
        return new double[]{Math.cos(best), Math.sin(best)};
    }

    private static double[] lookAt(double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        return new double[]{x, y, z, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
    }

    private static double[][] l1Shots;
    private static String[] l1Names;

    /**
     * L6, the Impossible Sky (MCSLIME_CAPTURE_STAGE=labyrinth_l1 with MCSLIME_L6_SHOTS=1; MCSLIME_M4_SHOTS picks a
     * subset): fixed cameras, so the same shots serve before and after: two high views over the whole zone, the Twin
     * Gordo's island and its dais, the statue avenue on bridge 7, a white tower, the sun-and-moon Shadow door, the
     * Grey Labyrinth Portal's landing and the plaza seen from the Twin island.
     */
    private static void l6Shots() {
        l1Shots = new double[][]{
                lookAt(135.5, 150, 135.5, 10, 85, 10), lookAt(-115.5, 140, 135.5, 10, 85, 0),
                lookAt(110.5, 98, 100.5, 88.5, 83, 70.5), lookAt(88.5, 86, 57.5, 88.5, 82, 70.5),
                lookAt(22.5, 96, -26.5, -2, 81, -66), lookAt(20.5, 92, -8.5, 48.5, 96, -42.5),
                lookAt(-55.5, 95, 18.5, -55.5, 99, -3), lookAt(-3.5, 90, 96.5, -21, 81, 108.5),
                lookAt(88.5, 95, 64.5, 0.5, 85, 20.5), lookAt(1.5, 84, -97.5, 17.5, 84, -101.5),
                lookAt(-10.5, 85, 80.5, 7.5, 84, 76.5), lookAt(-84.5, 97, 18.5, -87.5, 97, 37.5),
                lookAt(3.5, 83.6, -33.5, -6.5, 82.6, -37.5)};
        l1Names = new String[]{"l6_overview_se", "l6_overview_sw", "l6_twin_island", "l6_twin_gordo", "l6_statue_avenue",
                "l6_white_tower", "l6_sundial_gate", "l6_portal_landing", "l6_plaza_from_twin",
                "l6_shadow_door_east", "l6_shadow_door_south", "l6_shadow_door_west", "l6_statue_twin"};
        // round 2: each Sky Shadow door straight on from its approach, and the Twin statue beside a villager (a
        // person's height) standing on its balcony
        var lay = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get();
        java.util.List<double[]> shots = new java.util.ArrayList<>(java.util.Arrays.asList(l1Shots));
        java.util.List<String> names = new java.util.ArrayList<>(java.util.Arrays.asList(l1Names));
        String[] ids = {com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SKY_SUNDIAL, com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SKY_SUNDIAL_EAST,
                com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SKY_SUNDIAL_SOUTH, com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SKY_SUNDIAL_WEST};
        int[][] approach = {{0, 1}, {-1, 0}, {-1, 0}, {0, -1}};   // the side each door is walked up to from
        String[] doorNames = {"l6_door_front_sun", "l6_door_front_east", "l6_door_front_south", "l6_door_front_west"};
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            var cells = lay.mechs().stream().filter(m -> m.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.SUNDIAL_DOOR && m.id().equals(id)).toList();
            if (cells.isEmpty()) continue;
            double cx = cells.stream().mapToInt(m -> m.x()).average().orElse(0) + 0.5, cz = cells.stream().mapToInt(m -> m.z()).average().orElse(0) + 0.5;
            int y0 = cells.stream().mapToInt(m -> m.y()).min().orElse(0);
            shots.add(lookAt(cx + approach[i][0] * 11, y0 + 1.6, cz + approach[i][1] * 11, cx, y0 + 2.6, cz));
            names.add(doorNames[i]);
        }
        var statue = lay.mechs().stream().filter(m -> m.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.PLORT_STATUE
                && m.id().isEmpty() && m.data().startsWith("twin|")).findFirst().orElse(null);
        if (statue != null) {
            int fx = statue.facing().dx, fz = statue.facing().dz, px = -fz, pz = fx;
            int vx = statue.x() + 2 * fx + px, vy = statue.y() - 1, vz = statue.z() + 2 * fz + pz;
            shots.add(lookAt(statue.x() + 0.5 + 8 * fx + 5 * px, statue.y() + 1.0, statue.z() + 0.5 + 8 * fz + 5 * pz,
                    statue.x() + 0.5 + fx, statue.y() + 0.6, statue.z() + 0.5 + fz));
            names.add("l6_statue_scale");
            var server = net.minecraft.client.Minecraft.getInstance().getSingleplayerServer();
            if (server != null) server.execute(() -> {
                var cmd = server.getCommands();
                var src = server.createCommandSourceStack().withSuppressedOutput();
                String in = "execute in mcslime:grey_labyrinth run ";
                cmd.performPrefixedCommand(src, in + "forceload add " + vx + " " + vz);
                cmd.performPrefixedCommand(src, in + "summon minecraft:villager " + (vx + 0.5) + " " + vy + " " + (vz + 0.5)
                        + " {NoAI:1b,Silent:1b,Invulnerable:1b,PersistenceRequired:1b}");
            });
        }
        // round 3 (LOOK_SPEC 0): the ring wall from inside, an arched opening over a bridge, a tower and the whole ring
        shots.add(lookAt(10.5, 92, -70.5, -10, 100, -116));
        names.add("l6_wall_inner_north");
        shots.add(lookAt(-3.5, 83.6, -98.5, -3.5, 85, -116));
        names.add("l6_wall_opening_north");
        shots.add(lookAt(118.5, 96, 30.5, 162, 102, 10));
        names.add("l6_wall_east");
        shots.add(lookAt(-98.5, 98, -88.5, -126, 112, -116));
        names.add("l6_wall_corner_tower");
        shots.add(lookAt(10.5, 185, 128.5, 10, 85, -20));   // from inside the Sky, so its own light-blue sky
        names.add("l6_wall_ring");
        // round 4 (NIGHT_PLAN A): the cloud sea's pillars like SR2 #23/#24, a bridge between its low walls, the distant
        // arcades over the ring wall to the south and the north, and a Shadow door's forecourt with its arched windows
        shots.add(lookAt(140.5, 100, 130.5, 60, 62, 50));
        names.add("l6_cloud_sea_pillars");
        shots.add(lookAt(30.5, 82.2, 22.5, 70, 81.5, 21));
        names.add("l6_path_walls");
        shots.add(lookAt(5.5, 86, 30.5, 100, 150, 216));
        names.add("l6_distant_south");
        shots.add(lookAt(0.5, 86, 30.5, 40, 150, -186));
        names.add("l6_distant_north");
        shots.add(lookAt(-54.5, 94.2, 9.5, -58.5, 95.5, 0.5));
        names.add("l6_shadow_forecourt");
        // round 6: one bay of the ring wall's inner face close up (the two windows' profile, ivy round them)
        shots.add(lookAt(36.5, 96, -99.5, 36.5, 96, -116));
        names.add("l6_wall_window_bay");
        // round 6: the plinth under it, its blind arches and one half buried in the clouds at the foot
        shots.add(lookAt(34.5, 50, -96.5, 34.5, 44, -116));
        names.add("l6_wall_blind_arches");
        // round 7: a Sky path at eye level, and one of its grass patches beside a mossy boulder close up
        shots.add(lookAt(30.5, 81.6, 20.5, 70, 81.2, 20.5));
        names.add("l6_path_eye");
        shots.add(lookAt(39.5, 82.4, 20.5, 33, 80.6, 17.5));
        names.add("l6_path_patch_boulder");
        // round 9: the big plaza's paved path at eye level, from its east entry toward the middle
        shots.add(lookAt(22.5, 81.6, 20.5, -6, 80.6, 20.5));
        names.add("l6_plaza_eye");
        // round 9: the cloud sea's mounds and banks close over its tops, and a bridge and its temple gate from the side
        // (the stone shading from grey-blue at the deck to pink-cream up high)
        shots.add(lookAt(150.5, 52, 140.5, 118, 38, 108));
        names.add("l6_cloud_close");
        shots.add(lookAt(38.5, 86, 46.5, 38, 83, 20));   // P0: moved off from under the crossing deck, to bridge 3's first gate
        names.add("l6_bridge_gradient");
        // P0 prototype (the Twin plaza in layers): two overviews, then eye level on the Twin branch, bridge 3, the
        // island, the high terrace and the low disc
        shots.add(lookAt(36.5, 118, 6.5, 92, 76, 72));
        names.add("l6_p0_over_nw");
        shots.add(lookAt(156.5, 104, 134.5, 88, 78, 64));
        names.add("l6_p0_over_se");
        shots.add(lookAt(88.5, 82.62, 26.5, 88, 83, 84));
        names.add("l6_p0_eye_branch");
        shots.add(lookAt(58.5, 82.62, 20.5, 140, 86, 22));
        names.add("l6_p0_eye_bridge3");
        shots.add(lookAt(80.5, 82.62, 77.5, 88, 82, 100));
        names.add("l6_p0_eye_island");
        shots.add(lookAt(50.5, 91.62, 70.5, 100, 82, 62));
        names.add("l6_p0_eye_terrace");
        shots.add(lookAt(88.5, 73.62, 110.5, 88, 90, 72));
        names.add("l6_p0_eye_lowdisc");
        // the cloud collars at the ring wall's foot, close (user: no bright pink cloud)
        shots.add(lookAt(30.5, 47, 118.5, 44, 36, 146));
        names.add("l6_wall_foot_clouds");
        // P0 rolled out: the Twin island's open view south straight down its axis between the two broken pillars, and
        // the wider Sky's layers from the north (statue avenue, plaza ruin wall, the vault's), west and east (bridge 8)
        shots.add(lookAt(88.5, 82.62, 76.5, 88, 84, 120));
        names.add("l6_p0_eye_south");
        shots.add(lookAt(40.5, 120, -95.5, -20, 80, -20));
        names.add("l6_layers_over_n");
        shots.add(lookAt(-95.5, 118, 70.5, -10, 82, 20));
        names.add("l6_layers_over_w");
        shots.add(lookAt(96.5, 112, 24.5, 135, 80, -40));
        names.add("l6_layers_over_e");
        // the distant arcades' last north bay seen end on from the Terrarium: its stepped plinth, ledges and cloud skirt
        // instead of a fin standing on nothing. Round 4: L1's Terrarium hill filled the old spots' foreground, so they
        // stand at the hill's west edge, eye height over its ground: the top terrace's lip (ground Y102 at 168, -228)
        // and the lowest ledge at the rim (ground Y86 at 161, -231), looking out past it
        shots.add(lookAt(168.5, 104.62, -227.5, 116, 76, -186));
        names.add("l6_fins_from_terrarium_hill");
        shots.add(lookAt(161.5, 88.62, -230.5, 116, 58, -186));
        names.add("l6_fins_from_terrarium_rim");
        // round 5: close on the Twin's south ruin wall's upper half (its arcade tier, cornices, pilasters), from the south-west
        shots.add(lookAt(70.5, 74, 121.5, 90, 70, 94));
        names.add("l6_twin_wall_upper_close");
        // routes A3: the jetpack deck chain off bridge 4 and the wheel window behind it (SR2 8:04:42), from the bridge
        // and from out over the clouds
        shots.add(lookAt(-1.5, 90.62, 128.5, -30, 86, 132));
        names.add("l6_hop_chain_from_bridge");
        shots.add(lookAt(-46.5, 104.62, 104.5, -62, 94, 140));
        names.add("l6_hop_chain_wheel_window");
        shots.add(lookAt(-33.5, 91.62, 132.5, -44, 90, 129));   // the decks all at y 90 now (the beam puzzle)
        names.add("l6_hop_chain_on_deck");
        // 光影 session, god rays: toward the sun (LabyrinthCloudLight.SUN_DIR, west-north-west, 25 degrees up), so the
        // shafts through the towers, arches and cloud mounds show; MCSLIME_GOD_RAYS=0 for the same shots without them
        shots.add(lookAt(40.5, 82.62, 30.5, -3, 91, 15.5));
        names.add("l6_rays_plaza");
        shots.add(lookAt(130.5, 48, 60.5, 87, 53, 45.5));
        names.add("l6_rays_cloud_sea");
        shots.add(lookAt(135.5, 120, 100.5, 49, 128, 71));
        names.add("l6_rays_overview");
        shots.add(lookAt(0.5, 90, 40.5, -86, 100, 11));
        names.add("l6_rays_west_wall");
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /**
     * L6, the deck chain's beam puzzle (MCSLIME_SHOT_SETS=hopbeam): as generated (the projectors turned the wrong way,
     * the wheel window shut), then with every projector turned to its solution as a player would (the prep before the
     * "solved" shots), the beam left to run deck to deck, up into the orb, and open the window onto the garden itself;
     * the flag's state is logged ([HOPBEAM]).
     */
    private static void hopBeamShots() {
        l1Shots = new double[][]{
                lookAt(-52.5, 97.62, 124.5, -70, 105, 145), lookAt(-70.5, 104.62, 130.5, -70, 104, 145),
                lookAt(-9.5, 103, 113.5, -44, 91, 132),
                lookAt(-27.5, 96, 119.5, -28, 92, 130), lookAt(-38.5, 91.62, 132.5, -22, 92.5, 130),
                lookAt(-9.5, 103, 113.5, -44, 91, 132), lookAt(-52.5, 97.62, 124.5, -70, 105, 145),
                lookAt(-62.5, 93.62, 134.5, -70, 104, 146), lookAt(-70.5, 92.62, 136.5, -70, 98, 160),
                lookAt(-70.5, 99.62, 151.5, -70, 99, 176), lookAt(-54.5, 121, 183.5, -72, 97, 162),
                lookAt(-27.5, 96, 119.5, -28, 92, 130), lookAt(-38.5, 91.62, 132.5, -22, 92.5, 130),
                lookAt(-52.5, 96, 120.5, -62, 92, 132), lookAt(-64.5, 98.62, 159.5, -70, 104, 146)};
        // the wheel first: the run's first shot can catch the camera before it settles
        l1Names = new String[]{"l6_hop_beam_before_wheel", "l6_hop_wheel_ring_front", "l6_hop_beam_before_bridge",
                "l6_hop_beam_before_side", "l6_hop_beam_before_deck",
                "l6_hop_beam_solved_bridge", "l6_hop_beam_solved_wheel", "l6_hop_beam_solved_up", "l6_hop_door_open",
                "l6_hop_garden", "l6_hop_garden_over", "l6_hop_beam_solved_side", "l6_hop_beam_solved_deck",
                "l6_hop_beam_solved_turn", "l6_hop_garden_back"};
        java.util.function.Consumer<ServerLevel> solve = lv -> {
            var lay = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get();
            int turned = 0;
            for (var m : lay.mechs()) {
                if (m.kind() != com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.PROJECTOR
                        || !m.id().equals(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SKY_WHEEL_GATE) || m.solution() == null) continue;
                BlockPos p = new BlockPos(m.x(), m.y(), m.z());
                var st = lv.getBlockState(p);
                if (!st.hasProperty(com.pryuan.mcslime.block.RadiantProjectorBlock.FACING)) { McSlimeMod.LOGGER.info("[HOPBEAM] no projector at {}", p.toShortString()); continue; }
                var want = net.minecraft.core.Direction.valueOf(m.solution().name());
                if (st.getValue(com.pryuan.mcslime.block.RadiantProjectorBlock.FACING) != want) {
                    lv.setBlock(p, st.setValue(com.pryuan.mcslime.block.RadiantProjectorBlock.FACING, want), 3);
                    turned++;
                }
            }
            McSlimeMod.LOGGER.info("[HOPBEAM] projectors turned to their solutions: {}; flag set before: {}", turned,
                    com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(lv, com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SKY_WHEEL_GATE));
        };
        java.util.function.Consumer<ServerLevel> report = lv -> {
            int left = 0;
            for (var m : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().mechs())
                if (m.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.WHEEL_DOOR
                        && lv.getBlockState(new BlockPos(m.x(), m.y(), m.z())).is(com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_WHEEL_DOOR.get())) left++;
            for (var seg : com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.getAllActiveSegments())
                if (seg.from().getX() < -10 && seg.from().getX() > -80 && seg.from().getZ() > 120 && seg.from().getZ() < 150)
                    McSlimeMod.LOGGER.info("[HOPBEAM] segment {} -> {}", seg.from().toShortString(), seg.to().toShortString());
            McSlimeMod.LOGGER.info("[HOPBEAM] flag set: {}, wheel door blocks still standing: {}",
                    com.pryuan.mcslime.progression.LinkNodeManager.isUnlocked(lv, com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SKY_WHEEL_GATE), left);
        };
        ZONE_PREP.put("l6_hop_beam_before_bridge", report);
        ZONE_PREP.put("l6_hop_beam_before_wheel", report);
        ZONE_PREP.put("l6_hop_beam_solved_bridge", solve);
        for (String n : new String[]{"l6_hop_beam_solved_wheel", "l6_hop_beam_solved_up", "l6_hop_door_open", "l6_hop_garden"}) ZONE_PREP.put(n, report);
    }

    /**
     * L6, the Strand court (MCSLIME_SHOT_SETS=strand): the arrival cave looking at the new tunnel, the view out of the
     * tunnel, the court from above, the temple and its door, the towers, the swirl spout, the plaza, the gem door, the
     * jump route along and from the side, and the windmills (grabbed several times, the blades turning).
     */
    private static void strandShots() {
        l1Shots = new double[][]{
                lookAt(-139.5, 81.62, 449.5, -152, 82.2, 442.5), lookAt(-157.5, 81.62, 442.5, -193, 84, 442.5),
                lookAt(-171.5, 81.62, 442.5, -195, 86, 430), lookAt(-158.5, 118, 497.5, -198, 84, 432),
                lookAt(-193.5, 81.62, 433.5, -193, 88, 462), lookAt(-193.5, 88.62, 446.5, -193, 90, 453),
                lookAt(-194.5, 84.62, 445.5, -195, 90, 424), lookAt(-182.5, 81.62, 451.5, -173, 86, 451),
                lookAt(-177.5, 85.62, 416.5, -191, 82, 404), lookAt(-188.5, 84.62, 401.5, -191, 87, 390),
                lookAt(-236.5, 101.62, 487.5, -210, 83, 476), lookAt(-212.5, 97, 503.5, -222, 90, 481),
                lookAt(-200.5, 95.62, 412.5, -247, 104, 400), lookAt(-222.5, 108.62, 432.5, -251, 106, 428),
                lookAt(-145.5, 81.62, 444.5, -170, 82.2, 442.5), lookAt(-176.5, 86.62, 446.5, -193, 89, 462),
                lookAt(-183.5, 81.62, 440.5, -183, 82.5, 433), lookAt(-205.5, 81.62, 413.5, -207, 82.5, 420),
                lookAt(-203.5, 82.62, 441.5, -257, 78, 428), lookAt(-171.5, 89.62, 431.5, -178, 90.5, 428.5),
                lookAt(-193.5, 87.62, 444.5, -193, 90.5, 453), lookAt(-191.5, 81.62, 396.5, -191, 83.5, 390)};
        l1Names = new String[]{"strand_cave_to_tunnel", "strand_tunnel_exit", "strand_bridge", "strand_overview",
                "strand_temple", "strand_temple_door", "strand_towers", "strand_spout", "strand_plaza", "strand_gem_door",
                "strand_jump_route", "strand_jump_side", "strand_mills", "strand_mill_close", "strand_tunnel_mouth", "strand_temple_3q",
                "strand_tower_a_door", "strand_tower_b_door", "strand_mill_tower", "strand_tower_a_window",
                "strand_temple_door_close", "strand_gem_door_close"};
    }

    /**
     * The Strand court's Shadow doors (MCSLIME_SHOT_SETS=strand_doors): the plaza tower and its sky bridge, its foot
     * door, the stair and top room inside, the bridge deck and tower B's roof; the temple's door and its cella; the
     * gem door and the gem tower's stair and upper floor.
     */
    private static void strandDoorShots() {
        l1Shots = new double[][]{
                lookAt(-166.5, 92.62, 397.5, -197, 95, 413), lookAt(-190.5, 81.62, 414.5, -191, 84, 408),
                lookAt(-189.5, 82.62, 406.5, -191, 93, 403), lookAt(-190.5, 101.62, 401.5, -191, 102.5, 408),
                lookAt(-193.5, 101.62, 411.5, -207, 101, 424), lookAt(-200.5, 103.62, 417.5, -208, 100, 425),
                lookAt(-193.5, 87.62, 444.5, -193, 90.5, 453), lookAt(-192.5, 90.62, 455.5, -193, 90, 462),
                lookAt(-193.5, 91.62, 468.5, -193, 90, 455), lookAt(-191.5, 81.62, 396.5, -191, 84.5, 390),
                lookAt(-190.5, 82.62, 386.5, -191, 90, 385), lookAt(-191.5, 94.62, 386.5, -189, 93.5, 385.5),
                lookAt(-178.5, 81.62, 391.5, -192, 91, 407)};
        l1Names = new String[]{"sd_tower_bridge", "sd_tower_door", "sd_tower_stair", "sd_tower_top_room",
                "sd_bridge_deck", "sd_tower_b_roof", "sd_temple_door", "sd_temple_cella", "sd_temple_cella_back",
                "sd_gem_door", "sd_gem_stair", "sd_gem_upper", "sd_court_high"};
    }

    /**
     * The Strand court's temple and gem Shadow doors with their own pictures (MCSLIME_SHOT_SETS=strand_door_styles):
     * each door shut, near and nearer, then opened (every cell's OPEN set before the shot) from the same places.
     */
    private static void strandDoorStyleShots() {
        double[] temple = {-193.5, 87.62, 447.5, -193, 90.5, 453}, gem = {-191.5, 84.12, 398.5, -191, 83.5, 388};
        l1Shots = new double[][]{
                lookAt(temple[0], temple[1], temple[2], temple[3], temple[4], temple[5]),
                lookAt(-193.5, 89.62, 449.5, -193, 91, 453),
                lookAt(gem[0], gem[1], gem[2], gem[3], gem[4], gem[5]),
                lookAt(-191.5, 84.12, 394.5, -191, 83.8, 388),
                lookAt(temple[0], temple[1], temple[2], temple[3], temple[4], temple[5]),
                lookAt(gem[0], gem[1], gem[2], gem[3], gem[4], gem[5])};
        l1Names = new String[]{"dst_temple_shut", "dst_temple_shut_close", "dst_gem_shut", "dst_gem_shut_close",
                "dst_temple_open", "dst_gem_open"};
        java.util.function.BiFunction<String, Boolean, java.util.function.Consumer<ServerLevel>> setOpen = (id, open) -> lv -> {
            int n = 0;
            for (var m : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().mechs()) {
                if (m.kind() != com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.SUNDIAL_DOOR || !m.id().equals(id)) continue;
                BlockPos p = new BlockPos(m.x(), m.y(), m.z());
                var st = lv.getBlockState(p);
                if (st.hasProperty(com.pryuan.mcslime.block.ShadowSundialDoorBlock.OPEN)) {
                    lv.setBlock(p, st.setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.OPEN, open), 2);
                    n++;
                }
            }
            McSlimeMod.LOGGER.info("[DST] {} open={} cells={}", id, open, n);
        };
        String t = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.STRAND_TEMPLE_SUNDIAL, g = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.STRAND_GEM_SUNDIAL;
        ZONE_PREP.put("dst_temple_shut", setOpen.apply(t, false));
        ZONE_PREP.put("dst_gem_shut", setOpen.apply(g, false));
        ZONE_PREP.put("dst_temple_open", setOpen.apply(t, true));
        ZONE_PREP.put("dst_gem_open", setOpen.apply(g, true));
    }

    /**
     * L6 Strand court, the jump route tried as a player would (MCSLIME_STRAND_JUMP=sprint, walk or both, with
     * MCSLIME_CAPTURE_STAGE=labyrinth_l1): a survival player 4.5 blocks short of the island's bloom, facing up the route,
     * holds forward (and sprint) and nothing else; every landing is logged with the block under it ([STRAND]), and
     * third-person frames are grabbed along the way.
     */
    private static void tickStrandJump(Minecraft mc, IntegratedServer server, int t) {
        String mode = System.getenv("MCSLIME_STRAND_JUMP");
        boolean[] runs = "walk".equals(mode) ? new boolean[]{false} : "sprint".equals(mode) ? new boolean[]{true} : new boolean[]{true, false};
        java.util.function.Consumer<String> cmd = c -> server.execute(() -> server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), c));
        if (t == 5) {
            cmd.accept("gamemode survival @a");
            cmd.accept("time set 6000");
            cmd.accept("effect give @a minecraft:resistance 900 4 true");
        }
        final int RUN = 420;
        if (t < 60) return;
        int k = (t - 60) / RUN, local = (t - 60) % RUN;
        if (k >= runs.length || mc.player == null) {
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
            if (k >= runs.length && local == 0) mc.stop();
            return;
        }
        boolean sprint = runs[k];
        String tag = sprint ? "sprint" : "walk";
        int[][] r = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SC_ROUTE;
        double dx = r[1][0] - r[0][0], dz = r[1][1] - r[0][1], len = Math.hypot(dx, dz), ux = dx / len, uz = dz / len;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        if (local == 0) {
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            cmd.accept(String.format(java.util.Locale.ROOT, "execute in mcslime:grey_labyrinth run tp @a %.2f %d %.2f %.1f 15",
                    r[0][0] - 4.5 * ux, r[0][2] + 1, r[0][1] - 4.5 * uz, yaw));
            strandAir = false;
        }
        if (local < 100) return;
        var pl = mc.player;
        pl.setYRot(yaw);
        pl.setXRot(15);
        if (local == 100) McSlimeMod.LOGGER.info("[STRAND] {} run starts at {} {} {}, yaw {}", tag, pl.getX(), pl.getY(), pl.getZ(), yaw);
        boolean hold = local < RUN - 30;
        mc.options.keyUp.setDown(hold);
        mc.options.keySprint.setDown(hold && sprint);
        if (!sprint) pl.setSprinting(false);
        if (local % 4 == 0) McSlimeMod.LOGGER.info("[STRAND] {} t{} pos {} {} {} v {} {} {} ground {} sprinting {}", tag, local,
                String.format(java.util.Locale.ROOT, "%.2f", pl.getX()), String.format(java.util.Locale.ROOT, "%.2f", pl.getY()),
                String.format(java.util.Locale.ROOT, "%.2f", pl.getZ()), String.format(java.util.Locale.ROOT, "%.3f", pl.getDeltaMovement().x),
                String.format(java.util.Locale.ROOT, "%.3f", pl.getDeltaMovement().y), String.format(java.util.Locale.ROOT, "%.3f", pl.getDeltaMovement().z),
                pl.onGround(), pl.isSprinting());
        if (!pl.onGround()) strandAir = true;
        else if (strandAir) {
            strandAir = false;
            BlockPos below = BlockPos.containing(pl.getX(), pl.getY() - 0.2, pl.getZ());
            double best = 1e9; int step = -1;
            for (int i = 0; i < r.length; i++) {
                double d = Math.hypot(pl.getX() - r[i][0], pl.getZ() - r[i][1]);
                if (Math.abs(pl.getY() - (r[i][2] + 1)) < 1.5 && d < best) { best = d; step = i; }
            }
            McSlimeMod.LOGGER.info("[STRAND] {} LANDED t{} at {} {} {} on {} (step {}, {} from its middle)", tag, local,
                    String.format(java.util.Locale.ROOT, "%.2f", pl.getX()), String.format(java.util.Locale.ROOT, "%.2f", pl.getY()),
                    String.format(java.util.Locale.ROOT, "%.2f", pl.getZ()), pl.level().getBlockState(below).getBlock().getDescriptionId(),
                    step, String.format(java.util.Locale.ROOT, "%.2f", best));
        }
        if (local >= 110 && local <= 330 && (local - 110) % 12 == 0) grab(mc, "strand_jump_" + tag + "_" + String.format("%02d", (local - 110) / 12) + ".png");
        if (local == RUN - 10) {
            int[] top = r[r.length - 1];
            boolean onTop = Math.abs(pl.getY() - (top[2] + 1)) < 0.6 && Math.hypot(pl.getX() - top[0], pl.getZ() - top[1]) <= com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SC_TOP_R;
            McSlimeMod.LOGGER.info("[STRAND] {} RESULT {} at {} {} {}", tag, onTop ? "REACHED THE TOP" : "did not reach the top",
                    pl.getX(), pl.getY(), pl.getZ());
        }
    }

    private static boolean strandAir;

    /**
     * L1_SHOTS plus close-ups found from the layout (33 on): the Waterworks pipe bend joint, a giant lily pad and coral,
     * lamp blooms (opened for the shot), the bounce blooms and their terraces, the warp pads, a zone-brick temple gate
     * and Dream Land's soil under its grass.
     */
    /**
     * Shot sets that {@code MCSLIME_SHOT_SETS} can chain into one game launch (each launch costs minutes, and the game
     * lock serialises every session's captures). A set's builder fills {@link #l1Shots} / {@link #l1Names}; it gets the
     * text after {@code name:} (or "" if none). Branches that add a capture mode register it here with one line, e.g.
     * {@code SHOT_SETS.put("l6", arg -> l6Shots());} or {@code SHOT_SETS.put("zone", arg -> zoneShots(arg));}.
     * Example: {@code MCSLIME_SHOT_SETS="l6,zone:plants rock,main"} with {@code MCSLIME_M4_MATCH} picking from all of
     * them. Unset, the old single-mode behaviour stays exactly as it was.
     */
    private static final java.util.Map<String, java.util.function.Consumer<String>> SHOT_SETS = new java.util.LinkedHashMap<>();

    static {
        SHOT_SETS.put("main", arg -> l1Main());
        SHOT_SETS.put("l6", arg -> l6Shots());
        SHOT_SETS.put("zone", arg -> zoneShots(arg));
        SHOT_SETS.put("strand", arg -> strandShots());
        SHOT_SETS.put("strand_doors", arg -> strandDoorShots());
        SHOT_SETS.put("strand_door_styles", arg -> strandDoorStyleShots());
        SHOT_SETS.put("pipe_rings", arg -> pipeRingShots());
        SHOT_SETS.put("hopbeam", arg -> hopBeamShots());   // L6: the deck chain's beam puzzle, before and solved
        SHOT_SETS.put("decor", arg -> decorShots());   // the Waterworks' shelf fungus, hanging kelp and swirl medallions
        SHOT_SETS.put("sluice", arg -> sluiceShots());   // the Waterworks' great sluice pipes, water in a 4 x 4 shell
        SHOT_SETS.put("verify", arg -> verifyShots());   // labyrinth session: Yolky points, sluice pools from above, Waterworks decor overviews
        SHOT_SETS.put("lava_pipes", arg -> lavaPipeShots());   // the Lava Depths' spouts as great pipes (labyrinth session)
        SHOT_SETS.put("water_hall", arg -> waterHallShots());   // the Waterworks arrival hall (A1 option B)
        SHOT_SETS.put("sloomber_dais", arg -> sloomberDaisShots());   // spawn audit F: the Sloomber Gordo moved to Dream Land north
        SHOT_SETS.put("pipe_fittings", arg -> pipeFittingShots());   // the 2 x 2 pipes' brass caps, grates and wall flanges
        SHOT_SETS.put("pipe_fit_dirs", arg -> pipeFittingDirShots());   // one side-on close-up per fitting kind and direction
        SHOT_SETS.put("pipe_round_check", arg -> pipeRoundCheckShots());   // cap, grate, flange: front, 45 degrees, side, near and 8 blocks
        SHOT_SETS.put("shadow_collectors", arg -> shadowCollectorShots());   // SR2's Shadow Plort collectors
        SHOT_SETS.put("shadow_collector_check", arg -> shadowCollectorCheckShots());   // collector v2: both angles, the seat, far, flicker sweeps
        SHOT_SETS.put("shadow_collector_v3", arg -> shadowCollectorV3Shots());   // collector review: one per zone, oblique, front, back-left join, base
        SHOT_SETS.put("collector_gate_gif", arg -> collectorGateGifShots());   // the secret-gate collectors fed and their plort door sinking, frame bursts for a GIF
        SHOT_SETS.put("shadow_vaults", arg -> shadowVaultShots());   // SR2's Hub and Terrarium Shadow doors and their vaults
        SHOT_SETS.put("pipe_extras", arg -> pipeExtraShots());   // the 2 x 2 pipes' clamps, windows and burst ends (LabyrinthPipeExtras)
        SHOT_SETS.put("valves", arg -> valveShots());   // 光影 session: the turning handwheel valves (twice each, to see them turn)
        SHOT_SETS.put("water_gates", arg -> waterGateShots());   // 光影 session: the water gates, shut and open, and the round one turning
    }

    /**
     * The Waterworks' decor where the layout put it (MCSLIME_SHOT_SETS=decor): for each of shelf fungus, hanging kelp and
     * the swirl medallion, the two thickest clusters (the entry route's and the arrival cave's first), each from 3-5
     * out in front of it (a wall piece) or beside and under it (kelp), so the shot is of the piece itself.
     */
    /**
     * The Waterworks' great sluice pipes (MCSLIME_SHOT_SETS=sluice): each from 7 ahead of its mouth, a little under it,
     * and from the side; {@link #logSluices} checks the water in the world just before each shot.
     */
    /**
     * Labyrinth session's check round (MCSLIME_SHOT_SETS=verify): every fixed Yolky point (a Yolky is summoned on it,
     * see the M4 tick), the Waterworks sluices' pools from straight above and from the arrival side, and wide views of
     * the Waterworks rooms for the decor density; the decor count per module goes to the log as [VERIFY].
     */
    private static void verifyShots() {
        var lay = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get();
        var sc = new com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Sampler(lay);
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        var yolky = new java.util.ArrayList<>(new com.pryuan.mcslime.world.labyrinth.spawn.AnchorPointSource().yolkyPoints());
        yolky.sort(java.util.Comparator.comparing((com.pryuan.mcslime.world.labyrinth.SpawnAnchor a) -> a.zone().name()).thenComparingInt(a -> a.x()));
        int[][] dirs = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (var a : yolky) {
            double[] cam = null;
            for (int dist = 6; dist >= 3 && cam == null; dist--) for (int[] d : dirs) {
                if (cam != null) break;
                boolean clear = true;
                for (int k = 1; k <= dist && clear; k++) for (int dy = 1; dy <= 3 && clear; dy++)
                    clear = sc.at(a.x() + d[0] * k, a.y() + dy, a.z() + d[1] * k) == null;
                if (clear) cam = lookAt(a.x() + d[0] * dist + 0.5, a.y() + 3.2, a.z() + d[1] * dist + 0.5, a.x() + 0.5, a.y() + 0.5, a.z() + 0.5);
            }
            if (cam == null) cam = lookAt(a.x() + 0.5, a.y() + 8, a.z() + 4.5, a.x() + 0.5, a.y(), a.z() + 0.5);
            shots.add(cam);
            names.add("verify_yolky_" + a.zone().name().toLowerCase(java.util.Locale.ROOT) + "_" + a.x() + "_" + a.y() + "_" + a.z());
            // the wider view, to see the room round it: back along the same line while the air stays open, 5 up
            double ux = cam[0] - a.x() - 0.5, uz = cam[2] - a.z() - 0.5, ul = Math.max(1, Math.hypot(ux, uz));
            int back = 0;
            for (int k = 1; k <= 10; k++) {
                int qx = (int) Math.floor(cam[0] + ux / ul * k), qz = (int) Math.floor(cam[2] + uz / ul * k);
                if (sc.at(qx, a.y() + 5, qz) != null || sc.at(qx, a.y() + 6, qz) != null || sc.at(qx, a.y() + 4, qz) != null) break;
                back = k;
            }
            shots.add(lookAt(cam[0] + ux / ul * back, a.y() + 5.5, cam[2] + uz / ul * back, a.x() + 0.5, a.y(), a.z() + 0.5));
            names.add("verify_yolkywide_" + a.zone().name().toLowerCase(java.util.Locale.ROOT) + "_" + a.x() + "_" + a.y() + "_" + a.z());
            McSlimeMod.LOGGER.info("[VERIFY] yolky {} {} at {},{},{} room {}", a.zone(), a.subzone(), a.x(), a.y(), a.z(), a.room());
        }
        // the sluices' pools: the middle of the three mouths, from above and from the arrival side
        double sx = 0, sy = 0, sz = 0, fx = 0, fz = 0;
        int n = 0;
        for (var r : lay.pipes()) {
            if (!r.core()) continue;
            int in = r.mouth() == 0 ? 1 : -1;
            int[] m0 = r.at(r.mouth(), 0, 0), out = r.at(r.mouth() - in, 0, 0);
            sx += m0[0] + 1; sy += m0[1]; sz += m0[2] + 1; fx += out[0] - m0[0]; fz += out[2] - m0[2]; n++;
        }
        if (n > 0) {
            sx /= n; sy /= n; sz /= n; fx /= n; fz /= n;
            double px = sx + fx * 3, pz = sz + fz * 3, floor = sy - 8;   // the pools are 3-4 ahead of the mouths
            shots.add(lookAt(px + fx * 5, sy + 3, pz + fz * 5, px, floor, pz));   // steep, from under the cave's roof
            names.add("verify_pools_top");
            shots.add(lookAt(px + fx * 11, floor + 5, pz + fz * 11, px - fx * 2, floor + 3, pz - fz * 2));
            names.add("verify_pools_front");
            McSlimeMod.LOGGER.info("[VERIFY] sluices {} mouth mid {},{},{} out {},{}", n, sx, sy, sz, fx, fz);
        }
        // decor: counts per Waterworks module, and wide views of the arrival cave, the entry corridor and the hub
        String[] kinds = {"SHELF_FUNGUS_", "KELP_", "MEDALLION_"};
        for (var m : lay.modules()) {
            if (m.zone() != com.pryuan.mcslime.world.labyrinth.LabyrinthZone.WATER) continue;
            int[] cnt = new int[kinds.length];
            for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) for (int y = m.y0(); y <= m.y1(); y++) {
                var mt = sc.at(x, y, z);
                if (mt == null) continue;
                for (int k = 0; k < kinds.length; k++) if (mt.name().startsWith(kinds[k])) cnt[k]++;
            }
            McSlimeMod.LOGGER.info("[VERIFY] decor {} ({}) fungus {} kelp {} medallion {}", m.name(), m.kind(), cnt[0], cnt[1], cnt[2]);
            boolean cave = m.name().equals("water_entry_cave"), corr = m.name().equals("water_corridor_entry"), hub = m.name().equals("water_hub");
            if (!cave && !corr && !hub) continue;
            int w = m.x1() - m.x0(), d = m.z1() - m.z0();
            boolean alongZ = d >= w;
            double cy = (m.y0() + m.y1()) / 2.0, cx = m.cx() + 0.5, cz = m.cz() + 0.5;
            double ex = alongZ ? cx : m.x0() + 3.5, ez = alongZ ? m.z1() - 3.5 : cz, tx = alongZ ? cx : m.x1(), tz = alongZ ? m.z0() : cz;
            shots.add(lookAt(ex, cy, ez, tx, cy - 3, tz));
            names.add("verify_decorwide_" + m.name() + "_a");
            ex = alongZ ? cx : m.x1() - 3.5; ez = alongZ ? m.z0() + 3.5 : cz; tx = alongZ ? cx : m.x0(); tz = alongZ ? m.z1() : cz;
            shots.add(lookAt(ex, cy, ez, tx, cy - 3, tz));
            names.add("verify_decorwide_" + m.name() + "_b");
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /** The Waterworks arrival cave's east wall and its sluices, the same angles before and after their brass rings (MCSLIME_SHOT_SETS=pipe_rings). */
    private static void pipeRingShots() {
        l1Shots = new double[][]{lookAt(-149.5, 89.5, 436.5, -129, 86, 436.5), lookAt(-137.5, 88.62, 414.5, -130, 86, 446),
                lookAt(-137.5, 88.62, 458.5, -130, 86, 428)};
        l1Names = new String[]{"pr_wall_wide", "pr_wall_from_north", "pr_wall_from_south"};
    }

    /** The Lava Depths' two spouts (great pipes), the arrival's landing, the great cave wide (its light and god rays). */
    private static void lavaPipeShots() {
        l1Shots = new double[][]{
                lookAt(306, 76, 236, 310, 78.5, 225.5), lookAt(303, 80, 230, 308.5, 77.5, 225.5),
                lookAt(305.5, 77, 221.5, 309, 78, 225.5),
                lookAt(300.5, 73.62, 240.5, 308.5, 77, 226),
                lookAt(306, 67.5, 9, 293.5, 69.5, 4.5), lookAt(298.5, 72, 14, 293.5, 69.5, 8),
                lookAt(297.5, 68, 3.5, 293.5, 70, 7),
                lookAt(318, 80, 32, 296, 64, 4)};
        l1Names = new String[]{"lp_arrival_side", "lp_arrival_front", "lp_arrival_mouth", "lp_landing", "lp_hub_side", "lp_hub_front",
                "lp_hub_mouth", "lp_hub_wide"};
    }

    /** The Waterworks arrival hall (A1 option B): the doorway from the landing, the hall, its pool, walls and sluices. */
    private static void waterHallShots() {
        l1Shots = new double[][]{
                lookAt(-139.5, 81.62, 450.5, -139.5, 83.5, 440.5),     // from the landing: the bronze doorway
                lookAt(-139.5, 81.62, 447.5, -139.5, 84, 420.5),       // through it into the hall
                lookAt(-151.5, 93, 443.5, -135.5, 82, 424.5),          // the hall from high by the door
                lookAt(-150.5, 84, 431.5, -143.5, 79, 423.5),          // the sunken pool and its bronze rim
                lookAt(-151.5, 86, 435.5, -125.5, 86, 435.5),          // the east wall: the three sluices
                lookAt(-131.5, 84, 430.5, -155.5, 86, 430.5),          // the west wall: niches and diamonds
                lookAt(-139.5, 86, 417.5, -139.5, 83, 446.5)};         // from the far end back to the doorway
        l1Names = new String[]{"wh_door_from_landing", "wh_through_door", "wh_hall_high", "wh_pool", "wh_east_wall",
                "wh_west_wall", "wh_back_to_door"};
    }

    /** Spawn audit F (user 「照 SR2 搬」): the Sloomber Gordo on its dais in Dream Land north, and the central island without its gate. */
    private static void sloomberDaisShots() {
        l1Shots = new double[][]{
                lookAt(-280.5, 107, -203.5, -300.5, 102, -212.5),     // walking in from the north door's bridge
                lookAt(-300.5, 118, -188.5, -300.5, 101, -213.5),     // from above: the dais rings on the island
                lookAt(-291.5, 103.62, -213.5, -300.5, 103, -212.5),  // close: the Gordo over its hidden pad
                lookAt(-240.5, 104, 32.5, -240.5, 95, 10.5)};         // Dream Land central, where the gate stood
        l1Names = new String[]{"sd_from_door", "sd_above", "sd_close", "sd_central_no_gate"};
    }

    /**
     * The 2 x 2 pipes' brass fittings (MCSLIME_SHOT_SETS=pipe_fittings): up to three of each kind, each from 6 out on
     * its open side, a little up and aside, at the pipe's centre line, plus one wide view per flanged wall.
     */
    /**
     * The brass caps, grates and wall flanges once per kind and direction (MCSLIME_SHOT_SETS=pipe_fit_dirs): from the side
     * and a little out in front, so the rim's whole round edge shows (coordinator 2026-12-18: the fittings in one direction
     * had gaps). Named pf_dir_&lt;kind&gt;_&lt;x|y|z&gt;&lt;p|n&gt;.
     */
    private static void pipeFittingDirShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (var f : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().pipeFittings()) {
            if (f.part() != 5) continue;
            String dir = "xyz".charAt(f.axis()) + (f.positive() ? "p" : "n");
            String key = f.kind().name().toLowerCase() + "_" + dir;
            if (!seen.add(key)) continue;
            double[] c = {f.x() + 0.5, f.y() + 0.5, f.z() + 0.5};
            int[] cross = f.axis() == 0 ? new int[]{1, 2} : f.axis() == 1 ? new int[]{0, 2} : new int[]{0, 1};
            c[cross[0]] += 0.5;
            c[cross[1]] += 0.5;
            double[] eye = c.clone();
            eye[f.axis()] += f.positive() ? 2.2 : -2.2;
            int aside = f.axis() == 1 ? 0 : (cross[0] == 1 ? cross[1] : cross[0]);
            eye[aside] += 3.2;
            if (f.axis() != 1) eye[1] += 0.8; else eye[2] += 1.0;
            shots.add(lookAt(eye[0], eye[1], eye[2], c[0], c[1], c[2]));
            names.add("pf_dir_" + key);
            com.mojang.logging.LogUtils.getLogger().info("[PIPE_FIT] pf_dir_{} at {}", key, java.util.Arrays.toString(c));
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /**
     * The round fittings (round16, 2026-12-18): one cap, grate and wall flange on a level pipe, each from straight in
     * front, from 45 degrees and from the side, at 2.5 blocks and at 8 (MCSLIME_SHOT_SETS=pipe_round_check).
     */
    private static void pipeRoundCheckShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (var f : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().pipeFittings()) {
            if (f.part() != 5 || f.axis() == 1) continue;
            String kind = f.kind().name().toLowerCase();
            if (!seen.add(kind)) continue;
            double[] c = {f.x() + 0.5, f.y() + 0.5, f.z() + 0.5};
            int[] cross = f.axis() == 0 ? new int[]{1, 2} : new int[]{0, 1};
            c[cross[0]] += 0.5;
            c[cross[1]] += 0.5;
            int ax = f.axis(), side = ax == 0 ? 2 : 0;
            double out = f.positive() ? 1 : -1;
            for (double r : new double[]{2.5, 8.0})
                for (int a : new int[]{0, 45, 90}) {
                    double[] eye = c.clone();
                    double t = Math.toRadians(a == 90 ? 80 : a);
                    eye[ax] += out * r * Math.cos(t);
                    eye[side] += r * Math.sin(t);
                    eye[1] += r * 0.15;
                    shots.add(lookAt(eye[0], eye[1], eye[2], c[0], c[1], c[2]));
                    names.add("prc_" + kind + "_" + a + (r < 5 ? "_near" : "_far"));
                }
            com.mojang.logging.LogUtils.getLogger().info("[PIPE_ROUND] {} at {}", kind, java.util.Arrays.toString(c));
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    private static void pipeFittingShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        java.util.Map<String, Integer> seen = new java.util.HashMap<>();
        for (var f : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().pipeFittings()) {
            if (f.part() != 5 && f.part() != 6 && f.part() != 9 && f.part() != 10) continue;
            int a = f.part() % 4, b = f.part() / 4;
            // the pipe's centre line: the cell's corner toward the 2 x 2's middle, on the two cross axes
            double[] c = {f.x() + 0.5, f.y() + 0.5, f.z() + 0.5};
            int[] cross = f.axis() == 0 ? new int[]{1, 2} : f.axis() == 1 ? new int[]{0, 2} : new int[]{0, 1};
            c[cross[0]] += a == 1 ? 0.5 : -0.5;
            c[cross[1]] += b == 1 ? 0.5 : -0.5;
            String key = f.kind() + " " + Math.round(c[0]) + "," + Math.round(c[1]) + "," + Math.round(c[2]);
            if (seen.containsKey(key)) continue;
            seen.put(key, 0);
            long ofKind = seen.keySet().stream().filter(x -> x.startsWith(f.kind() + " ")).count();
            if (ofKind > 3) continue;
            double[] eye = c.clone();
            // a cap sits on a pipe's end in a tight corner: closer in, a little more aside
            boolean cap = f.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.FittingKind.CAP;
            double out = (cap ? 3.2 : 6) * (f.positive() ? 1 : -1);
            eye[f.axis()] += out;
            if (f.axis() == 1) { eye[0] += 1.6; eye[2] += 1.2; }
            else { eye[1] += cap ? 0.6 : 1.2; eye[cross[0] == 1 ? cross[1] : cross[0]] += cap ? 1.6 : 2.5; }
            shots.add(lookAt(eye[0], eye[1], eye[2], c[0], c[1], c[2]));
            names.add("pf_" + f.kind().name().toLowerCase() + "_" + ofKind);
            if (cap && f.axis() != 1) {   // and from beside it, for the dome's profile
                double[] side = c.clone();
                side[f.axis()] += (f.positive() ? 1.5 : -1.5);
                side[cross[0] == 1 ? cross[1] : cross[0]] += 3.5;
                side[1] += 0.4;
                shots.add(lookAt(side[0], side[1], side[2], c[0], c[1], c[2]));
                names.add("pf_cap_" + ofKind + "_side");
            }
            com.mojang.logging.LogUtils.getLogger().info("[PIPE_FIT] {} at {} from {}", names.getLast(), java.util.Arrays.toString(c), java.util.Arrays.toString(eye));
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /**
     * The 2 x 2 pipes' clamps, windows and burst ends (MCSLIME_SHOT_SETS=pipe_extras): up to three of each, each from
     * 45 degrees aside and a little above (coordinator: oblique close-ups), plus a clamp and a window square on.
     */
    private static void pipeExtraShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        var all = com.pryuan.mcslime.world.labyrinth.LabyrinthPipeExtras.cells();
        java.util.Map<com.pryuan.mcslime.world.labyrinth.LabyrinthPipeExtras.Kind, Integer> made = new java.util.EnumMap<>(com.pryuan.mcslime.world.labyrinth.LabyrinthPipeExtras.Kind.class);
        for (int i = 0; i < all.size(); ) {
            var k = all.get(i).kind();
            int size = k == com.pryuan.mcslime.world.labyrinth.LabyrinthPipeExtras.Kind.BURST ? 4 : 8;
            double[] c = new double[3];
            for (int j = i; j < i + size && j < all.size(); j++) { c[0] += all.get(j).x() + 0.5; c[1] += all.get(j).y() + 0.5; c[2] += all.get(j).z() + 0.5; }
            for (int q = 0; q < 3; q++) c[q] /= size;
            var first = all.get(i);
            i += size;
            int n = made.merge(k, 1, Integer::sum);
            if (n > (k == com.pryuan.mcslime.world.labyrinth.LabyrinthPipeExtras.Kind.PORT ? 2 : 3)) continue;
            int ax = first.axis(), cross = ax == 0 ? 2 : 0;
            String name = "px_" + k.name().toLowerCase() + "_" + n;
            if (k == com.pryuan.mcslime.world.labyrinth.LabyrinthPipeExtras.Kind.SUPPORT) c[1] -= 0.5;   // the pipe's centre line, not the clamp's
            double[] eye = c.clone();
            switch (k) {
                case SUPPORT -> { eye[ax] += 3.2; eye[cross] += 3.2; eye[1] += 1.6; }
                case PORT -> { eye[ax] += 3.0; eye[cross] += 2.4; eye[1] += 3.0; }
                case BURST -> { eye[ax] += first.positive() ? 2.4 : -2.4; eye[cross] += 1.8; eye[1] += 1.4; }
            }
            shots.add(lookAt(eye[0], eye[1], eye[2], c[0], c[1], c[2]));
            names.add(name);
            if (k == com.pryuan.mcslime.world.labyrinth.LabyrinthPipeExtras.Kind.BURST) {   // and from the other side, lower
                double[] o2 = c.clone();
                o2[ax] += first.positive() ? 2.6 : -2.6; o2[cross] -= 2.0; o2[1] += 0.3;
                shots.add(lookAt(o2[0], o2[1], o2[2], c[0], c[1], c[2]));
                names.add(name + "_b");
            }
            if (n == 1 && k != com.pryuan.mcslime.world.labyrinth.LabyrinthPipeExtras.Kind.BURST) {
                double[] sq = c.clone();
                if (k == com.pryuan.mcslime.world.labyrinth.LabyrinthPipeExtras.Kind.SUPPORT) { sq[ax] += 4.5; sq[1] += 0.3; }
                else { sq[cross] += 4.0; sq[1] += 1.2; }
                shots.add(lookAt(sq[0], sq[1], sq[2], c[0], c[1], c[2]));
                names.add(name + "_square");
                double[] far = c.clone();   // and from about 9 blocks off along the pipe, to see it still reads as metal
                far[ax] += 8.0; far[cross] += 3.5; far[1] += 2.0;
                shots.add(lookAt(far[0], far[1], far[2], c[0], c[1], c[2]));
                names.add(name + "_far");
            }
            com.mojang.logging.LogUtils.getLogger().info("[PIPE_X] {} at {}", name, java.util.Arrays.toString(c));
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /**
     * The handwheel valves (MCSLIME_SHOT_SETS=valves): each from in front, a little aside and up, twice (the wheel turns
     * between the two), and from 60 degrees aside; and the Waterworks hall's pipe from its floor.
     */
    private static void valveShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        int n = 0;
        for (var v : com.pryuan.mcslime.world.labyrinth.LabyrinthValvePlacer.valves()) {
            n++;
            var o = v.offset();
            net.minecraft.core.Direction f = v.facing();
            double cx = v.x() + 0.5 + (o == com.pryuan.mcslime.block.LabyrinthPipeValveBlock.Offset.X ? 0.5 : 0)
                    + f.getStepX() * 0.8;
            double cy = v.y() + 0.5 + (o == com.pryuan.mcslime.block.LabyrinthPipeValveBlock.Offset.Y ? 0.5 : 0) + f.getStepY() * 0.8;
            double cz = v.z() + 0.5 + (o == com.pryuan.mcslime.block.LabyrinthPipeValveBlock.Offset.Z ? 0.5 : 0) + f.getStepZ() * 0.8;
            int sx = -f.getStepZ(), sz = f.getStepX();   // aside, square to the facing (horizontal facings)
            for (String t : new String[]{"a", "b"}) {
                shots.add(lookAt(cx + f.getStepX() * 4.2 + sx * 0.6, cy + 0.25, cz + f.getStepZ() * 4.2 + sz * 0.6, cx, cy, cz));
                names.add("vv_" + n + "_" + t);
            }
            shots.add(lookAt(cx + f.getStepX() * 2.0 + sx * 3.4, cy + 0.4, cz + f.getStepZ() * 2.0 + sz * 3.4, cx, cy, cz));
            names.add("vv_" + n + "_side");
            if (n == 1)   // flicker: turning round the first valve, three frames 15 degrees apart, close and about 8 blocks out
                for (String dist : new String[]{"close", "far"})
                    for (int k = 0; k < 3; k++) {
                        double d = dist.equals("close") ? 2.2 : 8.0, ang = Math.toRadians(-15 + 15 * k);
                        shots.add(lookAt(cx + (f.getStepX() * Math.cos(ang) + sx * Math.sin(ang)) * d, cy + 0.3 + 0.2 * k,
                                cz + (f.getStepZ() * Math.cos(ang) + sz * Math.sin(ang)) * d, cx, cy, cz));
                        names.add("vv_" + n + "_zf_" + dist + k);
                    }
            com.mojang.logging.LogUtils.getLogger().info("[VALVE] {} {} at {},{},{} {} {}", n, v.facing(), v.x(), v.y(), v.z(), o, java.util.Arrays.toString(new double[]{cx, cy, cz}));
        }
        // the Waterworks hall's pipe with its three valves, from the floor by the pool as the player comes in
        shots.add(lookAt(-139.5, 81.62, 436.5, -139.5, 89.5, 428.5));
        names.add("vv_hall_floor");
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /**
     * The water gates (MCSLIME_SHOT_SETS=water_gates): SR2's pair at the Waterworks entrance together, shut, half open
     * and open; each SR2 gate from in front shut and open and from aside; the round gate twice (it turns between). The
     * name's last word sets how far the gates stand open for that shot (LabyrinthWaterGateRenderer.captureOpen).
     */
    private static void waterGateShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        var gates = com.pryuan.mcslime.world.labyrinth.LabyrinthWaterGatePlacer.gates();
        int n = 0;
        for (var g : gates) {
            n++;
            net.minecraft.core.Direction f = g.facing();
            int fx = f.getStepX(), fz = f.getStepZ(), sx = -fz, sz = fx;
            double cx = g.x() + 0.5, cz = g.z() + 0.5, cy = g.disc() ? g.y() + 0.5 : g.y() + 8.25;
            double back = 15.0;
            String[] states = g.disc() ? new String[]{"a", "b"} : new String[]{"shut", "open"};
            for (String st : states) {
                shots.add(lookAt(cx + fx * back, cy - 1.62, cz + fz * back, cx, cy - 1.62, cz));
                names.add("wg_" + n + (g.disc() ? "_disc_" : g.flip() ? "_flip_" : "_") + st);
            }
            if (!g.disc())   // from behind, down the passage it shuts: shut, half and open with the way through
                for (String st : new String[]{"shut", "half", "open"}) {
                    shots.add(lookAt(cx - fx * 9.0, g.y(), cz - fz * 9.0, cx, g.y() + 1.0, cz));
                    names.add("wg_" + n + "_back_" + st);
                }
            if (!g.disc())   // both sides (the user: 「門左右側不要漏洞」): each post close, from in front aside and from behind
                // aside, shut and half open (left: the face's +a side, on the left of one standing in front)
                for (int sd : new int[]{1, -1})
                    for (String st : new String[]{"shut", "half"}) {
                        double px = cx + sx * sd * 6.5, pz = cz + sz * sd * 6.5;
                        shots.add(lookAt(px + fx * 5.0 - sx * sd * 3.0, g.y() + 3.0, pz + fz * 5.0 - sz * sd * 3.0, px, g.y() + 4.0, pz));
                        names.add("wg_" + n + (sd > 0 ? "_left_" : "_right_") + st);
                        shots.add(lookAt(px - fx * 5.0 - sx * sd * 3.0, g.y() + 3.0, pz - fz * 5.0 - sz * sd * 3.0, px, g.y() + 4.0, pz));
                        names.add("wg_" + n + (sd > 0 ? "_backleft_" : "_backright_") + st);
                    }
            {   // from aside (every gate, the round one too): the furthest open standing spot along a 40 degree line,
                // then a close-up 4-7 blocks out on a 50 degree line aimed at the carving's edge (jaggies, the frame, the slot)
                var smp = new com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Sampler(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get());
                for (int pass = 0; pass < 2; pass++) {
                    double[] eye = null;
                    double dMax = pass == 0 ? 16.0 : 7.0, dMin = pass == 0 ? 8.0 : 4.0, ca = pass == 0 ? 0.77 : 0.64, sa = pass == 0 ? 0.64 : 0.77;
                    for (double d = dMax; d >= dMin && eye == null; d -= 1.0)
                        for (int side : new int[]{1, -1}) {
                            if (eye != null) break;
                            double ex = cx + fx * d * ca + sx * side * d * sa, ez = cz + fz * d * ca + sz * side * d * sa;
                            for (int ey = g.y() + 3; ey >= g.y() - 9; ey--) {
                                int bx = (int) Math.floor(ex), bz = (int) Math.floor(ez);
                                if (smp.at(bx, ey, bz) == null && smp.at(bx, ey + 1, bz) == null && smp.at(bx, ey - 1, bz) != null) { eye = new double[]{ex, ey, ez}; break; }
                            }
                        }
                    if (eye == null) eye = new double[]{cx + fx * (pass == 0 ? 9.0 : 6.0), g.y() + 3.0, cz + fz * (pass == 0 ? 9.0 : 6.0)};
                    double ty = pass == 0 ? cy - 1.62 : (g.disc() ? cy - 1.62 : g.y() + 2.5);
                    shots.add(lookAt(eye[0], eye[1], eye[2], cx, ty, cz));
                    names.add("wg_" + n + (pass == 0 ? "_side_half" : "_close_half"));
                }
            }
            if (!g.disc())   // flicker (the user: 「玻璃有很明顯重疊的閃爍」): turning round the glass where the pieces meet,
                // three frames 15 degrees apart, close (3 blocks) and about 8 blocks out, shut
                for (String dist : new String[]{"close", "far"})
                    for (int k = 0; k < 3; k++) {
                        double d = dist.equals("close") ? 3.0 : 8.0, ang = Math.toRadians(-15 + 15 * k);
                        double ex = cx + (fx * Math.cos(ang) + sx * Math.sin(ang)) * d, ez = cz + (fz * Math.cos(ang) + sz * Math.sin(ang)) * d;
                        shots.add(lookAt(ex, cy - 1.62 + 0.4 * k, ez, cx, cy - 1.0, cz));
                        names.add("wg_" + n + "_zf_" + dist + k + "_shut");
                    }
            com.mojang.logging.LogUtils.getLogger().info("[WGATE] {} {}", n, g);
        }
        // SR2's pair at the entrance together, from down the hall (when two stand side by side in one wall)
        if (gates.size() >= 2 && !gates.get(0).disc() && !gates.get(1).disc() && gates.get(0).facing() == gates.get(1).facing()
                && (gates.get(0).facing().getStepX() != 0 ? gates.get(0).x() == gates.get(1).x() : gates.get(0).z() == gates.get(1).z())) {
            var g1 = gates.get(0); var g2 = gates.get(1);
            double mx = (g1.x() + g2.x()) / 2.0 + 0.5, mz = (g1.z() + g2.z()) / 2.0 + 0.5, my = g1.y() + 8.0;
            int fx = g1.facing().getStepX(), fz = g1.facing().getStepZ();
            for (String st : new String[]{"shut", "half", "open"}) {
                shots.add(lookAt(mx + fx * 22.0, my - 2.5, mz + fz * 22.0, mx, my - 1.62, mz));
                names.add("wg_pair_" + st);
            }
        }
        // what the arrival hall's old pair stood in the way of: the landing's round-headed doorway (the return gate
        // beyond it) from the hall, and the Tank Booster's Shadow collector under the valves on the pipe
        int[] e = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.WATER_ENTRY;
        shots.add(lookAt(e[0] + 0.5, e[1], e[2] - 20.0, e[0] + 0.5, e[1] + 2.0, e[2] - 4.0));
        names.add("wg_story_landing_door");
        shots.add(lookAt(-139.5, 80.0, 437.5, -147.5, 82.0, 433.5));
        names.add("wg_story_collector_valves");
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /** SR2's Shadow Plort collectors (MCSLIME_SHOT_SETS=shadow_collectors): each from in front and from 45 degrees aside. */
    private static void shadowCollectorShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        for (var c : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SHADOW_COLLECTORS) {
            double cx = c.x() + 0.5, cy = c.floor() + 2.3, cz = c.z() + 0.5;
            int fx = c.facing().dx, fz = c.facing().dz;
            shots.add(lookAt(cx + fx * 4.2, cy + 0.9, cz + fz * 4.2, cx, cy - 0.2, cz));
            names.add("sc_" + c.name());
            shots.add(lookAt(cx + fx * 4.5 - fz * 4.0, cy + 1.2, cz + fz * 4.5 + fx * 4.0, cx, cy - 0.3, cz));
            names.add("sc_" + c.name() + "_side");
            com.mojang.logging.LogUtils.getLogger().info("[COLLECTOR] {} at {},{},{}", c.name(), c.x(), c.floor(), c.z());
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /**
     * The Shadow Plort collectors, redrawn (MCSLIME_SHOT_SETS=shadow_collector_check, 2026-12-18): each from the left and
     * the right at 45 degrees, a low close-up of its brick seat's edge, and from 9 blocks off; the first in each zone also
     * gets two flicker sweeps (user: no block may flicker): three frames 4 degrees apart at a grazing 60-68 degrees, from
     * 3 blocks and from 8 blocks.
     */
    private static void shadowCollectorCheckShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        java.util.Set<com.pryuan.mcslime.world.labyrinth.LabyrinthZone> swept = new java.util.HashSet<>();
        for (var c : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SHADOW_COLLECTORS) {
            double cx = c.x() + 0.5, cy = c.floor() + 2.3, cz = c.z() + 0.5;
            int fx = c.facing().dx, fz = c.facing().dz, lx = -fz, lz = fx;
            String n = "scc_" + c.name();
            for (int side = -1; side <= 1; side += 2) {
                shots.add(lookAt(cx + fx * 4.0 + side * lx * 4.0, cy + 1.2, cz + fz * 4.0 + side * lz * 4.0, cx, cy - 0.2, cz));
                names.add(n + (side < 0 ? "_left" : "_right"));
            }
            shots.add(lookAt(cx + fx * 2.9 + lx * 2.9, c.floor() + 1.7, cz + fz * 2.9 + lz * 2.9,
                    cx + fx * 1.5 + lx * 1.5, c.floor() + 0.9, cz + fz * 1.5 + lz * 1.5));
            names.add(n + "_seat");
            shots.add(lookAt(cx + fx * 9.0 + lx * 3.0, cy + 2.5, cz + fz * 9.0 + lz * 3.0, cx, cy, cz));
            names.add(n + "_far");
            // where the hood meets the drum (user 2026-12-18): from beside and a little behind, side-on, and from above
            shots.add(lookAt(cx - fx * 0.8 + lx * 3.6, c.floor() + 2.6, cz - fz * 0.8 + lz * 3.6, cx - fx * 0.5, c.floor() + 1.6, cz - fz * 0.5));
            names.add(n + "_backside");
            shots.add(lookAt(cx + fx * 0.3 - lx * 4.5, c.floor() + 2.0, cz + fz * 0.3 - lz * 4.5, cx, c.floor() + 2.0, cz));
            names.add(n + "_side");
            shots.add(lookAt(cx + fx * 1.6 + lx * 0.6, c.floor() + 6.5, cz + fz * 1.6 + lz * 0.6, cx - fx * 0.2, c.floor() + 1.0, cz - fz * 0.2));
            names.add(n + "_top");
            if (swept.add(com.pryuan.mcslime.world.labyrinth.LabyrinthZone.at(c.x(), c.z()))) {
                for (double r : new double[]{3.0, 8.0})
                    for (int k = 0; k < 3; k++) {
                        double a = Math.toRadians(60 + 4 * k);
                        double ex = cx + r * (fx * Math.cos(a) + lx * Math.sin(a)), ez = cz + r * (fz * Math.cos(a) + lz * Math.sin(a));
                        shots.add(lookAt(ex, cy + 0.4 + r * 0.12, ez, cx, cy, cz));
                        names.add(n + "_sweep" + (r < 5 ? "near" : "far") + k);
                    }
            }
            com.mojang.logging.LogUtils.getLogger().info("[COLLECTOR] {} at {},{},{} zone {}", c.name(), c.x(), c.floor(), c.z(),
                    com.pryuan.mcslime.world.labyrinth.LabyrinthZone.at(c.x(), c.z()));
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /**
     * The Shadow Plort collectors for review (MCSLIME_SHOT_SETS=shadow_collector_v3, 2026-12-19): the first in each zone,
     * an oblique close-up, square on, from behind on its left where the hood rises from the drum (user's 6.png), and low
     * over the floor at its seat. No sweeps, no far views (user: one set of photos, no turning round).
     */
    private static void shadowCollectorV3Shots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        java.util.Set<com.pryuan.mcslime.world.labyrinth.LabyrinthZone> done = new java.util.HashSet<>();
        for (var c : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SHADOW_COLLECTORS) {
            var zone = com.pryuan.mcslime.world.labyrinth.LabyrinthZone.at(c.x(), c.z());
            if (!done.add(zone)) continue;
            double cx = c.x() + 0.5, cy = c.floor() + 2.3, cz = c.z() + 0.5, F = c.floor();
            int fx = c.facing().dx, fz = c.facing().dz, lx = -fz, lz = fx;
            String n = "sc3_" + c.name();
            shots.add(lookAt(cx + fx * 3.0 + lx * 3.0, cy + 1.0, cz + fz * 3.0 + lz * 3.0, cx, cy - 0.3, cz));
            names.add(n + "_oblique");
            shots.add(lookAt(cx + fx * 5.0, cy + 0.6, cz + fz * 5.0, cx, cy - 0.3, cz));
            names.add(n + "_front");
            shots.add(lookAt(cx - fx * 0.8 + lx * 3.6, F + 3.4, cz - fz * 0.8 + lz * 3.6, cx - fx * 0.5, F + 1.7, cz - fz * 0.5));
            names.add(n + "_backleft");
            shots.add(lookAt(cx + fx * 3.2 - lx * 2.0, F + 1.25, cz + fz * 3.2 - lz * 2.0, cx, F + 0.9, cz));
            names.add(n + "_base");
            com.mojang.logging.LogUtils.getLogger().info("[COLLECTOR] {} at {},{},{} zone {}", c.name(), c.x(), c.floor(), c.z(), zone);
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /**
     * The collectors that open a secret gate (MCSLIME_SHOT_SETS=collector_gate_gif): one camera on the collector and its
     * plort door, two shots from it. {@code _fill}: the dial lit wedge by wedge (one short of full), a frame per wedge;
     * {@code _open}: the last plorts in, then a frame every 4 ticks while the door flares and sinks.
     */
    private static void collectorGateGifShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        for (var c : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SHADOW_COLLECTORS) {
            if (c.door() == 0) continue;
            int fx = c.facing().dx, fz = c.facing().dz, lx = c.doorLateral().dx, lz = c.doorLateral().dz;
            double mx = c.x() + 0.5 + lx * 2.0 - fx * 0.5, mz = c.z() + 0.5 + lz * 2.0 - fz * 0.5, F = c.floor();
            double[] cam = lookAt(mx + fx * 9.0, F + 4.0, mz + fz * 9.0, mx, F + 2.2, mz);
            shots.add(cam);
            names.add("cgg_" + c.name() + "_fill");
            shots.add(cam.clone());
            names.add("cgg_" + c.name() + "_open");
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /** Feeds the named collector (cgg_<name>_fill / _open) up to {@code wedges} of 8 lit; logs its state. */
    private static void collectorGateFeed(net.minecraft.server.MinecraftServer server, String shot, int wedges) {
        ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
        if (lv == null) return;
        for (var c : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SHADOW_COLLECTORS) {
            if (!shot.equals("cgg_" + c.name() + "_fill") && !shot.equals("cgg_" + c.name() + "_open")) continue;
            BlockPos p = new BlockPos(c.x(), c.floor() + 2, c.z());
            if (!(lv.getBlockEntity(p) instanceof com.pryuan.mcslime.block.ShadowPlortCollectorBlockEntity be)) {
                McSlimeMod.LOGGER.info("[CGG] {} no collector at {}", shot, p);
                return;
            }
            int want = wedges >= 8 ? be.getRequiredCount() : Math.min(be.getRequiredCount() - 1, (be.getRequiredCount() * wedges + 7) / 8);
            if (want > be.getDepositedCount()) be.deposit(lv, want - be.getDepositedCount());
            McSlimeMod.LOGGER.info("[CGG] {} fed {}/{} state {}", shot, be.getDepositedCount(), be.getRequiredCount(), lv.getBlockState(p));
            return;
        }
    }

    /** SR2's Hub and Terrarium Shadow doors (MCSLIME_SHOT_SETS=shadow_vaults): the gate, the vault from outside, its room. */
    private static void shadowVaultShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        for (var v : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.SHADOW_VAULTS) {
            int fx = -v.facing().dx, fz = -v.facing().dz, px = -fz, pz = fx, a0 = 3 + v.wall();
            double ox = v.x() + 0.5, oz = v.z() + 0.5, F = v.floor() + 1;
            java.util.function.BiFunction<Double, Double, double[]> at = (u, w) -> new double[]{ox + u * fx + w * px, oz + u * fz + w * pz};
            double[] gate = at.apply(1.0, 0.0), eye = at.apply(-7.0, 1.5);
            shots.add(lookAt(eye[0], F + 3.0, eye[1], gate[0], F + 3.5, gate[1]));
            names.add("sv_" + v.name());
            double[] wide = at.apply(-12.0, 0.0);   // the gate's dressing: pillars, hanging lanterns, rubble, vines
            shots.add(lookAt(wide[0], F + 4.0, wide[1], gate[0], F + 4.0, gate[1]));
            names.add("sv_" + v.name() + "_wide");
            double[] close = at.apply(-2.5, 3.5), arch = at.apply(0.5, 0.0);   // close and askew: the door set in its reveal
            shots.add(lookAt(close[0], F + 2.5, close[1], arch[0], F + 4.0, arch[1]));
            names.add("sv_" + v.name() + "_close");
            double[] mid = at.apply(a0 + 5.0, 0.0), out = at.apply(a0 + 2.0, 17.0);
            shots.add(lookAt(out[0], F + 6.0, out[1], mid[0], F + 2.0, mid[1]));
            names.add("sv_" + v.name() + "_outside");
            double[] in = at.apply(a0 + 1.5, -3.5), back = at.apply(a0 + 9.0, 0.0);
            shots.add(lookAt(in[0], F + 4.5, in[1], back[0], F + 1.0, back[1]));
            names.add("sv_" + v.name() + "_room");
            com.mojang.logging.LogUtils.getLogger().info("[VAULT] {} gate at {},{}", v.name(), gate[0], gate[1]);
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    private static void sluiceShots() {
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        int n = 0;
        for (var r : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().pipes()) {
            if (!r.core()) continue;
            n++;
            int in = r.mouth() == 0 ? 1 : -1;
            int[] m0 = r.at(r.mouth(), 0, 0), m1 = r.at(r.mouth(), 1, 1);
            double cx = (m0[0] + m1[0]) / 2.0 + 0.5, cy = (m0[1] + m1[1]) / 2.0 + 0.5, cz = (m0[2] + m1[2]) / 2.0 + 0.5;
            int[] ahead = r.at(r.mouth() - 7 * in, 0, 0);
            double ax = r.axis() == 0 ? ahead[0] + 0.5 : cx, az = r.axis() == 0 ? cz : ahead[2] + 0.5;
            shots.add(lookAt(ax, cy - 1.5, az, cx, cy, cz));
            names.add("sluice_" + n + "_front");
            double sx = r.axis() == 0 ? (m0[0] - 4 * in) + 0.5 : cx + 6, sz = r.axis() == 0 ? cz + 6 : (m0[2] - 4 * in) + 0.5;
            shots.add(lookAt(sx, cy - 1, sz, cx, cy - 1, cz));
            names.add("sluice_" + n + "_side");
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    /** In the world, after its fluids have ticked: each great pipe's core still water, no water outside its shell but ahead of the mouth. */
    private static void logSluices(IntegratedServer server) {
        ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
        if (lv == null) return;
        for (var r : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().pipes()) {
            if (!r.core()) continue;
            int in = r.mouth() == 0 ? 1 : -1, core = 0, leaks = 0, shell = 0;
            for (int k = 0; k <= 2; k++) for (int a = -2; a <= 3; a++) for (int b = -2; b <= 3; b++) {
                int[] q = r.at(r.mouth() + k * in, a, b);
                BlockPos p = new BlockPos(q[0], q[1], q[2]);
                if (!lv.hasChunkAt(p)) continue;
                boolean isCore = a >= 0 && a <= 1 && b >= 0 && b <= 1;
                if (k <= 1 && isCore && lv.getFluidState(p).isSource()) core++;
                if (lv.getBlockState(p).getBlock() == com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_PIPE_TROUGH.get()) shell++;
                if (!isCore && !lv.getFluidState(p).isEmpty()) leaks++;   // water beside, over, under or behind the pipe
            }
            McSlimeMod.LOGGER.info("[SLUICE] {} core sources {}/8 shell {} leaks {}", r, core, shell, leaks);
        }
    }

    private static void decorShots() {
        var lay = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get();
        var sc = new com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Sampler(lay);
        String[] kinds = {"SHELF_FUNGUS_", "KELP", "MEDALLION_"};
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        for (String kind : kinds) {
            java.util.List<int[]> cells = new java.util.ArrayList<>();   // x, y, z, module rank
            for (var m : lay.modules()) {
                if (m.zone() != com.pryuan.mcslime.world.labyrinth.LabyrinthZone.WATER) continue;
                int rank = m.name().equals("water_entry_cave") ? 2 : m.name().equals("water_corridor_entry") ? 1 : 0;
                for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) for (int y = m.y0(); y <= m.y1(); y++) {
                    var mt = sc.at(x, y, z);
                    if (mt != null && mt.name().startsWith(kind) && !(kind.equals("KELP") && mt.name().equals("KELP"))) cells.add(new int[]{x, y, z, rank});
                }
            }
            java.util.Map<int[], Integer> score = new java.util.HashMap<>();
            for (int[] c : cells) {
                int n = 0;
                for (int[] d : cells) if (Math.abs(d[0] - c[0]) <= 4 && Math.abs(d[1] - c[1]) <= 3 && Math.abs(d[2] - c[2]) <= 4) n++;
                score.put(c, n + 100 * c[3]);
            }
            cells.sort((a, b) -> score.get(b) - score.get(a));
            java.util.List<int[]> picked = new java.util.ArrayList<>();
            for (int[] c : cells) {
                if (picked.size() >= 2) break;
                if (picked.stream().anyMatch(q -> Math.abs(q[0] - c[0]) + Math.abs(q[2] - c[2]) < 12)) continue;
                var mt = sc.at(c[0], c[1], c[2]);
                int[][] dirs = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};   // N, E, S, W
                java.util.List<int[]> tries = new java.util.ArrayList<>();
                if (kind.equals("KELP")) for (int[] d : dirs) tries.add(new int[]{d[0], d[1], -1});
                else {
                    char w = mt.name().charAt(mt.name().length() - 1);
                    int[] toWall = dirs["NESW".indexOf(w)];
                    tries.add(new int[]{-toWall[0], -toWall[1], 0});
                }
                double[] cam = null;
                for (int[] t : tries) for (int dist = 5; dist >= 3 && cam == null; dist--) {
                    int ex = c[0] + t[0] * dist, ez = c[2] + t[1] * dist, ey = c[1] + t[2];
                    boolean clear = true;
                    for (int k = 1; k <= dist && clear; k++) clear = sc.at(c[0] + t[0] * k, ey, c[2] + t[1] * k) == null;
                    if (clear && sc.at(ex, ey - 1, ez) == null) cam = lookAt(ex + 0.5, ey + 0.1, ez + 0.5, c[0] + 0.5, c[1] + 0.5, c[2] + 0.5);
                }
                if (cam == null) continue;
                picked.add(c);
                shots.add(cam);
                names.add("decor_" + kind.toLowerCase(java.util.Locale.ROOT).replace("_", "") + "_" + picked.size() + "_" + c[0] + "_" + c[1] + "_" + c[2]);
                McSlimeMod.LOGGER.info("[DECOR] {} at {},{},{} score {} cam {}", kind, c[0], c[1], c[2], score.get(c), java.util.Arrays.toString(cam));
            }
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    private static synchronized void l1Extra() {
        if (l1Shots != null) return;
        if (System.getenv("MCSLIME_L6_SHOTS") != null) { l6Shots(); return; }
        String zoneSel = System.getenv("MCSLIME_ZONE_SHOTS");
        if (zoneSel != null && !zoneSel.isBlank()) { zoneShots(zoneSel); return; }
        String sets = System.getenv("MCSLIME_SHOT_SETS");
        if (sets == null || sets.isBlank()) { l1Main(); return; }
        java.util.List<double[]> all = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        for (String set : sets.split(",")) {
            set = set.trim();
            if (set.isEmpty()) continue;
            int colon = set.indexOf(':');
            String key = colon < 0 ? set : set.substring(0, colon), arg = colon < 0 ? "" : set.substring(colon + 1);
            var builder = SHOT_SETS.get(key);
            if (builder == null) {
                McSlimeMod.LOGGER.warn("[SETS] unknown shot set '{}' (known: {})", key, SHOT_SETS.keySet());
                continue;
            }
            l1Shots = null;
            l1Names = null;
            builder.accept(arg);
            if (l1Shots == null) continue;
            all.addAll(java.util.Arrays.asList(l1Shots));
            names.addAll(java.util.Arrays.asList(l1Names));
        }
        l1Shots = all.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
        McSlimeMod.LOGGER.info("[SETS] {} -> {} shots", sets, l1Shots.length);
    }

    /** The main Labyrinth set: the fixed L1 shots plus the ones found from the layout. */
    private static void l1Main() {
        var lay = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get();
        var sc = new com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Sampler(lay);
        java.util.List<double[]> shots = new java.util.ArrayList<>(java.util.Arrays.asList(L1_SHOTS));
        java.util.List<String> names = new java.util.ArrayList<>(java.util.Arrays.asList(L1_NAMES));
        var j = lay.pipeJoints().getFirst();
        shots.add(lookAt(j.x() + 9.5, j.y() - 3, j.z() + 9.5, j.x() + 1, j.y() + 1, j.z() + 1)); names.add("close_pipe_bend");
        int[] lily = null, coral = null, lamp = null;
        for (var m : lay.modules()) {
            if (m.zone() != com.pryuan.mcslime.world.labyrinth.LabyrinthZone.WATER || !m.kind().equals("hall")) continue;
            for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) for (int y = m.y0(); y <= m.y1(); y++) {
                var mat = sc.at(x, y, z);
                if (mat == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.GLILY_4 && lily == null) lily = new int[]{x, y, z};
                if (mat == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.CORAL_PINK && coral == null) coral = new int[]{x, y, z};
                if (mat == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.LAMP && lamp == null) {
                    // a lamp with open air between it and a camera 4 out toward the hall's middle
                    double ux = m.cx() - x, uz = m.cz() - z, ul = Math.max(1, Math.hypot(ux, uz));
                    boolean clear = true;
                    for (int k = 1; k <= 4 && clear; k++)
                        for (int dy = 1; dy <= 3; dy++)
                            if (sc.at((int) Math.floor(x + 0.5 + ux / ul * k), y + dy, (int) Math.floor(z + 0.5 + uz / ul * k)) != null) clear = false;
                    if (clear) lamp = new int[]{x, y, z, m.cx(), m.cz()};
                }
            }
        }
        if (lily != null) { shots.add(lookAt(lily[0] + 4.5, lily[1] + 3, lily[2] + 4.5, lily[0] + 0.5, lily[1], lily[2] + 0.5)); names.add("close_giant_lily"); }
        if (coral != null) { shots.add(lookAt(coral[0] + 3.5, coral[1] + 2.5, coral[2] + 3.5, coral[0] + 0.5, coral[1], coral[2] + 0.5)); names.add("close_coral"); }
        if (lamp != null) {
            // from the hall's middle side of the lamp, so the camera is never inside its wall
            double ux = lamp[3] - lamp[0], uz = lamp[4] - lamp[2], ul = Math.max(1, Math.hypot(ux, uz));
            shots.add(lookAt(lamp[0] + 0.5 + ux / ul * 4, lamp[1] + 2.5, lamp[2] + 0.5 + uz / ul * 4, lamp[0] + 0.5, lamp[1] + 0.4, lamp[2] + 0.5));
            McSlimeMod.LOGGER.info("[L1] lamp bloom shot at {}", java.util.Arrays.toString(lamp));
            names.add("close_lamp_bloom");
        }
        for (var l : lay.ledges()) {
            double ux = l.bx() - l.x(), uz = l.bz() - l.z(), ul = Math.max(1, Math.hypot(ux, uz));
            double ex = l.bx() + ux / ul * 12 + uz / ul * 6, ez = l.bz() + uz / ul * 12 - ux / ul * 6;
            shots.add(lookAt(ex + 0.5, l.floor() + 11, ez + 0.5, (l.x() + l.bx()) / 2.0 + 0.5, l.floor() + 2.5, (l.z() + l.bz()) / 2.0 + 0.5));
            names.add("close_bounce_ledge_" + l.island());
        }
        for (var w : lay.warps()) {
            if (w.name().endsWith("_to_sky") || w.name().startsWith("dream_west")) continue;
            shots.add(lookAt(w.x() + 4.5, w.y() + 3.5, w.z() + 4.5, w.x() + 0.5, w.y() + 1, w.z() + 0.5));
            names.add("close_warp_" + w.name());
        }
        for (var g : lay.bridgeGates()) {
            if (com.pryuan.mcslime.world.labyrinth.LabyrinthZone.at(g.x(), g.z()) != com.pryuan.mcslime.world.labyrinth.LabyrinthZone.SKY) continue;
            shots.add(lookAt(g.x() + g.front().dx * 16 + 6.5, g.y() + 6, g.z() + g.front().dz * 16 + 6.5, g.x() + 0.5, g.y() + 6, g.z() + 0.5));
            names.add("close_sky_temple_gate");
            break;
        }
        shots.add(lookAt(-240 + 52.5, 89, 10 + 12.5, -240 + 39, 90, 10.5)); names.add("close_dream_soil_edge");
        shots.add(lookAt(-222.5, 94.6, 30.5, -230.5, 92, 22.5)); names.add("close_dream_field");
        shots.add(lookAt(-193.5, 93.5, 15.5, -200.5, 91, 11.5)); names.add("close_dream_grass_edge");
        var bl = lay.ledges().getFirst();
        shots.add(lookAt(bl.bx() + 3.5, bl.floor() + 3.5, bl.bz() + 2.5, bl.bx() + 0.5, bl.floor() + 1, bl.bz() + 0.5)); names.add("close_bounce_bloom");
        // #91 round 3 (49 on): the 2x2 bounce bloom at rest and in its fling frames, the lamp bloom shut, the 3x3 portals
        double[] bloomEye = lookAt(bl.bx() + 1 + 3.6, bl.floor() + 4.2, bl.bz() + 1 + 2.4, bl.bx() + 1, bl.floor() + 1.4, bl.bz() + 1);
        for (int f = 0; f < 4; f++) { shots.add(bloomEye); names.add("r3_bounce_bloom_f" + f); }
        if (lamp != null) {
            double ux = lamp[3] - lamp[0], uz = lamp[4] - lamp[2], ul = Math.max(1, Math.hypot(ux, uz));
            shots.add(lookAt(lamp[0] + 0.5 + ux / ul * 1.9, lamp[1] + 1.2, lamp[2] + 0.5 + uz / ul * 1.9, lamp[0] + 0.5, lamp[1] + 0.45, lamp[2] + 0.5));
            names.add("r3_lamp_bud");
            shots.add(lookAt(lamp[0] + 0.5 + ux / ul * 1.9, lamp[1] + 1.2, lamp[2] + 0.5 + uz / ul * 1.9, lamp[0] + 0.5, lamp[1] + 0.45, lamp[2] + 0.5));
            names.add("r3_lamp_bloom_open");
        }
        for (var w : lay.warps()) {
            if (!w.name().startsWith("water") && !w.name().startsWith("sky")) continue;
            shots.add(lookAt(w.x() + 5.5, w.y() + 5, w.z() + 4.5, w.x() + 0.5, w.y() + 1, w.z() + 0.5));
            names.add("r3_warp_portal_" + w.name());
        }
        // round 5 (58 on): each portal's brick gate face-on from 11 blocks out, then the Waterworks gate with a player
        // figure (a mannequin, summoned for the shot) beside its door for scale
        for (var w : lay.warps()) {
            if (!w.name().startsWith("water") && !w.name().startsWith("sky")) continue;
            // the Sky Plaza's two gates face each other 10 apart: shoot each from the plaza between them, a little to the side
            double ox = w.opensNorthSouth() ? 0 : -Math.signum(w.x()) * 8, oz = w.opensNorthSouth() ? 11 : 4;
            shots.add(lookAt(w.x() + 0.5 + ox, w.y() + 4.5, w.z() + 0.5 + oz, w.x() + 0.5, w.y() + 4.4, w.z() + 0.5));
            names.add("r5_warp_gate_" + w.name());
        }
        for (var w : lay.warps()) {
            if (!w.name().startsWith("water")) continue;
            double ox = w.opensNorthSouth() ? 6 : 8, oz = w.opensNorthSouth() ? 8 : 6;
            shots.add(lookAt(w.x() + 0.5 + ox, w.y() + 3.5, w.z() + 0.5 + oz, w.x() + 0.5, w.y() + 4, w.z() + 0.5));
            names.add("r5_warp_gate_scale_" + w.name());
        }
        // #93 round 7 (62 on): each gate's island, hall or landing seen whole from fixed cameras (the same before and after
        // the gates moved to the middle), then every gate front-on and at an angle
        int dF = com.pryuan.mcslime.world.labyrinth.LabyrinthZone.DREAM.floor;
        double[][] isl = {{0, 80, 20, 30, 38}, {-165, dF, 20, 14, 17}, {-10, 79, 175, 7.5, 9}, {-300, 100, -230, 36, 40}, {-390, 96, 30, 34, 38}};
        String[] islN = {"sky_plaza", "dream_gate_landing", "water_gatehouse", "dream_north", "dream_west"};
        for (int k = 0; k < isl.length; k++) {
            double[] c = isl[k];
            shots.add(lookAt(c[0] + 0.5 + c[3], c[1] + c[4], c[2] + 0.5 + c[3], c[0] + 0.5, c[1] + 1, c[2] + 0.5));
            names.add("r7_island_" + islN[k]);
        }
        for (var w : lay.warps()) {
            // the Sky pair: from outside, not through the other; the arrival caves' return gates from the arrival side
            // (their backs are close to the cave wall, round 9)
            double sg = w.name().startsWith("sky") ? Math.signum(w.x()) : w.name().endsWith("_entry") ? -1 : 1;
            double fx = w.opensNorthSouth() ? 0 : sg, fz = w.opensNorthSouth() ? sg : 0, ux = w.opensNorthSouth() ? 1 : 0, uz = w.opensNorthSouth() ? 0 : 1;
            shots.add(lookAt(w.x() + 0.5 + fx * 12, w.y() + 2.62, w.z() + 0.5 + fz * 12, w.x() + 0.5, w.y() + 4, w.z() + 0.5));   // round 14: 12 off, the whole ring
            names.add("r7_gate_front_" + w.name());
            shots.add(lookAt(w.x() + 0.5 + fx * 10 + ux * 8, w.y() + 6, w.z() + 0.5 + fz * 10 + uz * 8, w.x() + 0.5, w.y() + 3.5, w.z() + 0.5));
            names.add("r7_gate_oblique_" + w.name());
            // round 12 (the empty ring): close up at eye height, and straight from the side
            shots.add(lookAt(w.x() + 0.5 + fx * 7, w.y() + 2.62, w.z() + 0.5 + fz * 7, w.x() + 0.5, w.y() + 4, w.z() + 0.5));
            names.add("r12_gate_near_" + w.name());
            shots.add(lookAt(w.x() + 0.5 + ux * 11 + fx * 0.6, w.y() + 2.62, w.z() + 0.5 + uz * 11 + fz * 0.6, w.x() + 0.5, w.y() + 4, w.z() + 0.5));
            names.add("r12_gate_side_" + w.name());
            // round 15: the threshold, close at eye height looking down at it
            shots.add(lookAt(w.x() + 0.5 + fx * 3.5, w.y() + 2.62, w.z() + 0.5 + fz * 3.5, w.x() + 0.5, w.y() + 0.6, w.z() + 0.5));
            names.add("r15_gate_floor_" + w.name());
        }
        // #103 moss: the mossiest spots of the Waterworks and the Terrarium (and the Core's planters), from 6 off at eye
        // height, the same before and after the moss grows
        int[][] moss = {{-148, 79, 417, 6, 0}, {187, 86, -196, 0, 6}, {3, 60, -215, 5, 5}};
        String[] mossN = {"water", "terrarium", "core"};
        for (int k = 0; k < moss.length; k++) {
            int[] m = moss[k];
            shots.add(lookAt(m[0] + 0.5 + m[3], m[1] + 2.62, m[2] + 0.5 + m[4], m[0] + 0.5, m[1] + 1.2, m[2] + 0.5));
            names.add("r16_moss_" + mossN[k]);
        }
        // #103 SR2 footage review fixes, the same spot before and after: green in the Lava Depths, moss by the
        // Waterworks' pools, a Dream Land path meeting its grass bed
        int[][] fix = {{161, 70, 22, -7, 0}, {-137, 79, 438, 7, 0}, {-379, 96, 38, -7, 0}};
        String[] fixN = {"lava_green", "water_wet_moss", "dream_curb"};
        for (int k = 0; k < fix.length; k++) {
            int[] m = fix[k];
            shots.add(lookAt(m[0] + 0.5 + m[3], m[1] + 2.62, m[2] + 0.5 + m[4], m[0] + 0.5, m[1] + 0.6, m[2] + 0.5));
            names.add("r18_fix_" + fixN[k]);
        }
        // #103 clean centres: the Terrarium's plaza, a Terrarium wall foot, the Core's aisle
        int[][] cln = {{151, 87, -189, 7, 0}, {204, 86, -206, 0, 7}, {1, 60, -182, 7, 0}};
        String[] clnN = {"terrarium_plaza", "terrarium_wall_foot", "core_aisle"};
        for (int k = 0; k < cln.length; k++) {
            int[] m = cln[k];
            shots.add(lookAt(m[0] + 0.5 + m[3], m[1] + 2.62, m[2] + 0.5 + m[4], m[0] + 0.5, m[1] + 0.6, m[2] + 0.5));
            names.add("r19_clean_" + clnN[k]);
        }
        // Terrarium hill prototype (layered terrain): two overviews, the bridge's approach, the walk toward the terraces,
        // the terrace stair from its foot, the sunken court from its rim and from its floor, and the hill side-on
        double[][] hill = {
                {292, 132, -112, 214, 86, -196}, {300, 128, -292, 210, 88, -196},
                {164, 88.62, -190.5, 205, 92, -196}, {234.5, 89.62, -200.5, 222, 98, -232},
                {217.5, 90.62, -217.5, 217.5, 101, -240}, {217.5, 90.62, -164.5, 219, 78, -146},
                {213.5, 80.62, -146.5, 226, 84, -156}, {310, 88, -190, 205, 80, -190}};
        String[] hillN = {"overview_se", "overview_ne", "bridge_approach", "walk_to_terraces",
                "terrace_stair", "court_rim", "court_floor", "side_east"};
        for (int k = 0; k < hill.length; k++) {
            double[] m = hill[k];
            shots.add(lookAt(m[0], m[1], m[2], m[3], m[4], m[5]));
            names.add("r20_hill_" + hillN[k]);
        }
        // what the Terrarium sees of its neighbours (user: the other zones seen from the Terrarium must look good), from
        // the top terrace and the court's rim; and the Lava Depths' gorge from inside and its outside from the air
        double[][] view = {
                {226.5, 103.62, -235.5, 290, 65, 10}, {226.5, 103.62, -235.5, 150, 90, -80}, {226.5, 103.62, -235.5, 10, 70, -215},
                {217.5, 88.62, -161.5, 290, 62, 10}, {217.5, 88.62, -161.5, 150, 90, -80},
                {318, 64.62, 9.5, 282, 55, 8}, {340, 110, -60, 280, 60, 30}};
        String[] viewN = {"hilltop_to_lava", "hilltop_to_pipes", "hilltop_to_core", "rim_to_lava", "rim_to_pipes",
                "lava_gorge", "lava_outside"};
        for (int k = 0; k < view.length; k++) {
            double[] m = view[k];
            shots.add(lookAt(m[0], m[1], m[2], m[3], m[4], m[5]));
            names.add("r21_view_" + viewN[k]);
        }
        // layered terrain in the other zones: the Waterworks' sunken pool, balcony and glass tube, Dream Land's mounds,
        // colonnade and amethyst basin, the Core's gallery and glass band
        double[][] layCam = {
                {-120, 82, 272, -150, 70, 262}, {-122, 82, 250, -150, 81, 282}, {-140, 80.62, 370, -140, 80, 340},
                {-190, 130, 60, -240, 92, 10}, {-215, 103, 32, -240, 92, 10}, {-252, 100, 40, -244, 86, 24},
                {0, 61.62, -205, 0, 77, -236}, {55, 118, -150, 0, 82, -215}, {110, 75, -40, 150, 70, -80},
                // #110 follow-ups: the Terrarium's cobalt court from above and from its floor, ruby grass at the Lava floor's steps
                {203, 102, -136, 219, 80, -149}, {208, 81.62, -149, 228, 85, -150}, {303.5, 64.12, 27.5, 308.5, 62, 33.5},
                // the Lava Depths' great pipes: the pipe bridge over the river from its south end, the spout from the side (east, below its axis)
                {314, 64.62, 22, 307.5, 60, 8}, {306, 67.5, 9, 293.5, 69.5, 4.5},
                // the Lava arrival cave's spout from the side (south, below its axis); the great cave's broken grey-blue bridge
                {306, 76, 236, 310, 78.5, 225.5}, {319, 70, 9.5, 312.5, 60, 9.5},
                // the arrival cave's lava statue and its basins, three-quarter front
                {299, 82, 226.5, 290.5, 79.5, 226.5},
                // the live spouts from the front at an angle (the lava between its curbs): the great cave's, the arrival cave's, the statue's stair
                {298.5, 72, 14, 293.5, 69.5, 8}, {303, 80, 230, 308.5, 77.5, 225.5}, {297, 82, 231, 292, 78, 226.5},
                // the Waterworks arrival cave's three sluices from across the cave, its portal head-on from the cave
                // (nothing in front of it), and each sluice from the front at an angle (its water between its curbs)
                {-149, 85, 434.5, -129, 87, 434.5}, {-140, 84, 432, -140, 82, 450},
                {-137, 88, 442, -130, 85.5, 437.5}, {-137, 88, 439, -130, 85.5, 434.5}, {-137, 88, 436, -130, 85.5, 431.5},
                // all three sluices at once, ~8 out and ~45 degrees to the wall: rings, openings, troughs and falls
                {-138, 89, 443, -130, 85, 434.5}};
        String[] layN = {"water_pool", "water_balcony", "water_tube", "dream_over", "dream_walk", "dream_basin",
                "core_gallery", "core_outside", "pipes_outside", "court_hi", "court_lo", "lava_cracks",
                "lava_pipe_bridge", "lava_spout_pipe",
                "lava_arrival_spout", "lava_broken_bridge", "lava_arrival_statue",
                "lava_spout_close", "lava_arrival_spout_close", "lava_statue_side",
                "water_sluices", "water_portal_front", "water_sluice1_side", "water_sluice2_side", "water_sluice3_side", "water_sluices_45"};
        for (int k = 0; k < layCam.length; k++) {
            double[] m = layCam[k];
            shots.add(lookAt(m[0], m[1], m[2], m[3], m[4], m[5]));
            names.add("r22_layers_" + layN[k]);
        }
        // #93 round 8 audit: what a player sees standing in each room of every zone but the Sky, from the room's first
        // spawn anchor (floor, headroom checked) at eye height toward the room's middle; plus a second look the other way
        java.util.Set<String> seenRoom = new java.util.HashSet<>();
        var sampler = new com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Sampler(lay);
        // rooms whose every anchor is boxed in keep their first one (the Waterworks junction is small)
        java.util.Map<String, com.pryuan.mcslime.world.labyrinth.SpawnAnchor> firstOf = new java.util.LinkedHashMap<>();
        java.util.Set<String> anyClear = new java.util.HashSet<>();
        for (var a : lay.spawnAnchors()) {
            firstOf.putIfAbsent(a.room(), a);
            boolean bx = false;
            for (int dx = -1; dx <= 1 && !bx; dx++) for (int dz = -1; dz <= 1 && !bx; dz++) for (int dy = 1; dy <= 2 && !bx; dy++) {
                var c = sampler.at(a.x() + dx, a.y() + dy, a.z() + dz);
                bx = c != null && !c.passable();
            }
            if (!bx) anyClear.add(a.room());
        }
        for (var a : lay.spawnAnchors()) {
            if (a.zone() == com.pryuan.mcslime.world.labyrinth.LabyrinthZone.SKY || seenRoom.contains(a.room())) continue;
            // round 11: skip an anchor with leaves or rock right round the lens (dream_central_in looked into a canopy)
            boolean boxed = false;
            for (int dx = -1; dx <= 1 && !boxed; dx++) for (int dz = -1; dz <= 1 && !boxed; dz++) for (int dy = 1; dy <= 2 && !boxed; dy++) {
                var c = sampler.at(a.x() + dx, a.y() + dy, a.z() + dz);
                boxed = c != null && !c.passable();
            }
            if (boxed && (anyClear.contains(a.room()) || firstOf.get(a.room()) != a)) continue;
            seenRoom.add(a.room());
            var mod = lay.modules().stream().filter(m -> m.name().equals(a.room())).findFirst().orElse(null);
            double tx = mod != null ? mod.cx() + 0.5 : a.x() + 10.5, tz = mod != null ? mod.cz() + 0.5 : a.z() + 0.5;
            if (Math.hypot(tx - a.x() - 0.5, tz - a.z() - 0.5) < 4) { tx = a.x() + 12.5; }
            double ex = a.x() + 0.5, ey = a.y() + 1.62, ez = a.z() + 0.5;
            String zn = a.zone().name().toLowerCase(java.util.Locale.ROOT);
            // round 9 ("cameras that look at walls"): turn each look toward the clearest line of sight near it
            double[] in = clearLook(sampler, ex, ey, ez, Math.atan2(tz - ez, tx - ex));
            double[] outL = clearLook(sampler, ex, ey, ez, Math.atan2(ez - tz, ex - tx));
            shots.add(lookAt(ex, ey, ez, ex + in[0] * 12, ey - 0.8, ez + in[1] * 12)); names.add("r8_" + zn + "_" + a.room() + "_in");
            shots.add(lookAt(ex, ey, ez, ex + outL[0] * 12, ey - 0.8, ez + outL[1] * 12)); names.add("r8_" + zn + "_" + a.room() + "_out");
        }
        // #93 round 10: walking Dream Land's main paths at eye level: on each big island, the path cell farthest out
        // (two thirds of the way to the rim) in the direction that sees furthest, looking along it to the middle
        for (String dIsl : new String[]{"dream_central", "dream_north", "dream_west"}) {
            var mod = lay.modules().stream().filter(m -> m.name().equals(dIsl)).findFirst().orElse(null);
            if (mod == null) continue;
            double R = Math.min(mod.x1() - mod.x0(), mod.z1() - mod.z0()) / 2.0, best = -1; double[] pick = null;
            for (int k = 0; k < 16; k++) {
                double ang = k * Math.PI / 8;
                for (double r = R * 0.75; r >= R * 0.4; r -= 1) {
                    int x = (int) Math.floor(mod.cx() + 0.5 + Math.cos(ang) * r), z = (int) Math.floor(mod.cz() + 0.5 + Math.sin(ang) * r);
                    int y = mod.y1();
                    while (y > mod.y0() && (sampler.at(x, y, z) == null || sampler.at(x, y, z).passable())) y--;
                    var fl = sampler.at(x, y, z);
                    if (fl == null || fl.name().equals("MOSS") || fl.name().equals("SOIL") || fl.name().equals("RAINBOW_GRASS")
                            || fl.name().startsWith("FALL") || fl.name().equals("WATER")) continue;
                    if (sampler.at(x, y + 1, z) != null && !sampler.at(x, y + 1, z).passable() || sampler.at(x, y + 2, z) != null && !sampler.at(x, y + 2, z).passable()) continue;
                    double ex = x + 0.5, ey = y + 1.62, ez = z + 0.5;
                    double want = Math.atan2(mod.cz() + 0.5 - ez, mod.cx() + 0.5 - ex);
                    int d = 0;
                    while (d < 40) {
                        var m = sampler.at((int) Math.floor(ex + Math.cos(want) * (d + 1) * 0.5), (int) Math.floor(ey), (int) Math.floor(ez + Math.sin(want) * (d + 1) * 0.5));
                        if (m != null && !m.passable()) break;
                        d++;
                    }
                    if (d > best) { best = d; pick = new double[]{ex, ey, ez, want}; }
                    break;
                }
            }
            if (pick == null) continue;
            shots.add(lookAt(pick[0], pick[1], pick[2], pick[0] + Math.cos(pick[3]) * 12, pick[1] - 0.6, pick[2] + Math.sin(pick[3]) * 12));
            names.add("r8_dream_path_" + dIsl);
        }
        // round 8 exit gates: where the Twin gordo's and the Sloomber gordo's gates land in the overworld (the camera is
        // placed from the landing worked out in the running world, see tickStageRouteAM4)
        shots.add(new double[]{0, 0, 0, 0, 12}); names.add("r8_land_rainbow_fields");
        shots.add(new double[]{0, 0, 0, 0, 12}); names.add("r8_land_ranch");
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
        for (int k = L1_SHOTS.length; k < l1Shots.length; k++)
            McSlimeMod.LOGGER.info("[L1] extra shot {} {} {}", k + 1, l1Names[k], java.util.Arrays.toString(l1Shots[k]));
    }

    /**
     * Material review shots in each zone's own fog and light (MCSLIME_CAPTURE_STAGE=labyrinth_l1 with
     * MCSLIME_ZONE_SHOTS=plants or rock). plants: a 5x5 test patch laid on a clear floor at a spawn anchor of the zone
     * (Terrarium moss and a cobalt grass bush in the Terrarium, lilac moss in the Waterworks, ruby grass in the Lava
     * Depths), one close and one wide look each. rock: from a Lava Depths anchor next to lava, the nearest wall of each
     * cave rock (CAVE_ROCK, CAVE_ROCK_LIGHT), close and wide.
     */
    private static final java.util.Map<String, java.util.function.Consumer<ServerLevel>> ZONE_PREP = new java.util.HashMap<>();

    private static void zoneShots(String what) {
        var lay = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get();
        var smp = new com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Sampler(lay);
        java.util.List<double[]> shots = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        java.util.function.Predicate<com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat> open = m -> m == null || m.passable();
        if (what.contains("plants")) {
            Object[][] want = {{com.pryuan.mcslime.world.labyrinth.LabyrinthZone.TERRARIUM, "terrarium_moss"},
                    {com.pryuan.mcslime.world.labyrinth.LabyrinthZone.WATER, "lilac_moss"},
                    {com.pryuan.mcslime.world.labyrinth.LabyrinthZone.LAVA, "ruby_grass"},
                    {com.pryuan.mcslime.world.labyrinth.LabyrinthZone.TERRARIUM, "cobalt_grass"}};
            java.util.List<int[]> used = new java.util.ArrayList<>();
            for (Object[] w : want) {
                var zone = (com.pryuan.mcslime.world.labyrinth.LabyrinthZone) w[0];
                String kind = (String) w[1];
                int[] pick = null;
                double[] cam = null;
                for (var a : lay.spawnAnchors()) {
                    if (a.zone() != zone) continue;
                    if (used.stream().anyMatch(u -> Math.abs(u[0] - a.x()) + Math.abs(u[2] - a.z()) < 16)) continue;
                    boolean ok = true;
                    for (int dx = -1; dx <= 1 && ok; dx++) for (int dz = -1; dz <= 1 && ok; dz++) {
                        ok = !open.test(smp.at(a.x() + dx, a.y() - 1, a.z() + dz))
                                && open.test(smp.at(a.x() + dx, a.y(), a.z() + dz)) && open.test(smp.at(a.x() + dx, a.y() + 1, a.z() + dz));
                    }
                    if (!ok) continue;
                    int best = 0; int[] bd = null;           // the direction with the longest clear eye-level line (for the wide shot)
                    for (int[] d : dirs) {
                        int n = 0;
                        while (n < 12 && open.test(smp.at(a.x() + d[0] * (n + 1), a.y() + 1, a.z() + d[1] * (n + 1)))
                                && open.test(smp.at(a.x() + d[0] * (n + 1), a.y() + 2, a.z() + d[1] * (n + 1)))) n++;
                        if (n > best) { best = n; bd = d; }
                    }
                    if (best < 4) continue;
                    pick = new int[]{a.x(), a.y(), a.z()};
                    cam = new double[]{bd[0], bd[1], best};
                    break;
                }
                if (pick == null) { McSlimeMod.LOGGER.info("[ZONE] no clear spot for {} in {}", kind, zone); continue; }
                used.add(pick);
                final int px = pick[0], py = pick[1], pz = pick[2];
                double dx = cam[0], dz = cam[1], far = Math.min(cam[2], 10);
                double len = Math.hypot(dx, dz);
                double ux = dx / len, uz = dz / len;
                shots.add(lookAt(px + 0.5 + ux * 3.6, py + 1.9, pz + 0.5 + uz * 3.6, px + 0.5, py + 0.2, pz + 0.5));
                names.add("zone_" + kind + "_close");
                shots.add(lookAt(px + 0.5 + ux * far, py + 1.62, pz + 0.5 + uz * far, px + 0.5, py + 0.4, pz + 0.5));
                names.add("zone_" + kind + "_wide");
                java.util.function.Consumer<ServerLevel> prep = lv -> {
                    java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                            net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(id)).defaultBlockState();
                    for (int ix = -2; ix <= 2; ix++) for (int iz = -2; iz <= 2; iz++) {
                        BlockPos f = new BlockPos(px + ix, py - 1, pz + iz), up = f.above();
                        switch (kind) {
                            case "terrarium_moss", "lilac_moss" -> {
                                lv.setBlock(f, b.apply("labyrinth_" + kind), 2);
                                if (iz >= 1) lv.setBlock(up, b.apply("labyrinth_" + kind + "_carpet"), 2);
                            }
                            case "ruby_grass" -> {
                                if (((ix * 3 + iz * 5) & 3) != 3) lv.setBlock(up, b.apply("labyrinth_ruby_grass"), 2);
                            }
                            default -> {
                                lv.setBlock(f, b.apply("labyrinth_cobalt_grass"), 2);
                                if (ix <= -1 && iz <= -1) lv.setBlock(up, b.apply("labyrinth_cobalt_leaves"), 2);
                                if (ix == -2 && iz == -2) lv.setBlock(up.above(), b.apply("labyrinth_cobalt_leaves"), 2);
                            }
                        }
                    }
                    McSlimeMod.LOGGER.info("[ZONE] {} patch at {} {} {}", kind, px, py, pz);
                };
                ZONE_PREP.put("zone_" + kind + "_close", prep);
                ZONE_PREP.put("zone_" + kind + "_wide", prep);
            }
        }
        if (what.contains("rock")) {
            var LAVA = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.LAVA;
            com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat[] mats = {com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.CAVE_ROCK, com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat.CAVE_ROCK_LIGHT};
            String[] rn = {"ember", "ember_light"};
            for (int k = 0; k < 2; k++) {
                double bestScore = -1; double[] close = null, wide = null; String at = "";
                int tried = 0;
                for (var a : lay.spawnAnchors()) {
                    if (a.zone() != com.pryuan.mcslime.world.labyrinth.LabyrinthZone.LAVA) continue;
                    tried++;
                    for (int[] d : dirs) {
                        int n = 1;                              // the wall at head height and above (ledges below are skipped)
                        while (n <= 14 && open.test(smp.at(a.x() + d[0] * n, a.y() + 2, a.z() + d[1] * n))
                                && open.test(smp.at(a.x() + d[0] * n, a.y() + 3, a.z() + d[1] * n))) n++;
                        if (n < 3 || n > 14) continue;
                        int wx = a.x() + d[0] * n, wz = a.z() + d[1] * n;
                        int tall = 0;
                        for (int y = a.y() - 1; y <= a.y() + 8; y++) if (smp.at(wx, y, wz) == mats[k]) tall++;
                        if (tall < 3) continue;
                        int lavaSeen = 0;                       // lava on the floor between the camera and the wall, or beside it
                        for (int s = 0; s <= n; s++) for (int side = -3; side <= 3; side++) for (int y = a.y() - 4; y <= a.y(); y++)
                            if (smp.at(a.x() + d[0] * s + d[1] * side, y, a.z() + d[1] * s + d[0] * side) == LAVA) { lavaSeen++; break; }
                        int back = 0;
                        while (back < 9 && open.test(smp.at(a.x() - d[0] * (back + 1), a.y() + 1, a.z() - d[1] * (back + 1)))
                                && open.test(smp.at(a.x() - d[0] * (back + 1), a.y() + 2, a.z() - d[1] * (back + 1)))) back++;
                        double score = tall * 2 + lavaSeen * 4 + back + (a.nearLava() ? 6 : 0);
                        if (score > bestScore) {
                            bestScore = score;
                            double cx = a.x() + 0.5, cz = a.z() + 0.5, tx = wx + 0.5, tz = wz + 0.5;
                            double cd = Math.max(0, n - 3.0);
                            close = lookAt(cx + d[0] * cd, a.y() + 1.62, cz + d[1] * cd, tx, a.y() + 2.6, tz);
                            wide = lookAt(cx - d[0] * back, a.y() + 2.4, cz - d[1] * back, tx, a.y() + 2.0, tz);
                            at = a.room() + " " + a.x() + " " + a.y() + " " + a.z() + " n " + n + " tall " + tall + " lava " + lavaSeen + " back " + back;
                        }
                    }
                }
                McSlimeMod.LOGGER.info("[ZONE] rock {}: {} Lava anchors tried, best {}", rn[k], tried, bestScore);
                if (close == null) { McSlimeMod.LOGGER.info("[ZONE] no lava-lit {} wall", rn[k]); continue; }
                McSlimeMod.LOGGER.info("[ZONE] rock {} from {}", rn[k], at);
                shots.add(close); names.add("zone_rock_" + rn[k] + "_close");
                shots.add(wide); names.add("zone_rock_" + rn[k] + "_wide");
            }
        }
        l1Shots = shots.toArray(new double[0][]);
        l1Names = names.toArray(new String[0]);
    }

    private static void tickStageRouteAM4(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            // labyrinth_l1 (L6 shots and the rest) at a held Rainbow Island clock, as labyrinth_sky_light: MCSLIME_SL_TIME
            // (12800 dusk, 18000 midnight); unset, the clock is left as it was (runs from the new world's start)
            String tm = System.getenv("MCSLIME_SL_TIME");
            if ("labyrinth_l1".equals(CAPTURE_STAGE) && tm != null && !tm.isBlank()) {
                server.getCommands().performPrefixedCommand(src, "time set " + tm.trim());
                server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
                McSlimeMod.LOGGER.info("[L1] clock held at {}", tm.trim());
            }
        });
        if (System.getenv("MCSLIME_STRAND_JUMP") != null && "labyrinth_l1".equals(CAPTURE_STAGE)) { tickStrandJump(mc, server, t); return; }
        if (t < 20) return;
        String sel = System.getenv("MCSLIME_M4_SHOTS");
        boolean l1 = "labyrinth_l1".equals(CAPTURE_STAGE);
        if (l1) l1Extra();
        double[][] shots = l1 ? l1Shots : M4_SHOTS;
        String[] names = l1 ? l1Names : M4_NAMES;
        java.util.List<Integer> order = new java.util.ArrayList<>();
        String match = System.getenv("MCSLIME_M4_MATCH");   // a name regex instead of indices (indices shift)
        if (match != null && !match.isBlank()) {
            java.util.regex.Pattern pm = java.util.regex.Pattern.compile(match);
            for (int k = 0; k < shots.length; k++) if (pm.matcher(names[k]).find()) order.add(k);
        } else if (sel == null || sel.isBlank()) for (int k = 0; k < shots.length; k++) order.add(k);
        else for (String part : sel.split(",")) order.add(Integer.parseInt(part.trim()) - 1);
        int n = (t - 20) / M4_STEP, local = (t - 20) % M4_STEP;
        if (n >= order.size()) {
            if (local == 0) mc.stop();
            return;
        }
        final int i = order.get(n);
        double[] c = shots[i];
        String name = (l1 ? "labyrinth_l1_" : "route_a_m4_") + String.format("%02d", i + 1) + "_" + names[i];
        if (local == 60 && name.contains("_verify_yolky_")) server.execute(() -> {   // labyrinth session: a still Yolky on its fixed point
            String[] q = name.split("_");
            int qx = Integer.parseInt(q[q.length - 3]), qy = Integer.parseInt(q[q.length - 2]), qz = Integer.parseInt(q[q.length - 1]);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), String.format(java.util.Locale.ROOT,
                    "execute in mcslime:grey_labyrinth run summon mcslime:yolky_slime %d %d %d {NoAI:1b,PersistenceRequired:1b}", qx, qy, qz));
        });
        if (local == 0 && name.contains("r8_land_")) server.execute(() -> {
            // what the player sees on arrival (round 10): standing on the landing at eye height, looking south over it
            var land = com.pryuan.mcslime.block.LabyrinthWarpPadBlock.landing(server, name.endsWith("ranch")
                    ? com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Warp.EXIT_RANCH : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Warp.EXIT_RAINBOW);
            double[] e = lookAt(land.floor().getX() + 0.5, land.floor().getY() + 2.62, land.floor().getZ() + 0.5,
                    land.floor().getX() + 0.5, land.floor().getY() + 1.4, land.floor().getZ() + 12.5);
            System.arraycopy(e, 0, c, 0, 5);
            McSlimeMod.LOGGER.info("[L1] {} lands at {}", name, land.floor());
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    String.format(java.util.Locale.ROOT, "execute in minecraft:overworld run tp @a %.1f %.1f %.1f %.1f %.1f", c[0], c[1], c[2], c[3], c[4]));
        });
        else if (local == 0) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                String.format(java.util.Locale.ROOT, "execute in mcslime:grey_labyrinth run tp @a %.1f %.1f %.1f %.1f %.1f", c[0], c[1], c[2], c[3], c[4])));
        if (local == 0 && name.contains("_wg_")) com.pryuan.mcslime.client.render.LabyrinthWaterGateRenderer.captureOpen =   // 光影 session: water gate shots
                name.endsWith("_open") ? 1F : name.endsWith("_half") ? 0.5F : name.endsWith("_shut") ? 0F : -1F;
        if (local == 260) server.execute(() -> {
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            if (lv == null) { McSlimeMod.LOGGER.info("[M4] {} labyrinth NOT loaded", name); return; }
            int present = 0, expected = 0;
            java.util.Map<String, Integer> missing = new java.util.TreeMap<>();
            for (var m : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().mechs()) {
                if (Math.abs(m.x() - c[0]) > 40 || Math.abs(m.z() - c[2]) > 40) continue;
                BlockPos p = new BlockPos(m.x(), m.y(), m.z());
                if (!lv.hasChunkAt(p)) continue;
                expected++;
                var st = lv.getBlockState(p);
                boolean ok = st.getBlock() != net.minecraft.world.level.block.Blocks.AIR;
                if (ok) present++; else missing.merge(m.kind().name(), 1, Integer::sum);
                if (m.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.ORB
                        && lv.getBlockEntity(p) instanceof com.pryuan.mcslime.block.LightOrbBlockEntity orb)
                    McSlimeMod.LOGGER.info("[M4] {} orb gate={}", name, orb.getGateId());
            }
            int hx = (int) Math.floor(c[0]), hz = (int) Math.floor(c[2]);
            int mb = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, hx, hz);
            int ws = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, hx, hz);
            var biome = lv.getBiome(BlockPos.containing(c[0], c[1], c[2])).unwrapKey().map(k -> k.identifier().getPath()).orElse("?");
            McSlimeMod.LOGGER.info("[M4] {} biome={} mechs {}/{} missing={} MOTION_BLOCKING={} WORLD_SURFACE={} light@eye={}", name, biome,
                    present, expected, missing, mb, ws, lv.getMaxLocalRawBrightness(BlockPos.containing(c[0], c[1], c[2])));
        });
        if (local == 262 && ZONE_PREP.containsKey(names[i])) server.execute(() -> {
            ServerLevel zl = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            if (zl != null) ZONE_PREP.get(names[i]).accept(zl);
        });
        if (local == 280) setCamera(server, c[0], c[1], c[2], (float) c[3], (float) c[4]);
        // lamp blooms open for a player nearby; the spectator camera does not count, so open them for the shot
        if (local == 330 && name.contains("lamp_bloom")) server.execute(() -> {
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            if (lv != null) McSlimeMod.LOGGER.info("[L1] lamp blooms opened: {}",
                    com.pryuan.mcslime.block.LabyrinthLampBloomBlock.wakeAround(lv, BlockPos.containing(c[0], c[1], c[2])));
        });
        // round 3: hold the bounce bloom in a fling frame (set straight, no scheduled tick moves it on)
        if (local == 330 && name.contains("r3_bounce_bloom_f")) server.execute(() -> {
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            var bl = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().ledges().getFirst();
            BlockPos o = new BlockPos(bl.bx(), bl.floor() + 1, bl.bz());
            var st = lv == null ? null : lv.getBlockState(o);
            if (st != null && st.getBlock() instanceof com.pryuan.mcslime.block.LabyrinthBounceBloomBlock)
                lv.setBlock(o, st.setValue(com.pryuan.mcslime.block.LabyrinthBounceBloomBlock.FLING, name.charAt(name.length() - 1) - '0'), 2);
            McSlimeMod.LOGGER.info("[L1] bloom {} at {} = {}", name, o, st);
        });
        // round 5: a player-sized mannequin on the floor in front of the gate's west column, for scale
        if (local == 300 && name.contains("r5_warp_gate_scale_")) server.execute(() -> {
            var w = com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().warps().stream()
                    .filter(v -> name.endsWith(v.name())).findFirst().orElse(null);
            if (w == null) return;
            double mx = w.x() + 0.5 + (w.opensNorthSouth() ? -2 : 1), mz = w.z() + 0.5 + (w.opensNorthSouth() ? 1 : -2);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), String.format(java.util.Locale.ROOT,
                    "execute in mcslime:grey_labyrinth run summon minecraft:mannequin %.1f %d %.1f {Rotation:[150f,0f]}", mx, w.y() + 1, mz));
            McSlimeMod.LOGGER.info("[L1] mannequin for scale at {} {} {}", mx, w.y() + 1, mz);
        });
        if (local == 350 && name.contains("sluice_")) server.execute(() -> logSluices(server));
        if (local == 360) grab(mc, name + ".png");
        // L6 Strand court: the windmill shots also grabbed 0.75, 1.5 and 2.25 s before, to show the blades turn
        if ((local == 315 || local == 330 || local == 345) && name.contains("strand_mill")) grab(mc, name + "_t" + local + ".png");
        // collector_gate_gif: _fill lights a wedge every 10 ticks from 290 (frame after each); _open feeds it full at 292, frames every 4
        if (name.contains("_cgg_") && name.endsWith("_fill") && local >= 290 && local <= 360 && (local - 290) % 10 == 0) {
            int w = (local - 290) / 10;
            server.execute(() -> collectorGateFeed(server, name.substring(name.indexOf("cgg_")), w));
        }
        if (name.contains("_cgg_") && name.endsWith("_fill") && local >= 295 && local <= 375 && (local - 295) % 10 == 0)
            grab(mc, name + String.format("_%03d.png", local));
        if (name.contains("_cgg_") && name.endsWith("_open") && local == 292)
            server.execute(() -> collectorGateFeed(server, name.substring(name.indexOf("cgg_")), 8));
        if (name.contains("_cgg_") && name.endsWith("_open") && local >= 286 && local <= 378 && (local - 286) % 4 == 0)
            grab(mc, name + String.format("_%03d.png", local));
    }

    // ---- Sky-lighting session (night plan C): MCSLIME_CAPTURE_STAGE=labyrinth_sky_light, MCSLIME_SL_SHOTS=1,5,... picks a
    // subset. Ring-wall views with a near and a far wall (C1), y 120 and y 50 over the cloud sea (C2), an SR2 104/105-like
    // look across the clouds, a Sky lamp, and the five other zones (C3). Each shot also writes <name>.rays.csv: for a
    // 64x36 grid of screen points, the distance and block a ray from the camera hits, so the sheet can compare walls
    // by measured distance.
    private static final String[] SL_NAMES = {"wall_pair_north", "wall_pair_east", "wall_pair_west", "high_y120", "low_y50",
            "sr2_cloud_view", "lamp", "zone_core_hall", "zone_lava_hub", "zone_water_hub", "zone_dream_central", "zone_terrarium_outside",
            "across_clouds", "l6_overview_se", "l6_cloud_sea_pillars"};
    private static double[][] slShots;
    private static final int SL_STEP = 380;

    private static synchronized double[][] slShots() {
        if (slShots != null) return slShots;
        slShots = new double[][]{
                lookAt(12.5, 92, -97.5, -92, 97, -113), lookAt(126.5, 94, 10.5, 133, 97, -96), lookAt(-106.5, 94, 40.5, -114, 97, -66),
                lookAt(10.5, 120, 74.5, 0, 108, -60), lookAt(10.5, 50, 74.5, 0, 60, -60),
                lookAt(-20.5, 84, 60.5, -110, 80, -30), {0.5, 90, 0.5, 180, 10},
                {0.5, 64, -200.5, 180, 10}, {312.5, 68, 32.5, 135, 15}, {-124.5, 82, 281.5, 135, 16},
                {-195.5, 118, 55.5, 135, 26}, {245.5, 118, -150.5, 135, 26},
                // SR2 105's height: the eye about 8 blocks over the cloud tops (y 31), looking across the sea at the towers
                lookAt(-20.5, 37.5, 60.5, 20, 30, -60),
                // the terrain session's overviews (the user's "too purple" screenshot): from the south-east corner high up,
                // and over the cloud sea toward the plaza
                lookAt(135.5, 150, 135.5, 10, 85, 10), lookAt(140.5, 100, 130.5, 60, 62, 50)};
        return slShots;
    }

    private static void tickStageSkyLight(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            mc.options.fov().set(70);
            mc.options.fovEffectScale().set(0.0D);
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "gamemode spectator @a"));
            // the Rainbow Island clock the labyrinth's night follows: MCSLIME_SL_TIME (18000 = midnight), noon by default, held
            String tm = System.getenv("MCSLIME_SL_TIME");
            String time = tm == null || tm.isBlank() ? "6000" : tm.trim();
            server.execute(() -> {
                var src = server.createCommandSourceStack().withSuppressedOutput();
                server.getCommands().performPrefixedCommand(src, "time set " + time);
                server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
            });
        }
        if (t < 20) return;
        double[][] shots = slShots();
        String sel = System.getenv("MCSLIME_SL_SHOTS");
        java.util.List<Integer> order = new java.util.ArrayList<>();
        if (sel == null || sel.isBlank()) for (int k = 0; k < shots.length; k++) order.add(k);
        else for (String part : sel.split(",")) order.add(Integer.parseInt(part.trim()) - 1);
        int n = (t - 20) / SL_STEP, local = (t - 20) % SL_STEP;
        if (n >= order.size()) {
            if (local == 0) mc.stop();
            return;
        }
        final int i = order.get(n);
        double[] c = shots[i];
        String name = "sky_light_" + String.format("%02d", i + 1) + "_" + SL_NAMES[i];
        if (local == 0) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                String.format(java.util.Locale.ROOT, "execute in mcslime:grey_labyrinth run tp @a %.1f %.1f %.1f %.1f %.1f", c[0], c[1], c[2], c[3], c[4])));
        // set the camera, then again just before the grab with no drift left over from the teleport (a run once caught the
        // west wall shot 9 blocks off and the cloud view turned), the same view in every pass
        if (local == 280 || local == 330 || local == 348) server.execute(() -> {
            if (!server.getPlayerList().getPlayers().isEmpty()) server.getPlayerList().getPlayers().getFirst().setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        });
        if (local == 280 || local == 330 || local == 348) setCamera(server, c[0], c[1], c[2], (float) c[3], (float) c[4]);
        if (local == 352 && mc.player != null) mc.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        // the lamp shot: a walkway lantern near the plaza, the camera 8 blocks south of it at its height looking north, so the
        // north ring wall ~100 blocks out sits in the same frame (the default shot stays if none is found)
        if (local == 270 && name.endsWith("_lamp")) server.execute(() -> {
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            if (lv == null) return;
            BlockPos best = null;
            for (int x = -50; x <= 50 && best == null; x++) for (int z = -20; z <= 10 && best == null; z++) for (int y = 80; y <= 98; y++) {
                BlockPos p = new BlockPos(x, y, z);
                if (!lv.hasChunkAt(p) || !lv.getBlockState(p).is(net.minecraft.world.level.block.Blocks.LANTERN)) continue;
                boolean clear = true;   // open air where the camera goes
                for (int k = 1; k <= 8 && clear; k++) for (int dy = 0; dy <= 1; dy++) if (!lv.getBlockState(p.offset(0, dy, k)).isAir()) clear = false;
                if (clear) { best = p; break; }
            }
            if (best != null) {
                double[] e = lookAt(best.getX() + 0.5, best.getY() - 1.0, best.getZ() + 8.5, best.getX() + 0.5, best.getY() + 2.0, best.getZ() - 30.0);   // feet; the eye is 1.62 up
                System.arraycopy(e, 0, c, 0, 5);
            }
            McSlimeMod.LOGGER.info("[SkyLight] lamp shot lantern {}", best);
        });
        // the low shot: first open air (feet and head) at or over its height, so a pillar there does not hide the view
        if (local == 270 && name.endsWith("_across_clouds")) server.execute(() -> {
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            if (lv == null) return;
            BlockPos p = BlockPos.containing(c[0], c[1], c[2]);
            for (int k = 0; k < 12 && !(lv.getBlockState(p).isAir() && lv.getBlockState(p.above()).isAir()); k++) p = p.above();
            c[1] = p.getY();
            McSlimeMod.LOGGER.info("[SkyLight] across-clouds shot at {}", p);
        });
        if (local == 356) slRays(mc, name);
        if (local == 360) grab(mc, name + ".png");
    }

    /** Rays through a 64x36 grid of the screen: hit distance and block per point, to screenshots/<name>.rays.csv. */
    private static void slRays(Minecraft mc, String name) {
        if (mc.level == null || mc.player == null) return;
        var cam = mc.gameRenderer.mainCamera();
        var eye = cam.position();
        org.joml.Vector3fc fw = cam.forwardVector(), up = cam.upVector(), left = cam.leftVector();
        int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
        double tanY = Math.tan(Math.toRadians(mc.options.fov().get() / 2.0D)), aspect = (double) w / h;
        StringBuilder sb = new StringBuilder("u,v,dist,block\n");
        for (int gy = 0; gy < 36; gy++) for (int gx = 0; gx < 64; gx++) {
            double u = (gx + 0.5) / 64.0, v = (gy + 0.5) / 36.0;
            double sx = (2 * u - 1) * tanY * aspect, sy = (1 - 2 * v) * tanY;
            double dx = fw.x() - left.x() * sx + up.x() * sy, dy = fw.y() - left.y() * sx + up.y() * sy, dz = fw.z() - left.z() * sx + up.z() * sy;
            double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
            var to = eye.add(dx / l * 400, dy / l * 400, dz / l * 400);
            var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, to, net.minecraft.world.level.ClipContext.Block.VISUAL,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
            boolean miss = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS;
            String block = miss ? "-" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(hit.getBlockPos()).getBlock()).toString();
            sb.append(String.format(java.util.Locale.ROOT, "%.4f,%.4f,%.2f,%s\n", u, v, miss ? -1.0 : hit.getLocation().distanceTo(eye), block));
        }
        try {
            java.nio.file.Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(name + ".rays.csv");
            java.nio.file.Files.createDirectories(out.getParent());
            java.nio.file.Files.writeString(out, sb.toString());
            McSlimeMod.LOGGER.info("[SkyLight] {} eye={} yaw={} pitch={} night={} rays written", name, eye,
                    String.format(java.util.Locale.ROOT, "%.1f", cam.yRot()), String.format(java.util.Locale.ROOT, "%.1f", cam.xRot()),
                    com.pryuan.mcslime.client.dimension.LabyrinthNight.current());
        } catch (java.io.IOException e) {
            McSlimeMod.LOGGER.warn("[SkyLight] rays for {} failed: {}", name, e.toString());
        }
    }

    // ---- terrain session: route A M1 Rainbow Fields check, MCSLIME_CAPTURE_STAGE=route_a_rf
    // spawn plateau and guide beacon, the north-west route and its ravine land bridge, a Gordo grotto and its geyser
    // (a pig is launched and its peak logged), the grass sea, and an aerial of the island.
    private static final int RA_STEP = 260;
    private static int[] raGeyser;
    private static net.minecraft.world.entity.Entity raPig;
    private static double raPigStart, raPigPeak;

    /** Ground height (top full block, through plants) at a column, loading its chunk; scans because the kit's sculpt can leave heightmaps low. */
    private static int raGround(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        for (int y = 200; y > level.getMinY(); y--) {
            BlockPos p = new BlockPos(x, y, z);
            if (level.getBlockState(p).isCollisionShapeFullBlock(level, p)) return y;
        }
        return 62;
    }

    /** Camera at (x, ground + dy, z) facing the point (tx, tz); dy > 100 means an absolute y. */
    private static void raLook(IntegratedServer server, double x, double dy, double z, double tx, double tz, float pitch) {
        server.execute(() -> {
            double y = dy > 100 ? dy : raGround(server.overworld(), (int) Math.floor(x), (int) Math.floor(z)) + 1 + dy;
            float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
            setCamera(server, x, y, z, yaw, pitch);
        });
    }

    private static void tickStageRouteARainbow(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode creative @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            ServerLevel level = server.overworld();
            BlockPos bp = com.pryuan.mcslime.world.archipelago.SpawnPlateau.placeGuideBeacon(level);
            String goal = bp != null && level.getBlockEntity(bp) instanceof com.pryuan.mcslime.block.GuideBeaconBlockEntity be ? be.goal().id() : "-";
            McSlimeMod.LOGGER.info("[RouteA] bound={} spawn={} beacon={} goal={}", com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.isBound(),
                    level.getRespawnData(), bp == null ? "-" : bp.toShortString(), goal);
        });
        if (t == 15) server.execute(() -> server.getPlayerList().getPlayers().getFirst()
                .setGameMode(net.minecraft.world.level.GameType.SPECTATOR));
        if (t < 20) return;
        int i = (t - 20) / RA_STEP, local = (t - 20) % RA_STEP;
        int bx = com.pryuan.mcslime.world.archipelago.SpawnPlateau.BEACON_X, bz = com.pryuan.mcslime.world.archipelago.SpawnPlateau.BEACON_Z;
        int[] g = com.pryuan.mcslime.world.terrain.TerrainKits.RainbowFields.GROTTOS[0];
        switch (i) {
            case 0 -> {   // spawn plateau at eye height, looking at the beacon and the rim behind it
                if (local == 0) raLook(server, 0.5, 1.62, 22.5, bx + 0.5, bz + 0.5, 4);
                if (local == RA_STEP - 20) grab(mc, "route_a_1_plateau_eye.png");
            }
            case 1 -> {
                if (local == 0) setCamera(server, 0.5, 150, 120.5, 180, 38);
                if (local == RA_STEP - 20) grab(mc, "route_a_2_plateau_aerial.png");
            }
            case 2 -> {   // out of the north-west gap along the first route
                if (local == 0) raLook(server, -32.5, 1.62, -19.5, -62, -38, 5);
                if (local == RA_STEP - 20) grab(mc, "route_a_3_route_nw.png");
            }
            case 3 -> {   // the land bridge, seen from down the ravine
                if (local == 0) server.execute(() -> {
                    long seed = server.overworld().getSeed() ^ 0x5DEECE66DL;
                    var rf = ((com.pryuan.mcslime.world.terrain.TerrainKits.RainbowFields)
                            com.pryuan.mcslime.world.terrain.TerrainKits.Zone.RAINBOW_FIELDS.field(seed)).withLayout();
                    double[] c = rf.ravineCrossing();
                    McSlimeMod.LOGGER.info("[RouteA] ravine crossing {}", c == null ? "none" : java.util.Arrays.toString(c));
                    if (c != null) {
                        double cx = c[0] + c[2] * 30, cz = c[1] + c[3] * 30;
                        float yaw = (float) Math.toDegrees(Math.atan2(-(c[0] - cx), c[1] - cz));
                        setCamera(server, cx, 70, cz, yaw, 4);
                    }
                });
                if (local == RA_STEP - 20) grab(mc, "route_a_4_land_bridge.png");
            }
            case 4 -> {   // the grotto mound and its entrance from the south
                if (local == 0) raLook(server, g[0] + 0.5, 2.5, g[1] + 30.5, g[0] + 0.5, g[1] + 0.5, 6);
                if (local == RA_STEP - 20) grab(mc, "route_a_5_grotto_outside.png");
            }
            case 5 -> {   // inside: the Gordo geyser on the chamber floor, then a pig launched up the skylight
                if (local == 0) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    raGeyser = null;
                    for (int x = g[0] - 5; x <= g[0] + 5 && raGeyser == null; x++)
                        for (int z = g[1] - 5; z <= g[1] + 5 && raGeyser == null; z++)
                            for (int y = 40; y < 130 && raGeyser == null; y++)
                                if (level.getBlockState(new BlockPos(x, y, z)).is(com.pryuan.mcslime.registry.McSlimeBlocks.GORDO_GEYSER.get()))
                                    raGeyser = new int[]{x, y, z};
                    McSlimeMod.LOGGER.info("[RouteA] grotto {} geyser {}", java.util.Arrays.toString(g), raGeyser == null ? "none" : java.util.Arrays.toString(raGeyser));
                    if (raGeyser != null) setCamera(server, raGeyser[0] + 0.5, raGeyser[1] + 3.5, raGeyser[2] + 6.5, 180, 25);
                });
                if (local == 120) grab(mc, "route_a_6_grotto_geyser.png");
                if (local == 130 && raGeyser != null) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    raPig = net.minecraft.world.entity.EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
                    if (raPig == null) return;
                    raPig.setPos(raGeyser[0] + 0.5, raGeyser[1] + 1.0, raGeyser[2] + 0.5);
                    level.addFreshEntity(raPig);
                    raPigStart = raPig.getY();
                    raPigPeak = raPigStart;
                });
                if (local > 130 && local < 230 && raPig != null) server.execute(() -> raPigPeak = Math.max(raPigPeak, raPig.getY()));
                if (local == 137) grab(mc, "route_a_7_geyser_launch.png");
                if (local == 230 && raPig != null) {
                    McSlimeMod.LOGGER.info("[RouteA] geyser launched a pig {} blocks (start y {})", String.format("%.1f", raPigPeak - raPigStart), raPigStart);
                    server.execute(() -> raPig.discard());
                }
            }
            case 6 -> {   // the grass sea at eye height, south-east of the plateau
                if (local == 0) raLook(server, 95.5, 1.62, 95.5, 160, 160, 3);
                if (local == RA_STEP - 20) grab(mc, "route_a_8_grass_sea.png");
            }
            case 7 -> {
                if (local == 0) setCamera(server, 0.5, 235, 430.5, 180, 33);
                if (local == RA_STEP - 20) grab(mc, "route_a_9_island_aerial.png");
            }
            case 8 -> {   // dusk: the beacon's beam over the plateau
                if (local == 0) server.execute(() -> server.getCommands().performPrefixedCommand(
                        server.createCommandSourceStack().withSuppressedOutput(), "time set 13200"));
                if (local == 1) raLook(server, 14.5, 3.0, 20.5, bx + 0.5, bz + 0.5, -8);
                if (local == RA_STEP - 20) grab(mc, "route_a_10_beacon_dusk.png");
            }
            default -> {
                if (local == 0) mc.stop();
            }
        }
    }

    // ---- terrain session: route A M2 Ember / Powderfall check, MCSLIME_CAPTURE_STAGE=route_a_m2
    // the waterfall cliff (front, from the jump platform, through the curtain), the three-statue vault, Ember from the
    // air, the aurora bridge at night, Powderfall from the air, the sea fog on and off, the plateau portal pads; hitches
    // are logged throughout ([Hitch] lines).
    private static final int M2_STEP = 420;
    private static int[] m2Fog;

    private static void tickStageRouteAM2(Minecraft mc, IntegratedServer server, int t) {
        logHitches(mc, server, t);
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode creative @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            McSlimeMod.LOGGER.info("[RouteA2] bound={} seafog={}", com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.isBound(),
                    com.pryuan.mcslime.world.archipelago.SeaFog.isEnabled(server));
        });
        if (t == 15) server.execute(() -> server.getPlayerList().getPlayers().getFirst()
                .setGameMode(net.minecraft.world.level.GameType.SPECTATOR));
        if (t < 20) return;
        int i = (t - 20) / M2_STEP, local = (t - 20) % M2_STEP;
        int px = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.VAULT_PIVOT_X;
        int pz = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.VAULT_PIVOT_Z;
        int fy = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.VAULT_FLOOR_Y;
        int face = pz - 28;
        var cmd = (java.util.function.Consumer<String>) c -> server.execute(() -> server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), c));
        switch (i) {
            case 0 -> {   // the cliff from the bowl: curtain, mouth behind it, lip and spring above
                if (local == 0) setCamera(server, px + 0.5, fy - 6, face - 34.5, 0, -16);
                if (local == 300) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    StringBuilder sb = new StringBuilder();
                    for (int y = fy - 20; y <= fy + 16; y++) {
                        sb.append(y).append(':').append(level.getBlockState(new BlockPos(px, y, face - 1)).getBlock().getDescriptionId().replace("block.minecraft.", "").replace("block.mcslime.", ""))
                                .append('/').append(level.getBlockState(new BlockPos(px, y, face)).getBlock().getDescriptionId().replace("block.minecraft.", "").replace("block.mcslime.", "")).append(' ');
                    }
                    McSlimeMod.LOGGER.info("[RouteA2] curtain column / face column at x={}: {}", px, sb);
                });
                if (local == M2_STEP - 20) grab(mc, "route_a_m2_01_waterfall_front.png");
            }
            case 1 -> {   // standing on the jump platform: the mouth 16 up, 16 out
                if (local == 0) setCamera(server, px + 0.5, fy - 15, face - 15.5, 0, -32);
                if (local == M2_STEP - 20) grab(mc, "route_a_m2_02_from_platform.png");
            }
            case 2 -> {   // from inside the mouth, looking out through the curtain
                if (local == 0) setCamera(server, px + 0.5, fy + 1, face + 7.5, 180, 2);
                if (local == M2_STEP - 30) server.execute(() -> {
                    ServerPlayer pl = server.getPlayerList().getPlayers().getFirst();
                    McSlimeMod.LOGGER.info("[RouteA2] curtain shot camera {} look {}", pl.position(), pl.getLookAngle());
                });
                if (local == M2_STEP - 20) grab(mc, "route_a_m2_03_curtain_inside.png");
            }
            case 3 -> {   // the hub and the three-statue room behind it
                if (local == 0) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    BlockPos st = null;
                    for (BlockPos q : BlockPos.betweenClosed(px - 18, fy, pz - 18, px + 18, fy + 3, pz + 18)) {
                        if (level.getBlockState(q).is(com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_STATUE.get())) { st = q.immutable(); break; }
                    }
                    McSlimeMod.LOGGER.info("[RouteA2] vault statue {}", st == null ? "none" : st.toShortString());
                    double tx = st == null ? px + 9 : st.getX() + 0.5, tz = st == null ? pz + 9 : st.getZ() + 0.5;
                    // stand across the cavern from the statues, so the shot shows the cave around them
                    double ux = tx - (px + 0.5), uz = tz - (pz + 0.5), ul = Math.max(1e-3, Math.hypot(ux, uz));
                    double cx = px + 0.5 - ux / ul * 9, cz = pz + 0.5 - uz / ul * 9;
                    float yaw = (float) Math.toDegrees(Math.atan2(-(tx - cx), tz - cz));
                    setCamera(server, cx, fy + 3, cz, yaw, 8);
                });
                if (local == M2_STEP - 20) grab(mc, "route_a_m2_04_vault_statues.png");
            }
            case 4 -> {   // Ember Valley from the air: the vault cliff and the northern canyon country
                if (local == 0) setCamera(server, px + 90.5, 170, face - 110.5, 220, 32);
                if (local == M2_STEP - 20) grab(mc, "route_a_m2_05_ember_aerial.png");
            }
            case 5 -> {   // the volcanic side
                if (local == 0) setCamera(server, -1560.5, 175, -880.5, 180, 24);
                if (local == M2_STEP - 20) grab(mc, "route_a_m2_06_ember_volcano.png");
            }
            case 6 -> {   // Powderfall at night: the southern aurora bridge climbing to the summit
                if (local == 0) cmd.accept("time set 18000");
                if (local == 1) setCamera(server, 52.5, 104, -1596.5, 90, 4);   // beside the southern bridge, facing west
                if (local == M2_STEP - 20) grab(mc, "route_a_m2_07_aurora_bridge_night.png");
            }
            case 7 -> {   // Powderfall by day from the air: snow slope, oasis, glaciers, summit
                if (local == 0) cmd.accept("time set 6000");
                if (local == 1) setCamera(server, 0.5, 175, -1300.5, 180, 28);   // over the snow slope (not the fogged sea)
                if (local == M2_STEP - 20) grab(mc, "route_a_m2_08_powderfall_aerial.png");
            }
            case 8, 9 -> {   // sea fog barrier over the straits, on then off
                if (local == 0) server.execute(() -> {
                    if (m2Fog == null) {
                        outer:
                        for (int r = 500; r <= 2380; r += 20) {
                            for (int k = 0; k < 24; k++) {
                                double a = k * Math.PI / 12;
                                int x = (int) Math.round(Math.cos(a) * r), z = (int) Math.round(Math.sin(a) * r);
                                if (com.pryuan.mcslime.world.archipelago.SeaFog.farOffshore(x, z)) { m2Fog = new int[]{x, z}; break outer; }
                            }
                        }
                        McSlimeMod.LOGGER.info("[RouteA2] sea fog spot {}", m2Fog == null ? "none" : java.util.Arrays.toString(m2Fog));
                    }
                    var src = server.createCommandSourceStack().withSuppressedOutput();
                    server.getCommands().performPrefixedCommand(src, i == 8 ? "mcslime seafog on" : "mcslime seafog off");
                    if (m2Fog != null) {
                        float yaw = (float) Math.toDegrees(Math.atan2(m2Fog[0], -m2Fog[1]));   // face the world centre
                        setCamera(server, m2Fog[0] + 0.5, 72, m2Fog[1] + 0.5, yaw, 2);
                    }
                });
                if (local == M2_STEP - 20) grab(mc, i == 8 ? "route_a_m2_09_sea_fog_on.png" : "route_a_m2_10_sea_fog_off.png");
            }
            case 10 -> {   // the spawn plateau's portal pads (NW gap pad in front, the rim niches beyond)
                if (local == 0) cmd.accept("mcslime seafog on");
                if (local == 1) server.execute(() -> {
                    BlockPos pad = com.pryuan.mcslime.world.archipelago.SpawnPlateau.padSpot("portal:plateau_ember");
                    McSlimeMod.LOGGER.info("[RouteA2] plateau_ember pad {}", pad == null ? "none" : pad.toShortString());
                    if (pad != null) {
                        double cx = pad.getX() + 7.5, cz = pad.getZ() + 7.5;
                        float yaw = (float) Math.toDegrees(Math.atan2(-(pad.getX() + 0.5 - cx), pad.getZ() + 0.5 - cz));
                        setCamera(server, cx, pad.getY() + 6, cz, yaw, 32);
                    }
                });
                if (local == M2_STEP - 20) grab(mc, "route_a_m2_11_plateau_pads.png");
            }
            default -> {
                if (local == 0) mc.stop();
            }
        }
    }

    // ---- terrain session: route A M3 Starlight check, MCSLIME_CAPTURE_STAGE=route_a_m3
    // the golden north cliffs, the blue / pink split from the air, a mangrove, the giant wall's rift by day and at
    // night (moondew open), an exploration cave, the Ringtail Gordo by day and at night, a Gordo geyser launch.
    // Logs: real golden step heights, the rift room's floor and turn, moondew counts, the Ringtail's sky and stone,
    // the geyser apex, and hitches.
    private static final int M3_STEP = 420;
    private static BlockPos m3Mangrove, m3Cave;
    private static net.minecraft.world.entity.decoration.ArmorStand m3Stand;
    private static double m3StandBase, m3StandTop;

    private static double[] m3Rift(double tx, double tz, long seed) {
        int px = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.RIFT_PIVOT_X;
        int pz = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.RIFT_PIVOT_Z;
        int rot = com.pryuan.mcslime.world.terrain.TerrainKits.StarlightStrand.jigsawRotation(seed, px >> 4, pz >> 4);
        return ((com.pryuan.mcslime.world.terrain.TerrainKits.StarlightStrand) com.pryuan.mcslime.world.terrain.TerrainKits.Zone.STARLIGHT_STRAND.field(0L))
                .withRift(px, pz, 0, rot).riftWorld(tx, tz);
    }

    /** World y of the Gordo caves' floor block. */
    private static final int M3_GC_FLOOR = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.GORDO_CAVES_FLOOR_Y;

    /** World (x, z) of a template point of the Gordo caves room, as the bound Starlight kit places it. */
    private static double[] m3GordoCaves(double tx, double tz) {
        var ss = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlight();
        return ss == null ? new double[]{58 * 16 + tx, 54 * 16 + tz} : ss.gordoCavesWorld(tx, tz);
    }

    private static float m3Yaw(double fx, double fz, double tx, double tz) {
        return (float) Math.toDegrees(Math.atan2(-(tx - fx), tz - fz));
    }

    private static com.pryuan.mcslime.entity.slime.GordoSlimeEntity m3Gordo(ServerLevel level, double x, double z, com.pryuan.mcslime.slime.SlimeSpecies sp) {
        var box = new net.minecraft.world.phys.AABB(x - 40, 40, z - 40, x + 40, 160, z + 40);
        for (var g : level.getEntitiesOfClass(com.pryuan.mcslime.entity.slime.GordoSlimeEntity.class, box)) {
            if (g.getSpecies() == sp) return g;
        }
        return null;
    }

    /** Opens (night) or closes every moondew flower within r of (x, z), as their random ticks would; returns the count. */
    private static int m3Moondew(ServerLevel level, double x, double z, int r, boolean night) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed((int) x - r, 60, (int) z - r, (int) x + r, 150, (int) z + r)) {
            if (!level.hasChunkAt(q)) continue;
            net.minecraft.world.level.block.state.BlockState st = level.getBlockState(q);
            if (st.getBlock() instanceof com.pryuan.mcslime.block.MoondewFlowerBlock) {
                n++;
                level.setBlock(q, com.pryuan.mcslime.block.MoondewFlowerBlock.forTime(st, night), 2);
            }
        }
        return n;
    }

    private static void tickStageRouteAM3(Minecraft mc, IntegratedServer server, int t) {
        logHitches(mc, server, t);
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode creative @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            McSlimeMod.LOGGER.info("[RouteA3] bound={} seed={}", com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.isBound(), server.overworld().getSeed());
        });
        if (t == 15) server.execute(() -> server.getPlayerList().getPlayers().getFirst()
                .setGameMode(net.minecraft.world.level.GameType.SPECTATOR));
        if (t < 20) return;
        int n = (t - 20) / M3_STEP, local = (t - 20) % M3_STEP;
        // MCSLIME_M3_SHOTS=6,7,9,10 takes only those shots, in that order
        String only = System.getenv("MCSLIME_M3_SHOTS");
        String[] list = only == null ? null : only.split(",");
        final int i = list == null ? n : n < list.length ? Integer.parseInt(list[n].trim()) : 99;
        long seed = server.overworld().getSeed();
        int floorY = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.RIFT_FLOOR_Y;
        double[] rc = m3Rift(9, 9, seed);
        double rr = Math.hypot(rc[0], rc[1]), ux = rc[0] / rr, uz = rc[1] / rr;
        var cmd = (java.util.function.Consumer<String>) c -> server.execute(() -> server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), c));
        switch (i) {
            case 0 -> {   // the golden north from the forest edge: two rounded cliff steps
                if (local == 0) setCamera(server, 1300.5, 122, 500.5, 180, 20);
                if (local == 340) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    for (int x : new int[]{1250, 1300, 1350}) {
                        StringBuilder sb = new StringBuilder();
                        int prev = Integer.MIN_VALUE, steep = 0;
                        for (int z = 520; z >= 240; z -= 1) {
                            BlockPos q = new BlockPos(x, 0, z);
                            if (!level.hasChunkAt(q)) continue;
                            int h = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                            if (prev != Integer.MIN_VALUE && Math.abs(h - prev) >= 2) steep++;
                            if (z % 10 == 0) sb.append(z).append(':').append(h).append(' ');
                            prev = h;
                        }
                        McSlimeMod.LOGGER.info("[RouteA3] golden profile x={} (z:top) {} / columns rising >=2: {}", x, sb, steep);
                    }
                });
                if (local == M3_STEP - 20) grab(mc, "route_a_m3_01_golden_cliffs.png");
            }
            case 1 -> {   // the strand from the air: blue west, pink east, the great tree on the seam
                if (local == 0) setCamera(server, 1240.5, 175, 1230.5, 180, 34);
                if (local == M3_STEP - 20) grab(mc, "route_a_m3_02_blue_pink_split.png");
            }
            case 2 -> {   // a mangrove in the marsh
                if (local == 0) setCamera(server, 1150.5, 110, 900.5, 180, 30);
                if (local == 220) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    BlockPos best = null;
                    double bd = Double.MAX_VALUE;
                    int count = 0;
                    for (BlockPos q : BlockPos.betweenClosed(1000, 63, 760, 1300, 74, 1060)) {
                        if (!level.hasChunkAt(q) || !level.getBlockState(q).is(net.minecraft.world.level.block.Blocks.STRIPPED_CHERRY_WOOD)) continue;
                        if (level.getBlockState(q.below()).isAir() && level.getBlockState(q.below(2)).isAir() && level.getBlockState(q.below(3)).isAir()) {
                            count++;
                            double d = q.distSqr(new BlockPos(1150, 66, 900));
                            if (d < bd) { bd = d; best = q.immutable(); }
                        }
                    }
                    m3Mangrove = best;
                    McSlimeMod.LOGGER.info("[RouteA3] mangrove trunk {} ({} lifted trunk blocks in 300 x 300)", best == null ? "none" : best.toShortString(), count);
                    if (best != null) setCamera(server, best.getX() + 13.5, best.getY() + 6, best.getZ() + 13.5,
                            m3Yaw(best.getX() + 13.5, best.getZ() + 13.5, best.getX() + 0.5, best.getZ() + 0.5), 10);
                });
                if (local == M3_STEP - 20) grab(mc, "route_a_m3_03_mangrove.png");
            }
            case 3 -> {   // the rift from the platform: the cleft through the giant wall
                if (local == 0) setCamera(server, rc[0] - ux * 78, floorY + 34, rc[1] - uz * 78, m3Yaw(rc[0] - ux * 78, rc[1] - uz * 78, rc[0], rc[1]), 14);
                if (local == 360) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    BlockPos portal = null;
                    for (BlockPos q : BlockPos.betweenClosed((int) rc[0] - 14, floorY - 4, (int) rc[1] - 14, (int) rc[0] + 14, floorY + 6, (int) rc[1] + 14)) {
                        if (level.getBlockState(q).is(com.pryuan.mcslime.registry.McSlimeBlocks.STORY_PORTAL.get())) { portal = q.immutable(); break; }
                    }
                    double[] pp = m3Rift(9.5, 13.5, seed), gp = m3Rift(9.5, 6.5, seed);
                    var flutter = m3Gordo(level, rc[0], rc[1], com.pryuan.mcslime.slime.SlimeSpecies.FLUTTER);
                    int lowFloor = 999, highFloor = -999;
                    for (int tx = 0; tx < 18; tx++) for (int tz = 0; tz < 18; tz++) {
                        double[] w = m3Rift(tx + 0.5, tz + 0.5, seed);
                        int h = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(w[0]), (int) Math.floor(w[1])) - 1;
                        lowFloor = Math.min(lowFloor, h);
                        highFloor = Math.max(highFloor, h);
                    }
                    StringBuilder cleft = new StringBuilder();
                    for (int a = -40; a <= 40; a += 8) {
                        int x = (int) Math.floor(rc[0] + ux * a), z = (int) Math.floor(rc[1] + uz * a);
                        cleft.append(a).append(':').append(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1).append(' ');
                    }
                    StringBuilder wall = new StringBuilder();
                    for (int s2 = -32; s2 <= 32; s2 += 8) {
                        int x = (int) Math.floor(rc[0] - uz * s2), z = (int) Math.floor(rc[1] + ux * s2);
                        wall.append(s2).append(':').append(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1).append(' ');
                    }
                    McSlimeMod.LOGGER.info("[RouteA3] rift turn {} portal {} (predicted {},{}) flutter {} (predicted {},{}) room tops {}..{} (floor {})",
                            com.pryuan.mcslime.world.terrain.TerrainKits.StarlightStrand.jigsawRotation(seed, 96, 98),
                            portal == null ? "none" : portal.toShortString(), (int) Math.floor(pp[0]), (int) Math.floor(pp[1]),
                            flutter == null ? "none" : flutter.blockPosition().toShortString(), (int) Math.floor(gp[0]), (int) Math.floor(gp[1]),
                            lowFloor, highFloor, floorY);
                    McSlimeMod.LOGGER.info("[RouteA3] cleft tops along (radial a:top) {} / across (side:top) {}", cleft, wall);
                });
                if (local == M3_STEP - 20) grab(mc, "route_a_m3_04_rift_day.png");
            }
            case 4 -> {   // in the cleft at night: the gate room, the Flutter Gordo, moondew open around it
                if (local == 0) cmd.accept("time set 18000");
                if (local == 1) setCamera(server, rc[0] - ux * 24, floorY + 8, rc[1] - uz * 24, m3Yaw(rc[0] - ux * 24, rc[1] - uz * 24, rc[0], rc[1]), 14);
                if (local == 200) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    int near = m3Moondew(level, rc[0], rc[1], 48, true);
                    McSlimeMod.LOGGER.info("[RouteA3] moondew within 48 of the rift: {} (opened for the night)", near);
                });
                if (local == M3_STEP - 20) grab(mc, "route_a_m3_05_rift_night_moondew.png");
            }
            case 5 -> {   // an exploration cave under the golden north: inside the cavern, looking down its longest view
                if (local == 0) server.execute(() -> {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
                    var ss = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlight();
                    var caves = ss == null ? java.util.List.<com.pryuan.mcslime.world.terrain.TerrainKits.StarlightStrand.Cave>of() : ss.caves(900, 150, 1900, 620);
                    McSlimeMod.LOGGER.info("[RouteA3] exploration caves under the golden north: {}", caves.size());
                    if (caves.isEmpty()) return;
                    double cx = caves.getFirst().centre()[0], cz = caves.getFirst().centre()[2];
                    double cy = caves.getFirst().centre()[1] + com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.BASE_Y;
                    m3Cave = BlockPos.containing(cx, cy, cz);
                    McSlimeMod.LOGGER.info("[RouteA3] cave heart {}", m3Cave.toShortString());
                    setCamera(server, cx, cy + 0.5, cz, 0, 4);
                });
                if (local == 260 && m3Cave != null) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    int bestK = 0, bestLen = -1;
                    for (int k = 0; k < 16; k++) {
                        double a = k * Math.PI / 8;
                        int len = 0;
                        while (len < 30 && !level.getBlockState(BlockPos.containing(m3Cave.getX() + 0.5 + Math.cos(a) * len, m3Cave.getY() + 0.5, m3Cave.getZ() + 0.5 + Math.sin(a) * len)).isSolidRender()) len++;
                        if (len > bestLen) { bestLen = len; bestK = k; }
                    }
                    double a = bestK * Math.PI / 8;
                    McSlimeMod.LOGGER.info("[RouteA3] cave view {} blocks open, sky over the heart {}", bestLen, level.canSeeSky(m3Cave));
                    // step back against the far wall so the shot shows the cavern ahead
                    double bx = m3Cave.getX() + 0.5 - Math.cos(a) * Math.min(5, bestLen), bz = m3Cave.getZ() + 0.5 - Math.sin(a) * Math.min(5, bestLen);
                    setCamera(server, bx, m3Cave.getY() + 0.6, bz, m3Yaw(0, 0, Math.cos(a), Math.sin(a)), 6);
                });
                if (local == M3_STEP - 20) grab(mc, "route_a_m3_06_exploration_cave.png");
            }
            case 6, 7 -> {   // inside the Gordo caves: the Ringtail Gordo under its skylight, stone by day, awake at night
                double[] gc = m3GordoCaves(10, 10), rt = m3GordoCaves(14, 11);
                if (local == 0) cmd.accept(i == 6 ? "time set 6000" : "time set 18000");
                if (local == 1) setCamera(server, gc[0], 110, gc[1], 0, 89);
                if (local == 60) {   // stand across the cavern from the Ringtail, looking at it and up its shaft's light
                    double dx = gc[0] - rt[0], dz = gc[1] - rt[1], d = Math.hypot(dx, dz);
                    double cx = gc[0] + dx / d * 6, cz = gc[1] + dz / d * 6;
                    setCamera(server, cx, M3_GC_FLOOR + 1.2, cz, m3Yaw(cx, cz, rt[0], rt[1]), -12);
                }
                if (local == M3_STEP - 40) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    var g = m3Gordo(level, gc[0], gc[1], com.pryuan.mcslime.slime.SlimeSpecies.RINGTAIL);
                    McSlimeMod.LOGGER.info("[RouteA3] ringtail ({}) at {} sees sky {} stone {} petrified {}", i == 6 ? "day" : "night",
                            g == null ? "none" : g.blockPosition().toShortString(),
                            g != null && level.canSeeSky(g.blockPosition().above()), g == null ? -1 : g.getPetrifyProgress01(), g != null && g.isPetrified());
                });
                if (local == M3_STEP - 20) grab(mc, i == 6 ? "route_a_m3_07_ringtail_day.png" : "route_a_m3_08_ringtail_night.png");
            }
            case 8 -> {   // a Gordo geyser in a Rainbow grotto: launch an armor stand, log its apex
                int[] g = com.pryuan.mcslime.world.terrain.TerrainKits.RainbowFields.GROTTOS[0];
                if (local == 0) { cmd.accept("time set 6000"); setCamera(server, g[0] + 0.5, 110, g[1] + 20.5, 180, 40); }
                if (local == 150) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    BlockPos vent = null;
                    for (BlockPos q : BlockPos.betweenClosed(g[0] - 3, 50, g[1] - 3, g[0] + 3, 140, g[1] + 3)) {
                        if (level.getBlockState(q).is(com.pryuan.mcslime.registry.McSlimeBlocks.GORDO_GEYSER.get())) { vent = q.immutable(); break; }
                    }
                    McSlimeMod.LOGGER.info("[RouteA3] grotto geyser {}", vent == null ? "none" : vent.toShortString());
                    if (vent == null) return;
                    var stand = new net.minecraft.world.entity.decoration.ArmorStand(level, vent.getX() + 0.5, vent.getY() + 1.0, vent.getZ() + 0.5);
                    level.addFreshEntity(stand);
                    m3Stand = stand;
                    m3StandBase = vent.getY() + 1.0;
                    m3StandTop = m3StandBase;
                    setCamera(server, vent.getX() + 14.5, vent.getY() + 14, vent.getZ() + 0.5, 90, 10);
                });
                if (local > 150 && local < 330 && m3Stand != null) server.execute(() -> m3StandTop = Math.max(m3StandTop, m3Stand.getY()));
                if (local == 330 && m3Stand != null) server.execute(() -> McSlimeMod.LOGGER.info("[RouteA3] geyser apex {} blocks (stand from y {} to {})",
                        String.format("%.1f", m3StandTop - m3StandBase), m3StandBase, String.format("%.1f", m3StandTop)));
                if (local == 172) grab(mc, "route_a_m3_09_geyser_launch.png");
            }
            case 9 -> {   // the Gordo caves' knoll from outside: a rounded, lumpy hill in the marsh, the tunnel's mouth
                double[] gc = m3GordoCaves(10, 10);
                double[] m = com.pryuan.mcslime.world.terrain.TerrainKits.StarlightStrand.GORDO_CAVES_MOUTH;
                double a = Math.atan2(m[1] - gc[1], m[0] - gc[0]) + 0.45;
                double cx = gc[0] + Math.cos(a) * 58, cz = gc[1] + Math.sin(a) * 58;
                if (local == 0) cmd.accept("time set 6000");
                if (local == 1) setCamera(server, cx, M3_GC_FLOOR + 24, cz, m3Yaw(cx, cz, gc[0], gc[1]), 14);
                if (local == M3_STEP - 20) grab(mc, "route_a_m3_10_gordo_knoll.png");
            }
            case 10 -> {   // from inside the tunnel, looking back into the cavern at the room's statues and Gordos
                double[] gc = m3GordoCaves(10, 10);
                double[] m = com.pryuan.mcslime.world.terrain.TerrainKits.StarlightStrand.GORDO_CAVES_MOUTH;
                double d = Math.hypot(m[0] - gc[0], m[1] - gc[1]);
                double cx = gc[0] + (m[0] - gc[0]) / d * 19, cz = gc[1] + (m[1] - gc[1]) / d * 19;
                if (local == 1) setCamera(server, cx, M3_GC_FLOOR + 1.3, cz, m3Yaw(cx, cz, gc[0], gc[1]), 4);
                if (local == M3_STEP - 20) grab(mc, "route_a_m3_11_gordo_cave_from_tunnel.png");
            }
            default -> {
                if (local == 0) mc.stop();
            }
        }
    }

    private static void tickStageArchipelagoTerrain(Minecraft mc, IntegratedServer server, int t) {
        logHitches(mc, server, t);
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode creative @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            McSlimeMod.LOGGER.info("[ArchTerrain] terrain fields bound: {}",
                    com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.isBound());
        });
        // creative flight drops the camera while far chunks stream in: shoot as spectator (no gravity, no collision)
        if (t == 15) server.execute(() -> server.getPlayerList().getPlayers().getFirst()
                .setGameMode(net.minecraft.world.level.GameType.SPECTATOR));
        if (t < 20) return;
        // MCSLIME_ARCH_FROM=<n> starts at spot n (e.g. 4 = Starlight's pink side)
        String from = System.getenv("MCSLIME_ARCH_FROM");
        int i = (from == null ? 0 : Integer.parseInt(from.trim())) + (t - 20) / ARCH_STEP;
        int local = (t - 20) % ARCH_STEP;
        if (i >= ARCH_SPOTS.length || (i >= 1 && System.getenv("MCSLIME_ARCH_ONLY_FIRST") != null)) {
            if (local == 0) mc.stop();
            return;
        }
        int x = ARCH_SPOTS[i][0], z = ARCH_SPOTS[i][1];
        String name = "arch_" + (i + 1) + "_" + ARCH_NAMES[i];
        // 1. wide overview from the south, so the island's chunks generate and coasts are in frame
        if (local == 0) setCamera(server, x + 0.5, 175.0, z + 200.5, 180.0F, 30.0F);
        if (local == 400) grab(mc, name + "_aerial.png");
        // 2. low oblique over the spot
        if (local == 410) setCamera(server, x + 0.5, 125.0, z + 70.5, 180.0F, 28.0F);
        if (local == 600) grab(mc, name + "_oblique.png");
        // diagnostic: what does vegetation stand on? logs plant-on-plant / plant-on-leaves stacks and surface mix
        if (local == 605) server.execute(() -> {
            ServerLevel level = server.overworld();
            java.util.Map<String, Integer> stacks = new java.util.TreeMap<>();
            java.util.Map<String, Integer> tops = new java.util.TreeMap<>();
            java.util.List<String> samples = new java.util.ArrayList<>();
            int changes = 0, cols = 0;
            String prevRow = null;
            for (int dx = -48; dx <= 48; dx++) {
                String prev = null;
                for (int dz = -48; dz <= 48; dz++) {
                    int px = x + dx, pz = z + dz;
                    int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, px, pz) - 1;
                    BlockPos tp = new BlockPos(px, top, pz);
                    var st = level.getBlockState(tp);
                    BlockPos gp = tp;
                    while (!level.getBlockState(gp).isAir() && !level.getBlockState(gp).isCollisionShapeFullBlock(level, gp) && gp.getY() > top - 12) gp = gp.below();
                    String ground = level.getBlockState(gp).getBlock().builtInRegistryHolder().key().identifier().getPath();
                    tops.merge(ground, 1, Integer::sum);
                    if (prev != null && !prev.equals(ground)) changes++;
                    prev = ground;
                    cols++;
                    // ground blocks (grass, dirt, sand...) resting on leaves / logs / plants
                    for (int yy = top; yy > top - 24; yy--) {
                        BlockPos q = new BlockPos(px, yy, pz);
                        var qs = level.getBlockState(q);
                        if (!qs.isCollisionShapeFullBlock(level, q) || qs.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                                || qs.is(net.minecraft.tags.BlockTags.LOGS)) continue;
                        var qb = level.getBlockState(q.below());
                        if (qb.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock || qb.is(net.minecraft.tags.BlockTags.LOGS)
                                || (!qb.isAir() && !qb.isCollisionShapeFullBlock(level, q.below()) && qb.getFluidState().isEmpty())) {
                            String k = "GROUND " + qs.getBlock().builtInRegistryHolder().key().identifier().getPath() + " on "
                                    + qb.getBlock().builtInRegistryHolder().key().identifier().getPath();
                            stacks.merge(k, 1, Integer::sum);
                            if (samples.size() < 10) samples.add(k + " @" + q.toShortString());
                        }
                    }
                    if (st.isCollisionShapeFullBlock(level, tp)) continue;
                    var below = level.getBlockState(tp.below());
                    boolean belowGround = below.isCollisionShapeFullBlock(level, tp.below()) && !(below.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock);
                    if (!belowGround && !below.isAir()) {
                        String k = st.getBlock().builtInRegistryHolder().key().identifier().getPath() + " on " + below.getBlock().builtInRegistryHolder().key().identifier().getPath();
                        stacks.merge(k, 1, Integer::sum);
                        if (samples.size() < 10 && !st.getFluidState().isEmpty() == false) samples.add(k + " @" + tp.toShortString());
                    }
                }
            }
            McSlimeMod.LOGGER.info("[ArchTerrain] {} surface mix {} ; ground changes per step {}", name, tops,
                    String.format("%.2f", changes / (double) cols));
            McSlimeMod.LOGGER.info("[ArchTerrain] {} vegetation not on ground: {} samples {}", name, stacks, samples);
            // world surface vs the kit's own column along two lines through the eye-shot area
            for (int row = 0; row < 2; row++) {
                StringBuilder wl = new StringBuilder(), kl = new StringBuilder();
                int rz = z + 30 + row * 7;
                for (int dx = -24; dx <= 24; dx++) {
                    int px = x + dx;
                    wl.append(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, rz) - 1).append(' ');
                    net.minecraft.world.level.block.state.BlockState[] col = new net.minecraft.world.level.block.state.BlockState[level.getHeight()];
                    String k = "-";
                    if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.column(px, rz, level.getMinY(),
                            net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), col)) {
                        for (int ci = col.length - 1; ci >= 0; ci--) {
                            if (col[ci].isSolid()) { k = String.valueOf(level.getMinY() + ci); break; }
                        }
                    }
                    kl.append(k).append(' ');
                    int wtop = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, rz) - 1;
                    if (!k.equals("-") && wtop != Integer.parseInt(k) && extraLogged < 12) {
                        extraLogged++;
                        StringBuilder colDump = new StringBuilder();
                        for (int yy = wtop + 1; yy >= Integer.parseInt(k) - 1; yy--) {
                            colDump.append(yy).append('=').append(level.getBlockState(new BlockPos(px, yy, rz)).getBlock()
                                    .builtInRegistryHolder().key().identifier().getPath()).append(' ');
                        }
                        McSlimeMod.LOGGER.info("[ArchTerrain] diff at {},{} kitTop={} : {}", px, rz, k, colDump);
                    }
                }
                McSlimeMod.LOGGER.info("[ArchTerrain] {} row z={} world: {}", name, rz, wl);
                McSlimeMod.LOGGER.info("[ArchTerrain] {} row z={} kit  : {}", name, rz, kl);
            }
        });
        // 3. eye level just above the ground, looking north across the spot
        if (local == 610) server.execute(() -> {
            ServerLevel level = server.overworld();
            var hm = net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
            int gy = 0;
            for (int dz = 24; dz <= 40; dz += 4) gy = Math.max(gy, level.getHeight(hm, x, z + dz));
            StringBuilder profile = new StringBuilder();
            for (int dz = -60; dz <= 60; dz += 10) profile.append(level.getHeight(hm, x, z + dz)).append(' ');
            McSlimeMod.LOGGER.info("[ArchTerrain] {} biome={} eye ground={} heights z-60..z+60: {}", name,
                    level.getBiome(new BlockPos(x, 70, z)).unwrapKey().map(k -> k.identifier().toString()).orElse("?"), gy, profile);
            setCamera(server, x + 0.5, Math.max(gy, 63) + 3.0, z + 40.5, 180.0F, 6.0F);
        });
        if (local == 800) grab(mc, name + "_eye.png");
        if (local == 700 && i >= 2) server.execute(() -> {   // which leaves grow here, and which biome / side owns the ground
            ServerLevel level = server.overworld();
            java.util.Map<String, Integer> leaves = new java.util.TreeMap<>();
            java.util.Map<String, Integer> biomes = new java.util.TreeMap<>();
            for (int dx = -96; dx <= 96; dx += 2) {
                for (int dz = -96; dz <= 96; dz += 2) {
                    biomes.merge(level.getBiome(new BlockPos(x + dx, 70, z + dz)).unwrapKey().map(k -> k.identifier().getPath()).orElse("?"), 1, Integer::sum);
                    for (int y = 62; y < 140; y++) {
                        var st = level.getBlockState(new BlockPos(x + dx, y, z + dz));
                        if (st.is(net.minecraft.tags.BlockTags.LEAVES))
                            leaves.merge(st.getBlock().builtInRegistryHolder().key().identifier().toString(), 1, Integer::sum);
                    }
                }
            }
            McSlimeMod.LOGGER.info("[ArchTerrain] {} leaves {} biomes {}", name, leaves, biomes);
        });
        // Starlight / Powderfall: close-ups of the nearest curtain wall walkway and the nearest staircase
        if (i >= 2) {
            String[] markers = i == 2 ? new String[]{"white_terracotta", "calcite"} : new String[]{"snow_block@wall", "icy_glacier_stone"};
            for (int m = 0; m < 2; m++) {
                final int mi = m;
                int t0 = 810 + m * 290;
                if (local == t0) server.execute(() -> {
                    ServerLevel level = server.overworld();
                    var hm = net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
                    BlockPos best = null;
                    double bestD = Double.MAX_VALUE;
                    for (int dx = -160; dx <= 160; dx += 2) {
                        for (int dz = -160; dz <= 160; dz += 2) {
                            int px = x + dx, pz = z + dz, top = level.getHeight(hm, px, pz) - 1;
                            String name2 = level.getBlockState(new BlockPos(px, top, pz)).getBlock().builtInRegistryHolder().key().identifier().getPath();
                            boolean hit;
                            var lf = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.landformAt(px, pz);
                            if (mi == 0) {
                                // a standing curtain wall that runs roughly east-west, so the camera to its south sees its face
                                hit = lf == com.pryuan.mcslime.world.terrain.Landforms.Kind.WALL
                                        && com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.landformAt(px + 8, pz) == com.pryuan.mcslime.world.terrain.Landforms.Kind.WALL
                                        && com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.landformAt(px - 8, pz) == com.pryuan.mcslime.world.terrain.Landforms.Kind.WALL
                                        && top - level.getHeight(hm, px, pz + 20) > 14;
                            } else {
                                hit = lf == com.pryuan.mcslime.world.terrain.Landforms.Kind.STAIRS || lf == com.pryuan.mcslime.world.terrain.Landforms.Kind.RAMP;
                            }
                            double d = dx * dx + dz * dz;
                            if (hit && d < bestD) { bestD = d; best = new BlockPos(px, top, pz); }
                        }
                    }
                    McSlimeMod.LOGGER.info("[ArchTerrain] {} marker {} -> {}", name, markers[mi], best);
                    if (best != null) {
                        if (mi == 0) setCamera(server, best.getX() + 0.5, best.getY() + 2.0, best.getZ() + 48.5, 180.0F, 8.0F);
                        else setCamera(server, best.getX() + 0.5, best.getY() + 13.0, best.getZ() + 30.5, 180.0F, 24.0F);
                    }
                });
                if (local == t0 + 280) grab(mc, name + (m == 0 ? "_wall.png" : "_steps.png"));
            }
        }
        // Powderfall oasis: count snow / ice inside the warm basin (should be none)
        if (i == 8 && local == 1390) server.execute(() -> {
            ServerLevel level = server.overworld();
            var hm = net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING;
            int snow = 0, ice = 0, water = 0, cols = 0;
            for (int dx = -200; dx <= 200; dx += 2) {
                for (int dz = -100; dz <= 100; dz += 2) {
                    if (!com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.isWarmOasis(x + dx, z + dz)) continue;
                    cols++;
                    BlockPos tp = new BlockPos(x + dx, level.getHeight(hm, x + dx, z + dz) - 1, z + dz);
                    var st = level.getBlockState(tp);
                    if (level.getBlockState(tp.above()).is(net.minecraft.world.level.block.Blocks.SNOW) || st.is(net.minecraft.world.level.block.Blocks.SNOW)) snow++;
                    if (st.is(net.minecraft.world.level.block.Blocks.ICE)) ice++;
                    if (st.is(net.minecraft.world.level.block.Blocks.WATER)) water++;
                }
            }
            McSlimeMod.LOGGER.info("[ArchTerrain] oasis warm columns {} : snow layers {} ice {} open water {}", cols, snow, ice, water);
        });
        // Ember north: find the tallest falling-water column (a waterfall) and shoot it from the side
        if (i == 12 && local == 1390) server.execute(() -> {
            ServerLevel level = server.overworld();
            int falling = 0, best = 0;
            BlockPos bestPos = null;
            for (int dx = -160; dx <= 160; dx += 2) {
                for (int dz = -160; dz <= 160; dz += 2) {
                    int run = 0;
                    for (int y = 120; y > 55; y--) {
                        var fs = level.getFluidState(new BlockPos(x + dx, y, z + dz));
                        if (fs.is(net.minecraft.tags.FluidTags.WATER) && !fs.isSource()) {
                            falling++;
                            if (++run > best) { best = run; bestPos = new BlockPos(x + dx, y, z + dz); }
                        } else run = 0;
                    }
                }
            }
            McSlimeMod.LOGGER.info("[ArchTerrain] ember north flowing water blocks {} ; tallest fall {} at {}", falling, best, bestPos);
            if (bestPos != null) {   // stand out over the lowest ground ~28 blocks away and look back at the fall
                var hm = net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
                double bestA = 0;
                int low = Integer.MAX_VALUE;
                for (int k = 0; k < 16; k++) {
                    double ang = k * Math.PI / 8;
                    int h = level.getHeight(hm, bestPos.getX() + (int) Math.round(Math.cos(ang) * 28), bestPos.getZ() + (int) Math.round(Math.sin(ang) * 28));
                    if (h < low) { low = h; bestA = ang; }
                }
                double cx = bestPos.getX() + Math.cos(bestA) * 28 + 0.5, cz = bestPos.getZ() + Math.sin(bestA) * 28 + 0.5;
                float yaw = (float) Math.toDegrees(Math.atan2(-(bestPos.getX() - cx), bestPos.getZ() - cz));
                setCamera(server, cx, Math.max(low + 6, bestPos.getY() - 2), cz, yaw, 10.0F);
            }
        });
        if (i == 12 && local == 1560) grab(mc, name + "_waterfall.png");
        // Powderfall summit: the south aurora bridge by day (faint, passable) and by night (solid)
        if (i == 9) {
            if (local == 1390) server.execute(() -> {
                ServerLevel level = server.overworld();
                int bridge = 0;
                BlockPos any = null;
                for (int dx = -200; dx <= 200; dx++) {
                    for (int dz = -200; dz <= 200; dz++) {
                        for (int y = 64; y < 125; y++) {
                            BlockPos q = new BlockPos(8 + dx, y, -1720 + dz);
                            if (level.getBlockState(q).is(com.pryuan.mcslime.registry.McSlimeBlocks.AURORA_BRIDGE.get())) {
                                bridge++;
                                if (any == null || (dz > 0 && Math.abs(dx) < 3 && q.getZ() > any.getZ())) any = q;
                            }
                        }
                    }
                }
                McSlimeMod.LOGGER.info("[ArchTerrain] aurora bridge blocks {} ; south foot {} ; summit top {}", bridge, any,
                        level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 8, -1720) - 1);
                StringBuilder prof = new StringBuilder();   // bridge deck vs ground along the south bridge's centre line
                for (int zz = -1660; zz <= -1600; zz += 4) {
                    int deck = -1;
                    for (int y = 125; y > 60; y--) if (level.getBlockState(new BlockPos(8, y, zz)).is(com.pryuan.mcslime.registry.McSlimeBlocks.AURORA_BRIDGE.get())) { deck = y; break; }
                    prof.append(zz).append(':').append(deck).append('/').append(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 8, zz) - 1).append(' ');
                }
                McSlimeMod.LOGGER.info("[ArchTerrain] south bridge deck/ground {}", prof);
                setCamera(server, 44.5, 120.0, -1596.5, 135.0F, 18.0F);
            });
            if (local == 1560) grab(mc, name + "_bridge_day.png");
            if (local == 1570) server.execute(() -> server.getCommands().performPrefixedCommand(
                    server.createCommandSourceStack().withSuppressedOutput(), "time set 18000"));
            if (local == 1760) grab(mc, name + "_bridge_night.png");
            if (local == 1770) server.execute(() -> server.getCommands().performPrefixedCommand(
                    server.createCommandSourceStack().withSuppressedOutput(), "time set 6000"));
        }
    }

    // Partner：地底 Grey Labyrinth jigsaw 迷宮（地表入口、地底大廳、通道），-Dmcslime.captureStage=review_labyrinth
    private static BlockPos labyrinthAt;
    private static final java.util.List<net.minecraft.world.level.levelgen.structure.BoundingBox> labyrinthBoxes = new java.util.ArrayList<>();

    private static void tickStageLabyrinth(Minecraft mc, IntegratedServer server, int t) {
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                McSlimeMod.id("grey_labyrinth_complex"));
        if (t == 5) server.execute(() -> {
            ServerPlayer pl = server.getPlayerList().getPlayers().getFirst();
            pl.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            pl.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 200000, 0, false, false));
            ServerLevel level = server.overworld();
            var holder = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(key);
            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                    net.minecraft.core.HolderSet.direct(holder), BlockPos.ZERO, 160, false);
            labyrinthAt = found == null ? null : found.getFirst();
            McSlimeMod.LOGGER.info("[Labyrinth] nearest complex -> {}", labyrinthAt);
        });
        if (labyrinthAt == null) {
            if (t == 30) mc.stop();
            return;
        }
        if (t == 20) setCamera(server, labyrinthAt.getX() + 0.5, 140.0, labyrinthAt.getZ() + 30.5, 180.0F, 40.0F);
        if (t == 220) server.execute(() -> {
            ServerLevel level = server.overworld();
            var structure = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getValue(key);
            var start = level.getChunk(labyrinthAt).getStartForStructure(structure);
            if (start == null || !start.isValid()) {
                McSlimeMod.LOGGER.info("[Labyrinth] no structure start in chunk {}", labyrinthAt);
                return;
            }
            for (var piece : start.getPieces()) {
                labyrinthBoxes.add(piece.getBoundingBox());
                McSlimeMod.LOGGER.info("[Labyrinth] piece {} box {}", piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pe
                        ? pe.getElement().toString() : piece.getClass().getSimpleName(), piece.getBoundingBox());
            }
            var e = labyrinthBoxes.getFirst();
            int cx = (e.minX() + e.maxX()) / 2, cz = (e.minZ() + e.maxZ()) / 2;
            setCamera(server, cx + 0.5, e.maxY() + 4.0, cz + 22.5, 180.0F, 22.0F);
        });
        if (t == 330) grab(mc, "labyrinth_1_entrance.png");
        if (t == 335 && labyrinthBoxes.size() > 1) {
            var h = labyrinthBoxes.get(1);
            int cx = (h.minX() + h.maxX()) / 2, cz = (h.minZ() + h.maxZ()) / 2;
            setCamera(server, h.minX() + 2.5, h.minY() + 6.0, h.maxZ() - 1.5, (float) Math.toDegrees(Math.atan2(-(cx - h.minX() - 2), cz - h.maxZ() + 2)), 12.0F);
        }
        if (t == 420) grab(mc, "labyrinth_2_hall.png");
        if (t == 425 && labyrinthBoxes.size() > 2) {
            var b = labyrinthBoxes.get(labyrinthBoxes.size() / 2);
            setCamera(server, (b.minX() + b.maxX()) / 2.0 + 0.5, b.minY() + 2.2, (b.minZ() + b.maxZ()) / 2.0 + 0.5, 0.0F, 5.0F);
        }
        if (t == 510) grab(mc, "labyrinth_3_tunnel.png");
        if (t == 515 && labyrinthBoxes.size() > 2) {
            var b = labyrinthBoxes.getLast();
            setCamera(server, (b.minX() + b.maxX()) / 2.0 + 0.5, b.minY() + 2.2, (b.minZ() + b.maxZ()) / 2.0 + 0.5, 90.0F, 5.0F);
        }
        if (t == 600) grab(mc, "labyrinth_4_room.png");
        if (t == 610) mc.stop();
    }

    // Partner：地標任意角度（大樹、拱門、冰拱以不同種子各生成數個），-Dmcslime.captureStage=review_angles
    private static void setupStudioAngles(IntegratedServer server) {
        ServerLevel level = server.overworld();
        groundY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, 0, 0);
        var gen = level.getChunkSource().getGenerator();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "forceload add -40 -40 260 120");
        var pink = com.pryuan.mcslime.registry.McSlimeBlocks.STARLIGHT_PINK_GRASS.get().defaultBlockState();
        for (int i = 0; i < 6; i++) {                       // 6 great trees, one seed each -> different headings
            int cx = i * 44;
            for (int dx = -21; dx <= 21; dx++)
                for (int dz = -21; dz <= 21; dz++)
                    level.setBlock(new BlockPos(cx + dx, groundY - 1, dz), pink, 2);
            new com.pryuan.mcslime.world.McSlimeWorldgen.StarlightGreatTreeFeature()
                    .place(level, gen, net.minecraft.util.RandomSource.create(1000L + i * 7919L), new BlockPos(cx, groundY, 0));
        }
        for (int i = 0; i < 4; i++) {                       // 4 calcite arches
            new com.pryuan.mcslime.world.McSlimeWorldgen.RainbowCalciteArchFeature()
                    .place(level, gen, net.minecraft.util.RandomSource.create(2000L + i * 104729L), new BlockPos(i * 44, groundY, 70));
        }
        for (int i = 0; i < 2; i++) {                       // 2 glacier arches (seeds picked to avoid the massif variant)
            new com.pryuan.mcslime.world.McSlimeWorldgen.GlacialIceSpireFeature()
                    .place(level, gen, net.minecraft.util.RandomSource.create(3000L + i * 31L), new BlockPos(176 + i * 44, groundY, 70));
        }
    }

    private static void tickStageAngles(Minecraft mc, IntegratedServer server, int t) {
        double g = groundY;
        switch (t) {
            case 20 -> setCamera(server, 55.0, g + 75.0, 0.0, 0.0F, 90.0F);
            case 110 -> { grab(mc, "angles_1_trees_top_a.png"); setCamera(server, 175.0, g + 75.0, 0.0, 0.0F, 90.0F); }
            case 200 -> { grab(mc, "angles_2_trees_top_b.png"); setCamera(server, 66.0, g + 22.0, -40.0, 0.0F, 18.0F); }
            case 290 -> { grab(mc, "angles_3_trees_side.png"); setCamera(server, 66.0, g + 75.0, 70.0, 0.0F, 90.0F); }
            case 380 -> { grab(mc, "angles_4_arches_top_a.png"); setCamera(server, 198.0, g + 75.0, 70.0, 0.0F, 90.0F); }
            case 470 -> { grab(mc, "angles_5_arches_top_b.png"); setCamera(server, 66.0, g + 18.0, 40.0, 0.0F, 15.0F); }
            case 560 -> grab(mc, "angles_6_arches_side.png");
            case 570 -> mc.stop();
            default -> { }
        }
    }

    // Partner：模型 UV／texel 密度審核（工法 G）。每段一排模型，排頭放一塊草方塊當原版像素大小的對照，
    // 先拍斜 45° 再拍正面近照。方塊用 setblock（含 blockstate 變體），3D 物品用 item_display（"none"，放大 2 倍）。
    // MCSLIME_CAPTURE_STAGE=review_models
    // 排的格式：第一格是段名，其餘是 "tower:<方塊>:<等級>"、"block:<方塊[狀態]>"、"leaf:<樹葉[狀態]>"（懸空一格）、
    // "item:<物品>"、"stack:<下方方塊>|<上方方塊>"（完整 id，檢查疊放接縫）。
    private static final String[][] MODEL_REVIEW_ROWS = {
            {"towers", "tower:plort_collector:1", "tower:plort_collector:2", "tower:plort_collector:3",
                    "tower:auto_feeder:1", "tower:auto_feeder:3", "tower:slime_music_box:1"},
            {"refinery", "block:refinery_base[facing=south,visual=core]", "block:refinery_base[facing=south,visual=chimney]",
                    "block:harvester", "block:scarecrow"},
            {"facilities", "block:garden_dome[facing=south]", "block:sprinkler", "block:plort_intake",
                    "block:treasure_pod[facing=south]", "block:silo[facing=south,ports=1]", "block:silo[facing=south,ports=4]"},
            {"soil_snares", "block:nutrient_soil[soil_level=0]", "block:nutrient_soil[soil_level=2]",
                    "block:novice_gordo_snare", "block:novice_gordo_snare[baited=true]",
                    "block:advanced_gordo_snare[baited=true]", "block:master_gordo_snare[baited=true]"},
            {"eggs", "block:giant_egg[variant=0]", "block:giant_egg[variant=1]", "block:giant_egg[variant=2]",
                    "block:giant_egg[variant=3]", "block:giant_egg[variant=4]", "block:giant_egg[variant=5]", "block:giant_egg[variant=6]"},
            {"leaves_a", "leaf:cuberry_leaves[age=2]", "leaf:cuberry_leaves[age=3]", "leaf:mint_mango_leaves[age=2]",
                    "leaf:mint_mango_leaves[age=3]", "leaf:pogofruit_leaves[age=2]", "leaf:pogofruit_leaves[age=3]"},
            {"leaves_b", "leaf:phase_lemon_leaves[age=2]", "leaf:phase_lemon_leaves[age=3]", "leaf:polaricherry_leaves[age=2]",
                    "leaf:polaricherry_leaves[age=3]", "leaf:pomegranite_leaves[age=2]", "leaf:pomegranite_leaves[age=3]"},
            {"leaves_c", "leaf:prickle_pear_leaves[age=2]", "leaf:prickle_pear_leaves[age=3]", "leaf:kookadoba_leaves[age=1]",
                    "leaf:kookadoba_leaves[age=3]", "block:kookadoba_sapling"},
            {"flowers", "block:aurora_flower", "block:ember_spike_flower", "block:star_bloom_flower",
                    "block:starlight_glow_shroom_blue", "block:starlight_glow_shroom_pink"},
            {"items_fruit", "item:pogofruit", "item:mint_mango", "item:phase_lemon", "item:polaricherry", "item:pomegranite",
                    "item:prickle_pear", "item:kookadoba", "item:moondew_nectar", "item:cuberry"},
            {"items_veggie", "item:heart_beet", "item:oca_oca", "item:odd_onion", "item:silver_parsnip", "item:slime_carrot",
                    "item:turbo_tater", "item:water_lettuce", "item:gilded_ginger"},
            {"items_toy_a", "item:beach_ball", "item:bomb_ball", "item:bouncy_ball", "item:charcoal_brick", "item:crystal_ball",
                    "item:full_moon", "item:gyro_top", "item:happy_plush_bread_loaf", "item:night_light"},
            {"items_toy_b", "item:power_cell", "item:puzzle_cube", "item:rocket_ship", "item:rubber_ducky", "item:sol_mate",
                    "item:spinner_toy", "item:stego_buddy", "item:stuffed_chicken", "item:stuffed_sheep"},
            {"items_toy_c", "item:trash_can", "item:yarn_ball", "item:pufferfish", "item:buzzy_bee", "item:glow_worm",
                    "item:big_rock", "item:disco_ball"},
            // 使用者 2026-12-08 追加：創造分頁第 109~167 格（資源、地形方塊、Labyrinth、Prisma 機關）
            {"nodes_grass", "block:resource_node_mineral", "block:resource_node_geyser", "block:resource_node_hive",
                    "block:starlight_pink_grass", "block:starlight_blue_grass", "block:ember_grass", "block:ember_teal_grass"},
            {"leaves_stone", "block:starlight_pink_leaves", "block:starlight_blue_leaves", "block:ember_cypress_leaves",
                    "block:frozen_stone", "block:icy_glacier_stone", "block:frozen_stone_bricks", "block:rainbow_grass_block"},
            {"rainbow_portal", "block:rainbow_short_grass", "block:rainbow_tall_grass[half=lower]", "block:story_portal",
                    "block:plort_statue[facing=south]", "block:plort_door", "block:geyser", "block:aurora_bridge"},
            {"woods", "block:map_data_node", "block:redwood_log[axis=y]", "block:redwood_leaves", "block:aurora_pine_log[axis=y]",
                    "block:aurora_pine_leaves", "block:giant_lilypad"},
            {"labyrinth", "block:labyrinth_dark_brick", "block:labyrinth_stone_brick", "block:labyrinth_pale_brick",
                    "block:gilded_labyrinth_brick", "block:labyrinth_void_crack", "block:tarr_growth"},
            {"prisma_a", "block:light_source[facing=south]", "block:radiant_projector[facing=south]", "block:light_orb",
                    "block:stabilizing_gate", "block:unstable_wall", "block:energy_conduit"},
            {"prisma_b", "block:harmonizer_gold", "block:harmonizer_blue", "block:harmonizer_red", "block:harmonizer_violet",
                    "block:harmonizer_emerald", "block:prisma_core_console[facing=south]", "block:prisma_core_trophy"},
            {"items_misc", "item:sun_sap", "item:royal_jelly", "item:perfect_snowflake", "item:unstable_prisma_matter",
                    "item:prisma_plort", "item:nullifier_matrix", "item:nullifier", "block:shadow_sundial_door"},
            // 地形方塊疊在生成時實際的下層方塊上（下|上），檢查草邊泥土帶和下面那格接不接得上
            {"terrain_context", "stack:minecraft:dirt|mcslime:starlight_pink_grass", "stack:minecraft:dirt|mcslime:starlight_blue_grass",
                    "stack:minecraft:coarse_dirt|mcslime:ember_grass", "stack:minecraft:coarse_dirt|mcslime:ember_teal_grass",
                    "stack:minecraft:packed_ice|mcslime:frozen_stone", "stack:mcslime:frozen_stone|mcslime:icy_glacier_stone",
                    "stack:minecraft:snow_block|mcslime:redwood_log[axis=y]", "stack:minecraft:snow_block|mcslime:aurora_pine_log[axis=y]"},
            // 第二批：有內容物的資源節點、Prisma 機關的啟動狀態
            {"nodes_charged", "block:resource_node_mineral[charged=true,resource=jellystone]",
                    "block:resource_node_mineral[charged=true,resource=radiant_ore]",
                    "block:resource_node_geyser[charged=true,resource=deep_brine]",
                    "block:resource_node_geyser[charged=true,resource=primordy_oil]",
                    "block:resource_node_hive[charged=true,resource=wild_honey]",
                    "block:resource_node_hive[charged=true,resource=buzz_wax]"},
            {"prisma_on", "block:light_orb[activated=true]", "block:harmonizer_gold[active=true]",
                    "block:harmonizer_violet[active=true]", "block:energy_conduit[powered=true]",
                    "block:shadow_sundial_door[open=true]", "block:light_source[facing=east]",
                    "block:radiant_projector[facing=west]"},
            // 第三批：兩格高資源節點（排名以 nodes 開頭的用高鏡位）。礦物的五種造型＋空殼
            {"nodes_tall_mineral", "block:resource_node_mineral[charged=true,resource=jellystone]",
                    "block:resource_node_mineral[charged=true,resource=tin_petal]",
                    "block:resource_node_mineral[charged=true,resource=slime_fossil]",
                    "block:resource_node_mineral[charged=true,resource=silky_sand]",
                    "block:resource_node_mineral[charged=true,resource=perfect_snowflake]",
                    "block:resource_node_mineral[charged=false,resource=jellystone]"},
            // 間歇泉（液柱、泡泡、空）與吊掛蜂巢（兩種蜜、空）
            {"nodes_tall_geyser_hive", "block:resource_node_geyser[charged=true,resource=deep_brine]",
                    "block:resource_node_geyser[charged=true,resource=dream_bubble]",
                    "block:resource_node_geyser[charged=false,resource=deep_brine]",
                    "block:resource_node_hive[charged=true,resource=wild_honey]",
                    "block:resource_node_hive[charged=true,resource=royal_jelly]",
                    "block:resource_node_hive[charged=false,resource=wild_honey]"},
            // 第三批 Prisma：導管連接、Tarr、日晷門開關、主控台朝向
            {"prisma_c", "block:energy_conduit[east=true,west=true,powered=true]",
                    "block:energy_conduit[north=true,up=true,east=true]", "block:tarr_growth",
                    "block:shadow_sundial_door", "block:shadow_sundial_door[open=true]",
                    "block:prisma_core_console[facing=east]"},
            // 兩格高 Prisma 機關（2026-12-09；排名以 tall_ 開頭的用高鏡位）
            {"tall_prisma_a", "block:radiant_projector[facing=south]", "block:radiant_projector[facing=east]",
                    "block:light_orb", "block:light_orb[activated=true]", "block:light_source[facing=south]"},
            {"tall_prisma_b", "block:harmonizer_gold", "block:harmonizer_blue[active=true]", "block:harmonizer_red",
                    "block:harmonizer_violet[active=true]", "block:harmonizer_emerald"},
            // 吊在樹上的蜂巢（2026-12-09；hang: 先搭一小段原木＋樹葉，再把蜂巢吊在樹葉下）；最後一個是木架版對照
            // 第三類（地形 session 清單 C，2026-12-09）：水砲台、誘餌、音樂盒單格、寶藏艙
            {"gadgets_c", "block:hydro_turret[facing=south]", "block:hydro_turret[facing=east]",
                    "block:slime_bait[facing=south,food=fruit]", "block:slime_bait[facing=south,food=veggie]",
                    "block:slime_bait[facing=south,food=meat]", "block:slime_bait[facing=south,food=none]"},
            {"nodes_tall_hanging", "hang:resource_node_hive[charged=true,resource=wild_honey]",
                    "hang:resource_node_hive[charged=true,resource=royal_jelly]",
                    "hang:resource_node_hive[charged=false,resource=wild_honey]",
                    "block:resource_node_hive[charged=true,resource=buzz_wax]"},
            // 地形 30 張重繪（2026-12-09）："wall:<方塊>" 疊成 2 寬 × 2 高的牆，看側面平鋪；斜拍看頂面
            {"terrain_rock", "wall:sr2_soft_rock", "wall:sr2_soft_rock_light", "wall:sr2_soft_rock_dark",
                    "wall:ember_boulder_rock", "wall:ember_boulder_rock_dark", "wall:ember_ash_rock", "wall:sr2_soil"},
            {"terrain_sand", "wall:sr2_sand", "wall:sr2_sandstone", "wall:ember_clay_orange", "wall:ember_clay_red",
                    "wall:ember_clay_yellow", "wall:ember_red_shrub", "wall:ruby_grass_block"},
            {"terrain_misc", "wall:sr2_snow", "wall:sr2_glacier_ice", "block:gordo_geyser", "block:guide_beacon",
                    "block:home_portal", "block:sea_fog_lamp", "block:ember_teal_tuft",
                    "block:moondew_flower", "block:moondew_flower[open=true,nectar=true]", "block:moondew_flower[open=true,nectar=false]"},
            {"terrain_items", "item:jetpack_booster", "item:moondew_flower", "item:ember_teal_tuft", "item:sr2_sandstone",
                    "item:ember_clay_orange", "item:ember_clay_red", "item:ember_clay_yellow"},
            // 島際傳送門（story_portal）：3×3 大型傳送台啟動／未啟動，單格啟動／未啟動（"pad3:<NBT>" 鋪 3×3）
            {"story_portal", "pad3:", "pad3:{UnlockFlag:\"gate:capture_locked\"}", "block:story_portal",
                    "block:story_portal{UnlockFlag:\"gate:capture_locked\"}"},
            // 短草風吹動畫（"patch:<草>" 在草方塊上鋪 3×3，看 4 個相位交錯；兩張截圖隔 24 tick，幀不同）
            {"grass_sway", "patch:ember_teal_tuft", "patch:rainbow_short_grass", "patch:rainbow_tall_grass"},
            // 第 D 批：迷宮磚（2×2 牆）與劇情方塊（地圖節點、Plort 門、雕像朝南、間歇泉、極光橋）
            {"batch_d_labyrinth", "wall:labyrinth_stone_brick", "wall:labyrinth_pale_brick", "wall:labyrinth_dark_brick",
                    "wall:gilded_labyrinth_brick", "wall:labyrinth_void_crack"},
            {"batch_d_story", "block:map_data_node", "block:map_data_node[unlocked=true]", "block:plort_door",
                    "block:plort_door[open=true]", "block:plort_statue[facing=south]",
                    "block:plort_statue[facing=south,activated=true]"},
            {"batch_d_bridge", "block:geyser", "block:aurora_bridge[solid=false]", "block:aurora_bridge[solid=true]",
                    "block:plort_door[open=true,axis=z]"},
            {"batch_e_items", "item:sun_sap", "item:royal_jelly", "item:perfect_snowflake", "item:prisma_plort",
                    "item:pink_plort", "item:nullifier_matrix", "item:nullifier"},
            {"sr2_res_1", "item:aqua_glass", "item:black_indigonium", "item:buzz_wax", "item:deep_brine", "item:dream_bubble",
                    "item:drift_crystal", "item:jellystone"},
            {"sr2_res_2", "item:lava_dust", "item:lightning_mote", "item:magma_comb", "item:perfect_snowflake",
                    "item:primordy_oil", "item:radiant_ore", "item:royal_jelly"},
            {"sr2_res_3", "item:silky_sand", "item:slime_fossil", "item:storm_glass", "item:strange_diamond", "item:sun_sap",
                    "item:tin_petal", "item:wild_honey"},
            // 牧場與市場共用面板批：市場看板、市場／精煉廠連結器、傳送台（其餘用到面板的在 towers、refinery、facilities 排）
            {"panels_misc", "block:plort_market_board[facing=south]", "block:market_link", "block:refinery_link",
                    "block:teleporter"},
            // 噴泉依環境：3×3 地面中央嵌 Gordo 噴泉（vent:），或一般噴泉放在地面上（ventup:）；不指定 ground，由方塊自己判斷
            {"geyser_env_a", "vent:sr2_soft_rock|gordo_geyser", "vent:sr2_soft_rock_dark|gordo_geyser",
                    "vent:sr2_soft_rock_light|gordo_geyser", "ventup:sr2_soil|geyser", "ventup:minecraft:dirt|geyser"},
            {"geyser_env_b", "ventup:minecraft:calcite|geyser", "ventup:minecraft:dripstone_block|geyser",
                    "ventup:minecraft:sandstone|geyser", "ventup:ember_boulder_rock|geyser",
                    "ventup:minecraft:stone|geyser[erupting=false]"},
            // 史萊姆海水面：7×7 一格深的水池（"pool:<流體方塊>"），看平鋪格子感與顏色
            {"slime_sea_pool", "pool:slime_sea"},
            // 洞穴裡的地圖資料節點（"cave:<方塊>"）：SR2 洞岩圍出的小洞，南面開口給鏡頭
            {"node_cave", "cave:map_data_node", "cave:map_data_node[unlocked=true]"},
    };

    /** 環境變數 MCSLIME_MODEL_ROWS=名稱,名稱 只拍這幾排（不設就全拍）。 */
    private static int[] modelRowsWanted() {
        String only = System.getenv("MCSLIME_MODEL_ROWS");
        java.util.List<String> names = only == null || only.isBlank() ? null : java.util.Arrays.asList(only.split(","));
        return java.util.stream.IntStream.range(0, MODEL_REVIEW_ROWS.length)
                .filter(i -> names == null || names.contains(MODEL_REVIEW_ROWS[i][0])).toArray();
    }

    private static double modelRowStep(String[] row) {
        return row[1].startsWith("item:") ? 1.25 : row[1].startsWith("wall:") ? 3.0 : row[1].startsWith("pad3:") ? 4.5 : row[1].startsWith("cave:") ? 6.0 : row[1].startsWith("patch:") || row[1].startsWith("vent") ? 4.0 : 2.0;
    }
    private static double modelRowZ(int r) { return -6.0 - (r % 11) * 9.0; }   // 兩欄，每欄 11 排，都在出生點附近的已載入區塊
    private static int modelRowX(int r) { return (r / 11) * 24; }

    private static void modelCmd(IntegratedServer server, String cmd) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
    }

    private static void buildModelReviewScene(IntegratedServer server) {
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        p.getInventory().setItem(0, net.minecraft.world.item.ItemStack.EMPTY);
        for (String rule : new String[]{"randomTickSpeed", "random_tick_speed"}) modelCmd(server, "gamerule " + rule + " 0");
        int g = groundY;
        for (int r = 0; r < MODEL_REVIEW_ROWS.length; r++) {
            String[] row = MODEL_REVIEW_ROWS[r];
            int z = (int) modelRowZ(r);
            double step = modelRowStep(row);
            int x0 = modelRowX(r);
            modelCmd(server, "setblock " + (x0 - 2) + " " + g + " " + z + " minecraft:grass_block");   // 原版像素大小對照
            for (int i = 1; i < row.length; i++) {
                String[] spec = row[i].split(":", 2);
                double x = x0 + (i - 1) * step;
                int bx = (int) Math.floor(x);
                switch (spec[0]) {
                    case "tower" -> {
                        String[] t = spec[1].split(":");
                        String base = "mcslime:" + t[0] + "[facing=south,tier=" + t[1] + ",part=";
                        modelCmd(server, "setblock " + bx + " " + g + " " + z + " " + base + "lower]");
                        modelCmd(server, "setblock " + bx + " " + (g + 1) + " " + z + " " + base + "middle]");
                        modelCmd(server, "setblock " + bx + " " + (g + 2) + " " + z + " " + base + "upper]");
                    }
                    case "stack" -> {
                        String[] st = spec[1].split("\\|");
                        modelCmd(server, "setblock " + bx + " " + g + " " + z + " " + st[0]);
                        modelCmd(server, "setblock " + bx + " " + (g + 1) + " " + z + " " + st[1]);
                    }
                    case "leaf" -> modelCmd(server, "setblock " + bx + " " + (g + 1) + " " + z + " mcslime:" + spec[1]);
                    case "hang" -> {   // 後面一根原木撐著一片樹葉，蜂巢（hanging=true）吊在樹葉正下方
                        for (int dy = 0; dy <= 3; dy++) modelCmd(server, "setblock " + bx + " " + (g + dy) + " " + (z - 1) + " minecraft:oak_log");
                        modelCmd(server, "fill " + (bx - 1) + " " + (g + 3) + " " + (z - 1) + " " + (bx + 1) + " " + (g + 3) + " " + z
                                + " minecraft:oak_leaves[persistent=true]");
                        String st = spec[1].replace("]", ",hanging=true]");
                        modelCmd(server, "setblock " + bx + " " + (g + 2) + " " + z + " mcslime:" + st);
                    }
                    case "block" -> {
                        // 打開的 Plort 門：方塊實體每 5 tick 依進度旗標重設 open，所以接到一個已解鎖的旗標上
                        boolean openDoor = spec[1].startsWith("plort_door[") && spec[1].contains("open=true");
                        if (openDoor) com.pryuan.mcslime.progression.ProgressionSavedData.get(server.overworld()).unlockFlag("mcslime:capture_open");
                        modelCmd(server, "setblock " + bx + " " + g + " " + z + " mcslime:" + spec[1]
                                + (openDoor ? "{GateId:\"mcslime:capture_open\"}" : ""));
                    }
                    case "pad3" -> modelCmd(server, "fill " + (bx - 1) + " " + (g - 1) + " " + (z - 1) + " " + (bx + 1) + " " + (g - 1)
                            + " " + (z + 1) + " mcslime:story_portal" + spec[1]);
                    case "patch" -> {
                        modelCmd(server, "fill " + (bx - 1) + " " + (g - 1) + " " + (z - 1) + " " + (bx + 1) + " " + (g - 1)
                                + " " + (z + 1) + " minecraft:grass_block");
                        boolean dbl = spec[1].endsWith("tall_grass");
                        modelCmd(server, "fill " + (bx - 1) + " " + g + " " + (z - 1) + " " + (bx + 1) + " " + g + " " + (z + 1)
                                + " mcslime:" + spec[1] + (dbl ? "[half=lower]" : ""));
                        if (dbl) modelCmd(server, "fill " + (bx - 1) + " " + (g + 1) + " " + (z - 1) + " " + (bx + 1) + " " + (g + 1)
                                + " " + (z + 1) + " mcslime:" + spec[1] + "[half=upper]");
                    }
                    case "vent", "ventup" -> {
                        String[] vs = spec[1].split("\\|");
                        String ground = vs[0].contains(":") ? vs[0] : "mcslime:" + vs[0];
                        modelCmd(server, "fill " + (bx - 1) + " " + (g - 2) + " " + (z - 1) + " " + (bx + 1) + " " + (g - 1)
                                + " " + (z + 1) + " " + ground);
                        modelCmd(server, "setblock " + (bx + 1) + " " + g + " " + (z - 1) + " " + ground);   // 高度對照
                        modelCmd(server, "setblock " + bx + " " + (spec[0].equals("vent") ? g - 1 : g) + " " + z + " mcslime:" + vs[1]);
                    }
                    case "pool" -> {
                        modelCmd(server, "fill " + (bx - 3) + " " + (g - 9) + " " + (z - 3) + " " + (bx + 3) + " " + (g - 2)
                                + " " + (z + 3) + " minecraft:sand");
                        modelCmd(server, "fill " + (bx - 3) + " " + (g - 1) + " " + (z - 3) + " " + (bx + 3) + " " + (g - 1)
                                + " " + (z + 3) + " mcslime:" + spec[1]);
                        // 1 deep at the edge, 4 around the middle, 8 at the centre: the sea tint follows depth
                        modelCmd(server, "fill " + (bx - 2) + " " + (g - 4) + " " + (z - 2) + " " + (bx + 2) + " " + (g - 2)
                                + " " + (z + 2) + " mcslime:" + spec[1]);
                        modelCmd(server, "fill " + (bx - 1) + " " + (g - 8) + " " + (z - 1) + " " + (bx + 1) + " " + (g - 5)
                                + " " + (z + 1) + " mcslime:" + spec[1]);
                    }
                    case "cave" -> {
                        // a 5x5 pocket of SR2 cave rock (floor, walls, roof), open to the south where the camera stands;
                        // a few wall and roof blocks knocked out so it reads as rock, not a box
                        modelCmd(server, "fill " + (bx - 2) + " " + (g - 1) + " " + (z - 2) + " " + (bx + 2) + " " + (g - 1)
                                + " " + (z + 2) + " mcslime:sr2_cave_floor");
                        modelCmd(server, "fill " + (bx - 2) + " " + g + " " + (z - 2) + " " + (bx + 2) + " " + (g + 3)
                                + " " + (z - 2) + " mcslime:sr2_cave_wall");
                        modelCmd(server, "fill " + (bx - 2) + " " + g + " " + (z - 1) + " " + (bx - 2) + " " + (g + 3)
                                + " " + (z + 1) + " mcslime:sr2_cave_wall");
                        modelCmd(server, "fill " + (bx + 2) + " " + g + " " + (z - 1) + " " + (bx + 2) + " " + (g + 3)
                                + " " + (z + 1) + " mcslime:sr2_cave_wall");
                        modelCmd(server, "fill " + (bx - 2) + " " + (g + 4) + " " + (z - 2) + " " + (bx + 2) + " " + (g + 4)
                                + " " + (z + 1) + " mcslime:sr2_cave_roof");
                        modelCmd(server, "setblock " + (bx - 2) + " " + (g + 3) + " " + (z + 1) + " minecraft:air");
                        modelCmd(server, "setblock " + (bx + 2) + " " + (g + 2) + " " + (z + 1) + " minecraft:air");
                        modelCmd(server, "setblock " + (bx + 1) + " " + (g + 4) + " " + (z + 1) + " minecraft:air");
                        modelCmd(server, "setblock " + bx + " " + g + " " + z + " mcslime:" + spec[1]);
                    }
                    case "wall" -> modelCmd(server, "fill " + bx + " " + g + " " + z + " " + (bx + 1) + " " + (g + 1) + " " + z
                            + " mcslime:" + spec[1]);
                    case "item" -> modelCmd(server, String.format(java.util.Locale.ROOT,
                            "summon minecraft:item_display %.3f %.3f %.3f {item:{id:\"mcslime:%s\",count:1},item_display:\"none\","
                                    + "transformation:{left_rotation:[0f,0.2588f,0f,0.9659f],right_rotation:[0f,0f,0f,1f],"
                                    + "translation:[0f,0f,0f],scale:[2f,2f,2f]}}", x + 0.5, g + 1.0, z + 0.5, spec[1]));
                    default -> { }
                }
            }
        }
    }

    /** Two shots per row (3/4 view, then a straight close-up), 24 ticks apart so chunks and models settle. */
    private static void tickStageModels(Minecraft mc, IntegratedServer server, int t) {
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> buildModelReviewScene(server));
        }
        int k = t - 40;
        if (k < 0 || k % 24 != 0) return;
        int shot = k / 24;
        int[] wanted = modelRowsWanted();
        if (shot > 0) {   // 上一個鏡位已經穩定 24 tick，先拍它
            int pr = wanted[(shot - 1) / 2];
            grab(mc, "models_" + String.format(java.util.Locale.ROOT, "%02d_", pr) + MODEL_REVIEW_ROWS[pr][0]
                    + ((shot - 1) % 2 == 0 ? "_angle.png" : "_close.png"));
        }
        if (shot / 2 >= wanted.length) {
            mc.stop();
            return;
        }
        int r = wanted[shot / 2];
        String[] row = MODEL_REVIEW_ROWS[r];
        boolean tall = row[1].startsWith("tower:") || row[1].startsWith("stack:") || row[0].startsWith("nodes_tall") || row[0].startsWith("tall_")
                || row[1].startsWith("wall:") || row[1].startsWith("patch:");
        double cx = row[1].startsWith("pad3:") ? modelRowX(r) + 2.0   // 傳送台：對準兩個 3×3 中間
                : modelRowX(r) + ((row.length - 2) * modelRowStep(row)) / 2.0 - 0.5;
        double z = modelRowZ(r);
        double ty = groundY + (tall ? 1.5 : 0.6);
        boolean close = shot % 2 == 1;
        double dist = (row[1].startsWith("pad3:") ? 8.0 : tall ? 9.0 : 6.5) * (close ? 0.75 : 1.0);
        double dx = close ? 0.0 : dist * 0.45;
        double dz = close ? dist : dist * 0.9;
        boolean pad = row[1].startsWith("pad3:");
        double dy = pad ? (close ? 1.5 : 6.5) : close ? 1.2 : 2.6;   // 傳送台：平視看光柱、斜上看台面
        float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));   // 朝向 (-dx, -dz)
        float pitch = (float) Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        setCamera(server, cx + 0.5 + dx, ty + dy - 1.62, z + 0.5 + dz, yaw, pitch);
    }

    // ---- terrain session: Rainbow Fields reshape (SR2 art language), MCSLIME_CAPTURE_STAGE=rf_reshape
    // spawn plateau and its rim domes, a cypress on a dome boulder, a pink coral cluster, a highland bonsai with its
    // glowing vines (day and night), the rainbow grass sea and aerials. Targets are found by scanning the generated
    // world for the reshape's own blocks around the spawn (coral, cypress) and on the north-west highland (vines).
    private static final int RFR_STEP = 220;
    private static final String[] RFR_NAMES = {"plateau_eye", "plateau_rim_domes", "plateau_aerial", "cypress_dome",
            "coral_cluster", "bonsai_vines_day", "bonsai_vines_night", "grass_sea", "grass_sea_aerial", "island_aerial"};
    private static BlockPos rfrCoral, rfrCypress, rfrVine;

    /** The block of {@code target} nearest (cx, cz) within the square of half-size {@code r}, scanning every {@code step}. */
    private static BlockPos rfrFind(ServerLevel level, net.minecraft.world.level.block.Block target, int cx, int cz, int r, int step) {
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (int x = cx - r; x <= cx + r; x += step) {
            for (int z = cz - r; z <= cz + r; z += step) {
                level.getChunk(x >> 4, z >> 4);
                int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top; y > top - 30; y--) {
                    if (level.getBlockState(new BlockPos(x, y, z)).is(target)) {
                        double d = (x - cx) * (double) (x - cx) + (z - cz) * (double) (z - cz);
                        if (d < bd) { bd = d; best = new BlockPos(x, y, z); }
                        break;
                    }
                }
            }
        }
        return best;
    }

    /** Camera at (x, y, z) looking at (tx, ty, tz). */
    private static void rfrAim(IntegratedServer server, double x, double y, double z, double tx, double ty, double tz) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(ty - y, Math.hypot(tx - x, tz - z)));
        setCamera(server, x, y, z, yaw, pitch);
    }

    private static void tickStageRfReshape(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
            ServerLevel level = server.overworld();
            com.pryuan.mcslime.world.archipelago.SpawnPlateau.placeGuideBeacon(level);
            rfrCoral = rfrFind(level, com.pryuan.mcslime.registry.McSlimeBlocks.RF_CORAL_ROCK.get(), 0, 0, 210, 3);
            rfrCypress = rfrFind(level, com.pryuan.mcslime.registry.McSlimeBlocks.RF_CYPRESS_LEAVES.get(), 70, 70, 90, 2);
            rfrVine = rfrFind(level, com.pryuan.mcslime.registry.McSlimeBlocks.RF_GLOW_VINE.get(), -230, -230, 170, 3);
            McSlimeMod.LOGGER.info("[RfReshape] coral={} cypress={} vine={}", rfrCoral, rfrCypress, rfrVine);
        });
        if (t == 40) raLook(server, 0.5, 1.62, 22.5, 0.5, -40, 4);   // let the plateau's chunks render first
        if (t < 400) return;
        int i = (t - 400) / RFR_STEP, local = (t - 400) % RFR_STEP;
        if (i >= RFR_NAMES.length) {
            if (local == 0) mc.stop();
            return;
        }
        if (local == 0) {
            switch (i) {
                case 0 -> raLook(server, 0.5, 1.62, 22.5, 0.5, -40, 4);
                case 1 -> raLook(server, 14.5, 1.62, 6.5, 45, -20, 2);
                case 2 -> setCamera(server, 0.5, 150, 120.5, 180, 38);
                case 3 -> { if (rfrCypress != null) rfrAim(server, rfrCypress.getX() + 26.5, rfrCypress.getY() + 6, rfrCypress.getZ() + 22.5,
                        rfrCypress.getX() + 0.5, rfrCypress.getY() - 6, rfrCypress.getZ() + 0.5); }   // from above the boulder's shoulder
                case 4 -> { if (rfrCoral != null) rfrAim(server, rfrCoral.getX() + 16.5, rfrCoral.getY() + 3, rfrCoral.getZ() + 14.5,
                        rfrCoral.getX() + 0.5, rfrCoral.getY() - 4, rfrCoral.getZ() + 0.5); }
                case 5, 6 -> {
                    if (i == 6) server.execute(() -> server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(), "time set 18000"));
                    if (rfrVine != null) rfrAim(server, rfrVine.getX() + 13.5, rfrVine.getY() - 4, rfrVine.getZ() + 11.5,
                            rfrVine.getX() + 0.5, rfrVine.getY() + 1, rfrVine.getZ() + 0.5);   // the crown's underside and the strands
                }
                case 7 -> {
                    server.execute(() -> server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(), "time set 6000"));
                    raLook(server, 0.5, 2.2, 72.5, 0.5, 200, 6);
                }
                case 8 -> setCamera(server, 0.5, 115, 140.5, 0, 32);
                case 9 -> setCamera(server, 0.5, 260, 300.5, 180, 50);
                default -> { }
            }
        }
        if (local == RFR_STEP - 20) grab(mc, "rf_reshape_" + String.format("%02d", i + 1) + "_" + RFR_NAMES[i] + ".png");
    }

    // ---- grass blades session: GPU grass blades on the Rainbow Fields, MCSLIME_CAPTURE_STAGE=grass_blades
    // a meadow with a tall grass tuft: eye level, low close-up, tufts from above, night with a torch, then the same
    // wide view with the blades on and off, logging the average FPS of each.
    private static final int GB_STEP = 240;
    private static final String[] GB_NAMES = {"meadow_eye", "meadow_low", "tufts_close", "night_torch", "wide_blades_on", "wide_blades_off"};
    private static BlockPos gbSpot;
    private static int gbFpsSum, gbFpsN;

    private static void tickStageGrassBlades(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
            gbSpot = rfrFind(server.overworld(), com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_TALL_GRASS.get(), 0, 72, 48, 2);
            McSlimeMod.LOGGER.info("[GrassBladesStage] tall grass at {}", gbSpot);
        });
        if (t == 6) {   // FPS is measured below: no AFK frame cap, no frame limit
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            mc.options.framerateLimit().set(260);
        }
        if (t == 40) raLook(server, 0.5, 1.62, 72.5, 0.5, 90, 10);   // let the meadow's chunks render first
        if (t < 400) return;
        int i = (t - 400) / GB_STEP, local = (t - 400) % GB_STEP;
        if (i >= GB_NAMES.length) {
            if (local == 0) {
                System.clearProperty("mcslime.grassBlades");
                mc.stop();
            }
            return;
        }
        BlockPos s = gbSpot != null ? gbSpot : new BlockPos(0, 70, 72);
        if (local == 0) {
            switch (i) {
                case 0 -> rfrAim(server, s.getX() + 6.5, s.getY() + 1.62, s.getZ() + 5.5, s.getX() + 0.5, s.getY() + 0.5, s.getZ() + 0.5);
                case 1 -> rfrAim(server, s.getX() + 3.2, s.getY() + 0.55, s.getZ() + 2.4, s.getX() + 0.5, s.getY() + 0.5, s.getZ() + 0.5);
                case 2 -> rfrAim(server, s.getX() + 2.0, s.getY() + 2.6, s.getZ() + 1.6, s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
                case 3 -> server.execute(() -> {
                    var src = server.createCommandSourceStack().withSuppressedOutput();
                    server.getCommands().performPrefixedCommand(src, "time set 18000");
                    ServerLevel level = server.overworld();
                    BlockPos torch = s.offset(2, 0, 1);
                    if (level.getBlockState(torch).canBeReplaced()) level.setBlock(torch, net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState(), 3);
                    rfrAim(server, s.getX() + 6.5, s.getY() + 1.62, s.getZ() + 5.5, s.getX() + 1.5, s.getY() + 0.3, s.getZ() + 1.0);
                });
                case 4 -> {
                    server.execute(() -> server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(), "time set 6000"));
                    rfrAim(server, s.getX() + 0.5, s.getY() + 1.62, s.getZ() + 18.5, s.getX() + 0.5, s.getY(), s.getZ() - 10.5);
                }
                case 5 -> System.setProperty("mcslime.grassBlades", "0");   // same camera, blades off
                default -> { }
            }
        }
        if (i >= 4 && local >= 100 && local < 200) {
            gbFpsSum += mc.getFps();
            gbFpsN++;
        }
        if (i >= 4 && local == 200) {
            McSlimeMod.LOGGER.info("[GrassBladesStage] {} avgFps={}", GB_NAMES[i], gbFpsN == 0 ? 0 : gbFpsSum / gbFpsN);
            gbFpsSum = 0;
            gbFpsN = 0;
        }
        if (local == GB_STEP - 20) grab(mc, "grass_blades_" + String.format("%02d", i + 1) + "_" + GB_NAMES[i] + ".png");
    }

    // ---- 作物擺動距離（MCSLIME_CAPTURE_STAGE=crop_sway_distance）：GPU 草開著，在平地上種一塊 13 x 13 的成熟作物田，
    // 另外往北每 24 格再種一塊（遠處的田）。鏡頭從南邊看同一塊田：10 格、約 48 格前後、90 格；再從 36 格往後退到 64 格，
    // 每走 2 格拍一張（看交界有沒有跳動、閃爍或空窗）。最後在 30 格處量 FPS：新做法一次、全部擺動（舊做法）一次。
    private static BlockPos csdSpot;
    private static int csdFpsSum, csdFpsN;

    private static void tickStageCropSwayDistance(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            mc.options.renderDistance().set(12);
            System.setProperty("mcslime.grassBlades", "1");
            server.execute(() -> {
                var src = server.createCommandSourceStack().withSuppressedOutput();
                for (String c : new String[]{"gamemode spectator @a", "weather clear", "time set 6000", "gamerule advance_time false", "gamerule random_tick_speed 0"})
                    server.getCommands().performPrefixedCommand(src, c);
                ServerLevel level = server.overworld();
                int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, -40);
                BlockPos g = new BlockPos(0, gy - 1, -40);
                csdSpot = g;
                var grass = com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_GRASS_BLOCK.get().defaultBlockState();
                net.minecraft.world.level.block.Block[] crops = {
                        com.pryuan.mcslime.registry.McSlimeBlocks.HEART_BEET_CROP.get(), com.pryuan.mcslime.registry.McSlimeBlocks.SLIME_CARROT_CROP.get(),
                        com.pryuan.mcslime.registry.McSlimeBlocks.ODD_ONION_CROP.get(), com.pryuan.mcslime.registry.McSlimeBlocks.OCA_OCA_CROP.get()};
                for (int dx = -14; dx <= 14; dx++) for (int dz = -120; dz <= 100; dz++) {   // flat meadow from the near shots to the far fields
                    BlockPos q = g.offset(dx, 0, dz);
                    level.setBlock(q, grass, 2);
                    level.setBlock(q.below(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
                    for (int dy = 1; dy <= 12; dy++) level.setBlock(q.above(dy), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
                for (int f = 0; f < 5; f++) {   // the field under test (f = 0) and four more, 24 apart to the north
                    for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
                        BlockPos soil = g.offset(dx, 0, dz - f * 24);
                        level.setBlock(soil, net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState(), 2);
                        level.setBlock(soil.above(), crops[Math.floorMod(dx + f, crops.length)].defaultBlockState()
                                .setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, com.pryuan.mcslime.block.SlimeCropBlock.MAX_AGE), 2);
                    }
                }
                McSlimeMod.LOGGER.info("[CropSwayDistance] field at {}", g);
            });
            return;
        }
        if (t < 200 || csdSpot == null) return;
        double fx = csdSpot.getX() + 0.5, fy = csdSpot.getY() + 1.0, fz = csdSpot.getZ() + 0.5;
        // (distance south of the field's middle, name); the camera sits 4 + d/8 up, looking at the field
        double[] dist = {10, 44, 48, 52, 56, 90};
        String[] name = {"near_10", "edge_44", "edge_48", "edge_52", "edge_56", "far_90"};
        int k = (t - 200) / 70, at = (t - 200) % 70;
        if (k < dist.length) {
            if (at == 0) ftAim(server, fx + 3, fy + 4 + dist[k] / 8, fz + dist[k], fx, fy, fz);
            if (at == 64) grab(mc, "crop_sway_distance_" + String.format("%02d", k + 1) + "_" + name[k] + ".png");
            return;
        }
        int walk = t - 200 - dist.length * 70;   // the walk out: 36 -> 64, 2 blocks a step, 10 ticks a step
        if (walk < 150) {
            int step = walk / 10, sub = walk % 10;
            double d = 36 + step * 2;
            if (sub == 0) ftAim(server, fx + 3, fy + 4 + d / 8, fz + d, fx, fy, fz);
            if (sub == 8) grab(mc, "crop_sway_distance_walk_" + String.format("%02d", step) + "_" + (int) d + ".png");
            return;
        }
        int fps = walk - 150;   // FPS at 30 out looking north over all five fields: this switch, then every crop swaying
        if (fps == 0) ftAim(server, fx + 3, fy + 8, fz + 30, fx, fy, fz - 60);   // (measured after 100 ticks of settling)
        if (fps == 300) {
            System.setProperty("mcslime.cropSwayAll", "true");
            mc.levelExtractor.allChanged();
        }
        if (fps >= 100 && fps < 250 || fps >= 400 && fps < 550) {
            csdFpsSum += mc.getFps();
            csdFpsN++;
        }
        if (fps == 250 || fps == 550) {
            McSlimeMod.LOGGER.info("[CropSwayDistance] {} avgFps={}", fps == 250 ? "switch" : "allSway", csdFpsN == 0 ? 0 : csdFpsSum / csdFpsN);
            csdFpsSum = 0;
            csdFpsN = 0;
        }
        if (fps == 560) grab(mc, "crop_sway_distance_fps_view.png");
        if (fps == 570) {
            System.clearProperty("mcslime.cropSwayAll");
            mc.levelExtractor.allChanged();
        }
        if (fps < 600) return;
        // growing (GPU only): the field's front row drops to stage 2, then goes up to 3 while we watch, five frames
        // over the 3 s; then the camera goes far away (the chunks unload), the field is set to stage 1 and the camera
        // comes back: it must show stage 1 at once, not the whole field growing
        int g = fps - 600;
        if (g == 0) ftAim(server, fx + 0.5, fy + 1.7, fz + 7.9, fx + 0.5, fy + 0.2, fz + 5.5);
        if (g == 5) csdSetRow(server, 2);
        if (g == 80) csdSetRow(server, 3);
        if (g == 76) grab(mc, "crop_sway_distance_grow_0_before.png");
        for (int f = 0; f < 5; f++)
            if (g == 82 + f * 14) {
                grab(mc, "crop_sway_distance_grow_" + (f + 1) + ".png");
                McSlimeMod.LOGGER.info("[CropSwayDistance] grow frame {}: {} crops growing", f + 1, com.pryuan.mcslime.client.render.grass.SwayingPlants.growingNow());
            }
        if (g == 170) grab(mc, "crop_sway_distance_grow_6_after.png");
        if (g == 180) ftAim(server, fx + 600, fy + 40, fz + 600, fx + 600, fy, fz + 590);
        if (g == 260) server.execute(() -> {
            ServerLevel level = server.overworld();
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
                BlockPos c = csdSpot.offset(dx, 1, dz);
                net.minecraft.world.level.block.state.BlockState st = level.getBlockState(c);
                if (st.getBlock() instanceof com.pryuan.mcslime.block.SlimeCropBlock)
                    level.setBlock(c, st.setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, 1), 2);
            }
        });
        if (g == 300) ftAim(server, fx + 3, fy + 5, fz + 16, fx, fy, fz);
        if (g == 330) {
            grab(mc, "crop_sway_distance_reload_1.png");
            McSlimeMod.LOGGER.info("[CropSwayDistance] after reload: {} crops growing", com.pryuan.mcslime.client.render.grass.SwayingPlants.growingNow());
        }
        if (g == 345) grab(mc, "crop_sway_distance_reload_2.png");
        if (g == 400) grab(mc, "crop_sway_distance_reload_3.png");
        if (g == 420) {
            System.clearProperty("mcslime.grassBlades");
            mc.stop();
        }
    }

    // ---- 果樹平滑長大（MCSLIME_CAPTURE_STAGE=fruit_growth）：GPU 草開著，平地上種 12 棵果樹（7 種輪流）。第一棵是 Pogofruit，
    // 有葉子底下的果實，也有垂吊的果實方塊。白天、夜晚、樹蔭下（樹頂上加一片木板屋頂）各做一次：葉子設回 stage 2、
    // 垂吊果實設回 stage 1（往回設，不播），再往上一階（播放），連拍 5 格、2.85 秒時一張（還在擺動管線）、
    // 長完換回 chunk mesh 後一張（比亮度）。然後走遠、把整片果園設回 stage 1、再走回來（不能一起長）。
    // 最後整片果園一起長一階，量 FPS。[FruitSplit] 在模型載入時記下每種葉子每階每個變體的葉面／果實 quad 數。
    private static final java.util.List<BlockPos> FG_TREES = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static int fgFpsSum, fgFpsN;

    private static void fgSet(IntegratedServer server, int tree, int leaves, int hanging) {
        server.execute(() -> {
            ServerLevel level = server.overworld();
            java.util.List<BlockPos> trees = tree < 0 ? FG_TREES : java.util.List.of(FG_TREES.get(tree));
            for (BlockPos base : trees)
                for (BlockPos q : BlockPos.betweenClosed(base.offset(-4, 0, -4), base.offset(4, 12, 4))) {
                    net.minecraft.world.level.block.state.BlockState st = level.getBlockState(q);
                    if (st.getBlock() instanceof com.pryuan.mcslime.block.FruitingLeavesBlock)
                        level.setBlock(q, st.setValue(com.pryuan.mcslime.block.FruitingLeavesBlock.AGE, leaves), 2);
                    else if (st.getBlock() instanceof com.pryuan.mcslime.block.HangingFruitBlock)
                        level.setBlock(q, st.setValue(com.pryuan.mcslime.block.HangingFruitBlock.AGE, hanging), 2);
                }
        });
    }

    private static void tickStageFruitGrowth(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            mc.options.renderDistance().set(12);
            System.setProperty("mcslime.grassBlades", "1");
            server.execute(() -> {
                var src = server.createCommandSourceStack().withSuppressedOutput();
                for (String c : new String[]{"gamemode spectator @a", "weather clear", "time set 6000", "gamerule advance_time false", "gamerule random_tick_speed 0"})
                    server.getCommands().performPrefixedCommand(src, c);
                ServerLevel level = server.overworld();
                int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 60);
                var grass = com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_GRASS_BLOCK.get().defaultBlockState();
                for (int x = -16; x <= 44; x++) for (int z = 36; z <= 100; z++) {
                    BlockPos q = new BlockPos(x, gy - 1, z);
                    level.setBlock(q, grass, 2);
                    level.setBlock(q.below(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
                    for (int dy = 1; dy <= 16; dy++) level.setBlock(q.above(dy), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
                com.pryuan.mcslime.block.FruitTreeSaplingBlock[] saps = {
                        com.pryuan.mcslime.registry.McSlimeBlocks.POGOFRUIT_SAPLING.get(), com.pryuan.mcslime.registry.McSlimeBlocks.MINT_MANGO_SAPLING.get(),
                        com.pryuan.mcslime.registry.McSlimeBlocks.CUBERRY_SAPLING.get(), com.pryuan.mcslime.registry.McSlimeBlocks.PHASE_LEMON_SAPLING.get(),
                        com.pryuan.mcslime.registry.McSlimeBlocks.POMEGRANITE_SAPLING.get(), com.pryuan.mcslime.registry.McSlimeBlocks.PRICKLE_PEAR_SAPLING.get(),
                        com.pryuan.mcslime.registry.McSlimeBlocks.POLARICHERRY_SAPLING.get()};
                FG_TREES.clear();
                for (int i = 0; i < 12; i++) {
                    BlockPos p = new BlockPos((i % 4) * 9, gy, 50 + (i / 4) * 12);
                    saps[i % saps.length].growTree(level, p, level.getRandom());
                    FG_TREES.add(p);
                }
                McSlimeMod.LOGGER.info("[FruitGrowthStage] trees at {}", FG_TREES);
            });
            return;
        }
        if (t < 200 || FG_TREES.isEmpty()) return;
        if (t == 200) fgSet(server, -1, 2, 1);
        BlockPos a = FG_TREES.getFirst();
        int k = (t - 260) / 300, at = (t - 260) % 300;
        String[] light = {"day", "night", "shade"};
        if (t >= 260 && k < light.length) {
            if (at == 0) {
                int kk = k;
                server.execute(() -> {
                    var src = server.createCommandSourceStack().withSuppressedOutput();
                    server.getCommands().performPrefixedCommand(src, kk == 1 ? "time set 18000" : "time set 6000");
                    if (kk == 2) {   // shade: a plank roof over the first tree
                        ServerLevel level = server.overworld();
                        int top = a.getY() + 9;
                        for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++)
                            level.setBlock(new BlockPos(a.getX() + dx, top, a.getZ() + dz), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), 2);
                    }
                });
                ftAim(server, a.getX() + 0.5, a.getY() + 2.6, a.getZ() + 6.5, a.getX() + 0.5, a.getY() + 3.2, a.getZ() + 0.5);
            }
            if (at == 20) fgSet(server, 0, 2, 1);
            if (at == 100) grab(mc, "fruit_growth_" + light[k] + "_0_before.png");
            if (at == 110) fgSet(server, 0, 3, 2);
            for (int f = 0; f < 5; f++) if (at == 113 + f * 12) {
            grab(mc, "fruit_growth_" + light[k] + "_" + (f + 1) + ".png");
            if (f == 0) McSlimeMod.LOGGER.info("[FruitGrowthStage] {}: {} fruit growing", light[k], com.pryuan.mcslime.client.render.grass.FruitGrowth.growingNow());
        }
            if (at == 167) grab(mc, "fruit_growth_" + light[k] + "_late.png");
            if (at == 230) grab(mc, "fruit_growth_" + light[k] + "_after.png");
            return;
        }
        int r = t - 260 - light.length * 300;
        if (r == 0) {   // reload: away, the orchard back to stage 1, then back
            server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000"));
            ftAim(server, a.getX() + 700, a.getY() + 40, a.getZ() + 700, a.getX() + 700, a.getY(), a.getZ() + 690);
        }
        if (r == 80) fgSet(server, -1, 1, 0);
        if (r == 160) ftAim(server, a.getX() + 14, a.getY() + 9, a.getZ() - 10, a.getX() + 14, a.getY() + 3, a.getZ() + 14);
        if (r == 190) {
            grab(mc, "fruit_growth_reload_1.png");
            McSlimeMod.LOGGER.info("[FruitGrowthStage] after reload: {} fruit growing", com.pryuan.mcslime.client.render.grass.FruitGrowth.growingNow());
        }
        if (r == 205) grab(mc, "fruit_growth_reload_2.png");
        if (r == 260) grab(mc, "fruit_growth_reload_3.png");
        // FPS: the whole orchard idle, then the whole orchard growing a stage at once
        if (r >= 280 && r < 340 || r >= 382 && r < 440) {
            fgFpsSum += mc.getFps();
            fgFpsN++;
        }
        if (r == 340 || r == 440) {
            McSlimeMod.LOGGER.info("[FruitGrowthStage] {} avgFps={}", r == 340 ? "orchardIdle" : "orchardGrowing", fgFpsN == 0 ? 0 : fgFpsSum / fgFpsN);
            fgFpsSum = 0;
            fgFpsN = 0;
        }
        if (r == 380) fgSet(server, -1, 2, 1);
        if (r == 400) {
            grab(mc, "fruit_growth_orchard_growing.png");
            McSlimeMod.LOGGER.info("[FruitGrowthStage] orchard: {} fruit growing", com.pryuan.mcslime.client.render.grass.FruitGrowth.growingNow());
        }
        if (r == 520) {
            System.clearProperty("mcslime.grassBlades");
            mc.stop();
        }
    }

    /** The test field's front row (dz = 6) set to {@code age}. */
    private static void csdSetRow(IntegratedServer server, int age) {
        server.execute(() -> {
            ServerLevel level = server.overworld();
            for (int dx = -6; dx <= 6; dx++) {
                BlockPos c = csdSpot.offset(dx, 1, 6);
                net.minecraft.world.level.block.state.BlockState st = level.getBlockState(c);
                if (st.getBlock() instanceof com.pryuan.mcslime.block.SlimeCropBlock)
                    level.setBlock(c, st.setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, age), 3);
            }
        });
    }

    // ---- terrain session: swaying garden crops, MCSLIME_CAPTURE_STAGE=plant_sway
    // A row of the 8 crops, ripe, on farmland in the Rainbow Fields; two frames 0.4 s apart show the sway, the last
    // shot has the GPU grass off (crops back in the chunk mesh) to check the model is drawn the same.
    private static final int PS_STEP = 200;
    private static final String[] PS_NAMES = {"crops_eye", "crops_eye_later", "flowers_close", "crops_off"};
    private static BlockPos psSpot;

    private static void tickStagePlantSway(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
            server.getCommands().performPrefixedCommand(src, "gamerule random_tick_speed 0");
            ServerLevel level = server.overworld();
            BlockPos g = rfrFind(level, com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_GRASS_BLOCK.get(), 0, 72, 48, 2);
            if (g == null) g = new BlockPos(0, 70, 72);
            psSpot = g;
            net.minecraft.world.level.block.Block[] crops = {
                    com.pryuan.mcslime.registry.McSlimeBlocks.SLIME_CARROT_CROP.get(), com.pryuan.mcslime.registry.McSlimeBlocks.WATER_LETTUCE_CROP.get(),
                    com.pryuan.mcslime.registry.McSlimeBlocks.HEART_BEET_CROP.get(), com.pryuan.mcslime.registry.McSlimeBlocks.OCA_OCA_CROP.get(),
                    com.pryuan.mcslime.registry.McSlimeBlocks.ODD_ONION_CROP.get(), com.pryuan.mcslime.registry.McSlimeBlocks.SILVER_PARSNIP_CROP.get(),
                    com.pryuan.mcslime.registry.McSlimeBlocks.GILDED_GINGER_CROP.get(), com.pryuan.mcslime.registry.McSlimeBlocks.TURBO_TATER_CROP.get()};
            for (int i = 0; i < 8; i++) {
                for (int row = 0; row < 2; row++) {   // two rows: ripe in front, one stage younger behind
                    BlockPos soil = g.offset(i - 4, 0, row);
                    for (int dy = 1; dy <= 9; dy++) level.setBlock(soil.above(dy), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                    level.setBlock(soil, net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState(), 2);
                    level.setBlock(soil.above(), crops[i].defaultBlockState().setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, 3 - row), 2);
                }
            }
            // a row of the islands' flowers and mushrooms (3D models) behind the crops, on grass
            net.minecraft.world.level.block.Block[] plants = {
                    com.pryuan.mcslime.registry.McSlimeBlocks.EV_OCHRE_POPPY.get(), com.pryuan.mcslime.registry.McSlimeBlocks.EV_SUN_DAISY.get(),
                    com.pryuan.mcslime.registry.McSlimeBlocks.EV_TEAL_BELL.get(), com.pryuan.mcslime.registry.McSlimeBlocks.EMBER_SPIKE_FLOWER.get(),
                    com.pryuan.mcslime.registry.McSlimeBlocks.STAR_BLOOM_FLOWER.get(), com.pryuan.mcslime.registry.McSlimeBlocks.AURORA_FLOWER.get(),
                    com.pryuan.mcslime.registry.McSlimeBlocks.PB_FROST_FLOWER.get(), com.pryuan.mcslime.registry.McSlimeBlocks.MOONDEW_FLOWER.get(),
                    com.pryuan.mcslime.registry.McSlimeBlocks.SS_SPIRAL_SHROOM.get(), com.pryuan.mcslime.registry.McSlimeBlocks.STARLIGHT_GLOW_SHROOM_BLUE.get(),
                    com.pryuan.mcslime.registry.McSlimeBlocks.STARLIGHT_GLOW_SHROOM_PINK.get()};
            for (int dx = -6; dx <= 6; dx++) {   // clear the meadow's plants round the plot so the camera sees it
                for (int dz = -5; dz <= 5; dz++) {
                    if (dz >= 0 && dz <= 1 && dx >= -4 && dx <= 3) continue;
                    BlockPos q = g.offset(dx, 0, dz);
                    level.setBlock(q, com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_GRASS_BLOCK.get().defaultBlockState(), 2);
                    for (int dy = 1; dy <= 9; dy++) level.setBlock(q.above(dy), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);   // and any tree over it
                }
            }
            for (int i = 0; i < plants.length; i++) level.setBlock(g.offset(i - 5, 1, 3), plants[i].defaultBlockState(), 2);
            McSlimeMod.LOGGER.info("[PlantSwayStage] crops at {}", g);
        });
        if (t < 300) return;
        int i = (t - 300) / PS_STEP, local = (t - 300) % PS_STEP;
        if (i >= PS_NAMES.length) {
            if (local == 0) {
                System.clearProperty("mcslime.grassBlades");
                mc.stop();
            }
            return;
        }
        BlockPos s = psSpot != null ? psSpot : new BlockPos(0, 70, 72);
        if (local == 0 || local == 40) {   // aim twice: the first teleport can land before the stage's chunks settle
            switch (i) {
                case 0, 1, 3 -> rfrAim(server, s.getX() - 0.5, s.getY() + 2.3, s.getZ() - 1.9, s.getX() - 0.5, s.getY() + 1.0, s.getZ() + 0.8);   // the crops, close
                case 2 -> rfrAim(server, s.getX() - 0.5, s.getY() + 1.7, s.getZ() + 0.4, s.getX() - 0.5, s.getY() + 1.3, s.getZ() + 3.5);   // the flower row, close and low
                default -> { }
            }
            if (i == 3) System.setProperty("mcslime.grassBlades", "0");
        }
        int at = i == 1 ? PS_STEP - 12 : PS_STEP - 20;   // shot 2: 8 ticks (0.4 s) later in its own step than shot 1
        if (local == at) grab(mc, "plant_sway_" + String.format("%02d", i + 1) + "_" + PS_NAMES[i] + ".png");
    }

    // ---- terrain session: Ember Valley reshape (SR2 art language), MCSLIME_CAPTURE_STAGE=ev_reshape
    // the amber creek valley (east), the rock cavern and its geyser, the teal waterfall canyon and the vault's curtain
    // (north), the volcano and the charred highland (west), the Batty lava cave, and the volcano at night. Cameras sit
    // a fixed height over the generated ground at their column, so they work on any seed.
    private static final int EVR_STEP = 240;
    private static final String[] EVR_NAMES = {"east_valley_aerial", "east_valley_eye", "east_cliffs", "rock_cavern_mouth",
            "rock_cavern_inside", "north_waterfall_vault", "north_canyon_aerial", "volcano_aerial", "volcanic_highland_eye",
            "lava_cave_mouth", "lava_cave_inside", "volcano_night", "vault_cavern_inside", "rf_grotto_inside",
            "ss_gordo_cave_from_tunnel", "ss_exploration_cave", "charwood_close", "palm_close"};
    private static BlockPos evrGeyser, evrBattyDoor, evrRfGeyser, evrSsCave, evrCharwood, evrPalm;

    private static int evrGround(ServerLevel level, double x, double z) {
        level.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        // over the tree tops (a camera inside a crown sees only leaves), and never under the sea's surface
        return Math.max(63, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z)));
    }

    /** Camera dy over the ground at (x, z), looking at a point tdy over the ground at (tx, tz). */
    private static void evrAt(IntegratedServer server, double x, double z, double dy, double tx, double tz, double tdy) {
        server.execute(() -> {
            ServerLevel level = server.overworld();
            double y = evrGround(level, x, z) + dy, ty = evrGround(level, tx, tz) + tdy;
            rfrAim(server, x, y, z, tx, ty, tz);
        });
    }

    private static BlockPos evrFindDeep(ServerLevel level, net.minecraft.world.level.block.Block target, int cx, int cz, int r) {
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                level.getChunk(x >> 4, z >> 4);
                for (int y = 140; y > 40; y--) {
                    if (level.getBlockState(new BlockPos(x, y, z)).is(target)) {
                        double d = (x - cx) * (double) (x - cx) + (z - cz) * (double) (z - cz);
                        if (d < bd) { bd = d; best = new BlockPos(x, y, z); }
                        break;
                    }
                }
            }
        }
        return best;
    }

    /** Inside cave {@code kind}: from the tunnel, 13 south of the centre, looking north across the stage. */
    private static void evrCave(IntegratedServer server, int kind) {
        var ev = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.ember();
        if (ev == null || ev.grottoCentres().size() <= kind) return;
        double[] g = ev.grottoCentres().get(kind);
        double fy = g[2] + com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.BASE_Y + 1;
        rfrAim(server, g[0], fy + 3.2, g[1] + 13, g[0], fy + 4, g[1] - 8);
    }

    /** Cave {@code kind}'s massif from outside: south-east of it, looking at the tunnel's mouth. */
    private static void evrMassif(IntegratedServer server, int kind) {
        var ev = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.ember();
        if (ev == null || ev.grottoCentres().size() <= kind) return;
        double[] g = ev.grottoCentres().get(kind);
        evrAt(server, g[0] + 40, g[1] + 62, 14, g[0], g[1] + 10, 8);
    }

    private static void tickStageEvReshape(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
            ServerLevel level = server.overworld();
            evrGeyser = evrFindDeep(level, com.pryuan.mcslime.registry.McSlimeBlocks.GEYSER.get(), -728, -376, 40);
            evrBattyDoor = evrFindDeep(level, com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_DOOR.get(), -1304, -824, 40);
            int[] g = com.pryuan.mcslime.world.terrain.TerrainKits.RainbowFields.GROTTOS[0];
            evrRfGeyser = evrFindDeep(level, com.pryuan.mcslime.registry.McSlimeBlocks.GORDO_GEYSER.get(), g[0], g[1], 6);
            var ss = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlight();
            var caves = ss == null ? java.util.List.<com.pryuan.mcslime.world.terrain.TerrainKits.StarlightStrand.Cave>of() : ss.caves(900, 150, 1900, 620);
            if (!caves.isEmpty()) {
                double[] c = caves.getFirst().centre();
                evrSsCave = BlockPos.containing(c[0], c[1] + com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.BASE_Y, c[2]);
            }
            evrCharwood = evrFindDeep(level, com.pryuan.mcslime.registry.McSlimeBlocks.EV_CHARWOOD_LOG.get(), -1350, -600, 50);
            evrPalm = evrFindDeep(level, com.pryuan.mcslime.registry.McSlimeBlocks.EV_PALM_LOG.get(), -900, -1080, 60);
            McSlimeMod.LOGGER.info("[EvReshape] geyser={} battyDoor={} rfGeyser={} ssCave={} charwood={} palm={}", evrGeyser, evrBattyDoor, evrRfGeyser, evrSsCave, evrCharwood, evrPalm);
        });
        if (t == 40) evrAt(server, -640, -150, 70, -820, -330, 0);   // let the first view's chunks render
        if (t < 400) return;
        int i = (t - 400) / EVR_STEP, local = (t - 400) % EVR_STEP;
        if (i >= EVR_NAMES.length) {
            if (local == 0) mc.stop();
            return;
        }
        if (local == 0) {
            switch (i) {
                case 0 -> rfrAim(server, -560.5, 150, -480.5, -820.5, 72, -720.5);
                case 1 -> evrAt(server, -770, -610, 2.2, -850, -690, 4);
                case 2 -> evrAt(server, -700, -560, 30, -850, -700, 0);
                case 3 -> evrMassif(server, 0);
                case 4 -> evrCave(server, 0);
                case 5 -> rfrAim(server, -1023.5, 100, -1300.5, -1023.5, 98, -1244.5);
                case 6 -> evrAt(server, -850, -1050, 60, -1000, -1200, 0);
                case 7 -> rfrAim(server, -1380.5, 175, -880.5, -1560.5, 115, -1060.5);
                case 8 -> evrAt(server, -1350, -600, 2.2, -1450, -700, 6);
                case 9 -> evrMassif(server, 1);
                case 10 -> evrCave(server, 1);
                case 11 -> {
                    server.execute(() -> server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(), "time set 18000"));
                    rfrAim(server, -1380.5, 175, -880.5, -1560.5, 115, -1060.5);
                }
                case 12 -> {   // behind the waterfall: the vault's cavern, looking back out toward its face
                    server.execute(() -> server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(), "time set 6000"));
                    rfrAim(server, -1023.5, 100.5, -1210.5, -1023.5, 99, -1240.5);
                }
                case 13 -> { if (evrRfGeyser != null) rfrAim(server, evrRfGeyser.getX() + 0.5, evrRfGeyser.getY() + 3.5, evrRfGeyser.getZ() + 6.5,
                        evrRfGeyser.getX() + 0.5, evrRfGeyser.getY() + 2, evrRfGeyser.getZ() - 4.5); }
                case 14 -> {
                    double[] gc = m3GordoCaves(10, 10);
                    double[] m = com.pryuan.mcslime.world.terrain.TerrainKits.StarlightStrand.GORDO_CAVES_MOUTH;
                    double d = Math.hypot(m[0] - gc[0], m[1] - gc[1]);
                    double cx = gc[0] + (m[0] - gc[0]) / d * 19, cz = gc[1] + (m[1] - gc[1]) / d * 19;
                    rfrAim(server, cx, M3_GC_FLOOR + 1.3, cz, gc[0], M3_GC_FLOOR + 3, gc[1]);
                }
                case 16 -> { if (evrCharwood != null) rfrAim(server, evrCharwood.getX() + 9.5, evrCharwood.getY() - 1, evrCharwood.getZ() + 7.5,
                        evrCharwood.getX() + 0.5, evrCharwood.getY() - 2, evrCharwood.getZ() + 0.5); }
                case 17 -> { if (evrPalm != null) rfrAim(server, evrPalm.getX() + 11.5, evrPalm.getY() - 2, evrPalm.getZ() + 9.5,
                        evrPalm.getX() + 0.5, evrPalm.getY() - 3, evrPalm.getZ() + 0.5); }
                case 15 -> { if (evrSsCave != null) rfrAim(server, evrSsCave.getX() + 0.5, evrSsCave.getY() + 0.6, evrSsCave.getZ() + 0.5,
                        evrSsCave.getX() + 8.5, evrSsCave.getY() + 0.5, evrSsCave.getZ() + 0.5); }
                default -> { }
            }
        }
        if (local == EVR_STEP - 20) grab(mc, "ev_reshape_" + String.format("%02d", i + 1) + "_" + EVR_NAMES[i] + ".png");
    }

    // ---- texture session: SR2 cave rock (paint_sr2_cave_rock.py) in every cave, MCSLIME_CAPTURE_STAGE=cave_skin
    // ev_reshape's cave views (shot under ev_reshape_* names), then two views inside a Powderfall ice cave
    private static final int[] CSK_EVR = {1, 2, 3, 4, 9, 10, 12, 13, 14, 15};   // the east valley and each cave mouth first (they generate)
    private static double[] cskIce;

    private static void tickStageCaveSkin(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            tickStageEvReshape(mc, server, 5);
            server.execute(() -> {
                cskIce = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.powderfallIceCave();
                McSlimeMod.LOGGER.info("[CaveSkin] ice cave {}", cskIce == null ? "none" : java.util.Arrays.toString(cskIce));
            });
        }
        if (t == 40) tickStageEvReshape(mc, server, 40);
        if (t < 400) return;
        int j = (t - 400) / EVR_STEP, local = (t - 400) % EVR_STEP;
        if (j < CSK_EVR.length) {
            tickStageEvReshape(mc, server, 400 + CSK_EVR[j] * EVR_STEP + local);
            return;
        }
        j -= CSK_EVR.length;
        if (j >= 2) {
            if (local == 0) mc.stop();
            return;
        }
        if (local == 0 && cskIce != null) {
            double y = cskIce[1] + com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.BASE_Y;
            double dx = cskIce[3], dz = cskIce[4], s = j == 0 ? 1 : -1;
            rfrAim(server, cskIce[0] + 0.5, y + 1.6, cskIce[2] + 0.5, cskIce[0] + 0.5 + dx * 10 * s, y + 0.8, cskIce[2] + 0.5 + dz * 10 * s);
        }
        if (local == EVR_STEP - 20) grab(mc, "cave_skin_pb_ice_cave_" + (j + 1) + ".png");
    }

    // ---- terrain session: Starlight Strand reshape (SR2 art language), MCSLIME_CAPTURE_STAGE=ss_reshape
    // the golden north heights and stone arches, the great Midday Tree on the seam, the blue (west) and pink (east)
    // mangroves and the walk under their roots, glowing mushrooms, and the Grey Labyrinth's giant wall and rift
    private static final int SSR_STEP = 240;
    private static final String[] SSR_NAMES = {"north_aerial", "north_eye", "midday_aerial", "midday_eye", "blue_side_eye",
            "pink_side_eye", "seam_aerial", "wall_aerial", "mangrove_under", "wall_arcade", "wall_eye", "seam_night"};
    private static BlockPos ssrMangrove;

    private static void tickStageSsReshape(Minecraft mc, IntegratedServer server, int t) {
        if (System.getenv("MCSLIME_SS_RIFT") != null) {   // MCSLIME_SS_RIFT=1: only the Flutter Gordo's garden and its wall
            tickSsFlutterRift(mc, server, t);
            return;
        }
        double tx = com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.STARLIGHT_TREE_X;
        double tz = com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.STARLIGHT_TREE_Z;
        double rx = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.RIFT_PIVOT_X + 8.5;
        double rz = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.RIFT_PIVOT_Z + 8.5;
        double rl = Math.hypot(rx, rz), ux = rx / rl, uz = rz / rl;   // outward, toward the giant wall
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        if (t == 40) evrAt(server, 1240, 560, 70, 1200, 300, 0);
        if (t < 400) return;
        int i = (t - 400) / SSR_STEP, local = (t - 400) % SSR_STEP;
        if (i >= SSR_NAMES.length) {
            if (local == 0) mc.stop();
            return;
        }
        if (local == 0) {
            switch (i) {
                case 0 -> rfrAim(server, 1240.5, 150, 560.5, 1200.5, 82, 330.5);
                case 1 -> ssrAt(server, 1190, 430, 2.2, 1170, 330, 8);
                case 2 -> evrAt(server, tx + 95, tz + 95, 55, tx, tz, 25);
                case 3 -> ssrAt(server, tx + 4, tz + 62, 2.2, tx, tz, 16);
                case 4 -> ssrAt(server, tx - 120, tz + 60, 2.2, tx - 190, tz + 110, 5);
                case 5 -> ssrAt(server, tx + 120, tz + 60, 2.2, tx + 190, tz + 110, 5);
                case 6 -> rfrAim(server, tx + 0.5, 160, tz + 260.5, tx + 0.5, 70, tz + 20.5);
                case 7, 8 -> {
                    if (i == 7) server.execute(() -> {
                        ServerLevel level = server.overworld();
                        ssrMangrove = evrFindDeep(level, com.pryuan.mcslime.registry.McSlimeBlocks.SS_MANGROVE_WOOD.get(), (int) tx - 150, (int) tz + 150, 70);
                        if (ssrMangrove == null) ssrMangrove = evrFindDeep(level, com.pryuan.mcslime.registry.McSlimeBlocks.SS_MANGROVE_WOOD.get(), (int) tx + 150, (int) tz + 150, 70);
                        McSlimeMod.LOGGER.info("[SsReshape] mangrove={}", ssrMangrove);
                    });
                    if (i == 7) evrAt(server, rx - uz * 140 - ux * 90, rz + ux * 140 - uz * 90, 40, rx - uz * 50, rz + ux * 50, 25);   // the wall from above the platform
                    if (i == 8 && ssrMangrove != null) server.execute(() -> {
                        // under the trunk: the lowest mangrove wood near the root with 3 clear blocks below it
                        ServerLevel level = server.overworld();
                        var mw = com.pryuan.mcslime.registry.McSlimeBlocks.SS_MANGROVE_WOOD.get();
                        BlockPos best = null;
                        for (int dx = -9; dx <= 9 && best == null; dx++) for (int dz = -9; dz <= 9 && best == null; dz++) {
                            for (int y = 64; y <= 72; y++) {
                                BlockPos p = ssrMangrove.offset(dx, 0, dz).atY(y);
                                if (level.getBlockState(p).is(mw) && level.getBlockState(p.below()).isAir() && level.getBlockState(p.below(2)).isAir()
                                        && level.getBlockState(p.below(3)).isAir()) { best = p; break; }
                            }
                        }
                        McSlimeMod.LOGGER.info("[SsReshape] trunk={}", best);
                        if (best == null) return;
                        int g = best.getY() - 1;
                        while (g > 55 && level.getBlockState(best.atY(g)).isAir()) g--;   // down to the mud (or the water)
                        double ey = Math.max(g, 62) + 2.6;
                        rfrAim(server, best.getX() + 0.5, ey, best.getZ() + 0.5, best.getX() + 12.5, ey + 1.5, best.getZ() + 4.5);
                    });
                }
                case 9 -> {   // the second ring gate east of the Breach (gates every 96 blocks along the wall), from 34 blocks in front
                    double wr = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.STARLIGHT_WALL_R;
                    double ga = ((Math.floor(Math.atan2(rz, rx) * wr / 96) + 2.5) * 96) / wr, gx = Math.cos(ga), gz = Math.sin(ga);
                    evrAt(server, (wr - 75) * gx, (wr - 75) * gz, 7, (wr - 30) * gx, (wr - 30) * gz, 10);   // aim over the platform at the gate
                }
                case 10 -> evrAt(server, rx - ux * 55, rz - uz * 55, 10, rx, rz, 16);
                case 11 -> {
                    server.execute(() -> server.getCommands().performPrefixedCommand(
                            server.createCommandSourceStack().withSuppressedOutput(), "time set 18000"));
                    evrAt(server, tx + 95, tz + 95, 55, tx, tz, 25);
                }
                default -> { }
            }
        }
        if (local == SSR_STEP - 20) grab(mc, "ss_reshape_" + String.format("%02d", i + 1) + "_" + SSR_NAMES[i] + ".png");
    }

    // ---- the Flutter Gordo's garden ruin at the labyrinth rift (MCSLIME_CAPTURE_STAGE=ss_reshape, MCSLIME_SS_RIFT=1):
    // the platform, the wall, the fallen stones and trees, then the wall blown open on the portal room
    private static final String[] SSF_NAMES = {"garden_aerial", "garden_front", "garden_side", "wall_burst", "portal_room",
            /* the walk-through: the beam door open, the climbing passage, the gate's hall, onto the pads, the landing */
            "passage_tunnel", "stair_upper", "stair_lower", "gate_hall", "on_pad", "lab_landing"};

    private static double[] ssfWorld(double tx, double tz, long seed) {
        var ss = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlight();
        if (ss != null) return ss.riftWorld(tx, tz);
        return m3Rift(tx, tz, seed);
    }

    private static void tickSsFlutterRift(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 5000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        long seed = server.overworld().getSeed();
        double fy = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.RIFT_FLOOR_Y;
        double[] gordo = ssfWorld(16, 20.6, seed);
        if (t == 40) {
            double[] cam = ssfWorld(16, -20, seed);
            rfrAim(server, cam[0], fy + 26, cam[1], gordo[0], fy + 8, gordo[1]);
        }
        if (t < 400) return;
        int i = (t - 400) / SSR_STEP, local = (t - 400) % SSR_STEP;
        if (i >= SSF_NAMES.length) {
            if (local == 0) mc.stop();
            return;
        }
        if (local == 0) {
            switch (i) {
                case 0 -> {
                    double[] cam = ssfWorld(16, -45, seed);   // wide: the Gordo's wall and the giant wall either side
                    rfrAim(server, cam[0], fy + 34, cam[1], gordo[0], fy + 14, gordo[1]);
                }
                case 1 -> {
                    double[] cam = ssfWorld(15, 4, seed);
                    rfrAim(server, cam[0], fy + 4.5, cam[1], gordo[0], fy + 10, gordo[1]);
                }
                case 2 -> {
                    double[] cam = ssfWorld(-70, -90, seed);   // far: the straight wall easing into the ring's slant
                    rfrAim(server, cam[0], fy + 60, cam[1], gordo[0], fy + 10, gordo[1]);
                }
                case 3 -> server.execute(() -> {
                    ServerLevel level = server.overworld();
                    var g = m3Gordo(level, gordo[0], gordo[1], com.pryuan.mcslime.slime.SlimeSpecies.FLUTTER);
                    int n = g == null ? -1 : com.pryuan.mcslime.world.RiftWallBurst.burst(level, g);
                    McSlimeMod.LOGGER.info("[SsFlutter] gordo={} sealBlocks={}", g == null ? null : g.blockPosition(), n);
                    if (g != null) {
                        com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, g.getLinkId());
                        g.discard();
                    }
                    double[] cam = ssfWorld(16, 6, seed);
                    rfrAim(server, cam[0], fy + 8, cam[1], gordo[0], fy + 9, gordo[1] + 4);
                });
                case 4 -> {
                    double[] cam = ssfWorld(16, 19, seed), p = ssfWorld(16.5, 27.5, seed);
                    rfrAim(server, cam[0], fy + 8.5, cam[1], p[0], fy + 6.5, p[1]);
                }
                case 5 -> {   // the beam puzzle solved: its flag opens the beam door and lights the gate
                    server.execute(() -> com.pryuan.mcslime.progression.ProgressionSavedData.get(server.overworld())
                            .unlockFlag(com.pryuan.mcslime.world.archipelago.PortalNetwork.BEAM_STARLIGHT_LABYRINTH));
                    // (the template reaches SS_RIFT_DEPTH under the garden: a template y Y stands at fy + Y - depth)
                    double[] cam = ssfWorld(21.5, 26.5, seed), p = ssfWorld(28.5, 26.5, seed);
                    rfrAim(server, cam[0], fy + 7.6, cam[1], p[0], fy + 0.5, p[1]);
                }
                case 6 -> {
                    // standing on the stair (StoryStructureBuilder.SS_STAIR's turns), looking down the next stretches
                    double[] cam = ssfWorld(6, 27, seed), p = ssfWorld(22, 20, seed);   // high in the cave's north-west corner, over it all
                    rfrAim(server, cam[0], fy - 3, cam[1], p[0], fy - 11, p[1]);
                }
                case 7 -> {
                    double[] cam = ssfWorld(18.5, 22.5, seed), p = ssfWorld(13, 20.5, seed);
                    rfrAim(server, cam[0], fy - 8.4, cam[1], p[0], fy - 16, p[1]);
                }
                case 8 -> {
                    double[] cam = ssfWorld(17.5, 10.5, seed), p = ssfWorld(7.5, 10.5, seed);
                    rfrAim(server, cam[0], fy - 18.4, cam[1], p[0], fy - 14, p[1]);
                }
                case 9 -> {   // walk onto the middle pad and stand: the dwell sends the player to the labyrinth
                    double[] pad = ssfWorld(7.5, 10.5, seed), out = ssfWorld(22, 10.5, seed);   // facing back out over the cave
                    float yaw = (float) Math.toDegrees(Math.atan2(-(out[0] - pad[0]), out[1] - pad[1]));
                    server.execute(() -> {
                        var src = server.createCommandSourceStack().withSuppressedOutput();
                        server.getCommands().performPrefixedCommand(src, "gamemode survival @a");
                        server.getCommands().performPrefixedCommand(src, String.format(java.util.Locale.ROOT,
                                "execute in minecraft:overworld run tp @a %.2f %.2f %.2f %.1f 10", pad[0], fy - 18.0, pad[1], yaw));   // on top of the pad
                    });
                }
                default -> { }
            }
        }
        if (i == 3 && local == 30) grab(mc, "ss_flutter_04a_wall_burst_flash.png");
        if (i == 8 && local == 10) server.execute(() -> {   // nothing flows into the cave: fluids and open sky under the garden
            ServerLevel level = server.overworld();
            int fluid = 0, sky = 0, cave = 0;
            for (int tx = 0; tx < 32; tx++) for (int tz = 0; tz < 32; tz++) {
                double[] w = ssfWorld(tx + 0.5, tz + 0.5, seed);
                BlockPos col = BlockPos.containing(w[0], fy, w[1]);
                level.getChunk(col.getX() >> 4, col.getZ() >> 4);
                for (int y = (int) fy - 27; y < (int) fy; y++) {
                    var st = level.getBlockState(col.atY(y));
                    if (!st.getFluidState().isEmpty()) fluid++;
                    if (st.isAir()) { cave++; if (level.canSeeSky(col.atY(y))) sky++; }
                }
            }
            McSlimeMod.LOGGER.info("[SsFlutter] under the garden: open={} fluid={} seeSky={}", cave, fluid, sky);
        });
        if (i == 9 && local == 6) server.execute(() -> {
            var pl = server.getPlayerList().getPlayers();
            if (!pl.isEmpty()) McSlimeMod.LOGGER.info("[SsFlutter] on the pad at {} standing on {}", pl.getFirst().blockPosition(),
                    pl.getFirst().level().getBlockState(pl.getFirst().blockPosition()));
        });
        if (i == 10 && local == SSR_STEP - 22) server.execute(() -> {
            var pl = server.getPlayerList().getPlayers();
            if (!pl.isEmpty()) McSlimeMod.LOGGER.info("[SsFlutter] landing dim={} pos={}", pl.getFirst().level().dimension(), pl.getFirst().blockPosition());
        });
        if (local == (i == 9 ? 16 : SSR_STEP - 20))   // on the pad: before the dwell (1.5 s) sends the player on
            grab(mc, "ss_flutter_" + String.format("%02d", i + 1) + "_" + SSF_NAMES[i] + ".png");
    }

    /** Like {@link #evrAt}, but standing on the ground under the trees (eye level in the forest). */
    private static void ssrAt(IntegratedServer server, double x, double z, double dy, double tx, double tz, double tdy) {
        server.execute(() -> {
            ServerLevel level = server.overworld();
            double y = ssrGround(level, x, z) + dy, ty = ssrGround(level, tx, tz) + tdy;
            rfrAim(server, x, y, z, tx, ty, tz);
        });
    }

    private static int ssrGround(ServerLevel level, double x, double z) {
        level.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        return Math.max(63, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)));
    }

    // 材質 session：迷宮入口傳送門的稜光帷幕（MCSLIME_CAPTURE_STAGE=review_prism_curtain）。一面 11 寬 × 11 高的淡色磚牆
    // （z=0），中間留 5 寬 × 8 高、上下兩排缺角的開口（和地形 session 的門框一樣），填滿帷幕（COL／ROW 照迷宮閘門的算法）。
    // 白天正面、斜側、近看、背面，最後蓋上屋頂拍夜裡的發光。
    private static void tickStagePrismCurtain(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                for (int x = -12; x <= 12; x++) for (int z = -10; z <= 12; z++) for (int y = g; y <= g + 14; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                for (int x = -12; x <= 12; x++) for (int z = -10; z <= 12; z++) lv.setBlock(new BlockPos(x, g - 1, z), b.apply("labyrinth_stone_brick"), 2);
                for (int x = -5; x <= 5; x++) for (int y = 0; y < 11; y++) lv.setBlock(new BlockPos(x, g + y, 0), b.apply("labyrinth_pale_brick"), 2);
                var curtain = b.apply("labyrinth_prism_curtain");
                var COL = com.pryuan.mcslime.block.LabyrinthPrismCurtainBlock.COL;
                var ROW = com.pryuan.mcslime.block.LabyrinthPrismCurtainBlock.ROW;
                for (int x = -2; x <= 2; x++) for (int cy = 0; cy < 8; cy++) {
                    if ((cy == 0 || cy == 7) && Math.abs(x) == 2) continue;   // the stepped corners stay wall
                    lv.setBlock(new BlockPos(x, g + cy, 0), curtain.setValue(COL, Math.floorMod(-x, 8)).setValue(ROW, cy), 2);
                }
            });
        }
        if (t == 40) setCamera(server, 0.5, gy + 3.0, 12.5, 180.0F, -4.0F);
        if (t == 90) grab(mc, "pc_1_front.png");
        if (t == 100) setCamera(server, 7.5, gy + 2.6, 8.0, 140.0F, 2.0F);
        if (t == 150) grab(mc, "pc_2_angle.png");
        if (t == 160) setCamera(server, 0.5, gy + 4.6, 3.6, 180.0F, 8.0F);
        if (t == 210) grab(mc, "pc_3_close.png");
        if (t == 220) setCamera(server, -3.5, gy + 2.4, -8.5, -20.0F, -4.0F);
        if (t == 270) grab(mc, "pc_4_back.png");
        if (t == 280) {
            setTime(server, 18000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                var roof = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id("labyrinth_dark_brick")).defaultBlockState();
                for (int x = -12; x <= 12; x++) for (int z = -10; z <= 12; z++) lv.setBlock(new BlockPos(x, g + 13, z), roof, 2);
                for (int x = -12; x <= 12; x++) for (int y = 0; y < 13; y++) {
                    lv.setBlock(new BlockPos(x, g + y, 12), roof, 2);
                    lv.setBlock(new BlockPos(x, g + y, -10), roof, 2);
                }
                for (int z = -10; z <= 12; z++) for (int y = 0; y < 13; y++) {
                    lv.setBlock(new BlockPos(12, g + y, z), roof, 2);
                    lv.setBlock(new BlockPos(-12, g + y, z), roof, 2);
                }
            });
            setCamera(server, 4.5, gy + 2.6, 9.5, 158.0F, 2.0F);
        }
        if (t == 350) grab(mc, "pc_5_night.png");
        if (t == 390) mc.stop();
    }

    // 材質 session：Ember 門後的紫藍色岩洞（MCSLIME_CAPTURE_STAGE=review_violet_cave，參照 SR2 9:09:38 t=32978）。
    // 一條 13 寬 × 9 高、往北 26 格的彎曲隧道：牆以 ev_cave_plate_rock_violet 為主，夾 ember_boulder_rock_violet 的圓塊，
    // 洞頂 ember_boulder_rock_dark_violet。外殼兩格厚，不透天光，只用看不見的 light 方塊（11 級）照明。
    // 先拍紫藍版三張，再把三種岩石換回原本的熔岩谷岩石，同一個機位再拍三張（改前／改後）。
    private static final String[][] VC_SWAP = {
            {"ev_cave_plate_rock_violet", "ev_cave_plate_rock"},
            {"ember_boulder_rock_violet", "ember_boulder_rock"},
            {"ember_boulder_rock_dark_violet", "ember_boulder_rock_dark"}};

    private static void tickStageVioletCave(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                var plate = b.apply("ev_cave_plate_rock_violet");
                var boulder = b.apply("ember_boulder_rock_violet");
                var dark = b.apply("ember_boulder_rock_dark_violet");
                var light = net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15);
                int[][] blobs = {{-6, 2, -3}, {6, 3, -8}, {-5, 5, -13}, {5, 1, -17}, {-6, 3, -21}, {4, 6, -2}, {0, 8, -11}};
                for (int z = -24; z <= 6; z++) {
                    double rx = 6.0 + 1.3 * Math.sin(z * 0.37), ry = 4.4 + 0.7 * Math.cos(z * 0.29), cx = 1.2 * Math.sin(z * 0.21);
                    for (int x = -11; x <= 11; x++) for (int y = -2; y <= 11; y++) {
                        double ex = (x - cx) / rx, ey = (y - 4.0) / ry;
                        boolean inside = y >= 0 && z <= 4 && z >= -22 && ex * ex + ey * ey < 1.0;
                        var pos = new BlockPos(x, g + y, z);
                        if (inside) { lv.setBlock(pos, air, 2); continue; }
                        var s = y >= 6 ? dark : plate;
                        for (int[] bl : blobs) {
                            double dx = x - bl[0], dy = y - bl[1], dz = z - bl[2];
                            if (dx * dx + dy * dy * 1.4 + dz * dz < 6.5) s = boulder;
                        }
                        lv.setBlock(pos, s, 2);
                    }
                }
                for (int z = -21; z <= 3; z += 3) for (int x : new int[] {-3, 0, 3}) lv.setBlock(new BlockPos(x, g + (x == 0 ? 6 : 2), z), light, 2);
            });
        }
        String[] vcTag = {"", "_before"};
        for (int k = 0; k < 2; k++) {
            int o = k * 230;
            if (t == 50 + o) setCamera(server, 0.5, gy + 2.6, 3.5, 180.0F, 2.0F);
            if (t == 110 + o) grab(mc, "vc_1_tunnel" + vcTag[k] + ".png");
            if (t == 120 + o) setCamera(server, 1.5, gy + 2.4, -6.5, 90.0F, 4.0F);
            if (t == 170 + o) grab(mc, "vc_2_wall" + vcTag[k] + ".png");
            if (t == 180 + o) {
                server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                        "effect give @a minecraft:night_vision infinite 0 true"));
                setCamera(server, 0.5, gy + 2.6, 3.5, 180.0F, 2.0F);
            }
            if (t == 230 + o) grab(mc, "vc_3_tunnel_nv" + vcTag[k] + ".png");
            if (t == 236 + o) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    "effect clear @a minecraft:night_vision"));
        }
        if (t == 240) server.execute(() -> {
            var lv = server.overworld();
            int g = groundY;
            for (String[] sw : VC_SWAP) {
                var from = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(sw[0]));
                var to = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(sw[1])).defaultBlockState();
                for (int z = -24; z <= 6; z++) for (int x = -11; x <= 11; x++) for (int y = -2; y <= 11; y++) {
                    var pos = new BlockPos(x, g + y, z);
                    if (lv.getBlockState(pos).is(from)) lv.setBlock(pos, to, 2);
                }
            }
        });
        if (t == 520) mc.stop();
    }

    // 材質 session：銅紋章圓框（MCSLIME_CAPTURE_STAGE=review_brass_crest）。一面朝南的淡色迷宮磚牆並排 d5、d7、d9，
    // 每個框後面挖一個圓門洞（格中心在內圈半徑內的牆格挖空，後面墊暗色磚），白天拍全景、d7 正面近景、d7 斜看、d9 近景。
    // 材質 session：大銅紋章圓框（MCSLIME_CAPTURE_STAGE=review_brass_crest17）。同一面牆並排 d11、d13、d15、d17，
    // 拍全景、d17 正面（#129 輪輻窗那種 17 格寬的大圓窗）、d17 斜看、d17 左上外緣近景（鉚釘與珠串帶）。
    private static void tickStageBrassCrest17(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> brassCrestWall(server, new int[][] {{11, -37}, {13, -25}, {15, -11}, {17, 5}}, -42, 26, -39, 23, 18));
        }
        if (t == 60) setCamera(server, -8.0, gy + 8.0, 33.0, 180.0F, 4.0F);
        if (t == 110) grab(mc, "bc17_1_d11_to_d17.png");
        if (t == 120) setCamera(server, 13.5, gy + 7.4, 17.5, 180.0F, 0.0F);
        if (t == 170) grab(mc, "bc17_2_d17_front.png");
        if (t == 180) setCamera(server, 2.0, gy + 6.5, 8.0, 221.5F, 0.0F);
        if (t == 230) grab(mc, "bc17_3_d17_angle.png");
        if (t == 240) setCamera(server, 7.5, gy + 12.9, 0.5, 180.0F, 0.0F);
        if (t == 290) grab(mc, "bc17_4_d17_rim.png");
        if (t == 310) mc.stop();
    }

    private static void tickStageBrassCrest(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> brassCrestWall(server, new int[][] {{5, -15}, {7, -8}, {9, 2}}, -20, 16, -17, 13, 11));
        }
        if (t == 50) setCamera(server, -1.5, gy + 4.8, 15.5, 180.0F, 6.0F);
        if (t == 100) grab(mc, "bc_1_d5_d7_d9.png");
        if (t == 110) setCamera(server, -4.5, gy + 2.4, 3.2, 180.0F, -5.0F);
        if (t == 160) grab(mc, "bc_2_d7_close.png");
        if (t == 170) setCamera(server, 1.2, gy + 2.6, -0.2, 128.0F, -3.0F);
        if (t == 220) grab(mc, "bc_3_d7_angle.png");
        if (t == 230) setCamera(server, 6.5, gy + 3.2, 5.5, 180.0F, -6.0F);
        if (t == 280) grab(mc, "bc_4_d9_close.png");
        if (t == 300) mc.stop();
    }

    // 銅紋章框的測試牆：淡色迷宮磚牆（背後兩層石磚）朝南，每個 {直徑, 左下 x} 挖一個圓門洞再套框。
    private static void brassCrestWall(IntegratedServer server, int[][] doors, int clearX0, int clearX1, int wallX0, int wallX1, int wallTop) {
        var lv = server.overworld();
        int g = groundY;
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var pale = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_PALE_BRICK.get().defaultBlockState();
        var stone = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState();
        var dark = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_DARK_BRICK.get().defaultBlockState();
        for (int x = clearX0; x <= clearX1; x++) for (int z = -10; z <= 16 + wallTop; z++) {
            for (int y = 0; y <= wallTop + 3; y++) lv.setBlock(new BlockPos(x, g + y, z), air, 2);
            lv.setBlock(new BlockPos(x, g - 1, z), pale, 2);
        }
        for (int x = wallX0; x <= wallX1; x++) for (int y = 0; y <= wallTop; y++) {
            lv.setBlock(new BlockPos(x, g + y, -6), pale, 2);
            lv.setBlock(new BlockPos(x, g + y, -7), stone, 2);
            lv.setBlock(new BlockPos(x, g + y, -8), stone, 2);
        }
        for (int[] dr : doors) {
            int d = dr[0], x0 = dr[1];
            double rin = (8.0 * d - com.pryuan.mcslime.block.BrassRingMath.RING_WIDTH[d]) / 16.0;
            for (int cx = 0; cx < d; cx++) for (int cy = 0; cy < d; cy++) {
                double ex = cx + 0.5 - d / 2.0, ey = cy + 0.5 - d / 2.0;
                if (Math.sqrt(ex * ex + ey * ey) > rin - 0.05) continue;
                // 洞邊的斜角格放淡色磚階梯（高的那半朝外），方洞變成八角近似的圓洞
                double fx = Math.abs(ex) + 0.5, fy = Math.abs(ey) + 0.5;
                boolean corner = ex != 0 && ey != 0 && Math.sqrt(fx * fx + fy * fy) > rin + 0.3;
                var fill = corner
                        ? com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_PALE_BRICK_STAIRS.get().defaultBlockState()
                                .setValue(net.minecraft.world.level.block.StairBlock.FACING, ex < 0 ? net.minecraft.core.Direction.WEST : net.minecraft.core.Direction.EAST)
                                .setValue(net.minecraft.world.level.block.StairBlock.HALF, ey < 0 ? net.minecraft.world.level.block.state.properties.Half.BOTTOM : net.minecraft.world.level.block.state.properties.Half.TOP)
                        : air;
                lv.setBlock(new BlockPos(x0 + cx, g + cy, -6), fill, 2);
                lv.setBlock(new BlockPos(x0 + cx, g + cy, -7), fill, 2);
                lv.setBlock(new BlockPos(x0 + cx, g + cy, -8), dark, 2);
            }
            com.pryuan.mcslime.block.LabyrinthBrassRingBlock.place(lv, new BlockPos(x0, g, -5), net.minecraft.core.Direction.SOUTH,
                    com.pryuan.mcslime.registry.McSlimeBlocks.labyrinthBrassRing(d), 2);
        }
    }

    // 材質 session：Labyrinth 共用銅框（MCSLIME_CAPTURE_STAGE=review_brass_frame，參照 SR2 ALl5YeG1MZw t=2037/2040/2062/2159）。
    // 一面朝南的淡色迷宮磚牆，牆前貼直徑 3、4、5 的銅圓框（中間挖一格門洞），一個用 d2 圓角＋銅帶拼的迴紋針形葉片邊，
    // 牆前一排銅方塊／半磚／階梯／牆，右邊一座圓塔，上下兩圈銅箍（hoopState 自動接內外轉角）。白天拍 6 張。
    private static void tickStageBrassFrame(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                var pale = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_PALE_BRICK.get().defaultBlockState();
                var stone = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState();
                var dark = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_DARK_BRICK.get().defaultBlockState();
                for (int x = -20; x <= 22; x++) for (int z = -10; z <= 14; z++) {
                    for (int y = 0; y <= 14; y++) lv.setBlock(new BlockPos(x, g + y, z), air, 2);
                    lv.setBlock(new BlockPos(x, g - 1, z), pale, 2);
                }
                for (int x = -18; x <= 9; x++) for (int y = 0; y <= 8; y++) {
                    lv.setBlock(new BlockPos(x, g + y, -6), pale, 2);
                    lv.setBlock(new BlockPos(x, g + y, -7), stone, 2);
                }
                // 三個圓框：左下角格的 x，面朝南（觀看者的右手是 +x）
                int[][] doors = {{3, -16}, {4, -11}, {5, -5}};
                for (int[] dr : doors) {
                    int d = dr[0], x0 = dr[1];
                    var ring = com.pryuan.mcslime.registry.McSlimeBlocks.labyrinthBrassRing(d);
                    com.pryuan.mcslime.block.LabyrinthBrassRingBlock.place(lv, new BlockPos(x0, g, -5), net.minecraft.core.Direction.SOUTH, ring, 2);
                    for (int cx = 0; cx < d; cx++) for (int cy = 0; cy < d; cy++) {
                        if (com.pryuan.mcslime.block.LabyrinthBrassRingBlock.cellIndex(d, cx, cy) >= 0) continue;
                        lv.setBlock(new BlockPos(x0 + cx, g + cy, -6), air, 2);
                        lv.setBlock(new BlockPos(x0 + cx, g + cy, -7), dark, 2);
                    }
                }
                // 迴紋針形的葉片邊：兩端 d2 的左右半圓，中間 4 格上下兩條銅帶
                var d2 = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_BRASS_RING_D2.get();
                var band = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_BRASS_BAND.get();
                var south = net.minecraft.core.Direction.SOUTH;
                int lx = 2, ly = g + 5, len = 4;
                for (int cy = 0; cy < 2; cy++) {
                    lv.setBlock(new BlockPos(lx, ly + cy, -5), d2.defaultBlockState().setValue(com.pryuan.mcslime.block.LabyrinthBrassRingBlock.FACING, south)
                            .setValue(d2.cellProperty(), com.pryuan.mcslime.block.LabyrinthBrassRingBlock.cellIndex(2, 0, cy)), 2);
                    lv.setBlock(new BlockPos(lx + len + 1, ly + cy, -5), d2.defaultBlockState().setValue(com.pryuan.mcslime.block.LabyrinthBrassRingBlock.FACING, south)
                            .setValue(d2.cellProperty(), com.pryuan.mcslime.block.LabyrinthBrassRingBlock.cellIndex(2, 1, cy)), 2);
                }
                for (int i = 1; i <= len; i++) {
                    var bs = band.defaultBlockState().setValue(com.pryuan.mcslime.block.LabyrinthBrassBandBlock.FACING, south);
                    lv.setBlock(new BlockPos(lx + i, ly, -5), bs.setValue(com.pryuan.mcslime.block.LabyrinthBrassBandBlock.TURN, 0), 2);
                    lv.setBlock(new BlockPos(lx + i, ly + 1, -5), bs.setValue(com.pryuan.mcslime.block.LabyrinthBrassBandBlock.TURN, 2), 2);
                }
                // 直的銅帶當門楣：d4 上方一條橫帶，d5 左右兩條直帶
                for (int x = -11; x <= -8; x++) lv.setBlock(new BlockPos(x, g + 5, -5), band.defaultBlockState()
                        .setValue(com.pryuan.mcslime.block.LabyrinthBrassBandBlock.FACING, south).setValue(com.pryuan.mcslime.block.LabyrinthBrassBandBlock.TURN, 0), 2);
                // 銅方塊一家：方塊、半磚、階梯、牆
                lv.setBlock(new BlockPos(2, g, -4), com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_BRASS_BLOCK.get().defaultBlockState(), 2);
                lv.setBlock(new BlockPos(3, g, -4), com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_BRASS_SLAB.get().defaultBlockState(), 2);
                lv.setBlock(new BlockPos(4, g, -4), com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_BRASS_STAIRS.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.NORTH), 2);
                lv.setBlock(new BlockPos(5, g, -4), com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_BRASS_WALL.get().defaultBlockState(), 2);
                lv.setBlock(new BlockPos(6, g, -4), com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_BRASS_BLOCK.get().defaultBlockState(), 2);
                lv.setBlock(new BlockPos(6, g + 1, -4), com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_BRASS_BLOCK.get().defaultBlockState(), 2);
                // 圓塔（半徑 2.7 的像素圓，9 高），兩圈銅箍
                int tx = 14, tz = -1;
                java.util.function.Predicate<BlockPos> isTower = q -> {
                    int dx = q.getX() - tx, dz = q.getZ() - tz;
                    return q.getY() >= g && q.getY() <= g + 9 && dx * dx + dz * dz <= 7;
                };
                for (int x = tx - 3; x <= tx + 3; x++) for (int z = tz - 3; z <= tz + 3; z++) for (int y = 0; y <= 9; y++) {
                    var q = new BlockPos(x, g + y, z);
                    if (isTower.test(q)) lv.setBlock(q, stone, 2);
                }
                for (int hy : new int[] {g + 3, g + 7}) {
                    for (int x = tx - 4; x <= tx + 4; x++) for (int z = tz - 4; z <= tz + 4; z++) {
                        var q = new BlockPos(x, hy, z);
                        if (isTower.test(q)) continue;
                        var st = com.pryuan.mcslime.block.LabyrinthBrassBandBlock.hoopState(band, q, isTower);
                        if (st != null) lv.setBlock(q, st, 2);
                    }
                }
            });
        }
        if (t == 50) setCamera(server, -3.5, gy + 4.2, 11.5, 180.0F, 8.0F);
        if (t == 100) grab(mc, "bf_1_overview.png");
        if (t == 110) setCamera(server, -11.0, gy + 2.2, 2.6, 180.0F, 4.0F);
        if (t == 160) grab(mc, "bf_2_d3_d4.png");
        if (t == 170) setCamera(server, 2.6, gy + 2.6, 0.8, 135.0F, 4.0F);
        if (t == 220) grab(mc, "bf_3_d5_angle.png");
        if (t == 230) setCamera(server, 14.5, gy + 4.5, 7.5, 180.0F, 8.0F);
        if (t == 280) grab(mc, "bf_4_tower_hoops.png");
        if (t == 290) setCamera(server, 4.5, gy + 3.6, 1.2, 180.0F, 14.0F);
        if (t == 340) grab(mc, "bf_5_loop_blocks.png");
        if (t == 350) setCamera(server, 19.0, gy + 7.5, 4.5, 135.0F, 28.0F);
        if (t == 400) grab(mc, "bf_6_tower_above.png");
        if (t == 420) mc.stop();
    }

    // 材質 session：熔岩深處的暖色洞穴岩（L1 #93 第 12 輪）。每一格：傳送到熔岩區中心，找最近一片朝空氣的目標牆面，
    // 6.5 格外一張、13 格外一張。目標用「新 id|舊 id」，改前（區域還用丁香灰岩）改後拍到的是同一面牆。
    private static final String[][] ER_TARGETS = {
            {"sr2_soft_rock_ember|sr2_soft_rock", "lava_rock", "4", "4"},
            {"sr2_soft_rock_ember_light|sr2_soft_rock_light", "lava_rock_light", "3", "3"},
            {"labyrinth_wine_brick", "lava_wine", "4", "4"}};   // {blocks, name, patch w, patch h}
    private static final int ER_SLOT = 300;
    private static volatile double[][] erCam = null;

    private static void tickStageEmberRock(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
        });
        if (t < 20) return;
        int slot = (t - 20) / ER_SLOT, local = (t - 20) % ER_SLOT;
        if (slot >= ER_TARGETS.length) { if (local == 0) mc.stop(); return; }
        String[] tg = ER_TARGETS[slot];
        var zone = com.pryuan.mcslime.world.labyrinth.LabyrinthZone.LAVA;
        if (local == 0) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "execute in mcslime:grey_labyrinth run tp @a " + zone.centreX() + " " + (zone.floor + 3) + " " + zone.centreZ() + " 0 0"));
        if (local == 20) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "execute in mcslime:grey_labyrinth run time set 6000"));
        if (local == 150) server.execute(() -> {
            erCam = null;
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            if (lv == null) return;
            java.util.List<net.minecraft.world.level.block.Block> targets = new java.util.ArrayList<>();
            for (String id : tg[0].split("\\|")) targets.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(id)));
            java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> isTarget = st -> targets.contains(st.getBlock());
            int cx = zone.centreX(), cz = zone.centreZ(), pw = Integer.parseInt(tg[2]), ph = Integer.parseInt(tg[3]);
            BlockPos best = null;
            net.minecraft.core.Direction bestD = null;
            double bestDist = Double.MAX_VALUE;
            for (int y = zone.yMin; y <= zone.yMax; y++) {
                for (int dx = -96; dx <= 96; dx++) for (int dz = -96; dz <= 96; dz++) {
                    BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                    if (!lv.hasChunkAt(p) || !isTarget.test(lv.getBlockState(p))) continue;   // loaded chunks only: never generate here
                    double dist = dx * dx + dz * dz + 4.0 * (y - zone.floor) * (y - zone.floor);
                    if (dist >= bestDist) continue;
                    for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                        net.minecraft.core.Direction tan = d.getClockWise();
                        boolean ok = true;
                        for (int a = 0; a < pw && ok; a++) for (int b = 0; b < ph && ok; b++) {
                            BlockPos q = p.relative(tan, a).above(b);
                            ok = isTarget.test(lv.getBlockState(q)) && lv.getBlockState(q.relative(d)).isAir()
                                    && lv.getBlockState(q.relative(d, 3)).isAir();
                        }
                        if (ok) { best = p; bestD = d; bestDist = dist; break; }
                    }
                }
            }
            if (best == null) { McSlimeMod.LOGGER.info("[EmberRock] {}: no wall patch of {} found", tg[1], tg[0]); return; }
            net.minecraft.core.Direction tan = bestD.getClockWise();
            double mx = best.getX() + 0.5 + tan.getStepX() * (pw - 1) / 2.0, mz = best.getZ() + 0.5 + tan.getStepZ() * (pw - 1) / 2.0,
                    my = best.getY() + ph / 2.0;
            float yaw = bestD.getOpposite().toYRot();
            erCam = new double[][]{{mx + bestD.getStepX() * 6.5, my + 0.2, mz + bestD.getStepZ() * 6.5, yaw, 2},
                    {mx + bestD.getStepX() * 13, my + 2.5, mz + bestD.getStepZ() * 13, yaw, 10}};
            McSlimeMod.LOGGER.info("[EmberRock] {}: wall of {} at {} facing {}", tg[1], lv.getBlockState(best).getBlock(), best, bestD);
        });
        double[][] cam = erCam;
        if (local == 170 && cam != null) setCamera(server, cam[0][0], cam[0][1], cam[0][2], (float) cam[0][3], (float) cam[0][4]);
        if (local == 230 && cam != null) {
            grab(mc, "er_" + (slot + 1) + "_" + tg[1] + "_close.png");
            setCamera(server, cam[1][0], cam[1][1], cam[1][2], (float) cam[1][3], (float) cam[1][4]);
        }
        if (local == 280 && cam != null) grab(mc, "er_" + (slot + 1) + "_" + tg[1] + "_wide.png");
    }

    // 外觀審核 session：閃爍（z-fighting）檢查（MCSLIME_CAPTURE_STAGE=trait_flicker；MCSLIME_AUDIT_ONLY=hyper,gold 指定物種，預設 pink；
    // MCSLIME_FLICKER_KINDS=slime,largo,gordo 指定形態，預設 slime；Largo 配 Pink，Pink 自己配 Tabby；
    // control 是對照組：兩個側面重疊的方塊，一定會閃，用來確認工具抓得到）。
    // 每隻繞一圈：12 個方位（每 30°，0 = 正面）× 平視 8°／俯視 35° × 近距離／約 8 格，每個機位連拍 3 張（隔 1 tick），
    // 鏡頭位置不動、每張之間只轉 0.15°，重疊的面在這麼小的角度差裡就會換色。粒子每 tick 清掉，表情固定平常，
    // 拍的時候 /tick freeze（身體呼吸、光環、流金這些跟 tick 走的動畫停住；眨眼跟真實時間走，偶爾會被拍到）。
    // 檔名 flicker_<物種>_<形態>_<near|far>_p<俯角>_y<方位>_f<0..2>.png；分析用 docs/collab/slime_look/review/tools/flicker_check.py。
    private static final int FLK_YAWS = 12, FLK_POSE = 10, FLK_WARM = 40;
    private static final float[] FLK_PITCH = {8.0F, 35.0F};
    private static final float FLK_NUDGE = 0.15F;
    private static volatile double flkW = 0.75, flkH = 0.75;

    private static void tickStageTraitFlicker(Minecraft mc, IntegratedServer server, int t) {
        mc.particleEngine.clearParticles();
        var allSp = com.pryuan.mcslime.slime.SlimeSpecies.values();
        String only = System.getenv("MCSLIME_AUDIT_ONLY");
        java.util.List<String> want = java.util.Arrays.asList((only == null || only.isBlank() ? "pink" : only).split(","));
        var all = java.util.Arrays.stream(allSp).filter(x -> want.contains(x.getId())).toArray(com.pryuan.mcslime.slime.SlimeSpecies[]::new);
        String ke = System.getenv("MCSLIME_FLICKER_KINDS");
        String[] kinds = (ke == null || ke.isBlank() ? "slime" : ke).split(",");
        final int poses = FLK_YAWS * FLK_PITCH.length * 2, per = FLK_WARM + poses * FLK_POSE, T0 = 120;
        if (t == 18) {
            mc.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL);
            setTime(server, 6000);
            setCamera(server, 3.0, groundY - 0.75, -0.7, 90.0F, 8.0F);   // 和 trait_look 一樣先轉一圈讓遠處地形載完
        } else if (t == 50) {
            setCamera(server, 0.0, groundY - 0.5, -3.9, 0.0F, 10.0F);
        } else if (t == 80) {
            setCamera(server, 1.5, groundY - 0.55, 1.5, 135.0F, 20.0F);
        }
        if (t < T0) return;
        int idx = (t - T0) / per, ph = (t - T0) % per;
        int total = all.length * kinds.length;
        if (idx >= total) {
            if (idx == total && ph == 0) { flkTick(server, "unfreeze"); mc.stop(); }
            return;
        }
        final var sp = all[idx / kinds.length];
        final String kind = kinds[idx % kinds.length].trim();
        final double gy = groundY;
        if (ph > 2) server.execute(() -> {
            for (var e : server.overworld().getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40)))
                if (e.getExpression() != SlimeExpression.NEUTRAL) e.setExpression(SlimeExpression.NEUTRAL);
        });
        if (ph == 0) {
            flkTick(server, "unfreeze");
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) e.discard();
                var src = server.createCommandSourceStack().withSuppressedOutput();
                server.getCommands().performPrefixedCommand(src, "kill @e[type=minecraft:block_display,tag=flk]");
                if ("control".equals(kind)) {   // 對照組：兩個方塊的側面在同一平面上重疊（頂點不同），一定會閃，用來確認這套拍法抓得到
                    String tf = ",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[-0.5f,%sf,-0.5f],scale:[1f,%sf,1f]}}";
                    String head = "summon minecraft:block_display 0 " + gy + " 0 {Tags:[\"flk\"],block_state:\"minecraft:";
                    server.getCommands().performPrefixedCommand(src, head + "red_wool\"" + String.format(tf, "0", "1"));
                    server.getCommands().performPrefixedCommand(src, head + "light_blue_wool\"" + String.format(tf, "0.25", "0.5"));
                    flkW = 1.0; flkH = 1.0;
                    McSlimeMod.LOGGER.info("[StageCapture] flicker control: {} block displays", lv.getEntitiesOfClass(net.minecraft.world.entity.Display.BlockDisplay.class, new net.minecraft.world.phys.AABB(-2, gy - 1, -2, 2, gy + 2, 2)).size());
                    return;
                }
                net.minecraft.world.entity.Mob m;
                if ("largo".equals(kind)) {
                    var lg = McSlimeEntities.LARGO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                    var P = com.pryuan.mcslime.slime.SlimeSpecies.PINK;
                    if (lg != null) { lg.setSpecies(sp); lg.setSecondarySpecies(sp == P ? com.pryuan.mcslime.slime.SlimeSpecies.TABBY : P); lg.setExpression(SlimeExpression.NEUTRAL); }
                    m = lg;
                } else if ("gordo".equals(kind)) {
                    var g = McSlimeEntities.GORDO_SLIME.get().create(lv, EntitySpawnReason.COMMAND);
                    if (g != null) { g.setSpecies(sp); g.setFedCount(0); }
                    m = g;
                } else {
                    var s = McSlimeEntities.getSlimeType(sp).create(lv, EntitySpawnReason.COMMAND);
                    if (s != null) s.setExpression(SlimeExpression.NEUTRAL);
                    m = s;
                }
                if (m == null) return;
                m.setPos(0.0, gy, 0.0);
                m.setNoAi(true);
                m.setYRot(0.0F); m.setYBodyRot(0.0F); m.setYHeadRot(0.0F);
                lv.addFreshEntity(m);
                flkW = m.getBbWidth(); flkH = m.getBbHeight();
                McSlimeMod.LOGGER.info("[StageCapture] flicker {} {}: bb {} x {}", sp.getId(), kind, flkW, flkH);
            });
        }
        if (ph == 20 && !"control".equals(kind)) server.execute(() -> {   // 體型（Attributes.SCALE）生出來後幾 tick 才套上，這時再量一次
            for (var e : server.overworld().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-3, gy - 1, -3, 3, gy + 6, 3))) {
                e.refreshDimensions();   // 預設的 SCALE 不會自己觸發重算碰撞箱
                flkW = e.getBbWidth(); flkH = e.getBbHeight();
                McSlimeMod.LOGGER.info("[StageCapture] flicker {} {}: size {} x {}", sp.getId(), kind, flkW, flkH);
            }
        });
        int q = ph - FLK_WARM;
        if (q == -10) flkTick(server, "freeze");   // 身體呼吸、光環、流金都停住，連拍之間只剩鏡頭在轉
        if (q == -6) flkPose(server, gy, 0, 0);
        if (q < 0) return;
        int pose = q / FLK_POSE, k = q % FLK_POSE;
        if (k == 5 && mc.player != null) {   // f0 前在本機再把鏡頭擺一次：伺服器傳送偶爾晚到，第一張會歪
            double[] c = flkCam(gy, pose);
            mc.player.snapTo(c[0], c[1], c[2], (float) c[3], (float) c[4]);
            mc.player.setOldPosAndRot();
        } else if (k >= 6 && k <= 8) {   // 三張隔 1 tick：身體照真實時間的輕微呼吸在 0.05 秒裡幾乎不動
            int f = k - 6;
            int di = pose / (FLK_YAWS * FLK_PITCH.length), pi = (pose / FLK_YAWS) % FLK_PITCH.length, yi = pose % FLK_YAWS;
            grab(mc, String.format("flicker_%s_%s_%s_p%02d_y%03d_f%d.png", sp.getId(), kind, di == 0 ? "near" : "far",
                    (int) FLK_PITCH[pi], yi * 360 / FLK_YAWS, f));
            if (f < 2 && mc.player != null) {   // 在本機直接轉頭，下一格畫面就是新角度（走伺服器傳送要多等好幾 tick）
                float y = 180.0F + yi * 360.0F / FLK_YAWS + (f + 1) * FLK_NUDGE;
                mc.player.setYRot(y); mc.player.yRotO = y;
                mc.player.setXRot(FLK_PITCH[pi]); mc.player.xRotO = FLK_PITCH[pi];
            }
        } else if (k == 9 && pose + 1 < poses) {
            flkPose(server, gy, pose + 1, 0);
        }
    }

    private static void flkTick(IntegratedServer server, String mode) {
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "tick " + mode));
    }

    /** Puts the camera for flicker pose {@code pose}, nudge {@code n}: the eye stays put, only the view turns by n × FLK_NUDGE degrees. */
    private static void flkPose(IntegratedServer server, double gy, int pose, int n) {
        double[] c = flkCam(gy, pose);
        setCamera(server, c[0], c[1], c[2], (float) c[3] + n * FLK_NUDGE, (float) c[4]);
    }

    /** Feet x, y, z, yaw, pitch for flicker pose {@code pose}: the eye looks at the middle of the entity's box. */
    private static double[] flkCam(double gy, int pose) {
        int di = pose / (FLK_YAWS * FLK_PITCH.length), pi = (pose / FLK_YAWS) % FLK_PITCH.length, yi = pose % FLK_YAWS;
        float yaw = 180.0F + yi * 360.0F / FLK_YAWS, pitch = FLK_PITCH[pi];
        double w = flkW, h = flkH;
        double dist = di == 0 ? Math.max(2.2, 1.0 + 2.0 * Math.max(w, h)) : 8.0 + 0.5 * Math.max(w, h);
        double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
        double lx = -Math.sin(yr) * Math.cos(pr), ly = -Math.sin(pr), lz = Math.cos(yr) * Math.cos(pr);
        double tx = 0.0, ty = gy + 0.5 * h, tz = 0.0;
        return new double[] {tx - dist * lx, ty - dist * ly - 1.62, tz - dist * lz, yaw, pitch};
    }

    private static void setCamera(IntegratedServer server, double x, double y, double z, float yRot, float xRot) {
        server.execute(() -> {
            if (server.getPlayerList().getPlayers().isEmpty()) return;
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(x, y, z);
            player.setYRot(yRot);
            player.setXRot(xRot);
            player.connection.teleport(x, y, z, yRot, xRot);
        });
    }

    private static void grab(Minecraft mc, String filename) {
        McSlimeMod.LOGGER.info("[StageCapture] Grabbing screenshot {}", filename);
        Screenshot.grab(mc.gameDirectory, filename, mc.gameRenderer.mainRenderTarget(), 1,
                msg -> McSlimeMod.LOGGER.info("[StageCapture] Saved {}: {}", filename, msg.getString()));
    }

    // 地形 session：粉雪崖方塊連接＋隨機材質的多機位（MCSLIME_CAPTURE_STAGE=pb_ctm）。
    // 降落坡、溫泉綠洲、往北的冰川與山頂（ArchipelagoTerrain：降落 z≈-1220、綠洲 (0,-1450)、山頂 (8,-1720)）。
    private static final String[] PBC_NAMES = {"slope_aerial", "landing_eye", "oasis_rim", "toward_glaciers", "summit_cliff",
            "summit_north", "east_aerial", "far_glaciers"};

    private static void tickStagePbCtm(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        if (t == 40) rfrAim(server, 0.5, 175, -1150.5, 0.5, 90, -1450.5);   // let the first view's chunks render
        if (t < 400) return;
        int i = (t - 400) / EVR_STEP, local = (t - 400) % EVR_STEP;
        if (i >= PBC_NAMES.length) {
            if (local == 0) mc.stop();
            return;
        }
        if (local == 0) {
            switch (i) {
                case 0 -> rfrAim(server, 0.5, 175, -1150.5, 0.5, 90, -1450.5);
                case 1 -> evrAt(server, 0, -1240, 2.2, 0, -1320, 6);
                case 2 -> evrAt(server, -40, -1380, 3, 0, -1450, 0);
                case 3 -> evrAt(server, 60, -1500, 3, 8, -1600, 10);
                case 4 -> evrAt(server, -60, -1640, 3, 8, -1720, 20);
                case 5 -> evrAt(server, 8, -1700, 4, 8, -1800, 0);
                case 6 -> rfrAim(server, 150.5, 190, -1450.5, 8.5, 110, -1720.5);
                case 7 -> evrAt(server, 30, -1900, 3, 0, -2000, 10);
                default -> { }
            }
        }
        if (local == EVR_STEP - 20) grab(mc, "pb_ctm_" + String.format("%02d", i + 1) + "_" + PBC_NAMES[i] + ".png");
    }

    // 材質 session：粉雪崖 SR2 樹種（紅葉冰杉、岩漿棕櫚）在真實地形裡的樣子，加上長在兩種樹幹上的陽光樹液
    // （MCSLIME_CAPTURE_STAGE=review_pb_trees）。綠洲在 (0,-1450)（見 pb_ctm）。
    private static final String[] PBT_NAMES = {"oasis_aerial", "oasis_eye", "spruce_full", "spruce_close", "palm_full",
            "palm_close", "sap_on_spruce", "sap_on_palm", "snow_spruce"};
    private static final int PBT_STEP = 200;
    private static volatile BlockPos pbtSpruce, pbtPalm, pbtSapSpruce, pbtSapPalm, pbtSnow;

    /** The base of the tallest trunk of {@code log} near (cx, cz); {@code onSnow} keeps only trees standing on snow. */
    private static BlockPos pbtTallest(ServerLevel lv, net.minecraft.world.level.block.Block log, int cx, int cz, int r, boolean onSnow) {
        BlockPos best = null;
        int bestH = -1;
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                lv.getChunk(x >> 4, z >> 4);
                for (int y = 140; y > 40; y--) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!lv.getBlockState(p).is(log)) continue;
                    BlockPos b = pbtBase(lv, p, log);
                    var under = lv.getBlockState(b.below());
                    boolean ground = !under.is(log) && under.isSolid();
                    if (ground && (!onSnow || under.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK)
                            || under.getBlock().getDescriptionId().contains("snow")) && y - b.getY() > bestH) {
                        bestH = y - b.getY();
                        best = b;
                    }
                    break;
                }
            }
        }
        return best;
    }

    /** The lowest log of the trunk whose top is {@code top}, and the first horizontal side of the block 2 above it that is air. */
    private static BlockPos pbtBase(ServerLevel lv, BlockPos top, net.minecraft.world.level.block.Block log) {
        BlockPos p = top;
        while (lv.getBlockState(p.below()).is(log)) p = p.below();
        return p;
    }

    private static BlockPos pbtSap(ServerLevel lv, BlockPos base, net.minecraft.world.level.block.Block log) {
        var sap = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_SUN_SAP.get().defaultBlockState();
        for (int up = 1; up <= 3; up++) {
            BlockPos trunk = base.above(up);
            if (!lv.getBlockState(trunk).is(log)) continue;
            for (var d : new net.minecraft.core.Direction[]{net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.EAST,
                    net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.NORTH}) {
                BlockPos at = trunk.relative(d);
                if (lv.getBlockState(at).isAir()) {
                    lv.setBlock(at, sap.setValue(com.pryuan.mcslime.block.SunSapNodeBlock.FACING, d)
                            .setValue(com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED, true), 3);
                    return at;
                }
            }
        }
        return null;
    }

    /** Close on a sap node: from 2.4 blocks out along its facing, a little to the side and above. */
    private static void pbtSapLook(IntegratedServer server, BlockPos p) {
        if (p == null) return;
        server.execute(() -> {
            var st = server.overworld().getBlockState(p);
            if (!st.hasProperty(com.pryuan.mcslime.block.SunSapNodeBlock.FACING)) return;
            var f = st.getValue(com.pryuan.mcslime.block.SunSapNodeBlock.FACING);
            var side = f.getClockWise();
            double cx = p.getX() + 0.5 + f.getStepX() * 2.4 + side.getStepX() * 1.0;
            double cz = p.getZ() + 0.5 + f.getStepZ() * 2.4 + side.getStepZ() * 1.0;
            rfrAim(server, cx, p.getY() + 0.9, cz, p.getX() + 0.5 - f.getStepX() * 0.3, p.getY() + 0.4, p.getZ() + 0.5 - f.getStepZ() * 0.3);
        });
    }

    /** Camera {@code dist} out from {@code p} along (dx, dz), {@code dy} above it, looking at {@code p} + {@code ty}. */
    private static void pbtLook(IntegratedServer server, BlockPos p, double dx, double dz, double dist, double dy, double ty) {
        if (p == null) return;
        double n = Math.hypot(dx, dz);
        double cx = p.getX() + 0.5 + dx / n * dist, cz = p.getZ() + 0.5 + dz / n * dist;
        rfrAim(server, cx, p.getY() + dy, cz, p.getX() + 0.5, p.getY() + ty, p.getZ() + 0.5);
    }

    // 地形 session：第四批修正前後同角度對照（MCSLIME_CAPTURE_STAGE=review_terrain_fixes4，MCSLIME_CAPTURE_SEED=777）。
    // 史萊姆海俯瞰／平視、資源點（數量與最近間距寫進 log）、坡上的遺跡地基、Rainbow 高地的盆景櫻樹冠。
    private static final String[] TF4_NAMES = {"sea_south_top", "sea_south_oblique", "sea_west_top", "sea_east_top", "sea_shore_eye",
            "nodes_aerial", "nodes_eye", "ruin_front", "ruin_side", "ruin_passage", "bonsai_far", "bonsai_under", "bonsai_top",
            "lagoon_w_top", "lagoon_w_oblique", "lagoon_w_eye", "lagoon_s_top", "lagoon_s_oblique",
            "rf_corner_nw", "rf_corner_ne", "rf_corner_se", "rf_corner_sw"};
    private static final int TF4_STEP = 220;
    private static volatile BlockPos tf4Bonsai, tf4Nodes;
    private static volatile com.pryuan.mcslime.world.archkit.ArchRuins.Site tf4Ruin;

    private static void tickStageTerrainFixes4(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        if (t == 6) mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);   // top-down shots fly above the clouds
        if (t == 30) server.execute(() -> {
            ServerLevel lv = server.overworld();
            long seed = lv.getSeed();
            McSlimeMod.LOGGER.info("[TF4] seed {}", seed);
            // the bonsai the offline scan found on seed 777 near (-394, -172): the lowest of its logs
            var log = com.pryuan.mcslime.registry.McSlimeBlocks.RF_BONSAI_LOG.get();
            int logs = 0;
            long sx = 0, sy = 0, sz = 0;
            for (int x = -420; x <= -360; x++) for (int z = -200; z <= -140; z++) {
                lv.getChunk(x >> 4, z >> 4);
                for (int y = 60; y < 140; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!lv.getBlockState(p).is(log)) continue;
                    logs++;
                    sx += x;
                    sy += y;
                    sz += z;
                }
            }
            // the cameras aim at a fixed point (the old tree's log centre on seed 777), so before and after match
            if (logs > 0) tf4Bonsai = new BlockPos(-386, 75, -165);
            McSlimeMod.LOGGER.info("[TF4] bonsai log centre {} {} {}", logs > 0 ? sx / logs : 0, logs > 0 ? sy / logs : 0, logs > 0 ? sz / logs : 0);
            McSlimeMod.LOGGER.info("[TF4] bonsai logs near (-394, -172): {}, block there {}", logs,
                    lv.getBlockState(new BlockPos(-394, 78, -172)));
            // the overworld ruin standing on the steepest ground (its foundation shows most)
            int best = -1;
            int[][] centres = {{0, 0}, {-900, -500}, {1000, 900}};
            for (int[] c : centres) for (var site : com.pryuan.mcslime.world.archkit.ArchRuins.sitesAround(seed, c[0], c[1], 3)) {
                if (site.kind() == com.pryuan.mcslime.world.archkit.ArchRuins.Kind.BRIDGE) continue;
                int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
                for (int dx = -8; dx <= 8; dx += 4) for (int dz = -8; dz <= 8; dz += 4) {
                    int g = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.kitGround(site.x() + dx, site.z() + dz);
                    if (g == Integer.MIN_VALUE) continue;
                    lo = Math.min(lo, g);
                    hi = Math.max(hi, g);
                }
                if (lo == Integer.MAX_VALUE) continue;
                int drop = Math.min(hi, site.y()) - lo;
                McSlimeMod.LOGGER.info("[TF4] ruin {} {} at {} {} {} drop {}", site.kind(), site.palette().name(), site.x(), site.y(), site.z(), drop);
                // a Rainbow Fields gate, like the one in the report (stone bricks over a tuff-brick footing)
                boolean rfGate = site.kind() == com.pryuan.mcslime.world.archkit.ArchRuins.Kind.GATE && "ruin".equals(site.palette().name())
                        && Math.hypot(site.x(), site.z()) < 460;
                if (rfGate) drop += 100;
                if (drop > best) {
                    best = drop;
                    tf4Ruin = site;
                }
            }
            McSlimeMod.LOGGER.info("[TF4] bonsai {} ruin {}", tf4Bonsai, tf4Ruin);
        });
        if (t == 120) server.execute(() -> {
            // wild resource nodes on a stretch of Rainbow Fields: count and closest pair
            ServerLevel lv = server.overworld();
            java.util.List<BlockPos> nodes = new java.util.ArrayList<>();
            int cx = 160, cz = 160, R = 64;
            for (int x = cx - R; x <= cx + R; x++) for (int z = cz - R; z <= cz + R; z++) {
                var ch = lv.getChunk(x >> 4, z >> 4);
                int top = ch.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
                for (int y = top + 1; y >= top - 4; y--) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (lv.getBlockState(p).getBlock() instanceof com.pryuan.mcslime.block.ResourceNodeBlock
                            && !(lv.getBlockState(p.below()).getBlock() instanceof com.pryuan.mcslime.block.ResourceNodeBlock)) nodes.add(p);
                }
            }
            double closest = Double.MAX_VALUE;
            int crowded = 0;
            for (int i = 0; i < nodes.size(); i++) {
                double near = Double.MAX_VALUE;
                for (int j = 0; j < nodes.size(); j++) if (i != j) near = Math.min(near, Math.sqrt(nodes.get(i).distSqr(nodes.get(j))));
                if (near < 6) crowded++;
                closest = Math.min(closest, near);
            }
            BlockPos densest = null;
            int most = -1;
            for (BlockPos a : nodes) {
                int n = 0;
                for (BlockPos b : nodes) if (a.distSqr(b) < 24 * 24) n++;
                if (n > most) {
                    most = n;
                    densest = a;
                }
            }
            tf4Nodes = new BlockPos(cx, densest == null ? 75 : densest.getY(), cz);
            McSlimeMod.LOGGER.info("[TF4] nodes in 129x129 around ({}, {}): {} (closest pair {}, {} within 6 of another; densest {} with {} in 24)",
                    cx, cz, nodes.size(), closest == Double.MAX_VALUE ? -1 : String.format("%.1f", closest), crowded, densest, most);
        });
        if (t < 400) return;
        int i = (t - 400) / TF4_STEP, local = (t - 400) % TF4_STEP;
        if (i >= TF4_NAMES.length) {
            if (local == 0) mc.stop();
            return;
        }
        if (local == 0) {
            var site = tf4Ruin;
            switch (i) {
                case 0 -> rfrAim(server, 120.5, 100, 430.5, 0.5, 58, 540.5);              // the south coast out over the strait
                case 1 -> rfrAim(server, 0.5, 120, 380.5, 0.5, 58, 560.5);                 // from the Rainbow coast out over it
                case 2 -> rfrAim(server, -300.5, 100, -300.5, -420.5, 58, -420.5);         // Rainbow / Ember strait
                case 3 -> rfrAim(server, 300.5, 100, 300.5, 420.5, 58, 420.5);             // Rainbow / Starlight strait
                case 4 -> rfrAim(server, 0.5, 66, 440.5, 0.5, 60, 560.5);                  // eye level on the south shore
                case 5 -> rfrAim(server, 160.5, 150, 160.5, 160.6, 70, 160.6);             // the node patch from above
                case 6 -> { BlockPos n = tf4Nodes; if (n != null) rfrAim(server, 110.5, n.getY() + 12, 110.5, 170.5, n.getY(), 170.5); }
                case 7 -> { if (site != null) { var fr = site.front(); var sd = fr.getClockWise();
                        rfrAim(server, site.x() + 0.5 + fr.getStepX() * 24 + sd.getStepX() * 10, site.y() + 8, site.z() + 0.5 + fr.getStepZ() * 24 + sd.getStepZ() * 10,
                                site.x() + 0.5, site.y() - 2, site.z() + 0.5); } }
                case 8 -> { if (site != null) { var sd = site.front().getClockWise();
                        rfrAim(server, site.x() + 0.5 + sd.getStepX() * 26, site.y() + 3, site.z() + 0.5 + sd.getStepZ() * 26, site.x() + 0.5, site.y() - 3, site.z() + 0.5); } }
                case 9 -> { if (site != null) { var fr = site.front();   // looking down into the passage, as in the report
                        rfrAim(server, site.x() + 0.5 + fr.getStepX() * 9, site.y() + 15, site.z() + 0.5 + fr.getStepZ() * 9,
                                site.x() + 0.5 - fr.getStepX() * 2, site.y() - 1, site.z() + 0.5 - fr.getStepZ() * 2); } }
                case 10 -> { BlockPos b = tf4Bonsai; if (b != null) rfrAim(server, b.getX() + 30.5, b.getY() + 14, b.getZ() + 24.5, b.getX() + 0.5, b.getY() + 4, b.getZ() + 0.5); }
                case 11 -> { BlockPos b = tf4Bonsai; if (b != null) rfrAim(server, b.getX() + 9.5, b.getY() - 2, b.getZ() + 7.5, b.getX() + 0.5, b.getY() + 6, b.getZ() + 0.5); }
                case 12 -> { BlockPos b = tf4Bonsai; if (b != null) rfrAim(server, b.getX() + 0.5, b.getY() + 40, b.getZ() + 0.5, b.getX() + 0.6, b.getY(), b.getZ() + 0.6); }
                // the Rainbow kit's west and south lagoons (seed 777: the widest 1-2 deep water) and the island's corners
                case 13 -> rfrAim(server, -224.5, 230, 96.5, -224.4, 62, 96.6);
                case 14 -> rfrAim(server, -110.5, 105, 60.5, -240.5, 58, 110.5);
                case 15 -> rfrAim(server, -150.5, 67, 96.5, -260.5, 61, 100.5);
                case 16 -> rfrAim(server, -160.5, 230, 352.5, -160.4, 62, 352.6);
                case 17 -> rfrAim(server, -60.5, 105, 300.5, -190.5, 58, 380.5);
                case 18 -> rfrAim(server, -300.5, 300, -300.5, -300.4, 62, -300.4);
                case 19 -> rfrAim(server, 300.5, 300, -300.5, 300.6, 62, -300.4);
                case 20 -> rfrAim(server, 300.5, 300, 300.5, 300.6, 62, 300.6);
                case 21 -> rfrAim(server, -300.5, 300, 300.5, -300.4, 62, 300.6);
                default -> { }
            }
        }
        String tag = System.getenv().getOrDefault("MCSLIME_TF4_TAG", "after");
        if (local == TF4_STEP - 20) grab(mc, "tf4_" + tag + "_" + String.format("%02d", i + 1) + "_" + TF4_NAMES[i] + ".png");
    }

    // 傳送過渡（MCSLIME_CAPTURE_STAGE=review_teleport_swirl，MCSLIME_CAPTURE_SEED=777）：站在 Rainbow Fields 的傳送平台邊，
    // 每個目的地區域把效果定格在 8 個時間點各拍一張（定格才拍得準，不受截圖延遲影響），最後再即時播一次 Ember 確認會自己結束。
    private static final float[] TS_TIMES = {0.10F, 0.25F, 0.40F, 0.60F, 0.80F, 1.00F, 1.30F, 1.55F};

    private static void tickStageTeleportSwirl(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
            server.getCommands().performPrefixedCommand(src, "tp @a 30 82 40 150 8");
        });
        if (t == 6) mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        var zones = com.pryuan.mcslime.client.fx.TeleportTransition.Zone.values();
        int start = 80, per = TS_TIMES.length * 4 + 4;
        if (t == start - 4) grab(mc, "swirl_00_before.png");
        int k = t - start;
        if (k >= 0 && k < zones.length * per) {
            int z = k / per, step = k % per;
            if (step < TS_TIMES.length * 4) {
                int f = step / 4;
                if (step % 4 == 0) com.pryuan.mcslime.client.fx.TeleportTransition.freeze(zones[z], TS_TIMES[f]);
                if (step % 4 == 3) grab(mc, String.format("swirl_%d%d_%s_t%03d.png", z + 1, f, zones[z].name().toLowerCase(java.util.Locale.ROOT), Math.round(TS_TIMES[f] * 100)));
            } else if (step == TS_TIMES.length * 4) {
                com.pryuan.mcslime.client.fx.TeleportTransition.freeze(zones[z], -1);
            }
        }
        int live = start + zones.length * per + 10;
        if (t == live) com.pryuan.mcslime.client.fx.TeleportTransition.play(McSlimeMod.id("ember_valley_basin"),
                () -> McSlimeMod.LOGGER.info("[TS] peak reached"));
        if (t == live + 19) grab(mc, "swirl_90_live_ember_peak.png");
        if (t == live + 50) {
            grab(mc, "swirl_91_live_after.png");
            McSlimeMod.LOGGER.info("[TS] still active after the end: {}", com.pryuan.mcslime.client.fx.TeleportTransition.active());
        }
        if (t == live + 60) mc.stop();
    }

    // 區域地圖（M）：沒揭開、揭開兩個節點（雲散開的過程）、全部揭開、縮小全圖、Grey Labyrinth 地圖、重開不重播
    // （MCSLIME_CAPTURE_STAGE=review_region_map，MCSLIME_CAPTURE_SEED=777）。節點用 /mcslime map reveal 解鎖。
    private static void tickStageRegionMap(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            com.pryuan.mcslime.client.map.RegionMapClient.markSeen(java.util.Set.of());   // replay the clearing every run
            server.execute(() -> {
                var src = server.createCommandSourceStack().withSuppressedOutput();
                server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
                server.getCommands().performPrefixedCommand(src, "weather clear");
                server.getCommands().performPrefixedCommand(src, "time set 6000");
                server.getCommands().performPrefixedCommand(src, "tp @a 150 110 120 135 20");
            });
        }
        if (t == 6) mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        java.util.function.Consumer<String> cmd = c -> server.execute(() ->
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c));
        Runnable open = () -> mc.gui.setScreen(new com.pryuan.mcslime.client.map.RegionMapScreen());
        int minus = com.mojang.blaze3d.platform.InputConstants.KEY_MINUS;
        switch (t) {
            case 60 -> open.run();
            case 160 -> grab(mc, "regionmap_01_none.png");
            case 162 -> { pressKey(mc, minus); pressKey(mc, minus); }
            case 168 -> grab(mc, "regionmap_02_none_overview.png");
            case 172 -> mc.gui.setScreen(null);
            case 175 -> { cmd.accept("mcslime map reveal node:rainbow_hub"); cmd.accept("mcslime map reveal node:ember_basin"); }
            case 195 -> open.run();
            case 211 -> grab(mc, "regionmap_03_two_clearing_a.png");
            case 222 -> grab(mc, "regionmap_04_two_clearing_b.png");
            case 233 -> grab(mc, "regionmap_05_two_clearing_c.png");
            case 255 -> grab(mc, "regionmap_06_two_revealed.png");
            case 257 -> { pressKey(mc, minus); pressKey(mc, minus); }
            case 263 -> grab(mc, "regionmap_07_two_overview.png");
            case 267 -> mc.gui.setScreen(null);
            case 270 -> cmd.accept("mcslime map reveal all");
            case 290 -> open.run();
            case 270 + 20 + 24 -> { pressKey(mc, minus); pressKey(mc, minus); }
            case 320 -> grab(mc, "regionmap_08_all_clearing_overview.png");
            case 350 -> grab(mc, "regionmap_09_all_revealed_overview.png");
            case 352 -> pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
            case 354 -> { pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_EQUALS); pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_EQUALS);
                          pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_EQUALS); pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_EQUALS); }
            case 360 -> grab(mc, "regionmap_10_ranch_zoomed.png");
            case 362 -> pressKey(mc, com.mojang.blaze3d.platform.InputConstants.KEY_TAB);
            case 420 -> grab(mc, "regionmap_11_labyrinth.png");
            case 424 -> mc.gui.setScreen(null);
            case 430 -> open.run();
            case 440 -> grab(mc, "regionmap_12_reopen_no_replay.png");
            case 450 -> mc.gui.setScreen(null);
            case 455 -> grab(mc, "regionmap_13_hud.png");
            case 465 -> mc.stop();
            default -> { }
        }
    }

    // 材質 session：Slime Sea 深度色在 Rainbow Fields 實際海岸上的樣子（MCSLIME_CAPTURE_STAGE=review_sea_coast，MCSLIME_CAPTURE_SEED=777）。
    // 從外海沿四條斜線往島中心走，碰到第一格陸地前的最後一格海面＝那個角的海岸（島內的海水河道不算）；
    // 每個角拍一張岸上平視（鏡頭高度跟著地面）、一張高處斜看，再加南岸遠景。
    private static final String[] SC_CORNERS = {"nw", "ne", "se", "sw"};
    private static final int SC_STEP = 220;
    private static final BlockPos[] scShore = new BlockPos[4];
    private static final int[] scGround = new int[4];   // ground height under each eye-level camera

    private static void tickStageSeaCoast(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        if (t == 6) mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        if (t == 30) server.execute(() -> {
            ServerLevel lv = server.overworld();
            int[][] dirs = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
            for (int c = 0; c < 4; c++) {
                boolean inSea = false;
                for (int r = 420; r > 40; r--) {
                    int x = dirs[c][0] * r, z = dirs[c][1] * r;
                    var ch = lv.getChunk(x >> 4, z >> 4);
                    int top = ch.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
                    BlockPos p = new BlockPos(x, top - 1, z);   // the heightmap gives the first air above
                    // the sea, not a lagoon of plain water inside the island
                    boolean sea = lv.getFluidState(p).getType().isSame(com.pryuan.mcslime.registry.McSlimeFluids.SLIME_SEA_STILL.get());
                    if (sea) {
                        inSea = true;
                        scShore[c] = p;
                    } else if (inSea) {
                        break;
                    }
                }
                if (scShore[c] != null) {
                    int camX = scShore[c].getX() - dirs[c][0] * 10, camZ = scShore[c].getZ() - dirs[c][1] * 10;
                    lv.getChunk(camX >> 4, camZ >> 4);
                    scGround[c] = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, camX, camZ);
                }
                McSlimeMod.LOGGER.info("[SC] corner {} shore {} camera ground {}", SC_CORNERS[c], scShore[c], scGround[c]);
            }
        });
        if (t < 300) return;
        int i = (t - 300) / SC_STEP, local = (t - 300) % SC_STEP;
        String[] names = {"nw_eye", "nw_high", "ne_eye", "ne_high", "se_eye", "se_high", "sw_eye", "sw_high", "south_coast"};
        if (i >= names.length) {
            if (local == 0) mc.stop();
            return;
        }
        if (local == 0) {
            if (i == 8) rfrAim(server, 0.5, 120, 380.5, 0.5, 58, 560.5);   // TF4's south coast view
            else {
                BlockPos s = scShore[i / 2];
                if (s != null) {
                    int[][] dirs = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
                    int dx = dirs[i / 2][0], dz = dirs[i / 2][1];
                    int camX = s.getX() - dx * 10, camZ = s.getZ() - dz * 10;
                    if (i % 2 == 0) rfrAim(server, camX + 0.5, Math.max(s.getY() + 4, scGround[i / 2] + 3), camZ + 0.5,
                            s.getX() + 0.5 + dx * 22, s.getY() - 2, s.getZ() + 0.5 + dz * 22);
                    else rfrAim(server, s.getX() + 0.5 - dx * 18, s.getY() + 40, s.getZ() + 0.5 - dz * 18,
                            s.getX() + 0.5 + dx * 30, s.getY(), s.getZ() + 0.5 + dz * 30);
                }
            }
        }
        String tag = System.getenv().getOrDefault("MCSLIME_SC_TAG", "after");
        if (local == SC_STEP - 20) grab(mc, "sc_" + tag + "_" + String.format("%02d", i + 1) + "_" + names[i] + ".png");
    }

    // Overworld water / resource node fix, before-after (MCSLIME_CAPTURE_STAGE=review_water_fix, MCSLIME_CAPTURE_SEED=777).
    // Scans the island round spawn for: dry pits below sea level next to the sea, water above sea level with air under
    // or beside it, and resource nodes whose 3x3 footing is not flat. Logs the counts; the first run (MCSLIME_WF_SPOTS
    // file absent) writes the spots it shoots so the second run shoots the very same places.
    private static final int WF_R = 416, WF_STEP = 200;
    private static final java.util.List<BlockPos> wfSpots = new java.util.ArrayList<>();
    private static final java.util.List<String> wfNames = new java.util.ArrayList<>();
    private static volatile boolean wfReady;
    private static int wfT0 = -1;

    private static boolean wfFlat(ServerLevel lv, BlockPos n) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos g = n.offset(dx, -1, dz);
            var gs = lv.getBlockState(g);
            if (!gs.getFluidState().isEmpty() || !gs.isSolidRender()) return false;
        }
        return true;
    }

    private static void tickStageWaterFix(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        if (t == 6) mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        String tag = System.getenv().getOrDefault("MCSLIME_WF_TAG", "after");
        if (t == 30) server.execute(() -> {
            ServerLevel lv = server.overworld();
            int sea = com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.SEA_LEVEL;
            java.util.List<BlockPos> pits = new java.util.ArrayList<>(), leaks = new java.util.ArrayList<>(), bad = new java.util.ArrayList<>();
            int nodes = 0;
            for (int cx = -WF_R >> 4; cx <= WF_R >> 4; cx++) for (int cz = -WF_R >> 4; cz <= WF_R >> 4; cz++) {
                var ch = lv.getChunk(cx, cz);
                for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
                    int x = (cx << 4) + lx, z = (cz << 4) + lz;
                    int top = ch.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, lx, lz) - 1;
                    BlockPos tp = new BlockPos(x, top, z);
                    var ts = lv.getBlockState(tp);
                    if (top < sea && ts.getFluidState().isEmpty()) {   // dry ground under sea level: a pit if the sea is near
                        boolean nearSea = false;
                        for (int d = -3; d <= 3 && !nearSea; d++)
                            for (int e = -3; e <= 3 && !nearSea; e++)
                                nearSea = !lv.getFluidState(new BlockPos(x + d, sea, z + e)).isEmpty();
                        if (nearSea) pits.add(tp);
                    }
                    for (int y = sea + 1; y <= top + 1; y++) {
                        BlockPos p = new BlockPos(x, y, z);
                        if (lv.getFluidState(p).isEmpty()) continue;
                        boolean leak = lv.getBlockState(p.below()).isAir();
                        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) leak |= lv.getBlockState(p.relative(dir)).isAir()
                                && lv.getFluidState(p).isSource();
                        if (!lv.getFluidState(p).isSource()) leak = true;   // flowing water = it ran somewhere
                        if (leak) leaks.add(p);
                    }
                    for (int y = top - 3; y <= top + 2; y++) {
                        BlockPos p = new BlockPos(x, y, z);
                        if (lv.getBlockState(p).getBlock() instanceof com.pryuan.mcslime.block.ResourceNodeBlock
                                && lv.getBlockState(p.below()).isSolidRender()) {
                            nodes++;
                            if (!wfFlat(lv, p)) bad.add(p);
                        }
                    }
                }
            }
            for (int[] q : new int[][]{{0, 0}, {200, 0}, {0, 300}, {-300, -300}, {380, 380}}) {
                int h = lv.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, q[0], q[1]);
                McSlimeMod.LOGGER.info("[WF] probe {} {} top {} block {} fluidAtSea {}", q[0], q[1], h,
                        lv.getBlockState(new BlockPos(q[0], h - 1, q[1])), lv.getFluidState(new BlockPos(q[0], sea, q[1])));
            }
            McSlimeMod.LOGGER.info("[WF] {}: pits below sea level by the sea {}, leaking / flowing water above sea level {}, nodes {} of which off-flat {}",
                    tag, pits.size(), leaks.size(), nodes, bad.size());
            java.nio.file.Path f = java.nio.file.Path.of(System.getenv().getOrDefault("MCSLIME_WF_SPOTS", "wf_spots.txt"));
            try {
                if (java.nio.file.Files.exists(f)) {
                    for (String line : java.nio.file.Files.readAllLines(f)) {
                        String[] a = line.trim().split(" ");
                        if (a.length < 4) continue;
                        wfNames.add(a[0]);
                        wfSpots.add(new BlockPos(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])));
                    }
                } else {
                    java.util.function.BiConsumer<String, java.util.List<BlockPos>> pick = (name, l) -> {
                        java.util.List<BlockPos> chosen = new java.util.ArrayList<>();
                        for (BlockPos p : l) {
                            if (chosen.size() >= 3) break;
                            if (chosen.stream().anyMatch(q -> q.distManhattan(p) < 40)) continue;
                            chosen.add(p);
                        }
                        for (BlockPos p : chosen) { wfNames.add(name + (wfNames.size() + 1)); wfSpots.add(p); }
                    };
                    pick.accept("beach", pits);
                    pick.accept("water", leaks);
                    pick.accept("node", bad);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < wfSpots.size(); i++)
                        sb.append(wfNames.get(i)).append(' ').append(wfSpots.get(i).getX()).append(' ')
                                .append(wfSpots.get(i).getY()).append(' ').append(wfSpots.get(i).getZ()).append('\n');
                    java.nio.file.Files.writeString(f, sb.toString());
                }
            } catch (java.io.IOException ex) {
                McSlimeMod.LOGGER.warn("[WF] spots file", ex);
            }
            McSlimeMod.LOGGER.info("[WF] spots {} {}", wfNames, wfSpots);
            wfReady = true;
        });
        if (!wfReady) return;
        if (wfT0 < 0) wfT0 = t + 100;
        if (t < wfT0) return;
        int i = (t - wfT0) / WF_STEP, local = (t - wfT0) % WF_STEP;
        if (i >= wfSpots.size()) {
            if (local == 0) mc.stop();
            return;
        }
        BlockPos s = wfSpots.get(i);
        if (local == 0) rfrAim(server, s.getX() + 9.5, s.getY() + 7, s.getZ() + 9.5, s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
        if (local == WF_STEP - 20) grab(mc, "wf_" + tag + "_" + String.format("%02d", i + 1) + "_" + wfNames.get(i) + ".png");
    }

    // 材質 session：全息圖示高度 A／B 對照（MCSLIME_CAPTURE_STAGE=review_map_node_height）。不改預設值：
    // 只在這個 stage 裡用 MapDataNodeRenderer.devIconY 讓左邊（x<0）用舊的 A＝1.45，右邊用 B＝MNH_B（使用者選了 B，現在是預設）。
    // B 是圖示中心距裝置頂（6 px）約 0.5 格，再低一點圖示上下浮動時底邊會插進裝置裡。
    private static final double MNH_B = 0.375 + 0.55 + 0.03;

    private static void tickStageMapNodeHeight(Minecraft mc, IntegratedServer server, int t) {
        int y = groundY;
        if (t == 18) {
            setTime(server, 6000);
            com.pryuan.mcslime.client.render.MapDataNodeRenderer.devIconY = p -> p.getX() < 0
                    ? 1.45 : MNH_B;   // A = the old height, B = the default since the user picked it
            server.execute(() -> {
                var level = server.overworld();
                var rock = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .getValue(net.minecraft.resources.Identifier.parse("mcslime:sr2_soft_rock")).defaultBlockState();
                var moss = net.minecraft.world.level.block.Blocks.MOSS_BLOCK.defaultBlockState();
                for (int x = -6; x <= 6; x++) for (int z = -3; z <= 3; z++)
                    level.setBlock(new BlockPos(x, y, z), Math.floorMod(x * 5 + z * 3, 4) == 0 ? moss : rock, 3);
                var node = com.pryuan.mcslime.registry.McSlimeBlocks.MAP_DATA_NODE.get().defaultBlockState();
                level.setBlock(new BlockPos(-2, y + 1, 0), node, 3);
                level.setBlock(new BlockPos(2, y + 1, 0), node, 3);
            });
            mnhAim(server, 0.5, y + 1 + 1.62, 6.0, 0.5, y + 1.8, 0.5);          // standing in front of both, eye height
        } else if (t == 70) {
            grab(mc, "nodeheight_01_front_standing.png");
            mnhAim(server, 0.5, y + 1 + 3.2, 5.5, 0.5, y + 1.4, 0.5);           // a little above, looking down
        } else if (t == 86) {
            grab(mc, "nodeheight_02_front_above.png");
            mnhAim(server, 5.5, y + 1 + 1.62, 4.5, 0.5, y + 1.6, 0.5);          // from the side at 45 degrees
        } else if (t == 102) {
            grab(mc, "nodeheight_03_angle.png");
            mnhAim(server, -2 + 0.5, y + 1 + 1.62, 3.0, -2 + 0.5, y + 1.6, 0.5); // A close, as a player walking up
        } else if (t == 118) {
            grab(mc, "nodeheight_04_A_close.png");
            mnhAim(server, 2 + 0.5, y + 1 + 1.62, 3.0, 2 + 0.5, y + 1.3, 0.5);   // B close
        } else if (t == 134) {
            grab(mc, "nodeheight_05_B_close.png");
        } else if (t == 140) {
            com.pryuan.mcslime.client.render.MapDataNodeRenderer.devIconY = null;
            mc.stop();
        }
    }

    /** (x, eyeY, z) is the eye: setCamera places the feet 1.62 below it. */
    private static void mnhAim(IntegratedServer server, double x, double eyeY, double z, double tx, double ty, double tz) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(ty - eyeY, Math.hypot(tx - x, tz - z)));
        setCamera(server, x, eyeY - 1.62, z, yaw, pitch);
    }

    // 材質 session：每個地圖資料節點與故事傳送門在世界裡的實際樣子（MCSLIME_CAPTURE_STAGE=review_story_sites，MCSLIME_CAPTURE_SEED=777）。
    // 先逐一走過 11 個故事結構（STORY_CHUNKS），在結構範圍裡找 map_data_node 與 story_portal 方塊；
    // 再對每一個拍近景（約 4.5 格外、眼睛高度）和遠景（約 11 格外、高 6 格），鏡頭方向選視線沒被擋住的那一邊。
    private record SiteShot(String name, BlockPos target, double[] eye, double ty) {}
    private static final java.util.List<SiteShot> siteShots = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
    private static final int SITE_SCAN = 260, SITE_STEP = 240;

    private static void tickStageStorySites(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        if (t == 6) mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        if (t < 20) return;
        int scanEnd = 20 + STORY_CHUNKS.length * SITE_SCAN;
        if (t < scanEnd) {
            int i = (t - 20) / SITE_SCAN, local = (t - 20) % SITE_SCAN;
            int cx = STORY_CHUNKS[i][0], cz = STORY_CHUNKS[i][1];
            if (local == 0) setCamera(server, cx * 16 + 8.5, 170.0, cz * 16 + 40.5, 180.0F, 45.0F);
            if (local == 200) server.execute(() -> siteScan(server.overworld(), cx, cz));
            return;
        }
        int i = (t - scanEnd) / SITE_STEP, local = (t - scanEnd) % SITE_STEP;
        if (i >= siteShots.size()) {
            if (local == 0) mc.stop();
            return;
        }
        SiteShot s = siteShots.get(i);
        if (local == 0) rfrAim(server, s.eye()[0], s.eye()[1], s.eye()[2], s.target().getX() + 0.5, s.ty(), s.target().getZ() + 0.5);
        if (local == SITE_STEP - 20) grab(mc, "site_" + String.format("%02d", i + 1) + "_" + s.name() + ".png");
    }

    private static void siteScan(ServerLevel lv, int cx, int cz) {
        var reg = lv.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        var node = com.pryuan.mcslime.registry.McSlimeBlocks.MAP_DATA_NODE.get();
        var portal = com.pryuan.mcslime.registry.McSlimeBlocks.STORY_PORTAL.get();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            for (var e : lv.getChunk(cx + dx, cz + dz).getAllStarts().entrySet()) {
                var st = e.getValue();
                if (st == null || !st.isValid()) continue;
                String id = String.valueOf(reg.getKey(e.getKey()));
                if (!id.contains("story_") || !seen.add(id)) continue;
                String sname = id.substring(id.indexOf("story_") + 6);
                var bb = st.getBoundingBox();
                for (int x = bb.minX(); x <= bb.maxX(); x++) for (int y = bb.minY(); y <= bb.maxY(); y++) for (int z = bb.minZ(); z <= bb.maxZ(); z++) {
                    BlockPos q = new BlockPos(x, y, z);
                    var bs = lv.getBlockState(q);
                    boolean isNode = bs.is(node), isPortal = bs.is(portal);
                    if (!isNode && !isPortal) continue;
                    String kind = isNode ? "node" : "portal";
                    double ty = q.getY() + (isNode ? 0.9 : 0.6);
                    double[] close = siteEye(lv, q, ty, isNode ? 4.5 : 6.0, isNode ? 1.2 : 2.5);
                    double[] wide = siteEye(lv, q, ty, isNode ? 10.0 : 12.0, isNode ? 5.0 : 7.0);
                    McSlimeMod.LOGGER.info("[Site] {} {} at {} close={} wide={}", sname, kind, q, close != null, wide != null);
                    if (close != null) siteShots.add(new SiteShot(sname + "_" + kind + "_close", q, close, ty));
                    if (wide != null) siteShots.add(new SiteShot(sname + "_" + kind + "_wide", q, wide, ty));
                }
            }
        }
    }

    /** A camera spot {@code dist} out and {@code up} over the target with a clear line to it: south first, then the other seven ways. */
    private static double[] siteEye(ServerLevel lv, BlockPos q, double ty, double dist, double up) {
        double[][] dirs = {{0, 1}, {0.71, 0.71}, {-0.71, 0.71}, {1, 0}, {-1, 0}, {0.71, -0.71}, {-0.71, -0.71}, {0, -1}};
        for (double[] d : dirs) {
            for (double k = 1.0; k >= 0.6; k -= 0.2) {   // come closer if the far spot is in the rock
                double ex = q.getX() + 0.5 + d[0] * dist * k, ez = q.getZ() + 0.5 + d[1] * dist * k, ey = ty + up * k;
                boolean clear = true;
                for (int n = 0; n <= 24 && clear; n++) {
                    double f = n / 24.0;
                    if (f > 0.85) break;   // the target's own block and its neighbours
                    BlockPos b = BlockPos.containing(ex + (q.getX() + 0.5 - ex) * f, ey + (ty - ey) * f, ez + (q.getZ() + 0.5 - ez) * f);
                    var bs = lv.getBlockState(b);
                    if (!bs.isAir() && (bs.isSolidRender() || !bs.getFluidState().isEmpty())) clear = false;
                }
                if (clear) return new double[]{ex, ey, ez};
            }
        }
        return null;
    }

    private static void tickStagePbTrees(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        if (t == 40) rfrAim(server, -60.5, 150, -1390.5, 0.5, 95, -1450.5);
        if (t == 360) server.execute(() -> {
            ServerLevel lv = server.overworld();
            var spruce = com.pryuan.mcslime.registry.McSlimeBlocks.CRIMSON_SPRUCE_LOG.get();
            var palm = com.pryuan.mcslime.registry.McSlimeBlocks.MAGMA_PALM_LOG.get();
            pbtSpruce = pbtTallest(lv, spruce, -20, -1420, 50, false);
            pbtPalm = pbtTallest(lv, palm, -20, -1420, 50, false);
            pbtSnow = pbtTallest(lv, spruce, 20, -1560, 80, true);
            if (pbtSpruce != null) pbtSapSpruce = pbtSap(lv, pbtSpruce, spruce);
            if (pbtPalm != null) pbtSapPalm = pbtSap(lv, pbtPalm, palm);
            McSlimeMod.LOGGER.info("[StageCapture] pb_trees spruce {} palm {} sap {} {}", pbtSpruce, pbtPalm, pbtSapSpruce, pbtSapPalm);
        });
        if (t < 400) return;
        int i = (t - 400) / PBT_STEP, local = (t - 400) % PBT_STEP;
        if (i >= PBT_NAMES.length) {
            if (local == 0) mc.stop();
            return;
        }
        if (local == 0) {
            switch (i) {
                case 0 -> rfrAim(server, -60.5, 150, -1390.5, 0.5, 95, -1450.5);
                case 1 -> evrAt(server, -40, -1380, 3, 0, -1450, 2);
                case 2 -> pbtLook(server, pbtSpruce, 1, 1, 12, 5, 7);
                case 3 -> pbtLook(server, pbtSpruce, 1, 0.4, 5, 4, 4);
                case 4 -> pbtLook(server, pbtPalm, 1, 1, 12, 4, 6);
                case 5 -> pbtLook(server, pbtPalm, -1, 0.6, 6, 7, 7);
                case 6 -> pbtSapLook(server, pbtSapSpruce);
                case 7 -> pbtSapLook(server, pbtSapPalm);
                case 8 -> pbtLook(server, pbtSnow, 1, 0.7, 13, 5, 7);
                default -> { }
            }
        }
        if (local == PBT_STEP - 20) grab(mc, "pb_trees_" + String.format("%02d", i + 1) + "_" + PBT_NAMES[i] + ".png");
    }

    // 地形 session：資源點照 SR2 的大小＋腳下方塊染色（MCSLIME_CAPTURE_STAGE=review_nodes_ground）。
    // 每個節點下面鋪一片 5×5 的島嶼地面（熔岩谷草／黏土／灰岩、粉雪崖雪／冰凍岩、星光白岩／粉草／金沙），
    // 三排：礦脈（各種礦）、間歇泉（各種內容）、蜂巢與其他礦；多機位：整排俯瞰、兩兩近拍、側面平視、正上方、斜角。
    private static final String[] NG_GROUND = {"ember_grass", "ember_clay_orange", "ember_ash_rock", "sr2_snow",
            "frozen_stone", "ss_white_rock", "starlight_pink_grass", "ss_golden_sand"};
    private static final String[] NG_MINERAL = {"RADIANT_ORE", "JELLYSTONE", "LAVA_DUST", "PERFECT_SNOWFLAKE",
            "BLACK_INDIGONIUM", "STRANGE_DIAMOND", "TIN_PETAL", "SILKY_SAND"};
    private static final String[] NG_GEYSER = {"LAVA_DUST", "PRIMORDY_OIL", "SILKY_SAND", "PERFECT_SNOWFLAKE",
            "DEEP_BRINE", "DREAM_BUBBLE", "AQUA_GLASS", "DEEP_BRINE"};
    private static final String[] NG_ROW3 = {"SLIME_FOSSIL", "DRIFT_CRYSTAL", "AQUA_GLASS", "UNSET", "WILD_HONEY", "ROYAL_JELLY", "WILD_HONEY", "WILD_HONEY"};

    // 材質 session：每種礦一張 3/4 近拍（MCSLIME_CAPTURE_STAGE=review_nodes_ores），給「SR2 原模型｜方塊版｜遊戲內」並排圖用。
    // 礦脈一排放在星光白岩上（淺灰，礦的顏色看得清楚），相機在每個礦的東南方往西北斜看。
    private static final String[] NO_ORES = {"RADIANT_ORE", "JELLYSTONE", "STRANGE_DIAMOND", "BLACK_INDIGONIUM", "TIN_PETAL",
            "SLIME_FOSSIL", "LAVA_DUST", "SILKY_SAND", "AQUA_GLASS", "DRIFT_CRYSTAL", "PERFECT_SNOWFLAKE"};

    // 材質 session：間歇泉（每種資源）、蜂巢（木架＋吊在橡木葉下）照 SR2 大小的實機截圖（MCSLIME_CAPTURE_STAGE=review_nodes_others）。
    // 每個節點旁邊放一個礦脈當比例尺；充能狀態。最後兩張是遠一點的整排。
    private static final String[][] NO_OTHERS = {
            {"GEYSER", "DEEP_BRINE"}, {"GEYSER", "PRIMORDY_OIL"}, {"GEYSER", "AQUA_GLASS"}, {"GEYSER", "SILKY_SAND"},
            {"GEYSER", "LAVA_DUST"}, {"GEYSER", "DREAM_BUBBLE"}, {"GEYSER", "PERFECT_SNOWFLAKE"},
            {"HIVE", "WILD_HONEY"}, {"HIVE", "BUZZ_WAX"}, {"HIVE", "ROYAL_JELLY"}, {"HIVE", "MAGMA_COMB"}, {"HIVE_STAND", "WILD_HONEY"}};

    private static void tickStageNodesOthers(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                var R = com.pryuan.mcslime.block.ResourceNodeBlock.RESOURCE;
                var C = com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED;
                var H = com.pryuan.mcslime.block.ResourceNodeBlock.HALF;
                var HG = com.pryuan.mcslime.block.ResourceNodeBlock.HANGING;
                var N = com.pryuan.mcslime.block.ResourceNodeBlock.NodeResource.class;
                var geyser = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_GEYSER.get().defaultBlockState();
                var hive = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_HIVE.get().defaultBlockState();
                var mineral = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_MINERAL.get().defaultBlockState();
                var ground = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id("ss_white_rock")).defaultBlockState();
                var leaves = net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
                var log = net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState();
                for (int i = 0; i < NO_OTHERS.length; i++) {
                    int x0 = -30 + i * 7;
                    for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 4; dz++) {
                        lv.setBlock(new BlockPos(x0 + dx, g - 1, dz), ground, 3);
                    }
                    var res = Enum.valueOf(N, NO_OTHERS[i][1]);
                    String kind = NO_OTHERS[i][0];
                    if (kind.equals("GEYSER")) {
                        ngPlace(lv, new BlockPos(x0, g, 0), geyser.setValue(R, res).setValue(C, true));
                    } else if (kind.equals("HIVE_STAND")) {
                        ngPlace(lv, new BlockPos(x0, g, 0), hive.setValue(R, res).setValue(C, true));
                    } else {
                        // 吊在樹下：3 格高的樹幹＋上面一片葉子，蜂巢吊在葉子底下（主格緊貼葉子，副格在下面）
                        for (int y = 0; y < 4; y++) lv.setBlock(new BlockPos(x0 - 2, g + y, -1), log, 3);   // 樹幹在蜂巢後面（相機在 +x、+z）
                        for (int dx = -2; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) lv.setBlock(new BlockPos(x0 + dx, g + 4, dz), leaves, 3);
                        var st = hive.setValue(R, res).setValue(C, true).setValue(HG, true);
                        lv.setBlock(new BlockPos(x0, g + 3, 0), st.setValue(H, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 3);
                        lv.setBlock(new BlockPos(x0, g + 2, 0), st.setValue(H, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
                    }
                    ngPlace(lv, new BlockPos(x0 - 3, g, 3), mineral.setValue(R, Enum.valueOf(N, "RADIANT_ORE")).setValue(C, true));
                }
            });
        }
        for (int i = 0; i < NO_OTHERS.length; i++) {
            int at = 60 + i * 24;
            double cx = -30 + i * 7 + 0.5;
            boolean hiveShot = NO_OTHERS[i][0].startsWith("HIVE");
            if (t == at) {
                setCamera(server, cx + 3.6, gy + (hiveShot ? 0.6 : 0.4), 0.5 + 3.6, 135.0F, hiveShot ? 8.0F : 18.0F);
            } else if (t == at + 20) {
                grab(mc, String.format("nodes_other_%02d_%s_%s.png", i + 1, NO_OTHERS[i][0].toLowerCase(), NO_OTHERS[i][1].toLowerCase()));
            }
        }
        int end = 60 + NO_OTHERS.length * 24;
        if (t == end) {
            setCamera(server, -14.0, gy + 2.5, 9.0, 160.0F, 15.0F);
        } else if (t == end + 20) {
            grab(mc, "nodes_other_row.png");
            mc.stop();
        }
    }

    // 材質 session：陽光樹液（貼在紅樹樹幹側面，三面各一個，西面那個是還沒長出樹液的空琥珀團）與 SR2 四種蜂巢顏色（吊在葉子下）。
    // MCSLIME_CAPTURE_STAGE=review_nodes_sap
    private static final String[] SAP_HIVES = {"WILD_HONEY", "BUZZ_WAX", "ROYAL_JELLY", "MAGMA_COMB"};

    private static void tickStageNodesSap(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                var R = com.pryuan.mcslime.block.ResourceNodeBlock.RESOURCE;
                var C = com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED;
                var H = com.pryuan.mcslime.block.ResourceNodeBlock.HALF;
                var HG = com.pryuan.mcslime.block.ResourceNodeBlock.HANGING;
                var F = com.pryuan.mcslime.block.SunSapNodeBlock.FACING;
                var N = com.pryuan.mcslime.block.ResourceNodeBlock.NodeResource.class;
                var sap = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_SUN_SAP.get().defaultBlockState();
                var hive = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_HIVE.get().defaultBlockState();
                var ground = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id("ss_white_rock")).defaultBlockState();
                var log = com.pryuan.mcslime.registry.McSlimeBlocks.REDWOOD_LOG.get().defaultBlockState();
                var leaves = net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
                for (int dx = -4; dx <= 20; dx++) for (int dz = -4; dz <= 6; dz++) lv.setBlock(new BlockPos(dx, g - 1, dz), ground, 3);
                for (int y = 0; y < 6; y++) lv.setBlock(new BlockPos(0, g + y, 0), log, 3);
                var D = net.minecraft.core.Direction.class;
                lv.setBlock(new BlockPos(0, g + 1, 1), sap.setValue(F, Enum.valueOf(D, "SOUTH")).setValue(C, true), 3);
                lv.setBlock(new BlockPos(1, g + 2, 0), sap.setValue(F, Enum.valueOf(D, "EAST")).setValue(C, true), 3);
                lv.setBlock(new BlockPos(-1, g + 1, 0), sap.setValue(F, Enum.valueOf(D, "WEST")).setValue(C, false), 3);
                for (int i = 0; i < SAP_HIVES.length; i++) {
                    int x0 = 8 + i * 3;
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) lv.setBlock(new BlockPos(x0 + dx, g + 4, dz), leaves, 3);
                    var st = hive.setValue(R, Enum.valueOf(N, SAP_HIVES[i])).setValue(C, true).setValue(HG, true);
                    lv.setBlock(new BlockPos(x0, g + 3, 0), st.setValue(H, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 3);
                    lv.setBlock(new BlockPos(x0, g + 2, 0), st.setValue(H, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
                }
            });
        }
        // 0：樹液三／四側面；1：從西南看（含空的琥珀團）；2：樹液特寫；3：四種蜂巢並排；4–7：每種蜂巢特寫
        double[][] cams = {{2.9, gy + 2.0, 3.1, 135, 12}, {-2.4, gy + 1.9, 2.9, -135, 12}, {1.9, gy + 1.9, 2.6, 150, 18},
                {12.5, gy + 2.6, 7.0, 180, 4}};
        String[] names = {"sap_three_quarter", "sap_southwest", "sap_close", "hives_row"};
        int n = cams.length + SAP_HIVES.length;
        for (int i = 0; i < n; i++) {
            int at = 60 + i * 24;
            if (t == at) {
                if (i < cams.length) {
                    double[] c = cams[i];
                    setCamera(server, c[0], c[1], c[2], (float) c[3], (float) c[4]);
                } else {
                    double hx = 8 + (i - cams.length) * 3 + 0.5;
                    setCamera(server, hx + 2.0, gy + 1.5, 2.5, 140.0F, -12.0F);   // 從斜下方往上看（上面是葉子）
                }
            } else if (t == at + 20) {
                String nm = i < cams.length ? names[i] : "hive_" + SAP_HIVES[i - cams.length].toLowerCase();
                grab(mc, String.format("nodes_sap_%02d_%s.png", i + 1, nm));
            }
        }
        if (t == 60 + n * 24) mc.stop();
    }

    private static void tickStageNodesOres(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                var R = com.pryuan.mcslime.block.ResourceNodeBlock.RESOURCE;
                var C = com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED;
                var N = com.pryuan.mcslime.block.ResourceNodeBlock.NodeResource.class;
                var mineral = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_MINERAL.get().defaultBlockState();
                var ground = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id("ss_white_rock")).defaultBlockState();
                for (int i = 0; i < NO_ORES.length; i++) {
                    int x0 = -20 + i * 4;
                    for (int dx = -2; dx <= 1; dx++) for (int dz = -2; dz <= 3; dz++) {
                        lv.setBlock(new BlockPos(x0 + dx, g - 1, dz), ground, 3);
                    }
                    ngPlace(lv, new BlockPos(x0, g, 0), mineral.setValue(R, Enum.valueOf(N, NO_ORES[i])).setValue(C, true));
                }
            });
        }
        for (int i = 0; i < NO_ORES.length; i++) {
            int at = 60 + i * 24;
            double cx = -20 + i * 4 + 0.5;
            if (t == at) {
                setCamera(server, cx + 2.4, gy + 0.2, 0.5 + 2.4, 135.0F, 20.0F);   // 相機高度是腳底（眼睛 +1.62）
            } else if (t == at + 20) {
                grab(mc, String.format("nodes_ore_%02d_%s.png", i + 1, NO_ORES[i].toLowerCase()));
            }
        }
        if (t == 60 + NO_ORES.length * 24 + 4) {
            mc.stop();
        }
    }

    private static void ngPlace(net.minecraft.server.level.ServerLevel lv, BlockPos p, net.minecraft.world.level.block.state.BlockState st) {
        var H = com.pryuan.mcslime.block.ResourceNodeBlock.HALF;
        lv.setBlock(p, st.setValue(H, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 3);
        lv.setBlock(p.above(), st.setValue(H, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
    }

    // 地形 session：巨型睡蓮葉（MCSLIME_CAPTURE_STAGE=review_lilypads）。
    // 一片 21×13 的水池，四周鋪星光粉草：前排 4 片 2×2 大葉（轉 0/90/180/270 度），後面散放小葉，
    // 右邊放一片原版睡蓮葉對照。機位：斜看、正上方、貼水面平視、大葉近拍。
    private static void tickStageLilypads(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                var grass = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id("starlight_pink_grass")).defaultBlockState();
                var water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState();
                var sand = net.minecraft.world.level.block.Blocks.SAND.defaultBlockState();
                for (int x = -13; x <= 13; x++) for (int z = -7; z <= 9; z++) {
                    boolean pool = x >= -10 && x <= 10 && z >= -4 && z <= 8;
                    lv.setBlock(new BlockPos(x, g - 1, z), pool ? water : grass, 3);
                    lv.setBlock(new BlockPos(x, g - 2, z), pool ? water : grass, 3);
                    lv.setBlock(new BlockPos(x, g - 3, z), sand, 3);
                }
                var big = com.pryuan.mcslime.registry.McSlimeBlocks.GIANT_LILYPAD_BIG.get().defaultBlockState();
                var C = com.pryuan.mcslime.block.GiantLilypadBigBlock.CORNER;
                var Rt = com.pryuan.mcslime.block.GiantLilypadBigBlock.ROT;
                for (int r = 0; r < 4; r++) {
                    int x0 = -9 + r * 5;
                    for (int c = 0; c < 4; c++) {
                        lv.setBlock(new BlockPos(x0 + (c & 1), g, 4 + (c >> 1)), big.setValue(C, c).setValue(Rt, r), 2);
                    }
                }
                var small = com.pryuan.mcslime.registry.McSlimeBlocks.GIANT_LILYPAD.get().defaultBlockState();
                int[][] spots = {{-9, -3}, {-7, -2}, {-5, -3}, {-3, -1}, {-1, -3}, {1, -2}, {3, -3}, {5, -1}, {7, -3},
                        {-8, 0}, {-6, 1}, {-4, 0}, {-2, 1}, {0, 0}, {2, 1}, {4, 0}, {6, 1}, {8, 0}, {9, 2}};
                for (int[] sp : spots) lv.setBlock(new BlockPos(sp[0], g, sp[1]), small, 2);
                lv.setBlock(new BlockPos(9, g, -2), net.minecraft.world.level.block.Blocks.LILY_PAD.defaultBlockState(), 2);
            });
            setCamera(server, 0.5, gy + 7.0, 15.0, 180.0F, 32.0F);
        } else if (t == 70) {
            grab(mc, "lilypads_01_overview.png");
            setCamera(server, 0.5, gy + 15.0, 2.5, 180.0F, 89.0F);
        } else if (t == 94) {
            grab(mc, "lilypads_02_top_down.png");
            setCamera(server, 0.5, gy + 0.35, 12.0, 180.0F, 4.0F);
        } else if (t == 118) {
            grab(mc, "lilypads_03_water_eye.png");
            setCamera(server, -6.0, gy + 4.0, 9.5, 180.0F, 40.0F);
        } else if (t == 142) {
            grab(mc, "lilypads_04_big_close.png");
            setCamera(server, 4.0, gy + 3.2, 3.5, 200.0F, 45.0F);
        } else if (t == 166) {
            grab(mc, "lilypads_05_small_close.png");
            mc.stop();
        }
    }

    // 材質 session：迷宮水道的漩渦圓飾（MCSLIME_CAPTURE_STAGE=review_swirl_medallion）。一面 13 寬 × 6 高的牆
    // （西半淡色磚、東半暮色磚），南面兩排圓飾；東邊一根柱子西面和南面各掛一個看側面。正面、斜側、從下往上各一張。
    private static void tickStageSwirlMedallion(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                var FACING = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
                for (int x = -12; x <= 12; x++) for (int z = -8; z <= 10; z++) for (int y = g; y <= g + 10; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                for (int x = -12; x <= 12; x++) for (int z = -8; z <= 10; z++) lv.setBlock(new BlockPos(x, g - 1, z), b.apply("labyrinth_stone_brick"), 2);
                for (int x = -6; x <= 6; x++) for (int y = 0; y < 6; y++) {
                    lv.setBlock(new BlockPos(x, g + y, -2), b.apply(x < 0 ? "labyrinth_pale_brick" : "labyrinth_dusk_brick"), 2);
                }
                var med = b.apply("labyrinth_swirl_medallion");
                for (int x : new int[]{-5, -1, 3}) lv.setBlock(new BlockPos(x, g + 3, -1), med.setValue(FACING, net.minecraft.core.Direction.SOUTH), 2);
                for (int x : new int[]{-3, 1, 5}) lv.setBlock(new BlockPos(x, g + 1, -1), med.setValue(FACING, net.minecraft.core.Direction.SOUTH), 2);
                for (int y = 0; y < 6; y++) lv.setBlock(new BlockPos(9, g + y, 0), b.apply("labyrinth_dark_brick"), 2);
                lv.setBlock(new BlockPos(8, g + 3, 0), med.setValue(FACING, net.minecraft.core.Direction.WEST), 2);
                lv.setBlock(new BlockPos(9, g + 2, 1), med.setValue(FACING, net.minecraft.core.Direction.SOUTH), 2);
            });
        }
        if (t == 40) setCamera(server, 0.5, gy + 1.0, 7.5, 180.0F, 4.0F);
        if (t == 90) grab(mc, "sm_1_front.png");
        if (t == 100) setCamera(server, 2.0, gy + 1.6, 2.2, 215.0F, 12.0F);
        if (t == 150) grab(mc, "sm_2_close.png");
        if (t == 160) setCamera(server, 5.5, gy + 1.2, 4.0, 135.0F, 6.0F);
        if (t == 210) grab(mc, "sm_3_angle.png");
        if (t == 220) setCamera(server, -2.5, gy + 0.0, 1.2, 170.0F, -40.0F);
        if (t == 270) grab(mc, "sm_4_below.png");
        if (t == 310) mc.stop();
    }

    // 材質 session：灰色迷宮 L3 新方塊（MCSLIME_CAPTURE_STAGE=review_labyrinth_l3），每個都和原版骨架並排。
    // 後排：四種磚（2×3 牆＋階梯、半磚、牆）右邊接原版骨架（stone／tuff／end_stone／quartz bricks）。
    // 中排：夢境草地與毛球樹（紫藤垂在樹冠下）對照原版草地與橡木葉；2×2 管線（直管、銅環、彎頭轉上去）
    // 架高兩格看得到底面，旁邊是原版銅塊與鐵塊；溫室玻璃、展示櫃、盆栽岩漿植物對照原版玻璃與花盆。
    // 右邊水池：3×3 大蓮葉、原版睡蓮葉；池底珊瑚、扇珊瑚、海葵對照原版管珊瑚。機位含仰角與水下。
    private static void tickStageLabyrinthL3(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(id.contains(":")
                                ? net.minecraft.resources.Identifier.parse(id) : com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                for (int x = -18; x <= 20; x++) for (int z = -10; z <= 9; z++) for (int y = g; y <= g + 8; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                java.util.function.BiConsumer<BlockPos, net.minecraft.world.level.block.state.BlockState> put = (p, st) -> lv.setBlock(p, st, 2);
                // bricks: ours then the vanilla skeleton, each 2 wide × 3 tall; derivatives in front
                String[][] sets = {{"wine", "stone_brick"}, {"indigo", "tuff_brick"}, {"cream", "end_stone_brick"}, {"lilac", "quartz_brick"}};
                for (int i = 0; i < 4; i++) {
                    int x0 = -15 + i * 8;
                    String ours = "labyrinth_" + sets[i][0] + "_brick";
                    String van = "minecraft:" + sets[i][1] + "s";
                    for (int dx = 0; dx < 2; dx++) for (int dy = 0; dy < 3; dy++) {
                        put.accept(new BlockPos(x0 + dx, g + dy, -8), b.apply(ours));
                        put.accept(new BlockPos(x0 + 2 + dx, g + dy, -8), b.apply(van));
                    }
                    var stairs = b.apply(ours + "_stairs").setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.NORTH);
                    put.accept(new BlockPos(x0, g, -7), stairs);
                    put.accept(new BlockPos(x0 + 1, g, -6), b.apply(ours + "_slab"));
                    String vs = sets[i][1].equals("quartz_brick") ? "minecraft:quartz_stairs" : "minecraft:" + sets[i][1] + "_stairs";
                    put.accept(new BlockPos(x0 + 2, g, -7), b.apply(vs).setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.NORTH));
                    put.accept(new BlockPos(x0 + 3, g, -6), b.apply(sets[i][1].equals("quartz_brick") ? "minecraft:quartz_slab" : "minecraft:" + sets[i][1] + "_slab"));
                    put.accept(new BlockPos(x0, g, -4), b.apply(ours + "_wall"));
                    put.accept(new BlockPos(x0 + 1, g, -4), b.apply(ours + "_wall"));
                    put.accept(new BlockPos(x0 + 1, g + 1, -4), b.apply(ours + "_wall"));
                }
                for (int i = 0; i < 4; i++) {
                    int x0 = -15 + i * 8;
                    for (BlockPos p : new BlockPos[] {new BlockPos(x0, g, -4), new BlockPos(x0 + 1, g, -4), new BlockPos(x0 + 1, g + 1, -4)}) {
                        lv.setBlock(p, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(lv.getBlockState(p), lv, p), 2);
                    }
                }
                // dream ground and a puff-ball tree; vanilla grass and oak leaves beside it
                for (int x = -16; x <= -10; x++) for (int z = -1; z <= 6; z++) put.accept(new BlockPos(x, g - 1, z), b.apply("dream_grass_block"));
                int[][] tufts = {{-16, 0}, {-15, 3}, {-14, 5}, {-13, 1}, {-11, 4}, {-10, 0}, {-10, 6}, {-16, 6}, {-12, 2}};
                for (int[] tp : tufts) put.accept(new BlockPos(tp[0], g, tp[1]), b.apply("dream_tuft"));
                for (int y = 0; y < 3; y++) put.accept(new BlockPos(-13, g + y, 3), b.apply("minecraft:dark_oak_log"));
                for (int x = -15; x <= -11; x++) for (int z = 1; z <= 5; z++) for (int y = 3; y <= 4; y++) {
                    boolean corner = (x == -15 || x == -11) && (z == 1 || z == 5);
                    if (!corner && !(y == 4 && (x == -15 || x == -11 || z == 1 || z == 5))) put.accept(new BlockPos(x, g + y, z), b.apply("dream_canopy"));
                }
                var wis = b.apply("dream_wisteria");
                var TOP = com.pryuan.mcslime.block.GlowVineBlock.TOP;
                int[][] hang = {{-15, 2, 2}, {-11, 4, 2}, {-14, 5, 2}, {-12, 1, 2}};   // worldgen strands are always TOP + tail
                for (int[] hp : hang) {
                    put.accept(new BlockPos(hp[0], g + 2, hp[1]), wis.setValue(TOP, true));
                    for (int k = 1; k < hp[2]; k++) put.accept(new BlockPos(hp[0], g + 2 - k, hp[1]), wis);
                }
                for (int x = -9; x <= -8; x++) for (int z = -1; z <= 6; z++) put.accept(new BlockPos(x, g - 1, z), b.apply("minecraft:grass_block"));
                put.accept(new BlockPos(-9, g, 1), b.apply("minecraft:short_grass"));
                put.accept(new BlockPos(-8, g, 4), b.apply("minecraft:short_grass"));
                put.accept(new BlockPos(-9, g, 3), b.apply("minecraft:oak_leaves").setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
                // pipes, lifted two blocks: along x into the bend, then up
                var pipe = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_PIPE.get();
                var ring = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_PIPE_RING.get();
                var bend = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_PIPE_BEND.get();
                int py = g + 2;
                for (int x = -6; x <= -1; x++) {
                    var blk = x == -3 ? ring : pipe;
                    for (int dy = 0; dy < 2; dy++) for (int dz = 0; dz < 2; dz++) {
                        put.accept(new BlockPos(x, py + dy, 2 + dz), com.pryuan.mcslime.block.LabyrinthPipeBlock.state(blk, net.minecraft.core.Direction.Axis.X, dy, dz));
                    }
                }
                for (int dx = 0; dx < 2; dx++) for (int dy = 0; dy < 2; dy++) for (int dz = 0; dz < 2; dz++) {
                    put.accept(new BlockPos(dx, py + dy, 2 + dz), com.pryuan.mcslime.block.LabyrinthPipeBendBlock.state(bend, dx, dy, dz));
                }
                for (int y = py + 2; y <= py + 5; y++) {
                    var blk = y == py + 4 ? ring : pipe;
                    for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                        put.accept(new BlockPos(dx, y, 2 + dz), com.pryuan.mcslime.block.LabyrinthPipeBlock.state(blk, net.minecraft.core.Direction.Axis.Y, dx, dz));
                    }
                }
                put.accept(new BlockPos(3, g, 5), b.apply("minecraft:copper_block"));
                put.accept(new BlockPos(4, g, 5), b.apply("minecraft:iron_block"));
                // terrarium and pot beside vanilla glass and a potted cactus
                for (int x = 5; x <= 6; x++) for (int y = 0; y < 2; y++) put.accept(new BlockPos(x, g + y, 0), b.apply("terrarium_glass"));
                put.accept(new BlockPos(7, g, 0), b.apply("minecraft:glass"));
                put.accept(new BlockPos(7, g + 1, 0), b.apply("minecraft:glass"));
                put.accept(new BlockPos(5, g, 2), b.apply("terrarium_display"));
                put.accept(new BlockPos(7, g, 2), b.apply("potted_lava_plant"));
                put.accept(new BlockPos(8, g, 2), b.apply("minecraft:potted_cactus"));
                // the pool: 3 deep, coral on the floor, the 3×3 pad and a vanilla lily pad on top
                for (int x = 11; x <= 18; x++) for (int z = -2; z <= 6; z++) {
                    boolean in = x >= 12 && x <= 17 && z >= -1 && z <= 5;
                    for (int y = 1; y <= 3; y++) put.accept(new BlockPos(x, g - y, z), in ? b.apply("minecraft:water") : b.apply("labyrinth_indigo_brick"));
                    put.accept(new BlockPos(x, g - 4, z), b.apply("labyrinth_indigo_brick"));
                }
                // magenta coral floor (kept by the user); coral and anemone in three small clumps (no vanilla coral in the pool)
                for (int x = 12; x <= 17; x++) for (int z = -1; z <= 1; z++) put.accept(new BlockPos(x, g - 4, z), b.apply("labyrinth_coral_block"));
                var WL = com.pryuan.mcslime.block.LabyrinthCoralBlock.WATERLOGGED;
                put.accept(new BlockPos(12, g - 3, -1), b.apply("labyrinth_coral").setValue(WL, true));
                put.accept(new BlockPos(13, g - 3, -1), b.apply("labyrinth_coral_fan").setValue(WL, true));
                put.accept(new BlockPos(12, g - 3, 0), b.apply("labyrinth_anemone").setValue(WL, true));
                put.accept(new BlockPos(17, g - 3, 0), b.apply("labyrinth_anemone").setValue(WL, true));
                put.accept(new BlockPos(17, g - 3, 1), b.apply("labyrinth_coral").setValue(WL, true));
                put.accept(new BlockPos(14, g - 3, 2), b.apply("labyrinth_coral").setValue(WL, true));
                put.accept(new BlockPos(15, g - 3, 2), b.apply("labyrinth_anemone").setValue(WL, true));
                put.accept(new BlockPos(14, g - 3, 3), b.apply("labyrinth_coral_fan").setValue(WL, true));
                com.pryuan.mcslime.block.GiantLilyPadBlock.place(lv, new BlockPos(13, g, 2), com.pryuan.mcslime.registry.McSlimeBlocks.GIANT_LILY_PAD.get(), 2);
                put.accept(new BlockPos(17, g, 4), b.apply("minecraft:lily_pad"));
                // shoot the pool in the waterways biome so the water has its teal colour and fog
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                        "fillbiome 10 " + (g - 6) + " -3 19 " + (g + 6) + " 7 mcslime:labyrinth_waterworks");
            });
            setCamera(server, 1.5, gy + 12.0, 19.0, 180.0F, 34.0F);
        } else if (t == 80) {
            setCamera(server, -9.0, gy + 1.0, 1.0, 180.0F, 12.0F);
        } else if (t == 104) {
            grab(mc, "l3_02_bricks_wine_indigo.png");
            setCamera(server, 7.0, gy + 1.0, 1.0, 180.0F, 12.0F);
        } else if (t == 128) {
            grab(mc, "l3_03_bricks_cream_lilac.png");
            setCamera(server, -12.0, gy + 2.0, 12.0, 180.0F, 14.0F);
        } else if (t == 152) {
            grab(mc, "l3_04_dream.png");
            setCamera(server, -13.0, gy - 0.3, 6.8, 180.0F, -38.0F);
        } else if (t == 176) {
            grab(mc, "l3_05_dream_under_canopy.png");
            setCamera(server, -1.0, gy + 3.0, 12.5, 200.0F, 8.0F);
        } else if (t == 200) {
            grab(mc, "l3_06_pipes.png");
            setCamera(server, -4.0, gy - 0.6, 6.5, 150.0F, -30.0F);
        } else if (t == 224) {
            grab(mc, "l3_07_pipes_from_below.png");
            setCamera(server, 6.5, gy + 0.4, 5.5, 180.0F, 18.0F);
        } else if (t == 248) {
            grab(mc, "l3_08_terrarium_pot.png");
            setCamera(server, 14.5, gy + 6.0, 10.0, 180.0F, 48.0F);
        } else if (t == 272) {
            grab(mc, "l3_09_pool_top.png");
            setCamera(server, 14.5, gy - 3.0, 5.5, 180.0F, 12.0F);
        } else if (t == 296) {
            grab(mc, "l3_10_pool_underwater.png");
            setCamera(server, 19.5, gy + 1.5, 7.5, 135.0F, 40.0F);     // from the pool's edge, looking down at an angle
        } else if (t == 320) {
            grab(mc, "l3_11_pool_edge.png");
            setCamera(server, 1.5, gy + 12.0, 19.0, 180.0F, 34.0F);     // overview again: the first one races the chunk rebuild
        } else if (t == 354) {
            grab(mc, "l3_01_overview.png");
            mc.stop();
        }
    }

    // 材質 session：迷宮水道的垂掛海帶（MCSLIME_CAPTURE_STAGE=review_hanging_kelp）。一面 15 寬 × 7 高的暮色磚牆，
    // 頂上一排往外凸一格的暗磚簷，簷下垂著長短不一（1～3 格）的海帶；旁邊一座 3 寬的拱門，門楣下也垂幾串（像 SR2 7:48:13）。
    // 正面、斜側、從下往上各一張。
    private static void tickStageHangingKelp(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                for (int x = -14; x <= 14; x++) for (int z = -8; z <= 10; z++) for (int y = g; y <= g + 10; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                for (int x = -14; x <= 14; x++) for (int z = -8; z <= 10; z++) lv.setBlock(new BlockPos(x, g - 1, z), b.apply("labyrinth_stone_brick"), 2);
                for (int x = -7; x <= 7; x++) for (int y = 0; y < 7; y++) lv.setBlock(new BlockPos(x, g + y, -2), b.apply("labyrinth_dusk_brick"), 2);
                for (int x = -7; x <= 7; x++) lv.setBlock(new BlockPos(x, g + 6, -1), b.apply("labyrinth_dark_brick"), 2);   // the ledge
                var kelp = b.apply("labyrinth_hanging_kelp");
                var tip = com.pryuan.mcslime.block.LabyrinthHangingKelpBlock.TIP;
                int[] len = {2, 3, 1, 2, 3, 1, 2, 2, 3, 1, 2, 1, 3, 2, 1};
                for (int x = -7; x <= 7; x++) {
                    int n = len[x + 7];
                    for (int k = 1; k <= n; k++) lv.setBlock(new BlockPos(x, g + 6 - k, -1), kelp.setValue(tip, k == n), 2);
                }
                // an arch east of the wall: two 1-wide piers, a 3-wide lintel at y 5, kelp under the lintel
                for (int y = 0; y < 6; y++) {
                    lv.setBlock(new BlockPos(9, g + y, 1), b.apply("labyrinth_dark_brick"), 2);
                    lv.setBlock(new BlockPos(13, g + y, 1), b.apply("labyrinth_dark_brick"), 2);
                }
                for (int x = 9; x <= 13; x++) lv.setBlock(new BlockPos(x, g + 5, 1), b.apply("labyrinth_dark_brick"), 2);
                for (int x = 10; x <= 12; x++) {
                    int n = x == 11 ? 1 : 2;
                    for (int k = 1; k <= n; k++) lv.setBlock(new BlockPos(x, g + 5 - k, 1), kelp.setValue(tip, k == n), 2);
                }
            });
        }
        if (t == 40) setCamera(server, 1.5, gy + 2.0, 9.5, 180.0F, 2.0F);
        if (t == 90) grab(mc, "hk_1_front.png");
        if (t == 100) setCamera(server, 6.5, gy + 1.5, 4.5, 130.0F, -12.0F);
        if (t == 150) grab(mc, "hk_2_angle.png");
        if (t == 160) setCamera(server, -1.5, gy + 0.0, 2.0, 170.0F, -45.0F);
        if (t == 210) grab(mc, "hk_3_below.png");
        if (t == 220) setCamera(server, 11.0, gy + 1.0, 6.0, 180.0F, -8.0F);
        if (t == 270) grab(mc, "hk_4_arch.png");
        if (t == 310) mc.stop();
    }

    // 材質 session：L3 的大面牆與地面（MCSLIME_CAPTURE_STAGE=review_labyrinth_l3_walls），看平鋪重複感與變體貼圖。
    // 四種磚各一面 5 寬 × 4 高的牆；夢境草地 7×7、兩格高（看得到側面）；珊瑚塊 3×3 牆；水池上的 3×3 大蓮葉。
    private static void tickStageLabyrinthL3Walls(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(id.contains(":")
                                ? net.minecraft.resources.Identifier.parse(id) : com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                for (int x = -18; x <= 14; x++) for (int z = -10; z <= 12; z++) for (int y = g; y <= g + 8; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                String[] bricks = {"wine", "indigo", "cream", "lilac"};
                for (int i = 0; i < 4; i++) {
                    int x0 = -14 + i * 7;
                    for (int dx = 0; dx < 5; dx++) for (int dy = 0; dy < 4; dy++) {
                        lv.setBlock(new BlockPos(x0 + dx, g + dy, -6), b.apply("labyrinth_" + bricks[i] + "_brick"), 2);
                    }
                }
                for (int x = -14; x <= -8; x++) for (int z = 4; z <= 10; z++) for (int y = 0; y < 2; y++) {
                    lv.setBlock(new BlockPos(x, g + y, z), b.apply(y == 1 ? "dream_grass_block" : "minecraft:dirt"), 2);
                }
                for (int x = -5; x <= -3; x++) for (int y = 0; y < 3; y++) lv.setBlock(new BlockPos(x, g + y, 8), b.apply("labyrinth_coral_block"), 2);
                for (int x = 0; x <= 4; x++) for (int z = 4; z <= 8; z++) {
                    lv.setBlock(new BlockPos(x, g - 1, z), b.apply("minecraft:water"), 2);
                    lv.setBlock(new BlockPos(x, g - 2, z), b.apply("labyrinth_indigo_brick"), 2);
                }
                com.pryuan.mcslime.block.GiantLilyPadBlock.place(lv, new BlockPos(1, g, 5), com.pryuan.mcslime.registry.McSlimeBlocks.GIANT_LILY_PAD.get(), 2);
            });
            setCamera(server, -8.5, gy + 2.0, 1.5, 180.0F, 4.0F);
        } else if (t == 110) {
            grab(mc, "l3w_01_walls_wine_indigo.png");
            setCamera(server, 5.5, gy + 2.0, 1.5, 180.0F, 4.0F);
        } else if (t == 134) {
            grab(mc, "l3w_02_walls_cream_lilac.png");
            setCamera(server, -5.0, gy + 5.0, 14.5, 180.0F, 30.0F);
        } else if (t == 158) {
            grab(mc, "l3w_03_ground.png");
            setCamera(server, -11.0, gy + 7.0, 7.5, 180.0F, 89.0F);
        } else if (t == 182) {
            grab(mc, "l3w_04_grass_top.png");
            setCamera(server, -8.5, gy + 2.0, 1.5, 180.0F, 4.0F);     // first wall shot again: the first one can race the chunk rebuild
        } else if (t == 210) {
            grab(mc, "l3w_01_walls_wine_indigo.png");
            mc.stop();
        }
    }

    // 材質 session：迷宮層孔菌（MCSLIME_CAPTURE_STAGE=review_shelf_fungus）。一面 15 寬 × 6 高的暗磚牆（東半是暮色磚），
    // 南面高高低低掛九叢紫色層孔菌，前面一道矮台階也掛幾叢在側面（像影片裡長在岩台邊）。白天一張；夜裡加屋頂
    // 和三面牆擋掉天光拍兩張；拆掉屋頂再從下方拍一張白天。
    private static void tickStageShelfFungus(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                var FACING = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
                var S = net.minecraft.core.Direction.SOUTH;
                for (int x = -12; x <= 12; x++) for (int z = -8; z <= 10; z++) for (int y = g; y <= g + 10; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                for (int x = -12; x <= 12; x++) for (int z = -8; z <= 10; z++) lv.setBlock(new BlockPos(x, g - 1, z), b.apply("labyrinth_stone_brick"), 2);
                for (int x = -7; x <= 7; x++) for (int y = 0; y < 6; y++) {
                    lv.setBlock(new BlockPos(x, g + y, -2), b.apply(x < 1 ? "labyrinth_dark_brick" : "labyrinth_dusk_brick"), 2);
                }
                for (int x = -7; x <= 7; x++) lv.setBlock(new BlockPos(x, g, -1), b.apply("labyrinth_dark_brick"), 2);
                var f = b.apply("labyrinth_shelf_fungus");
                int[][] wall = {{-6, 2}, {-5, 4}, {-3, 1}, {-2, 3}, {0, 5}, {1, 2}, {3, 4}, {4, 1}, {6, 3}};
                for (int[] q : wall) lv.setBlock(new BlockPos(q[0], g + q[1], -1), f.setValue(FACING, S), 2);
                for (int x : new int[]{-4, -1, 2, 5}) lv.setBlock(new BlockPos(x, g, 0), f.setValue(FACING, S), 2);
            });
        }
        if (t == 40) setCamera(server, 0.5, gy + 3.0, 8.5, 180.0F, 6.0F);
        if (t == 90) grab(mc, "sf_1_day.png");
        if (t == 100) {
            setTime(server, 18000);
            server.execute(() -> {   // a roof and side walls so only the fungus glow lights the wall at night
                var lv = server.overworld();
                var roof = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id("labyrinth_dark_brick")).defaultBlockState();
                for (int x = -12; x <= 12; x++) for (int z = -3; z <= 12; z++) lv.setBlock(new BlockPos(x, groundY + 7, z), roof, 2);
                for (int x = -12; x <= 12; x++) for (int y = 0; y < 7; y++) lv.setBlock(new BlockPos(x, groundY + y, 12), roof, 2);
                for (int z = -3; z <= 12; z++) for (int y = 0; y < 7; y++) {
                    lv.setBlock(new BlockPos(-12, groundY + y, z), roof, 2);
                    lv.setBlock(new BlockPos(12, groundY + y, z), roof, 2);
                }
            });
        }
        if (t == 150) grab(mc, "sf_2_night.png");
        if (t == 160) setCamera(server, -2.0, gy + 1.6, 3.0, 200.0F, 12.0F);
        if (t == 210) grab(mc, "sf_3_night_close.png");
        if (t == 220) {
            setTime(server, 6000);
            server.execute(() -> {   // roof off again for the daylight view from below
                var lv = server.overworld();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                for (int x = -12; x <= 12; x++) for (int z = -3; z <= 12; z++) lv.setBlock(new BlockPos(x, groundY + 7, z), air, 2);
                for (int x = -12; x <= 12; x++) for (int y = 0; y < 7; y++) lv.setBlock(new BlockPos(x, groundY + y, 12), air, 2);
                for (int z = -3; z <= 12; z++) for (int y = 0; y < 7; y++) {
                    lv.setBlock(new BlockPos(-12, groundY + y, z), air, 2);
                    lv.setBlock(new BlockPos(12, groundY + y, z), air, 2);
                }
            });
        }
        if (t == 230) setCamera(server, 4.5, gy + 1.2, 2.5, 140.0F, -10.0F);
        if (t == 280) grab(mc, "sf_4_day_below.png");
        if (t == 320) mc.stop();
    }

    // 材質 session：天空區（L6）奶油粉石材（MCSLIME_CAPTURE_STAGE=review_sky_stone）。一面 21 寬 × 12 高的測試牆：
    // 細層牆基、大方石牆身、淡銅帶、凸出的壁柱、兩個盲拱（拱石＋拱心石，拱內退一格）、簷口與出挑的平滑半磚；
    // 前面一排衍生方塊（三種石材的半磚／階梯／牆）。
    // 材質 session：各區植物（MCSLIME_CAPTURE_STAGE=review_zone_plants）。由西到東四片：溫室苔 8×8（南半鋪苔毯）＋旁邊一條
    // 天空區青綠苔對照、水道的淡紫苔、鈷藍草地上一棵藍葉小樹、熔岩區三種岩石（白陶土、粉陶土、磨製花崗岩）夾一道熔岩，上面種紅寶石草。
    private static void tickStageZonePlants(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                for (int x = -22; x <= 22; x++) for (int z = -10; z <= 10; z++) for (int y = g; y <= g + 10; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                java.util.function.BiConsumer<BlockPos, String> put = (q, id) -> lv.setBlock(q, b.apply(id), 2);
                for (int x = -20; x <= -13; x++) for (int z = -4; z <= 3; z++) {
                    put.accept(new BlockPos(x, g, z), "labyrinth_terrarium_moss");
                    if (z >= 1) put.accept(new BlockPos(x, g + 1, z), "labyrinth_terrarium_moss_carpet");
                }
                for (int x = -20; x <= -13; x++) for (int z = 4; z <= 5; z++) put.accept(new BlockPos(x, g, z), "labyrinth_teal_moss");
                for (int x = -11; x <= -6; x++) for (int z = -4; z <= 3; z++) {
                    put.accept(new BlockPos(x, g, z), "labyrinth_lilac_moss");
                    if (z == 3) put.accept(new BlockPos(x, g + 1, z), "labyrinth_lilac_moss_carpet");
                }
                for (int x = -4; x <= 5; x++) for (int z = -4; z <= 5; z++) put.accept(new BlockPos(x, g, z), "labyrinth_cobalt_grass");
                for (int y = 1; y <= 4; y++) lv.setBlock(new BlockPos(0, g + y, 0), net.minecraft.world.level.block.Blocks.STRIPPED_BIRCH_LOG.defaultBlockState(), 2);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 3; dy <= 6; dy++) {
                    int r = Math.abs(dx) + Math.abs(dz) + (dy >= 5 ? 1 : 0);
                    if (r <= (dy == 6 ? 1 : 3) && !(dx == 0 && dz == 0 && dy <= 4)) put.accept(new BlockPos(dx, g + dy, dz), "labyrinth_cobalt_leaves");
                }
                String[] rocks = {"white_terracotta", "pink_terracotta", "polished_granite"};
                for (int x = 8; x <= 20; x++) for (int z = -4; z <= 5; z++) {
                    var rock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                            net.minecraft.resources.Identifier.parse("minecraft:" + rocks[Math.min(2, (x - 8) / 4)])).defaultBlockState();
                    if (z == 0) {
                        lv.setBlock(new BlockPos(x, g, z), net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState(), 2);
                        continue;
                    }
                    lv.setBlock(new BlockPos(x, g, z), rock, 2);
                    if ((Math.abs(z) <= 2 && (x + z) % 2 == 0) || ((x * 7 + z * 3) % 5 == 0)) put.accept(new BlockPos(x, g + 1, z), "labyrinth_ruby_grass");
                }
            });
        }
        if (t == 40) setCamera(server, 0.5, gy + 9.0, 17.0, 180.0F, 30.0F);
        if (t == 100) grab(mc, "zp_1_overview.png");
        if (t == 110) setCamera(server, -16.5, gy + 2.6, 9.5, 180.0F, 22.0F);
        if (t == 160) grab(mc, "zp_2_moss.png");
        if (t == 170) setCamera(server, 0.5, gy + 2.2, 9.5, 180.0F, 12.0F);
        if (t == 220) grab(mc, "zp_3_cobalt.png");
        if (t == 230) setCamera(server, 14.5, gy + 2.0, 8.0, 180.0F, 24.0F);
        if (t == 280) grab(mc, "zp_4_ruby.png");
        if (t == 320) mc.stop();
    }

    // 材質 session：迷宮入口路線的新方塊（MCSLIME_CAPTURE_STAGE=review_entry_blocks）。一面 17 寬 × 6 高的磚牆
    // （西半暗磚、東半暮色磚），南面掛六盞膠囊壁燈（兩排、高低錯開），東端一根柱子側面也掛一盞看側面。白天一張；
    // 夜裡加上屋頂和三面牆擋掉天光，只剩燈照著牆，拍三張；最後拆掉屋頂再拍一張白天側面。
    private static void tickStageEntryBlocks(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                var FACING = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
                for (int x = -14; x <= 14; x++) for (int z = -8; z <= 10; z++) for (int y = g; y <= g + 10; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                for (int x = -14; x <= 14; x++) for (int z = -8; z <= 10; z++) lv.setBlock(new BlockPos(x, g - 1, z), b.apply("labyrinth_stone_brick"), 2);
                for (int x = -8; x <= 8; x++) for (int y = 0; y < 6; y++) {
                    lv.setBlock(new BlockPos(x, g + y, -2), b.apply(x < 0 ? "labyrinth_dark_brick" : "labyrinth_dusk_brick"), 2);
                }
                for (int y = 0; y < 6; y++) lv.setBlock(new BlockPos(10, g + y, 0), b.apply("labyrinth_dusk_brick"), 2);
                var lamp = b.apply("labyrinth_capsule_lamp");
                for (int x : new int[]{-6, -2, 2, 6}) lv.setBlock(new BlockPos(x, g + 2, -1), lamp.setValue(FACING, net.minecraft.core.Direction.SOUTH), 2);
                for (int x : new int[]{-4, 4}) lv.setBlock(new BlockPos(x, g + 4, -1), lamp.setValue(FACING, net.minecraft.core.Direction.SOUTH), 2);
                lv.setBlock(new BlockPos(9, g + 2, 0), lamp.setValue(FACING, net.minecraft.core.Direction.WEST), 2);
                lv.setBlock(new BlockPos(10, g + 2, 1), lamp.setValue(FACING, net.minecraft.core.Direction.SOUTH), 2);
            });
        }
        if (t == 40) setCamera(server, 0.5, gy + 3.0, 9.5, 180.0F, 4.0F);
        if (t == 90) grab(mc, "eb_1_day.png");
        if (t == 100) {
            setTime(server, 18000);
            server.execute(() -> {   // a roof over the scene so only the lamps light the wall at night
                var lv = server.overworld();
                var roof = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id("labyrinth_dark_brick")).defaultBlockState();
                for (int x = -16; x <= 16; x++) for (int z = -4; z <= 14; z++) lv.setBlock(new BlockPos(x, groundY + 7, z), roof, 2);
                for (int x = -16; x <= 16; x++) for (int y = 0; y < 7; y++) lv.setBlock(new BlockPos(x, groundY + y, 14), roof, 2);
                for (int z = -4; z <= 14; z++) for (int y = 0; y < 7; y++) {
                    lv.setBlock(new BlockPos(-16, groundY + y, z), roof, 2);
                    lv.setBlock(new BlockPos(16, groundY + y, z), roof, 2);
                }
            });
        }
        if (t == 150) grab(mc, "eb_2_night.png");
        if (t == 160) setCamera(server, -0.5, gy + 2.6, 2.6, 200.0F, 8.0F);
        if (t == 210) grab(mc, "eb_3_night_close.png");
        if (t == 220) setCamera(server, 6.5, gy + 2.8, 3.5, 125.0F, 8.0F);
        if (t == 270) grab(mc, "eb_4_night_side.png");
        if (t == 280) {
            setTime(server, 6000);
            server.execute(() -> {   // take the roof and the hall's walls off again for the daylight side view
                var lv = server.overworld();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                for (int x = -16; x <= 16; x++) for (int z = -4; z <= 14; z++) lv.setBlock(new BlockPos(x, groundY + 7, z), air, 2);
                for (int x = -16; x <= 16; x++) for (int y = 0; y < 7; y++) lv.setBlock(new BlockPos(x, groundY + y, 14), air, 2);
                for (int z = -4; z <= 14; z++) for (int y = 0; y < 7; y++) {
                    lv.setBlock(new BlockPos(-16, groundY + y, z), air, 2);
                    lv.setBlock(new BlockPos(16, groundY + y, z), air, 2);
                }
            });
        }
        if (t == 330) grab(mc, "eb_5_day_side.png");
        if (t == 370) mc.stop();
    }

    // 材質 session：出口門的磚（MCSLIME_CAPTURE_STAGE=review_gate_bricks）。夢境門的淡紫磚和熔岩門的餘燼磚各一座
    // 5 寬 × 6 高的門框（中間 3×4 的門洞），門檻是半磚、兩側一排階梯、頂上一排牆，看兩種磚是不是同一個亮度。
    private static void tickStageGateBricks(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                for (int x = -12; x <= 12; x++) for (int z = -6; z <= 6; z++) for (int y = g; y <= g + 10; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                String[] fam = {"labyrinth_lilac_brick", "labyrinth_ember_brick"};
                for (int k = 0; k < 2; k++) {
                    int x0 = k == 0 ? -8 : 3;
                    String n = fam[k];
                    for (int dx = 0; dx < 5; dx++) for (int dy = 0; dy < 6; dy++) {
                        boolean hole = dx >= 1 && dx <= 3 && dy <= 3;
                        if (!hole) lv.setBlock(new BlockPos(x0 + dx, g + dy, -2), b.apply(n), 2);
                    }
                    for (int dx = 1; dx <= 3; dx++) lv.setBlock(new BlockPos(x0 + dx, g, -2), b.apply(n + "_slab"), 2);
                    for (int dx = 0; dx < 5; dx++) {
                        lv.setBlock(new BlockPos(x0 + dx, g + 6, -2), b.apply(n + "_wall"), 2);
                        lv.setBlock(new BlockPos(x0 + dx, g, -1), b.apply(n + "_stairs").setValue(
                                net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.NORTH), 2);
                    }
                }
            });
        }
        if (t == 40) setCamera(server, 0.5, gy + 3.5, 9.5, 180.0F, 6.0F);
        if (t == 90) grab(mc, "gb_1_front.png");
        if (t == 100) setCamera(server, 0.5, gy + 2.0, 4.0, 180.0F, 2.0F);
        if (t == 150) grab(mc, "gb_2_close.png");
        if (t == 190) mc.stop();
    }

    // 材質 session：迷宮風車（MCSLIME_CAPTURE_STAGE=review_windmill）。一座 3 寬 × 9 高的暮色磚塔，南面離地 5 格掛
    // 一個風車軸心（葉片半徑 3 格，SR2 labyWindmill02 的比例）；東邊一座矮塔西面也掛一個，看別的朝向和起始角度。
    // 正面兩張（隔 20 tick，看葉片有轉）、斜 45° 一張、從下往上一張、側面看厚度一張。
    private static void tickStageWindmill(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                var FACING = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
                for (int x = -16; x <= 16; x++) for (int z = -10; z <= 16; z++) for (int y = g; y <= g + 14; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                for (int x = -16; x <= 16; x++) for (int z = -10; z <= 16; z++) lv.setBlock(new BlockPos(x, g - 1, z), b.apply("labyrinth_stone_brick"), 2);
                for (int x = -1; x <= 1; x++) for (int z = -3; z <= -1; z++) for (int y = 0; y < 9; y++) {
                    lv.setBlock(new BlockPos(x, g + y, z), b.apply(y == 8 ? "labyrinth_dark_brick" : "labyrinth_dusk_brick"), 2);
                }
                var hub = b.apply("labyrinth_windmill_hub");
                lv.setBlock(new BlockPos(0, g + 5, 0), hub.setValue(FACING, net.minecraft.core.Direction.SOUTH), 2);
                for (int x = 9; x <= 10; x++) for (int z = 2; z <= 3; z++) for (int y = 0; y < 7; y++) {
                    lv.setBlock(new BlockPos(x, g + y, z), b.apply("labyrinth_dark_brick"), 2);
                }
                lv.setBlock(new BlockPos(8, g + 4, 2), hub.setValue(FACING, net.minecraft.core.Direction.WEST), 2);
            });
        }
        if (t == 40) setCamera(server, 0.5, gy + 4.0, 11.5, 180.0F, 0.0F);
        if (t == 90) grab(mc, "wm_1_front.png");
        if (t == 110) grab(mc, "wm_2_front_later.png");
        if (t == 120) setCamera(server, 8.5, gy + 3.5, 10.5, 140.0F, 2.0F);
        if (t == 170) grab(mc, "wm_3_angle.png");
        if (t == 180) setCamera(server, 1.5, gy + 0.2, 4.5, 175.0F, -40.0F);
        if (t == 230) grab(mc, "wm_4_below.png");
        if (t == 240) setCamera(server, -6.5, gy + 4.0, 1.5, 270.0F, 2.0F);
        if (t == 290) grab(mc, "wm_5_side.png");
        if (t == 330) mc.stop();
    }

    // 材質 session：天空區灰藍鋪石（MCSLIME_CAPTURE_STAGE=review_sky_paving）。一片 22×10 的步道甲板：
    // 西半整格鋪石、東半整格上再鋪一層下半磚（看半磚頂面和整格接不接得起來），中間一條上半磚；南邊一排階梯；
    // 南北兩邊是青綠苔毯＋幾塊苔，後面一道 labyrinth_stone_brick 牆（看顏色有沒有比牆藍、亮）。
    private static void tickStageSkyPaving(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                var TYPE = net.minecraft.world.level.block.SlabBlock.TYPE;
                for (int x = -16; x <= 16; x++) for (int z = -12; z <= 14; z++) for (int y = g; y <= g + 12; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                for (int x = -11; x <= 10; x++) for (int z = -5; z <= 6; z++) {
                    lv.setBlock(new BlockPos(x, g, z), b.apply("labyrinth_sky_paving"), 2);
                    boolean edge = z == -5 || z == 6;
                    if (edge) {
                        lv.setBlock(new BlockPos(x, g + 1, z), b.apply("labyrinth_teal_moss_carpet"), 2);
                    } else if (x >= 1 && z != 0) {
                        lv.setBlock(new BlockPos(x, g + 1, z), b.apply("labyrinth_sky_paving_slab"), 2);
                    } else if (x >= 1) {
                        lv.setBlock(new BlockPos(x, g + 1, z), b.apply("labyrinth_sky_paving_slab").setValue(TYPE,
                                net.minecraft.world.level.block.state.properties.SlabType.TOP), 2);
                    }
                }
                for (int[] m : new int[][]{{-11, -5}, {-10, -5}, {10, 6}, {-4, 6}, {-3, 6}}) {
                    lv.setBlock(new BlockPos(m[0], g, m[1]), b.apply("labyrinth_teal_moss"), 2);
                }
                for (int x = -11; x <= 10; x++) {
                    lv.setBlock(new BlockPos(x, g, 7), b.apply("labyrinth_sky_paving_stairs").setValue(net.minecraft.world.level.block.StairBlock.FACING,
                            net.minecraft.core.Direction.NORTH), 2);
                    for (int y = 0; y < 3; y++) lv.setBlock(new BlockPos(x, g + y, -6), b.apply("labyrinth_cream_brick"), 2);   // 整格＋上面一排牆：看牆、階梯是否接著大石塊
                    lv.setBlock(new BlockPos(x, g + 3, -6), b.apply("labyrinth_cream_brick_wall"), 2);
                    if (x <= -4) lv.setBlock(new BlockPos(x, g, -5), b.apply("labyrinth_cream_brick_stairs").trySetValue(
                            net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.NORTH), 2);
                }
                for (int z = -5; z <= 6; z++) for (int y = 0; y < 2; y++) {          // 東邊粉白磚矮牆
                    lv.setBlock(new BlockPos(11, g + y, z), b.apply("labyrinth_cream_brick"), 2);
                }
                String[] tones = {"labyrinth_cream_brick", "labyrinth_dusk_brick", "labyrinth_rose_brick", "labyrinth_blush_brick"};
                java.util.Random rnd = new java.util.Random(5);
                for (int x = -16; x <= -11; x++) for (int y = 0; y < 16; y++) {    // 高度漸層牆：每 4 格一階，交界抖動混合
                    double f = y / 4.0 - 0.5 + (rnd.nextDouble() - 0.5) * 0.9;
                    lv.setBlock(new BlockPos(x, g + y, -9), b.apply(tones[Math.max(0, Math.min(3, (int) Math.round(f)))]), 2);
                }
                for (int x = 12; x <= 16; x++) for (int z = -6; z <= 7; z++) {     // 牆外的雲海：底陰影、中霧、頂白，頂面起伏
                    double r = Math.sin(x * 1.3 + z * 0.7) + Math.cos(z * 1.1 - x * 0.4);
                    int top = 1 + (r > 0.6 ? 2 : r > -0.4 ? 1 : 0);
                    for (int y = 0; y <= top; y++) {
                        String id = y == top ? "labyrinth_cloud_white" : y == 0 ? "labyrinth_cloud_shade" : "labyrinth_cloud_mist";
                        lv.setBlock(new BlockPos(x, g + y, z), b.apply(id), 2);
                    }
                }
            });
            setCamera(server, -0.5, gy + 8.0, 15.0, 180.0F, 32.0F);
        }
        if (t == 80) grab(mc, "sp_1_overview.png");
        if (t == 90) setCamera(server, -1.0, gy + 2.6, 9.5, 180.0F, 14.0F);
        if (t == 140) grab(mc, "sp_2_low.png");
        if (t == 150) setCamera(server, -0.5, gy + 20.0, 0.5, 180.0F, 89.9F);
        if (t == 200) grab(mc, "sp_3_top.png");
        if (t == 210) setCamera(server, 5.5, gy + 4.0, 2.5, 180.0F, 40.0F);
        if (t == 260) grab(mc, "sp_4_slab_join.png");
        if (t == 270) setCamera(server, 5.5, gy + 5.0, 11.5, 225.0F, 24.0F);
        if (t == 320) grab(mc, "sp_5_cream_clouds.png");
        if (t == 330) setCamera(server, 14.0, gy + 6.0, 13.5, 180.0F, 22.0F);
        if (t == 380) grab(mc, "sp_6_clouds.png");
        if (t == 390) setCamera(server, -13.0, gy + 8.0, 5.5, 180.0F, 0.0F);
        if (t == 440) grab(mc, "sp_7_gradient.png");
        if (t == 450) setCamera(server, -2.5, gy + 1.62, 2.5, 150.0F, 10.0F);    // 步道上的眼睛高度：鋪石、階梯、整格與牆
        if (t == 500) grab(mc, "sp_8_eye_level.png");
        if (t == 560) setCamera(server, 18.5, gy + 1.6, 0.5, 90.0F, 4.0F);      // 雲團外的眼睛高度，隔著雲往甲板看：半透明（#106）
        if (t == 610) grab(mc, "sp_9_through_cloud.png");
        if (t == 650) mc.stop();
    }

    private static void tickStageSkyStone(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                java.util.function.Function<String, net.minecraft.world.level.block.state.BlockState> b = id ->
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id("labyrinth_sky_" + id)).defaultBlockState();
                var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                var AX = net.minecraft.world.level.block.RotatedPillarBlock.AXIS;
                for (int x = -16; x <= 34; x++) for (int z = -10; z <= 12; z++) for (int y = g; y <= g + 16; y++) {
                    lv.setBlock(new BlockPos(x, y, z), air, 2);
                }
                for (int x = 20; x <= 25; x++) for (int z = -2; z <= 3; z++) for (int y = 0; y < 6; y++) {   // 6×6 大方石塊（看平鋪＋轉角）
                    lv.setBlock(new BlockPos(x, g + y, z), b.apply("ashlar"), 2);
                }
                int z0 = -6;
                for (int x = -10; x <= 10; x++) for (int r = 0; r < 12; r++) {
                    String id = r < 2 ? "coursing" : r == 7 ? "copper_band" : r == 10 ? "cornice" : r == 11 ? "smooth" : "ashlar";
                    lv.setBlock(new BlockPos(x, g + r, z0), b.apply(id), 2);
                }
                for (int x = -10; x <= 10; x++) {        // 出挑的簷口：平滑半磚（上半）
                    lv.setBlock(new BlockPos(x, g + 11, z0 + 1), b.apply("smooth_slab").setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                            net.minecraft.world.level.block.state.properties.SlabType.TOP), 2);
                }
                for (int px : new int[]{-10, 0, 10}) for (int r = 2; r < 10; r++) {
                    if (r != 7) lv.setBlock(new BlockPos(px, g + r, z0 + 1), b.apply("pilaster"), 2);
                }
                // 拱（地形照抄的樣板）：左邊 5 格寬的盲拱（開口內退一格放 smooth），右邊 3 格寬的穿透拱。
                // 開口從第 2 列起；拱腳兩側 voussoir axis=y；弧形肩 labyrinth_sky_arch（facing 指向開口）；
                // 上面一列 keystone 在正中、其餘 voussoir axis=x。
                var ARCH = com.pryuan.mcslime.registry.McSlimeBlocks.LABYRINTH_SKY_ARCH.get().defaultBlockState();
                var AF = com.pryuan.mcslime.block.ArchStoneBlock.FACING;
                var AP = com.pryuan.mcslime.block.ArchStoneBlock.PART;
                var E = net.minecraft.core.Direction.EAST;
                var Wd = net.minecraft.core.Direction.WEST;
                for (int[] spec : new int[][]{{-5, 5, 1}, {5, 3, 0}}) {      // {中心 x, 寬, 盲拱?}
                    int cx = spec[0], half = spec[1] / 2;
                    boolean blind = spec[2] == 1;
                    int top = 4;                                           // 開口最上一列（弧形肩那一列）
                    for (int r = 2; r <= top; r++) {
                        lv.setBlock(new BlockPos(cx - half - 1, g + r, z0), b.apply("voussoir"), 2);
                        lv.setBlock(new BlockPos(cx + half + 1, g + r, z0), b.apply("voussoir"), 2);
                        for (int dx = -half; dx <= half; dx++) {
                            BlockPos wp = new BlockPos(cx + dx, g + r, z0);
                            lv.setBlock(wp, air, 2);
                            if (blind) lv.setBlock(wp.north(), b.apply("smooth"), 2);
                        }
                    }
                    if (half == 1) {                                       // 3 格寬：半徑 1
                        lv.setBlock(new BlockPos(cx - 1, g + top, z0), ARCH.setValue(AF, E).setValue(AP, com.pryuan.mcslime.block.ArchStoneBlock.Part.R1), 2);
                        lv.setBlock(new BlockPos(cx + 1, g + top, z0), ARCH.setValue(AF, Wd).setValue(AP, com.pryuan.mcslime.block.ArchStoneBlock.Part.R1), 2);
                    } else {                                               // 5 格寬：半徑 2
                        lv.setBlock(new BlockPos(cx - 2, g + top, z0), ARCH.setValue(AF, E).setValue(AP, com.pryuan.mcslime.block.ArchStoneBlock.Part.R2_SIDE), 2);
                        lv.setBlock(new BlockPos(cx - 1, g + top, z0), ARCH.setValue(AF, E).setValue(AP, com.pryuan.mcslime.block.ArchStoneBlock.Part.R2_TOP), 2);
                        lv.setBlock(new BlockPos(cx + 1, g + top, z0), ARCH.setValue(AF, Wd).setValue(AP, com.pryuan.mcslime.block.ArchStoneBlock.Part.R2_TOP), 2);
                        lv.setBlock(new BlockPos(cx + 2, g + top, z0), ARCH.setValue(AF, Wd).setValue(AP, com.pryuan.mcslime.block.ArchStoneBlock.Part.R2_SIDE), 2);
                    }
                    for (int dx = -half - 1; dx <= half + 1; dx++) {       // 拱頂列
                        lv.setBlock(new BlockPos(cx + dx, g + top + 1, z0), dx == 0 ? b.apply("keystone")
                                : b.apply("voussoir").setValue(AX, net.minecraft.core.Direction.Axis.X), 2);
                    }
                }
                String[] fam = {"ashlar", "coursing", "smooth"};
                for (int i = 0; i < 3; i++) {             // 衍生方塊
                    int x = -8 + i * 6;
                    lv.setBlock(new BlockPos(x, g, 1), b.apply(fam[i]), 2);
                    lv.setBlock(new BlockPos(x + 1, g, 1), b.apply(fam[i] + "_slab"), 2);
                    lv.setBlock(new BlockPos(x + 2, g, 1), b.apply(fam[i] + "_stairs").setValue(net.minecraft.world.level.block.StairBlock.FACING,
                            net.minecraft.core.Direction.SOUTH), 2);
                    lv.setBlock(new BlockPos(x + 3, g, 1), b.apply(fam[i] + "_wall"), 2);
                    lv.setBlock(new BlockPos(x + 3, g + 1, 1), b.apply(fam[i] + "_wall"), 2);
                }
            });
            setCamera(server, 0.5, gy + 6.0, 13.5, 180.0F, 6.0F);
        } else if (t == 110) {
            grab(mc, "sky_01_wall_front.png");
            setCamera(server, 9.5, gy + 4.0, 2.5, 135.0F, 8.0F);
        } else if (t == 134) {
            grab(mc, "sky_02_wall_angle.png");
            setCamera(server, -5.0, gy + 5.0, 0.5, 180.0F, 5.0F);
        } else if (t == 158) {
            grab(mc, "sky_03_arch_close.png");
            setCamera(server, -2.5, gy + 2.5, 5.5, 200.0F, 25.0F);
        } else if (t == 182) {
            grab(mc, "sky_04_derived.png");
            setTime(server, 12600);
            setCamera(server, 0.5, gy + 6.0, 13.5, 180.0F, 6.0F);
        } else if (t == 214) {
            grab(mc, "sky_05_wall_dusk.png");
            setTime(server, 6000);
            setCamera(server, 23.0, gy + 3.0, 13.0, 180.0F, 0.0F);
        } else if (t == 238) {
            grab(mc, "sky_06_ashlar_6x6.png");
            setCamera(server, 31.5, gy + 4.0, 9.5, 135.0F, 8.0F);
        } else if (t == 262) {
            grab(mc, "sky_07_ashlar_corner.png");
            setCamera(server, 5.5, gy + 4.0, 1.0, 180.0F, 8.0F);
        } else if (t == 286) {
            grab(mc, "sky_08_arch_open.png");
            setCamera(server, 3.0, gy + 2.6, -3.2, 160.0F, -30.0F);
        } else if (t == 310) {
            grab(mc, "sky_09_arch_under.png");
            setCamera(server, -5.0, gy + 4.0, -1.5, 180.0F, 10.0F);
        } else if (t == 334) {
            grab(mc, "sky_10_arch_blind.png");
            setCamera(server, 0.5, gy + 6.0, 13.5, 180.0F, 6.0F);   // first shot again: the first can race the chunk rebuild
        } else if (t == 362) {
            grab(mc, "sky_01_wall_front.png");
            mc.stop();
        }
    }

    // 材質 session：迷宮各區磚牆（L1 稽核 D）。每一格：傳送到區域中心，找最近一片 4×4 朝空氣的目標方塊牆面，
    // 6 格外正面一張、12 格外一張。位置只看方塊 id，改貼圖前後拍到的是同一面牆。
    private static final String[][] LB_TARGETS = {
            {"LAVA", "labyrinth_wine_brick", "lava_wine", "4", "4"}, {"WATER", "labyrinth_indigo_brick", "water_indigo", "4", "4"},
            {"WATER", "labyrinth_lilac_brick", "water_lilac", "1", "3"}, {"DREAM", "labyrinth_lilac_brick", "dream_lilac", "4", "4"},
            {"CORE", "labyrinth_pale_brick", "core_pale", "4", "4"}, {"CORE", "labyrinth_stone_brick", "core_stone", "1", "3"},
            {"TERRARIUM", "terrarium_glass", "terrarium_glass", "2", "2"}};   // {zone, block, name, patch w, patch h}
    private static final int LB_SLOT = 300;
    private static volatile double[][] lbCam = null;

    private static void tickStageLabBricks(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
        });
        if (t < 20) return;
        int slot = (t - 20) / LB_SLOT, local = (t - 20) % LB_SLOT;
        if (slot >= LB_TARGETS.length) { if (local == 0) mc.stop(); return; }
        String[] tg = LB_TARGETS[slot];
        var zone = com.pryuan.mcslime.world.labyrinth.LabyrinthZone.valueOf(tg[0]);
        if (local == 0) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "execute in mcslime:grey_labyrinth run tp @a " + zone.centreX() + " " + (zone.floor + 3) + " " + zone.centreZ() + " 0 0"));
        if (local == 20) server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "execute in mcslime:grey_labyrinth run time set 6000"));
        if (local == 150) server.execute(() -> {
            lbCam = null;
            ServerLevel lv = server.getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
            if (lv == null) return;
            var target = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(tg[1]));
            int cx = zone.centreX(), cz = zone.centreZ();
            BlockPos best = null;
            net.minecraft.core.Direction bestD = null;
            double bestDist = Double.MAX_VALUE;
            int pw = Integer.parseInt(tg[3]), ph = Integer.parseInt(tg[4]), rad = pw < 4 ? 96 : 56;
            int ylo = pw < 4 ? zone.yMin : zone.floor - 2, yhi = pw < 4 ? zone.yMax : zone.floor + 14;
            for (int y = ylo; y <= yhi; y++) {
                for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                    if (!lv.hasChunkAt(p) || !lv.getBlockState(p).is(target)) continue;   // loaded chunks only: never generate here
                    double dist = dx * dx + dz * dz + 4.0 * (y - zone.floor) * (y - zone.floor);
                    if (dist >= bestDist) continue;
                    for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                        net.minecraft.core.Direction tan = d.getClockWise();
                        boolean ok = true;
                        for (int a = 0; a < pw && ok; a++) for (int b = 0; b < ph && ok; b++) {
                            BlockPos q = p.relative(tan, a).above(b);
                            ok = lv.getBlockState(q).is(target) && lv.getBlockState(q.relative(d)).isAir()
                                    && lv.getBlockState(q.relative(d, 3)).isAir();
                        }
                        if (ok) { best = p; bestD = d; bestDist = dist; break; }
                    }
                }
            }
            if (best == null) { McSlimeMod.LOGGER.info("[LabBricks] {}: no wall patch of {} found", tg[2], tg[1]); return; }
            net.minecraft.core.Direction tan = bestD.getClockWise();
            int pw2 = Integer.parseInt(tg[3]), ph2 = Integer.parseInt(tg[4]);
            double mx = best.getX() + 0.5 + tan.getStepX() * (pw2 - 1) / 2.0, mz = best.getZ() + 0.5 + tan.getStepZ() * (pw2 - 1) / 2.0,
                    my = best.getY() + ph2 / 2.0;
            float yaw = bestD.getOpposite().toYRot();
            lbCam = new double[][]{{mx + bestD.getStepX() * 6.5, my + 0.2, mz + bestD.getStepZ() * 6.5, yaw, 2},
                    {mx + bestD.getStepX() * 13, my + 2.5, mz + bestD.getStepZ() * 13, yaw, 10}};
            McSlimeMod.LOGGER.info("[LabBricks] {}: wall of {} at {} facing {}", tg[2], tg[1], best, bestD);
        });
        double[][] cam = lbCam;
        if (local == 170 && cam != null) setCamera(server, cam[0][0], cam[0][1], cam[0][2], (float) cam[0][3], (float) cam[0][4]);
        if (local == 230 && cam != null) {
            grab(mc, "lb_" + (slot + 1) + "_" + tg[2] + "_close.png");
            setCamera(server, cam[1][0], cam[1][1], cam[1][2], (float) cam[1][3], (float) cam[1][4]);
        }
        if (local == 280 && cam != null) grab(mc, "lb_" + (slot + 1) + "_" + tg[2] + "_wide.png");
    }

    private static void tickStageNodesGround(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 14) {
            setTime(server, 6000);
            server.execute(() -> {
                var lv = server.overworld();
                int g = groundY;
                var R = com.pryuan.mcslime.block.ResourceNodeBlock.RESOURCE;
                var C = com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED;
                var N = com.pryuan.mcslime.block.ResourceNodeBlock.NodeResource.class;
                var mineral = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_MINERAL.get().defaultBlockState();
                var geyser = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_GEYSER.get().defaultBlockState();
                var hive = com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_HIVE.get().defaultBlockState();
                for (int i = 0; i < NG_GROUND.length; i++) {
                    var ground = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id(NG_GROUND[i])).defaultBlockState();
                    int x0 = -14 + i * 4;
                    for (int row = 0; row < 3; row++) {
                        for (int dx = -2; dx <= 1; dx++) for (int dz = -2; dz <= 2; dz++) {
                            lv.setBlock(new BlockPos(x0 + dx, g - 1, row * 6 + dz), ground, 3);
                        }
                    }
                    ngPlace(lv, new BlockPos(x0, g, 0), mineral.setValue(R, Enum.valueOf(N, NG_MINERAL[i])).setValue(C, true));
                    ngPlace(lv, new BlockPos(x0, g, 6), geyser.setValue(R, Enum.valueOf(N, NG_GEYSER[i])).setValue(C, i != 7));
                    var r3 = Enum.valueOf(N, NG_ROW3[i]);
                    if (i < 4) {
                        ngPlace(lv, new BlockPos(x0, g, 12), mineral.setValue(R, r3).setValue(C, i != 3));
                    } else if (i < 6) {
                        ngPlace(lv, new BlockPos(x0, g, 12), hive.setValue(R, r3).setValue(C, true));
                    } else {   // 吊在樹葉下的蜂巢：主格緊貼樹葉下方，副格在它下面
                        lv.setBlock(new BlockPos(x0, g + 3, 12), net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 3);
                        var hs = hive.setValue(R, r3).setValue(C, i == 6).setValue(com.pryuan.mcslime.block.ResourceNodeBlock.HANGING, true);
                        var H = com.pryuan.mcslime.block.ResourceNodeBlock.HALF;
                        lv.setBlock(new BlockPos(x0, g + 2, 12), hs.setValue(H, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 3);
                        lv.setBlock(new BlockPos(x0, g + 1, 12), hs.setValue(H, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
                    }
                }
            });
            setCamera(server, -0.5, gy + 5.0, 10.0, 180.0F, 24.0F);
        } else if (t == 70) {
            grab(mc, "nodes_ground_01_minerals_row.png");
            setCamera(server, -12.0, gy + 1.9, 4.6, 180.0F, 14.0F);
        } else if (t == 94) {
            grab(mc, "nodes_ground_02_minerals_ember.png");
            setCamera(server, -4.0, gy + 1.9, 4.6, 180.0F, 14.0F);
        } else if (t == 118) {
            grab(mc, "nodes_ground_03_minerals_ember_snow.png");
            setCamera(server, 4.0, gy + 1.9, 4.6, 180.0F, 14.0F);
        } else if (t == 142) {
            grab(mc, "nodes_ground_04_minerals_ice_white.png");
            setCamera(server, 12.0, gy + 1.9, 4.6, 180.0F, 14.0F);
        } else if (t == 166) {
            grab(mc, "nodes_ground_05_minerals_pink_gold.png");
            setCamera(server, -0.5, gy + 6.0, 15.5, 180.0F, 24.0F);
        } else if (t == 190) {
            grab(mc, "nodes_ground_06_geysers_row.png");
            setCamera(server, -10.0, gy + 2.6, 11.0, 180.0F, 12.0F);
        } else if (t == 214) {
            grab(mc, "nodes_ground_07_geysers_ember.png");
            setCamera(server, 6.0, gy + 2.6, 11.0, 180.0F, 12.0F);
        } else if (t == 238) {
            grab(mc, "nodes_ground_08_geysers_starlight.png");
            setCamera(server, -0.5, gy + 3.0, 19.0, 180.0F, 14.0F);
        } else if (t == 262) {
            grab(mc, "nodes_ground_09_row3_hives.png");
            setCamera(server, 19.0, gy + 1.2, 0.5, 90.0F, 4.0F);
        } else if (t == 286) {
            grab(mc, "nodes_ground_10_minerals_side_eye.png");
            setCamera(server, -0.5, gy + 16.0, 6.5, 180.0F, 89.0F);
        } else if (t == 310) {
            grab(mc, "nodes_ground_11_top_down.png");
            setCamera(server, 9.0, gy + 5.0, 13.0, 135.0F, 26.0F);
        } else if (t == 334) {
            grab(mc, "nodes_ground_12_iso.png");
            setCamera(server, -12.0, gy + 2.2, 0.5, 270.0F, 8.0F);
        } else if (t == 358) {
            grab(mc, "nodes_ground_13_mineral_west_side.png");
        } else if (t == 366) {
            mc.stop();
        }
    }

    // terrain session: plort statues shaped like the slime whose plort opens them; front row waits (stone), the
    // vault's three in the back row are fed (awake), -Dmcslime.captureStage=review_plort_statues
    private static void tickStagePlortStatues(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                var level = server.overworld();
                String[] idle = {"boom", "tabby", "batty", "pink", "rock", "honey", "crystal", "phosphor"};
                String[] fed = {"boom", "tabby", "batty"};
                for (int i = 0; i < idle.length; i++) plortStatue(level, new BlockPos(-7 + 2 * i, groundY, 0), idle[i], false);
                for (int i = 0; i < fed.length; i++) plortStatue(level, new BlockPos(-2 + 2 * i, groundY, -3), fed[i], true);
            });
            setCamera(server, 0.5, gy + 2.2, 7.5, 180.0F, 14.0F);
        } else if (t == 40) {
            grab(mc, "plort_statues_row.png");
            setCamera(server, -4.0, gy + 1.5, 2.8, 180.0F, 24.0F);
        } else if (t == 56) {
            grab(mc, "plort_statues_close.png");
            setCamera(server, 0.5, gy + 1.6, 0.2, 180.0F, 32.0F);
        } else if (t == 72) {
            grab(mc, "plort_statues_fed.png");
        } else if (t == 80) {
            mc.stop();
        }
    }

    // review session: SR2 plort doors as big slabs (5 x 5 story caves, 3 x 3 labyrinth) set in a rock wall, then unlocked
    // so they shudder and grind down into the floor, MCSLIME_CAPTURE_STAGE=review_plort_door_big
    // 開關台一比一（MCSLIME_CAPTURE_STAGE=review_portal_switch，審查者 session 2026-12-11）：SR2 原始模型照場景縮放 0.3703
    // 轉成體素。三座開關立在地上：左＝未啟動、中＝拍啟動動畫、右＝已啟動；左邊站一個盔甲座當玩家身高的比例尺。
    private static final int SW_X0 = -6, SW_X1 = 0, SW_X2 = 6;

    /** Like {@link #rfrAim}, but (x, eyeY, z) is the eye: setCamera places the feet, 1.62 below it. */
    private static void swAim(IntegratedServer server, double x, double eyeY, double z, double tx, double ty, double tz) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(ty - eyeY, Math.hypot(tx - x, tz - z)));
        setCamera(server, x, eyeY - 1.62, z, yaw, pitch);
    }

    private static void tickStagePortalSwitch(Minecraft mc, IntegratedServer server, int t) {
        int y = groundY;
        double g = y + 1;                       // the ground the switches stand on
        double my = g + 22.7 / 16.0;            // the buttons' centre
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                var level = server.overworld();
                var rock = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .getValue(net.minecraft.resources.Identifier.parse("mcslime:sr2_soft_rock")).defaultBlockState();
                var grass = net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState();
                for (int x = -12; x <= 12; x++) for (int z = -5; z <= 5; z++)
                    level.setBlock(new BlockPos(x, y, z), (x * 7 + z * 3) % 4 == 0 ? rock : grass, 3);
                var sw = com.pryuan.mcslime.registry.McSlimeBlocks.PORTAL_SWITCH.get().defaultBlockState();
                level.setBlock(new BlockPos(SW_X0, y + 1, 0), sw, 3);
                level.setBlock(new BlockPos(SW_X1, y + 1, 0), sw, 3);
                level.setBlock(new BlockPos(SW_X2, y + 1, 0), sw.setValue(com.pryuan.mcslime.block.PortalSwitchBlock.ACTIVE, true), 3);
                var stand = new net.minecraft.world.entity.decoration.ArmorStand(level, SW_X0 - 2.6, y + 1, 1.2);
                stand.setNoGravity(true);
                level.addFreshEntity(stand);
            });
            swAim(server, 0.5, g + 3.6, 11.5, 0.5, g + 0.9, 0.5);
        } else if (t == 80) {
            grab(mc, "switch_01_group.png");
            swAim(server, SW_X0 + 0.5, g + 1.62, 3.6, SW_X0 + 0.5, my - 0.1, 0.5);   // standing in front, at eye height (SR2 "press E")
        } else if (t == 96) {
            grab(mc, "switch_02_off_close.png");
            swAim(server, SW_X0 + 3.4, g + 2.4, 3.6, SW_X0 + 0.5, g + 0.9, 0.5);
        } else if (t == 112) {
            grab(mc, "switch_03_off_angle.png");
            swAim(server, SW_X2 + 0.5, g + 1.62, 3.6, SW_X2 + 0.5, my - 0.1, 0.5);
        } else if (t == 128) {
            grab(mc, "switch_04_on_close.png");
            swAim(server, SW_X2 - 3.4, g + 2.4, 3.6, SW_X2 + 0.5, g + 0.9, 0.5);
        } else if (t == 144) {
            grab(mc, "switch_05_on_angle.png");
            swAim(server, SW_X0 + 4.2, g + 1.4, 0.5, SW_X0 + 0.5, g + 1.0, 0.5);    // from the side
        } else if (t == 160) {
            grab(mc, "switch_09_off_side.png");
            swAim(server, SW_X1 + 0.5, g + 1.62, 4.0, SW_X1 + 0.5, my - 0.1, 0.5);
        } else if (t == 176) {
            server.execute(() -> com.pryuan.mcslime.block.PortalSwitchBlock.activate(server.overworld(), new BlockPos(SW_X1, y + 1, 0)));
        } else if (t == 180 || t == 185 || t == 191 || t == 198 || t == 207 || t == 226) {
            grab(mc, "switch_06_activating_t" + String.format("%02d", t - 176) + ".png");
            if (t == 226) swAim(server, SW_X1 + 3.4, g + 2.2, 3.4, SW_X1 + 0.5, my - 0.2, 0.5);
        } else if (t == 242) {
            if (mc.level != null && mc.level.getBlockEntity(new BlockPos(SW_X1, y + 1, 0)) instanceof com.pryuan.mcslime.block.PortalSwitchBlockEntity be) be.replay();
        } else if (t == 252) {
            grab(mc, "switch_07_activating_angle.png");
            swAim(server, SW_X1 + 0.5, g + 3.0, 12.0, SW_X1 + 0.5, g + 3.2, 0.5);   // back off to see the whole light beam
        } else if (t == 266) {
            if (mc.level != null && mc.level.getBlockEntity(new BlockPos(SW_X1, y + 1, 0)) instanceof com.pryuan.mcslime.block.PortalSwitchBlockEntity be) be.replay();
        } else if (t == 277) {
            grab(mc, "switch_08_beam_wide.png");
        } else if (t == 296) {
            mc.stop();
        }
    }

    private static void tickStagePlortDoorBig(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                var level = server.overworld();
                int y = (int) groundY;
                var rock = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .getValue(net.minecraft.resources.Identifier.parse("mcslime:sr2_soft_rock")).defaultBlockState();
                for (int x = -6; x <= 17; x++) for (int dy = 0; dy < 8; dy++) for (int z = 0; z <= 2; z++)
                    level.setBlock(new BlockPos(x, y + dy, z), rock, 3);
                bigPlortDoor(level, new BlockPos(0, y, 0), 5, "gate:capture_door5");
                bigPlortDoor(level, new BlockPos(12, y, 0), 3, "gate:capture_door3");
                plortStatue(level, new BlockPos(-4, y, 3), "tabby", false);
                plortStatue(level, new BlockPos(4, y, 3), "boom", false);
                plortStatue(level, new BlockPos(10, y, 3), "batty", false);
            });
            setCamera(server, 5.5, gy + 3.5, 14.5, 180.0F, 8.0F);
        } else if (t == 60) {
            grab(mc, "door_big_01_both_closed.png");
            setCamera(server, 0.5, gy + 2.6, 7.0, 180.0F, 6.0F);
        } else if (t == 76) {
            grab(mc, "door_big_02_seal_close.png");
            setCamera(server, -4.5, gy + 2.0, 5.5, 215.0F, 8.0F);
        } else if (t == 92) {
            grab(mc, "door_big_03_side.png");
            setCamera(server, 5.5, gy + 3.5, 14.5, 180.0F, 8.0F);
            server.execute(() -> {
                var level = server.overworld();
                com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, "gate:capture_door5");
                com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, "gate:capture_door3");
            });
        } else if (t == 108) {
            grab(mc, "door_big_04_flare.png");
        } else if (t == 125) {
            grab(mc, "door_big_05_sinking_a.png");
        } else if (t == 145) {
            grab(mc, "door_big_06_sinking_b.png");
        } else if (t == 165) {
            grab(mc, "door_big_07_sinking_c.png");
        } else if (t == 220) {
            grab(mc, "door_big_08_open.png");
            setCamera(server, 0.5, gy + 1.7, 5.0, 180.0F, 4.0F);
        } else if (t == 236) {
            grab(mc, "door_big_09_walk_through.png");
        } else if (t == 244) {
            mc.stop();
        }
    }

    /** A plort door slab cut into a rock wall (plane z = 0, the wall 3 deep): its doorway and a passage behind it. */
    private static void bigPlortDoor(net.minecraft.server.level.ServerLevel level, BlockPos pos, int size, String gate) {
        int half = (size - 1) / 2;
        for (int i = -half; i <= half; i++) for (int j = 0; j < size; j++) for (int z = 0; z <= 2; z++)
            level.setBlock(pos.offset(i, j, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_DOOR.get().defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof com.pryuan.mcslime.block.PlortDoorBlockEntity be) {
            be.setGateId(gate);
            be.setSize(size, size);
        }
    }

    private static void plortStatue(net.minecraft.server.level.ServerLevel level, BlockPos pos, String species, boolean fed) {
        var block = com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_STATUE.get();
        level.setBlock(pos, block.defaultBlockState()
                .setValue(com.pryuan.mcslime.block.PlortStatueBlock.FACING, net.minecraft.core.Direction.SOUTH)
                .setValue(com.pryuan.mcslime.block.PlortStatueBlock.ACTIVATED, fed), 3);
        if (level.getBlockEntity(pos) instanceof com.pryuan.mcslime.block.PlortStatueBlockEntity be) {
            be.configure(species, "gate:capture_" + species, species, java.util.Set.of(species));
            level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), 3);
        }
    }

    // terrain session: the statue's new inventory icon, the look-at feeding hint (2 of 3 fed) and the door sinking once
    // the last statue is fed, -Dmcslime.captureStage=review_statue_feedback
    private static void tickStageStatueFeedback(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        String[] sp = {"boom", "tabby", "batty"};
        if (t == 18) {
            setTime(server, 6000);
            server.execute(() -> {
                var level = server.overworld();
                for (int i = 0; i < 3; i++) {
                    BlockPos pos = new BlockPos(-3 + 3 * i, groundY, 0);
                    plortStatue(level, pos, sp[i], false);
                    if (level.getBlockEntity(pos) instanceof com.pryuan.mcslime.block.PlortStatueBlockEntity be) {
                        be.configure(sp[i], "gate:capture_feedback", sp[i], java.util.Set.of(sp));
                    }
                }
                // a short wall with the door in it, behind the statues
                for (int x = -3; x <= 3; x++) for (int y = 0; y < 2; y++) {
                    if (x == 0 && y == 0) continue;
                    level.setBlock(new BlockPos(x, groundY + y, -3), net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                }
                BlockPos door = new BlockPos(0, groundY, -3);
                level.setBlock(door, com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_DOOR.get().defaultBlockState(), 3);
                if (level.getBlockEntity(door) instanceof com.pryuan.mcslime.block.PlortDoorBlockEntity be) be.setGateId("gate:capture_feedback");
                ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_STATUE.get().asItem()));
                for (int i = 0; i < 3; i++) {
                    var plort = com.pryuan.mcslime.registry.McSlimeItems.getPlortItem(com.pryuan.mcslime.slime.SlimeSpecies.valueOf(sp[i].toUpperCase(java.util.Locale.ROOT)));
                    if (plort != null) p.getInventory().setItem(1 + i, new net.minecraft.world.item.ItemStack(plort, 8));
                }
                p.getInventory().setSelectedSlot(0);
                // the statue item where screenshots can see it (they leave out the HUD): framed beside the door, as in
                // an inventory slot (fixed view), and one dropped on the sand
                for (int x : new int[]{-1, 1}) {
                    var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, new BlockPos(x, groundY + 1, -2), net.minecraft.core.Direction.SOUTH);
                    frame.setItem(new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_STATUE.get().asItem()));
                    level.addFreshEntity(frame);
                }
                var drop = new net.minecraft.world.entity.item.ItemEntity(level, -1.5, groundY, 2.5,
                        new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeBlocks.PLORT_STATUE.get().asItem()));
                drop.setNeverPickUp();
                drop.setDeltaMovement(0, 0, 0);
                level.addFreshEntity(drop);
            });
            if (!statueHintLogged) {
                statueHintLogged = true;   // the action-bar hint is logged, since screenshots leave out the HUD
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientChatReceivedEvent.System e) -> {
                    if (e.isOverlay()) McSlimeMod.LOGGER.info("[StatueHint] action bar: {}", e.getMessage().getString());
                });
            }
            setCamera(server, 0.5, gy, 4.5, 180.0F, 16.0F);
        } else if (t == 56) {
            grab(mc, "statue_feedback_01_hint.png");
            server.execute(() -> {
                var level = server.overworld();
                for (int x : new int[]{-3, 3}) {
                    if (level.getBlockEntity(new BlockPos(x, groundY, 0)) instanceof com.pryuan.mcslime.block.PlortStatueBlockEntity be) be.activate(level);
                }
            });
        } else if (t == 86) {
            grab(mc, "statue_feedback_02_two_of_three.png");
            server.execute(() -> {
                var level = server.overworld();
                if (level.getBlockEntity(new BlockPos(0, groundY, 0)) instanceof com.pryuan.mcslime.block.PlortStatueBlockEntity be) be.activate(level);
            });
            setCamera(server, 1.5, gy, -0.1, 160.0F, 24.0F);
        } else if (t == 93) {
            grab(mc, "statue_feedback_03_door_a.png");
        } else if (t == 100) {
            grab(mc, "statue_feedback_04_door_b.png");
        } else if (t == 107) {
            grab(mc, "statue_feedback_05_door_c.png");
        } else if (t == 114) {
            grab(mc, "statue_feedback_06_door_d.png");
        } else if (t == 140) {
            grab(mc, "statue_feedback_07_door_open.png");
            setCamera(server, 0.5, gy, 4.5, 180.0F, 16.0F);
        } else if (t == 156) {
            grab(mc, "statue_feedback_08_all_fed.png");
            setCamera(server, 0.0, gy, -0.4, 180.0F, -6.0F);
        } else if (t == 172) {
            grab(mc, "statue_feedback_09_item_icon.png");
        } else if (t == 178) {
            mc.stop();
        }
    }

    private static boolean statueHintLogged;

    /**
     * 材質 session：Dervish 旋風技能的大漏斗（平常拍不到，要觸發 SlimeAbilities.dervishWhirl）。
     * 正面、斜前、側面各觸發一次，每次在漏斗出現後拍 3 格（間隔 6 tick），也順便看腳下小旋風在技能前後的樣子。
     * 檔名 whirl_<front|q34|side>_<0..2>.png，外加觸發前一張 whirl_<角度>_idle.png。
     */
    private static void tickStageTraitWhirl(Minecraft mc, IntegratedServer server, int t) {
        double gy = groundY;
        if (t == 18) {
            setTime(server, 6000);
        } else if (t == 30) {
            server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40))) e.discard();
                spawnStudioSlime(lv, McSlimeEntities.getSlimeType(com.pryuan.mcslime.slime.SlimeSpecies.DERVISH), 0.0, gy, 0.0, SlimeExpression.NEUTRAL);
            });
        }
        String[] names = {"front", "q34", "side"};
        double[][] cams = {{0.0, 6.5, 180.0}, {4.6, 4.6, 135.0}, {6.5, 0.0, 90.0}};
        for (int k = 0; k < 3; k++) {
            int f = 80 + k * 90;
            if (t == f - 20) setCamera(server, cams[k][0], gy - 0.1, cams[k][1], (float) cams[k][2], 4.0F);
            else if (t == f - 4) grab(mc, "whirl_" + names[k] + "_idle.png");
            else if (t == f) server.execute(() -> {
                ServerLevel lv = server.overworld();
                for (var e : lv.getEntitiesOfClass(BaseSlimeEntity.class, new net.minecraft.world.phys.AABB(-40, gy - 5, -40, 40, gy + 20, 40)))
                    com.pryuan.mcslime.entity.slime.SlimeAbilities.dervishWhirl(e, lv);
            });
            else if (t == f + 8 || t == f + 14 || t == f + 20) grab(mc, "whirl_" + names[k] + "_" + (t - f - 8) / 6 + ".png");
        }
        if (t == 80 + 3 * 90) mc.stop();
    }
    // coordinator: MCSLIME_CAPTURE_STAGE=showcase — a normal world, /mcslime showcase at spawn, one shot per section,
    // then the game closes and the world stays in run/saves for the user to open and play.
    private static int showcaseDoneAt = -1;
    private static double[] showcaseO;

    private static void tickStageShowcase(Minecraft mc, IntegratedServer server, int t) {
        if (t == 20) server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            com.pryuan.mcslime.world.showcase.ShowcaseBuilder.start(p);
        });
        if (t < 60) return;
        if (showcaseDoneAt < 0) {
            if (!com.pryuan.mcslime.world.showcase.ShowcaseBuilder.isBuilding() && t % 20 == 0) {
                showcaseDoneAt = t + 60;   // let the final teleport land
                McSlimeMod.LOGGER.info("[showcase-capture] build finished at t={}", t);
            }
            return;
        }
        if (t < showcaseDoneAt) return;
        if (showcaseO == null) {
            var pl = mc.player;
            showcaseO = new double[] {pl.getX(), pl.getY(), pl.getZ() - 4};
            setTime(server, 6000);
        }
        double ox = showcaseO[0], oy = showcaseO[1], oz = showcaseO[2];
        double[][] shots = {   // eye x,y,z then target x,y,z, offsets from the plaza centre
                {0, 30, 34, 0, 0, 0}, {0, 24, -4, 0, 0, -48}, {0, 4, -8, 0, 1, -22},
                {50, 30, 0, 150, 0, 0}, {40, 8, 40, 70, 0, 20}, {-30, 14, 16, -62, 0, -12},
                {-95, 28, 30, -130, 0, -12}, {0, 40, 50, 0, 0, 120}};
        String[] names = {"plaza", "slimes", "slimes_close", "nature", "farm", "teleport_hub", "blocks", "buildings"};
        int k = (t - showcaseDoneAt) / 80, at = (t - showcaseDoneAt) % 80;
        if (k < shots.length) {
            double[] s = shots[k];
            if (at == 0) ftAim(server, ox + s[0], oy + s[1], oz + s[2], ox + s[3], oy + s[4], oz + s[5]);
            if (at == 76) grab(mc, "showcase_" + (k + 1) + "_" + names[k] + ".png");
        } else if (k == shots.length && at == 0) {
            ftAim(server, ox, oy + 1.6, oz + 4, ox, oy + 1.6, oz - 6);
        } else if (k == shots.length && at == 40) {
            mc.stop();
        }
    }
}
