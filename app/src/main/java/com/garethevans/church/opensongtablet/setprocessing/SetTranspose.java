package com.garethevans.church.opensongtablet.setprocessing;

/**
 * A song shown from a set can be a temporary _K- cache copy.
 * Transposing the song itself must start from the original song key,
 * and the set item must stop pointing at the old cache copy.
 */
public final class SetTranspose {

    private SetTranspose() {
    }

    public static boolean isSetCacheCopy(String folder, String filename) {
        return folder != null && filename != null
                && folder.contains("_cache")
                && isCacheFilename(filename);
    }

    public static boolean isCacheFilename(String filename) {
        return filename != null && filename.contains("_K-");
    }

    public static boolean isCacheFolder(String folder) {
        return folder != null && folder.contains("Variations") && folder.contains("_cache");
    }

    /**
     * A cache filename must not be written into a real song folder.
     * Returns the folder that is safe to save to.
     */
    public static String folderForSave(String folder, String filename) {
        if (isCacheFilename(filename) && !isCacheFolder(folder)) {
            return "../Variations/_cache";
        }
        return folder;
    }

    /**
     * Semitones to move upward from one key to another. Minor markers are ignored.
     * Returns -1 when either key is unknown.
     */
    public static int semitonesUp(String fromKey, String toKey) {
        int from = pitchClass(fromKey);
        int to = pitchClass(toKey);
        if (from < 0 || to < 0) {
            return -1;
        }
        return (to - from + 12) % 12;
    }

    public static String directionFor(int semitonesUp) {
        if (semitonesUp > 6) {
            return "-1";
        }
        return "+1";
    }

    public static int stepsFor(int semitonesUp) {
        if (semitonesUp < 0) {
            return 0;
        }
        if (semitonesUp > 6) {
            return 12 - semitonesUp;
        }
        return semitonesUp;
    }

    /**
     * After the original song has been saved in the chosen key, the set item
     * uses that key and drops a capo that belonged to the temporary set copy.
     */
    public static String setKeyAfterSavingOriginal(String chosenKey) {
        return chosenKey == null ? "" : chosenKey.trim();
    }

    /**
     * A capo chosen for the temporary set copy no longer applies once the
     * original song itself has been saved in the chosen key.
     */
    public static String prefCapoAfterSavingOriginal() {
        return "";
    }

    static int pitchClass(String key) {
        if (key == null) {
            return -1;
        }
        String cleaned = key.trim();
        if (cleaned.endsWith("m") && cleaned.length() > 1) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        switch (cleaned) {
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
