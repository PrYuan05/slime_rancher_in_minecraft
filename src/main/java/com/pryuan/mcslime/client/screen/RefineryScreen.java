package com.pryuan.mcslime.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.RefineryBlockEntity;
import com.pryuan.mcslime.client.McSlimeHudOverlay;
import com.pryuan.mcslime.economy.RefineryRecipeRegistry;
import com.pryuan.mcslime.economy.RefineryRecipeRegistry.RefineryRecipe;
import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;
import java.util.Map;

/**
 * SR2-style refinery shop (same look as the ranch menu): a carousel of recipe bubbles; the selected one shows
 * the plorts it needs (icon, stored / needed, red when short), its emerald price and a BUY button. If something
 * is missing, the screen says what (the server's overlay message would be hidden behind the screen).
 */
public class RefineryScreen extends Screen {
    private static final int CREAM = 0xFFF6EBCB, CREAM_D = 0xFFE2CFA0, TEAL = 0xFF2BB5C9, TEAL_L = 0xFF7FD9E4,
            TAN = 0xFFD9BC8A, PINK = 0xFFEE4E86, WHITE = 0xFFFFFDF8, INK = 0xFF4A4060, RED = 0xFFC0405A, GREEN = 0xFF3E8A4E;

    private final BlockPos refineryPos;
    private int index = 0;
    private Component status = null;
    private int statusTicks = 0;

    public RefineryScreen(BlockPos refineryPos) {
        super(Component.translatable("gui.mcslime.refinery.title"));
        this.refineryPos = refineryPos;
    }

    private static List<RefineryRecipe> recipes() {
        return RefineryRecipeRegistry.getAll();
    }

    private Map<String, Integer> stored() {
        var lvl = Minecraft.getInstance().level;
        if (lvl != null && lvl.getBlockEntity(refineryPos) instanceof RefineryBlockEntity be) return be.getStoredMaterials();
        return Map.of();
    }

    private static long balance() {
        var p = Minecraft.getInstance().player;
        return p == null ? 0 : p.getData(McSlimeAttachments.EMERALD_POUCH).getBalance();
    }

    /** SR2 blueprints: the recipe stays locked until this player has learned its blueprint. */
    private static boolean blueprintLocked(RefineryRecipe r) {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        return p != null && com.pryuan.mcslime.economy.RefineryBlueprints.locked(p, r.id());
    }

    private static boolean owned(RefineryRecipe r) {
        var p = Minecraft.getInstance().player;
        return p != null && RefineryBlockEntity.alreadyOwned(r, p.getData(McSlimeAttachments.VACPACK_DATA));
    }

    private static Component name(RefineryRecipe r) {
        return Component.translatableWithFallback("gui.mcslime.refinery.recipe." + r.id(), r.displayName());
    }

    /** Painted icon for Vacpack upgrades; null for item rewards (their item icon is drawn instead). */
    private static String upgradeIcon(RefineryRecipe r) {
        return switch (r.rewardType()) {
            case VACPACK_WATER_TANK -> "water_tank";
            case VACPACK_TANK_UPGRADE -> "tank_booster";
            case VACPACK_JETPACK -> "jetpack";
            case VACPACK_PULSE_WAVE -> "pulse_wave";
            case VACPACK_COMPANION_WHISTLE -> "companion_whistle";
            case VACPACK_HEART_MODULE -> "heart_module";
            case VACPACK_REGENERATOR -> "regenerator";
            case VACPACK_DASH_BOOTS -> "dash_boots";
            case VACPACK_EXTRA_TANK -> "extra_tank";
            default -> null;
        };
    }

    private static ItemStack rewardStack(RefineryRecipe r) {
        if (r.rewardItemId() == null || r.rewardItemId().isEmpty()) return ItemStack.EMPTY;
        Identifier id = Identifier.tryParse(r.rewardItemId());
        Item it = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
        return it == null ? ItemStack.EMPTY : new ItemStack(it, Math.max(1, r.rewardCount()));
    }

    private static ItemStack itemOf(String id) {
        Identifier i = Identifier.tryParse(id);
        Item it = i == null ? null : BuiltInRegistries.ITEM.getValue(i);
        return it == null ? ItemStack.EMPTY : new ItemStack(it);
    }

    // ------------------------------------------------------------------ actions
    private void move(int d) {
        index = Math.floorMod(index + d, recipes().size());
        status = null;
    }

