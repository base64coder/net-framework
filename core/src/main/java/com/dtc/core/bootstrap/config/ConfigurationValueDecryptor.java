package com.dtc.core.bootstrap.config;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * 使用 {@code dtc.config.app-key} / {@code dtc.config.app-public-key} 解密配置中的敏感值。
 *
 * <p>支持前缀：
 * <ul>
 *   <li>{@code {enc-aes}}Base64(iv+ciphertext+tag) — AES-256-GCM，密钥由 app-key 派生</li>
 *   <li>{@code {enc-rsa}}Base64(ciphertext) — RSA/ECB/PKCS1，私钥取自 app-key（PEM PKCS#8）</li>
 *   <li>{@code {encrypted}} — 兼容旧 Base64 明文包装</li>
 * </ul>
 */
public final class ConfigurationValueDecryptor {

    private static final Logger log = LoggerFactory.getLogger(ConfigurationValueDecryptor.class);

    private static final String KEY_APP_KEY = "dtc.config.app-key";
    private static final String KEY_APP_PUBLIC_KEY = "dtc.config.app-public-key";
    private static final String PREFIX_AES = "{enc-aes}";
    private static final String PREFIX_RSA = "{enc-rsa}";
    private static final String PREFIX_LEGACY = "{encrypted}";

    private final @Nullable String appKey;
    private final @Nullable String appPublicKey;

    public ConfigurationValueDecryptor(@NotNull Map<String, String> bootstrapKeys) {
        this.appKey = bootstrapKeys.get(KEY_APP_KEY);
        this.appPublicKey = bootstrapKeys.get(KEY_APP_PUBLIC_KEY);
        if (appPublicKey != null && !appPublicKey.isBlank()) {
            log.debug("dtc.config.app-public-key loaded ({} chars)", appPublicKey.length());
        }
    }

    @Nullable
    public String decryptIfNeeded(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        if (value.startsWith(PREFIX_AES)) {
            return decryptAes(value.substring(PREFIX_AES.length()));
        }
        if (value.startsWith(PREFIX_RSA)) {
            return decryptRsa(value.substring(PREFIX_RSA.length()));
        }
        if (value.startsWith(PREFIX_LEGACY)) {
            return decryptLegacy(value.substring(PREFIX_LEGACY.length()));
        }
        return value;
    }

    @Nullable
    private String decryptAes(@NotNull String payload) {
        if (appKey == null || appKey.isBlank()) {
            log.warn("Cannot decrypt {} value: missing {}", PREFIX_AES, KEY_APP_KEY);
            return payload;
        }
        try {
            byte[] all = Base64.getDecoder().decode(payload.trim());
            if (all.length < 13) {
                throw new IllegalArgumentException("ciphertext too short");
            }
            byte[] iv = new byte[12];
            System.arraycopy(all, 0, iv, 0, 12);
            byte[] cipherBytes = new byte[all.length - 12];
            System.arraycopy(all, 12, cipherBytes, 0, cipherBytes.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, deriveAesKey(appKey), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            log.error("AES config decryption failed", e);
            return payload;
        }
    }

    @Nullable
    private String decryptRsa(@NotNull String payload) {
        if (appKey == null || !appKey.contains("BEGIN")) {
            log.warn("Cannot decrypt {} value: {} must be PEM private key", PREFIX_RSA, KEY_APP_KEY);
            return payload;
        }
        try {
            PrivateKey privateKey = loadPrivateKey(appKey);
            Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
            cipher.init(Cipher.DECRYPT_MODE, privateKey);
            byte[] plain = cipher.doFinal(Base64.getDecoder().decode(payload.trim()));
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            log.error("RSA config decryption failed", e);
            return payload;
        }
    }

    @Nullable
    private String decryptLegacy(@NotNull String payload) {
        try {
            return new String(Base64.getDecoder().decode(payload.trim()), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            log.warn("Legacy encrypted value is not valid Base64");
            return payload;
        }
    }

    @NotNull
    private static SecretKeySpec deriveAesKey(@NotNull String appKey) throws GeneralSecurityException {
        byte[] raw = appKey.getBytes(StandardCharsets.UTF_8);
        if (raw.length == 32) {
            return new SecretKeySpec(raw, "AES");
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(appKey.trim());
            if (decoded.length == 32) {
                return new SecretKeySpec(decoded, "AES");
            }
        } catch (IllegalArgumentException ignored) {
            // fall through to hash
        }
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return new SecretKeySpec(digest.digest(raw), "AES");
    }

    @NotNull
    private static PrivateKey loadPrivateKey(@NotNull String pem) throws GeneralSecurityException {
        String normalized = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replace("-----BEGIN RSA PRIVATE KEY-----", "")
                .replace("-----END RSA PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        byte[] keyBytes = Base64.getDecoder().decode(normalized);
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        return KeyFactory.getInstance("RSA").generatePrivate(spec);
    }

    /** 供测试与文档引用的键名。 */
    @NotNull
    public static String appKeyProperty() {
        return KEY_APP_KEY;
    }

    @NotNull
    public static String appPublicKeyProperty() {
        return KEY_APP_PUBLIC_KEY;
    }
}
