package com.garethevans.church.opensongtablet.setprocessing;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SetKeyStarTest {

    @Test
    public void differentKeysAreTransposedInTheSet() {
        assertTrue(SetKeyStar.isTransposedInSet("E", "A"));
        assertTrue(SetKeyStar.isTransposedInSet("Em", "E"));
    }

    @Test
    public void emptyKeysAreNotTreatedAsTransposed() {
        assertFalse(SetKeyStar.isTransposedInSet("", "A"));
        assertFalse(SetKeyStar.isTransposedInSet("E", ""));
        assertFalse(SetKeyStar.isTransposedInSet(null, "A"));
        assertFalse(SetKeyStar.isTransposedInSet("E", null));
    }

    @Test
    public void enharmonicKeysAreTheSameKey() {
        assertFalse(SetKeyStar.isTransposedInSet("C#", "Db"));
        assertFalse(SetKeyStar.isTransposedInSet("Db", "C#"));
        assertFalse(SetKeyStar.isTransposedInSet("A", "A"));
        assertFalse(SetKeyStar.isTransposedInSet("C#m", "Dbm"));
    }
}
