package com.pryuan.mcslime.mechanic.nullifier;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.network.SyncDisruptionPayload;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Talking with Gigi at the Prisma Core (user 2026-12-24: 「改成跟 Gigi 說話」, as in SR2). With all 5 Harmonizers rung she asks whether the
 * player is ready, and the Purification Battle starts with their answer, not with the talk. Once the labyrinth is purified she offers the
 * battle again and the replay of the Prisma Disruptions. The questions are the game's own dialogs; an answer is checked anew when it
 * arrives, as the world may have moved on while the player was reading.
 */
public final class GigiTalk {
    /** What a talk came to. */
    public enum Talk { HARMONIZERS_MISSING, READY, BATTLE_RUNNING, PURIFIED }

    /** The answers a player can give. */
    public enum Answer {
        START, EXPLAIN, AGAIN, REPLAY_ON, REPLAY_OFF;

        Identifier id() { return McSlimeMod.id("gigi/" + name().toLowerCase(Locale.ROOT)); }
    }

    /** What an answer did. */
    public enum Result { NOTHING, HARMONIZERS_MISSING, BATTLE_STARTED, BATTLE_RUNNING, EXPLAINED, BATTLE_AGAIN, REPLAY_ON, REPLAY_OFF }

    private record Asked(ResourceKey<Level> level, Vec3 at) {}

    private static final double EARSHOT = 10.0D;
    /** Who has been asked something, and where they stood: an answer counts once, and only from there. */
    private static final Map<UUID, Asked> ASKED = new HashMap<>();

    private GigiTalk() {}

    public static Talk talk(ServerLevel level, ServerPlayer player, ProgressionSavedData data) {
        if (data.isPurificationActive()) {
            tellRunning(player, data);
            return Talk.BATTLE_RUNNING;
        }
        if (data.isLabyrinthStabilized()) {
            boolean on = data.isManualReplayDisruption();
            ask(level, player, "purified", Answer.AGAIN, on ? Answer.REPLAY_OFF : Answer.REPLAY_ON);
            return Talk.PURIFIED;
        }
        List<String> missing = PurificationBattleManager.missingHarmonizers(data);
        if (!missing.isEmpty()) {
            tell(player, missingMessage(missing));
            return Talk.HARMONIZERS_MISSING;
        }
        ask(level, player, "ready", Answer.START, Answer.EXPLAIN);
        return Talk.READY;
    }

    /** An answer as it comes from a player's screen; false when it is none of Gigi's. */
    public static boolean onClick(ServerPlayer player, Identifier id) {
        for (Answer a : Answer.values()) {
            if (!a.id().equals(id)) continue;
            Asked asked = ASKED.remove(player.getUUID());
            ServerLevel level = player.level();
            if (asked != null && asked.level() == level.dimension() && asked.at().closerThan(player.position(), EARSHOT) && player.isAlive())
                answer(level, player, a, ProgressionSavedData.get(level));
            return true;
        }
        return false;
    }

    public static void forget(ServerPlayer player) { ASKED.remove(player.getUUID()); }

