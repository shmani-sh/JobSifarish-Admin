package com.jobSifarish.specification;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

import java.util.Arrays;
import java.util.Locale;

/**
 * Small helpers shared by the *Specifications classes.
 *
 * <p>Convention used by every specification factory in this package: a method returns {@code null}
 * when its filter value is absent. Spring Data treats a {@code null} specification as "no restriction",
 * so {@code Specification.allOf(a, b, c)} only applies the filters that were actually supplied.</p>
 */
public final class SpecificationSupport {

    private static final char ESCAPE = '\\';

    private SpecificationSupport() {
    }

    static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /**
     * {@code %keyword%}, lower-cased, with LIKE wildcards in the user's input escaped so that searching
     * for "50%" or "a_b" matches literally instead of matching everything.
     */
    static String containsPattern(String keyword) {
        String escaped = keyword.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    /** Case-insensitive "contains" match on a single column. */
    static Predicate containsIgnoreCase(CriteriaBuilder cb, Expression<String> field, String keyword) {
        return cb.like(cb.lower(field), containsPattern(keyword), ESCAPE);
    }

    /** OR of case-insensitive "contains" matches: true when any of the columns contains the keyword. */
    @SafeVarargs
    public static Predicate anyContainsIgnoreCase(CriteriaBuilder cb, String keyword, Expression<String>... fields) {
        String pattern = containsPattern(keyword);
        return cb.or(Arrays.stream(fields)
                .map(field -> cb.like(cb.lower(field), pattern, ESCAPE))
                .toArray(Predicate[]::new));
    }

    /** Case-insensitive equality for legacy status columns stored as free text. */
    static Predicate equalsIgnoreCase(CriteriaBuilder cb, Expression<String> field, String upperCaseValue) {
        return cb.equal(cb.upper(field), upperCaseValue);
    }
}
