package com.gundi.client.ui.settings.extras;

import com.gundi.client.ui.core.Component;
import com.gundi.client.ui.render.UiRenderer;
import com.gundi.client.ui.render.font.UiFontWeight;
import com.gundi.client.ui.theme.Theme;
import com.gundi.client.utils.render.color.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Text that wraps to its width; its height follows. {@code \n} starts a new line. The chat markers
 * {@code (highlight)} and {@code (default)} switch to the accent color and back. The text may change every frame.
 */
public class TextBlock extends Component {
    private static final double LINE_GAP = 2;
    private static final String HIGHLIGHT = "(highlight)", DEFAULT = "(default)";

    private final Supplier<String> text;
    /** The text color; null for the theme's dim text. */
    public Function<Theme, Color> color;
    /** 0 for the theme's small (badge) size. */
    public double size;
    public UiFontWeight weight = UiFontWeight.REGULAR;

    /** A run of text in one color. {@code spaceAfter}: a space follows before the next word. */
    private record Word(String text, boolean highlight, double width, boolean spaceAfter, boolean breakBefore) {}

    private final List<List<Word>> lines = new ArrayList<>();
    private String wrappedText;
    private double wrappedWidth = -1, wrappedSize, space;

    public TextBlock(String text) {
        this(() -> text);
    }

    public TextBlock(Supplier<String> text) {
        this.text = text;
    }

    private double fontSize() {
        return size > 0 ? size : theme().badgeSize;
    }

    @Override
    public void layout() {
        wrap();
        double lh = UiRenderer.INSTANCE.lineHeight(fontSize(), weight);
        height = lines.isEmpty() ? 0 : lines.size() * lh + (lines.size() - 1) * LINE_GAP;
    }

    /** Re-wraps when the text, the width or the size changed. */
    private void wrap() {
        String s = text.get();
        if (s == null) s = "";
        double fs = fontSize();
        if (s.equals(wrappedText) && width == wrappedWidth && fs == wrappedSize) return;
        wrappedText = s;
        wrappedWidth = width;
        wrappedSize = fs;
        lines.clear();

        UiRenderer r = UiRenderer.INSTANCE;
        space = r.textWidth(" ", fs, weight);
        List<Word> words = split(s, r, fs);

        List<Word> line = new ArrayList<>();
        double used = 0;
        for (int i = 0; i < words.size(); i++) {
            Word w = words.get(i);
            Word prev = line.isEmpty() ? null : line.get(line.size() - 1);
            double gap = prev != null && prev.spaceAfter ? space : 0;

            // Only wrap where there's a space: runs in different colors inside one word stay together.
            if (w.breakBefore || (prev != null && prev.spaceAfter && used + gap + w.width > width)) {
                lines.add(line);
                line = new ArrayList<>();
                used = 0;
                gap = 0;
            }
            line.add(w);
            used += gap + w.width;
        }
        if (!line.isEmpty()) lines.add(line);
    }

    private List<Word> split(String s, UiRenderer r, double fs) {
        List<Word> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        boolean highlight = false, breakBefore = false;
        int i = 0;

        while (i < s.length()) {
            char c = s.charAt(i);
            boolean marker = s.startsWith(HIGHLIGHT, i) || s.startsWith(DEFAULT, i);

            if (c == ' ' || c == '\n' || marker) {
                if (!word.isEmpty()) {
                    words.add(new Word(word.toString(), highlight, r.textWidth(word.toString(), fs, weight), c == ' ', breakBefore));
                    word.setLength(0);
                    breakBefore = false;
                } else if (c == ' ' && !words.isEmpty()) {
                    Word last = words.remove(words.size() - 1);
                    words.add(new Word(last.text, last.highlight, last.width, true, last.breakBefore));
                }

                if (s.startsWith(HIGHLIGHT, i)) {
                    highlight = true;
                    i += HIGHLIGHT.length();
                } else if (s.startsWith(DEFAULT, i)) {
                    highlight = false;
                    i += DEFAULT.length();
                } else {
                    if (c == '\n') breakBefore = true;
                    i++;
                }
                continue;
            }

            word.append(c);
            i++;
        }

        if (!word.isEmpty()) words.add(new Word(word.toString(), highlight, r.textWidth(word.toString(), fs, weight), false, breakBefore));
        return words;
    }

    @Override
    protected void draw(UiRenderer r) {
        Theme t = theme();
        double fs = fontSize(), lh = r.lineHeight(fs, weight);
        Color base = color != null ? color.apply(t) : t.textDim;
        double ly = y;

        for (List<Word> line : lines) {
            double lx = x;
            for (Word w : line) {
                r.text(w.text, lx, ly, fs, weight, w.highlight ? t.accent2 : base);
                lx += w.width + (w.spaceAfter ? space : 0);
            }
            ly += lh + LINE_GAP;
        }
    }
}
