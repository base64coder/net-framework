package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;

import com.dtc.core.bootstrap.config.support.ConfigTestCrypto;

class ConfigurationValueDecryptorAdvancedTest {

    @Test
    void aesUsesSha256DerivedKeyForShortAppKey() throws Exception {
        String appKey = "short-key";
        String encrypted = encryptWithRawKey(appKey, "derived");
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(
                Map.of(ConfigurationValueDecryptor.appKeyProperty(), appKey));
        assertEquals("derived", decryptor.decryptIfNeeded(encrypted));
    }

    @Test
    void aesUsesBase64DecodedKeyWhen32Bytes() throws Exception {
        byte[] raw = new byte[32];
        for (int i = 0; i < raw.length; i++) {
            raw[i] = (byte) i;
        }
        String appKey = Base64.getEncoder().encodeToString(raw);
        String encrypted = encryptWithRawKey(new String(raw, StandardCharsets.ISO_8859_1), "b64-key");
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(
                Map.of(ConfigurationValueDecryptor.appKeyProperty(), appKey));
        assertEquals("b64-key", decryptor.decryptIfNeeded(encrypted));
    }

    @Test
    void aesReturnsPayloadWhenCiphertextTooShort() {
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(
                Map.of(ConfigurationValueDecryptor.appKeyProperty(), ConfigTestCrypto.aesAppKey32Bytes()));
        String payload = "YQ==";
        assertEquals(payload, decryptor.decryptIfNeeded("{enc-aes}" + payload));
    }

    @Test
    void rsaWithoutPemPrivateKeyReturnsPayload() {
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(
                Map.of(ConfigurationValueDecryptor.appKeyProperty(), "not-a-pem-key"));
        String value = "{enc-rsa}AQID";
        assertEquals("AQID", decryptor.decryptIfNeeded(value));
    }

    @Test
    void rsaWithInvalidPemReturnsPayload() {
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(
                Map.of(ConfigurationValueDecryptor.appKeyProperty(), "-----BEGIN PRIVATE KEY-----\nAQ\n-----END PRIVATE KEY-----"));
        String value = "{enc-rsa}AQID";
        assertNotEquals("", decryptor.decryptIfNeeded(value));
    }

  @Test
    void propertyNamesExposed() {
        assertEquals("dtc.config.app-key", ConfigurationValueDecryptor.appKeyProperty());
        assertEquals("dtc.config.app-public-key", ConfigurationValueDecryptor.appPublicKeyProperty());
    }

    private static String encryptWithRawKey(String keyMaterial, String plaintext) throws Exception {
        byte[] keyBytes = keyMaterial.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length != 32) {
            keyBytes = java.security.MessageDigest.getInstance("SHA-256").digest(keyBytes);
        }
        SecretKeySpec key = new SecretKeySpec(keyBytes, "AES");
        byte[] iv = new byte[12];
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
        byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        byte[] all = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, all, 0, iv.length);
        System.arraycopy(encrypted, 0, all, iv.length, encrypted.length);
        return "{enc-aes}" + Base64.getEncoder().encodeToString(all);
    }
}
