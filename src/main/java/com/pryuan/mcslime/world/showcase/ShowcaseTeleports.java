package com.pryuan.mcslime.world.showcase;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import com.pryuan.mcslime.world.archipelago.SpawnPlateau;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The showcase's teleport destinations ({@code /mcslime showcase tp <id>}): every island zone, every story structure,
 * the portal network's fixed spots, the Grey Labyrinth's entries, zones and pads, and {@code home} (the showcase
 * plaza). Everything goes to the real generated world, so features and storylines can be checked where they live.
 */
public final class ShowcaseTeleports {
    private ShowcaseTeleports() {}

    /** Anchor id (progression saved data) of the showcase plaza's stand point. */
    public static final String HOME_ANCHOR = "showcase:home";
    /** Where zone and structure searches start: the archipelago is centred on the world origin. */
    private static final BlockPos SEARCH_FROM = new BlockPos(0, 64, 0);

    /** A destination: id for the command, hub row, sign title and up to three lines of what to check there. */
    public record Dest(String id, String row, Component title, List<String> info) {}

    /** All destinations in hub order (rows: zones, story, waypoints, labyrinth). */
    public static List<Dest> all(MinecraftServer server) {
        List<Dest> out = new ArrayList<>();
        var biomes = server.registryAccess().lookupOrThrow(Registries.BIOME);
        // island zones: every mcslime biome of the overworld archipelago
        biomes.listElements()
                .filter(h -> h.key().identifier().getNamespace().equals(McSlimeMod.MODID))
                .filter(h -> !h.key().identifier().getPath().startsWith("labyrinth_"))
                .sorted((a, b) -> a.key().identifier().getPath().compareTo(b.key().identifier().getPath()))
                .forEach(h -> {
                    String path = h.key().identifier().getPath();
                    out.add(new Dest("zone/" + path, "Zones", Component.translatable("biome.mcslime." + path),
                            info("slimes: " + speciesIn(h), "weather, nature")));
                });
        out.add(new Dest("spawn", "Zones", Component.literal("Spawn plateau"),
                info("guide beacon,", "3 portal niches", "(home ranch)")));
        // story structures
        server.registryAccess().lookupOrThrow(Registries.STRUCTURE).listElements()
                .filter(h -> h.key().identifier().getNamespace().equals(McSlimeMod.MODID))
                .filter(h -> h.key().identifier().getPath().startsWith("story_"))
                .sorted((a, b) -> a.key().identifier().getPath().compareTo(b.key().identifier().getPath()))
                .forEach(h -> {
                    String path = h.key().identifier().getPath().substring("story_".length());
                    out.add(new Dest("story/" + path, "Story", Component.literal(prettyStory(path)),
                            info(zoneOfPrefix(path), "story set piece:", "gordo/portal/door")));
                });
        // portal network spots (route A): where the switch portals land and the plateau pads' far ends
        out.add(new Dest("spot/ember_arrival", "Waypoints", Component.literal("Ember arrival"),
                info("switch portal", "landing (EV)")));
        out.add(new Dest("spot/starlight_arrival", "Waypoints", Component.literal("Starlight arrival"),
                info("switch portal", "landing (SS)")));
        for (PortalNetwork.Pad pad : PortalNetwork.PLATEAU_PADS) {
            String n = pad.linkId().replace("portal:", "");
            out.add(new Dest("spot/" + n, "Waypoints", Component.literal(pretty(n)),
                    info("niche pad far end", pad.unlockFlag())));
        }
        out.add(new Dest("spot/guide_beacon", "Waypoints", Component.literal("Guide beacon"),
                info("progression", "beacon")));
        // the Grey Labyrinth
        out.add(new Dest("lab/lava_entry", "Labyrinth", Component.literal("Lava Depths gate"),
                info("EV Boom gate", "arrival cave")));
        out.add(new Dest("lab/water_entry", "Labyrinth", Component.literal("Waterworks gate"),
                info("SS Flutter rift", "arrival cave")));
        out.add(new Dest("lab/sky_landing", "Labyrinth", Component.literal("Sky portal landing"),
                info("Grey Labyrinth", "Portal gadget end")));
        out.add(new Dest("lab/prisma_core", "Labyrinth", Component.literal("Prisma Core"),
                info("Gigi hologram,", "console, trophy")));
        for (LabyrinthZone z : LabyrinthZone.values()) {
            String biome = labyrinthBiome(z);
            Holder<Biome> h = biome == null ? null
                    : biomes.get(ResourceKey.create(Registries.BIOME, McSlimeMod.id(biome))).map(r -> (Holder<Biome>) r).orElse(null);
            out.add(new Dest("lab/zone_" + z.name().toLowerCase(Locale.ROOT), "Labyrinth",
                    biome != null ? Component.translatable("biome.mcslime." + biome) : Component.literal(z.name()),
                    info("slimes: " + (h == null ? "-" : speciesIn(h)))));
        }
        out.add(new Dest("lab/sloomber_pad", "Labyrinth", Component.literal("Sloomber Gordo"),
                info("Dream Land north", "return pad")));
        out.add(new Dest("lab/twin_pad", "Labyrinth", Component.literal("Twin Gordo"),
                info("bridge 3 island", "return pad")));
        return out;
    }

