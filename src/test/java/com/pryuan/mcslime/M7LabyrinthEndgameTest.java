package com.pryuan.mcslime;

import com.google.gson.JsonParser;
import com.pryuan.mcslime.economy.RefineryRecipeRegistry;
import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Milestone 4 unit tests: 100-tick unstable bucketing, disruption zone non-repeat,
 * Refinery incremental recipes, 5-harmonizer convergence, 100% en_us/zh_tw lang symmetry,
 * and power-of-2 non-blank texture integrity.
 */
class M7LabyrinthEndgameTest {

    private static Path projectRoot() {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("src/main/resources"))) {
            root = root.getParent();
        }
        assertNotNull(root);
        return root;
    }

    @Test
    void unstableExpireTickUses100TickBucketingAndDisruptionNeverRepeatsLastZone() {
        // Items created within ticks 1..100 share the same 100-tick bucket (1300)
        assertEquals(1300L, PrismaDisruptionManager.bucketedExpireTick(1L));
        assertEquals(1300L, PrismaDisruptionManager.bucketedExpireTick(50L));
        assertEquals(1300L, PrismaDisruptionManager.bucketedExpireTick(100L));
        assertEquals(1400L, PrismaDisruptionManager.bucketedExpireTick(101L));

        RandomSource rng = RandomSource.create(20260405L);
        Identifier last = RainbowIslandBiomes.LABYRINTH_WATERWORKS.identifier();
        for (int i = 0; i < 40; i++) {
            Identifier next = PrismaDisruptionManager.pickNextZone(last, rng);
            assertNotEquals(last, next, "Disruption must never repeat the exact same subzone back-to-back");
            assertNotEquals(RainbowIslandBiomes.LABYRINTH_PRISMACORE.identifier(), next, "Prisma Core is excluded from wild disruptions");
            last = next;
        }
    }

    @Test
    void refineryIncludesRadiantProjectorAndNullifierAndFiveHarmonizersConverge() {
        var projector = RefineryRecipeRegistry.getAll().stream()
                .filter(r -> "radiant_projector".equals(r.id())).findFirst().orElseThrow();
        assertEquals(18, projector.emeraldCost());
        assertEquals(6, projector.requiredMaterials().get("mcslime:pink_plort"));
        assertEquals(6, projector.requiredMaterials().get("mcslime:crystal_plort"));
        assertEquals(4, projector.requiredMaterials().get("mcslime:radiant_ore"));

        var nullifier = RefineryRecipeRegistry.getAll().stream()
                .filter(r -> "nullifier".equals(r.id())).findFirst().orElseThrow();
        assertEquals(30, nullifier.emeraldCost());
        assertEquals(3, nullifier.requiredMaterials().get("mcslime:prisma_plort"));
        assertEquals(4, nullifier.requiredMaterials().get("mcslime:radiant_ore"));
        assertEquals(2, nullifier.requiredMaterials().size(), "repeatable: nothing that is only given once");

        ProgressionSavedData data = new ProgressionSavedData();
        for (int i = 0; i < 4; i++) {
            data.unlockFlag(PurificationBattleManager.harmonizerFlag(PurificationBattleManager.HARMONIZER_COLORS.get(i)));
            assertFalse(PurificationBattleManager.areAllFiveHarmonizersUnlocked(data));
        }
        data.unlockFlag(PurificationBattleManager.harmonizerFlag(PurificationBattleManager.HARMONIZER_COLORS.get(4)));
        assertTrue(PurificationBattleManager.areAllFiveHarmonizersUnlocked(data));
    }

    @Test
    void enUsAndZhTwLangFilesHave100PercentKeySymmetryAndNewTexturesAreValidPowerOfTwo() throws Exception {
        Path assets = projectRoot().resolve("src/main/resources/assets/mcslime");
        var en = JsonParser.parseString(Files.readString(assets.resolve("lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        var zh = JsonParser.parseString(Files.readString(assets.resolve("lang/zh_tw.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        Set<String> enKeys = en.keySet();
        Set<String> zhKeys = zh.keySet();
        assertEquals(enKeys, zhKeys, "en_us.json and zh_tw.json must have 100% symmetric keys");
        // the console names the missing Harmonizers as their own blocks are named
        for (String c : PurificationBattleManager.HARMONIZER_COLORS) {
            String key = "harmonizer.mcslime." + c, block = "block.mcslime.harmonizer_" + c;
            assertEquals(en.get(block).getAsString(), "Harmonizer of " + en.get(key).getAsString());
            assertEquals(zh.get(block).getAsString(), zh.get(key).getAsString().replace("（", "之共鳴器（"));
        }

        String[] newTextures = {
                "textures/block/slime_sea_still.png",
                "textures/block/rainbow_grass_top.png",
                "textures/environment/labyrinth_cloud_sea.png",
                "textures/environment/prisma_sky_band.png",
                "textures/item/prisma_plort.png",
                "textures/item/unstable_prisma_matter.png",
                "textures/item/nullifier.png"
        };
        for (String rel : newTextures) {
            Path p = assets.resolve(rel);
            assertTrue(Files.exists(p), "Missing texture: " + rel);
            BufferedImage img = ImageIO.read(p.toFile());
            assertNotNull(img);
            assertTrue((img.getWidth() & (img.getWidth() - 1)) == 0, "Width must be power-of-2: " + rel);
            assertTrue((img.getHeight() & (img.getHeight() - 1)) == 0, "Height must be power-of-2: " + rel);
        }
    }
}
