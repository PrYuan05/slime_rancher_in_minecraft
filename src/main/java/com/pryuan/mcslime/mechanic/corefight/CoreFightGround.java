package com.pryuan.mcslime.mechanic.corefight;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.pryuan.mcslime.block.CorePlortIntakeBlock;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A plain test ground for the last battle, high in the air: floors in the heights and sizes of the Prisma Core hall and all its machines at their
 * spots, so the battle can be played before the hall is on the map. A win there counts for nothing. {@code /mcslime corefight build | start | stop | remove};
 * start and stop also work in a hall that stands in the world ({@link CoreFightHall}), and there a win does count.
 */
public final class CoreFightGround {
    static final int HEIGHT = 200;
    private static final int WALL = 33;

    private CoreFightGround() {}

    /** The blocks of the ground, seen from the middle of the hall; the machines are not among them. */
    static Map<BlockPos, BlockState> floors() {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        BlockState floor = McSlimeBlocks.LABYRINTH_SKY_PAVING.get().defaultBlockState(), stone = McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState();
        for (int x = -WALL - 1; x <= WALL + 1; x++) for (int z = -WALL - 1; z <= WALL + 1; z++) {
            double r = Math.hypot(x, z), a = (Math.toDegrees(Math.atan2(z, x)) + 360) % 360;
            if (r > WALL + 1) continue;
            put(out, x, 1, z, floor);
            if (r > WALL) for (int y = 2; y <= 15; y++) put(out, x, y, z, stone);
            boolean platform = r >= 22 && a >= 38 && a <= 322, bridge = Math.abs(x) <= 4 && Math.abs(z) >= 10 && r <= 23;
            if (platform || bridge) put(out, x, 6, z, stone);
            if (platform && r < 23) for (int y = 2; y < 6; y++) put(out, x, y, z, stone);
            if (r <= 6) for (int y = 2; y <= 22; y++) if (r > 5 || y == 22) put(out, x, y, z, McSlimeBlocks.LABYRINTH_BRONZE.get().defaultBlockState());   // for the core
        }
        for (int i = 0; i < 5; i++) for (int z = -4; z <= 4; z++) for (int y = 2; y <= 6 - i; y++) put(out, -21 + i, y, z, stone);   // up to the round platform
        for (int x = 23; x <= 32; x++) for (int z = -12; z <= 12; z++) if (Math.hypot(x, z) <= WALL) put(out, x, 11, z, stone);
        for (int i = 0; i < 10; i++) for (int z = 10; z <= 12; z++) put(out, 13 + i, 2 + i, z, stone);   // up to the platform over the way in
        for (int x = 28; x <= 32; x++) for (int y = 2; y <= 10; y++) for (int side = -1; side <= 1; side += 2) put(out, x, y, 4 * side, stone);
        for (int y = 9; y <= 10; y++) for (int z = -3; z <= 3; z++) put(out, 28, y, z, stone);
        return out;
    }

    private static void put(Map<BlockPos, BlockState> out, int x, int y, int z, BlockState st) { out.put(new BlockPos(x, y, z), st); }

