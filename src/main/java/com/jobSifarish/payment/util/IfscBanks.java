package com.jobSifarish.payment.util;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * Bank name from an IFSC, offline and free. The first 4 letters of every IFSC are the bank's code (HDFC0001234 →
 * HDFC → HDFC Bank). Only well-known banks are listed: an IFSC from a bank not in the list is still accepted, it
 * just has no bank name. This cannot tell the branch, or whether the account exists.
 */
public final class IfscBanks {

    /** 4 letters (bank), a zero, 6 letters or digits (branch). */
    public static final Pattern IFSC_PATTERN = Pattern.compile("^[A-Z]{4}0[A-Z0-9]{6}$");

    private static final Map<String, String> BANKS = Map.ofEntries(
            // Public sector banks
            Map.entry("SBIN", "State Bank of India"),
            Map.entry("PUNB", "Punjab National Bank"),
            Map.entry("BARB", "Bank of Baroda"),
            Map.entry("CNRB", "Canara Bank"),
            Map.entry("UBIN", "Union Bank of India"),
            Map.entry("BKID", "Bank of India"),
            Map.entry("IDIB", "Indian Bank"),
            Map.entry("IOBA", "Indian Overseas Bank"),
            Map.entry("CBIN", "Central Bank of India"),
            Map.entry("MAHB", "Bank of Maharashtra"),
            Map.entry("UCBA", "UCO Bank"),
            Map.entry("PSIB", "Punjab & Sind Bank"),
            Map.entry("IBKL", "IDBI Bank"),
            // Private sector banks
            Map.entry("HDFC", "HDFC Bank"),
            Map.entry("ICIC", "ICICI Bank"),
            Map.entry("UTIB", "Axis Bank"),
            Map.entry("KKBK", "Kotak Mahindra Bank"),
            Map.entry("YESB", "Yes Bank"),
            Map.entry("INDB", "IndusInd Bank"),
            Map.entry("IDFB", "IDFC FIRST Bank"),
            Map.entry("FDRL", "Federal Bank"),
            Map.entry("KARB", "Karnataka Bank"),
            Map.entry("KVBL", "Karur Vysya Bank"),
            Map.entry("CIUB", "City Union Bank"),
            Map.entry("SIBL", "South Indian Bank"),
            Map.entry("TMBL", "Tamilnad Mercantile Bank"),
            Map.entry("RATN", "RBL Bank"),
            Map.entry("DLXB", "Dhanlaxmi Bank"),
            Map.entry("JAKA", "Jammu & Kashmir Bank"),
            Map.entry("BDBL", "Bandhan Bank"),
            Map.entry("CSBK", "CSB Bank"),
            Map.entry("DCBL", "DCB Bank"),
            Map.entry("NTBL", "Nainital Bank"),
            // Small finance and payments banks
            Map.entry("AUBL", "AU Small Finance Bank"),
            Map.entry("ESFB", "Equitas Small Finance Bank"),
            Map.entry("UJVN", "Ujjivan Small Finance Bank"),
            Map.entry("SURY", "Suryoday Small Finance Bank"),
            Map.entry("JSFB", "Jana Small Finance Bank"),
            Map.entry("AIRP", "Airtel Payments Bank"),
            Map.entry("IPOS", "India Post Payments Bank"),
            Map.entry("FINO", "Fino Payments Bank"),
            // Foreign banks
            Map.entry("SCBL", "Standard Chartered Bank"),
            Map.entry("HSBC", "HSBC"),
            Map.entry("CITI", "Citibank"),
            Map.entry("DBSS", "DBS Bank India"),
            Map.entry("DEUT", "Deutsche Bank"),
            // Large co-operative banks
            Map.entry("SRCB", "Saraswat Co-operative Bank"),
            Map.entry("COSB", "Cosmos Co-operative Bank"),
            Map.entry("SVCB", "SVC Co-operative Bank"),
            Map.entry("TJSB", "TJSB Sahakari Bank"));

    private IfscBanks() {
    }

    /** Upper-cased, spaces removed; null stays null. */
    public static String normalise(String ifsc) {
        return ifsc == null ? null : ifsc.replaceAll("\\s+", "").toUpperCase();
    }

    public static boolean isValidFormat(String ifsc) {
        String code = normalise(ifsc);
        return code != null && IFSC_PATTERN.matcher(code).matches();
    }

    /**
     * True for account numbers no bank issues: one digit repeated (000000000000, 1111111111) or a run of
     * consecutive digits up or down (123456789012, 9876543210). Checked after the 9–18 digit rule.
     */
    public static boolean looksFakeAccountNumber(String digits) {
        if (digits == null || digits.length() < 2) {
            return false;
        }
        boolean same = true;
        boolean up = true;
        boolean down = true;
        for (int i = 1; i < digits.length(); i++) {
            int prev = digits.charAt(i - 1) - '0';
            int cur = digits.charAt(i) - '0';
            same &= cur == prev;
            up &= cur == (prev + 1) % 10;
            down &= cur == (prev + 9) % 10;
        }
        return same || up || down;
    }

    /** The bank's name, or null when the IFSC is malformed or the bank is not in the list. */
    public static String bankName(String ifsc) {
        String code = normalise(ifsc);
        if (code == null || !IFSC_PATTERN.matcher(code).matches()) {
            return null;
        }
        return BANKS.get(code.substring(0, 4));
    }
}
