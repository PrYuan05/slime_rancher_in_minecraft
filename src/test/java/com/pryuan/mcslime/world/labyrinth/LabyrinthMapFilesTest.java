package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.world.labyrinth.LabyrinthMapFiles.Outcome;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMapFiles.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An old labyrinth is set aside whole and exactly once, nothing else in the world is touched, and a failure changes nothing. */
class LabyrinthMapFilesTest {
    @TempDir Path world;
    private Path lab;

    @BeforeEach
    void overworld() throws IOException {
        lab = world.resolve("dimensions/mcslime/grey_labyrinth");
        put(world.resolve("level.dat"), "level");
        put(world.resolve("dimensions/minecraft/overworld/data/mcslime/progression.dat"), "progress");
        put(world.resolve("dimensions/minecraft/overworld/region/r.0.0.mca"), "ranch");
    }

    private void oldLabyrinth() throws IOException {
        put(lab.resolve("region/r.0.0.mca"), "old chunks");
        put(lab.resolve("entities/r.0.0.mca"), "old gordos");
        put(lab.resolve("data/mcslime/corral_zones.dat"), "old corral");
    }

    private static void put(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    /** Every file below {@code root} with its contents. */
    private static Map<String, String> all(Path root) throws IOException {
        Map<String, String> out = new TreeMap<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path p : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator)
                out.put(root.relativize(p).toString().replace('\\', '/'), Files.readString(p));
        }
        return out;
    }

    private static Map<String, String> without(Map<String, String> files, String... starts) {
        Map<String, String> out = new TreeMap<>(files);
        for (String s : starts) out.keySet().removeIf(k -> k.startsWith(s));
        return out;
    }

    @Test
    void aWorldNobodyEnteredIsOnlyMarked() throws IOException {
        Map<String, String> before = all(world);
        Outcome o = LabyrinthMapFiles.bring(world, lab, 1, "t");
        assertEquals(new Outcome(Result.FRESH, null), o);
        assertFalse(o.replaced());
        assertEquals(Map.of(LabyrinthMapFiles.MARKER, "1\n"), all(lab));
        assertEquals(before, without(all(world), "dimensions/mcslime/"));
        assertFalse(Files.exists(world.resolve(LabyrinthMapFiles.BACKUPS)));
    }

    @Test
    void anOldLabyrinthMovesToTheBackupWhole() throws IOException {
        oldLabyrinth();
        Map<String, String> before = all(world), old = all(lab);
        Outcome o = LabyrinthMapFiles.bring(world, lab, 1, "20261223-170000");
        assertEquals(new Outcome(Result.RESET, "mcslime_backups/labyrinth_map0_20261223-170000"), o);
        assertTrue(o.replaced());
        assertEquals(old, all(world.resolve(o.backup())));
        assertEquals(Map.of(LabyrinthMapFiles.MARKER, "1\nbackup " + o.backup() + "\n"), all(lab));
        assertEquals(without(before, "dimensions/mcslime/"), without(all(world), "dimensions/mcslime/", "mcslime_backups/"));
        assertFalse(Files.exists(lab.resolveSibling("grey_labyrinth_next")));
    }

    @Test
    void itHappensOnce() throws IOException {
        oldLabyrinth();
        String backup = LabyrinthMapFiles.bring(world, lab, 1, "a").backup();
        put(lab.resolve("region/r.0.0.mca"), "new chunks");
        Map<String, String> before = all(world);
        Outcome again = LabyrinthMapFiles.bring(world, lab, 1, "b");
        assertEquals(new Outcome(Result.CURRENT, backup), again);
        assertTrue(again.replaced(), "a player who logs in for the first time since must still be moved");
        assertEquals(before, all(world));
    }

    @Test
    void theNextMapMakesItsOwnBackup() throws IOException {
        oldLabyrinth();
        String first = LabyrinthMapFiles.bring(world, lab, 1, "t").backup();
        put(lab.resolve("region/r.0.0.mca"), "chunks of map 1");
        String second = LabyrinthMapFiles.bring(world, lab, 2, "t").backup();
        assertEquals("old chunks", Files.readString(world.resolve(first).resolve("region/r.0.0.mca")));
        assertEquals("chunks of map 1", Files.readString(world.resolve(second).resolve("region/r.0.0.mca")));
    }

    @Test
    void aBackupIsNeverWrittenOver() throws IOException {
        oldLabyrinth();
        put(world.resolve("mcslime_backups/labyrinth_map0_t/region/r.0.0.mca"), "someone's");
        assertEquals("mcslime_backups/labyrinth_map0_t_2", LabyrinthMapFiles.bring(world, lab, 1, "t").backup());
        assertEquals("someone's", Files.readString(world.resolve("mcslime_backups/labyrinth_map0_t/region/r.0.0.mca")));
    }

    @Test
    void aNewerOrUnreadableMarkerIsLeftAlone() throws IOException {
        oldLabyrinth();
        for (String marker : new String[] {"7\n", "not a number\n", ""}) {
            put(lab.resolve(LabyrinthMapFiles.MARKER), marker);
            Map<String, String> before = all(world);
            Outcome o = LabyrinthMapFiles.bring(world, lab, 1, "t");
            assertEquals(Result.LEFT, o.result(), marker);
            assertFalse(o.replaced());
            assertEquals(before, all(world));
        }
    }

    @Test
    void whenTheBackupCannotBeMadeNothingChanges() throws IOException {
        oldLabyrinth();
        put(world.resolve(LabyrinthMapFiles.BACKUPS), "a file where the backup folder should go");
        Map<String, String> before = all(world);
        assertThrows(IOException.class, () -> LabyrinthMapFiles.bring(world, lab, 1, "t"));
        assertEquals(before, all(world));
        assertFalse(Files.exists(lab.resolveSibling("grey_labyrinth_next")));
    }

    /** Windows does not move a folder with an open file in it, as when a backup program or a second game reads the world. */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aFileInUseKeepsTheWholeLabyrinthInPlace() throws IOException {
        oldLabyrinth();
        Map<String, String> before = all(world);
        try (RandomAccessFile inUse = new RandomAccessFile(lab.resolve("region/r.0.0.mca").toFile(), "rw")) {
            assertThrows(IOException.class, () -> LabyrinthMapFiles.bring(world, lab, 1, "t"));
        }
        assertEquals(before, all(world));
        assertFalse(Files.exists(lab.resolveSibling("grey_labyrinth_next")), "no empty folder waits");
        assertFalse(Files.exists(world.resolve(LabyrinthMapFiles.BACKUPS)), "no empty backup folder");
        assertEquals(Result.RESET, LabyrinthMapFiles.bring(world, lab, 1, "u").result(), "once the file is let go");
        try (RandomAccessFile inUse = new RandomAccessFile(lab.resolve(LabyrinthMapFiles.MARKER).toFile(), "r")) {
            put(lab.resolve("region/r.0.0.mca"), "chunks of map 1");
            assertThrows(IOException.class, () -> LabyrinthMapFiles.bring(world, lab, 2, "v"));
        }
        assertTrue(Files.exists(world.resolve("mcslime_backups/labyrinth_map0_u/region/r.0.0.mca")), "an earlier backup stays");
    }

    @Test
    void whenTheNewFolderCannotBeMarkedNothingMoves() throws IOException {
        oldLabyrinth();
        put(lab.resolveSibling("grey_labyrinth_next"), "a file where the new folder should go, as good as a full disk");
        Map<String, String> old = all(lab);
        assertThrows(IOException.class, () -> LabyrinthMapFiles.bring(world, lab, 1, "t"));
        assertEquals(old, all(lab));
        assertFalse(Files.exists(world.resolve(LabyrinthMapFiles.BACKUPS)));
    }

    @Test
    void aCutOffResetIsFinishedNextTime() throws IOException {
        // after the first rename: the old map is in the backup, the new folder is still under its waiting name
        put(world.resolve("mcslime_backups/labyrinth_map0_t/region/r.0.0.mca"), "old chunks");
        put(lab.resolveSibling("grey_labyrinth_next").resolve(LabyrinthMapFiles.MARKER), "1\nbackup mcslime_backups/labyrinth_map0_t\n");
        assertEquals(new Outcome(Result.CURRENT, "mcslime_backups/labyrinth_map0_t"), LabyrinthMapFiles.bring(world, lab, 1, "u"));
        assertFalse(Files.exists(lab.resolveSibling("grey_labyrinth_next")));
    }

    @Test
    void aResetCutOffBeforeItMovedAnythingStartsAgain() throws IOException {
        oldLabyrinth();
        put(lab.resolveSibling("grey_labyrinth_next").resolve(LabyrinthMapFiles.MARKER), "1\nbackup mcslime_backups/labyrinth_map0_t\n");
        Outcome o = LabyrinthMapFiles.bring(world, lab, 1, "u");
        assertEquals(new Outcome(Result.RESET, "mcslime_backups/labyrinth_map0_u"), o);
        assertEquals("old chunks", Files.readString(world.resolve(o.backup()).resolve("region/r.0.0.mca")));
        assertFalse(Files.exists(lab.resolveSibling("grey_labyrinth_next")));
    }
}
