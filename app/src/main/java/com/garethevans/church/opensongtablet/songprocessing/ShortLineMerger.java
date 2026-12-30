package com.garethevans.church.opensongtablet.songprocessing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Joins consecutive short lyric lines in OpenSong format.
 * Chord lines start with '.', lyric lines start with a space, and columns stay aligned
 * so each chord remains over the same syllable.
 *
 * Pairing inside a block uses dynamic programming over adjacent units. A unit is a
 * chord+lyric pair or a lyric-only line. Only two units may be joined; a merged line
 * is never joined again.
 *
 * Score, compared lexicographically (higher is better):
 * 1. Number of merges. This stays the primary objective, so a join after a sentence
 *    end is taken only when it does not reduce the number of merges.
 * 2. Punctuation score of the chosen pairs. A first line that ends with a comma
 *    scores 2, a first line with no sentence punctuation scores 1, and a first line
 *    that ends with . ! ? : ; scores 0. Closing quotes and brackets after that
 *    punctuation are ignored. Sentence-end joins are allowed, just ranked lower.
 * 3. Balance: the negative sum of absolute lyric-length differences of the chosen
 *    pairs, so equally good pairings prefer more even line lengths.
 *
 * Manual overrides: FORCE_JOIN consumes both units when the pair still fits the
 * maximum length. FORCE_SPLIT forbids that boundary. Remaining free boundaries are
 * filled by the same DP.
 */
public final class ShortLineMerger {

    public static final int DEFAULT_MAX_LENGTH = 60;
    public static final int MIN_MAX_LENGTH = 10;
    public static final int MAX_MAX_LENGTH = 200;
    public static final String SEPARATOR = " ";

    public static final int OVERRIDE_AUTO = 0;
    public static final int OVERRIDE_FORCE_JOIN = 1;
    public static final int OVERRIDE_FORCE_SPLIT = 2;

    public static final int JOIN_AVAILABLE = 0;
    public static final int JOIN_TOO_LONG = 1;
    public static final int JOIN_BLOCKED_BY_FORCED = 2;

    private ShortLineMerger() {}

    public static int clampMaxLength(int maxLength) {
        if (maxLength < MIN_MAX_LENGTH) {
            return MIN_MAX_LENGTH;
        }
        if (maxLength > MAX_MAX_LENGTH) {
            return MAX_MAX_LENGTH;
        }
        return maxLength;
    }

    public static String merge(String lyrics, int maxLength) {
        return plan(lyrics, maxLength, null).mergedLyrics;
    }

    /**
     * Merge short lines in the whole song, or only inside {@code start}..{@code end}
     * when that range is a real selection. The range is expanded to whole lines.
     */
    public static String merge(String lyrics, int start, int end, int maxLength) {
        return plan(lyrics, start, end, maxLength, null).mergedLyrics;
    }

    public static SongPlan plan(String lyrics, int maxLength, Map<Integer, Integer> overrides) {
        if (lyrics == null || lyrics.isEmpty()) {
            return SongPlan.empty(lyrics == null ? "" : lyrics);
        }
        return planLines(lyrics, clampMaxLength(maxLength), overrides);
    }

    public static SongPlan plan(String lyrics, int start, int end, int maxLength,
                                Map<Integer, Integer> overrides) {
        if (lyrics == null || lyrics.isEmpty()) {
            return SongPlan.empty(lyrics == null ? "" : lyrics);
        }
        int limit = clampMaxLength(maxLength);
        int length = lyrics.length();
        int from = Math.max(0, Math.min(start, length));
        int to = Math.max(0, Math.min(end, length));
        if (to < from) {
            int swap = from;
            from = to;
            to = swap;
        }
        if (from == to) {
            return planLines(lyrics, limit, overrides);
        }
        int lineStart = from == 0 ? 0 : lyrics.lastIndexOf('\n', from - 1) + 1;
        int lineEnd;
        if (to > 0 && lyrics.charAt(to - 1) == '\n') {
            lineEnd = to;
        } else {
            int nextBreak = lyrics.indexOf('\n', to);
            lineEnd = nextBreak < 0 ? length : nextBreak;
        }
        String prefix = lyrics.substring(0, lineStart);
        String selected = lyrics.substring(lineStart, lineEnd);
        String suffix = lyrics.substring(lineEnd);
        boolean selectedEndsWithNewline = selected.endsWith("\n");
        SongPlan selectedPlan = planLines(
                selectedEndsWithNewline ? selected.substring(0, selected.length() - 1) : selected,
                limit, overrides);
        String mergedSelected = selectedPlan.mergedLyrics;
        if (selectedEndsWithNewline) {
            mergedSelected = mergedSelected + "\n";
        }
        return new SongPlan(prefix + mergedSelected + suffix, selectedPlan.items, selectedPlan.boundaries);
    }

