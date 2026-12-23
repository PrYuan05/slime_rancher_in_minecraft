package com.pryuan.mcslime.world.labyrinth;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;

/**
 * Which labyrinth map a saved world was laid with, and the setting aside of an old one. Files only (no Minecraft types), so that it can be
 * tested on its own. Nothing is ever deleted or copied: the whole folder of the labyrinth is renamed into the world's
 * {@value #BACKUPS} folder in one step, so an old map is either all there or all in the backup.
 * <p>
 * To get an old map back: close the world, move today's labyrinth folder away, put the backup in its place, and write a
 * {@value #MARKER} with today's number into it (without that it is set aside again).
 */
public final class LabyrinthMapFiles {
    /** In the labyrinth's folder: the map's number, and below it the backup of the map before it, when there is one. */
    public static final String MARKER = "mcslime_map_version.txt";
    public static final String BACKUPS = "mcslime_backups";
    private static final String BACKUP_LINE = "backup ";

    public enum Result {
        /** Nobody has been in this world's labyrinth yet. */
        FRESH,
        /** It was laid with today's map. */
        CURRENT,
        /** It was laid with an older map, which is now in the backup folder: the labyrinth is laid again. */
        RESET,
        /** It was laid by a newer version of the mod, or its marker cannot be read: left as it is. */
        LEFT,
        /** The old map could not be set aside: left as it is. */
        FAILED
    }

    /** {@code backup}: where the map before today's lies, seen from the world's folder, or null when there was none. */
    public record Outcome(Result result, String backup) {
        /** Whether this world's labyrinth is today's map and took the place of an older one. */
        public boolean replaced() { return backup != null && current(); }

        public boolean current() { return result == Result.FRESH || result == Result.CURRENT || result == Result.RESET; }
    }

    private LabyrinthMapFiles() {}

    /**
     * Brings a closed world's labyrinth up to map {@code now}. {@code world} is the world's folder, {@code labyrinth} the labyrinth's
     * folder in it, {@code stamp} a name for the time. Only to be called while no file of the labyrinth is open (before its level is made).
     */
    public static Outcome bring(Path world, Path labyrinth, int now, String stamp) throws IOException {
        Path next = labyrinth.resolveSibling(labyrinth.getFileName() + "_next");
        // the game was cut off between the two renames below: finish the second
        if (!Files.exists(labyrinth) && Files.exists(next.resolve(MARKER))) Files.move(next, labyrinth, StandardCopyOption.ATOMIC_MOVE);
        Path marker = labyrinth.resolve(MARKER);
        int was = 0;
        String backup = null;
        if (Files.exists(marker)) {
            List<String> lines = Files.readAllLines(marker, StandardCharsets.UTF_8);
            try {
                was = Integer.parseInt(lines.getFirst().trim());
            } catch (RuntimeException unreadable) {
                return new Outcome(Result.LEFT, null);
            }
            for (String line : lines) if (line.startsWith(BACKUP_LINE)) backup = line.substring(BACKUP_LINE.length()).trim();
        }
        if (was == now) return new Outcome(Result.CURRENT, backup);
        if (was > now) return new Outcome(Result.LEFT, backup);
        if (!laid(labyrinth)) {
            write(labyrinth, now, backup);
            return new Outcome(Result.FRESH, backup);
        }
        // the new folder is made and marked first, so that all that is left to do is two renames
        Path to = free(world.resolve(BACKUPS), "labyrinth_map" + was + "_" + stamp);
        String name = world.relativize(to).toString().replace('\\', '/');
        try {
            write(next, now, name);
            Files.createDirectories(to.getParent());
            Files.move(labyrinth, to, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {   // the disk is full or a file in it is in use, most likely: nothing has moved
            Files.deleteIfExists(next.resolve(MARKER));
            Files.deleteIfExists(next);
            try {
                if (Files.isDirectory(to.getParent())) Files.delete(to.getParent());   // an empty backup folder would only mislead
            } catch (IOException otherBackupsInIt) {
                // a folder with anything in it is not deleted
            }
            throw e;
        }
        try {
            Files.move(next, labyrinth, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.move(to, labyrinth, StandardCopyOption.ATOMIC_MOVE);   // back to where it was
            throw e;
        }
        return new Outcome(Result.RESET, name);
    }

    /** Whether any chunk of the labyrinth has been saved. */
    static boolean laid(Path labyrinth) throws IOException {
        Path region = labyrinth.resolve("region");
        if (!Files.isDirectory(region)) return false;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(region, "*.mca")) {
            for (Path file : files) if (Files.size(file) > 0) return true;
        }
        return false;
    }

    private static void write(Path labyrinth, int version, String backup) throws IOException {
        Files.createDirectories(labyrinth);
        byte[] text = (version + "\n" + (backup == null ? "" : BACKUP_LINE + backup + "\n")).getBytes(StandardCharsets.UTF_8);
        try (FileChannel file = FileChannel.open(labyrinth.resolve(MARKER), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            for (ByteBuffer left = ByteBuffer.wrap(text); left.hasRemaining(); ) file.write(left);
            file.force(true);   // on the disk before anything is moved, in case the power goes
        }
    }

    private static Path free(Path folder, String name) {
        Path p = folder.resolve(name);
        for (int i = 2; Files.exists(p); i++) p = folder.resolve(name + "_" + i);
        return p;
    }
}
