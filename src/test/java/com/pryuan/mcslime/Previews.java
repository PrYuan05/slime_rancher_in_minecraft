package com.pryuan.mcslime;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/** Pictures that tests leave for people to look at. Nothing reads them back, so one that cannot be written never fails a test. */
public final class Previews {
    private Previews() {}

    /**
     * Written over the old picture: {@code ImageIO.write(File)} deletes that first, and on 2026-12-25 Windows refused to have it made
     * anew (access denied; not found out by whom). Tried again for a second, as a virus scanner lets go of a file soon.
     */
    public static void write(BufferedImage picture, File to) {
        IOException last = null;
        for (int i = 0; i < 5; i++) {
            try {
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                ImageIO.write(picture, "png", png);
                if (to.getParentFile() != null) Files.createDirectories(to.getParentFile().toPath());
                Files.write(to.toPath(), png.toByteArray());
                return;
            } catch (IOException e) {
                last = e;
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        System.out.println("[Previews] not written: " + to + " (" + last + ")");
    }
}
