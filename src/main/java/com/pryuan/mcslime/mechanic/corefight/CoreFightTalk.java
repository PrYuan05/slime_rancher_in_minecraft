package com.pryuan.mcslime.mechanic.corefight;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena;
import com.pryuan.mcslime.mechanic.nullifier.GigiTalk;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.Action;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Gigi who stands in a hall of {@link CoreFightArenas} asks whether to start the last battle, and it starts with a yes. She sends away who
 * has no water tank, and lets a won battle be fought again. The words are our own plain prompts, not lines from SR2.
 */
public final class CoreFightTalk {
    /** What stands in the way of a battle, or that nothing does. */
    public enum Talk { HARMONIZERS_MISSING, NO_WATER_TANK, READY, READY_AGAIN, RUNNING }

    private static final Identifier START = McSlimeMod.id("gigi/start_core_fight");
    private static final double EARSHOT = 10.0D;

    private record Asked(ServerLevel level, Arena arena, Vec3 at) {}

    /** Who has been asked: an answer counts once, and only from there. */
    private static final Map<UUID, Asked> ASKED = new HashMap<>();

    private CoreFightTalk() {}

    @VisibleForTesting
    public static Talk state(ServerLevel level, ServerPlayer player, Arena arena, ProgressionSavedData data) {
        if (CoreFight.in(level, arena) != null) return Talk.RUNNING;
        boolean again = data.isLabyrinthStabilized();
        if (!arena.practice() && !again && !PurificationBattleManager.areAllFiveHarmonizersUnlocked(data)) return Talk.HARMONIZERS_MISSING;
        if (!player.getData(McSlimeAttachments.VACPACK_DATA).hasWaterTank()) return Talk.NO_WATER_TANK;
        return again ? Talk.READY_AGAIN : Talk.READY;
    }

    /** A player talks to the Gigi at this spot; null if she stands in no such hall. */
    public static @Nullable Talk talk(ServerLevel level, ServerPlayer player, Vec3 gigi, ProgressionSavedData data) {
        Arena arena = CoreFightArenas.get(level).at(gigi);
        if (arena == null) return null;
        Talk t = state(level, player, arena, data);
        if (player.connection == null || player.isFakePlayer()) return t;
        if (t == Talk.READY || t == Talk.READY_AGAIN) {
            ASKED.put(player.getUUID(), new Asked(level, arena, player.position()));
            player.openDialog(Holder.direct(question(t)));
        } else {
            player.sendOverlayMessage(refusal(t, data));
        }
        return t;
    }

    /** An answer as it comes from a player's screen; false when it is not one to this question. */
    public static boolean onClick(ServerPlayer player, Identifier id) {
        if (!START.equals(id)) return false;
        Asked asked = ASKED.remove(player.getUUID());
        if (asked != null && asked.level() == player.level() && asked.at().closerThan(player.position(), EARSHOT) && player.isAlive())
            start(player.level(), player, asked.arena(), ProgressionSavedData.get(player.level()));
        return true;
    }

    public static void forget(ServerPlayer player) { ASKED.remove(player.getUUID()); }

    static void forgetAll() { ASKED.clear(); }

    /** The player said yes. All is looked at anew, as the world may have moved on. */
    static Talk start(ServerLevel level, ServerPlayer player, Arena arena, ProgressionSavedData data) {
        Talk t = state(level, player, arena, data);
        if (t == Talk.READY || t == Talk.READY_AGAIN) {
            CoreFight.start(level, arena, data);
        } else if (player.connection != null && !player.isFakePlayer()) {
            player.sendOverlayMessage(refusal(t, data));
        }
        return t;
    }

    static Component refusal(Talk t, ProgressionSavedData data) {
        return switch (t) {
            case HARMONIZERS_MISSING -> GigiTalk.missingMessage(PurificationBattleManager.missingHarmonizers(data));
            case NO_WATER_TANK -> Component.translatable("message.mcslime.core_fight.no_water_tank");
            default -> Component.translatable("message.mcslime.core_fight.running");
        };
    }

    public static MultiActionDialog question(Talk t) {
        String text = "dialogue.mcslime.gigi.core_fight." + (t == Talk.READY_AGAIN ? "ready_again" : "ready");
        return new MultiActionDialog(new CommonDialogData(Component.translatable("dialogue.mcslime.gigi.name"), Optional.empty(), true, false, DialogAction.CLOSE,
                List.of(new PlainMessage(Component.translatable(text), 260)), List.of()),
                List.of(button("start", Optional.of(new CustomAll(START, Optional.empty()))), button("not_yet", Optional.empty())), Optional.empty(), 1);
    }

    private static ActionButton button(String answer, Optional<Action> action) {
        return new ActionButton(new CommonButtonData(Component.translatable("dialogue.mcslime.gigi.answer." + answer), 200), action);
    }
}
