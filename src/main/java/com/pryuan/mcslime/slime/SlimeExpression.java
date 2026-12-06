package com.pryuan.mcslime.slime;

/**
 * 10 SR2 parametric facial expressions synchronized as a single byte ordinal
 * matching {@code SlimeFace.Expr} / {@code MCSLIME_ART_SPEC.md} §2.6.2 (0..9).
 */
public enum SlimeExpression {
    NEUTRAL,
    HAPPY,
    EXCITED,
    HUNGRY,
    FEEDING,
    SURPRISED,
    SHY,
    AGITATED,
    SLEEPING,
    FERAL;

    public static SlimeExpression byOrdinal(int ordinal) {
        SlimeExpression[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return NEUTRAL;
        }
        return values[ordinal];
    }

    public static SlimeExpression byId(byte id) {
        return byOrdinal(id & 0xFF);
    }
}
