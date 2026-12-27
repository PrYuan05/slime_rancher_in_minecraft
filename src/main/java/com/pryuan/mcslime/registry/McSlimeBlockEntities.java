package com.pryuan.mcslime.registry;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.block.RefineryBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class McSlimeBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, McSlimeMod.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DynamicZoneBlockEntity>> DYNAMIC_ZONE_DEVICE =
            BLOCK_ENTITIES.register("dynamic_zone_device", () -> new BlockEntityType<>(
                    DynamicZoneBlockEntity::new,
                    McSlimeBlocks.SPRINKLER.get(),
                    McSlimeBlocks.PLORT_COLLECTOR.get(),
                    McSlimeBlocks.SCARECROW.get(),
                    McSlimeBlocks.HARVESTER.get(),
                    McSlimeBlocks.AUTO_FEEDER.get(),
                    McSlimeBlocks.SLIME_MUSIC_BOX.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RefineryBlockEntity>> REFINERY =
            BLOCK_ENTITIES.register("refinery", () -> new BlockEntityType<>(
                    RefineryBlockEntity::new,
                    McSlimeBlocks.REFINERY.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity>> PLORT_MARKET_DISPLAY =
            BLOCK_ENTITIES.register("plort_market_display", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity::new,
                    McSlimeBlocks.PLORT_MARKET_BOARD.get(),
                    McSlimeBlocks.PLORT_PRICE_SIGN.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.GardenDomeBlockEntity>> GARDEN_DOME =
            BLOCK_ENTITIES.register("garden_dome", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.GardenDomeBlockEntity::new,
                    McSlimeBlocks.GARDEN_DOME.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.CrystalSpikeBlockEntity>> CRYSTAL_SPIKE =
            BLOCK_ENTITIES.register("crystal_spike", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.CrystalSpikeBlockEntity::new,
                    McSlimeBlocks.CRYSTAL_SPIKE.get()
            ));
    // route A spawn plateau progression guide (terrain session)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.GuideBeaconBlockEntity>> GUIDE_BEACON =
            BLOCK_ENTITIES.register("guide_beacon", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.GuideBeaconBlockEntity::new,
                    McSlimeBlocks.GUIDE_BEACON.get()
            ));

    // 資源節點（兩格高；模型材質 session）：間歇泉液柱、蜂巢擺動與滴蜜由 ResourceNodeRenderer 畫
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.ResourceNodeBlockEntity>> RESOURCE_NODE =
            BLOCK_ENTITIES.register("resource_node", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.ResourceNodeBlockEntity::new,
                    McSlimeBlocks.RESOURCE_NODE_MINERAL.get(),
                    McSlimeBlocks.RESOURCE_NODE_GEYSER.get(),
                    McSlimeBlocks.RESOURCE_NODE_HIVE.get(),
                    McSlimeBlocks.RESOURCE_NODE_SUN_SAP.get()
            ));

    // 和諧鐘（敲擊時鐘身擺動）與 Prisma 核心獎盃（鑽石旋轉）：模型材質 session 第三批
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.HarmonizerBlockEntity>> HARMONIZER =
            BLOCK_ENTITIES.register("harmonizer", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.HarmonizerBlockEntity::new,
                    McSlimeBlocks.HARMONIZER_GOLD.get(),
                    McSlimeBlocks.HARMONIZER_BLUE.get(),
                    McSlimeBlocks.HARMONIZER_RED.get(),
                    McSlimeBlocks.HARMONIZER_VIOLET.get(),
                    McSlimeBlocks.HARMONIZER_EMERALD.get(),
                    McSlimeBlocks.LABYRINTH_BELL_LAMP.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.PrismaCoreTrophyBlockEntity>> PRISMA_CORE_TROPHY =
            BLOCK_ENTITIES.register("prisma_core_trophy", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.PrismaCoreTrophyBlockEntity::new,
                    McSlimeBlocks.PRISMA_CORE_TROPHY.get()
            ));

    /** The middle of the walk-through stabilizing gate: LabyrinthStabilizingGateRenderer draws its ring, rollers and light there. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthStabilizingGateBlockEntity>> LABYRINTH_STABILIZING_GATE =
            BLOCK_ENTITIES.register("labyrinth_stabilizing_gate", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LabyrinthStabilizingGateBlockEntity::new,
                    McSlimeBlocks.LABYRINTH_STABILIZING_GATE.get(),
                    McSlimeBlocks.LABYRINTH_STABILIZING_GATE_SMALL.get()
            ));

    /** The unstable portal: where its golden ball is drawn (UnstablePortalRenderer). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.UnstablePortalBlockEntity>> UNSTABLE_PORTAL =
            BLOCK_ENTITIES.register("unstable_portal", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.UnstablePortalBlockEntity::new,
                    McSlimeBlocks.UNSTABLE_PORTAL.get()
            ));

    // route A M2 (terrain session): the Refinery's home portal pair
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.HomePortalBlockEntity>> HOME_PORTAL =
            BLOCK_ENTITIES.register("home_portal", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.HomePortalBlockEntity::new,
                    McSlimeBlocks.HOME_PORTAL.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.TeleporterBlockEntity>> TELEPORTER =
            BLOCK_ENTITIES.register("teleporter", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.TeleporterBlockEntity::new,
                    McSlimeBlocks.TELEPORTER.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.IncineratorBlockEntity>> INCINERATOR =
            BLOCK_ENTITIES.register("incinerator", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.IncineratorBlockEntity::new,
                    McSlimeBlocks.INCINERATOR.get()
            ));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.GordoSnareBlockEntity>> GORDO_SNARE =
            BLOCK_ENTITIES.register("gordo_snare", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.GordoSnareBlockEntity::new,
                    McSlimeBlocks.NOVICE_GORDO_SNARE.get(), McSlimeBlocks.ADVANCED_GORDO_SNARE.get(), McSlimeBlocks.MASTER_GORDO_SNARE.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.SiloBlockEntity>> SILO =
            BLOCK_ENTITIES.register("silo", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.SiloBlockEntity::new,
                    McSlimeBlocks.SILO.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.SlimeBaitBlockEntity>> SLIME_BAIT =
            BLOCK_ENTITIES.register("slime_bait", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.SlimeBaitBlockEntity::new,
                    McSlimeBlocks.SLIME_BAIT.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.HydroTurretBlockEntity>> HYDRO_TURRET =
            BLOCK_ENTITIES.register("hydro_turret", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.HydroTurretBlockEntity::new,
                    McSlimeBlocks.HYDRO_TURRET.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.PortalSwitchBlockEntity>> PORTAL_SWITCH =
            BLOCK_ENTITIES.register("portal_switch", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.PortalSwitchBlockEntity::new,
                    McSlimeBlocks.PORTAL_SWITCH.get(),
                    McSlimeBlocks.LABYRINTH_PORTAL_SWITCH.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.StoryPortalBlockEntity>> STORY_PORTAL =
            BLOCK_ENTITIES.register("story_portal", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.StoryPortalBlockEntity::new,
                    McSlimeBlocks.STORY_PORTAL.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.StoryPortalRisingBlockEntity>> STORY_PORTAL_RISING =
            BLOCK_ENTITIES.register("story_portal_rising", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.StoryPortalRisingBlockEntity::new,
                    McSlimeBlocks.STORY_PORTAL_RISING.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.PlortStatueBlockEntity>> PLORT_STATUE =
            BLOCK_ENTITIES.register("plort_statue", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.PlortStatueBlockEntity::new,
                    McSlimeBlocks.PLORT_STATUE.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.PlortDoorBlockEntity>> PLORT_DOOR =
            BLOCK_ENTITIES.register("plort_door", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.PlortDoorBlockEntity::new,
                    McSlimeBlocks.PLORT_DOOR.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.MapDataNodeBlockEntity>> MAP_DATA_NODE =
            BLOCK_ENTITIES.register("map_data_node", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.MapDataNodeBlockEntity::new,
                    McSlimeBlocks.MAP_DATA_NODE.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LightSourceBlock.LightSourceBlockEntity>> LIGHT_SOURCE =
            BLOCK_ENTITIES.register("light_source", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LightSourceBlock.LightSourceBlockEntity::new,
                    McSlimeBlocks.LIGHT_SOURCE.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LightOrbBlockEntity>> LIGHT_ORB =
            BLOCK_ENTITIES.register("light_orb", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LightOrbBlockEntity::new,
                    McSlimeBlocks.LIGHT_ORB.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity>> SHADOW_SUNDIAL_DOOR =
            BLOCK_ENTITIES.register("shadow_sundial_door", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity::new,
                    McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.TreasurePodBlockEntity>> TREASURE_POD =
            BLOCK_ENTITIES.register("treasure_pod", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.TreasurePodBlockEntity::new,
                    McSlimeBlocks.TREASURE_POD.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.GordoBarrierBlockEntity>> GORDO_BARRIER =
            BLOCK_ENTITIES.register("gordo_barrier", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.GordoBarrierBlockEntity::new,
                    McSlimeBlocks.GORDO_BARRIER.get()
            ));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.VaultSealBlockEntity>> VAULT_SEAL =
            BLOCK_ENTITIES.register("vault_seal", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.VaultSealBlockEntity::new,
                    McSlimeBlocks.VAULT_SEAL_CORE.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.RainbowArchVeilBlockEntity>> RAINBOW_ARCH_VEIL =
            BLOCK_ENTITIES.register("rainbow_arch_veil", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.RainbowArchVeilBlockEntity::new,
                    McSlimeBlocks.RAINBOW_ARCH_VEIL.get(),
                    McSlimeBlocks.RAINBOW_LABYRINTH_STONE_BRICK_STAIRS.get(),
                    McSlimeBlocks.LABYRINTH_PRISM_CURTAIN.get()   // the gateways' curtain, lit by the same gate flag
            ));

    /** Grey Labyrinth windmill hub: only gives the turning blades a renderer (LabyrinthWindmillRenderer). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthWindmillHubBlockEntity>> LABYRINTH_WINDMILL_HUB =
            BLOCK_ENTITIES.register("labyrinth_windmill_hub", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LabyrinthWindmillHubBlockEntity::new,
                    McSlimeBlocks.LABYRINTH_WINDMILL_HUB.get()
            ));

    /** L6: the Sky's wheel window door, gone once its gate flag is set. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthWheelDoorBlockEntity>> LABYRINTH_WHEEL_DOOR =
            BLOCK_ENTITIES.register("labyrinth_wheel_door", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LabyrinthWheelDoorBlockEntity::new,
                    McSlimeBlocks.LABYRINTH_WHEEL_DOOR.get()
            ));

    /** 光影 session: the Grey Labyrinth Portal's owner and dwell tick. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.GreyLabyrinthPortalBlockEntity>> GREY_LABYRINTH_PORTAL =
            BLOCK_ENTITIES.register("grey_labyrinth_portal", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.GreyLabyrinthPortalBlockEntity::new,
                    McSlimeBlocks.GREY_LABYRINTH_PORTAL.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.ShadowPlortCollectorBlockEntity>> SHADOW_PLORT_COLLECTOR =
            BLOCK_ENTITIES.register("shadow_plort_collector", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.ShadowPlortCollectorBlockEntity::new,
                    McSlimeBlocks.SHADOW_PLORT_COLLECTOR.get()
            ));

    /** Grey Labyrinth handwheel valve: only gives the turning wheel a renderer (LabyrinthValveRenderer). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthPipeValveBlockEntity>> LABYRINTH_PIPE_VALVE =
            BLOCK_ENTITIES.register("labyrinth_pipe_valve", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LabyrinthPipeValveBlockEntity::new,
                    McSlimeBlocks.LABYRINTH_PIPE_VALVE.get()
            ));

    /** Grey Labyrinth water gates (both kinds): only gives them a renderer (LabyrinthWaterGateRenderer). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity>> LABYRINTH_WATER_GATE =
            BLOCK_ENTITIES.register("labyrinth_water_gate", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity::new,
                    McSlimeBlocks.LABYRINTH_WATER_GATE.get(),
                    McSlimeBlocks.LABYRINTH_WATER_DISC.get()
            ));

    /** The carved stone slimes that take no plort: their size and tilt (RuinSlimeStatueRenderer). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.RuinSlimeStatueBlockEntity>> RUIN_SLIME_STATUE =
            BLOCK_ENTITIES.register("ruin_slime_statue", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.RuinSlimeStatueBlockEntity::new,
                    McSlimeBlocks.RUIN_SLIME_STATUE_LAUGHING.get(),
                    McSlimeBlocks.RUIN_SLIME_STATUE_SMILING.get(),
                    McSlimeBlocks.RUIN_SLIME_STATUE_SLEEPING.get(),
                    McSlimeBlocks.RUIN_SLIME_STATUE_STARTLED.get(),
                    McSlimeBlocks.RUIN_SLIME_STATUE_SHATTERED.get(),
                    McSlimeBlocks.RUIN_SLIME_STATUE_CRACKED.get()
            ));

    /** Grey Labyrinth geyser: only gives its middle cell the water jet (LabyrinthGeyserRenderer). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity>> LABYRINTH_GEYSER =
            BLOCK_ENTITIES.register("labyrinth_geyser", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity::new,
                    McSlimeBlocks.LABYRINTH_GEYSER.get(), McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get()
            ));

    /** The barred copper gate's first cell: when it began to sink (LabyrinthCopperGateRenderer draws it on its way). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthCopperGateBlockEntity>> LABYRINTH_COPPER_GATE =
            BLOCK_ENTITIES.register("labyrinth_copper_gate", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LabyrinthCopperGateBlockEntity::new,
                    McSlimeBlocks.LABYRINTH_COPPER_GATE.get()
            ));

    /** The Waterworks' steel gates' first cell: when the gate began to sink (WaterworksGateRenderer draws the leaf). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.WaterworksGateBlockEntity>> WATERWORKS_GATE =
            BLOCK_ENTITIES.register("waterworks_gate", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.WaterworksGateBlockEntity::new,
                    McSlimeBlocks.WATERWORKS_GATE.get(), McSlimeBlocks.WATERWORKS_GATE_SMALL.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthBigBellBlockEntity>> LABYRINTH_BIG_BELL =
            BLOCK_ENTITIES.register("labyrinth_big_bell", () -> new BlockEntityType<>(com.pryuan.mcslime.block.LabyrinthBigBellBlockEntity::new, McSlimeBlocks.LABYRINTH_BIG_BELL.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.BellProgressBlockEntity>> BELL_PROGRESS =
            BLOCK_ENTITIES.register("bell_progress", () -> new BlockEntityType<>(com.pryuan.mcslime.block.BellProgressBlockEntity::new, McSlimeBlocks.LABYRINTH_PIPE_LIGHT.get()));

    /** A water gate's leaf in the Waterworks' tower: when it began to sink (LabyrinthTowerGateRenderer draws it). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthTowerGateBlockEntity>> LABYRINTH_TOWER_GATE =
            BLOCK_ENTITIES.register("labyrinth_tower_gate", () -> new BlockEntityType<>(com.pryuan.mcslime.block.LabyrinthTowerGateBlockEntity::new, McSlimeBlocks.LABYRINTH_TOWER_GATE.get()));

    /** The round door's and the bronze door's lowest middle cell: when its leaf began to sink (LabyrinthRoundDoorRenderer draws it on its way). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthRoundDoorBlockEntity>> LABYRINTH_ROUND_DOOR =
            BLOCK_ENTITIES.register("labyrinth_round_door", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LabyrinthRoundDoorBlockEntity::new,
                    McSlimeBlocks.LABYRINTH_ROUND_DOOR.get(), McSlimeBlocks.LABYRINTH_BRONZE_DOOR.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.LabyrinthTowerGemDoorBlockEntity>> LABYRINTH_TOWER_GEM_DOOR =
            BLOCK_ENTITIES.register("labyrinth_tower_gem_door", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.LabyrinthTowerGemDoorBlockEntity::new,
                    McSlimeBlocks.LABYRINTH_TOWER_GEM_DOOR.get()
            ));

    /** What of the last battle in the Prisma Core hall moves (CoreFightRenderer): the growths, the balls of water, the sprinkler and the barrier. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.CoreFightPropBlockEntity>> CORE_FIGHT_PROP =
            BLOCK_ENTITIES.register("core_fight_prop", () -> new BlockEntityType<>(
                    com.pryuan.mcslime.block.CoreFightPropBlockEntity::new,
                    McSlimeBlocks.CORE_TARR_GROWTH.get(), McSlimeBlocks.CORE_WATER_STAND.get(), McSlimeBlocks.CORE_SPRINKLER.get()
            ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.GigiProjectorBlockEntity>> GIGI_PROJECTOR =
            BLOCK_ENTITIES.register("gigi_projector", () -> new BlockEntityType<>(com.pryuan.mcslime.block.GigiProjectorBlockEntity::new, McSlimeBlocks.GIGI_PROJECTOR.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.pryuan.mcslime.block.PrismaCoreBlockEntity>> PRISMA_CORE =
            BLOCK_ENTITIES.register("prisma_core", () -> new BlockEntityType<>(com.pryuan.mcslime.block.PrismaCoreBlockEntity::new, McSlimeBlocks.PRISMA_CORE.get()));

    private McSlimeBlockEntities() {}
}
