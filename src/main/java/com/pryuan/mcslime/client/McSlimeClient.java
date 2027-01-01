package com.pryuan.mcslime.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.render.ExtraEntityRenderers;
import com.pryuan.mcslime.client.screen.EmeraldPouchScreen;
import com.pryuan.mcslime.client.screen.RefineryScreen;
import com.pryuan.mcslime.client.screen.SlimepediaScreen;
import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.registry.McSlimeEntities;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = McSlimeMod.MODID, dist = Dist.CLIENT)
public class McSlimeClient {
    public static final KeyMapping.Category KEY_CATEGORY = new KeyMapping.Category(McSlimeMod.id("keys"));
    public static final KeyMapping KEY_VAC_PREV = new KeyMapping("key.mcslime.vac_slot_prev", InputConstants.KEY_Z, KEY_CATEGORY);
    public static final KeyMapping KEY_VAC_NEXT = new KeyMapping("key.mcslime.vac_slot_next", InputConstants.KEY_X, KEY_CATEGORY);
    public static final KeyMapping KEY_VAC_SHOOT = new KeyMapping("key.mcslime.vac_shoot", InputConstants.KEY_R, KEY_CATEGORY);
    public static final KeyMapping KEY_VAC_EQUIP = new KeyMapping("key.mcslime.vac_equip", InputConstants.KEY_V, KEY_CATEGORY);
    /** Held + mouse wheel: flip the Vacpack cards to the next 4 hotbar slots (rebindable in Controls). */
    public static final KeyMapping KEY_VAC_PAGE = new KeyMapping("key.mcslime.vac_page", InputConstants.KEY_LALT, KEY_CATEGORY);
    public static final KeyMapping KEY_OPEN_POUCH = new KeyMapping("key.mcslime.open_pouch", InputConstants.KEY_P, KEY_CATEGORY);
    public static final KeyMapping KEY_VAC_PULSE = new KeyMapping("key.mcslime.vac_pulse", InputConstants.KEY_G, KEY_CATEGORY);
    public static final KeyMapping KEY_EXPLORATION_JOURNAL = new KeyMapping("key.mcslime.exploration_journal", InputConstants.KEY_J, KEY_CATEGORY);
    /** The SR2 region map (M); the journal moved to J to make room. */
    public static final KeyMapping KEY_REGION_MAP = new KeyMapping("key.mcslime.region_map", InputConstants.KEY_M, KEY_CATEGORY);