    /**
     * Drop forced joins that no longer fit after the maximum length changes.
     * Forced splits stay in place.
     */
    public static Map<Integer, Integer> keepValidOverrides(String lyrics, int start, int end,
                                                           int maxLength,
                                                           Map<Integer, Integer> overrides) {
        Map<Integer, Integer> kept = new HashMap<>();
        if (overrides == null || overrides.isEmpty()) {
            return kept;
        }
        SongPlan plan = plan(lyrics, start, end, maxLength, Collections.<Integer, Integer>emptyMap());
        int limit = clampMaxLength(maxLength);
        for (Map.Entry<Integer, Integer> entry : overrides.entrySet()) {
            int boundary = entry.getKey();
            int value = entry.getValue() == null ? OVERRIDE_AUTO : entry.getValue();
            if (value == OVERRIDE_FORCE_SPLIT) {
                kept.put(boundary, OVERRIDE_FORCE_SPLIT);
            } else if (value == OVERRIDE_FORCE_JOIN && canForceJoin(plan, boundary, limit)) {
                kept.put(boundary, OVERRIDE_FORCE_JOIN);
            }
        }
        return kept;
    }

    static SongPlan planLines(String lyrics, int maxLength, Map<Integer, Integer> overrides) {
        String[] rawLines = lyrics.split("\n", -1);
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String rawLine : rawLines) {
            lines.add(ChordLyricSpacing.repairChordLineMarker(
                    ChordLyricSpacing.normalizeAlignmentWhitespace(rawLine)));
        }

