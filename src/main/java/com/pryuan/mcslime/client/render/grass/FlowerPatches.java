package com.pryuan.mcslime.client.render.grass;

import com.pryuan.mcslime.block.MoondewFlowerBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.nio.ByteBuffer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * GPU flowers and mushrooms, drawn by the grass-blade pipeline (grass_blades.vsh, the {@code UV0.x < 0} branch).
 * Each plant block becomes a small patch (user: GPU版可以不用單株) shaped after the plant board
 * (build/previews/plant_reference_board.png, user 2026-12-10: 照參考板做): an SR2 card for the look, a vanilla flower
 * for the build, and a fixed size in blocks. Plant heights below are whole heights, ground to the top of the head.
 *
 * <p>Instance kinds (one instance = one tapered ribbon):
 * <ul>
 *   <li>stem: {@code UV0.x = -(10 + height)}, {@code UV0.y = pack(yaw, height, width in 1/100 block)};</li>
 *   <li>petal: {@code UV0.x = -(offset + length)}, {@code UV0.y = pack(yaw, base height, tilt)}: a rounded leaf from a
 *       point {@code offset} (0 = on the stem, 1..8 = 0.1 block towards 45° * offset) out along yaw, tilted up by tilt
 *       degrees (negative droops); tilt + 200 also darkens its underside (mushroom gills);</li>
 *   <li>leaf: an ordinary grass blade (UV0.x > 0).</li>
 * </ul>
 * Every part of one plant has the same root, so the wind moves them together.
 */
final class FlowerPatches {
    private FlowerPatches() {}

    /** Blocks drawn as GPU plants; the order is {@link #BASE_MAT}. */
    static Block[] blocks() {
        return new Block[]{McSlimeBlocks.EV_OCHRE_POPPY.get(), McSlimeBlocks.EV_SUN_DAISY.get(), McSlimeBlocks.EMBER_SPIKE_FLOWER.get(),
                McSlimeBlocks.STAR_BLOOM_FLOWER.get(), McSlimeBlocks.AURORA_FLOWER.get(), McSlimeBlocks.PB_FROST_FLOWER.get(),
                McSlimeBlocks.EV_TEAL_BELL.get(), McSlimeBlocks.MOONDEW_FLOWER.get(), McSlimeBlocks.STARLIGHT_GLOW_SHROOM_BLUE.get(),
                McSlimeBlocks.STARLIGHT_GLOW_SHROOM_PINK.get(), McSlimeBlocks.SS_SPIRAL_SHROOM.get(),
                McSlimeBlocks.LABYRINTH_LAMP_BLOOM.get(), McSlimeBlocks.LABYRINTH_RUBY_GRASS.get(),
                McSlimeBlocks.LABYRINTH_EMBER_FUNGUS.get()};
    }

    /** First GPU-plant material; the grass tones (GrassBladeRenderer.MAT_TONES) use the numbers below it. */
    static final int MAT0 = 32;
    private static final int POPPY = 32, DAISY = 33, EMBER = 34, STAR = 35, AURORA = 36, FROST = 37, BELL = 38,
            MOONDEW_BUD = 39, MOONDEW_OPEN = 40, MOONDEW_SPENT = 41, GLOW_BLUE = 42, GLOW_PINK = 43, SPIRAL = 44,
            LAMP_CLOSED = 45, LAMP_OPEN = 46, RUBY = 47, FUNGUS = 48;
    private static final int[] BASE_MAT = {POPPY, DAISY, EMBER, STAR, AURORA, FROST, BELL, MOONDEW_BUD, GLOW_BLUE, GLOW_PINK, SPIRAL, LAMP_CLOSED,
            RUBY, FUNGUS};

    /** The material for block index {@code index} of {@link #blocks()} in this state (the moondew has three looks). */
    static int material(int index, BlockState state) {
        int mat = BASE_MAT[index];
        if (mat == MOONDEW_BUD && state.getValue(MoondewFlowerBlock.OPEN)) {
            return state.getValue(MoondewFlowerBlock.NECTAR) ? MOONDEW_OPEN : MOONDEW_SPENT;
        }
        if (mat == LAMP_CLOSED && state.getValue(com.pryuan.mcslime.block.LabyrinthLampBloomBlock.OPEN)) return LAMP_OPEN;
        return mat;
    }

