package com.pryuan.mcslime.world.showcase;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /mcslime showcase} (op level 2):
 * <ul>
 *   <li>{@code /mcslime showcase} builds the test showcase around you (see {@link ShowcaseBuilder});</li>
 *   <li>{@code /mcslime showcase tp <id>} teleports to a zone, story structure, waypoint or Grey Labyrinth spot
 *       (what the hub's pads and signs run);</li>
 *   <li>{@code /mcslime showcase home} returns to the showcase plaza from anywhere;</li>
 *   <li>{@code /mcslime showcase ai on|off} wakes the display mobs up to watch their traits, or stills them again.</li>
 * </ul>
 */
public final class ShowcaseCommand {
    private ShowcaseCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mcslime")
                .then(Commands.literal("showcase")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            ShowcaseBuilder.start(sp);
                            return 1;
                        })
                        .then(Commands.literal("home").executes(ctx ->
                                ShowcaseTeleports.teleport(ctx.getSource().getPlayerOrException(), "home") ? 1 : 0))
                        .then(Commands.literal("tp")
                                .then(Commands.argument("id", StringArgumentType.greedyString())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                                ShowcaseTeleports.ids(ctx.getSource().getServer()), b))
                                        .executes(ctx -> ShowcaseTeleports.teleport(ctx.getSource().getPlayerOrException(),
                                                StringArgumentType.getString(ctx, "id").trim()) ? 1 : 0)))
                        .then(Commands.literal("ai")
                                .then(Commands.literal("on").executes(ctx -> ai(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> ai(ctx.getSource(), false))))
                        .then(Commands.literal("doors").executes(ctx -> doors(ctx.getSource())))));
    }

    /**
     * Re-places the Grey Labyrinth's Shadow sundial doors in an already-generated world whose door cells no longer match
     * the layout (a world made before #219: the plaza tower's two doors were the straight bars, now the temple's lattice).
     * Only cells that are still a sundial door and differ in style, part or axis are re-placed (they come back closed).
     */
    private static int doors(CommandSourceStack src) {
        var lab = src.getServer().getLevel(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL);
        if (lab == null) { src.sendFailure(Component.literal("The Grey Labyrinth dimension is not loaded.")); return 0; }
        var door = com.pryuan.mcslime.registry.McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get();
        int n = 0;
        for (var m : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().mechs()) {
            if (m.kind() != com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.SUNDIAL_DOOR) continue;
            var style = com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.ofData(m.data());
            if (style == null) continue;
            var pos = new net.minecraft.core.BlockPos(m.x(), m.y(), m.z());
            lab.getChunk(pos);
            var st = lab.getBlockState(pos);
            if (!st.is(door)) continue;
            if (st.getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.STYLE) == style
                    && st.getValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART) == com.pryuan.mcslime.block.ShadowSundialDoorBlock.partOfData(m.data())) continue;
            lab.removeBlock(pos, false);
            com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.placeMech(lab, pos, m, false);
            lab.sendBlockUpdated(pos, st, lab.getBlockState(pos), 3);
            n++;
        }
        final int count = n;
        src.sendSuccess(() -> Component.literal("Labyrinth door cells re-placed: " + count).withStyle(ChatFormatting.GREEN), true);
        return n;
    }

    private static int ai(CommandSourceStack src, boolean on) {
        int n = ShowcaseBuilder.setAi(src.getServer(), on);
        src.sendSuccess(() -> Component.literal("Showcase mobs " + (on ? "awake (AI on)" : "still (NoAI)") + ": " + n
                + (on ? "  - Boom can blow up, Quantum can leave its pen" : "")).withStyle(on ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
        return n;
    }
}
