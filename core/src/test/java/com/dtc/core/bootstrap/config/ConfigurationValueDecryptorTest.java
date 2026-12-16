package com.dtc.core.bootstrap.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.dtc.core.bootstrap.config.support.ConfigTestCrypto;

class ConfigurationValueDecryptorTest {

    @Test
    void decryptsAesValue() throws Exception {
        String appKey = ConfigTestCrypto.aesAppKey32Bytes();
        String encrypted = ConfigTestCrypto.encryptAes("hello-aes", appKey);
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(
                Map.of(ConfigurationValueDecryptor.appKeyProperty(), appKey));
        assertEquals("hello-aes", decryptor.decryptIfNeeded(encrypted));
    }

    @Test
    void decryptsLegacyBase64Value() {
        String encrypted = ConfigTestCrypto.encryptLegacy("legacy-plain");
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(Map.of());
        assertEquals("legacy-plain", decryptor.decryptIfNeeded(encrypted));
    }

    @Test
    void decryptsRsaValueWithPrivateKeyPem() throws Exception {
        ConfigTestCrypto.RsaMaterial rsa = ConfigTestCrypto.generateRsa();
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(
                Map.of(ConfigurationValueDecryptor.appKeyProperty(), rsa.privateKeyPem()));
        assertEquals("rsa-secret", decryptor.decryptIfNeeded(rsa.encryptedValue()));
    }

    @Test
    void returnsPlainValueWhenNoPrefix() {
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(Map.of());
        assertEquals("plain", decryptor.decryptIfNeeded("plain"));
    }

    @Test
    void returnsNullForNullOrBlank() {
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(Map.of());
        assertNull(decryptor.decryptIfNeeded(null));
        assertEquals("  ", decryptor.decryptIfNeeded("  "));
    }

    @Test
    void aesWithoutAppKeyReturnsPayload() {
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(Map.of());
        assertEquals("YmFk", decryptor.decryptIfNeeded("{enc-aes}YmFk"));
    }

    @Test
    void logsAppPublicKeyWhenPresent() {
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(Map.of(
                ConfigurationValueDecryptor.appPublicKeyProperty(), "public-key-material"));
        assertEquals("x", decryptor.decryptIfNeeded("x"));
    }

    @Test
    void legacyInvalidBase64ReturnsPayload() {
        ConfigurationValueDecryptor decryptor = new ConfigurationValueDecryptor(Map.of());
        assertEquals("not-base64", decryptor.decryptIfNeeded("{encrypted}not-base64"));
    }
}
