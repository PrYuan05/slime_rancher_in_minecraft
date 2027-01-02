package com.pryuan.mcslime.client.map;

import com.mojang.blaze3d.platform.InputConstants;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.McSlimeClient;
import com.pryuan.mcslime.client.exploration.ExplorationClientState;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.progression.MapNodeTracker;
import com.pryuan.mcslime.progression.RegionMap;
import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import com.pryuan.mcslime.world.archipelago.SpawnPlateau;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMap;
import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import java.util.HashSet;
import java.util.Set;

/**
 * 區域地圖（M 鍵，可改鍵）：SR2 的地圖畫面。白色圓角框、青色標題膠囊、米白的區名膠囊、右下的節點數。
 * 還沒啟動地圖資料節點的區域蓋著白色雲團；節點啟動後，下次打開地圖時那塊的雲會往外散開淡掉（每個世界只播一次）。
 * 標記：玩家（位置與面向）、已啟動的節點、已發現的傳送門、牧場／出生平台。滾輪縮放、拖曳平移、Tab 換 Grey Labyrinth 的地圖。
 */
public class RegionMapScreen extends Screen {
    private static final Identifier CLOUD = McSlimeMod.id("textures/gui/map/cloud.png");
    private static final Identifier PLAYER = McSlimeMod.id("textures/gui/map/player.png");
    private static final Identifier NODE = McSlimeMod.id("textures/gui/map/node.png");
    private static final Identifier PORTAL = McSlimeMod.id("textures/gui/map/portal.png");
    private static final Identifier RANCH = McSlimeMod.id("textures/gui/map/ranch.png");
    private static final Identifier PILL = McSlimeMod.id("textures/gui/map/pill.png");
    private static final Identifier FRAME = McSlimeMod.id("textures/gui/map/frame.png");
    private static final Identifier ZOOM_BAR = McSlimeMod.id("textures/gui/map/zoom_bar.png");

    private static final int TEAL = 0xFF34BEC6, CREAM = 0xFFF8F1DC, INK = 0xFF5B4A3C, WHITE = 0xFFFFFFFF;
    /** Seconds: the wait before clouds clear, the spread of start times from the node outward, one puff's fade. */
    private static final float CLEAR_WAIT = 0.6F, CLEAR_SPREAD = 1.1F, CLEAR_FADE = 0.9F;

    private boolean labyrinth;
    private double zoom = -1, camX, camY;
    private int vx0, vy0, vx1, vy1;
    private final long openedAt = Util.getMillis();
    private boolean[] revealed;
    private Set<String> seen;
    private boolean[] clearing;
    private float[] clearReach;
    private boolean clearSaved;

    public RegionMapScreen() {
        super(Component.translatable("screen.mcslime.region_map"));
        Minecraft mc = Minecraft.getInstance();
        labyrinth = mc.level != null && mc.level.dimension() == LabyrinthDimension.LEVEL;
        RegionMapClient.request();
    }

    @Override
    protected void init() {
        super.init();
        vx0 = 22;
        vy0 = 30;
        vx1 = this.width - 22;
        vy1 = this.height - 26;
    }

    // ------------------------------------------------------------------ map geometry

    private int mapSize() {
        return labyrinth ? RegionMapClient.LAB_SIZE : RegionMap.SIZE;
    }

    private double mapX(double worldX) {
        return labyrinth ? RegionMapClient.labPixelOf(worldX, true) : RegionMap.pixelOf(worldX);
    }

    private double mapZ(double worldZ) {
        return labyrinth ? RegionMapClient.labPixelOf(worldZ, false) : RegionMap.pixelOf(worldZ);
    }

    private double fitZoom() {
        return Math.min(vx1 - vx0, vy1 - vy0) / (double) mapSize();
    }

    private void resetView() {
        zoom = fitZoom() * (labyrinth ? 1.4 : 1.7);
        Minecraft mc = Minecraft.getInstance();
        boolean here = mc.player != null && (mc.level.dimension() == LabyrinthDimension.LEVEL) == labyrinth;
        camX = here ? mapX(mc.player.getX()) : mapSize() / 2.0;
        camY = here ? mapZ(mc.player.getZ()) : mapSize() / 2.0;
        clampCam();
    }

