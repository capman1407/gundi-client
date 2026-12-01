package com.gundi.client.ui.features.search;

/**
 * Fuzzy matching for search: every letter of the query has to appear in the text, in order, but not necessarily
 * next to each other. Matches score higher when the letters are together, start words, or start the text.
 * Case and spaces are ignored.
 */
public final class FuzzyMatch {
    private static final int NO_MATCH = Integer.MIN_VALUE;
    private static final int SUBSTRING = 120, STARTS_TEXT = 60, WORD_START = 14, CONSECUTIVE = 10, LETTER = 4, GAP_PENALTY = 1;
    private static final int MAX_LEADING_PENALTY = 12;

    private FuzzyMatch() {}

    /** True when {@link #score} found a match. */
    public static boolean matched(int score) {
        return score != NO_MATCH;
    }

    /**
     * Scores {@code text} against {@code query} (already lowercase, without spaces). Writes the matched character
     * indices into {@code positions}, which must be at least as long as the query.
     *
     * @return the score, or a value for which {@link #matched} is false
     */
    public static int score(String text, String query, int[] positions) {
        int qn = query.length();
        if (qn == 0) return 0;
        if (qn > text.length()) return NO_MATCH;

        int substring = substringScore(text, query, positions);
        if (substring != NO_MATCH) return substring;

        // Jumping ahead to word starts can strand later letters; then plain left-to-right matching is tried.
        int scattered = scatteredScore(text, query, positions, true);
        return matched(scattered) ? scattered : scatteredScore(text, query, positions, false);
    }

    /** Letters in order, preferring (if asked) the start of a word when the next letter appears at one. */
    private static int scatteredScore(String text, String query, int[] positions, boolean preferWordStarts) {
        int qn = query.length();
        int score = 0, last = -1;
        for (int q = 0; q < qn; q++) {
            char c = query.charAt(q);
            int found = -1, wordStart = -1;

            for (int i = last + 1; i < text.length(); i++) {
                if (Character.toLowerCase(text.charAt(i)) != c) continue;
                if (found == -1) found = i;
                if (preferWordStarts && isWordStart(text, i)) {
                    wordStart = i;
                    break;
                }
                // Next to the previous match beats jumping to a later word start.
                if (i == last + 1) break;
            }

            if (found == -1) return NO_MATCH;
            int i = wordStart != -1 && found != last + 1 ? wordStart : found;

            score += LETTER;
            if (i == last + 1) score += CONSECUTIVE;
            if (isWordStart(text, i)) score += WORD_START;
            if (last >= 0) score -= (i - last - 1) * GAP_PENALTY;
            else score -= Math.min(MAX_LEADING_PENALTY, i);

            positions[q] = i;
            last = i;
        }

        return score;
    }

    /** The query as one run of letters (spaces in the text skipped), scored higher than any scattered match. */
    private static int substringScore(String text, String query, int[] positions) {
        int n = text.length(), qn = query.length();

        for (int start = 0; start < n; start++) {
            if (Character.toLowerCase(text.charAt(start)) != query.charAt(0)) continue;

            int q = 0, i = start;
            while (i < n && q < qn) {
                char c = Character.toLowerCase(text.charAt(i));
                if (c == query.charAt(q)) positions[q++] = i;
                else if (c != ' ') break;
                i++;
            }
            if (q < qn) continue;

            int score = SUBSTRING + qn * LETTER;
            if (start == 0) score += STARTS_TEXT;
            else if (isWordStart(text, start)) score += WORD_START * 2;
            // Shorter texts are closer matches.
            return score - (n - qn);
        }

        return NO_MATCH;
    }

    private static boolean isWordStart(String text, int i) {
        if (i == 0) return true;
        char prev = text.charAt(i - 1), c = text.charAt(i);
        if (prev == ' ' || prev == '-' || prev == '_' || prev == '.') return true;
        return Character.isUpperCase(c) && Character.isLowerCase(prev);
    }

    /** Lowercases the query and drops spaces. */
    public static String normalize(String query) {
        StringBuilder sb = new StringBuilder(query.length());
        for (int i = 0; i < query.length(); i++) {
            char c = query.charAt(i);
            if (c != ' ') sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }
}