    /** Every destination id plus {@code home}, for command suggestions. */
    public static List<String> ids(MinecraftServer server) {
        List<String> ids = new ArrayList<>();
        ids.add("home");
        for (Dest d : all(server)) ids.add(d.id());
        return ids;
    }

    // ------------------------------------------------------------------ teleporting

    /** Teleports {@code player} to destination {@code id}; reports success or failure to them. */
    public static boolean teleport(ServerPlayer player, String id) {
        MinecraftServer server = player.level().getServer();
        if (server == null) return false;
        ServerLevel overworld = server.overworld();
        try {
            if (id.equals("home")) return home(player);
            if (id.equals("spawn")) return toSurface(player, overworld, 0, 0, "spawn plateau");
            if (id.startsWith("zone/")) return toBiome(player, overworld, id.substring(5));
            if (id.startsWith("story/")) return toStructure(player, overworld, "story_" + id.substring(6));
            if (id.startsWith("spot/")) return toSpot(player, overworld, id.substring(5));
            if (id.startsWith("lab/")) return toLabyrinth(player, id.substring(4));
        } catch (RuntimeException e) {
            McSlimeMod.LOGGER.warn("showcase teleport {} failed", id, e);
            fail(player, "Teleport to " + id + " failed: " + e.getMessage());
            return false;
        }
        fail(player, "Unknown showcase destination: " + id);
        return false;
    }

    private static boolean home(ServerPlayer player) {
        ServerLevel any = player.level().getServer().overworld();
        Optional<GlobalPos> home = ProgressionSavedData.get(any).getAnchor(HOME_ANCHOR);
        if (home.isEmpty()) {
            fail(player, "No showcase built yet: run /mcslime showcase first.");
            return false;
        }
        ServerLevel level = player.level().getServer().getLevel(home.get().dimension());
        if (level == null) return false;
        BlockPos p = home.get().pos();
        level.getChunk(p.getX() >> 4, p.getZ() >> 4);
        go(player, level, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 180.0F);
        player.sendSystemMessage(Component.literal("Back at the showcase plaza.").withStyle(ChatFormatting.GREEN));
        return true;
    }

    private static boolean toBiome(ServerPlayer player, ServerLevel overworld, String path) {
        Identifier target = McSlimeMod.id(path);
        var found = overworld.findClosestBiome3d(h -> h.is(ResourceKey.create(Registries.BIOME, target)),
                SEARCH_FROM, 6400, 32, 64);
        if (found == null) {
            fail(player, "Biome " + target + " not found within 6400 blocks of 0,0 (is this an archipelago world?)");
            return false;
        }
        BlockPos p = found.getFirst();
        return toSurface(player, overworld, p.getX(), p.getZ(), target.toString());
    }

    private static boolean toStructure(ServerPlayer player, ServerLevel overworld, String path) {
        var reg = overworld.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Optional<? extends Holder<Structure>> holder = reg.get(ResourceKey.create(Registries.STRUCTURE, McSlimeMod.id(path)));
        if (holder.isEmpty()) {
            fail(player, "No structure " + path);
            return false;
        }
        var found = overworld.getChunkSource().getGenerator()
                .findNearestMapStructure(overworld, HolderSet.direct(holder.get()), SEARCH_FROM, 200, false);
        if (found == null) {
            fail(player, "Structure " + path + " not found near the archipelago (is this an archipelago world?)");
            return false;
        }
        BlockPos p = found.getFirst();
        int x = p.getX(), z = p.getZ();
        String extra = "";
        StructureStart start = overworld.getChunk(p.getX() >> 4, p.getZ() >> 4).getStartForStructure(holder.get().value());
        if (start != null && start.isValid()) {
            BoundingBox bb = start.getBoundingBox();
            x = (bb.minX() + bb.maxX()) / 2;
            z = (bb.minZ() + bb.maxZ()) / 2;
            extra = " box " + bb.minX() + "," + bb.minY() + "," + bb.minZ() + " -> " + bb.maxX() + "," + bb.maxY() + "," + bb.maxZ();
        }
        return toSurface(player, overworld, x, z, path + extra);
    }

