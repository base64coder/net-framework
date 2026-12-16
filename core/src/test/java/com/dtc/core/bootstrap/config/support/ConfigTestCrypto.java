package com.dtc.core.bootstrap.config.support;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 配置解密测试用的 AES/RSA 密文生成。
 */
public final class ConfigTestCrypto {

    private ConfigTestCrypto() {
    }

  @SuppressWarnings("unused")
    public static String aesAppKey32Bytes() {
        return "01234567890123456789012345678901";
    }

    public static String encryptAes(String plaintext, String appKey) throws Exception {
        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        SecretKeySpec key = deriveAesKey(appKey);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
        byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        byte[] all = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, all, 0, iv.length);
        System.arraycopy(encrypted, 0, all, iv.length, encrypted.length);
        return "{enc-aes}" + Base64.getEncoder().encodeToString(all);
    }

    public static String encryptLegacy(String plaintext) {
        return "{encrypted}" + Base64.getEncoder().encodeToString(plaintext.getBytes(StandardCharsets.UTF_8));
    }

    public static RsaMaterial generateRsa() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        String privatePem = toPkcs8Pem(pair.getPrivate().getEncoded());
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, pair.getPublic());
        byte[] cipherBytes = cipher.doFinal("rsa-secret".getBytes(StandardCharsets.UTF_8));
        String payload = "{enc-rsa}" + Base64.getEncoder().encodeToString(cipherBytes);
        return new RsaMaterial(privatePem, payload);
    }

    private static String toPkcs8Pem(byte[] encoded) {
        String body = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(encoded);
        return "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----";
    }

    private static SecretKeySpec deriveAesKey(String appKey) throws Exception {
        byte[] raw = appKey.getBytes(StandardCharsets.UTF_8);
        if (raw.length == 32) {
            return new SecretKeySpec(raw, "AES");
        }
        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
        return new SecretKeySpec(digest.digest(raw), "AES");
    }

    public record RsaMaterial(String privateKeyPem, String encryptedValue) {
    }
}
