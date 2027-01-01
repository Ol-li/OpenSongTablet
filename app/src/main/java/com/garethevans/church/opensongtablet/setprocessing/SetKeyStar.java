package com.garethevans.church.opensongtablet.setprocessing;

/**
 * A set item is transposed when its preferred key differs from the song key.
 * An empty preferred key or an empty song key is not treated as transposed.
 * Enharmonic spellings such as C# and Db are the same key.
 */
public final class SetKeyStar {

    private SetKeyStar() {
    }

    public static boolean isTransposedInSet(String prefKey, String songKey) {
        String pref = normalize(prefKey);
        String song = normalize(songKey);
        if (pref.isEmpty() || song.isEmpty()) {
            return false;
        }
        return !pref.equals(song);
    }

    public static String normalize(String key) {
        if (key == null) {
            return "";
        }
        String cleaned = key.trim();
        if (cleaned.isEmpty() || cleaned.equals("null")) {
            return "";
        }
        boolean minor = cleaned.endsWith("m") && cleaned.length() > 1;
        String root = minor ? cleaned.substring(0, cleaned.length() - 1) : cleaned;
        int pitch = pitchClass(root);
        if (pitch < 0) {
            return cleaned;
        }
        return pitch + (minor ? "m" : "");
    }

    static int pitchClass(String key) {
        switch (key) {
            case "C":
            case "B#":
                return 0;
            case "C#":
            case "Db":
                return 1;
            case "D":
                return 2;
            case "D#":
            case "Eb":
                return 3;
            case "E":
            case "Fb":
                return 4;
            case "F":
            case "E#":
                return 5;
            case "F#":
            case "Gb":
                return 6;
            case "G":
                return 7;
            case "G#":
            case "Ab":
                return 8;
            case "A":
                return 9;
            case "A#":
            case "Bb":
                return 10;
            case "B":
            case "Cb":
            case "H":
                return 11;
            default:
                return -1;
        }
    }
}