    private static boolean toSpot(ServerPlayer player, ServerLevel overworld, String name) {
        BlockPos p = switch (name) {
            case "ember_arrival" -> PortalNetwork.EMBER_ARRIVAL;
            case "starlight_arrival" -> PortalNetwork.STARLIGHT_ARRIVAL;
            case "guide_beacon" -> new BlockPos(SpawnPlateau.BEACON_X, 80, SpawnPlateau.BEACON_Z + 3);
            default -> {
                for (PortalNetwork.Pad pad : PortalNetwork.PLATEAU_PADS)
                    if (pad.linkId().replace("portal:", "").equals(name)) yield pad.fallback();
                yield null;
            }
        };
        if (p == null) {
            fail(player, "Unknown spot " + name);
            return false;
        }
        BlockPos safe = standNear(overworld, p, 12, 24);
        if (safe == null) return toSurface(player, overworld, p.getX(), p.getZ(), name);
        go(player, overworld, safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, player.getYRot());
        arrived(player, name + " (" + safe.getX() + ", " + safe.getY() + ", " + safe.getZ() + ")");
        return true;
    }

    private static boolean toLabyrinth(ServerPlayer player, String name) {
        ServerLevel lab = player.level().getServer().getLevel(LabyrinthDimension.LEVEL);
        if (lab == null) {
            fail(player, "The Grey Labyrinth dimension is not loaded.");
            return false;
        }
        boolean ok;
        switch (name) {
            case "lava_entry" -> ok = LabyrinthDimension.teleportToLabyrinth(player, "portal:labyrinth_lava_dim");
            case "water_entry" -> ok = LabyrinthDimension.teleportToLabyrinth(player, "portal:labyrinth_water_dim");
            case "sky_landing" -> ok = LabyrinthDimension.teleportToSkyLanding(player);
            default -> {
                BlockPos target = labyrinthSpot(name);
                if (target == null) {
                    fail(player, "Unknown labyrinth spot " + name);
                    return false;
                }
                lab.getChunk(target.getX() >> 4, target.getZ() >> 4);
                BlockPos safe = standNear(lab, target, 16, 40);
                if (safe == null) safe = LabyrinthDimension.ensureHubLoaded(lab, target);
                Vec3 v = new Vec3(safe.getX() + 0.5, safe.getY() + 0.1, safe.getZ() + 0.5);
                player.getData(McSlimeAttachments.SAFE_ANCHOR).setLabyrinthAnchor(v);
                go(player, lab, v.x, v.y, v.z, player.getYRot());
                ok = true;
            }
        }
        if (ok) arrived(player, "Grey Labyrinth: " + name + " (" + player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ() + ")");
        else fail(player, "Labyrinth teleport failed: " + name);
        return ok;
    }

    private static BlockPos labyrinthSpot(String name) {
        int[] a = switch (name) {
            case "prisma_core" -> new int[]{LabyrinthDimension.PRISMACORE_POS.getX(), LabyrinthDimension.PRISMACORE_POS.getY(), LabyrinthDimension.PRISMACORE_POS.getZ()};
            case "sloomber_pad" -> new int[]{LabyrinthLayout.SLOOMBER_PAD[0], LabyrinthLayout.SLOOMBER_PAD[1] + 1, LabyrinthLayout.SLOOMBER_PAD[2]};
            case "twin_pad" -> new int[]{LabyrinthLayout.TWIN_PAD[0], LabyrinthLayout.TWIN_PAD[1] + 1, LabyrinthLayout.TWIN_PAD[2]};
            default -> null;
        };
        if (a != null) return new BlockPos(a[0], a[1], a[2]);
        if (name.startsWith("zone_")) {
            for (LabyrinthZone z : LabyrinthZone.values())
                if (("zone_" + z.name().toLowerCase(Locale.ROOT)).equals(name))
                    return new BlockPos((z.x0 + z.x1) / 2, z.floor + 1, (z.z0 + z.z1) / 2);
        }
        return null;
    }