    private void clampCam() {
        camX = Mth.clamp(camX, 0, mapSize());
        camY = Mth.clamp(camY, 0, mapSize());
    }

    private double sx(double mx) {
        return (vx0 + vx1) / 2.0 + (mx - camX) * zoom;
    }

    private double sy(double my) {
        return (vy0 + vy1) / 2.0 + (my - camY) * zoom;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(gui, mouseX, mouseY, partialTick);
        boolean ready = labyrinth ? RegionMapClient.labyrinthReady() : RegionMapClient.islandReady();
        if (ready && zoom < 0) resetView();
        if (revealed == null && !labyrinth && ready) startReveal();

        gui.fill(vx0 + 3, vy0 + 3, vx1 - 3, vy1 - 3, 0xFF1B5A84);
        gui.enableScissor(vx0 + 3, vy0 + 3, vx1 - 3, vy1 - 3);
        if (ready) {
            drawOpenWater(gui);
            int x0 = (int) Math.round(sx(0)), y0 = (int) Math.round(sy(0));
            int x1 = (int) Math.round(sx(mapSize())), y1 = (int) Math.round(sy(mapSize()));
            gui.blit(labyrinth ? RegionMapClient.LABYRINTH_TEX : RegionMapClient.ISLAND_TEX, x0, y0, x1, y1, 0.0F, 1.0F, 0.0F, 1.0F);
            if (!labyrinth) drawClouds(gui);
            drawMarkers(gui);
        } else {
            gui.centeredText(this.font, Component.translatable("screen.mcslime.region_map.loading"), (vx0 + vx1) / 2, (vy0 + vy1) / 2, WHITE);
        }
        gui.disableScissor();
        nineSlice(gui, vx0, vy0, vx1, vy1);
        if (ready && zoom > 0) {
            // SR2's upright zoom bar: the knob slides up the track as the map zooms in
            int bx = vx0 + 10, by = vy1 - 64 - 26;
            gui.blit(RenderPipelines.GUI_TEXTURED, ZOOM_BAR, bx, by, 0.0F, 0.0F, 16, 64, 16, 64);
            double f = Math.log(zoom / (fitZoom() * 0.9)) / Math.log(10 / 0.9);
            int ky = (int) Math.round(by + 64 - 17 - Mth.clamp(f, 0, 1) * (64 - 34));
            gui.blit(RenderPipelines.GUI_TEXTURED, PILL, bx + 3, ky - 5, 0.0F, 0.0F, 10, 10, 16, 16, 16, 16, TEAL);
        }

        // title pill (top centre), region pill (bottom centre), node counter (bottom right), hints (bottom left)
        Component title = Component.translatable(labyrinth ? "screen.mcslime.region_map.labyrinth" : "screen.mcslime.region_map.island");
        int tw = this.font.width(title) + 36;
        pill(gui, (this.width - tw) / 2, vy0 - 11, tw, 20, TEAL);
        gui.centeredText(this.font, title, this.width / 2, vy0 - 5, WHITE);

        Component here = regionName(mouseX, mouseY);
        int rw = Math.max(120, this.font.width(here) + 40);
        pill(gui, (this.width - rw) / 2, vy1 - 12, rw, 20, CREAM);
        gui.centeredText(this.font, here, this.width / 2, vy1 - 6, INK);

        var nodes = labyrinth ? MapNodeTracker.LABYRINTH_NODES : MapNodeTracker.ALL_NODES;
        String count = MapNodeTracker.countUnlocked(nodes, ExplorationClientState.getUnlockedFlags()) + "/" + nodes.size();
        int cw = this.font.width(count) + 38;
        int cx = vx1 - cw - 14;
        pill(gui, cx, vy1 - 12, cw, 20, CREAM);
        gui.blit(RenderPipelines.GUI_TEXTURED, NODE, cx + 5, vy1 - 10, 0.0F, 0.0F, 16, 16, 16, 16);
        gui.text(this.font, count, cx + 25, vy1 - 6, INK, false);

        Component hint = Component.translatable("screen.mcslime.region_map.hint", McSlimeClient.KEY_REGION_MAP.getTranslatedKeyMessage());
        gui.text(this.font, hint, vx0 + 10, this.height - 12, 0xFFE8E2F2, true);
    }

