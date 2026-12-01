package com.jobSifarish.specification.criteria;

import java.util.Locale;

/** Normalises raw request parameters once, so specifications never deal with blanks or "ALL". */
final class CriteriaValues {

    private CriteriaValues() {
    }

    /** Trimmed text, or null when blank. */
    static String text(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Upper-cased code (status, type...), or null when blank or "ALL" (meaning: no filter). */
    static String code(String value) {
        String v = text(value);
        return v == null || "ALL".equalsIgnoreCase(v) ? null : v.toUpperCase(Locale.ROOT);
    }

    /** Lower-cased value for case-insensitive equality (emails), or null when blank. */
    static String lower(String value) {
        String v = text(value);
        return v == null ? null : v.toLowerCase(Locale.ROOT);
    }
}
