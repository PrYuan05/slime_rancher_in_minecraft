package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import com.pryuan.mcslime.world.gateway.RainbowArch;
import net.minecraft.nbt.CompoundTag;

import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_DRESSED;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_ROCK;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_WEATHERED;

/**
 * SR2's two ways into the Grey Labyrinth (behind the Boom Gordo in Ember Valley, behind the Flutter Gordo in Starlight
 * Strand): a beam puzzle whose receiver opens a beam door, and behind the door, in a rough rock chamber, the rainbow
 * arch with the 3 x 3 portal in front of it. The door, the arch's rainbow and the portal all share the receiver's flag.
 * All stone here is the ruin markers, so each zone's {@code LocalStoneProcessor} dresses it in its own rock.
 */
final class LabyrinthGateway {
    /** The beam door's slab: 3 x 3, the size of the labyrinth's own beam doors. */
    static final int DOOR = PlortDoorBlockEntity.LABYRINTH_SIZE;

    private LabyrinthGateway() {}

    /**
     * The beam door: a 3 x 3 slab with its controller at the bottom centre ({@code x, y, z}) spanning x
     * ({@code alongX}) or z, a frame of dressed stone with a weathered lintel round it, the wall past its ends, and the
     * way through cleared two blocks either side.
     */
    static void beamDoor(StoryStructureBuilder.TemplateGrid g, int x, int y, int z, boolean alongX, String gate) {
        int ax = alongX ? 1 : 0, az = alongX ? 0 : 1, nx = az, nz = ax;
        for (int s : new int[]{-2, -1, 1, 2}) for (int a = -1; a <= 1; a++) for (int h = 0; h <= 2; h++)
            g.set(x + s * nx + a * ax, y + h, z + s * nz + a * az, "minecraft:cave_air");
        for (int a = -3; a <= 3; a++) for (int h = -1; h <= 4; h++) {
            int cx = x + a * ax, cz = z + a * az;
            if (Math.abs(a) <= 1 && h >= 0 && h <= 2) continue;
            String b = h == -1 ? RUIN_DRESSED : Math.abs(a) == 3 ? RUIN_ROCK
                    : h == 3 ? (a == 0 ? RUIN_WEATHERED : RUIN_DRESSED) : Math.abs(a) == 2 && h <= 3 ? RUIN_DRESSED : RUIN_ROCK;
            g.set(cx, y + h, cz, b);
        }
        for (int a = -1; a <= 1; a++) for (int h = 0; h <= 2; h++) g.set(x + a * ax, y + h, z + a * az, "minecraft:cave_air");
        CompoundTag t = new CompoundTag();
        t.putString("id", "mcslime:plort_door");
        t.putString("GateId", gate);
        t.putInt("Width", DOOR);
        t.putInt("Height", DOOR);
        g.set(x, y, z, "mcslime:plort_door[axis=" + (alongX ? "x" : "z") + "]", t);
    }

    /** Which cells an annex may touch (template x, y, z): to keep it inside a wall, say. */
    interface Clip {
        boolean allows(int x, int y, int z);
    }

    /**
     * A rough rock chamber (SR2's caves: no flat walls): an ellipsoid round ({@code cx, cz}), floor on level
     * {@code floor}, its walls and roof warped by noise, lined with {@code lining} a block or two thick wherever it is
     * not already rock (so it is closed even where it pokes out of a hill), the shell's sky-facing top in
     * {@code top}. Cells already open (the room next door, the passage) are left alone.
     */
    static void annex(StoryStructureBuilder.TemplateGrid g, double cx, int floor, double cz, double rx, double high, double rz,
                      long seed, String lining, String top, String floorBlock, Clip clip) {
        int x0 = (int) Math.floor(cx - rx * 1.6), x1 = (int) Math.ceil(cx + rx * 1.6);
        int z0 = (int) Math.floor(cz - rz * 1.6), z1 = (int) Math.ceil(cz + rz * 1.6);
        int y1 = floor + (int) Math.ceil(high * 1.5) + 1;
        double cy = floor + 0.5;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = floor - 1; y <= y1; y++) {
            if (!clip.allows(x, y, z)) continue;
            double e = shape(seed, x, y, z, cx, cy, cz, rx, high, rz);
            if (y >= floor + 1 && e < 1) {
                g.set(x, y, z, "minecraft:cave_air");
            } else if (y == floor && e < 1.05) {
                g.set(x, y, z, floorBlock);
            } else if (e < 1.55 && !StoryStructureBuilder.isOpen(g.idAt(x, y, z))) {
                boolean sky = shape(seed, x, y + 1, z, cx, cy, cz, rx, high, rz) >= 1.55 && g.idAt(x, y + 1, z) == null;
                g.set(x, y, z, sky ? top : lining);
            }
        }
    }

    private static double shape(long seed, int x, int y, int z, double cx, double cy, double cz, double rx, double high, double rz) {
        double dx = (x + 0.5 - cx) / rx, dy = Math.max(0, y + 0.5 - cy) / high, dz = (z + 0.5 - cz) / rz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz) + 0.16 * GordoHomes.rough(seed, x, y, z, 3.5);
    }

    /**
     * The rainbow arch ({@link RainbowArch}) with its foot centre at ({@code x, y, z}) facing ({@code fx, fz}), the
     * pads on level {@code y} in front of it carrying {@code pad}, the rainbow lit by {@code gate}.
     */
    static void arch(StoryStructureBuilder.TemplateGrid g, int x, int y, int z, int fx, int fz, String gate, CompoundTag pad) {
        String axis = RainbowArch.veilAxis(fx, fz);
        for (RainbowArch.Cell c : RainbowArch.cells()) {
            int[] o = RainbowArch.offset(c, fx, fz);
            int px = x + o[0], py = y + o[1], pz = z + o[2];
            switch (c.part()) {
                case CLEAR -> g.set(px, py, pz, "minecraft:cave_air");
                case PLINTH, PILLAR, LINTEL -> g.set(px, py, pz, RUIN_DRESSED);
                case BACK -> g.set(px, py, pz, RUIN_ROCK);
                case BAND, KEY -> g.set(px, py, pz, RUIN_WEATHERED);
                case LANTERN -> g.set(px, py, pz, "minecraft:lantern[hanging=true]");
                case VEIL -> {
                    CompoundTag v = new CompoundTag();
                    v.putString("id", "mcslime:rainbow_arch_veil");
                    v.putString("GateId", gate);
                    g.set(px, py, pz, "mcslime:rainbow_arch_veil[axis=" + axis + ",lit=false,row=" + c.row() + "]", v);
                }
                case PAD -> g.set(px, py, pz, "mcslime:story_portal", pad.copy());
            }
        }
    }
}