    /** How many instances {@link #write} puts down for this block. */
    static int count(int mat, int wx, int wy, int wz) {
        Sink s = new Sink(null, 0, 0, 0, (short) 0, (short) 0);
        emit(s, mat, wx, wy, wz);
        return s.n;
    }

    static void write(ByteBuffer data, int mat, int lx, int ly, int lz, int wx, int wy, int wz, short lu, short lv) {
        emit(new Sink(data, lx, ly, lz, lu, lv), mat, wx, wy, wz);
    }

    // ------------------------------------------------------------------------------------------------ writing

    private static final class Sink {
        final ByteBuffer data;
        final int lx, ly, lz;
        final short lu, lv;
        int n;
        // the plant being written
        float x, z, k, rank, spin;

        Sink(ByteBuffer data, int lx, int ly, int lz, short lu, short lv) {
            this.data = data;
            this.lx = lx;
            this.ly = ly;
            this.lz = lz;
            this.lu = lu;
            this.lv = lv;
        }

        void plant(float fx, float fz, float k, float rank, float spin) {
            this.x = lx + fx;
            this.z = lz + fz;
            this.k = k;
            this.rank = rank;
            this.spin = spin;
        }

        void put(int rgb, float shade, float u, float v) {
            n++;
            if (data == null) return;
            float kk = k * shade;
            data.putFloat(x).putFloat(ly).putFloat(z);
            data.put((byte) c255(((rgb >> 16) & 0xFF) * kk)).put((byte) c255(((rgb >> 8) & 0xFF) * kk))
                    .put((byte) c255((rgb & 0xFF) * kk)).put((byte) Math.min(255, (int) (rank * 255.0F)));
            data.putFloat(u).putFloat(v);
            data.putShort(lu).putShort(lv);
        }

        void stem(int rgb, float h, int widthCm, float yaw) {
            put(rgb, 1.0F, -(10.0F + h), pack(yaw, h, widthCm));
        }

        /** A thin tendril: widthCm wide low down, half that above, its tip {@code lean} out along yaw (shader: third >= 400). */
        void tendril(int tipRgb, float h, int widthCm, float yaw, float lean) {
            put(tipRgb, 1.0F, -(10.0F + h), pack(yaw, lean, 400 + widthCm));
        }

        /** Two crossed stems, so a thick stalk never vanishes edge-on. */
        void stalk(int rgb, float h, int widthCm) {
            stem(rgb, h, widthCm, spin);
            stem(rgb, h, widthCm, spin + (float) (Math.PI / 2.0));
        }

        void petal(int rgb, float shade, float len, float yaw, float baseH, int tilt, int offset, boolean darkUnder) {
            put(rgb, shade, -(offset + Math.min(len, 0.99F)), pack(yaw, baseH, tilt + (darkUnder ? 200 : 0)));
        }

        /** n petals evenly round, colours alternating a / b. */
        void ring(int a, int b, int n, float len, float baseH, int tilt, float turn, int offset, boolean darkUnder) {
            for (int p = 0; p < n; p++) {
                float yaw = spin + (p + turn) * (float) (Math.PI * 2.0) / n;
                petal((p & 1) == 0 ? a : b, 1.0F, len, yaw, baseH, tilt, offset, darkUnder);
            }
        }

        void leaves(int rgb, int n, float len) {
            for (int l = 0; l < n; l++) {
                put(rgb, 1.05F, len * (0.85F + 0.3F * ((l * 37 % 10) / 10.0F)), spin + l * (float) (Math.PI * 2.0) / n + 0.6F);
            }
        }
    }

    private static float pack(float yaw, float h, int third) {
        float y = (float) ((yaw % (Math.PI * 2.0) + Math.PI * 2.0) % (Math.PI * 2.0));
        return y + 8.0F * Math.round(h * 100.0F) + 1024.0F * third;
    }

    /** Offset index (1..8) nearest to this direction. */
    private static int dirIndex(float yaw) {
        int i = Math.round(yaw / (float) (Math.PI / 4.0)) % 8;
        if (i < 0) i += 8;
        return i == 0 ? 8 : i;
    }

    private static float dirYaw(int index) {
        return index * (float) (Math.PI / 4.0);
    }

