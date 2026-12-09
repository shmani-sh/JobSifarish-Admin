package com.jobSifarish.payment.util;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES-256-GCM encryption and masking helper for storing mentor bank account numbers at rest.
 */
public final class PayoutAccountCryptoUtil {

    private static final String AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private PayoutAccountCryptoUtil() {
    }

    public static String encrypt(String plaintext, String secretKeySeed) {
        if (plaintext == null || plaintext.isBlank()) {
            return null;
        }
        try {
            byte[] iv = new byte[GCM_IV_LENGTH];
            SECURE_RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, deriveAesKey(secretKeySeed), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.trim().getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to encrypt payout account value", e);
        }
    }

    public static String decrypt(String encryptedBase64, String secretKeySeed) {
        if (encryptedBase64 == null || encryptedBase64.isBlank()) {
            return null;
        }
        try {
            byte[] combined = Base64.getDecoder().decode(encryptedBase64);
            if (combined.length <= GCM_IV_LENGTH) {
                throw new IllegalArgumentException("Malformed encrypted payload");
            }
            byte[] iv = new byte[GCM_IV_LENGTH];
            byte[] cipherBytes = new byte[combined.length - GCM_IV_LENGTH];
            System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH);
            System.arraycopy(combined, GCM_IV_LENGTH, cipherBytes, 0, cipherBytes.length);

            Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, deriveAesKey(secretKeySeed), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] decrypted = cipher.doFinal(cipherBytes);
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to decrypt payout account value", e);
        }
    }

    public static String maskBankAccount(String accountNumber) {
        if (accountNumber == null || accountNumber.isBlank()) {
            return null;
        }
        String cleaned = accountNumber.trim();
        if (cleaned.length() <= 4) {
            return "XXXX" + cleaned;
        }
        return "X".repeat(cleaned.length() - 4) + cleaned.substring(cleaned.length() - 4);
    }

    public static String maskUpi(String upiId) {
        if (upiId == null || upiId.isBlank()) {
            return null;
        }
        String trimmed = upiId.trim();
        int atIdx = trimmed.indexOf('@');
        if (atIdx <= 2) {
            return trimmed;
        }
        return trimmed.substring(0, 2) + "***" + trimmed.substring(atIdx);
    }

    public static String maskPan(String panNumber) {
        if (panNumber == null || panNumber.isBlank()) {
            return null;
        }
        String cleaned = panNumber.trim().toUpperCase();
        if (cleaned.length() <= 4) {
            return "XXXX" + cleaned;
        }
        return "XXXXXX" + cleaned.substring(cleaned.length() - 4);
    }

    private static SecretKeySpec deriveAesKey(String secretSeed) throws Exception {
        if (secretSeed == null || secretSeed.isBlank()) {
            throw new IllegalStateException("Payout encryption key is not configured (PAYOUT_ENCRYPTION_KEY)");
        }
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        byte[] keyBytes = sha256.digest(secretSeed.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(keyBytes, "AES");
    }
}
