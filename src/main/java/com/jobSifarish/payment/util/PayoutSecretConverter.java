package com.jobSifarish.payment.util;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Stores a mentor's UPI ID and PAN encrypted (AES-GCM with {@code PAYOUT_ENCRYPTION_KEY}).
 * Stored values carry a version prefix; a value without it is returned as is.
 */
@Component
@Converter
public class PayoutSecretConverter implements AttributeConverter<String, String> {

    static final String PREFIX = "enc:v1:";

    private final String key;

    public PayoutSecretConverter(@Value("${app.security.payout-encryption-key:}") String key) {
        this.key = key;
    }

    @Override
    public String convertToDatabaseColumn(String plain) {
        if (plain == null || plain.isBlank()) {
            return null;
        }
        return PREFIX + PayoutAccountCryptoUtil.encrypt(plain, key);
    }

    @Override
    public String convertToEntityAttribute(String stored) {
        if (stored == null || stored.isBlank()) {
            return null;
        }
        return stored.startsWith(PREFIX)
                ? PayoutAccountCryptoUtil.decrypt(stored.substring(PREFIX.length()), key)
                : stored;
    }
}
