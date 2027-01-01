package com.garethevans.church.opensongtablet.setprocessing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SetCapoTest {

    @Test
    public void emptySetCapoDoesNotReplaceTheSongCapo() {
        assertEquals("2", SetCapo.capoForDisplay("2", ""));
        assertEquals("2", SetCapo.capoForDisplay("", "2"));
        assertEquals("2", SetCapo.capoForDisplay(null, "2"));
        assertEquals("", SetCapo.capoForDisplay("", ""));
        assertEquals("", SetCapo.capoForDisplay("0", ""));
    }

    @Test
    public void indexedSongDoesNotReadTheFileWhenCapoIsEmpty() {
        assertFalse(SetCapo.needsSongFile(true));
        assertTrue(SetCapo.needsSongFile(false));

        int songs = 50;
        int oldFileReads = 0;
        long oldStarted = System.nanoTime();
        for (int i = 0; i < songs; i++) {
            // Previous rule: an empty database capo still opened the song file.
            String databaseCapo = "";
            if (!SetCapo.isPresent(databaseCapo)) {
                oldFileReads++;
            }
        }
        long oldMs = (System.nanoTime() - oldStarted) / 1_000_000L;

        int fileReads = 0;
        long started = System.nanoTime();
        for (int i = 0; i < songs; i++) {
            boolean songInDatabase = true;
            String databaseCapo = "";
            if (SetCapo.needsSongFile(songInDatabase)) {
                fileReads++;
            } else {
                SetCapo.capoForDisplay("", databaseCapo);
            }
        }
        long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
        System.out.println("set capo lookup songs=" + songs
                + " beforeFileReads=" + oldFileReads + " beforeMs=" + oldMs
                + " afterFileReads=" + fileReads + " afterMs=" + elapsedMs);
        assertEquals(50, oldFileReads);
        assertEquals(0, fileReads);
    }

    @Test
    public void prefCapoIsWrittenAndRead() {
        assertEquals(" prefCapo=\"4\"", SetCapo.prefCapoAttribute("4"));
        assertEquals("", SetCapo.prefCapoAttribute(""));
        assertEquals("4", SetCapo.readPrefCapoAttribute(
                "<slide_group name=\"Song\" type=\"song\" path=\"/\" prefKey=\"E\" prefCapo=\"4\"/>"));
        assertEquals("", SetCapo.readPrefCapoAttribute(
                "<slide_group name=\"Song\" type=\"song\" path=\"/\" prefKey=\"E\"/>"));
    }

    @Test
    public void missingPrefCapoFallsBackToTheSongCapo() {
        assertEquals("2", SetCapo.capoForSet("", "2"));
        assertEquals("2", SetCapo.capoForSet(null, "2"));
        assertEquals("", SetCapo.capoForSet("", ""));
    }

    @Test
    public void prefCapoOverridesTheSongCapoAfterTransposition() {
        assertEquals("4", SetCapo.capoForSet("4", "2"));
        String transposedCache = "<song><key>E</key><capo print=\"false\">4</capo><lyrics>.C</lyrics></song>";
        String songCapoCache = "<song><key>E</key><capo print=\"false\">2</capo><lyrics>.C</lyrics></song>";
        assertTrue(SetCapo.cacheKeepsCapo(transposedCache, SetCapo.capoForSet("4", "2")));
        assertFalse(SetCapo.cacheKeepsCapo(songCapoCache, SetCapo.capoForSet("4", "2")));
    }

    @Test
    public void prefCapoSurvivesTheCurrentSetStorage() {
        String stored = "$**_Band/Song_***E***_" + SetCapo.preferenceCapoToken("4") + "_**$";
        assertEquals("4", SetCapo.preferenceCapo(stored));
        assertEquals("$**_Band/Song_***E***__**$", SetCapo.stripPreferenceCapo(stored));

        String oldFormat = "$**_Band/Song_***E***__**$";
        assertEquals("", SetCapo.preferenceCapo(oldFormat));
        assertEquals(oldFormat, SetCapo.stripPreferenceCapo(oldFormat));
    }

    @Test
    public void cacheWithoutTheSongCapoMustBeRebuilt() {
        String withCapo = "<song><key>D</key><capo print=\"false\">2</capo><lyrics>.G</lyrics></song>";
        String withoutCapo = "<song><key>D</key><capo print=\"\"></capo><lyrics>.G</lyrics></song>";
        assertEquals("2", SetCapo.storedCapo(withCapo));
        assertTrue(SetCapo.cacheKeepsCapo(withCapo, "2"));
        assertFalse(SetCapo.cacheKeepsCapo(withoutCapo, "2"));
        assertTrue(SetCapo.cacheKeepsCapo(withoutCapo, ""));
    }
}