    private Component regionName(int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        double mx, my;
        if (mouseX > vx0 && mouseX < vx1 && mouseY > vy0 && mouseY < vy1 && zoom > 0) {
            mx = camX + (mouseX - (vx0 + vx1) / 2.0) / zoom;
            my = camY + (mouseY - (vy0 + vy1) / 2.0) / zoom;
        } else if (mc.player != null) {
            mx = mapX(mc.player.getX());
            my = mapZ(mc.player.getZ());
        } else {
            return Component.empty();
        }
        if (labyrinth) {
            LabyrinthZone zone = RegionMapClient.labZone((int) mx, (int) my);
            return Component.translatable("screen.mcslime.region_map.wing." + switch (zone == null ? LabyrinthZone.SKY : zone) {
                case CORE -> 0;
                case LAVA -> 1;
                case WATER -> 2;
                case DREAM -> 3;
                case TERRARIUM -> 4;
                case SKY -> 5;
            });
        }
        int i = (int) mx, j = (int) my;
        int zone = RegionMapClient.zoneAt(i, j);
        if (zone == RegionMap.SEA) return Component.translatable("biome.mcslime.slime_sea");
        int r = RegionMapClient.regionAt(i, j);
        if (r < 0 || revealed == null || !revealed[r]) return Component.translatable("screen.mcslime.region_map.unexplored");
        return Component.translatable(RegionMap.zoneKey(zone));
    }

    /** Which nodes are open, which of them clear now (open but not yet shown in this world), and how far each spreads. */
    private void startReveal() {
        revealed = RegionMapClient.revealed(ExplorationClientState.getUnlockedFlags());
        seen = RegionMapClient.seen();
        int n = revealed.length;
        clearing = new boolean[n];
        clearReach = new float[n];
        for (int k = 0; k < n; k++) clearing[k] = revealed[k] && !seen.contains(MapNodeTracker.ALL_NODES.get(k).id());
        for (RegionMapClient.Puff p : RegionMapClient.puffs()) {
            float d = puffDistance(p);
            if (d > clearReach[p.node()]) clearReach[p.node()] = d;
        }
        boolean any = false;
        for (boolean c : clearing) any |= c;
        clearSaved = !any;
    }

    private float puffDistance(RegionMapClient.Puff p) {
        var pos = MapNodeTracker.ALL_NODES.get(p.node()).pos();
        return (float) Math.hypot(p.x() - RegionMap.pixelOf(pos.getX()), p.y() - RegionMap.pixelOf(pos.getZ()));
    }

