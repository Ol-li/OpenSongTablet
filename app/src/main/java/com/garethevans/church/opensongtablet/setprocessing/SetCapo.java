package com.garethevans.church.opensongtablet.setprocessing;

/**
 * A saved set stores the preferred key, and may store a preferred capo.
 * An empty set capo must not replace a capo that was loaded from the song.
 */
public final class SetCapo {

    private SetCapo() {
    }

    public static String normalize(String capo) {
        if (capo == null) {
            return "";
        }
        return capo.replaceAll("\\D", "").trim();
    }

    public static boolean isPresent(String capo) {
        String normalized = normalize(capo);
        return !normalized.isEmpty() && !"0".equals(normalized);
    }

    /**
     * Prefer the capo already on the song. Use the stored song capo only when
     * the song itself has none.
     */
    public static String capoForDisplay(String songCapo, String storedCapo) {
        if (isPresent(songCapo)) {
            return normalize(songCapo);
        }
        if (isPresent(storedCapo)) {
            return normalize(storedCapo);
        }
        return "";
    }

    /**
     * An indexed song keeps its database capo, including an empty capo.
     * The song file is read only when the database has no row for that song.
     */
    public static boolean needsSongFile(boolean songInDatabase) {
        return !songInDatabase;
    }

    public static boolean cacheKeepsCapo(String cacheXml, String originalCapo) {
        if (!isPresent(originalCapo)) {
            return true;
        }
        return normalize(originalCapo).equals(storedCapo(cacheXml));
    }

    /**
     * A set capo wins when it was chosen. Otherwise the song keeps its own capo.
     */
    public static String capoForSet(String prefCapo, String songCapo) {
        if (isPresent(prefCapo)) {
            return normalize(prefCapo);
        }
        return normalize(songCapo);
    }

    public static String preferenceCapoToken(String prefCapo) {
        if (!isPresent(prefCapo)) {
            return "";
        }
        return "_+++" + normalize(prefCapo) + "+++_";
    }

    public static String preferenceCapo(String setItem) {
        if (setItem == null) {
            return "";
        }
        int start = setItem.indexOf("_+++");
        int end = setItem.indexOf("+++_", start + 4);
        if (start < 0 || end < 0) {
            return "";
        }
        return normalize(setItem.substring(start + 4, end));
    }

    public static String stripPreferenceCapo(String setItem) {
        if (setItem == null) {
            return "";
        }
        int start = setItem.indexOf("_+++");
        int end = setItem.indexOf("+++_", start + 4);
        if (start < 0 || end < 0) {
            return setItem;
        }
        return setItem.substring(0, start) + setItem.substring(end + 4);
    }

    public static String prefCapoAttribute(String prefCapo) {
        if (!isPresent(prefCapo)) {
            return "";
        }
        return " prefCapo=\"" + normalize(prefCapo) + "\"";
    }

    public static String readPrefCapoAttribute(String slideGroupTag) {
        if (slideGroupTag == null) {
            return "";
        }
        String marker = "prefCapo=\"";
        int start = slideGroupTag.indexOf(marker);
        if (start < 0) {
            return "";
        }
        int valueStart = start + marker.length();
        int end = slideGroupTag.indexOf('"', valueStart);
        if (end < 0) {
            return "";
        }
        return normalize(slideGroupTag.substring(valueStart, end));
    }

    public static String storedCapo(String xml) {
        if (xml == null) {
            return "";
        }
        int start = xml.indexOf("<capo");
        if (start < 0) {
            return "";
        }
        int textStart = xml.indexOf('>', start);
        int end = xml.indexOf("</capo>", textStart);
        if (textStart < 0 || end < 0) {
            return "";
        }
        return normalize(xml.substring(textStart + 1, end));
    }
}