        List<PreviewItem> items = new ArrayList<>();
        List<Boundary> boundaries = new ArrayList<>();
        List<String> out = new ArrayList<>();
        int i = 0;
        int unitIndex = 0;
        while (i < lines.size()) {
            if (isBoundary(lines.get(i))) {
                items.add(PreviewItem.raw(lines.get(i)));
                out.add(lines.get(i));
                i++;
                continue;
            }
            List<Unit> units = new ArrayList<>();
            int blockStartUnit = unitIndex;
            while (i < lines.size() && !isBoundary(lines.get(i))) {
                String line = lines.get(i);
                if (isChordLine(line)) {
                    if (i + 1 < lines.size() && isLyricLine(lines.get(i + 1))) {
                        units.add(new Unit(line, lines.get(i + 1)));
                        i += 2;
                    } else {
                        unitIndex = flushBlock(units, blockStartUnit, maxLength, overrides, items, boundaries, out);
                        items.add(PreviewItem.raw(line));
                        out.add(line);
                        i++;
                        blockStartUnit = unitIndex;
                    }
                } else {
                    units.add(new Unit(null, asLyricLine(line)));
                    i++;
                }
            }
            unitIndex = flushBlock(units, blockStartUnit, maxLength, overrides, items, boundaries, out);
        }
        return new SongPlan(joinLines(out), items, boundaries);
    }

    private static int flushBlock(List<Unit> units, int blockStartUnit, int maxLength,
                                  Map<Integer, Integer> overrides, List<PreviewItem> items,
                                  List<Boundary> boundaries, List<String> out) {
        boolean[] join = chooseJoins(units, maxLength, overrides, blockStartUnit);
        int i = 0;
        while (i < units.size()) {
            int global = blockStartUnit + i;
            if (i + 1 < units.size() && join[i]) {
                Unit merged = mergeUnits(units.get(i), units.get(i + 1));
                items.add(PreviewItem.unit(merged, global, true));
                appendUnit(out, merged);
                boundaries.add(new Boundary(global, true, canMerge(units.get(i), units.get(i + 1), maxLength),
                        overrideOf(overrides, global)));
                i += 2;
            } else {
                items.add(PreviewItem.unit(units.get(i), global, false));
                appendUnit(out, units.get(i));
                if (i + 1 < units.size()) {
                    boundaries.add(new Boundary(global, false,
                            canMerge(units.get(i), units.get(i + 1), maxLength),
                            overrideOf(overrides, global)));
                }
                i++;
            }
        }
        int nextUnit = blockStartUnit + units.size();
        units.clear();
        return nextUnit;
    }

    /**
     * Choose a maximum set of non-overlapping adjacent pairs, then break ties by
     * punctuation and balance. {@code join[i]} means unit i is merged with unit i+1.
     */
    static boolean[] chooseJoins(List<Unit> units, int maxLength, Map<Integer, Integer> overrides,
                                 int blockStartUnit) {
        int n = units.size();
        boolean[] join = new boolean[Math.max(0, n - 1)];
        if (n < 2) {
            return join;
        }
        Score[] best = new Score[n + 1];
        int[] decision = new int[n];
        best[n] = Score.ZERO;
        best[n - 1] = Score.ZERO;
        decision[n - 1] = 0;
        for (int i = n - 2; i >= 0; i--) {
            int override = overrideOf(overrides, blockStartUnit + i);
            boolean fits = canMerge(units.get(i), units.get(i + 1), maxLength);
            Score skip = best[i + 1];
            Score take = null;
            if (fits && override != OVERRIDE_FORCE_SPLIT) {
                take = pairScore(units.get(i), units.get(i + 1)).plus(best[i + 2]);
            }
            boolean nextForced = i + 2 < n
                    && overrideOf(overrides, blockStartUnit + i + 1) == OVERRIDE_FORCE_JOIN
                    && canMerge(units.get(i + 1), units.get(i + 2), maxLength);
            // A forced join owns both of its units. An automatic neighbour join
            // must give way, otherwise reconstruction would consume the unit first.
            if (nextForced) {
                best[i] = skip;
                decision[i] = 0;
            } else if (override == OVERRIDE_FORCE_JOIN && fits) {
                best[i] = take;
                decision[i] = 1;
            } else if (take != null && take.compareTo(skip) > 0) {
                best[i] = take;
                decision[i] = 1;
            } else {
                best[i] = skip;
                decision[i] = 0;
            }
        }
        int i = 0;
        while (i < n - 1) {
            if (decision[i] == 1) {
                join[i] = true;
                i += 2;
            } else {
                i++;
            }
        }
        return join;
    }

    static Score pairScore(Unit first, Unit second) {
        int punctuation = punctuationScore(first.lyric);
        int balance = -Math.abs(lyricContent(first.lyric).length() - lyricContent(second.lyric).length());
        return new Score(1, punctuation, balance);
    }

    /**
     * 2 if the line ends with a comma, 1 if it has no sentence punctuation,
     * 0 if it ends with . ! ? : ; after closing quotes or brackets.
     */
    public static int punctuationScore(String lyricLine) {
        String text = rtrim(lyricContent(lyricLine));
        while (!text.isEmpty() && isClosingMark(text.charAt(text.length() - 1))) {
            text = rtrim(text.substring(0, text.length() - 1));
        }
        if (text.isEmpty()) {
            return 1;
        }
        char last = text.charAt(text.length() - 1);
        if (last == ',') {
            return 2;
        }
        if (last == '.' || last == '!' || last == '?' || last == ':' || last == ';') {
            return 0;
        }
        return 1;
    }

    private static boolean isClosingMark(char c) {
        return c == '"' || c == '\'' || c == ')' || c == ']' || c == '}'
                || c == '»' || c == '“' || c == '”' || c == '‘' || c == '’';
    }

    private static String rtrim(String text) {
        int end = text.length();
        while (end > 0 && text.charAt(end - 1) <= ' ') {
            end--;
        }
        return text.substring(0, end);
    }

    static boolean canMerge(Unit first, Unit second, int maxLength) {
        int combined = lyricContent(first.lyric).length()
                + SEPARATOR.length()
                + lyricContent(second.lyric).length();
        return combined <= maxLength;
    }

    static Unit mergeUnits(Unit first, Unit second) {
        String lyric1 = first.lyric;
        String chord1 = first.chord;
        if (chord1 != null && chord1.length() > lyric1.length()) {
            lyric1 = padRight(lyric1, chord1.length());
        }
        String joinedLyric = joinLyrics(lyric1, second.lyric);
        int offset = lyric1.length() + SEPARATOR.length();

        if (chord1 != null && second.chord != null) {
            String mergedChord = padRight(chord1, offset) + stripChordMarker(second.chord);
            return new Unit(mergedChord, joinedLyric);
        }
        if (chord1 != null) {
            return new Unit(chord1, joinedLyric);
        }
        if (second.chord != null) {
            String mergedChord = padRight(".", offset) + stripChordMarker(second.chord);
            return new Unit(mergedChord, joinedLyric);
        }
        return new Unit(null, joinedLyric);
    }

    static String joinLyrics(String firstLyric, String secondLyric) {
        return asLyricLine(lyricContent(firstLyric) + SEPARATOR + lyricContent(secondLyric));
    }

    static String lyricContent(String lyricLine) {
        if (lyricLine == null || lyricLine.isEmpty()) {
            return "";
        }
        if (lyricLine.charAt(0) == ' ') {
            return lyricLine.substring(1);
        }
        return lyricLine;
    }

    static String asLyricLine(String line) {
        if (line == null || line.isEmpty()) {
            return " ";
        }
        if (line.charAt(0) == ' ') {
            return line;
        }
        return " " + line;
    }

    private static String stripChordMarker(String chordLine) {
        if (chordLine == null || chordLine.isEmpty()) {
            return "";
        }
        if (chordLine.charAt(0) == '.') {
            return chordLine.substring(1);
        }
        return chordLine;
    }

    static boolean isChordLine(String line) {
        return line != null && !line.isEmpty() && line.charAt(0) == '.';
    }

    static boolean isLyricLine(String line) {
        return line != null && !isBoundary(line) && !isChordLine(line);
    }

    static boolean isBoundary(String line) {
        if (line == null) {
            return true;
        }
        String trimmed = line.trim();
        if (trimmed.isEmpty()) {
            return true;
        }
        if (line.startsWith("[") || trimmed.startsWith("[")) {
            return true;
        }
        if (line.startsWith(";") || trimmed.startsWith(";")) {
            return true;
        }
        if (line.startsWith("˄") || trimmed.startsWith("˄")) {
            return true;
        }
        return isBreakMarker(trimmed);
    }

    static boolean isBreakMarker(String trimmed) {
        if (trimmed.equals("---") || trimmed.equals("-!!") || trimmed.equals("!--")
                || trimmed.equals("||-") || trimmed.equals("-!-")) {
            return true;
        }
        if (trimmed.length() >= 2) {
            boolean onlyMarkers = true;
            for (int i = 0; i < trimmed.length(); i++) {
                char c = trimmed.charAt(i);
                if (c != '-' && c != '!') {
                    onlyMarkers = false;
                    break;
                }
            }
            if (onlyMarkers) {
                return true;
            }
        }
        return false;
    }

    private static void appendUnit(List<String> out, Unit unit) {
        if (unit.chord != null) {
            out.add(unit.chord);
        }
        out.add(unit.lyric);
    }

    private static String joinLines(List<String> lines) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out.append('\n');
            }
            out.append(lines.get(i));
        }
        return out.toString();
    }

    static String padRight(String text, int length) {
        if (text == null) {
            text = "";
        }
        if (text.length() >= length) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text);
        while (sb.length() < length) {
            sb.append(' ');
        }
        return sb.toString();
    }

    private static int overrideOf(Map<Integer, Integer> overrides, int boundary) {
        if (overrides == null || !overrides.containsKey(boundary)) {
            return OVERRIDE_AUTO;
        }
        Integer value = overrides.get(boundary);
        return value == null ? OVERRIDE_AUTO : value;
    }

    private static boolean canForceJoin(SongPlan plan, int boundary, int maxLength) {
        for (Boundary item : plan.boundaries) {
            if (item.afterUnit == boundary) {
                return item.fits;
            }
        }
        return false;
    }

    /**
     * Whether the user may join this boundary in the current preview.
     * An automatic neighbour merge may be released. A user-forced neighbour merge
     * or a pair longer than the maximum cannot.
     */
    public static int joinReason(SongPlan plan, int afterUnit) {
        if (plan == null) {
            return JOIN_BLOCKED_BY_FORCED;
        }
        Boundary boundary = plan.boundaryAfter(afterUnit);
        if (boundary == null) {
            return JOIN_BLOCKED_BY_FORCED;
        }
        if (boundary.joined) {
            return JOIN_AVAILABLE;
        }
        if (!boundary.fits) {
            return JOIN_TOO_LONG;
        }
        Boundary previous = plan.boundaryAfter(afterUnit - 1);
        if (previous != null && previous.joined && previous.override == OVERRIDE_FORCE_JOIN) {
            return JOIN_BLOCKED_BY_FORCED;
        }
        Boundary next = plan.boundaryAfter(afterUnit + 1);
        if (next != null && next.joined && next.override == OVERRIDE_FORCE_JOIN) {
            return JOIN_BLOCKED_BY_FORCED;
        }
        return JOIN_AVAILABLE;
    }

    static final class Unit {
        final String chord;
        final String lyric;

        Unit(String chord, String lyric) {
            this.chord = chord;
            this.lyric = lyric;
        }

        String displayText() {
            if (chord == null) {
                return lyric;
            }
            return chord + "\n" + lyric;
        }
    }

    static final class Score implements Comparable<Score> {
        static final Score ZERO = new Score(0, 0, 0);
        final int merges;
        final int punctuation;
        final int balance;

        Score(int merges, int punctuation, int balance) {
            this.merges = merges;
            this.punctuation = punctuation;
            this.balance = balance;
        }

        Score plus(Score other) {
            return new Score(merges + other.merges, punctuation + other.punctuation, balance + other.balance);
        }

        @Override
        public int compareTo(Score other) {
            if (merges != other.merges) {
                return merges - other.merges;
            }
            if (punctuation != other.punctuation) {
                return punctuation - other.punctuation;
            }
            return balance - other.balance;
        }
    }

    public static final class Boundary {
        public final int afterUnit;
        public final boolean joined;
        public final boolean fits;
        public final int override;

        Boundary(int afterUnit, boolean joined, boolean fits, int override) {
            this.afterUnit = afterUnit;
            this.joined = joined;
            this.fits = fits;
            this.override = override;
        }
    }

    public static final class PreviewItem {
        public final String text;
        public final boolean raw;
        public final int unitIndex;
        public final boolean merged;

        private PreviewItem(String text, boolean raw, int unitIndex, boolean merged) {
            this.text = text;
            this.raw = raw;
            this.unitIndex = unitIndex;
            this.merged = merged;
        }

        static PreviewItem raw(String text) {
            return new PreviewItem(text, true, -1, false);
        }

        static PreviewItem unit(Unit unit, int unitIndex, boolean merged) {
            return new PreviewItem(unit.displayText(), false, unitIndex, merged);
        }
    }

    public static final class SongPlan {
        public final String mergedLyrics;
        public final List<PreviewItem> items;
        public final List<Boundary> boundaries;

        SongPlan(String mergedLyrics, List<PreviewItem> items, List<Boundary> boundaries) {
            this.mergedLyrics = mergedLyrics;
            this.items = items;
            this.boundaries = boundaries;
        }

        static SongPlan empty(String lyrics) {
            return new SongPlan(lyrics, new ArrayList<PreviewItem>(), new ArrayList<Boundary>());
        }

        public Boundary boundaryAfter(int unitIndex) {
            for (Boundary boundary : boundaries) {
                if (boundary.afterUnit == unitIndex) {
                    return boundary;
                }
            }
            return null;
        }
    }
}
