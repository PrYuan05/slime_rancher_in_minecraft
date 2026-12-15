package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Passes vertices through, turning each colour into carved stone: its brightness kept (squeezed into a stone's mid
 * range, so dark markings stay darker grooves and light ones paler stone), a cool grey stone tint, and only
 * {@code keep} of its own hue. Used to draw a slime as a plort statue with the slime's own meshes.
 */
public final class StoneTintConsumer implements VertexConsumer {
    private static final float TR = 0.86F, TG = 0.88F, TB = 0.92F;   // the petrified Ringtail's stone tint
    private final VertexConsumer d;
    private final float keep;

    private int carved = -1;

    public StoneTintConsumer(VertexConsumer delegate, float keep) {
        this.d = delegate;
        this.keep = Math.max(0, Math.min(1, keep));
    }

    /** Every vertex gets one carved-groove colour (e.g. a face drawn on a stone statue: closed eyes and mouth cut into the stone). */
    public static StoneTintConsumer carved(VertexConsumer delegate, int rgb) {
        StoneTintConsumer c = new StoneTintConsumer(delegate, 0F);
        c.carved = rgb;
        return c;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        d.addVertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        if (carved >= 0) {
            d.setColor((carved >> 16) & 0xFF, (carved >> 8) & 0xFF, carved & 0xFF, a);
            return this;
        }
        float fr = r / 255F, fg = g / 255F, fb = b / 255F;
        float lum = 0.299F * fr + 0.587F * fg + 0.114F * fb;
        float stone = 0.30F + 0.62F * lum;
        float or = (stone + (fr - lum) * keep) * TR, og = (stone + (fg - lum) * keep) * TG, ob = (stone + (fb - lum) * keep) * TB;
        d.setColor(c(or), c(og), c(ob), a);
        return this;
    }

    private static int c(float v) {
        return Math.max(0, Math.min(255, Math.round(v * 255F)));
    }

    @Override
    public VertexConsumer setColor(int argb) {
        return setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        d.setUv(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        d.setUv1(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        d.setUv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv3(float u, float v) {
        d.setUv3(u, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        d.setNormal(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setLineWidth(float w) {
        d.setLineWidth(w);
        return this;
    }
}