    private void buy() {
        RefineryRecipe r = recipes().get(index);
        if ("nullifier".equals(r.id()) && !com.pryuan.mcslime.client.exploration.ExplorationClientState.isUnlocked(
                com.pryuan.mcslime.entity.npc.GigiEntity.FLAG_NULLIFIER_UNLOCKED)) {
            flash(Component.translatable("gui.mcslime.refinery.locked_nullifier"), RED);
            return;
        }
        if (blueprintLocked(r)) { flash(Component.translatable("gui.mcslime.refinery.locked_blueprint"), RED); return; }
        if (owned(r)) { flash(Component.translatable("gui.mcslime.refinery.owned"), RED); return; }
        Map<String, Integer> st = stored();
        for (var e : r.requiredMaterials().entrySet()) {
            int have = st.getOrDefault(e.getKey(), 0);
            if (have < e.getValue()) {
                flash(Component.translatable("gui.mcslime.refinery.missing", e.getValue() - have, itemOf(e.getKey()).getHoverName()), RED);
                return;
            }
        }
        if (balance() < r.emeraldCost()) {
            flash(Component.translatable("gui.mcslime.refinery.no_money", r.emeraldCost() - balance()), RED);
            return;
        }
        ClientPacketDistributor.sendToServer(new McSlimeNetwork.RefineryCraftPayload(refineryPos, r.id()));
        flash(Component.translatable("gui.mcslime.refinery.done", name(r)), GREEN);
    }

    private int statusColor = INK;

    private void flash(Component c, int col) {
        status = c;
        statusColor = col;
        statusTicks = 60;
    }

    @Override
    public void tick() {
        if (statusTicks > 0 && --statusTicks == 0) status = null;
    }