    private void drawClouds(GuiGraphicsExtractor gui) {
        if (revealed == null) return;
        float t = (Util.getMillis() - openedAt) / 1000.0F;
        int n = revealed.length;
        // the merged cover: before the clearing starts it still hides the nodes about to clear; then those break
        // up into loose puffs that blow away while the rest stays one mass
        boolean[] after = new boolean[n], before = new boolean[n];
        for (int k = 0; k < n; k++) {
            after[k] = !revealed[k];
            before[k] = !revealed[k] || clearing[k];
        }
        boolean waiting = t < CLEAR_WAIT;
        Identifier cover = RegionMapClient.cloudCover(waiting ? before : after);
        if (waiting) RegionMapClient.cloudCover(after);   // paint the after-cover early so the switch is seamless
        if (cover != null) {
            int x0 = (int) Math.round(sx(0)), y0 = (int) Math.round(sy(0));
            int x1 = (int) Math.round(sx(mapSize())), y1 = (int) Math.round(sy(mapSize()));
            gui.blit(cover, x0, y0, x1, y1, 0.0F, 1.0F, 0.0F, 1.0F);
        }
        for (RegionMapClient.Puff p : RegionMapClient.puffs()) {
            int k = p.node();
            float scale = 1.0F, alpha = 1.0F, dx = 0, dy = 0;
            if (cover != null && !(revealed[k] && clearing[k] && !waiting)) continue;   // inside the merged cover
            if (revealed[k]) {
                if (!clearing[k]) continue;
                float reach = Math.max(1.0F, clearReach[k]);
                float d = puffDistance(p);
                float start = CLEAR_WAIT + CLEAR_SPREAD * d / reach;
                float q = Mth.clamp((t - start) / CLEAR_FADE, 0.0F, 1.0F);
                if (q >= 1.0F) continue;
                float e = q * q * (3 - 2 * q);
                scale = 1.0F + 0.45F * e;
                alpha = 1.0F - e;
                // drift away from the node, as if blown outward
                var pos = MapNodeTracker.ALL_NODES.get(k).pos();
                float ax = p.x() - (float) RegionMap.pixelOf(pos.getX()), ay = p.y() - (float) RegionMap.pixelOf(pos.getZ());
                float len = Math.max(1.0F, (float) Math.hypot(ax, ay));
                dx = ax / len * 16.0F * e;
                dy = ay / len * 16.0F * e;
            }
            double r = p.r() * scale * zoom;
            int x = (int) Math.round(sx(p.x() + dx) - r), y = (int) Math.round(sy(p.y() + dy) - r), s = (int) Math.round(2 * r);
            if (x > vx1 || y > vy1 || x + s < vx0 || y + s < vy0 || s <= 0) continue;
            int a = Mth.clamp((int) (alpha * 255), 0, 255);
            gui.blit(RenderPipelines.GUI_TEXTURED, CLOUD, x, y, 0.0F, 0.0F, s, s, 64, 64, 64, 64, (a << 24) | 0xFFFFFF);
        }
        if (!clearSaved && t > CLEAR_WAIT + CLEAR_SPREAD + CLEAR_FADE + 0.2F) {
            clearSaved = true;
            Set<String> all = new HashSet<>(seen);
            for (int k = 0; k < revealed.length; k++) if (revealed[k]) all.add(MapNodeTracker.ALL_NODES.get(k).id());
            RegionMapClient.markSeen(all);
        }
    }

    private void drawMarkers(GuiGraphicsExtractor gui) {
        Minecraft mc = Minecraft.getInstance();
        Set<String> flags = ExplorationClientState.getUnlockedFlags();
        if (labyrinth) {
            icon(gui, PORTAL, mapX(LabyrinthDimension.LAVA_ENTRY_POS.getX()), mapZ(LabyrinthDimension.LAVA_ENTRY_POS.getZ()));
            icon(gui, PORTAL, mapX(LabyrinthDimension.WATER_ENTRY_POS.getX()), mapZ(LabyrinthDimension.WATER_ENTRY_POS.getZ()));
            // the portals home that rise once their Gordo has burst
            for (LabyrinthMap.Gordo g : LabyrinthMap.get().gordos())
                if (!g.link().isEmpty() && flags.contains(g.link())) icon(gui, PORTAL, mapX(g.at().getX()), mapZ(g.at().getZ()));
            for (MapNodeTracker.NodeSpec n : MapNodeTracker.LABYRINTH_NODES)
                if (flags.contains(n.id())) icon(gui, NODE, mapX(n.pos().getX()), mapZ(n.pos().getZ()));
        } else {
            icon(gui, RANCH, mapX(0), mapZ(0));
            // the switch portals' far ends (#79 dropped the old SHORTCUT_SITES list; the Gordo return pads are placed
            // by the story anchors at runtime, so the map shows the fixed arrival pads once their switch is on)
            if (flags.contains(PortalNetwork.SWITCH_EMBER) && shown(PortalNetwork.EMBER_ARRIVAL.getX(), PortalNetwork.EMBER_ARRIVAL.getZ()))
                icon(gui, PORTAL, mapX(PortalNetwork.EMBER_ARRIVAL.getX()), mapZ(PortalNetwork.EMBER_ARRIVAL.getZ()));
            if (flags.contains(PortalNetwork.SWITCH_STARLIGHT) && shown(PortalNetwork.STARLIGHT_ARRIVAL.getX(), PortalNetwork.STARLIGHT_ARRIVAL.getZ()))
                icon(gui, PORTAL, mapX(PortalNetwork.STARLIGHT_ARRIVAL.getX()), mapZ(PortalNetwork.STARLIGHT_ARRIVAL.getZ()));
            if (zoom >= fitZoom() * 4) {   // the plateau pads sit close together: only once zoomed in on the ranch
                for (PortalNetwork.Pad pad : PortalNetwork.PLATEAU_PADS) {
                    if (!pad.unlockFlag().isEmpty() && !flags.contains(pad.unlockFlag())) continue;
                    var spot = SpawnPlateau.padSpot(pad.linkId());
                    if (spot != null) icon(gui, PORTAL, mapX(spot.getX()), mapZ(spot.getZ()));
                }
            }
            for (int k = 0; k < MapNodeTracker.ALL_NODES.size(); k++) {
                if (revealed == null || !revealed[k]) continue;
                var pos = MapNodeTracker.ALL_NODES.get(k).pos();
                icon(gui, NODE, mapX(pos.getX()), mapZ(pos.getZ()));
            }
        }
        if (mc.player != null && (mc.level.dimension() == LabyrinthDimension.LEVEL) == labyrinth) {
            int x = (int) Math.round(sx(mapX(mc.player.getX()))), y = (int) Math.round(sy(mapZ(mc.player.getZ())));
            gui.pose().pushMatrix();
            gui.pose().translate(x, y);
            gui.pose().rotate((float) Math.toRadians(mc.player.getYRot() + 180.0F));
            gui.blit(RenderPipelines.GUI_TEXTURED, PLAYER, -8, -8, 0.0F, 0.0F, 16, 16, 16, 16);
            gui.pose().popMatrix();
            // SR2's white corner brackets around the player (they do not turn)
            int b = 11, l = 4;
            for (int sxn = -1; sxn <= 1; sxn += 2) for (int syn = -1; syn <= 1; syn += 2) {
                int cx = x + sxn * b, cy = y + syn * b;
                gui.fill(Math.min(cx, cx - sxn * l), cy - (syn > 0 ? 1 : 0), Math.max(cx, cx - sxn * l) + 1, cy + (syn > 0 ? 1 : 2), WHITE);
                gui.fill(cx - (sxn > 0 ? 1 : 0), Math.min(cy, cy - syn * l), cx + (sxn > 0 ? 1 : 2), Math.max(cy, cy - syn * l) + 1, WHITE);
            }
        }
    }

