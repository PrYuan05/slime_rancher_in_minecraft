package com.pryuan.mcslime.client;

import com.pryuan.mcslime.client.KeyTextLayout.Kind;
import com.pryuan.mcslime.client.KeyTextLayout.Piece;
import com.pryuan.mcslime.client.KeyTextLayout.Placed;
import com.pryuan.mcslime.mechanic.KeyHint;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.KeybindContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** A message that names keys, with a picture in each key's place. */
final class KeyMessage {
    /** Private use characters stand for the keys while the text is taken apart. */
    private static final int FIRST = 0xE000, MOST = 64, SPACE_BETWEEN_HINTS = 9;

    /** A stretch of text or a key's picture, from the left end of the lines. */
    record Part(int x, @Nullable FormattedCharSequence text, KeyIcons.@Nullable Icon icon) {}

    record Line(List<Part> parts, int width) {}

    private record Letter(Style style, int codepoint) {}

    private final Component marked;
    /** The actions whose keys are named, in the order they appear. */
    final List<String> actions;

    private KeyMessage(Component marked, List<String> actions) {
        this.marked = marked;
        this.actions = actions;
    }

    /** Null when the message names no key. */
    static @Nullable KeyMessage of(Component message) {
        List<String> actions = new ArrayList<>();
        Component marked = mark(message, actions);
        return actions.isEmpty() ? null : new KeyMessage(marked, List.copyOf(actions));
    }

    private static MutableComponent mark(Component c, List<String> actions) {
        MutableComponent out;
        if (c.getContents() instanceof KeybindContents key && actions.size() < MOST) {
            out = marker(key.getName(), actions);
        } else if (c.getContents() instanceof TranslatableContents t && t.getKey().equals(KeyHint.WHEEL_KEY) && actions.size() < MOST) {
            out = marker(KeyHint.WHEEL_KEY, actions);
        } else if (c.getContents() instanceof TranslatableContents t && t.getArgs().length > 0) {
            Object[] args = t.getArgs().clone();
            for (int i = 0; i < args.length; i++) if (args[i] instanceof Component arg) args[i] = mark(arg, actions);
            out = MutableComponent.create(new TranslatableContents(t.getKey(), t.getFallback(), args));
        } else {
            out = MutableComponent.create(c.getContents());
        }
        out.setStyle(c.getStyle());
        for (Component sibling : c.getSiblings()) out.append(mark(sibling, actions));
        return out;
    }

    private static MutableComponent marker(String action, List<String> actions) {
        actions.add(action);
        return Component.literal(String.valueOf((char) (FIRST + actions.size() - 1)));
    }

    List<Line> lines(Font font, List<KeyIcons.Icon> icons, int maxWidth) {
        List<Letter> letters = new ArrayList<>();
        marked.visit((style, text) -> {
            StringDecomposer.iterateFormatted(text, style, (index, s, codepoint) -> letters.add(new Letter(s, codepoint)));
            return Optional.empty();
        }, Style.EMPTY);
        List<Piece> pieces = new ArrayList<>();
        for (Letter l : letters) {
            int icon = icon(l, icons);
            Kind kind = icon >= 0 ? Kind.ICON : KeyTextLayout.kind(l.codepoint);
            pieces.add(new Piece(kind, icon >= 0 ? KeyIcons.width(font, icons.get(icon)) + 3 : kind == Kind.GAP ? SPACE_BETWEEN_HINTS
                    : font.width(FormattedCharSequence.codepoint(l.codepoint, l.style))));
        }
        List<Line> out = new ArrayList<>();
        for (KeyTextLayout.Line line : KeyTextLayout.wrap(pieces, maxWidth)) {
            List<Part> parts = new ArrayList<>();
            List<Letter> run = new ArrayList<>();
            int start = 0, end = 0;
            for (Placed p : line.pieces()) {
                int icon = icon(letters.get(p.piece()), icons);
                if (!run.isEmpty() && (icon >= 0 || p.x() != end)) {
                    parts.add(text(start, run));
                    run = new ArrayList<>();
                }
                if (icon >= 0) {
                    parts.add(new Part(p.x() + 1, null, icons.get(icon)));
                } else {
                    if (run.isEmpty()) start = p.x();
                    run.add(letters.get(p.piece()));
                }
                end = p.x() + pieces.get(p.piece()).width();
            }
            if (!run.isEmpty()) parts.add(text(start, run));
            out.add(new Line(parts, line.width()));
        }
        return out;
    }

    private static int icon(Letter l, List<KeyIcons.Icon> icons) {
        int i = l.codepoint - FIRST;
        return i >= 0 && i < icons.size() ? i : -1;
    }

    private static Part text(int x, List<Letter> run) {
        return new Part(x, sink -> {
            for (int i = 0; i < run.size(); i++) if (!sink.accept(i, run.get(i).style, run.get(i).codepoint)) return false;
            return true;
        }, null);
    }
}
