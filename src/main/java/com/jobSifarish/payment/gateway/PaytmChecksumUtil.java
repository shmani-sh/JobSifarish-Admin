// Paytm is not used (disabled 18 Dec 2026). Uncomment this file to restore it.
//
// package com.jobSifarish.payment.gateway;
//
// import javax.crypto.Cipher;
// import javax.crypto.spec.IvParameterSpec;
// import javax.crypto.spec.SecretKeySpec;
// import java.nio.charset.StandardCharsets;
// import java.security.MessageDigest;
// import java.security.SecureRandom;
// import java.util.Arrays;
// import java.util.Base64;
// import java.util.Map;
// import java.util.TreeMap;
//
// /**
//  * Standard Paytm v2 Checksum utility using AES-CBC + salted SHA-256 hash.
//  * Wire-compatible with Paytm Order Status, Refund, and Refund Status APIs.
//  */
// public final class PaytmChecksumUtil {
//
//     private static final String ALG_AES_CBC = "AES/CBC/PKCS5PADDING";
//     private static final byte[] IV_BYTES = "@@@@&&&&####$$$$".getBytes(StandardCharsets.US_ASCII);
//     private static final String SALT_CHARS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
//     private static final int SALT_LENGTH = 4;
//     private static final SecureRandom SECURE_RANDOM = new SecureRandom();
//
//     private PaytmChecksumUtil() {
//     }
//
//     public static boolean isBlankOrPlaceholderKey(String key) {
//         if (key == null || key.isBlank()) {
//             return true;
//         }
//         String trimmed = key.trim();
//         return "mock".equalsIgnoreCase(trimmed)
//                 || "mock_key".equalsIgnoreCase(trimmed)
//                 || "your_paytm_merchant_key".equalsIgnoreCase(trimmed);
//     }
//
//     public static String generateSignature(String paramsBody, String merchantKey) {
//         if (paramsBody == null) {
//             throw new IllegalArgumentException("paramsBody must not be null");
//         }
//         if (merchantKey == null || merchantKey.isBlank()) {
//             throw new IllegalArgumentException("merchantKey must not be blank");
//         }
//         String salt = generateRandomSalt(SALT_LENGTH);
//         String rawHashWithSalt = sha256Hex(paramsBody + "|" + salt) + salt;
//         return encryptAes(rawHashWithSalt, merchantKey.trim());
//     }
//
//     public static String generateSignature(Map<String, String> params, String merchantKey) {
//         if (params == null) {
//             throw new IllegalArgumentException("params map must not be null");
//         }
//         return generateSignature(canonicalizeParams(params), merchantKey);
//     }
//
//     public static boolean verifySignature(String paramsBody, String merchantKey, String checksum) {
//         if (paramsBody == null || merchantKey == null || merchantKey.isBlank()
//                 || checksum == null || checksum.isBlank()) {
//             return false;
//         }
//         try {
//             String decrypted = decryptAes(checksum.trim(), merchantKey.trim());
//             if (decrypted == null || decrypted.length() < SALT_LENGTH) {
//                 return false;
//             }
//             String salt = decrypted.substring(decrypted.length() - SALT_LENGTH);
//             String expected = sha256Hex(paramsBody + "|" + salt) + salt;
//             return MessageDigest.isEqual(
//                     expected.getBytes(StandardCharsets.UTF_8),
//                     decrypted.getBytes(StandardCharsets.UTF_8));
//         } catch (Exception e) {
//             return false;
//         }
//     }
//
//     public static String canonicalizeParams(Map<String, String> params) {
//         TreeMap<String, String> sorted = new TreeMap<>();
//         for (Map.Entry<String, String> entry : params.entrySet()) {
//             String k = entry.getKey();
//             if (k == null || "CHECKSUMHASH".equalsIgnoreCase(k.trim())) {
//                 continue;
//             }
//             String v = entry.getValue();
//             if (v == null || "null".equalsIgnoreCase(v.trim())) {
//                 v = "";
//             }
//             sorted.put(k, v);
//         }
//         return String.join("|", sorted.values());
//     }
//
//     static String sha256Hex(String input) {
//         try {
//             MessageDigest md = MessageDigest.getInstance("SHA-256");
//             byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
//             StringBuilder sb = new StringBuilder(digest.length * 2);
//             for (byte b : digest) {
//                 String hex = Integer.toHexString(0xff & b);
//                 if (hex.length() == 1) {
//                     sb.append('0');
//                 }
//                 sb.append(hex);
//             }
//             return sb.toString();
//         } catch (Exception e) {
//             throw new IllegalStateException("SHA-256 hashing failed", e);
//         }
//     }
//
//     static String encryptAes(String plainText, String key) {
//         try {
//             Cipher cipher = Cipher.getInstance(ALG_AES_CBC);
//             SecretKeySpec keySpec = new SecretKeySpec(resolveAesKeyBytes(key), "AES");
//             cipher.init(Cipher.ENCRYPT_MODE, keySpec, new IvParameterSpec(IV_BYTES));
//             byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
//             return Base64.getEncoder().encodeToString(encrypted);
//         } catch (Exception e) {
//             throw new IllegalStateException("Paytm AES encryption failed", e);
//         }
//     }
//
//     static String decryptAes(String cipherBase64, String key) {
//         try {
//             Cipher cipher = Cipher.getInstance(ALG_AES_CBC);
//             SecretKeySpec keySpec = new SecretKeySpec(resolveAesKeyBytes(key), "AES");
//             cipher.init(Cipher.DECRYPT_MODE, keySpec, new IvParameterSpec(IV_BYTES));
//             byte[] decoded = Base64.getDecoder().decode(cipherBase64);
//             byte[] decrypted = cipher.doFinal(decoded);
//             return new String(decrypted, StandardCharsets.UTF_8);
//         } catch (Exception e) {
//             throw new IllegalStateException("Paytm AES decryption failed", e);
//         }
//     }
//
//     private static byte[] resolveAesKeyBytes(String key) throws Exception {
//         byte[] raw = key.getBytes(StandardCharsets.UTF_8);
//         if (raw.length == 16 || raw.length == 24 || raw.length == 32) {
//             return raw;
//         }
//         byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw);
//         return Arrays.copyOf(digest, 16);
//     }
//
//     private static String generateRandomSalt(int length) {
//         StringBuilder sb = new StringBuilder(length);
//         for (int i = 0; i < length; i++) {
//             sb.append(SALT_CHARS.charAt(SECURE_RANDOM.nextInt(SALT_CHARS.length())));
//         }
//         return sb.toString();
//     }
// }