    /** The sea (or the labyrinth's cloud void) past the map's edge, tiled in step with the map's own waves. */
    private void drawOpenWater(GuiGraphicsExtractor gui) {
        RegionMapClient.ensureTiles();
        double perUnit = labyrinth ? 1 : RegionMapClient.UP;   // map texels per map unit
        int tw = labyrinth ? RegionMapClient.VOID_TW : RegionMapClient.SEA_TW, th = labyrinth ? RegionMapClient.VOID_TH : RegionMapClient.SEA_TH;
        double sw = tw / perUnit * zoom, sh = th / perUnit * zoom;
        if (sw < 2 || sh < 2) return;
        double ox = sx(0), oy = sy(0);
        int i0 = (int) Math.floor((vx0 - ox) / sw), i1 = (int) Math.ceil((vx1 - ox) / sw);
        int j0 = (int) Math.floor((vy0 - oy) / sh), j1 = (int) Math.ceil((vy1 - oy) / sh);
        Identifier tex = labyrinth ? RegionMapClient.VOID_TILE : RegionMapClient.SEA_TILE;
        for (int j = j0; j < j1; j++) for (int i = i0; i < i1; i++) {
            int x0 = (int) Math.round(ox + i * sw), x1 = (int) Math.round(ox + (i + 1) * sw);
            int y0 = (int) Math.round(oy + j * sh), y1 = (int) Math.round(oy + (j + 1) * sh);
            gui.blit(tex, x0, y0, x1, y1, 0.0F, 1.0F, 0.0F, 1.0F);
        }
    }

    /** A portal shows once the land under it is revealed. */
    private boolean shown(int x, int z) {
        int r = RegionMapClient.regionAt((int) RegionMap.pixelOf(x), (int) RegionMap.pixelOf(z));
        return r >= 0 && revealed != null && revealed[r];
    }

