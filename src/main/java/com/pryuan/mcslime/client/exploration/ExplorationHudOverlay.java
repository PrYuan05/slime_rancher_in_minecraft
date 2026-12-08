package com.pryuan.mcslime.client.exploration;

import com.pryuan.mcslime.progression.MapNodeTracker;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Lightweight isolated exploration compass & node progress pill rendered at top-left (8, 48),
 * cleanly clear of existing Vacpack / StatBars / TargetInfo HUD overlays.
 */
public final class ExplorationHudOverlay {
    private ExplorationHudOverlay() {}

    public static void render(GuiGraphicsExtractor gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) return;

        var flags = ExplorationClientState.getUnlockedFlags();
        int unlockedNodes = MapNodeTracker.countUnlockedNodes(flags);
        int totalNodes = MapNodeTracker.ALL_NODES.size();
        var nextOpt = MapNodeTracker.findNearestLockedObjective(mc.player.blockPosition(), flags);

        int x = 8;
        int y = 48;
        int w = 166;
        int h = nextOpt.isPresent() ? 30 : 18;
        gui.fill(x, y, x + w, y + h, 0x88101824);
        gui.fill(x, y, x + 2, y + h, 0xFF2ECC9B);

        String header = Component.translatable("hud.mcslime.exploration_nodes", unlockedNodes, totalNodes).getString();
        gui.text(mc.font, header, x + 6, y + 4, 0xFF7AD7F0, true);
        if (nextOpt.isPresent()) {
            var next = nextOpt.get();
            String sub = Component.translatable("hud.mcslime.next_objective",
                    next.compassDir(), next.distanceBlocks()).getString();
            gui.text(mc.font, sub, x + 6, y + 16, 0xFFFDE68A, false);
        }
    }
}
