package com.jobSifarish.payment.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Compares the name a bank returns for an account with the mentor's profile name.
 */
public final class PayoutNameMatcher {

    private static final Set<String> TITLES = Set.of(
            "MR", "MRS", "MS", "MISS", "DR", "SHRI", "SRI", "SMT", "KUMARI", "KM", "PROF", "MASTER");

    private PayoutNameMatcher() {
    }

    public static boolean matches(String registeredName, String expectedName) {
        List<String> a = words(registeredName);
        List<String> b = words(expectedName);
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        List<String> shorter = a.size() <= b.size() ? a : b;
        List<String> longer = new ArrayList<>(a.size() <= b.size() ? b : a);
        boolean fullWordMatched = false;
        List<String> initials = new ArrayList<>();
        for (String word : shorter) {
            if (word.length() == 1) {
                initials.add(word);
            } else if (longer.remove(word)) {
                fullWordMatched = true;
            } else if (!removeByInitial(longer, word)) {
                return false;
            }
        }
        for (String initial : initials) {
            if (!removeByInitial(longer, initial)) {
                return false;
            }
        }
        return fullWordMatched;
    }

    private static boolean removeByInitial(List<String> longer, String word) {
        for (int i = 0; i < longer.size(); i++) {
            String other = longer.get(i);
            boolean match = word.length() == 1 ? other.charAt(0) == word.charAt(0)
                    : other.length() == 1 && word.charAt(0) == other.charAt(0);
            if (match) {
                longer.remove(i);
                return true;
            }
        }
        return false;
    }

    static List<String> words(String name) {
        if (name == null) {
            return List.of();
        }
        String cleaned = name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]+", " ").trim();
        if (cleaned.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>(Arrays.asList(cleaned.split(" ")));
        out.removeIf(TITLES::contains);
        return out;
    }
}
