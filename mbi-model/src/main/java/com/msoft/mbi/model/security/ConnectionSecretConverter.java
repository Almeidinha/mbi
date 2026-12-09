package com.msoft.mbi.model.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
@Converter
public class ConnectionSecretConverter implements AttributeConverter<String, String> {
    public static final String PREFIX = "mbi:v1:";
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public ConnectionSecretConverter(@Value("${mbi.security.connection-key}") String encodedKey) {
        byte[] bytes = Base64.getDecoder().decode(encodedKey);
        if (bytes.length != 32) throw new IllegalArgumentException("Connection encryption requires a 32-byte Base64 key");
        key = new SecretKeySpec(bytes, "AES");
    }

    @Override public String convertToDatabaseColumn(String plaintext) {
        if (plaintext == null) return null;
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return PREFIX + Base64.getEncoder().encodeToString(ByteBuffer.allocate(nonce.length + encrypted.length)
                    .put(nonce).put(encrypted).array());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not protect connection credentials", exception);
        }
    }

    @Override public String convertToEntityAttribute(String stored) {
        // Legacy plaintext is accepted only to support the startup data migration.
        if (stored == null || !stored.startsWith(PREFIX)) return stored;
        try {
            ByteBuffer payload = ByteBuffer.wrap(Base64.getDecoder().decode(stored.substring(PREFIX.length())));
            byte[] nonce = new byte[12];
            payload.get(nonce);
            byte[] encrypted = new byte[payload.remaining()];
            payload.get(encrypted);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, nonce));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException | java.nio.BufferUnderflowException exception) {
            throw new IllegalStateException("Could not read protected connection credentials", exception);
        }
    }
}
