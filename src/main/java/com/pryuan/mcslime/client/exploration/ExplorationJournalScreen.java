package com.pryuan.mcslime.client.exploration;

import com.pryuan.mcslime.progression.MapNodeTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Keybound ('M') Exploration Journal showing discovered Map Data Nodes,
 * active story objectives, and Grey Labyrinth stabilization status.
 */
public class ExplorationJournalScreen extends Screen {
    public ExplorationJournalScreen() {
        super(Component.translatable("screen.mcslime.exploration_journal"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(gui, mouseX, mouseY, partialTick);
        int cx = this.width / 2;
        int panelW = 300;
        int panelH = 200;
        int left = cx - panelW / 2;
        int top = Math.max(20, (this.height - panelH) / 2);

        gui.fill(left, top, left + panelW, top + panelH, 0xCC121A26);
        gui.fill(left, top, left + panelW, top + 2, 0xFF2ECC9B);
        gui.centeredText(this.font, this.title, cx, top + 10, 0xFF7AD7F0);

        var flags = ExplorationClientState.getUnlockedFlags();
        int rowY = top + 30;
        for (MapNodeTracker.NodeSpec spec : MapNodeTracker.ALL_NODES) {
            boolean nodeDone = flags.contains(spec.id());
            boolean storyDone = flags.contains(spec.linkedUnlockFlag());
            String status = storyDone ? "[DONE]" : (nodeDone ? "[NODE]" : "[LOCKED]");
            int color = storyDone ? 0xFF34D399 : (nodeDone ? 0xFFFBBF24 : 0xFF94A3B8);
            String line = status + " " + Component.translatable(spec.regionNameKey()).getString()
                    + " (" + spec.pos().getX() + ", " + spec.pos().getZ() + ")";
            gui.text(this.font, line, left + 14, rowY, color, false);
            rowY += 18;
        }

        String labStatus = ExplorationClientState.isLabyrinthStabilized()
                ? Component.translatable("screen.mcslime.labyrinth_stabilized").getString()
                : Component.translatable("screen.mcslime.labyrinth_unstable").getString();
        gui.centeredText(this.font, labStatus, cx, top + panelH - 22,
                ExplorationClientState.isLabyrinthStabilized() ? 0xFF34D399 : 0xFFF472B6);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