    private void icon(GuiGraphicsExtractor gui, Identifier tex, double mx, double my) {
        int x = (int) Math.round(sx(mx)) - 8, y = (int) Math.round(sy(my)) - 8;
        gui.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, 16, 16, 16, 16);
    }

    /** A capsule: two half circles from {@code pill.png} and a filled middle, tinted. */
    private static void pill(GuiGraphicsExtractor gui, int x, int y, int w, int h, int color) {
        int half = h / 2;
        gui.blit(RenderPipelines.GUI_TEXTURED, PILL, x, y, 0.0F, 0.0F, half, h, 8, 16, 16, 16, color);
        gui.fill(x + half, y, x + w - half, y + h, color);
        gui.blit(RenderPipelines.GUI_TEXTURED, PILL, x + w - half, y, 8.0F, 0.0F, half, h, 8, 16, 16, 16, color);
    }

    /** The white rounded frame from the 32 x 32 nine-slice (12 px corners). */
    private static void nineSlice(GuiGraphicsExtractor gui, int x0, int y0, int x1, int y1) {
        int c = 12, e = 8, w = x1 - x0, h = y1 - y0;
        gui.blit(RenderPipelines.GUI_TEXTURED, FRAME, x0, y0, 0, 0, c, c, c, c, 32, 32);
        gui.blit(RenderPipelines.GUI_TEXTURED, FRAME, x1 - c, y0, 20, 0, c, c, c, c, 32, 32);
        gui.blit(RenderPipelines.GUI_TEXTURED, FRAME, x0, y1 - c, 0, 20, c, c, c, c, 32, 32);
        gui.blit(RenderPipelines.GUI_TEXTURED, FRAME, x1 - c, y1 - c, 20, 20, c, c, c, c, 32, 32);
        gui.blit(RenderPipelines.GUI_TEXTURED, FRAME, x0 + c, y0, 12, 0, w - 2 * c, c, e, c, 32, 32);
        gui.blit(RenderPipelines.GUI_TEXTURED, FRAME, x0 + c, y1 - c, 12, 20, w - 2 * c, c, e, c, 32, 32);
        gui.blit(RenderPipelines.GUI_TEXTURED, FRAME, x0, y0 + c, 0, 12, c, h - 2 * c, c, e, 32, 32);
        gui.blit(RenderPipelines.GUI_TEXTURED, FRAME, x1 - c, y0 + c, 20, 12, c, h - 2 * c, c, e, 32, 32);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (zoom > 0) {
            camX -= dx / zoom;
            camY -= dy / zoom;
            clampCam();
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (zoom > 0 && sy != 0) zoomAt(mx, my, Math.pow(1.25, sy));
        return true;
    }

    private void zoomAt(double mx, double my, double factor) {
        double cx = (vx0 + vx1) / 2.0, cy = (vy0 + vy1) / 2.0;
        double px = camX + (mx - cx) / zoom, py = camY + (my - cy) / zoom;
        zoom = Mth.clamp(zoom * factor, fitZoom() * 0.9, fitZoom() * 10);
        camX = px - (mx - cx) / zoom;
        camY = py - (my - cy) / zoom;
        clampCam();
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (McSlimeClient.KEY_REGION_MAP.matches(e)) {
            onClose();
            return true;
        }
        if (k == InputConstants.KEY_TAB) {
            labyrinth = !labyrinth;
            zoom = -1;
            return true;
        }
        double cx = (vx0 + vx1) / 2.0, cy = (vy0 + vy1) / 2.0, pan = 40 / Math.max(zoom, 1e-3);
        if (k == InputConstants.KEY_EQUALS || k == InputConstants.KEY_ADD) { zoomAt(cx, cy, 1.25); return true; }
        if (k == InputConstants.KEY_MINUS || k == 333 /* GLFW_KEY_KP_SUBTRACT */) { zoomAt(cx, cy, 0.8); return true; }
        if (k == InputConstants.KEY_LEFT || k == InputConstants.KEY_A) { camX -= pan; clampCam(); return true; }
        if (k == InputConstants.KEY_RIGHT || k == InputConstants.KEY_D) { camX += pan; clampCam(); return true; }
        if (k == InputConstants.KEY_UP || k == InputConstants.KEY_W) { camY -= pan; clampCam(); return true; }
        if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_S) { camY += pan; clampCam(); return true; }
        if (k == InputConstants.KEY_SPACE) { resetView(); return true; }
        return super.keyPressed(e);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
