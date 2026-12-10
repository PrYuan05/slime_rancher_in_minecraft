package com.pryuan.mcslime.client.screen;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.render.CorralZoneClientCache;
import com.pryuan.mcslime.client.render.ZoningPreviewRenderer;
import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;

/**
 * SR2-style floating ranch menu (opened with the Ranch Zoning Tool): a cream card with a carousel of round
 * icon bubbles, the picked one big in a teal bubble, its name on a teal pill, a white description box,
 * the price with an emerald coin and a BUY pill.
 * - Standing in a corral: that corral's upgrades (higher walls, lower walls, air net, solar shield, remove).
 * - Elsewhere: what to build (polygon / round corral, garden plot), plus undo / cancel while drawing and
 *   removing the garden you stand in. Corrals and gardens are previewed on the ground while placing.
 * Keys: A/D or arrows to browse, Enter/Space to buy, Esc to close.
 */
public class RanchMenuScreen extends Screen {
    private record Option(String icon, Component name, Component desc, int cost, boolean enabled, boolean confirm, Runnable action) {}

    private static final int CREAM = 0xFFF6EBCB, CREAM_D = 0xFFE2CFA0, TEAL = 0xFF2BB5C9, TEAL_L = 0xFF7FD9E4,
            TAN = 0xFFD9BC8A, PINK = 0xFFEE4E86, WHITE = 0xFFFFFDF8, INK = 0xFF4A4060, GREY = 0xFF8A8AA0;

    private final String zoneId;            // null = build menu
    private int index = 0;
    private boolean armed = false;          // confirm step for destructive options
    private List<Option> options = List.of();

    public RanchMenuScreen(String zoneId) {
        super(Component.translatable(zoneId == null ? "gui.mcslime.ranch.build" : "gui.mcslime.ranch.corral"));
        this.zoneId = zoneId;
        this.index = zoneId == null ? 0 : 1;
    }

    // ------------------------------------------------------------------ options
    private CorralZone zone() {
        if (zoneId == null) return null;
        for (CorralZone z : CorralZoneClientCache.getZones()) if (z.id().equals(zoneId)) return z;
        return null;
    }

    private void corral(int action) {
        ClientPacketDistributor.sendToServer(new McSlimeNetwork.CorralActionPayload(zoneId, action));
    }

    private void tool(int action, boolean close) {
        ClientPacketDistributor.sendToServer(new McSlimeNetwork.RanchToolPayload(action));
        if (close) this.onClose();
    }

