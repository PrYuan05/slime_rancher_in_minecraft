package com.pryuan.mcslime.client;

import java.util.ArrayList;
import java.util.List;

/** Breaks a text with key pictures in it into lines: plain numbers, one piece per character or picture. */
final class KeyTextLayout {
    /** ICON a key; GAP the wide space between two hints; OPEN and CLOSE brackets and marks that stay with their neighbour; WIDE a CJK character. */
    enum Kind { ICON, TEXT, WIDE, OPEN, CLOSE, PLUS, SPACE, GAP }

    record Piece(Kind kind, int width) {}

    /** A piece (its place in the list) and where it goes in its line. */
    record Placed(int piece, int x) {}

    record Line(List<Placed> pieces, int width) {}

    private KeyTextLayout() {}

    static Kind kind(int c) {
        if (c == ' ') return Kind.SPACE;
        if (c == 0x3000) return Kind.GAP;
        if (c == '+' || c == 0xFF0B) return Kind.PLUS;
        if ("(\uFF08\u300C\u300E".indexOf(c) >= 0) return Kind.OPEN;
        if (",.!?:;)\uFF0C\u3002\uFF01\uFF1F\uFF1A\uFF1B\u3001\uFF09\u300D\u300F\uFF5C".indexOf(c) >= 0) return Kind.CLOSE;
        return c >= 0x2E80 ? Kind.WIDE : Kind.TEXT;
    }

    /** Pictures stand side by side: the plus between two of them and the spaces after one are only for the plain text. */
    static boolean[] dropped(List<Piece> pieces) {
        boolean[] drop = new boolean[pieces.size()];
        for (int i = 0; i < pieces.size(); i++) {
            if (pieces.get(i).kind != Kind.ICON) continue;
            int j = skipSpaces(pieces, i + 1);
            if (j < pieces.size() && pieces.get(j).kind == Kind.PLUS) {
                int k = skipSpaces(pieces, j + 1);
                if (k < pieces.size() && pieces.get(k).kind == Kind.ICON) j = k;
            }
            for (int k = i + 1; k < j; k++) drop[k] = true;
        }
        return drop;
    }

    private static int skipSpaces(List<Piece> pieces, int i) {
        while (i < pieces.size() && pieces.get(i).kind == Kind.SPACE) i++;
        return i;
    }

    /** A hint (between two wide spaces, or its keys and what they do) goes to the next line whole if it fits there; its keys always stay with the next word. */
    static List<Line> wrap(List<Piece> all, int maxWidth) {
        boolean[] drop = dropped(all);
        int[] at = java.util.stream.IntStream.range(0, all.size()).filter(i -> !drop[i]).toArray();
        List<int[]> atoms = new ArrayList<>();   // {from, to} in at: what is never broken
        for (int i = 0; i < at.length; i++) {
            if (i == 0 || breaks(all.get(at[i - 1]).kind, all.get(at[i]).kind)) atoms.add(new int[]{i, i + 1});
            else atoms.getLast()[1] = i + 1;
        }
        List<Line> lines = new ArrayList<>();
        List<Placed> line = new ArrayList<>();
        int x = 0;
        boolean hintStarts = true;
        for (int a = 0; a < atoms.size(); a++) {
            int from = atoms.get(a)[0], to = atoms.get(a)[1];
            Kind first = all.get(at[from]).kind;
            if (first == Kind.SPACE || first == Kind.GAP) {
                if (x > 0) x += all.get(at[from]).width;
                hintStarts |= first == Kind.GAP;
                continue;
            }
            int width = width(all, at, from, to);
            int needed = hintStarts ? wholeHintWidth(all, at, atoms, a) : maxWidth + 1;
            if (needed > maxWidth) needed = first == Kind.ICON ? hintWidth(all, at, atoms, a) : width;
            hintStarts = false;
            if (x > 0 && (x + needed > maxWidth && needed <= maxWidth || x + width > maxWidth)) {
                lines.add(line(line, all));
                line = new ArrayList<>();
                x = 0;
            }
            for (int i = from; i < to; i++) {
                int w = all.get(at[i]).width;
                if (x > 0 && x + w + (all.get(at[i]).kind == Kind.ICON ? nextWidth(all, at, i, to) : 0) > maxWidth) {   // longer than a whole line
                    lines.add(line(line, all));
                    line = new ArrayList<>();
                    x = 0;
                }
                line.add(new Placed(at[i], x));
                x += w;
            }
        }
        if (!line.isEmpty()) lines.add(line(line, all));
        return lines;
    }

    private static Line line(List<Placed> pieces, List<Piece> all) {
        Placed last = pieces.getLast();
        return new Line(List.copyOf(pieces), last.x + all.get(last.piece).width);
    }

    private static boolean breaks(Kind before, Kind after) {
        if (before == Kind.SPACE || before == Kind.GAP || after == Kind.SPACE || after == Kind.GAP) return true;
        if (before == Kind.ICON || before == Kind.OPEN || after == Kind.CLOSE) return false;
        return before == Kind.WIDE || after == Kind.WIDE || after == Kind.ICON || after == Kind.OPEN;
    }

    /** What has to stand beside this key: the next one, or the first character of what it does. */
    private static int nextWidth(List<Piece> all, int[] at, int i, int to) {
        return i + 1 < to ? all.get(at[i + 1]).width : 0;
    }

    private static int width(List<Piece> all, int[] at, int from, int to) {
        int w = 0;
        for (int i = from; i < to; i++) w += all.get(at[i]).width;
        return w;
    }

    /** From here to the wide space. */
    private static int wholeHintWidth(List<Piece> all, int[] at, List<int[]> atoms, int a) {
        int end = atoms.get(a)[1];
        for (int b = a; b < atoms.size(); b++) {
            Kind first = all.get(at[atoms.get(b)[0]]).kind;
            if (first == Kind.GAP) break;
            if (first != Kind.SPACE) end = atoms.get(b)[1];
        }
        return width(all, at, atoms.get(a)[0], end);
    }

    /** From these keys to the wide space, the next mark or the next keys. */
    private static int hintWidth(List<Piece> all, int[] at, List<int[]> atoms, int a) {
        int end = atoms.get(a)[1];
        for (int b = a; b < atoms.size(); b++) {
            Kind first = all.get(at[atoms.get(b)[0]]).kind;
            if (b > a && (first == Kind.GAP || first == Kind.ICON)) break;
            if (first != Kind.SPACE) end = atoms.get(b)[1];
            if (all.get(at[atoms.get(b)[1] - 1]).kind == Kind.CLOSE) break;
        }
        return width(all, at, atoms.get(a)[0], end);
    }
}
