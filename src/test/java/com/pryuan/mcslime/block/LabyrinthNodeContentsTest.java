package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.ResourceNodeBlock.NodeKind;
import com.pryuan.mcslime.block.ResourceNodeBlock.NodeResource;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Grey Labyrinth's resource nodes roll only their own area's resources (wiki location pages), also when they
 * recharge and re-roll: each area's own resource appears there and nowhere it does not belong.
 */
class LabyrinthNodeContentsTest {
    private static final int ROLLS = 400;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Set<NodeResource> rolls(NodeKind kind, String biome) {
        RandomSource rng = RandomSource.create(0x1AB5L);
        Set<NodeResource> seen = EnumSet.noneOf(NodeResource.class);
        for (int i = 0; i < ROLLS; i++) seen.add(ResourceNodeBlock.pickContents(kind, biome, rng));
        return seen;
    }

    @Test
    void eachAreaRollsOnlyItsOwnResources() {
        Map<String, Map<NodeKind, Set<NodeResource>>> expected = Map.of(
                "labyrinth_lava_depths", Map.of(
                        NodeKind.MINERAL, EnumSet.of(NodeResource.BLACK_INDIGONIUM, NodeResource.LAVA_DUST, NodeResource.STRANGE_DIAMOND),
                        NodeKind.HIVE, EnumSet.of(NodeResource.MAGMA_COMB)),
                "labyrinth_waterworks", Map.of(
                        NodeKind.MINERAL, EnumSet.of(NodeResource.BLACK_INDIGONIUM, NodeResource.TIN_PETAL),
                        NodeKind.GEYSER, EnumSet.of(NodeResource.AQUA_GLASS)),
                "labyrinth_impossible_sky", Map.of(
                        NodeKind.MINERAL, EnumSet.of(NodeResource.BLACK_INDIGONIUM, NodeResource.TIN_PETAL, NodeResource.STRANGE_DIAMOND),
                        NodeKind.HIVE, EnumSet.of(NodeResource.ROYAL_JELLY)),
                "labyrinth_dream_land", Map.of(
                        NodeKind.MINERAL, EnumSet.of(NodeResource.TIN_PETAL),
                        NodeKind.GEYSER, EnumSet.of(NodeResource.DREAM_BUBBLE),
                        NodeKind.HIVE, EnumSet.of(NodeResource.ROYAL_JELLY)),
                "labyrinth_terrarium", Map.of(
                        NodeKind.MINERAL, EnumSet.of(NodeResource.BLACK_INDIGONIUM),
                        NodeKind.GEYSER, EnumSet.of(NodeResource.AQUA_GLASS, NodeResource.DREAM_BUBBLE),
                        NodeKind.HIVE, EnumSet.of(NodeResource.MAGMA_COMB, NodeResource.ROYAL_JELLY),
                        NodeKind.SAP, EnumSet.of(NodeResource.SUN_SAP)));
        expected.forEach((biome, kinds) -> kinds.forEach((kind, want) ->
                assertEquals(want, rolls(kind, biome), biome + " " + kind + " rolled outside (or missed part of) its list")));
    }

    @Test
    void magmaCombComesFromLavaDepthsHives() {
        assertTrue(rolls(NodeKind.HIVE, "labyrinth_lava_depths").contains(NodeResource.MAGMA_COMB));
        assertTrue(rolls(NodeKind.HIVE, "labyrinth_terrarium").contains(NodeResource.MAGMA_COMB), "the Terrarium's seed bank has Magma Comb too");
    }

    @Test
    void noAreaOwnResourceLeaksIntoAnotherArea() {
        for (NodeKind kind : NodeKind.values()) {
            assertTrue(!rolls(kind, "labyrinth_waterworks").contains(NodeResource.DREAM_BUBBLE), "Dream Bubble in the Waterworks");
            assertTrue(!rolls(kind, "labyrinth_dream_land").contains(NodeResource.AQUA_GLASS), "Aqua Glass in Dream Land");
            assertTrue(!rolls(kind, "labyrinth_dream_land").contains(NodeResource.MAGMA_COMB), "Magma Comb in Dream Land");
            assertTrue(!rolls(kind, "labyrinth_waterworks").contains(NodeResource.MAGMA_COMB), "Magma Comb in the Waterworks");
        }
    }
}