    private List<Option> buildOptions() {
        List<Option> o = new ArrayList<>();
        CorralZone z = zone();
        if (zoneId != null) {
            if (z == null) return o;
            int lv = z.effectiveWallLevel();
            int refund = z.upgradeValue() / 2;
            o.add(new Option("trash", tr("remove"), tr("remove_desc", refund), -1, true, true, () -> { corral(4); onClose(); }));
            boolean max = lv >= CorralZoneSavedData.MAX_WALL_LEVEL;
            o.add(new Option("high_walls", max ? tr("walls_max") : tr("walls_up", lv + 1),
                    tr("walls_desc", String.format("%.1f", z.wallHeight()), max ? "-" : String.format("%.1f", z.wallHeightAt(lv + 1))),
                    max ? -1 : CorralZoneSavedData.wallUpgradeCost(lv + 1), !max, false, () -> corral(0)));
            if (lv > 1) {
                o.add(new Option("lower_walls", tr("walls_down"), tr("walls_down_desc"), -1, true, false, () -> corral(1)));
            }
            o.add(new Option("air_net", z.airNet() ? tr("net_off") : tr("net_on"), tr("net_desc"),
                    z.airNet() ? -1 : CorralZoneSavedData.AIR_NET_COST, true, false, () -> corral(2)));
            o.add(new Option("solar_shield", z.solarShield() ? tr("solar_off") : tr("solar_on"), tr("solar_desc"),
                    z.solarShield() ? -1 : CorralZoneSavedData.SOLAR_SHIELD_COST, true, false, () -> corral(3)));
            // building type: a plain corral can become an Incinerator, a Pond or a Coop (one at a time)
            if (z.isPlainCorral() || z.incinerator())
                o.add(new Option("incinerator", z.incinerator() ? tr("incin_off") : tr("incin_on"), tr("incin_desc"),
                        z.incinerator() ? -1 : CorralZoneSavedData.INCINERATOR_COST, true, z.incinerator(), () -> corral(8)));
            if (z.isPlainCorral() || z.pond())
                o.add(new Option("pond", z.pond() ? tr("pond_off") : tr("pond_on"), tr("pond_desc"),
                        z.pond() ? -1 : CorralZoneSavedData.POND_COST, true, z.pond(), () -> corral(9)));
            if (z.isPlainCorral() || z.coop())
                o.add(new Option("coop", z.coop() ? tr("coop_off") : tr("coop_on"), tr("coop_desc"),
                        z.coop() ? -1 : CorralZoneSavedData.COOP_COST, true, z.coop(), () -> corral(10)));
            if (z.coop()) {
                boolean sg = z.has(CorralZoneSavedData.CorralZone.SPRING_GRASS), vt = z.has(CorralZoneSavedData.CorralZone.VITAMIZER),
                        ec = z.has(CorralZoneSavedData.CorralZone.ELDER_COLLECTOR);
                o.add(new Option("spring_grass", sg ? tr("spring_off") : tr("spring_on"), tr("spring_desc"),
                        sg ? -1 : CorralZoneSavedData.SPRING_GRASS_COST, true, sg, () -> corral(11)));
                o.add(new Option("vitamizer", vt ? tr("vita_off") : tr("vita_on"), tr("vita_desc"),
                        vt ? -1 : CorralZoneSavedData.VITAMIZER_COST, true, vt, () -> corral(12)));
                o.add(new Option("elder_collector", ec ? tr("elder_off") : tr("elder_on"), tr("elder_desc", z.elderStored()),
                        ec ? -1 : CorralZoneSavedData.ELDER_COLLECTOR_COST, true, ec, () -> corral(13)));
                if (z.elderStored() > 0)
                    o.add(new Option("elder_release", tr("elder_release", z.elderStored()), tr("elder_release_desc"), -1, true, false, () -> corral(14)));
            }
            var lvl = Minecraft.getInstance().level;
            int feederLv = lvl == null ? 0 : com.pryuan.mcslime.ranch.CorralDevices.tierOf(lvl, z,
                    com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER);
            int collectorLv = lvl == null ? 0 : com.pryuan.mcslime.ranch.CorralDevices.tierOf(lvl, z,
                    com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR);
            int musicLv = lvl == null ? 0 : com.pryuan.mcslime.ranch.CorralDevices.tierOf(lvl, z,
                    com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX);

            o.add(deviceOption("auto_feeder", "feeder", feederLv,
                    com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER, () -> corral(5)));
            o.add(deviceOption("plort_collector", "collector", collectorLv,
                    com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR, () -> corral(6)));
            if (collectorLv > 0) {   // each collector keeps 2 plort types: more types take another one on another corner
                int collectors = com.pryuan.mcslime.ranch.CorralDevices.findAll(lvl, z,
                        com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR).size();
                o.add(new Option("plort_collector", tr("collector_add", collectors + 1), tr("collector_add_desc"),
                        com.pryuan.mcslime.ranch.CorralDevices.installCost(com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR),
                        true, false, () -> corral(16)));
            }
            o.add(deviceOption("music_box", "music", musicLv,
                    com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX, () -> corral(7)));
            o.add(new Option("poly_corral", z.decorMode() ? tr("decor_off") : tr("decor_on"), tr("decor_desc"),
                    -1, true, z.decorMode(), () -> corral(15)));
        } else {
            o.add(new Option("poly_corral", tr("poly"), tr("poly_desc"), -1, true, false, () -> tool(0, true)));
            o.add(new Option("round_corral", tr("round"), tr("round_desc"), -1, true, false, () -> tool(1, true)));
            o.add(new Option("garden", tr("garden"), tr("garden_desc"),
                    com.pryuan.mcslime.item.RanchZoningToolItem.GARDEN_COST, true, false, () -> tool(2, true)));
            if (ZoningPreviewRenderer.hasDraft()) {
                o.add(new Option("undo", tr("undo"), tr("undo_desc"), -1, true, false, () -> tool(3, false)));
                o.add(new Option("cancel", tr("cancel"), tr("cancel_desc"), -1, true, false, () -> tool(4, false)));
            }
            net.minecraft.core.BlockPos gardenCenter = standingGardenCenter();
            if (gardenCenter != null) {
                var lvl = Minecraft.getInstance().level;
                int soilLv = lvl == null ? 0 : com.pryuan.mcslime.ranch.GardenDevices.soilLevelOf(lvl, gardenCenter);
                int sprLv = lvl == null ? 0 : com.pryuan.mcslime.ranch.GardenDevices.tierOf(lvl, gardenCenter,
                        com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.SPRINKLER);
                int scareLv = lvl == null ? 0 : com.pryuan.mcslime.ranch.GardenDevices.tierOf(lvl, gardenCenter,
                        com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.SCARECROW);
                int harvLv = lvl == null ? 0 : com.pryuan.mcslime.ranch.GardenDevices.tierOf(lvl, gardenCenter,
                        com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.HARVESTER);

                if (soilLv < 2) {
                    int nextSoil = soilLv + 1;
                    o.add(new Option("garden", tr("soil_up", nextSoil), tr("soil_desc"),
                            com.pryuan.mcslime.ranch.GardenDevices.soilUpgradeCost(nextSoil), true, false, () -> tool(6, false)));
                } else {
                    o.add(new Option("garden", tr("soil_max"), tr("soil_desc"), -1, false, false, () -> {}));
                }
                o.add(gardenDeviceOption("sprinkler", "sprinkler", sprLv,
                        com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.SPRINKLER, () -> tool(7, false)));
                o.add(gardenDeviceOption("scarecrow", "scarecrow", scareLv,
                        com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.SCARECROW, () -> tool(8, false)));
                o.add(gardenDeviceOption("harvester", "harvester", harvLv,
                        com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.HARVESTER, () -> tool(9, false)));
                o.add(new Option("trash", tr("garden_remove"), tr("garden_remove_desc"), -1, true, true, () -> tool(5, true)));
            }
        }
        return o;
    }