    /** Positions of n plants in a patch: one near the middle, the rest round it. */
    private static float[] spot(int f, int n, long h) {
        if (f == 0) return new float[]{0.5F + (unit(h, 0) - 0.5F) * 0.12F, 0.5F + (unit(h, 1) - 0.5F) * 0.12F};
        float ang = (f - 1) * (float) (Math.PI * 2.0) / (n - 1) + (unit(h, 0) - 0.5F) * 0.9F;
        float r = 0.22F + 0.10F * unit(h, 1);
        return new float[]{0.5F + (float) Math.cos(ang) * r, 0.5F + (float) Math.sin(ang) * r};
    }

    private static void emit(Sink s, int mat, int wx, int wy, int wz) {
        if (mat == RUBY) { ruby(s, wx, wy, wz); return; }
        int n = switch (mat) {
            case STAR -> 5;
            case POPPY, AURORA, GLOW_BLUE, GLOW_PINK -> 4;
            case MOONDEW_BUD, MOONDEW_OPEN, MOONDEW_SPENT, LAMP_CLOSED, LAMP_OPEN, FUNGUS -> 1;
            case SPIRAL -> 2;
            default -> 3;
        };
        for (int f = 0; f < n; f++) {
            long h = mix(wx, wy, wz, 50_000 + f * 97);
            float[] p = mat == FUNGUS ? new float[]{0.5F + (unit(h, 6) - 0.5F) * 0.3F, 0.5F + (unit(h, 7) - 0.5F) * 0.3F}   // vanilla-like XZ jitter
                    : n == 1 ? new float[]{0.5F, 0.5F} : spot(f, n, h);
            float r = f == 0 ? 0.7F + 0.3F * unit(h, 2) : unit(h, 2);   // the middle plant is among the tallest
            s.plant(p[0], p[1], 0.92F + 0.13F * unit(h, 3), unit(h, 4), unit(h, 5) * (float) (Math.PI * 2.0));
            switch (mat) {
                case POPPY -> poppy(s, r);
                case DAISY -> daisy(s, r);
                case EMBER -> ember(s, r);
                case STAR -> star(s, r);
                case AURORA -> aurora(s, r);
                case FROST -> frost(s, r);
                case BELL -> bell(s, r, h);
                case MOONDEW_BUD, MOONDEW_OPEN, MOONDEW_SPENT -> moondew(s, mat, r);
                case LAMP_CLOSED, LAMP_OPEN -> lamp(s, mat == LAMP_OPEN, r);
                case GLOW_BLUE -> glowBell(s, r, f);
                case GLOW_PINK -> glowDome(s, r, f);
                case FUNGUS -> emberFungus(s, unit(h, 2));   // full 0..1: small to large
                default -> spiral(s, r, h);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the plants

    /** Ochre poppy (vanilla poppy, SR2 overgrown poppy): 0.45–0.65 tall, a deep 0.32 cup round a dark eye. */
    private static void poppy(Sink s, float r) {
        float h = 0.24F + 0.20F * r;
        s.stem(0x6F7A32, h, 0, s.spin);
        s.leaves(0x6F7A32, 2, 0.15F);
        s.ring(0xDBA543, 0xE8B850, 5, 0.20F, h, 48, 0.0F, 0, false);
        s.ring(0xF5D66B, 0xF5D66B, 5, 0.15F, h, 68, 0.5F, 0, false);
        s.ring(0x5A2A1A, 0x6E3420, 3, 0.05F, h, 60, 0.0F, 0, false);
    }

    /** Sun daisy (vanilla oxeye daisy, SR2 orange daisy): 0.55–0.80 tall, a flat 0.40 ring of 12 thin petals. */
    private static void daisy(Sink s, float r) {
        float h = 0.45F + 0.25F * r;
        s.stem(0x6F7A32, h, 0, s.spin);
        s.leaves(0x6F7A32, 3, 0.16F);
        s.ring(0xE5C946, 0xCFA227, 12, 0.20F, h, 12, 0.0F, 0, false);
        s.ring(0xC8701E, 0xB0601A, 6, 0.06F, h, 35, 0.0F, 0, false);
    }

    /** Ember spike (vanilla torchflower, SR2 magma flame plant): 0.55–0.75 tall, upright flame petals, 0.30 wide. */
    private static void ember(Sink s, float r) {
        float h = 0.36F + 0.18F * r;
        s.stem(0x74361A, h, 0, s.spin);
        s.leaves(0x8A4A22, 2, 0.14F);
        s.ring(0xFF7030, 0xFF8A40, 6, 0.18F, h, 62, 0.0F, 0, false);
        s.ring(0xFFA050, 0xFFB860, 5, 0.17F, h, 80, 0.5F, 0, false);
        s.ring(0xFFEC64, 0xFFF090, 3, 0.07F, h, 75, 0.0F, 0, false);
    }

    /** Star bloom (vanilla azure bluet, SR2 star flower): 0.35–0.50 tall, five flat pointed petals 0.35 across. */
    private static void star(Sink s, float r) {
        float h = 0.29F + 0.14F * r;
        s.stem(0x28906E, h, 0, s.spin);
        s.leaves(0x28906E, 2, 0.12F);
        s.ring(0xF686FF, 0xF9A8FF, 5, 0.18F, h, 10, 0.0F, 0, false);
        s.ring(0xFFF888, 0xFFF888, 3, 0.045F, h, 60, 0.0F, 0, false);
    }

    /** Aurora (user 2026-12-24, 舊花樣張): 0.60–0.78 tall, one open cyan bell nodding beside the stem, a lilac hem under its rim. */
    private static void aurora(Sink s, float r) {
        float h = 0.58F + 0.18F * r;
        int side = dirIndex(s.spin);
        s.stem(0x2CA0A4, h - 0.03F, 0, s.spin);
        s.leaves(0x2CA0A4, 2, 0.15F);
        s.petal(0x3CB0B4, 1.0F, 0.12F, dirYaw(side), h - 0.05F, 25, 0, false);        // the stem's end, arching out
        s.ring(0x68ECFF, 0x7AF4FF, 5, 0.25F, h, -55, 0.0F, side, false);
        s.ring(0xD09CFF, 0xE6B4FF, 4, 0.24F, h - 0.06F, -56, 0.5F, side, false);      // set lower: only its hem shows
    }

    /** Frost flower (user 2026-12-24, 舊花樣張): an upright ice crystal 0.50–0.75 tall in a ring of stiff blue points. */
    private static void frost(Sink s, float r) {
        float h = 0.50F + 0.24F * r;
        s.stalk(0xC4F2FF, h, 13);                                                     // the crystal: a stem ends in a point
        s.ring(0xD8F7FF, 0x89E1FD, 7, h * 0.58F, 0.02F, 400 + 80, 0.5F, 0, false);    // + 400: thin shards against it
        s.ring(0xA9EAFF, 0x74CBEC, 4, 0.20F, 0.02F, 74, 0.0F, 0, false);              // facets round its foot
        s.ring(0x7FB0C0, 0x5D8795, 7, 0.30F, 0.02F, 400 + 38, 0.0F, 0, false);
        s.ring(0xA4D4E2, 0x7FB0C0, 5, 0.32F, 0.02F, 400 + 58, 0.3F, 0, false);
    }

    /** Teal bell (vanilla lily of the valley, SR2 bud sprig): 0.50–0.70 tall, bells 0.10 wide hanging off arching sprigs. */
    private static void bell(Sink s, float r, long hash) {
        float h = 0.50F + 0.20F * r;
        s.stem(0x6F7A32, h, 0, s.spin);
        s.leaves(0x8F9A44, 3, 0.17F);
        int d = dirIndex(s.spin);
        int bells = 2 + (unit(hash, 6) > 0.5F ? 1 : 0);
        for (int i = 0; i < bells; i++) {
            int side = (d + i * 3 - 1) % 8 + 1;
            float at = h - 0.05F - i * 0.13F;
            s.petal(0x6F7A32, 1.0F, 0.12F, dirYaw(side), at - 0.06F, 25, 0, false);   // the sprig arching out
            s.ring(0x36AEA1, 0x54CDB6, 5, 0.075F, at, -72, 0.0F, side, true);       // the bell, hanging
            s.ring(0x7AEBCD, 0x7AEBCD, 2, 0.03F, at, 60, 0.0F, side, false);        // its cap
        }
    }

    /** Moondew (vanilla torchflower crop, SR2 five-lobed moondew): one plant 0.70–0.90 tall; bud, open 0.45, spent. */
    private static void moondew(Sink s, int mat, float r) {
        float h = 0.58F + 0.12F * r;
        s.stem(0x3F8A57, h, 4, s.spin);
        s.stem(0x2E6E4A, h, 4, s.spin + (float) (Math.PI / 2.0));
        s.leaves(0x7CC27A, 3, 0.22F);
        s.leaves(0x5BA866, 2, 0.15F);
        switch (mat) {
            case MOONDEW_OPEN -> {
                s.ring(0xF2F1FA, 0xB9C6EC, 5, 0.24F, h, 25, 0.0F, 0, true);
                s.ring(0x6E7FCC, 0x8A98D8, 5, 0.12F, h, 55, 0.5F, 0, false);
                s.ring(0xC8F7EE, 0xC8F7EE, 3, 0.05F, h, 70, 0.0F, 0, false);
            }
            case MOONDEW_SPENT -> {
                s.ring(0xA0A3BE, 0x6E6E94, 5, 0.17F, h, -55, 0.0F, 0, true);
                s.ring(0xCCCBD6, 0xA0A3BE, 3, 0.07F, h, 70, 0.0F, 0, false);
            }
            default -> {   // the closed bud
                s.ring(0x6A62B8, 0x433C8C, 5, 0.16F, h, 80, 0.0F, 0, false);
                s.ring(0xA8A0DE, 0x7F76C8, 3, 0.13F, h, 86, 0.5F, 0, false);
            }
        }
    }

    /**
     * Labyrinth lamp bloom (#91 round 3, SR2's Waterworks glow bulbs; same look as its block model): a teal stem with a
     * leaf pair, 0.60-0.72 tall; closed, a folded violet bud with a cyan tip; open, five wide lilac petals round a
     * cyan-white heart. The bloom's own block light lights it, so the open heart shines.
     */
    private static void lamp(Sink s, boolean open, float r) {
        float h = 0.52F + 0.12F * r;
        s.stem(0x3F7A84, h, 4, s.spin);
        s.stem(0x2E5A6E, h, 4, s.spin + (float) (Math.PI / 2.0));
        s.leaves(0x4E8C8E, 2, 0.24F);
        s.leaves(0x2E5A6E, 2, 0.17F);
        if (open) {
            s.ring(0xB894EC, 0x9A78E0, 5, 0.26F, h, 30, 0.0F, 0, true);    // wide petals, tips out
            s.ring(0x6A48B8, 0x8662CC, 5, 0.14F, h + 0.01F, 58, 0.5F, 0, true);
            s.ring(0x9CF6F4, 0xD8FFFC, 4, 0.07F, h + 0.02F, 72, 0.0F, 0, false);   // the glowing heart
        } else {
            s.ring(0x5238A0, 0x3E2A78, 5, 0.18F, h, 82, 0.0F, 0, false);   // folded bud
            s.ring(0x8662CC, 0x6A48B8, 3, 0.15F, h, 86, 0.5F, 0, false);
            s.ring(0x6FE2EA, 0x9CF6F4, 2, 0.04F, h + 0.15F, 85, 0.0F, 0, false);   // the cyan tip
        }
    }

    /** Blue glow mushroom (user 2026-12-24, 舊花樣張): tall bells of different sizes, up to 0.55 high and 0.45 wide, their rim pale. */
    private static void glowBell(Sink s, float r, int f) {
        float size = f == 0 ? 1.0F : 0.45F + 0.30F * r;
        float h = (0.17F + 0.34F * size) * (0.92F + 0.16F * r);
        float len = 0.13F + 0.22F * size;
        s.stalk(0xE4E8F0, h - len * 0.3F, 6 + Math.round(4 * size));
        s.ring(0x50A8FF, 0x3890F8, 10, len, h, -57, 0.0F, 0, true);
        s.ring(0xA4E4FF, 0x50A8FF, 6, len, h - 0.05F * size - 0.01F, -57, 0.25F, 0, true);  // set lower: the pale rim
        s.ring(0x5CC1FF, 0x50A8FF, 3, len * 0.34F, h + 0.008F, -22, 0.5F, 0, false);  // the crown
    }

    /** Pink glow mushroom (user 2026-12-24, 舊花樣張): low round caps, up to 0.52 high and 0.52 wide, with pale spots. */
    private static void glowDome(Sink s, float r, int f) {
        float size = f == 0 ? 1.0F : 0.50F + 0.30F * r;
        float h = (0.21F + 0.25F * size) * (0.92F + 0.16F * r);
        float len = 0.14F + 0.20F * size;
        s.stalk(0xE4E8F0, h - len * 0.25F, 6 + Math.round(4 * size));
        s.ring(0xFF80CA, 0xF468B2, 11, len, h, -45, 0.0F, 0, true);
        s.ring(0xFF93D6, 0xFF80CA, 5, len * 0.52F, h + 0.014F, -20, 0.5F, 0, false);  // flatter: it covers the roots of the ring below
        int d = dirIndex(s.spin);
        for (int i = 0; i < 3; i++) {                                                 // the spots lie on the shoulders
            int at = (d + i * 3 - 1) % 8 + 1;
            s.petal(0xFFE6FE, 1.0F, 0.06F, dirYaw(at), size > 0.7F ? h + 0.004F : h + 0.026F, -20, size > 0.7F ? at : 0, false);
        }
    }

    /** Spiral shroom (vanilla warped fungus, SR2 overgrown caps): 0.60–0.90 tall, three tiers 0.45 -> 0.20 winding up. */
    private static void spiral(Sink s, float r, long hash) {
        float h = 0.58F + 0.28F * r;
        s.stalk(0xEFE6F6, h, 7);
        int d = dirIndex(s.spin);
        float[] at = {h * 0.40F, h * 0.70F, h};
        float[] rad = {0.225F, 0.15F, 0.10F};
        int[] off = {d, (d + 2) % 8 + 1, 0};
        for (int t = 0; t < 3; t++) {
            s.ring(0x7242A7, 0x9B60C7, 11, rad[t], at[t], -14, t * 0.3F, off[t], true);
            s.ring(0xC686E6, 0x9B60C7, 4, rad[t] * 0.5F, at[t] + 0.012F, 8, 0.5F, off[t], true);
        }
        s.ring(0xF2B6DC, 0xEFE6F6, 3, 0.05F, h + 0.02F, 75, 0.0F, 0, false);   // the curled tip
    }

    /**
     * The Lava's ruby grass (材質 #110 round 2: the midpoint of ruby grass and crimson roots; user: 紅寶草與地獄的紅草取一個
     * 中間值去畫 然後用那個形狀去做GPU草): a clump of thin crimson tendrils, 2 px wide low down and 1 px above, each leaning
     * out from the clump's middle and hooking over at the tip like a shepherd's crook (most outward, a few back in).
     * Tall (7 tendrils, 0.44–0.94) or short (5, 0.38–0.69), 3 : 2 like the block's two models.
     */
    private static void ruby(Sink s, int wx, int wy, int wz) {
        long c = mix(wx, wy, wz, 60_013);
        boolean tall = unit(c, 0) < 0.6F;
        float[] hs = tall ? new float[]{0.44F, 0.44F, 0.56F, 0.63F, 0.81F, 0.88F, 0.94F} : new float[]{0.38F, 0.44F, 0.50F, 0.63F, 0.69F};
        // user: 增加一點隨機性 - each clump has its own count (+-1), spread, size and lean, and each tendril its own
        // user: 再密一點 間隔小一點 - about twice the sprite's count (its two crossed planes read as twice as many)
        int n = hs.length * 2 - 1 + (int) (unit(c, 5) * 4.0F);
        float size = 0.82F + 0.30F * unit(c, 6);                    // the whole clump a little smaller or larger
        float spread = 0.15F + 0.10F * unit(c, 7);                  // tight or a little looser
        float splay = 0.6F + 0.9F * unit(c, 8);                     // some clumps upright, some fanned out
        int inward = Math.round(n * (tall ? 2.0F / 7.0F : 1.0F / 5.0F));   // 材質: 2 of 7 tall, 1 of 5 short hook back in
        float cx = 0.5F + (unit(c, 1) - 0.5F) * 0.28F, cz = 0.5F + (unit(c, 2) - 0.5F) * 0.28F;
        float turn = unit(c, 3) * (float) (Math.PI * 2.0);
        int first = (int) (unit(c, 4) * n);
        for (int i = 0; i < n; i++) {
            long h = mix(wx, wy, wz, 60_100 + i * 131);
            float ang = turn + i * 2.39996F + (unit(h, 5) - 0.5F) * 1.0F;          // golden angle, jittered
            float rr = (float) Math.sqrt((i + 0.5F) / n) * spread * (0.75F + 0.5F * unit(h, 6));
            float bx = cx + (float) Math.cos(ang) * rr, bz = cz + (float) Math.sin(ang) * rr;
            float h0 = hs[(i * 3 + first) % hs.length] * size * (0.82F + 0.34F * unit(h, 0));
            float yaw = ang + (unit(h, 1) - 0.5F) * 1.1F;
            float lean = (0.03F + 0.15F * (rr / 0.25F) * unit(h, 2) + 0.04F * unit(h, 7)) * splay;
            s.plant(Math.max(0.04F, Math.min(0.96F, bx)), Math.max(0.04F, Math.min(0.96F, bz)), 0.86F + 0.24F * unit(h, 3), unit(h, 4), yaw);
            s.tendril(0xD14345, h0, 7 + (int) (unit(h, 8) * 3.0F), yaw, lean);
            // the crook: a thin hook at the tip, a shade darker, its size and droop random; `inward` of them hook back
            boolean in = (i + first) % n < inward;
            float hookYaw = (in ? yaw + (float) Math.PI : yaw) + (unit(h, 5) - 0.5F) * 0.8F;
            s.petal(0xB82A36, 1.0F, 0.07F + 0.06F * unit(h, 6), hookYaw, h0 - 0.01F, 400 - 25 - (int) (30 * unit(h, 7)), 0, false);
        }
    }

    /**
     * The Lava's ember fungus (材質 #110 round 2: the midpoint of crimson_fungus and the ember palette; user: 同理做GPU板的
     * 紅蕈菇): one per block, 0.81 tall; a pink-tan stalk 0.375 tall flaring at the foot, a ruby dome cap 0.40 in radius
     * with a dark underside (radius ~0.30, so the stalk shows), and three warm orange spots with a pale highlight, one on top and one on each shoulder.
     */
    private static void emberFungus(Sink s, float r) {
        float k = 0.80F + 0.34F * r;                                                  // small to large fungi
        float h = 0.42F * (0.85F + 0.3F * r) * k;
        s.stalk(0x96706A, h, 11);
        s.stem(0xA37D76, 0.09F, 18, s.spin + 0.4F);                                   // the flared foot
        // many short petals so the cap reads as one smooth dome, not a rosette; dark brim, lighter crown
        s.ring(0x751328, 0x6A1026, 18, 0.27F * k, h, -32, 0.0F, 0, true);            // brim, dark underside
        s.ring(0x8E1E30, 0x992232, 14, 0.19F * k, h + 0.05F, -14, 0.5F, 0, true);    // shoulders
        s.ring(0xB83740, 0xA82C38, 8, 0.11F * k, h + 0.085F, -2, 0.25F, 0, true);    // crown
        s.ring(0xB83740, 0xB83740, 4, 0.05F * k, h + 0.10F, 10, 0.0F, 0, false);      // the top
        int d = dirIndex(s.spin);
        int[] at = {d, (d + 2) % 8 + 1, (d + 5) % 8 + 1};                              // two shoulders and the top
        for (int i = 0; i < 3; i++) {
            float yaw = dirYaw(at[i]) + (float) Math.PI;                              // pointing back over the crown
            float hh = i == 2 ? h + 0.105F : h + 0.06F;
            s.petal(0xF75423, 1.0F, 0.09F, yaw, hh, i == 2 ? 6 : -10, i == 2 ? 0 : at[i], false);
            s.petal(0xFFAF7A, 1.0F, 0.035F, yaw + 0.4F, hh + 0.01F, 10, i == 2 ? 0 : at[i], false);
        }
    }

    // ------------------------------------------------------------------------------------------------ helpers

    private static long mix(int x, int y, int z, int b) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L ^ b * 0xD6E8FEB86659FD93L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    private static float unit(long h, int slot) {
        return (int) ((h >>> (slot * 9)) & 511) / 512.0F;
    }

    private static int c255(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }
}