    /** The labyrinth biome path of a labyrinth zone. */
    static String labyrinthBiome(LabyrinthZone z) {
        return switch (z) {
            case SKY -> "labyrinth_impossible_sky";
            case CORE -> "labyrinth_prismacore";
            case LAVA -> "labyrinth_lava_depths";
            case WATER -> "labyrinth_waterworks";
            case DREAM -> "labyrinth_dream_land";
            case TERRARIUM -> "labyrinth_terrarium";
        };
    }

    /** Lands on the top block of column (x, z), loading (generating) its chunk first. */
    private static boolean toSurface(ServerPlayer player, ServerLevel level, int x, int z, String what) {
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos surface = new BlockPos(x, y - 1, z);
        if (!level.getFluidState(surface).isEmpty()) {   // open sea (the Slime Sea): a glass block to stand on
            level.setBlock(surface, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 3);
        }
        go(player, level, x + 0.5, Math.max(y, level.getMinY() + 1), z + 0.5, player.getYRot());
        arrived(player, what + " (" + x + ", " + y + ", " + z + ")");
        return true;
    }

    /** A spot with solid ground and two free blocks above, scanning down from {@code up} above to {@code down} below. */
    static BlockPos standNear(ServerLevel level, BlockPos p, int up, int down) {
        level.getChunk(p.getX() >> 4, p.getZ() >> 4);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = p.getY() + up; y >= p.getY() - down; y--) {
            m.set(p.getX(), y - 1, p.getZ());
            BlockState below = level.getBlockState(m);
            if (!below.isFaceSturdy(level, m, net.minecraft.core.Direction.UP)) continue;
            m.set(p.getX(), y, p.getZ());
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty() || !level.getFluidState(m).isEmpty()) continue;
            m.set(p.getX(), y + 1, p.getZ());
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) continue;
            return new BlockPos(p.getX(), y, p.getZ());
        }
        return null;
    }

    private static void go(ServerPlayer player, ServerLevel level, double x, double y, double z, float yRot) {
        player.fallDistance = 0.0F;
        player.setDeltaMovement(Vec3.ZERO);
        player.teleportTo(level, x, y, z, Set.of(), yRot, player.getXRot(), false);
    }

    private static void arrived(ServerPlayer player, String where) {
        player.sendSystemMessage(Component.literal("Teleported: " + where + "  ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal("[back to showcase]").withStyle(s -> s.withColor(ChatFormatting.GREEN).withUnderlined(true)
                        .withClickEvent(new ClickEvent.RunCommand("/mcslime showcase home")))));
    }

    private static void fail(ServerPlayer player, String msg) {
        player.sendSystemMessage(Component.literal(msg).withStyle(ChatFormatting.RED));
    }

    // ------------------------------------------------------------------ sign text helpers

    /** Slime species whose spawn tag ({@code mcslime:has_<id>_slime}) holds this biome, space separated. */
    static String speciesIn(Holder<Biome> biome) {
        StringBuilder sb = new StringBuilder();
        for (SlimeSpecies s : SlimeSpecies.values()) {
            TagKey<Biome> tag = TagKey.create(Registries.BIOME, McSlimeMod.id("has_" + s.getId() + "_slime"));
            if (biome.is(tag)) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(s.getId());
            }
        }
        return sb.length() == 0 ? "-" : sb.toString();
    }

    private static List<String> info(String... lines) {
        List<String> out = new ArrayList<>();
        for (String l : lines) out.addAll(ShowcaseLayout.wrap(l, 15, 3));
        return out.size() > 3 ? out.subList(0, 3) : out;
    }

    static String zoneOfPrefix(String path) {
        if (path.startsWith("rf_")) return "Rainbow Fields";
        if (path.startsWith("ev_")) return "Ember Valley";
        if (path.startsWith("ss_")) return "Starlight Strand";
        if (path.startsWith("pb_")) return "Powderfall Bluffs";
        if (path.startsWith("gl_") || path.startsWith("labyrinth")) return "Grey Labyrinth";
        return "Overworld";
    }

    static String prettyStory(String path) {
        String rest = path.length() > 3 && path.charAt(2) == '_' ? path.substring(3) : path;
        return pretty(rest);
    }

    static String pretty(String snake) {
        StringBuilder sb = new StringBuilder();
        for (String w : snake.split("_")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }

    /** Whether a level is the overworld (zone and story teleports search it). */
    static boolean isOverworld(Level level) {
        return level.dimension() == Level.OVERWORLD;
    }
}
