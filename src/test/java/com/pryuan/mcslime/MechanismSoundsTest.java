package com.pryuan.mcslime;

import com.pryuan.mcslime.block.LabyrinthWaterGateBlock;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** The Grey Labyrinth mechanisms' sounds: played once per move, as long as the move, and captioned in both languages. */
class MechanismSoundsTest {
    private static final String[] EVENTS = {"labyrinth_switch.press", "labyrinth_water_gate.move", "labyrinth_wheel_door.open",
            "labyrinth_grate_door.move", "geyser.spout", "geyser.spout_end"};

    @Test
    void waterGateSoundsOncePerMove() {
        for (BlockPos p : new BlockPos[]{BlockPos.ZERO, new BlockPos(76, 118, 110), new BlockPos(-290, 75, 390)}) {
            int starts = 0;
            for (long now = 1000; now < 1000 + LabyrinthWaterGateBlock.CYCLE; now++) {
                if (!LabyrinthWaterGateBlock.startsMoving(p, now)) continue;
                starts++;
                float a = LabyrinthWaterGateBlock.openness(p, now), b = LabyrinthWaterGateBlock.openness(p, now + LabyrinthWaterGateBlock.MOVE);
                assertEquals(1.0F, Math.abs(a - b), 1e-4F, "not a whole move from " + now);
                assertNotEquals(a, LabyrinthWaterGateBlock.openness(p, now + 5), "still at the start of its sound");
            }
            assertEquals(2, starts, "one opening and one closing a cycle at " + p);
        }
    }

    @Test
    void waterGateSoundLastsAsLongAsTheMove() throws IOException {
        double seconds = seconds("world/labyrinth_water_gate_move_01"), move = LabyrinthWaterGateBlock.MOVE / 20.0;
        assertTrue(seconds > move && seconds < move + 2.0, "the gate moves " + move + " s, its sound " + seconds + " s");
    }

    @Test
    void everyEventHasACaptionInBothLanguages() throws IOException {
        JsonObject sounds = json("sounds.json");
        for (String lang : new String[]{"en_us", "zh_tw"}) {
            JsonObject words = json("lang/" + lang + ".json");
            for (String e : EVENTS) {
                JsonObject def = sounds.getAsJsonObject("block.mcslime." + e);
                assertNotNull(def, e);
                assertTrue(words.has(def.get("subtitle").getAsString()), lang + " has no caption for " + e);
            }
        }
    }

    /** From the classpath: Gradle does not run the tests in the project's folder. */
    private static byte[] asset(String file) throws IOException {
        try (InputStream in = MechanismSoundsTest.class.getResourceAsStream("/assets/mcslime/" + file)) {
            assertNotNull(in, "no asset " + file);
            return in.readAllBytes();
        }
    }

    private static JsonObject json(String file) throws IOException {
        return JsonParser.parseString(new String(asset(file), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    /** Length of a Vorbis file: its last page's sample position over the sample rate in its first page. */
    private static double seconds(String name) throws IOException {
        byte[] b = asset("sounds/" + name + ".ogg");
        ByteBuffer buf = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
        int last = 0;
        for (int i = 0; i + 14 < b.length; i++) if (b[i] == 'O' && b[i + 1] == 'g' && b[i + 2] == 'g' && b[i + 3] == 'S' && b[i + 4] == 0) last = i;
        int head = new String(b, 0, 64, StandardCharsets.ISO_8859_1).indexOf("vorbis");
        return buf.getLong(last + 6) / (double) buf.getInt(head + 6 + 4 + 1);
    }
}