    @org.jetbrains.annotations.Nullable
    public static net.minecraft.core.BlockPos standingGardenCenter() {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null) return null;
        var lvl = p.level();
        java.util.List<net.minecraft.core.BlockPos> seeds = new java.util.ArrayList<>();
        if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bhr) {
            seeds.add(bhr.getBlockPos());
        }
        for (int dy = 0; dy <= 2; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    seeds.add(p.blockPosition().offset(dx, -dy, dz));
                }
            }
        }
        for (net.minecraft.core.BlockPos base : seeds) {
            var st = lvl.getBlockState(base);
            if (st.is(McSlimeBlocks.NUTRIENT_SOIL.get())
                    || st.is(McSlimeBlocks.GARDEN_RAIL.get())
                    || st.is(McSlimeBlocks.GARDEN_DOME.get())) {
                // Find center of the 7x7 nutrient soil bed
                int minX = base.getX(), maxX = base.getX(), minZ = base.getZ(), maxZ = base.getZ();
                int y = st.is(McSlimeBlocks.GARDEN_RAIL.get()) ? base.getY() : base.getY();
                for (int dx = -8; dx <= 8; dx++) {
                    for (int dz = -8; dz <= 8; dz++) {
                        for (int sy = -1; sy <= 1; sy++) {
                            var sp = base.offset(dx, sy, dz);
                            if (lvl.getBlockState(sp).is(McSlimeBlocks.NUTRIENT_SOIL.get())) {
                                minX = Math.min(minX, sp.getX()); maxX = Math.max(maxX, sp.getX());
                                minZ = Math.min(minZ, sp.getZ()); maxZ = Math.max(maxZ, sp.getZ());
                                y = sp.getY();
                            }
                        }
                    }
                }
                return new net.minecraft.core.BlockPos((minX + maxX) / 2, y, (minZ + maxZ) / 2);
            }
        }
        return null;
    }

    private static Option gardenDeviceOption(String icon, String keyPrefix, int currentLv,
                                             com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind kind, Runnable action) {
        int max = com.pryuan.mcslime.ranch.GardenDevices.maxTier(kind);
        if (currentLv == 0) {
            return new Option(icon, tr(keyPrefix + "_on"), tr(keyPrefix + "_desc"),
                    com.pryuan.mcslime.ranch.GardenDevices.installCost(kind), true, false, action);
        }
        if (currentLv < max) {
            int nextLv = currentLv + 1;
            return new Option(icon, tr(keyPrefix + "_up", nextLv), tr(keyPrefix + "_desc"),
                    com.pryuan.mcslime.ranch.GardenDevices.upgradeCost(kind, nextLv), true, false, action);
        }
        return new Option(icon, tr(keyPrefix + "_max"), tr(keyPrefix + "_desc"), -1, false, false, () -> {});
    }

    private boolean standingOnGarden() {
        var p = Minecraft.getInstance().player;
        if (p == null) return false;
        for (int dy = 0; dy <= 2; dy++) {
            var st = p.level().getBlockState(p.blockPosition().below(dy));
            if (st.is(McSlimeBlocks.NUTRIENT_SOIL.get()) || st.is(McSlimeBlocks.GARDEN_RAIL.get())) return true;
        }
        return false;
    }

    private static Option deviceOption(String icon, String keyPrefix, int currentLv,
                                       com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind kind, Runnable action) {
        if (currentLv == 0) {
            int cost = com.pryuan.mcslime.ranch.CorralDevices.installCost(kind);
            return new Option(icon, tr(keyPrefix + "_on"), tr(keyPrefix + "_desc"), cost, true, false, action);
        }
        if (currentLv < 3) {
            int nextLv = currentLv + 1;
            int cost = com.pryuan.mcslime.ranch.CorralDevices.upgradeCost(kind, nextLv);
            return new Option(icon, tr(keyPrefix + "_up", nextLv), tr(keyPrefix + "_desc"), cost, true, false, action);
        }
        return new Option(icon, tr(keyPrefix + "_off"), tr(keyPrefix + "_desc"), -1, true, true, action);
    }

    private static Component tr(String k, Object... args) {
        return Component.translatable("gui.mcslime.ranch." + k, args);
    }

    @Override
    protected void init() {
        options = buildOptions();
        index = Math.max(0, Math.min(index, options.size() - 1));
    }

    @Override
    public void tick() {
        options = buildOptions();
        if (options.isEmpty()) { onClose(); return; }
        index = Math.max(0, Math.min(index, options.size() - 1));
    }

    private void move(int d) {
        if (options.isEmpty()) return;
        index = Math.floorMod(index + d, options.size());
        armed = false;
    }

    private void buy() {
        if (options.isEmpty()) return;
        Option op = options.get(index);
        if (!op.enabled()) return;
        if (op.confirm() && !armed) { armed = true; return; }
        armed = false;
        op.action().run();
    }

    // ------------------------------------------------------------------ geometry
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
            int bx = cx + bubbleX(off);
            if (Math.hypot(mx - bx, my - rowY) < 19) { move(off); return true; }
        }
        if (mx >= cx - 34 && mx <= cx + 34 && my >= t + 186 && my <= t + 204) { buy(); return true; }
        if (mx >= cx + 92 && mx <= cx + 114 && my >= t + 186 && my <= t + 204) { onClose(); return true; }
        if (mx >= cx - 140 && mx <= cx - 108 && my >= t - 2 && my <= t + 14) { onClose(); return true; }
        return super.mouseClicked(e, dbl);
    }

    private static int bubbleX(int off) {
        return off == 0 ? 0 : (int) Math.signum(off) * (Math.abs(off) == 1 ? 86 : 140);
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
        if (options.isEmpty()) return;
        var font = this.font;
        int cx = cx(), t = top();

        // card with SR2-like side lobes
        roundBox(g, cx - 150, t + 18, cx + 150, t + 214, 26, CREAM_D);
        roundBox(g, cx - 148, t + 20, cx + 148, t + 212, 24, CREAM);
        disc(g, cx - 152, t + 74, 18, CREAM);
        disc(g, cx + 152, t + 74, 18, CREAM);
        disc(g, cx - 160, t + 74, 6, TAN);

        // ESC pill + title pill
        pill(g, cx - 140, t - 2, cx - 108, t + 14, 0xFFE8E4EE);
        g.text(font, Component.literal("ESC"), cx - 133, t + 2, INK, false);
        pill(g, cx - 64, t - 4, cx + 64, t + 16, TEAL);
        Component title = this.title;
        g.text(font, title, cx - font.width(title) / 2, t + 2, WHITE, false);
        Component sub = Component.translatable(zoneId == null ? "gui.mcslime.ranch.sub_build" : "gui.mcslime.ranch.sub_upgrades");
        g.text(font, sub, cx - font.width(sub) / 2, t + 30, 0xFFB8A57A, false);

        // carousel
        int rowY = t + 74;
        int n = options.size();
        for (int off = -2; off <= 2; off++) {
            if (off == 0 || n < 2) continue;
            if (Math.abs(off) == 2 && n < 4) continue;
            Option op = options.get(Math.floorMod(index + off, n));
            int bx = cx + bubbleX(off);
            int r = Math.abs(off) == 1 ? 18 : 15;
            disc(g, bx, rowY, r, TAN);
            icon(g, op.icon(), bx, rowY, Math.abs(off) == 1 ? 26 : 22);
            if (!op.enabled()) disc(g, bx, rowY, r, 0x66F6EBCB);
        }
        Option sel = options.get(index);
        disc(g, cx, rowY, 30, TEAL);
        disc(g, cx, rowY, 25, TEAL_L);
        icon(g, sel.icon(), cx, rowY, 40);
        if (n > 1) {
            arrow(g, cx - 46, rowY, -1, PINK);
            arrow(g, cx + 46, rowY, 1, PINK);
        }

        // name pill
        pill(g, cx - 100, t + 104, cx + 100, t + 124, TEAL);
        String name = sel.name().getString().toUpperCase(java.util.Locale.ROOT);
        g.text(font, Component.literal(name), cx - font.width(name) / 2, t + 110, WHITE, false);

        // description
        roundBox(g, cx - 128, t + 122, cx + 128, t + 180, 12, WHITE);
        List<FormattedCharSequence> lines = font.split(sel.desc(), 236);
        int ly = t + 130;
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            g.text(font, lines.get(i), cx - 116, ly, INK, false);
            ly += 11;
        }
        // price
        if (sel.cost() >= 0) {
            long bal = Minecraft.getInstance().player != null
                    ? Minecraft.getInstance().player.getData(McSlimeAttachments.EMERALD_POUCH).getBalance() : 0;
            String price = bal + "/" + sel.cost();
            int pw = font.width(price) + 14;
            icon(g, "coin", cx - pw / 2 + 5, t + 170, 10);
            g.text(font, Component.literal(price), cx - pw / 2 + 12, t + 166, bal >= sel.cost() ? INK : 0xFFC0405A, false);
        }

        // BUY + X
        boolean hoverBuy = mouseX >= cx - 34 && mouseX <= cx + 34 && mouseY >= t + 186 && mouseY <= t + 204;
        int buyCol = !sel.enabled() ? 0xFFC8C0B0 : (armed ? 0xFFE0402E : (hoverBuy ? 0xFFFF6E9E : PINK));
        pill(g, cx - 34, t + 186, cx + 34, t + 204, buyCol);
        Component buy = Component.translatable(armed ? "gui.mcslime.ranch.confirm"
                : (sel.cost() >= 0 ? "gui.mcslime.ranch.buy" : "gui.mcslime.ranch.choose"));
        g.text(font, buy, cx - font.width(buy) / 2, t + 191, WHITE, false);
        pill(g, cx + 92, t + 186, cx + 114, t + 204, 0xFFE8E4EE);
        g.text(font, Component.literal("X"), cx + 100, t + 191, INK, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
