package com.pryuan.mcslime.mechanic.gigi;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.GigiProjectorBlockEntity;
import com.pryuan.mcslime.mechanic.gigi.GigiPlaces.Goal;
import com.pryuan.mcslime.mechanic.gigi.GigiPlaces.Place;
import com.pryuan.mcslime.network.GigiPointPayload;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundClearDialogPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The talk with the Gigi over a projector that knows where it stands ({@link GigiPlaces}): what is the matter here, where to go, in the Dreamland a
 * little about herself. Who asked for the way is shown it by the floating marker, and told the next thing to do once one is done, until they leave
 * the game or there is nothing left. The words are our own (user 2026-12-27).
 */
public final class GigiProjectorTalk {
    /** The pages she has about herself. */
    static final int PAGES = 4;
    private static final double EARSHOT = 10;
    private static final int LOOK_EVERY = 20;
    private static final String ANSWER = "gigi/projector/";

    /** @param page how much of herself she has told in this talk */
    private record Talk(ServerLevel level, BlockPos lamp, Place place, int page) {}

    /** Whom she shows the way: from which projector, and the goal they have been told. */
    private record Guide(ServerLevel level, BlockPos lamp, Place place, Goal goal) {}

    private static final Map<UUID, Talk> TALKS = new HashMap<>();
    private static final Map<UUID, Guide> GUIDES = new HashMap<>();

    private GigiProjectorTalk() {}

    /** A player clicks on her or on her lamp; false when the lamp does not know where it stands. */
    public static boolean talk(ServerLevel level, ServerPlayer player, GigiProjectorBlockEntity lamp) {
        Place place = GigiPlaces.byId(lamp.place());
        if (place == null) return false;
        TALKS.put(player.getUUID(), new Talk(level, lamp.getBlockPos(), place, 0));
        show(player, window(place, GigiPlaces.text("hello"), 0));
        return true;
    }

    /** An answer as it comes from a player's screen; false when it is not one to this Gigi. */
    public static boolean onClick(ServerPlayer player, Identifier id) {
        if (!id.getNamespace().equals(McSlimeMod.MODID) || !id.getPath().startsWith(ANSWER)) return false;
        answer(player, id.getPath().substring(ANSWER.length()), ProgressionSavedData.get(player.level()));
        return true;
    }

    /** What she says to it, or null when the talk is over: the player has said goodbye, has gone, or never asked. {@code data}: tests bring their own. */
    @VisibleForTesting
    public static @Nullable Component answer(ServerPlayer player, String what, ProgressionSavedData data) {
        Talk t = TALKS.remove(player.getUUID());
        Component says = null;
        int page = t == null ? 0 : t.page;
        if (t != null && t.level == player.level() && player.isAlive() && player.position().closerThan(Vec3.atCenterOf(t.lamp), EARSHOT)
                && t.level.getBlockEntity(t.lamp) instanceof GigiProjectorBlockEntity) {
            switch (what) {
                case "here" -> says = GigiPlaces.here(data, t.place);
                case "go" -> {
                    Goal goal = GigiPlaces.goal(t.level, data, t.place, t.lamp, 0, null);
                    lead(player, new Guide(t.level, t.lamp, t.place, goal));
                    says = goal.says();
                }
                case "about" -> { if (t.place.about() && page < PAGES) says = GigiPlaces.text("about." + ++page); }
                default -> {}
            }
        }
        if (says != null) {
            TALKS.put(player.getUUID(), new Talk(t.level, t.lamp, t.place, page));
            show(player, window(t.place, says, page));
        } else if (listens(player)) {
            player.connection.send(ClientboundClearDialogPacket.INSTANCE);
        }
        return says;
    }

    /** Her window stays while one asks: each answer comes in the place of the last, and the goodbye, or Escape, closes it. */
    @VisibleForTesting
    public static MultiActionDialog window(Place place, Component says, int page) {
        List<ActionButton> answers = new ArrayList<>(List.of(button("here", "here"), button("go", "go")));
        if (place.about() && page < PAGES) answers.add(button("about", page == 0 ? "about" : "more"));
        answers.add(button("leave", "leave"));
        return new MultiActionDialog(new CommonDialogData(Component.translatable("dialogue.mcslime.gigi.name"), Optional.empty(), true, false, DialogAction.NONE,
                List.of(new PlainMessage(says, 260)), List.of()), answers, Optional.empty(), 1);
    }

    private static ActionButton button(String answer, String label) {
        return new ActionButton(new CommonButtonData(GigiPlaces.text("answer." + label), 200),
                Optional.of(new CustomAll(McSlimeMod.id(ANSWER + answer), Optional.empty())));
    }

    /** Once a second for everybody she shows the way. */
    public static void tick(MinecraftServer server) {
        if (GUIDES.isEmpty() || server.getTickCount() % LOOK_EVERY != 0) return;
        for (UUID id : List.copyOf(GUIDES.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) look(p, ProgressionSavedData.get(p.level()));
        }
    }

    /** Whether the player has done what they were told: then comes the next. Nothing happens while they are in another dimension. Returns what she points at now. */
    @VisibleForTesting
    public static @Nullable BlockPos look(ServerPlayer player, ProgressionSavedData data) {
        Guide g = GUIDES.get(player.getUUID());
        if (g == null) return null;
        if (g.level != player.level()) return g.goal.at();
        Goal next = GigiPlaces.goal(g.level, data, g.place, g.lamp, g.goal.number(), player.position());
        if (next.number() != g.goal.number()) {
            lead(player, new Guide(g.level, g.lamp, g.place, next));
            if (listens(player)) player.sendSystemMessage(GigiPlaces.text("says", next.says()));
        }
        return next.at();
    }

    /** She points there from now on. When all is done she lets go of them. */
    private static void lead(ServerPlayer player, Guide g) {
        if (g.goal.over()) GUIDES.remove(player.getUUID());
        else GUIDES.put(player.getUUID(), g);
        if (listens(player)) PacketDistributor.sendToPlayer(player, new GigiPointPayload(g.level.dimension(), Optional.ofNullable(g.goal.at())));
    }

    public static void forget(ServerPlayer player) {
        TALKS.remove(player.getUUID());
        GUIDES.remove(player.getUUID());
    }

    public static void forgetAll() {
        TALKS.clear();
        GUIDES.clear();
    }

    private static void show(ServerPlayer player, MultiActionDialog window) {
        if (listens(player)) player.openDialog(Holder.direct(window));
    }

    private static boolean listens(ServerPlayer player) { return player.connection != null && !player.isFakePlayer(); }
}
