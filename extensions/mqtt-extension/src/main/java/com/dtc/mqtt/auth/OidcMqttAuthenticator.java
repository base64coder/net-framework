package com.dtc.mqtt.auth;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.api.spi.GatewayTokenVerifier;
import com.dtc.core.network.mqtt.auth.AllowAllMqttAuthenticator;
import com.dtc.core.network.mqtt.auth.MqttAuthResult;
import com.dtc.core.network.mqtt.auth.MqttAuthenticator;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 基于 {@link GatewayTokenVerifier}（Cinaval IAM OIDC JWT）的 MQTT CONNECT 认证器。
 * <p>当配置了 {@link GatewayTokenVerifier} 且客户端 {@code password} 携带 {@code xxx.yyy.zzz} 形态的
 * JWT（兼容可选 {@code Bearer } 前缀）时执行离线验签；未配置 OIDC 验签器时平滑回退至默认认证器，
 * 保持存量 MQTT 联机测试 100% 兼容。
 */
@Singleton
public class OidcMqttAuthenticator implements MqttAuthenticator {

    private static final Logger log = LoggerFactory.getLogger(OidcMqttAuthenticator.class);
    private static final String BEARER_PREFIX = "Bearer ";

    @Nullable
    private volatile GatewayTokenVerifier tokenVerifier;

    @NotNull
    private volatile MqttAuthenticator fallbackAuthenticator;

    private volatile boolean requireJwtToken = false;

    @Inject
    public OidcMqttAuthenticator() {
        this(null, new AllowAllMqttAuthenticator());
    }

    public OidcMqttAuthenticator(@Nullable GatewayTokenVerifier tokenVerifier) {
        this(tokenVerifier, new AllowAllMqttAuthenticator());
    }

    public OidcMqttAuthenticator(
            @Nullable GatewayTokenVerifier tokenVerifier,
            @NotNull MqttAuthenticator fallbackAuthenticator) {
        this.tokenVerifier = tokenVerifier;
        this.fallbackAuthenticator = Objects.requireNonNull(fallbackAuthenticator, "fallbackAuthenticator");
    }

    @com.google.inject.Inject(optional = true)
    public void setTokenVerifier(@Nullable GatewayTokenVerifier tokenVerifier) {
        this.tokenVerifier = tokenVerifier;
    }

    @Nullable
    public GatewayTokenVerifier getTokenVerifier() {
        return tokenVerifier;
    }

    public void setFallbackAuthenticator(@NotNull MqttAuthenticator fallbackAuthenticator) {
        this.fallbackAuthenticator = Objects.requireNonNull(fallbackAuthenticator, "fallbackAuthenticator");
    }

    public void setRequireJwtToken(boolean requireJwtToken) {
        this.requireJwtToken = requireJwtToken;
    }

    @Override
    @NotNull
    public MqttAuthResult authenticate(@NotNull Mqtt3Connect connect) {
        GatewayTokenVerifier verifier = this.tokenVerifier;
        if (verifier == null) {
            return fallbackAuthenticator.authenticate(connect);
        }

        String candidateToken = extractCandidateToken(connect.getPassword());
        if (candidateToken != null && looksLikeCompactJwt(candidateToken)) {
            try {
                Optional<GatewayTokenVerifier.VerifiedPrincipal> verified = verifier.verifyAccessToken(candidateToken);
                if (verified.isEmpty()) {
                    log.warn("MQTT OIDC JWT verification rejected for clientId={}", connect.getClientIdentifier());
                    return new MqttAuthResult(false, MqttConnAckReturnCode.REFUSED_BAD_USERNAME_OR_PASSWORD);
                }
                GatewayTokenVerifier.VerifiedPrincipal principal = verified.get();
                if (principal.expiresAtEpochSeconds() > 0
                        && principal.expiresAtEpochSeconds() < Instant.now().getEpochSecond()) {
                    log.warn("MQTT OIDC JWT expired for clientId={}, userId={}",
                            connect.getClientIdentifier(), principal.userId());
                    return new MqttAuthResult(false, MqttConnAckReturnCode.REFUSED_NOT_AUTHORIZED);
                }
                return MqttAuthResult.ok();
            } catch (Exception e) {
                log.warn("MQTT OIDC JWT verification error for clientId={}: {}",
                        connect.getClientIdentifier(), e.getMessage());
                return new MqttAuthResult(false, MqttConnAckReturnCode.REFUSED_NOT_AUTHORIZED);
            }
        }

        if (requireJwtToken) {
            log.warn("MQTT CONNECT missing required OIDC JWT password for clientId={}", connect.getClientIdentifier());
            return new MqttAuthResult(false, MqttConnAckReturnCode.REFUSED_NOT_AUTHORIZED);
        }

        return fallbackAuthenticator.authenticate(connect);
    }

    @Nullable
    private static String extractCandidateToken(@Nullable byte[] passwordBytes) {
        if (passwordBytes == null || passwordBytes.length == 0) {
            return null;
        }
        String text = new String(passwordBytes, StandardCharsets.UTF_8).trim();
        if (text.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            text = text.substring(BEARER_PREFIX.length()).trim();
        }
        return text.isEmpty() ? null : text;
    }

    static boolean looksLikeCompactJwt(@NotNull String token) {
        int firstDot = token.indexOf('.');
        if (firstDot <= 0) {
            return false;
        }
        int secondDot = token.indexOf('.', firstDot + 1);
        if (secondDot <= firstDot + 1 || secondDot >= token.length() - 1) {
            return false;
        }
        if (token.indexOf('.', secondDot + 1) != -1) {
            return false;
        }
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (Character.isWhitespace(c)) {
                return false;
            }
        }
        return true;
    }
}
