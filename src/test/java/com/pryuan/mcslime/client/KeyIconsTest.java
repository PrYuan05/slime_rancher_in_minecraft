package com.pryuan.mcslime.client;

import com.google.gson.JsonParser;
import com.pryuan.mcslime.client.KeyTextLayout.Kind;
import com.pryuan.mcslime.client.KeyTextLayout.Line;
import com.pryuan.mcslime.client.KeyTextLayout.Piece;
import com.pryuan.mcslime.client.KeyTextLayout.Placed;
import com.pryuan.mcslime.mechanic.KeyHint;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Messages that name keys: every one has its keys in both languages, and a picture is never parted from what it does. */
class KeyIconsTest {
    /** Gradle runs the tests in a folder of its own under build. */
    private static Path projectRoot() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.isDirectory(cur.resolve("src/main/java"))) return cur;
        return Path.of("").toAbsolutePath();
    }

    /** Which of a message's parameters are keys: k a mouse button, s a key cap, w the wheel, v a value. */
    private static final Map<String, String> MESSAGES = new TreeMap<>(Map.ofEntries(
            Map.entry("gordo_snare.empty", "k"), Map.entry("slime_bait.status", "vk"), Map.entry("vacpack.equipped", "wswkksk"),
            Map.entry("zoning.bound", "vvvksk"), Map.entry("garden_dome.has_tree", "sk"), Map.entry("garden_dome.full", "sksk"),
            Map.entry("garden_dome.empty", "k"), Map.entry("garden_dome.status", "vvksk"), Map.entry("refinery.assembled", "k"),
            Map.entry("refinery.incomplete", "vvvsk"), Map.entry("plort_intake.hint", "ksk"), Map.entry("plort_board.next_page", "sk"),
            Map.entry("plort_price_sign.best", "vvk"), Map.entry("vacpack.water_empty", "k")));
    private static final int[] GUI_WIDTHS = {480, 427, 640, 320};

    private static String text(String language, String key) throws Exception {
        try (var in = KeyIconsTest.class.getResourceAsStream("/assets/mcslime/lang/" + language + ".json")) {
            var value = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().get(key);
            assertNotNull(value, language + " has no " + key);
            return value.getAsString();
        }
    }

    /** cap = the width of a key cap. */
    private static List<Piece> pieces(String text, String parameters, int cap) {
        List<Piece> out = new ArrayList<>();
        int next = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00A7') {
                i++;
            } else if (c == '%') {
                i++;
                char p = parameters.charAt(next++);
                if (p == 'v') for (int n = 0; n < 6; n++) out.add(new Piece(Kind.TEXT, 6));
                else out.add(new Piece(Kind.ICON, p == 'k' ? 14 : p == 'w' ? 21 : cap));
            } else {
                Kind kind = KeyTextLayout.kind(c);
                out.add(new Piece(kind, kind == Kind.SPACE ? 4 : c > 0x2000 ? 9 : 6));
            }
        }
        return out;
    }

    @Test
    void everyMessageNamesTheSameKeysInBothLanguages() throws Exception {
        assertEquals(14, MESSAGES.size());
        for (var e : MESSAGES.entrySet()) for (String language : new String[]{"zh_tw", "en_us"}) {
            String text = text(language, "message.mcslime." + e.getKey());
            assertEquals(e.getValue().length(), Pattern.compile("%s").matcher(text).results().count(), language + " " + e.getKey());
            assertFalse(text.replace("%s", "").contains("%"), "another order: " + text);
            for (String word : new String[]{"\u53F3\u9375", "\u5DE6\u9375", "\u6EFE\u8F2A", "\u6F5B\u884C", "\u8E72\u4E0B", "Shift", "Alt", "click", "sneak", "wheel"})
                assertFalse(text.contains(word), language + " still names a key in words: " + text);
        }
        assertFalse(text("zh_tw", KeyHint.WHEEL_KEY).isBlank());
        assertFalse(text("en_us", KeyHint.WHEEL_KEY).isBlank());
    }

    /** Each place in the code that sends one gives it as many values and keys as its text has, in the same order. */
    @Test
    void theCodeSendsWhatTheTextNames() throws Exception {
        Map<String, String> sent = new TreeMap<>();
        try (var files = Files.walk(projectRoot().resolve("src/main/java"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file);
                for (var m = Pattern.compile("Component\\.translatable\\(\\s*\"message\\.mcslime\\.([a-z_.]+)\"").matcher(code); m.find(); ) {
                    if (MESSAGES.containsKey(m.group(1))) assertNull(sent.put(m.group(1), parameters(code, m.end())), "sent from two places: " + m.group(1));
                }
            }
        }
        assertEquals(MESSAGES, sent);
    }

    /** The parameters after the key, up to the call's closing bracket, as the letters of {@link #MESSAGES}. */
    private static String parameters(String code, int from) {
        List<String> found = new ArrayList<>();
        int depth = 0, start = -1;
        boolean quoted = false;
        for (int i = from; ; i++) {
            char c = code.charAt(i);
            if (c == '"') quoted = !quoted;
            if (quoted) continue;
            if (depth == 0 && (c == ',' || c == ')')) {
                if (start >= 0) found.add(code.substring(start, i).strip());
                if (c == ')') break;
                start = i + 1;
            } else if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            }
        }
        StringBuilder out = new StringBuilder();
        for (String p : found) out.append(switch (p.replace("com.pryuan.mcslime.mechanic.", "")) {
            case "KeyHint.use()", "KeyHint.attack()" -> 'k';
            case "KeyHint.sneak()", "KeyHint.vacPage()" -> 's';
            case "KeyHint.wheel()" -> 'w';
            default -> 'v';
        });
        return out.toString();
    }

    @Test
    void aPictureStaysWithWhatItDoes() throws Exception {
        for (var e : MESSAGES.entrySet()) for (String language : new String[]{"zh_tw", "en_us"}) for (int cap : new int[]{16, 36, 95, 110}) for (int gui : GUI_WIDTHS) {
            List<Piece> all = pieces(text(language, "message.mcslime." + e.getKey()), e.getValue(), cap);
            int max = MessagePopupLayout.textWidth(gui);
            check(all, KeyTextLayout.wrap(all, max), max, language + " " + e.getKey() + " cap " + cap + " at " + gui);
        }
    }

    /** "Empty hand" is not split when its whole hint fits on the next line. */
    @Test
    void aHintThatStartsWithWordsGoesToTheNextLineWhole() throws Exception {
        for (var e : MESSAGES.entrySet()) for (String language : new String[]{"zh_tw", "en_us"}) {
            List<Piece> all = pieces(text(language, "message.mcslime." + e.getKey()), e.getValue(), 28);
            int max = MessagePopupLayout.textWidth(480);
            List<Line> lines = KeyTextLayout.wrap(all, max);
            for (int from = 0; from < all.size(); from++) {
                int to = from;
                while (to < all.size() && all.get(to).kind() != Kind.GAP) to++;
                List<Line> alone = to == from ? List.of() : KeyTextLayout.wrap(all.subList(from, to), max);
                int first = from, end = to;
                long on = lines.stream().filter(l -> l.pieces().stream().anyMatch(p -> p.piece() >= first && p.piece() < end)).count();
                if (alone.size() == 1) assertEquals(1, on, language + " " + e.getKey() + ": the hint at " + from + " is on " + on + " lines");
                from = to;
            }
        }
    }

    private static void check(List<Piece> all, List<Line> lines, int max, String what) {
        boolean[] dropped = KeyTextLayout.dropped(all);
        List<Integer> seen = new ArrayList<>();
        for (Line line : lines) {
            assertTrue(line.width() <= max, what + ": " + line.width() + " wide, only " + max);
            int end = 0;
            for (Placed p : line.pieces()) {
                assertTrue(p.x() >= end, what + ": two pieces overlap");
                end = p.x() + all.get(p.piece()).width();
                seen.add(p.piece());
            }
            int last = line.pieces().getLast().piece();
            if (all.get(last).kind() == Kind.ICON) {   // only between two keys that are too wide for one line with what they do
                int next = last + 1;
                while (dropped[next]) next++;
                assertSame(Kind.ICON, all.get(next).kind(), what + ": a key at the end of a line, its text on the next");
                assertTrue(all.get(last).width() + all.get(next).width() + 9 > max, what + ": two keys apart that fit in one line");
            }
            assertNotSame(Kind.CLOSE, all.get(line.pieces().getFirst().piece()).kind(), what + ": a mark starts a line");
        }
        for (int i = 0; i < all.size(); i++) {
            Kind kind = all.get(i).kind();
            if (kind != Kind.SPACE && kind != Kind.GAP) assertEquals(!dropped[i], seen.contains(i), what + ": piece " + i + " " + kind);
        }
    }

    @Test
    void theVacpackMessageFitsAtTheUsualScale() throws Exception {
        for (String language : new String[]{"zh_tw", "en_us"}) {
            List<Piece> all = pieces(text(language, "message.mcslime.vacpack.equipped"), MESSAGES.get("vacpack.equipped"), 36);
            int lines = KeyTextLayout.wrap(all, MessagePopupLayout.textWidth(480)).size();
            assertFalse(MessagePopupLayout.tooTall(lines, true, 270), language + ": " + lines + " lines");
        }
    }

    @Test
    void aCardWithKeysStaysOffTheCrosshair() {
        for (int[] s : new int[][]{{480, 270}, {427, 240}, {640, 360}, {320, 240}}) for (int under : new int[]{0, 17, 40, 50, 55}) for (int lines = 1; lines <= 4; lines++) {
            var box = MessagePopupLayout.place(s[0], s[1], MessagePopupLayout.textWidth(s[0]), lines, true, under);
            assertTrue(box.y1() - box.y0() >= lines * MessagePopupLayout.KEY_LINE);
            if (!MessagePopupLayout.tooTall(lines, true, s[1])) assertTrue(box.y0() >= 0 && box.y1() <= s[1] / 2 - 10, s[0] + "x" + s[1] + ": " + box);
        }
    }

    @Test
    void thePictureFollowsTheKeySetting() {
        assertEquals(KeyIcons.Kind.RIGHT, KeyIcons.icon("key.mouse.right", false, "Right Button").kind());
        assertEquals(KeyIcons.Kind.LEFT, KeyIcons.icon("key.mouse.left", false, "Left Button").kind());
        assertEquals(KeyIcons.Kind.MIDDLE, KeyIcons.icon("key.mouse.middle", false, "Middle Button").kind());
        assertEquals(new KeyIcons.Icon(KeyIcons.Kind.CAP, "Shift"), KeyIcons.icon("key.keyboard.left.shift", false, "Left Shift"));
        assertEquals(new KeyIcons.Icon(KeyIcons.Kind.CAP, "R"), KeyIcons.icon("key.keyboard.r", false, "R"));
        assertEquals(new KeyIcons.Icon(KeyIcons.Kind.CAP, "Button 5"), KeyIcons.icon("key.mouse.5", false, "Button 5"));
        assertEquals(new KeyIcons.Icon(KeyIcons.Kind.CAP, "Not Bound"), KeyIcons.icon("key.keyboard.unknown", false, "Not Bound"));
        assertEquals(new KeyIcons.Icon(KeyIcons.Kind.CAP, "?"), KeyIcons.icon("key.keyboard.world.1", false, " "), "a key without a name");
        assertEquals(new KeyIcons.Icon(KeyIcons.Kind.CAP, "Ctrl + Right Button"), KeyIcons.icon("key.mouse.right", true, "Ctrl + Right Button"));
        assertNotEquals(KeyIcons.icon("key.mouse.right", false, "Right Button"), KeyIcons.icon("key.keyboard.r", false, "R"), "a new setting makes a new card");
    }

    @Test
    void onlyKeysBecomePictures() {
        assertNull(KeyMessage.of(Component.literal("plain")));
        assertNull(KeyMessage.of(Component.translatable("message.mcslime.zoning.updated", Component.literal("x"), 3)));
        Component name = Component.literal("deep").append(Component.empty().append(KeyHint.attack()));
        var keys = KeyMessage.of(Component.translatable("message.mcslime.vacpack.equipped", KeyHint.wheel(), KeyHint.vacPage(), 5, name).withStyle(ChatFormatting.YELLOW));
        assertNotNull(keys);
        assertEquals(List.of(KeyHint.WHEEL_KEY, "key.mcslime.vac_page", "key.attack"), keys.actions);
    }

    @Test
    void inPlainTextTheKeyHasAName() {
        String plain = Component.translatable("%s + %s", KeyHint.sneak(), KeyHint.use()).getString();
        assertTrue(plain.length() > 6 && plain.chars().noneMatch(c -> c >= 0xE000 && c < 0xF900), plain);
    }
}
