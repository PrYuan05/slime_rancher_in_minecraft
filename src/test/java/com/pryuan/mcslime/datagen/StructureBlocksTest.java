package com.pryuan.mcslime.datagen;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A structure file names its blocks by id, and the game puts air where an id is not registered without a word (ember_soil, found 2027-01-02). */
class StructureBlocksTest {
    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Gradle runs the tests in a folder of its own. */
    private static Path project() {
        for (Path at = Path.of("").toAbsolutePath(); at != null; at = at.getParent()) if (Files.exists(at.resolve("build.gradle"))) return at;
        throw new IllegalStateException("project folder not found");
    }

    @Test
    void everyBlockOfAStructureExists() throws IOException {
        Map<String, Set<String>> lost = new TreeMap<>();
        int files = 0;
        for (String root : List.of("src/main/resources", "src/generated/resources")) {
            Path dir = project().resolve(root).resolve("data/mcslime/structure");
            if (!Files.isDirectory(dir)) continue;
            List<Path> all;
            try (Stream<Path> s = Files.walk(dir)) { all = s.filter(p -> p.toString().endsWith(".nbt")).toList(); }
            for (Path p : all) {
                files++;
                CompoundTag tag = NbtIo.readCompressed(p, NbtAccounter.unlimitedHeap());
                ListTag names = tag.getListOrEmpty("palette");
                for (int i = 0; i < names.size(); i++) {
                    CompoundTag row = names.getCompoundOrEmpty(i);
                    String id = row.getStringOr("id", row.getStringOr("Name", ""));
                    if (!BuiltInRegistries.BLOCK.containsKey(Identifier.parse(id))) lost.computeIfAbsent(id, k -> new TreeSet<>()).add(p.getFileName().toString());
                }
            }
        }
        assertTrue(files > 100, "only " + files + " structure files found");
        assertEquals(Map.of(), lost, "blocks that do not exist");
    }

    /** A palette one entry longer than it says puts every later block one off, and the game reads on without a word (lava_entrance, 2027-01-02). */
    @Test
    void everyStructureIsWhole() throws IOException {
        Set<String> known = Set.of("DataVersion", "size", "palette", "palettes", "blocks", "entities", "author"), wrong = new TreeSet<>();
        for (String root : List.of("src/main/resources", "src/generated/resources")) {
            Path dir = project().resolve(root).resolve("data/mcslime/structure");
            if (!Files.isDirectory(dir)) continue;
            List<Path> all;
            try (Stream<Path> s = Files.walk(dir)) { all = s.filter(p -> p.toString().endsWith(".nbt")).toList(); }
            for (Path p : all) {
                CompoundTag tag = NbtIo.readCompressed(p, NbtAccounter.unlimitedHeap());
                String name = p.getFileName().toString();
                for (String key : tag.keySet()) if (!known.contains(key)) wrong.add(name + " has a loose " + key);
                int states = tag.getListOrEmpty("palette").size();
                ListTag blocks = tag.getListOrEmpty("blocks"), size = tag.getListOrEmpty("size");
                if (blocks.isEmpty()) wrong.add(name + " has no blocks");
                for (int i = 0; i < blocks.size(); i++) {
                    CompoundTag b = blocks.getCompoundOrEmpty(i);
                    int state = b.getIntOr("state", -1);
                    if (state < 0 || states > 0 && state >= states) wrong.add(name + " has a block of no state");
                    ListTag at = b.getListOrEmpty("pos");
                    for (int k = 0; k < 3; k++) if (at.getIntOr(k, -1) < 0 || at.getIntOr(k, -1) >= size.getIntOr(k, 0)) wrong.add(name + " has a block outside its size");
                }
            }
        }
        assertEquals(Set.of(), wrong);
    }
}