    /** {@code data}: the world's own progress; tests bring one of theirs. */
    public static Result answer(ServerLevel level, ServerPlayer player, Answer answer, ProgressionSavedData data) {
        boolean purified = data.isLabyrinthStabilized();
        switch (answer) {
            case START, AGAIN -> {
                if (data.isPurificationActive()) {   // someone else was quicker
                    tellRunning(player, data);
                    return Result.BATTLE_RUNNING;
                }
                if (answer == Answer.AGAIN) {
                    if (!purified) return Result.NOTHING;
                    PurificationBattleManager.restartChallenge(level, data);
                } else if (!PurificationBattleManager.tryStartBattle(level, data)) {
                    if (purified) return Result.NOTHING;
                    tell(player, missingMessage(PurificationBattleManager.missingHarmonizers(data)));
                    return Result.HARMONIZERS_MISSING;
                }
                sound(level, player, McSlimeSounds.PRISMA_BARRIER_START.get(), 1.0F);
                return answer == Answer.AGAIN ? Result.BATTLE_AGAIN : Result.BATTLE_STARTED;
            }
            case EXPLAIN -> {
                ask(level, player, "explain", Answer.START);
                return Result.EXPLAINED;
            }
            default -> {
                if (!purified) return Result.NOTHING;
                boolean on = answer == Answer.REPLAY_ON;
                data.setManualReplayDisruption(on);
                if (!on && data.isDisruptionActive()) {
                    data.setDisruptionState(false, ProgressionSavedData.NO_ZONE, 12000);
                    SyncDisruptionPayload.broadcastToLabyrinth(level);
                }
                sound(level, player, McSlimeSounds.ENERGY_LINK_CONNECT.get(), on ? 1.1F : 0.8F);
                tell(player, Component.translatable(on ? "message.mcslime.console_replay_on" : "message.mcslime.console_replay_off"));
                return on ? Result.REPLAY_ON : Result.REPLAY_OFF;
            }
        }
    }

    /** What Gigi says and the answers under it; the last one, "not yet", only closes the screen. The game goes on behind it. */
    public static MultiActionDialog dialog(String line, Answer... answers) {
        List<ActionButton> buttons = new ArrayList<>();
        for (Answer a : answers) buttons.add(button("dialogue.mcslime.gigi.answer." + a.name().toLowerCase(Locale.ROOT), Optional.of(new CustomAll(a.id(), Optional.empty()))));
        buttons.add(button("dialogue.mcslime.gigi.answer." + (line.equals("purified") ? "nothing" : "not_yet"), Optional.empty()));
        return new MultiActionDialog(new CommonDialogData(Component.translatable("dialogue.mcslime.gigi.name"), Optional.empty(), true, false, DialogAction.CLOSE,
                List.of(new PlainMessage(Component.translatable("dialogue.mcslime.gigi." + line, PurificationBattleManager.TARGET_CLEARS), 260)), List.of()),
                buttons, Optional.empty(), 1);
    }

    private static ActionButton button(String key, Optional<net.minecraft.server.dialog.action.Action> action) {
        return new ActionButton(new CommonButtonData(Component.translatable(key), 200), action);
    }

    private static void ask(ServerLevel level, ServerPlayer player, String line, Answer... answers) {
        if (player.connection == null || player.isFakePlayer()) return;
        ASKED.put(player.getUUID(), new Asked(level.dimension(), player.position()));
        player.openDialog(Holder.direct(dialog(line, answers)));
    }

    /** "2 Harmonizers still to ring: Fire (red), Moon (violet)". */
    public static Component missingMessage(List<String> colors) {
        MutableComponent names = Component.empty();
        for (int i = 0; i < colors.size(); i++) {
            // Chinese has no spaces to break a line at, so its fourth name starts a new one
            if (i > 0) names.append(Component.translatable(i == 3 ? "message.mcslime.list_separator_wrap" : "message.mcslime.list_separator"));
            names.append(Component.translatable("harmonizer.mcslime." + colors.get(i)));
        }
        return Component.translatable("message.mcslime.console_harmonizers_missing", colors.size(), names);
    }

    private static void tellRunning(ServerPlayer player, ProgressionSavedData data) {
        tell(player, Component.translatable("message.mcslime.console_battle_running", data.getPurificationClears(), PurificationBattleManager.TARGET_CLEARS));
    }

    private static void sound(ServerLevel level, ServerPlayer player, SoundEvent sound, float pitch) {
        level.playSound(null, player.blockPosition(), sound, SoundSource.NEUTRAL, 0.9F, pitch);
    }

    private static void tell(ServerPlayer player, Component message) {
        if (player.connection != null && !player.isFakePlayer()) player.sendOverlayMessage(message);
    }
}
