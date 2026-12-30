package com.garethevans.church.opensongtablet.songprocessing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ShortLineMergerTest {

    @Test
    public void chordColumnsStayOverTheSameSyllables() {
        String input = ""
                + ".G     C\n"
                + " Hello world\n"
                + ".D     G\n"
                + " This is a test";
        String merged = ShortLineMerger.merge(input, 60);
        assertEquals(""
                + ".G     C     D     G\n"
                + " Hello world This is a test", merged);

        String[] lines = merged.split("\n", -1);
        assertEquals('D', lines[0].charAt(lines[1].indexOf('T')));
        // Original second line ".D     G" / " This is a test": G is at column 7.
        int gColumn = 12 + 7;
        assertEquals('G', lines[0].charAt(gColumn));
        assertEquals('s', lines[1].charAt(gColumn));
        assertEquals('G', lines[0].charAt(lines[1].indexOf('H')));
        assertEquals('C', lines[0].charAt(lines[1].indexOf('w')));
    }

    @Test
    public void firstChordLineLongerThanLyricPadsTheLyric() {
        String input = ""
                + ".G          Cmaj7\n"
                + " Hello\n"
                + ".D\n"
                + " World";
        String merged = ShortLineMerger.merge(input, 60);
        String[] lines = merged.split("\n", -1);
        assertEquals(2, lines.length);
        assertTrue(lines[0].startsWith(".G          Cmaj7"));
        assertTrue(lines[1].startsWith(" Hello"));
        int dAt = lines[0].indexOf('D');
        int worldAt = lines[1].indexOf('W');
        assertEquals(worldAt, dAt);
        assertTrue("chords must not overlap", dAt >= ".G          Cmaj7".length());
    }

    @Test
    public void sectionHeadingsAreNeverCrossed() {
        String input = ""
                + "[V1]\n"
                + " Short one\n"
                + " Short two\n"
                + "[C]\n"
                + " Short three\n"
                + " Short four";
        String merged = ShortLineMerger.merge(input, 60);
        assertEquals(""
                + "[V1]\n"
                + " Short one Short two\n"
                + "[C]\n"
                + " Short three Short four", merged);
    }

    @Test
    public void blankLinesSplitBlocks() {
        String input = ""
                + " Short one\n"
                + " Short two\n"
                + "\n"
                + " Short three\n"
                + " Short four";
        String merged = ShortLineMerger.merge(input, 60);
        assertEquals(""
                + " Short one Short two\n"
                + "\n"
                + " Short three Short four", merged);
    }

    @Test
    public void commentLinesAreNeverMerged() {
        String input = ""
                + " Short one\n"
                + ";a comment\n"
                + " Short two\n"
                + " Short three";
        String merged = ShortLineMerger.merge(input, 60);
        assertEquals(""
                + " Short one\n"
                + ";a comment\n"
                + " Short two Short three", merged);
    }

    @Test
    public void pageAndColumnMarkersAreNeverCrossed() {
        String input = ""
                + " Short one\n"
                + " Short two\n"
                + "---\n"
                + " Short three\n"
                + "-!!\n"
                + " Short four\n"
                + "!--\n"
                + " Short five";
        String merged = ShortLineMerger.merge(input, 60);
        assertEquals(""
                + " Short one Short two\n"
                + "---\n"
                + " Short three\n"
                + "-!!\n"
                + " Short four\n"
                + "!--\n"
                + " Short five", merged);
    }

    @Test
    public void oddLeftoverLineStaysUnchanged() {
        String input = ""
                + " Line one\n"
                + " Line two\n"
                + " Line three";
        String merged = ShortLineMerger.merge(input, 60);
        assertEquals(""
                + " Line one Line two\n"
                + " Line three", merged);
    }

    @Test
    public void lyricOnlyLinesJoinWithASpace() {
        String input = ""
                + " Hello\n"
                + " World";
        assertEquals(" Hello World", ShortLineMerger.merge(input, 60));
    }

    @Test
    public void mixedChordAndPlainLinesKeepChordColumns() {
        String withThenWithout = ""
                + ".G    C\n"
                + " Hello\n"
                + " World";
        // ".G    C" is longer than " Hello", so the lyric line is padded before joining.
        assertEquals(""
                + ".G    C\n"
                + " Hello  World", ShortLineMerger.merge(withThenWithout, 60));

        String withoutThenWith = ""
                + " Hello\n"
                + ".G    C\n"
                + " World";
        String merged = ShortLineMerger.merge(withoutThenWith, 60);
        String[] lines = merged.split("\n", -1);
        assertEquals(2, lines.length);
        assertEquals('G', lines[0].charAt(lines[1].indexOf('W')));
        assertEquals(" Hello World", lines[1]);
    }

    @Test
    public void pairingIsAlwaysOneTwoThenThreeFour() {
        String input = ""
                + " One\n"
                + " Two\n"
                + " Three\n"
                + " Four";
        assertEquals(""
                + " One Two\n"
                + " Three Four", ShortLineMerger.merge(input, 60));
    }

    @Test
    public void tooLongPairIsLeftAndTheNextPairContinues() {
        String input = ""
                + " This first line is already quite long indeed\n"
                + " And the second line is also long enough\n"
                + " Hi\n"
                + " There";
        String merged = ShortLineMerger.merge(input, 40);
        assertEquals(""
                + " This first line is already quite long indeed\n"
                + " And the second line is also long enough\n"
                + " Hi There", merged);
    }

    @Test
    public void maxLengthIncludesTheSeparator() {
        String input = ""
                + " 12345\n"
                + " 12345";
        // "12345" + " " + "12345" is 11 characters
        assertEquals(input, ShortLineMerger.merge(input, 10));
        assertEquals(" 12345 12345", ShortLineMerger.merge(input, 11));
    }

    @Test
    public void selectionOnlyMergesInsideTheMarkedRange() {
        String input = ""
                + "[V1]\n"
                + " Short one\n"
                + " Short two\n"
                + "[C]\n"
                + " Short three\n"
                + " Short four";
        int start = input.indexOf(" Short one");
        int end = input.indexOf("[C]");
        String merged = ShortLineMerger.merge(input, start, end, 60);
        assertEquals(""
                + "[V1]\n"
                + " Short one Short two\n"
                + "[C]\n"
                + " Short three\n"
                + " Short four", merged);
    }

    @Test
    public void emptySelectionMergesTheWholeSong() {
        String input = ""
                + " Short one\n"
                + " Short two";
        assertEquals(" Short one Short two", ShortLineMerger.merge(input, 4, 4, 60));
    }

    @Test
    public void defaultMaxLengthIsSixty() {
        assertEquals(60, ShortLineMerger.DEFAULT_MAX_LENGTH);
        String shortPair = " Hello\n World";
        assertEquals(" Hello World", ShortLineMerger.merge(shortPair, ShortLineMerger.DEFAULT_MAX_LENGTH));
    }

    @Test
    public void trailingNewlineIsPreserved() {
        String input = " Hello\n World\n";
        assertEquals(" Hello World\n", ShortLineMerger.merge(input, 60));
    }

    @Test
    public void chordLineWithoutFollowingLyricIsLeftAlone() {
        String input = ""
                + ".G C\n"
                + "[V1]\n"
                + " Hello\n"
                + " World";
        assertEquals(""
                + ".G C\n"
                + "[V1]\n"
                + " Hello World", ShortLineMerger.merge(input, 60));
    }

    @Test
    public void clampKeepsThePreferenceInRange() {
        assertEquals(ShortLineMerger.MIN_MAX_LENGTH, ShortLineMerger.clampMaxLength(1));
        assertEquals(ShortLineMerger.MAX_MAX_LENGTH, ShortLineMerger.clampMaxLength(999));
        assertEquals(60, ShortLineMerger.clampMaxLength(60));
    }

    @Test
    public void unchangedWhenNothingIsShortEnough() {
        String input = ""
                + " This line is deliberately longer than the limit set here\n"
                + " And so is this second line which also exceeds it";
        assertEquals(input, ShortLineMerger.merge(input, 20));
        assertFalse(ShortLineMerger.merge(input, 20).contains("here And"));
        assertTrue(ShortLineMerger.isBoundary("[V1]"));
        assertTrue(ShortLineMerger.isBoundary("---"));
        assertTrue(ShortLineMerger.isBoundary(";comment"));
        assertTrue(ShortLineMerger.isBoundary(""));
    }
}