    public McSlimeClient(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, McSlimeClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modEventBus.addListener(this::onClientSetup);
        // the region map's island raster belongs to one world: drop it when leaving
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> com.pryuan.mcslime.client.map.RegionMapClient.reset());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> com.pryuan.mcslime.client.dimension.RadiantBeamClient.reset());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> com.pryuan.mcslime.client.exploration.GigiMark.reset());
        modEventBus.addListener(this::onRegisterLayers);
        modEventBus.addListener(this::onRegisterRenderers);
        modEventBus.addListener(this::onRegisterKeys);
        modEventBus.addListener(this::onRegisterGuiLayers);
        modEventBus.addListener(this::onRegisterParticles);
        modEventBus.addListener(this::onRegisterBlockTintSources);
        // the incinerator column is two baked models stacked by IncineratorRenderer (a block model only reaches 2 blocks)
        modEventBus.addListener((net.neoforged.neoforge.client.event.ModelEvent.RegisterStandalone e) -> {
            e.register(com.pryuan.mcslime.client.render.IncineratorRenderer.LOWER,
                    net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel.simpleModelWrapper(McSlimeMod.id("block/incinerator_lower")));
            e.register(com.pryuan.mcslime.client.render.IncineratorRenderer.UPPER,
                    net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel.simpleModelWrapper(McSlimeMod.id("block/incinerator_upper")));
        });
        // connected (position-tiled) rock textures: blockstate "type": "mcslime:position_tiled"
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterBlockStateModels e) -> e.registerModel(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(McSlimeMod.MODID, "position_tiled"),
                com.pryuan.mcslime.client.model.PositionTiledBlockModel.Unbaked.MAP_CODEC));
        // the Labyrinth's one bronze, its lit edge only where the metal ends: blockstate "type": "mcslime:bronze"
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterBlockStateModels e) -> e.registerModel(
                McSlimeMod.id("bronze"), com.pryuan.mcslime.client.model.BronzeBlockModel.Unbaked.MAP_CODEC));
        // the wall round a round gem door, copied from the stone beside it: blockstate "type": "mcslime:gem_door_wall"
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterBlockStateModels e) -> e.registerModel(
                McSlimeMod.id("gem_door_wall"), com.pryuan.mcslime.client.model.GemDoorWallModel.Unbaked.MAP_CODEC));
        // thousands of small parts in one blockstate file: "neoforge:definition_type": "mcslime:parts"
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterBlockStateModels e) -> e.registerDefinition(
                McSlimeMod.id("parts"), com.pryuan.mcslime.client.model.PartsBlockDefinition.MAP_CODEC));
        // one model file for each number of a block's property, without the game's slow list: "neoforge:definition_type": "mcslime:numbered"
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterBlockStateModels e) -> e.registerDefinition(
                McSlimeMod.id("numbered"), com.pryuan.mcslime.client.model.NumberedModelsDefinition.MAP_CODEC));
        // a door that does not fill its hole, with the stone beside it in the corners: blockstate "type": "mcslime:door_in_wall"
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterBlockStateModels e) -> e.registerModel(
                McSlimeMod.id("door_in_wall"), com.pryuan.mcslime.client.model.DoorInWallModel.Unbaked.MAP_CODEC));
        // things that glow all over (unstable food and plorts): item definition "type": "mcslime:evenly_lit"
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterItemModelsEvent e) -> e.register(
                McSlimeMod.id("evenly_lit"), com.pryuan.mcslime.client.model.EvenlyLitItemModel.Unbaked.MAP_CODEC));
        modEventBus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> {
                e.registerItem(VacpackHandAnimator.ITEM_EXTENSIONS, com.pryuan.mcslime.registry.McSlimeItems.VACPACK.get());
                e.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
                    private static final net.minecraft.resources.Identifier OVERLAY =
                            net.minecraft.resources.Identifier.withDefaultNamespace("textures/misc/underwater.png");

                    @Override
                    public net.minecraft.resources.Identifier getRenderOverlayTexture(Minecraft mc) {
                        return OVERLAY;
                    }

                    @Override
                    public void modifyFogColor(
                            net.minecraft.client.Camera camera,
                            float partialTick,
                            net.minecraft.client.multiplayer.ClientLevel level,
                            int renderDistance,
                            float darkenWorldAmount,
                            org.joml.Vector4f fluidFogColor
                    ) {
                        fluidFogColor.set(0.47F, 0.55F, 0.78F, 1.0F);   // under the sea: its lavender middle tone
                    }

                    @Override
                    public void modifyFogRender(
                            net.minecraft.client.Camera camera,
                            net.minecraft.client.renderer.fog.environment.FogEnvironment environment,
                            float renderDistance,
                            float partialTick,
                            net.minecraft.client.renderer.fog.FogData fogData
                    ) {
                        fogData.environmentalStart = 1.0F;
                        fogData.environmentalEnd = 16.0F;
                    }
                }, com.pryuan.mcslime.registry.McSlimeFluids.SLIME_SEA_TYPE.get());
        });
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterFluidModelsEvent e) ->
                e.register(
                        new net.minecraft.client.renderer.block.FluidModel.Unbaked(
                                new net.minecraft.client.resources.model.sprite.Material(McSlimeMod.id("block/slime_sea_still")),
                                new net.minecraft.client.resources.model.sprite.Material(McSlimeMod.id("block/slime_sea_flow")),
                                null,
                                com.pryuan.mcslime.client.color.SlimeSeaTint.source(),
                                // teal-green near shore, purple deep: coloured per vertex so the depth colour blends smoothly
                                com.pryuan.mcslime.client.color.SlimeSeaTint.renderer()),
                        com.pryuan.mcslime.registry.McSlimeFluids.SLIME_SEA_STILL,
                        com.pryuan.mcslime.registry.McSlimeFluids.SLIME_SEA_FLOW));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent e) ->
        {
                e.register(com.pryuan.mcslime.McSlimeMod.id("vacpack"),
                        com.pryuan.mcslime.client.render.VacpackSpecialRenderer.Unbaked.MAP_CODEC);
                e.register(com.pryuan.mcslime.McSlimeMod.id("plort_outline"),
                        com.pryuan.mcslime.client.render.PlortOutlineSpecialRenderer.Unbaked.MAP_CODEC);
                e.register(com.pryuan.mcslime.McSlimeMod.id("plort_statue"),
                        com.pryuan.mcslime.client.render.PlortStatueSpecialRenderer.Unbaked.MAP_CODEC);
                e.register(com.pryuan.mcslime.McSlimeMod.id("ruin_slime_statue"),
                        com.pryuan.mcslime.client.render.RuinSlimeStatueSpecialRenderer.Unbaked.MAP_CODEC);
        });
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(ZoneMusicClient::onSelectMusic);
        NeoForge.EVENT_BUS.addListener(WeatherAudioClient::onPlaySound);
        NeoForge.EVENT_BUS.addListener(FootstepAudioClient::onPlaySound);
        NeoForge.EVENT_BUS.addListener(FootstepAudioClient::onJump);
        NeoForge.EVENT_BUS.addListener(EnvironmentAudioClient::onPlaySound);
        GeyserSoundClient.install();
        NeoForge.EVENT_BUS.addListener(WeatherSkyClient::onComputeFogColor);
        NeoForge.EVENT_BUS.addListener(WeatherSkyClient::onRenderFog);
        NeoForge.EVENT_BUS.addListener(VacpackEquipClient::onClientTickPre);
        NeoForge.EVENT_BUS.addListener(VacpackEquipClient::onScroll);
        NeoForge.EVENT_BUS.addListener(VacpackEquipClient::onInteractionKey);
        NeoForge.EVENT_BUS.addListener(VacpackEquipClient::onRenderGuiLayer);
        NeoForge.EVENT_BUS.addListener(SiloHeldClick::onMouse);
        NeoForge.EVENT_BUS.addListener(SiloHeldClick::onKey);
        NeoForge.EVENT_BUS.addListener(SiloHeldClick::onUse);
        NeoForge.EVENT_BUS.addListener(MessagePopup::onRenderGuiLayer);
        NeoForge.EVENT_BUS.addListener(MessagePopup::onBossBar);
        NeoForge.EVENT_BUS.addListener(VacpackEquipClient::onScreenRender);
        NeoForge.EVENT_BUS.addListener(VacpackHandAnimator::onRenderHand);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.CoreFightRenderer::onOutline);   // no frame on the last battle's props
        com.pryuan.mcslime.McSlimeClientBridge.install(
                DervishCycloneSound::playFor,
                VacpackHandAnimator::triggerShoot);
        com.pryuan.mcslime.entity.slime.BaseSlimeEntity.CLIENT_DERVISH_SOUND = com.pryuan.mcslime.McSlimeClientBridge::playDervishSound;
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.CorralZoneRenderer::onSubmitCustomGeometry);
        // the rising portal's grit: small grains that settle in about half a second
        com.pryuan.mcslime.block.StoryPortalRisingBlockEntity.grit = (lv, x, y, z, xd, yd, zd, state) -> {
            if (!(lv instanceof net.minecraft.client.multiplayer.ClientLevel cl)) return;
            var p = new net.minecraft.client.particle.TerrainParticle(cl, x, y, z, xd, yd, zd, state);
            p.setParticleSpeed(xd, yd, zd);
            p.setLifetime(8 + cl.getRandom().nextInt(5));
            net.minecraft.client.Minecraft.getInstance().particleEngine.add(p.scale(0.55F));
        };
        // a Gordo's burst flash: a soft round glow in its colours, no hard edge (reviewer, #82)
        com.pryuan.mcslime.entity.slime.GordoSlimeEntity.clientBurstFx = g -> {
            int rgb = g.getSpecies().getOuterColor();   // the Gordo's colour, half way to white
            float r = 0.5F + 0.5F * ((rgb >> 16) & 255) / 255F, gr = 0.5F + 0.5F * ((rgb >> 8) & 255) / 255F, b = 0.5F + 0.5F * (rgb & 255) / 255F;
            g.level().addParticle(net.minecraft.core.particles.ColorParticleOption.create(
                    com.pryuan.mcslime.registry.McSlimeParticles.BURST_HALO.get(), r, gr, b),
                    true, true, g.getX(), g.getY() + g.getBbHeight() * 0.5, g.getZ(), Math.max(1.5, g.getBbWidth()), 0, 0);
        };
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.ZoningPreviewRenderer::onSubmitCustomGeometry);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.dimension.LabyrinthSkyAndFogRenderer::onComputeFogColor);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.dimension.LabyrinthSkyAndFogRenderer::onRenderFog);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.ArchipelagoFog::onRenderFog);   // route A island haze (terrain session)
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.CameraShakeView::onComputeCameraAngles);   // a great bell shakes the view of everybody near it
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.dimension.LabyrinthSkyAndFogRenderer::onSubmitCustomGeometry);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.dimension.LabyrinthRoadClouds::onSubmitCustomGeometry);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.dimension.RadiantBeamRenderer::onSubmitCustomGeometry);
        // Grey Labyrinth soft light: per-zone grading, soft bloom and vignette as a post effect (MCSLIME_SOFT_LIGHT=0 turns it off)
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.dimension.LabyrinthSoftLightRenderer::onRenderFramePre);
        // 光影 session: the overworld's soft light and god rays (overworld only; MCSLIME_OW_LIGHT=0 turns it off)
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.overworld.OverworldLightRenderer::onRenderFramePre);
        // 光影 session: the overworld sky (SR2's blue night, pink-peach sunsets; MCSLIME_OW_SKY=0 turns it off). The fog colour
        // runs before WeatherSkyClient's (HIGH), so its pollen / aurora tints still blend over it.
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.overworld.OverworldSkyRenderer::onRenderFramePre);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, com.pryuan.mcslime.client.overworld.OverworldSkyRenderer::onComputeFogColor);
        // Rainbow Fields GPU grass blades (scan on chunk build, upload before the frame, draw in the solid pass)
        modEventBus.addListener(com.pryuan.mcslime.client.render.grass.GrassBladePipeline::onRegisterPipelines);
        // the Impossible Sky's gradient sky dome (Grey Labyrinth custom skybox; draws nothing in the other zones)
        modEventBus.addListener(com.pryuan.mcslime.client.dimension.LabyrinthSkyDome::onRegisterPipelines);
        modEventBus.addListener(com.pryuan.mcslime.client.dimension.LabyrinthRoadClouds::onRegisterPipelines);
        modEventBus.addListener(com.pryuan.mcslime.client.dimension.LabyrinthSkyDome::onRegisterRenderers);
        modEventBus.addListener(com.pryuan.mcslime.client.render.grass.GrassTuftModels::onModifyBakingResult);
        modEventBus.addListener(com.pryuan.mcslime.client.render.PortalRingModels::onModifyBakingResult);
        // the round bronze frames run on into what they meet, and straight on into their legs
        modEventBus.addListener(com.pryuan.mcslime.client.render.BrassRingModels::onRegisterStandalone);
        modEventBus.addListener(com.pryuan.mcslime.client.render.BrassRingModels::onModifyBakingResult);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.GrassBladeRenderer::onAddSectionGeometry);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.GrassBladeRenderer::onPrepareRenderBuffers);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.GrassBladeRenderer::onAfterOpaqueBlocks);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.GrassBladeRenderer::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.GrassBladeRenderer::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.GrassBladeRenderer::onClientTick);
        // the stone over the copper gate's and the vault doors' round top, like the wall beside them
        modEventBus.addListener(com.pryuan.mcslime.client.model.DoorArchModel::onModifyBakingResult);
        modEventBus.addListener(com.pryuan.mcslime.client.render.GlowRenderTypes::onRegisterPipelines);
        // the unstable walls' film, one sheet over a whole wall (same stages)
        modEventBus.addListener(com.pryuan.mcslime.client.render.UnstableFilm::onRegisterPipelines);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.UnstableFilm::onAddSectionGeometry);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.UnstableFilm::onPrepareRenderBuffers);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.UnstableFilm::onAfterOpaqueBlocks);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.UnstableFilm::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.UnstableFilm::onLevelUnload);
        // the Prisma Core's body, one draw from the graphics card's own memory (same stages)
        modEventBus.addListener(com.pryuan.mcslime.client.render.PrismaCoreRenderer::onRegisterPipelines);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.PrismaCoreRenderer::onPrepareRenderBuffers);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.PrismaCoreRenderer::onAfterOpaqueBlocks);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.PrismaCoreRenderer::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.PrismaCoreRenderer::onOutline);
        // the walls of rainbow flames; which burn is told to RainbowFlames.burn
        modEventBus.addListener(com.pryuan.mcslime.client.render.RainbowFlames::onRegisterPipelines);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.RainbowFlames::onClientTick);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.RainbowFlames::onSubmitCustomGeometry);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.RainbowFlames::onLevelUnload);
        // garden crops sway a little in the wind (same scan / upload / draw stages as the grass blades)
        modEventBus.addListener(com.pryuan.mcslime.client.render.grass.SwayingPlants::onRegisterPipelines);
        modEventBus.addListener(com.pryuan.mcslime.client.render.grass.SwayingPlants::onModifyBakingResult);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.SwayingPlants::onAddSectionGeometry);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.SwayingPlants::onPrepareRenderBuffers);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.SwayingPlants::onAfterOpaqueBlocks);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.SwayingPlants::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.SwayingPlants::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.client.render.grass.SwayingPlants::onRightClickBlock);   // bone meal: the next stage shows at once
        // the fruit trees' leaves and trunks take their shape from each other (HIGH: before SwayingPlants takes the fruit's models apart)
        modEventBus.addListener(com.pryuan.mcslime.client.render.tree.FruitTrees::onRegisterStandalone);
        modEventBus.addListener(net.neoforged.bus.api.EventPriority.HIGH, com.pryuan.mcslime.client.render.tree.FruitTrees::onModifyBakingResult);
        com.pryuan.mcslime.client.render.tree.WildTrees.register(modEventBus);   // the wild trees' leaves likewise, outside the labyrinth
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        com.pryuan.mcslime.item.VacpackItem.clientOnShoot = VacpackHandAnimator::triggerShoot;
        ClientScreenOpener.openPouch = () -> Minecraft.getInstance().gui.setScreen(new EmeraldPouchScreen());
        ClientScreenOpener.openSlimepedia = () -> Minecraft.getInstance().gui.setScreen(new SlimepediaScreen());
        ClientScreenOpener.openRefinery = pos -> Minecraft.getInstance().gui.setScreen(new RefineryScreen(pos));
        ClientScreenOpener.openNearestCorral = () -> {
            var player = Minecraft.getInstance().player;
            if (player == null) return false;
            com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone best = null;
            double bestD = 3.0;
            for (var z : com.pryuan.mcslime.client.render.CorralZoneClientCache.getZones()) {
                if (Math.abs(player.getY() - z.baseY()) > 8) continue;
                double d = com.pryuan.mcslime.ranch.CorralZoneSavedData.isInsideHorizontally(z, player.getX(), player.getZ())
                        ? 0.0 : com.pryuan.mcslime.ranch.CorralZoneSavedData.distanceToWall(z, player.getX(), player.getZ());
                if (d <= bestD) { bestD = d; best = z; }
            }
            if (best == null) return false;
            Minecraft.getInstance().gui.setScreen(new com.pryuan.mcslime.client.screen.RanchMenuScreen(best.id()));
            return true;
        };
        ClientScreenOpener.openRanchMenu = () -> {
            if (com.pryuan.mcslime.client.screen.RanchMenuScreen.standingGardenCenter() != null) {
                Minecraft.getInstance().gui.setScreen(new com.pryuan.mcslime.client.screen.RanchMenuScreen(null));
                return;
            }
            if (!ClientScreenOpener.openNearestCorral.getAsBoolean()) {
                Minecraft.getInstance().gui.setScreen(new com.pryuan.mcslime.client.screen.RanchMenuScreen(null));
            }
        };
    }

    private void onRegisterBlockTintSources(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(
                java.util.List.of(com.pryuan.mcslime.client.color.RainbowGrassColor.grassBlockTintSource()),
                com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_GRASS_BLOCK.get()
        );
        event.register(
                java.util.List.of(com.pryuan.mcslime.client.color.RainbowGrassColor.shortGrassTintSource()),
                com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_SHORT_GRASS.get()
        );
        event.register(
                java.util.List.of(com.pryuan.mcslime.client.color.RainbowGrassColor.tallGrassTintSource()),
                com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_TALL_GRASS.get()
        );
        // 礦脈底座與間歇泉外殼：腳下方塊的顏色＋礦種顏色（2026-12-10）
        event.register(
                java.util.List.of(com.pryuan.mcslime.client.color.NodeGroundTint.source()),
                com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_MINERAL.get(),
                com.pryuan.mcslime.registry.McSlimeBlocks.RESOURCE_NODE_GEYSER.get()
        );
    }

    private void onRegisterParticles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.EMBER.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.EMBER);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.BOOM_SPARK.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.BOOM_SPARK);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.SHOCKWAVE.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.SHOCKWAVE);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.RAD_MOTE.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.RAD_MOTE);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.CRYSTAL_GLINT.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.CRYSTAL_GLINT);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.PETAL.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.PETAL);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.WIND.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.WIND);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.QUANTUM.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.QUANTUM);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.DREAM.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.DREAM);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.HONEY_DRIP.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.HONEY_DRIP);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.GLOW.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.GLOW);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.LED_GLINT.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.LED_GLINT);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.FEATHER.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.FEATHER);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.SPARK.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.SPARK);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.CLOUD.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.CLOUD);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.WISP.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.WISP);
        using(event, com.pryuan.mcslime.registry.McSlimeParticles.WATER_SPRAY.get(), com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.WATER_SPRAY);
        event.registerSpriteSet(com.pryuan.mcslime.registry.McSlimeParticles.VAC_SWIRL.get(),
                com.pryuan.mcslime.client.particle.VacSwirlParticle.Provider::new);
        event.registerSpriteSet(com.pryuan.mcslime.registry.McSlimeParticles.BURST_HALO.get(),
                com.pryuan.mcslime.client.particle.SlimeFxParticle.HaloProvider::new);
        event.registerSpriteSet(com.pryuan.mcslime.registry.McSlimeParticles.GOO.get(),
                com.pryuan.mcslime.client.particle.SlimeFxParticle.GooProvider::new);
        event.registerSpriteSet(com.pryuan.mcslime.registry.McSlimeParticles.DUST.get(),
                sprites -> new com.pryuan.mcslime.client.particle.SlimeFxParticle.TintedProvider(sprites, com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.DUST));
        event.registerSpriteSet(com.pryuan.mcslime.registry.McSlimeParticles.CHIP.get(),
                sprites -> new com.pryuan.mcslime.client.particle.SlimeFxParticle.TintedProvider(sprites, com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind.CHIP));
        event.registerSpriteSet(com.pryuan.mcslime.registry.McSlimeParticles.DAZED_STAR.get(),
                com.pryuan.mcslime.client.particle.DazedStarParticle.Provider::new);
        event.registerSpriteSet(com.pryuan.mcslime.registry.McSlimeParticles.RADIANT_STAR.get(),
                sprites -> new com.pryuan.mcslime.client.particle.RadiantParticle.Provider(sprites, com.pryuan.mcslime.client.particle.RadiantParticle.Kind.STAR));
        event.registerSpriteSet(com.pryuan.mcslime.registry.McSlimeParticles.RADIANT_DOT.get(),
                sprites -> new com.pryuan.mcslime.client.particle.RadiantParticle.Provider(sprites, com.pryuan.mcslime.client.particle.RadiantParticle.Kind.DOT));
        event.registerSpriteSet(com.pryuan.mcslime.registry.McSlimeParticles.RADIANT_SPLAT.get(),
                sprites -> new com.pryuan.mcslime.client.particle.RadiantParticle.Provider(sprites, com.pryuan.mcslime.client.particle.RadiantParticle.Kind.SPLAT));
        event.registerSpriteSet(com.pryuan.mcslime.registry.McSlimeParticles.RADIANT_RING.get(),
                sprites -> new com.pryuan.mcslime.client.particle.RadiantParticle.Provider(sprites, com.pryuan.mcslime.client.particle.RadiantParticle.Kind.RING));
    }

    private static void using(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event,
                              net.minecraft.core.particles.SimpleParticleType type,
                              com.pryuan.mcslime.client.particle.SlimeFxParticle.Kind kind) {
        event.registerSpriteSet(type, sprites -> new com.pryuan.mcslime.client.particle.SlimeFxParticle.Provider(sprites, kind));
    }

    private void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ExtraEntityRenderers.CHICKEN_LAYER_LOCATION, ExtraEntityRenderers.SRChickenModel::createBodyLayer);
        com.pryuan.mcslime.client.render.SRChickenRenderer.ADULT_LAYERS.forEach((variant, layer) ->
                event.registerLayerDefinition(layer,
                        () -> com.pryuan.mcslime.client.render.SRChickenRenderer.SRAdultChickenModel.createLayer(variant)));
        com.pryuan.mcslime.client.render.SRChickenRenderer.CHICK_LAYERS.forEach((variant, layer) ->
                event.registerLayerDefinition(layer,
                        () -> com.pryuan.mcslime.client.render.SRChickenRenderer.createChickLayer(variant)));
    }

    private void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(McSlimeEntities.PINK_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.GIGI.get(), com.pryuan.mcslime.client.render.GigiRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.HONEY_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.PUDDLE_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.TABBY_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.ROCK_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.PHOSPHOR_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.COTTON_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.ANGLER_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.BATTY_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.FLUTTER_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.RINGTAIL_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.BOOM_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.RAD_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.CRYSTAL_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.HUNTER_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.FIRE_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.QUANTUM_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.DERVISH_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.TANGLE_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.MOSAIC_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.SABER_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.YOLKY_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.TWIN_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.SLOOMBER_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.SHADOW_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.HYPER_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.GOLD_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.LUCKY_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.LARGO_SLIME.get(), com.pryuan.mcslime.client.render.SlimeBodyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.GORDO_SLIME.get(), ExtraEntityRenderers.GordoRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.TARR_SLIME.get(), ExtraEntityRenderers.TarrRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.SLIME_TOY.get(), ExtraEntityRenderers.ToyRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.HEN_HEN.get(), com.pryuan.mcslime.client.render.SRChickenRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.ROOSTRO.get(), com.pryuan.mcslime.client.render.SRChickenRenderer::new);
        event.registerEntityRenderer(McSlimeEntities.CHICKADOO.get(), com.pryuan.mcslime.client.render.SRChickenRenderer::new);
        McSlimeEntities.EXTRA_CHICKENS.values().forEach(holder ->
                event.registerEntityRenderer(holder.get(), com.pryuan.mcslime.client.render.SRChickenRenderer::new));
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.PLORT_MARKET_DISPLAY.get(),
                com.pryuan.mcslime.client.render.PlortMarketDisplayRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.DYNAMIC_ZONE_DEVICE.get(),
                com.pryuan.mcslime.client.render.DynamicZoneDeviceRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.GARDEN_DOME.get(),
                com.pryuan.mcslime.client.render.GardenDomeRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.CRYSTAL_SPIKE.get(),
                com.pryuan.mcslime.client.render.CrystalSpikeRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.INCINERATOR.get(),
                com.pryuan.mcslime.client.render.IncineratorRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.PLORT_DOOR.get(),
                com.pryuan.mcslime.client.render.PlortDoorRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.TREASURE_POD.get(),
                com.pryuan.mcslime.client.render.TreasurePodRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.SILO.get(),
                com.pryuan.mcslime.client.render.SiloRenderer::new
        );
        // 資源節點會動的部分（模型材質 session）
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.RESOURCE_NODE.get(),
                com.pryuan.mcslime.client.render.ResourceNodeRenderer::new
        );
        // 和諧鐘擺動、Prisma 核心獎盃鑽石（模型材質 session 第三批）
        // Grey Labyrinth windmill blades (材質 session, entry routes)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.LABYRINTH_WINDMILL_HUB.get(),
                com.pryuan.mcslime.client.render.LabyrinthWindmillRenderer::new
        );
        // Grey Labyrinth water gates, SR2's and our round one (光影 session)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.LABYRINTH_WATER_GATE.get(),
                com.pryuan.mcslime.client.render.LabyrinthWaterGateRenderer::new
        );
        // Grey Labyrinth handwheel valves (光影 session)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.LABYRINTH_PIPE_VALVE.get(),
                com.pryuan.mcslime.client.render.LabyrinthValveRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.HARMONIZER.get(),
                com.pryuan.mcslime.client.render.HarmonizerRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.PRISMA_CORE_TROPHY.get(),
                com.pryuan.mcslime.client.render.PrismaCoreTrophyRenderer::new
        );
        // the walk-through stabilizing gate's turning ring and rollers, its haze and its stars (textures/models, 2026-12-24)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.LABYRINTH_STABILIZING_GATE.get(),
                com.pryuan.mcslime.client.render.LabyrinthStabilizingGateRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.LABYRINTH_BIG_BELL.get(),
                com.pryuan.mcslime.client.render.LabyrinthBigBellRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.CORE_FIGHT_PROP.get(),
                com.pryuan.mcslime.client.render.CoreFightRenderer::new
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.PRISMA_CORE.get(),
                com.pryuan.mcslime.client.render.PrismaCoreRenderer::new
        );
        // the unstable portal's ball of golden light
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.UNSTABLE_PORTAL.get(),
                com.pryuan.mcslime.client.render.UnstablePortalRenderer::new
        );
        // 地圖資料節點：石座上的全息晶體與地圖圓盤（材質 session，2026-12-10）
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.MAP_DATA_NODE.get(),
                com.pryuan.mcslime.client.render.MapDataNodeRenderer::new
        );
        // route A spawn plateau guide beacon (terrain session)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.GUIDE_BEACON.get(),
                com.pryuan.mcslime.client.render.GuideBeaconRenderer::new
        );
        // 開關台（portal_switch）啟動的彩虹光帶、鏡面白光與光暈（材質 session，2026-12-11）
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.PORTAL_SWITCH.get(),
                com.pryuan.mcslime.client.render.PortalSwitchRenderer::new
        );
        // 島際傳送門（story_portal）啟動時的光柱（模型材質 session，2026-12-09）
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.STORY_PORTAL.get(),
                com.pryuan.mcslime.client.render.StoryPortalRenderer::new
        );
        // a return portal rising out of its Gordo's dais: the stone sinks, the pad comes up (night audit session, 2026-12-11)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.STORY_PORTAL_RISING.get(),
                com.pryuan.mcslime.client.render.PortalRiseRenderer::new
        );
        // the plort statue's slime: a stone likeness of the slime whose plort opens it (terrain session, 2026-12-10)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.PLORT_STATUE.get(),
                com.pryuan.mcslime.client.render.PlortStatueRenderer::new
        );
        // the carved stone slimes that take no plort (sky buildings, 2026-12-22)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.RUIN_SLIME_STATUE.get(),
                com.pryuan.mcslime.client.render.RuinSlimeStatueRenderer::new
        );
        // the labyrinth geyser's water jet (sky buildings, 2026-12-22)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.LABYRINTH_GEYSER.get(),
                com.pryuan.mcslime.client.render.LabyrinthGeyserRenderer::new
        );
        // the barred copper gate on its way into the floor (sky buildings, 2026-12-23)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.LABYRINTH_COPPER_GATE.get(),
                com.pryuan.mcslime.client.render.LabyrinthCopperGateRenderer::new
        );
        // the Waterworks' steel gates (2026-12-25)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.WATERWORKS_GATE.get(),
                com.pryuan.mcslime.client.render.WaterworksGateRenderer::new
        );
        // the round door's leaf on its way into the wall under it (textures/models, 2026-12-24)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.LABYRINTH_ROUND_DOOR.get(),
                com.pryuan.mcslime.client.render.LabyrinthRoundDoorRenderer::new
        );
        // the leaf of a water gate in the Waterworks' tower
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.LABYRINTH_TOWER_GATE.get(),
                com.pryuan.mcslime.client.render.LabyrinthTowerGateRenderer::new
        );
        // tower D's round gem door while its stone turns and goes down (textures/models, 2026-12-24)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.LABYRINTH_TOWER_GEM_DOOR.get(),
                com.pryuan.mcslime.client.render.LabyrinthTowerGemDoorRenderer::new
        );
        // Player-crafted teleporters & home portals: spinning base ring + color-matched translucent warped teleport sphere
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.TELEPORTER.get(),
                com.pryuan.mcslime.client.render.PlayerTeleporterRenderer::forTeleporter
        );
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.HOME_PORTAL.get(),
                com.pryuan.mcslime.client.render.PlayerTeleporterRenderer::forHomePortal
        );
        // 光影 session: the Grey Labyrinth Portal (palette 9)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.GREY_LABYRINTH_PORTAL.get(),
                com.pryuan.mcslime.client.render.PlayerTeleporterRenderer::forGreyLabyrinthPortal
        );
        // the food put into a Gordo snare, on its plate (textures/models, 2026-12-25)
        event.registerBlockEntityRenderer(
                com.pryuan.mcslime.registry.McSlimeBlockEntities.GORDO_SNARE.get(),
                com.pryuan.mcslime.client.render.GordoSnareRenderer::new
        );
    }

    private void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(KEY_CATEGORY);
        event.register(KEY_VAC_PREV);
        event.register(KEY_VAC_NEXT);
        event.register(KEY_VAC_SHOOT);
        event.register(KEY_OPEN_POUCH);
        event.register(KEY_VAC_EQUIP);
        event.register(KEY_VAC_PAGE);
        event.register(KEY_VAC_PULSE);
        event.register(KEY_EXPLORATION_JOURNAL);
        event.register(KEY_REGION_MAP);
    }

    private void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(McSlimeMod.id("vacpack_hud"), McSlimeHudOverlay::render);
        event.registerAboveAll(McSlimeMod.id("stat_bars"), StatBarsHud::render);
        event.registerAboveAll(McSlimeMod.id("target_info"), TargetInfoHud::render);
        event.registerAboveAll(McSlimeMod.id("exploration_hud"), com.pryuan.mcslime.client.exploration.ExplorationHudOverlay::render);
        event.registerAboveAll(McSlimeMod.id("resource_detector"), com.pryuan.mcslime.client.toy.ResourceDetectorClient::render);
        event.registerAboveAll(McSlimeMod.id("message_popup"), MessagePopup::render);   // after the cards it goes below
        // the SR2 teleport swirl covers everything, so it is registered last
        event.registerAboveAll(McSlimeMod.id("teleport_transition"), com.pryuan.mcslime.client.fx.TeleportTransition::render);
    }

    private static volatile java.lang.reflect.Method devCaptureTick;
    private static volatile boolean devCaptureChecked;

    private static void invokeDevCaptureIfEnabled(Minecraft mc) {
        String stage = System.getProperty("mcslime.captureStage",
                System.getenv().getOrDefault("MCSLIME_CAPTURE_STAGE", ""));
        if (stage.isEmpty()) return;
        if (!devCaptureChecked) {
            devCaptureChecked = true;
            try {
                Class<?> helper;
                try {
                    helper = Class.forName("com.pryuan.mcslime.client.StageCaptureHelper");
                } catch (ClassNotFoundException e) {
                    java.nio.file.Path devClasses = java.nio.file.Path.of("../build/classes/java/devClient").toAbsolutePath().normalize();
                    var ucl = new java.net.URLClassLoader(new java.net.URL[]{devClasses.toUri().toURL()}, McSlimeClient.class.getClassLoader());
                    helper = ucl.loadClass("com.pryuan.mcslime.client.StageCaptureHelper");
                }
                devCaptureTick = helper.getMethod("onClientTick", Minecraft.class);
            } catch (Throwable t) {
                McSlimeMod.LOGGER.warn("Dev StageCaptureHelper load failed", t);
                devCaptureTick = null;
            }
        }
        java.lang.reflect.Method m = devCaptureTick;
        if (m != null) {
            try {
                m.invoke(null, mc);
            } catch (Throwable t) {
                McSlimeMod.LOGGER.warn("Dev StageCaptureHelper tick failed", t);
            }
        }
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        invokeDevCaptureIfEnabled(mc);
        VacpackHandAnimator.onClientTick();
        com.pryuan.mcslime.client.toy.ResourceDetectorClient.onClientTick(mc);
        com.pryuan.mcslime.client.dimension.LabyrinthAtmosphereState.clientTick();
        com.pryuan.mcslime.client.dimension.LabyrinthRoadClouds.clientTick();
        WeatherSkyClient.onClientTick();
        WeatherAudioClient.onClientTick();
        ZoneAmbienceClient.onClientTick();
        ZoneMusicClient.onClientTick();
        FootstepAudioClient.onClientTick();
        EnvironmentAudioClient.onClientTick();
        GeyserSoundClient.onClientTick();
        LabyrinthAmbienceClient.onClientTick();
        FlameSoundClient.onClientTick();
        if (mc.player == null || mc.gui.screen() != null) return;
        while (KEY_VAC_PREV.consumeClick()) {
            ClientPacketDistributor.sendToServer(new McSlimeNetwork.VacpackActionPayload(0));
        }
        while (KEY_VAC_NEXT.consumeClick()) {
            ClientPacketDistributor.sendToServer(new McSlimeNetwork.VacpackActionPayload(1));
        }
        while (KEY_VAC_SHOOT.consumeClick()) {
            VacpackHandAnimator.triggerShoot();
            ClientPacketDistributor.sendToServer(new McSlimeNetwork.VacpackActionPayload(2));
        }
        while (KEY_VAC_EQUIP.consumeClick()) {
            ClientPacketDistributor.sendToServer(new McSlimeNetwork.VacpackActionPayload(3));
        }
        while (KEY_VAC_PULSE.consumeClick()) {
            if (mc.player != null && mc.player.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA).hasPulseWave()
                    && VacpackEquipClient.pulseReadyFrac() >= 1.0F) {
                VacpackEquipClient.markPulseUsed();
            }
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new McSlimeNetwork.VacpackActionPayload(7));
        }
        while (KEY_OPEN_POUCH.consumeClick()) {
            mc.gui.setScreen(new EmeraldPouchScreen());
        }
        while (KEY_EXPLORATION_JOURNAL.consumeClick()) {
            mc.gui.setScreen(new com.pryuan.mcslime.client.exploration.ExplorationJournalScreen());
        }
        while (KEY_REGION_MAP.consumeClick()) {
            mc.gui.setScreen(new com.pryuan.mcslime.client.map.RegionMapScreen());
        }
    }
}
