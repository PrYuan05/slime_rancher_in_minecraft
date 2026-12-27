package com.pryuan.mcslime.client.render;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * One of the Prisma Core's two bodies, as {@code scripts/sr2/prisma_core_body.py} wrote it: the bytes are laid out as the graphics card takes them ({@link
 * PrismaCoreRenderer#CORNER}). Three indices make a triangle.
 */
record PrismaCoreMesh(ByteBuffer corners, ByteBuffer indices) {
    /** Bytes of a corner: its place in blocks from the middle of the heart, where the skin faces, and how hollow it lies and how thin the body is there. */
    static final int CORNER = 20;

    static PrismaCoreMesh read(InputStream in) throws IOException {
        ByteBuffer counts = take(in, 2 * Integer.BYTES);
        int corners = counts.getInt(), indices = counts.getInt();
        return new PrismaCoreMesh(take(in, corners * CORNER), take(in, indices * Short.BYTES));
    }

    private static ByteBuffer take(InputStream in, int bytes) throws IOException {
        byte[] b = in.readNBytes(bytes);
        if (b.length < bytes) throw new EOFException("the mesh ends early");
        return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
    }

    int cornerCount() { return corners.capacity() / CORNER; }

    int indexCount() { return indices.capacity() / Short.BYTES; }

    int index(int i) { return Short.toUnsignedInt(indices.getShort(i * Short.BYTES)); }

    /** x, y or z of a corner. */
    float place(int corner, int axis) { return corners.getFloat(corner * CORNER + axis * Float.BYTES); }

    /** x, y or z of where the skin faces there. */
    float way(int corner, int axis) { return corners.get(corner * CORNER + 12 + axis) / 127.0F; }

    /** 0: lies open, 1: shut in. */
    float hollow(int corner) { return Byte.toUnsignedInt(corners.get(corner * CORNER + 16)) / 255.0F; }

    /** 0: thick, 1: as thin as a leaf. */
    float thin(int corner) { return Byte.toUnsignedInt(corners.get(corner * CORNER + 17)) / 255.0F; }
}
