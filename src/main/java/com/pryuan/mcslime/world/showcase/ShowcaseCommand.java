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
                                .then(Commands.literal("off").executes(ctx -> ai(ctx.getSource(), false))))));
    }

    private static int ai(CommandSourceStack src, boolean on) {
        int n = ShowcaseBuilder.setAi(src.getServer(), on);
        src.sendSuccess(() -> Component.literal("Showcase mobs " + (on ? "awake (AI on)" : "still (NoAI)") + ": " + n
                + (on ? "  - Boom can blow up, Quantum can leave its pen" : "")).withStyle(on ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
        return n;
    }
}