    /** Water stands, intakes and sprinkler of a hall, in the world. The new core hall will have them from its own building. */
    static Map<BlockPos, BlockState> machines(Arena arena, CoreFightPlaces places) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (BlockPos p : places.waterStands()) out.putAll(McSlimeBlocks.CORE_WATER_STAND.get().cells(arena.at(p)));
        for (CoreFightPlaces.Intake i : places.intakes()) out.putAll(intake(arena, i, false, null, 0));
        out.put(arena.at(places.sprinkler()), McSlimeBlocks.CORE_SPRINKLER.get().defaultBlockState());
        return out;
    }

    /** Of the hall itself. */
    public static Map<BlockPos, BlockState> machinesAt(Arena arena) { return machines(arena, CoreFightPlaces.HALL); }

    /** An intake and its gauge, in the world. */
    static Map<BlockPos, BlockState> intake(Arena arena, CoreFightPlaces.Intake i, boolean lit, @Nullable SlimeSpecies want, int fill) {
        BlockPos at = arena.at(i.at());
        Direction facing = arena.facing(i.facing());
        Map<BlockPos, BlockState> out = McSlimeBlocks.CORE_PLORT_INTAKE.get().cells(at, facing, lit, CorePlortIntakeBlock.Want.of(want));
        out.putAll(McSlimeBlocks.CORE_PLORT_GAUGE.get().cells(CorePlortIntakeBlock.gaugeOf(at, facing), facing, fill));
        return out;
    }

    static Map<BlockPos, BlockState> all(Arena arena) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        floors().forEach((p, st) -> out.put(arena.at(p), st));
        out.putAll(machines(arena, CoreFightPlaces.HALL));
        return out;
    }

    // --- the command

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("corefight").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("build").executes(c -> build(c.getSource())))
                .then(Commands.literal("start").executes(c -> start(c.getSource())))
                .then(Commands.literal("stop").executes(c -> stop(c.getSource())))
                .then(Commands.literal("remove").executes(c -> remove(c.getSource())));
    }

    /** Only into empty air: nothing that stands there already is overwritten. */
    private static int build(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        ServerLevel level = player.level();
        Arena arena = new Arena(new BlockPos(player.getBlockX(), HEIGHT, player.getBlockZ()), Rotation.NONE, true);
        var box = CoreFight.box(arena, CoreFightPlaces.HALL);
        if (box.minY < level.getMinY() || box.maxY > level.getMaxY()) return refuse(src, "no_room");
        if (!practiceNear(level, box).isEmpty()) return refuse(src, "no_room");
        Map<BlockPos, BlockState> blocks = all(arena);
        for (BlockPos p : blocks.keySet()) if (!level.getBlockState(p).isAir()) return refuse(src, "no_room");
        blocks.forEach((p, st) -> level.setBlock(p, st, Block.UPDATE_CLIENTS));
        CoreFightArenas.get(level).add(arena);
        CoreFightHall.gigi(level, arena.at(new BlockPos(19, 2, 4)), arena.facing(Direction.EAST));
        BlockPos at = arena.at(new BlockPos(20, 2, 1));
        player.teleportTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D);
        src.sendSuccess(() -> Component.translatable("message.mcslime.core_fight.ground.built"), true);
        if (!player.getData(McSlimeAttachments.VACPACK_DATA).hasWaterTank()) player.sendSystemMessage(Component.translatable("message.mcslime.core_fight.no_water_tank"));
        return 1;
    }

    private static java.util.List<Arena> practiceNear(ServerLevel level, net.minecraft.world.phys.AABB box) {
        return CoreFightArenas.get(level).arenas().stream().filter(a -> CoreFight.box(a, CoreFightPlaces.HALL).intersects(box)).toList();
    }

    private static int start(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        Arena arena = CoreFightArenas.get(player.level()).at(player.position());
        if (arena == null) return refuse(src, "not_here");
        ProgressionSavedData data = ProgressionSavedData.get(player.level());
        if (!arena.practice()) return CoreFight.start(player.level(), arena, data) != null ? 1 : 0;   // the hall itself, without asking for bells and tank
        CoreFightTalk.Talk t = CoreFightTalk.start(player.level(), player, arena, data);
        return t == CoreFightTalk.Talk.READY || t == CoreFightTalk.Talk.READY_AGAIN ? 1 : 0;
    }

    private static int stop(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        Arena arena = CoreFightArenas.get(player.level()).at(player.position());
        if (arena == null) return refuse(src, "not_here");
        CoreFight.stop(player.level(), arena);
        return 1;
    }

    private static int remove(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        ServerLevel level = player.level();
        Arena arena = CoreFightArenas.get(level).at(player.position());
        if (arena == null || !arena.practice()) return refuse(src, "not_here");
        CoreFight.stop(level, arena);
        CoreFight.clear(level, arena, CoreFightPlaces.HALL);
        all(arena).forEach((p, st) -> { if (level.getBlockState(p).is(st.getBlock())) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS); });
        for (GigiEntity g : level.getEntitiesOfClass(GigiEntity.class, CoreFight.box(arena, CoreFightPlaces.HALL))) g.discard();
        CoreFightArenas.get(level).remove(arena);
        player.teleportTo(player.getX(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, player.getBlockX(), player.getBlockZ()), player.getZ());   // the floor is gone
        src.sendSuccess(() -> Component.translatable("message.mcslime.core_fight.ground.removed"), true);
        return 1;
    }

    private static int refuse(CommandSourceStack src, String why) {
        src.sendFailure(Component.translatable("message.mcslime.core_fight.ground." + why));
        return 0;
    }
}
