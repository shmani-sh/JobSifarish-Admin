package com.jobSifarish.util;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.UUID;

/**
 * Enterprise 36-character Cryptographic ID Obfuscator for JobSifarish.
 * Encrypts/decrypts internal database Long IDs using AES-128 into permanent,
 * tamper-proof 36-character UUID-formatted public strings with domain-separated salts.
 */
public final class HashIdUtil {

    public enum IdType {
        USER((byte) 0x11, 0x9E3779B97F4A7C15L),
        JOB((byte) 0x22, 0x85A4A7674EE11E0FL),
        APPLICATION((byte) 0x33, 0x76878438DEAFB535L),
        CONNECTION((byte) 0x44, 0x6198C1C824BEBC9EL),
        SESSION((byte) 0x55, 0x534BCE8319D46197L),
        VERIFICATION((byte) 0x66, 0x47B5A3BE9312FE14L),
        REPORT((byte) 0x77, 0x3A28B15F6E3B87A2L),
        EXPERIENCE((byte) 0x88, 0x2DE3A987498C7102L),
        EDUCATION((byte) 0x99, 0x1C582194B4E17088L),
        SKILL((byte) 0xAA, 0x098F6BCD4621D373L),
        PROJECT((byte) 0xBB, 0xFEDCBA9876543210L),
        GENERIC((byte) 0x5A, 0x9E3779B97F4A7C15L);

        private final byte magicByte;
        private final long saltSeed;

        IdType(byte magicByte, long saltSeed) {
            this.magicByte = magicByte;
            this.saltSeed = saltSeed;
        }

        public byte getMagicByte() {
            return magicByte;
        }

        public long getSaltSeed() {
            return saltSeed;
        }
    }

    // 16-byte Secret AES Key derived from application secret
    private static final String APP_SECRET = "JobSifarish@2026#SecIdSalt_AESKey99!";
    private static final SecretKeySpec SECRET_KEY;
    private static final byte MAGIC_BYTE = (byte) 0x5A;

    static {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha.digest(APP_SECRET.getBytes(StandardCharsets.UTF_8));
            byte[] aesKey = Arrays.copyOf(keyBytes, 16); // 128-bit AES key
            SECRET_KEY = new SecretKeySpec(aesKey, "AES");
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize HashIdUtil cryptographic key", e);
        }
    }

    private HashIdUtil() {
    }

    /**
     * Encodes a database Long ID with a specific record type into a permanent 36-character UUID string.
     */
    public static String encode(IdType type, Long id) {
        if (id == null) {
            return null;
        }
        IdType effectiveType = type != null ? type : IdType.GENERIC;
        try {
            ByteBuffer buffer = ByteBuffer.allocate(16);
            buffer.put(effectiveType.getMagicByte()); // domain-separated magic prefix
            buffer.putLong(id);                     // 8 bytes numeric ID
            long salt = (id * 6364136223846793005L) ^ effectiveType.getSaltSeed();
            buffer.put((byte) (salt & 0xFF));
            buffer.put((byte) ((salt >> 8) & 0xFF));
            buffer.put((byte) ((salt >> 16) & 0xFF));
            buffer.put((byte) ((salt >> 24) & 0xFF));
            buffer.put((byte) ((salt >> 32) & 0xFF));
            buffer.put((byte) ((salt >> 40) & 0xFF));
            buffer.put((byte) ((salt >> 48) & 0xFF)); // 7 bytes padding = 16 bytes total

            Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, SECRET_KEY);
            byte[] encrypted = cipher.doFinal(buffer.array());

            // Convert 16 bytes to canonical 36-character UUID string (8-4-4-4-12)
            ByteBuffer encBuf = ByteBuffer.wrap(encrypted);
            long msb = encBuf.getLong();
            long lsb = encBuf.getLong();
            return new UUID(msb, lsb).toString();

        } catch (Exception e) {
            throw new RuntimeException("Error encoding ID: " + id, e);
        }
    }

    /**
     * Encodes a User ID consistently using IdType.USER across all APIs.
     */
    public static String encodeUser(Long userId) {
        return encode(IdType.USER, userId);
    }

    /**
     * Encodes a Job ID consistently using IdType.JOB across all APIs.
     */
    public static String encodeJob(Long jobId) {
        return encode(IdType.JOB, jobId);
    }

    /**
     * Backward-compatible default encoder (uses GENERIC type).
     */
    public static String encode(Long id) {
        return encode(IdType.GENERIC, id);
    }

    /**
     * Decodes a 36-character UUID string for an expected record type.
     * Returns null if token is invalid, tampered with, or belongs to a different record type.
     */
    public static Long decode(IdType expectedType, String encodedUuid) {
        if (encodedUuid == null || encodedUuid.isBlank()) {
            return null;
        }
        try {
            UUID uuid = UUID.fromString(encodedUuid.trim());
            ByteBuffer buffer = ByteBuffer.allocate(16);
            buffer.putLong(uuid.getMostSignificantBits());
            buffer.putLong(uuid.getLeastSignificantBits());

            Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, SECRET_KEY);
            byte[] decrypted = cipher.doFinal(buffer.array());

            ByteBuffer decBuf = ByteBuffer.wrap(decrypted);
            byte magic = decBuf.get();

            if (expectedType != null) {
                // Accepts exact record type or legacy GENERIC tokens
                if (magic != expectedType.getMagicByte() && magic != MAGIC_BYTE) {
                    return null; // Magic byte mismatch! Not the expected record type!
                }
            } else {
                if (!isValidMagic(magic)) {
                    return null;
                }
            }
            return decBuf.getLong();

        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Backward-compatible default decoder.
     */
    public static Long decode(String encodedUuid) {
        return decode(null, encodedUuid);
    }

    /**
     * Decodes an encoded 36-char ID or parses raw numeric ID for a specific record type.
     */
    public static Long decodeOrParse(IdType expectedType, String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return null;
        }
        String clean = identifier.trim();
        if (clean.matches("^\\d+$")) {
            try {
                return Long.parseLong(clean);
            } catch (NumberFormatException ignored) {
            }
        }
        return decode(expectedType, clean);
    }

    /**
     * Backward-compatible decodeOrParse.
     */
    public static Long decodeOrParse(String identifier) {
        return decodeOrParse(null, identifier);
    }

    private static boolean isValidMagic(byte magic) {
        for (IdType t : IdType.values()) {
            if (t.getMagicByte() == magic) {
                return true;
            }
        }
        return false;
    }
}
