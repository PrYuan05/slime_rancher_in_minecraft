package com.pryuan.mcslime.slime;

/**
 * Dynamic facial expression states rendered on the front face of Cube-Slimes.
 */
public enum SlimeExpression {
    HAPPY("happy"),
    NEUTRAL("neutral"),
    HUNGRY("hungry"),
    OPEN_MOUTH("open_mouth"),
    SHY_BLUSH("shy_blush"),
    AGITATED("agitated"),
    SCARED("scared"),
    FERAL("feral");

    private final String textureKey;

    SlimeExpression(String textureKey) {
        this.textureKey = textureKey;
    }

    public String getTextureKey() {
        return textureKey;
    }

    public static SlimeExpression byOrdinal(int ordinal) {
        SlimeExpression[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return HAPPY;
        }
        return values[ordinal];
    }
}