    private int cx() { return this.width / 2; }
    private int top() { return this.height / 2 - 105; }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (k == InputConstants.KEY_LEFT || k == InputConstants.KEY_A) { move(-1); return true; }
        if (k == InputConstants.KEY_RIGHT || k == InputConstants.KEY_D) { move(1); return true; }
        if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_SPACE || k == InputConstants.KEY_NUMPADENTER) { buy(); return true; }
        return super.keyPressed(e);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        int cx = cx(), t = top();
        int rowY = t + 74;
        if (Math.hypot(mx - (cx - 46), my - rowY) < 12) { move(-1); return true; }
        if (Math.hypot(mx - (cx + 46), my - rowY) < 12) { move(1); return true; }
        for (int off = -2; off <= 2; off++) {
            if (off == 0) continue;
            if (Math.hypot(mx - (cx + bubbleX(off)), my - rowY) < 19) { move(off); return true; }
        }
        if (mx >= cx - 34 && mx <= cx + 34 && my >= t + 186 && my <= t + 204) { buy(); return true; }
        if (mx >= cx + 92 && mx <= cx + 114 && my >= t + 186 && my <= t + 204) { onClose(); return true; }
        if (mx >= cx - 140 && mx <= cx - 108 && my >= t - 2 && my <= t + 14) { onClose(); return true; }
        return super.mouseClicked(e, dbl);
    }

    private static int bubbleX(int off) {
        return (int) Math.signum(off) * (Math.abs(off) == 1 ? 86 : 140);
    }

    // ------------------------------------------------------------------ drawing
    private static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int col) {
        for (int dy = -r; dy <= r; dy++) {
            int w = (int) Math.round(Math.sqrt(r * r - dy * dy));
            g.fill(cx - w, cy + dy, cx + w, cy + dy + 1, col);
        }
    }

    private static void pill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int col) {
        int r = (y1 - y0) / 2;
        g.fill(x0 + r, y0, x1 - r, y1, col);
        disc(g, x0 + r, y0 + r, r, col);
        disc(g, x1 - r, y0 + r, r, col);
    }

    private static void roundBox(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int r, int col) {
        g.fill(x0 + r, y0, x1 - r, y1, col);
        g.fill(x0, y0 + r, x1, y1 - r, col);
        disc(g, x0 + r, y0 + r, r, col);
        disc(g, x1 - r, y0 + r, r, col);
        disc(g, x0 + r, y1 - r, r, col);
        disc(g, x1 - r, y1 - r, r, col);
    }

    private static void icon(GuiGraphicsExtractor g, String name, int cx, int cy, int size) {
        Identifier tex = McSlimeMod.id("textures/gui/icons/" + name + ".png");
        g.blit(RenderPipelines.GUI_TEXTURED, tex, cx - size / 2, cy - size / 2, 0.0F, 0.0F, size, size, 32, 32, 32, 32);
    }

    /** Recipe icon centred at (cx, cy): painted upgrade icon, or the reward item drawn large. */
    private static void recipeIcon(GuiGraphicsExtractor g, RefineryRecipe r, int cx, int cy, int size) {
        String up = upgradeIcon(r);
        if (up != null) { icon(g, up, cx, cy, size); return; }
        ItemStack st = rewardStack(r);
        int s = Math.max(16, (size / 16) * 16);
        if (!McSlimeHudOverlay.drawBigIcon(g, st, cx - s / 2, cy - s / 2, s)) {
            g.fakeItem(st, cx - 8, cy - 8);
        }
    }

    private static void arrow(GuiGraphicsExtractor g, int cx, int cy, int dir, int col) {
        for (int i = 0; i < 9; i++) {
            int h = 9 - i;
            int x = cx + dir * (i - 4);
            g.fill(x, cy - h, x + 1, cy + h, col);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float pt) {
        super.extractRenderState(g, mouseX, mouseY, pt);
        List<RefineryRecipe> all = recipes();
        if (all.isEmpty()) return;
        var font = this.font;
        int cx = cx(), t = top();

        roundBox(g, cx - 150, t + 18, cx + 150, t + 214, 26, CREAM_D);
        roundBox(g, cx - 148, t + 20, cx + 148, t + 212, 24, CREAM);
        disc(g, cx - 152, t + 74, 18, CREAM);
        disc(g, cx + 152, t + 74, 18, CREAM);

        pill(g, cx - 140, t - 2, cx - 108, t + 14, 0xFFE8E4EE);
        g.text(font, Component.literal("ESC"), cx - 133, t + 2, INK, false);
        pill(g, cx - 64, t - 4, cx + 64, t + 16, TEAL);
        g.text(font, this.title, cx - font.width(this.title) / 2, t + 2, WHITE, false);
        Component hint = Component.translatable("gui.mcslime.refinery.hint");
        g.text(font, hint, cx - font.width(hint) / 2, t + 30, 0xFFB8A57A, false);

        int rowY = t + 74, n = all.size();
        for (int off = -2; off <= 2; off++) {
            if (off == 0 || n < 2 || (Math.abs(off) == 2 && n < 4)) continue;
            RefineryRecipe r = all.get(Math.floorMod(index + off, n));
            int bx = cx + bubbleX(off);
            int rad = Math.abs(off) == 1 ? 18 : 15;
            disc(g, bx, rowY, rad, TAN);
            recipeIcon(g, r, bx, rowY, Math.abs(off) == 1 ? 24 : 20);
            if (owned(r)) icon(g, "owned", bx + rad - 4, rowY - rad + 4, 12);
        }
        RefineryRecipe sel = all.get(index);
        boolean own = owned(sel);
        disc(g, cx, rowY, 30, TEAL);
        disc(g, cx, rowY, 25, TEAL_L);
        recipeIcon(g, sel, cx, rowY, 32);
        if (own) icon(g, "owned", cx + 22, rowY - 22, 16);
        if (n > 1) {
            arrow(g, cx - 46, rowY, -1, PINK);
            arrow(g, cx + 46, rowY, 1, PINK);
        }

        pill(g, cx - 110, t + 104, cx + 110, t + 124, TEAL);
        String nm = name(sel).getString();
        g.text(font, Component.literal(nm), cx - font.width(nm) / 2, t + 110, WHITE, false);

        // needed plorts: icon + stored / needed
        roundBox(g, cx - 128, t + 126, cx + 128, t + 180, 12, WHITE);
        Map<String, Integer> st = stored();
        var req = sel.requiredMaterials().entrySet().stream().toList();
        int slotW = 60, x = cx - (req.size() * slotW) / 2;
        for (var e : req) {
            ItemStack it = itemOf(e.getKey());
            if (!McSlimeHudOverlay.drawBigIcon(g, it, x + 4, t + 132, 16)) g.fakeItem(it, x + 4, t + 132);
            int have = st.getOrDefault(e.getKey(), 0);
            String txt = have + "/" + e.getValue();
            g.text(font, Component.literal(txt), x + 24, t + 137, have >= e.getValue() ? GREEN : RED, false);
            x += slotW;
        }
        // price
        long bal = balance();
        String price = bal + "/" + sel.emeraldCost();
        int pw = font.width(price) + 14;
        icon(g, "coin", cx - pw / 2 + 5, t + 162, 10);
        g.text(font, Component.literal(price), cx - pw / 2 + 12, t + 158, bal >= sel.emeraldCost() ? INK : RED, false);

        // status line (why it failed / what was made)
        if (status != null) {
            g.text(font, status, cx - font.width(status) / 2, t + 216, statusColor, false);
        } else if (blueprintLocked(sel)) {
            Component lock = Component.translatable("gui.mcslime.refinery.locked_blueprint");
            g.text(font, lock, cx - font.width(lock) / 2, t + 216, RED, false);
        }

        boolean hoverBuy = mouseX >= cx - 34 && mouseX <= cx + 34 && mouseY >= t + 186 && mouseY <= t + 204;
        int buyCol = own ? 0xFFC8C0B0 : (hoverBuy ? 0xFFFF6E9E : PINK);
        pill(g, cx - 34, t + 186, cx + 34, t + 204, buyCol);
        Component buy = Component.translatable(own ? "gui.mcslime.refinery.owned_short" : "gui.mcslime.ranch.buy");
        g.text(font, buy, cx - font.width(buy) / 2, t + 191, WHITE, false);
        pill(g, cx + 92, t + 186, cx + 114, t + 204, 0xFFE8E4EE);
        g.text(font, Component.literal("X"), cx + 100, t + 191, INK, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
