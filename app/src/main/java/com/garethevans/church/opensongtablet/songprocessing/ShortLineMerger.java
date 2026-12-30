package com.garethevans.church.opensongtablet.songprocessing;

import java.util.ArrayList;
import java.util.List;

/**
 * Joins consecutive short lyric lines in OpenSong format.
 * Chord lines start with '.', lyric lines start with a space, and columns stay aligned
 * so each chord remains over the same syllable.
 */
public final class ShortLineMerger {

    public static final int DEFAULT_MAX_LENGTH = 60;
    public static final int MIN_MAX_LENGTH = 10;
    public static final int MAX_MAX_LENGTH = 200;
    public static final String SEPARATOR = " ";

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
        if (lyrics == null || lyrics.isEmpty()) {
            return lyrics == null ? "" : lyrics;
        }
        return mergeLines(lyrics, clampMaxLength(maxLength));
    }

    /**
     * Merge short lines in the whole song, or only inside {@code start}..{@code end}
     * when that range is a real selection. The range is expanded to whole lines.
     */
    public static String merge(String lyrics, int start, int end, int maxLength) {
        if (lyrics == null || lyrics.isEmpty()) {
            return lyrics == null ? "" : lyrics;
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
            return mergeLines(lyrics, limit);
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
        String mergedSelected = mergeLines(
                selectedEndsWithNewline ? selected.substring(0, selected.length() - 1) : selected,
                limit);
        if (selectedEndsWithNewline) {
            mergedSelected = mergedSelected + "\n";
        }
        return prefix + mergedSelected + suffix;
    }

    static String mergeLines(String lyrics, int maxLength) {
        String[] rawLines = lyrics.split("\n", -1);
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String rawLine : rawLines) {
            lines.add(ChordLyricSpacing.repairChordLineMarker(
                    ChordLyricSpacing.normalizeAlignmentWhitespace(rawLine)));
        }

        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < lines.size()) {
            if (isBoundary(lines.get(i))) {
                out.add(lines.get(i));
                i++;
                continue;
            }
            List<Unit> units = new ArrayList<>();
            while (i < lines.size() && !isBoundary(lines.get(i))) {
                String line = lines.get(i);
                if (isChordLine(line)) {
                    if (i + 1 < lines.size() && isLyricLine(lines.get(i + 1))) {
                        units.add(new Unit(line, lines.get(i + 1)));
                        i += 2;
                    } else {
                        flushUnits(units, out, maxLength);
                        out.add(line);
                        i++;
                    }
                } else {
                    units.add(new Unit(null, asLyricLine(line)));
                    i++;
                }
            }
            flushUnits(units, out, maxLength);
        }
        return joinLines(out);
    }

    private static void flushUnits(List<Unit> units, List<String> out, int maxLength) {
        int i = 0;
        while (i < units.size()) {
            if (i + 1 < units.size()) {
                // Always consider pairs 1+2, 3+4, ... even when a pair is too long.
                if (canMerge(units.get(i), units.get(i + 1), maxLength)) {
                    appendUnit(out, mergeUnits(units.get(i), units.get(i + 1)));
                } else {
                    appendUnit(out, units.get(i));
                    appendUnit(out, units.get(i + 1));
                }
                i += 2;
            } else {
                appendUnit(out, units.get(i));
                i++;
            }
        }
        units.clear();
    }

    private static boolean canMerge(Unit first, Unit second, int maxLength) {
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
        if (line == null || isBoundary(line) || isChordLine(line)) {
            return false;
        }
        return true;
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

    static final class Unit {
        final String chord;
        final String lyric;

        Unit(String chord, String lyric) {
            this.chord = chord;
            this.lyric = lyric;
        }
    }
}
