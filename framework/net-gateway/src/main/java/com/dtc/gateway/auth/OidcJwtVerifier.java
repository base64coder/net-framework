package com.dtc.gateway.auth;

import com.dtc.api.spi.GatewayTokenVerifier;
import com.dtc.gateway.abac.GatewayOpcodeAuthorizer;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.text.ParseException;
import java.time.Instant;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * 对接 {@code Cinaval IAM} 的 OIDC 1.0 / OAuth 2.1 三模式（{@code JWKS | PUBLIC_KEY | HS256}）令牌验签器。
 * <ul>
 *   <li>热路径 100% 纯内存无锁验签（{@code ES256} EC P-256 / {@code RS256} / {@code HS256}）；</li>
 *   <li>强制拦截半态票据：{@code bindTicket}、{@code mfaPending=true}、{@code token_use="temp"} 或缺失数值型 {@code sub}；</li>
 *   <li>精确提取 8 大同构 Claims（{@code userId, tenantId, orgIds, appCode, roles, perms, attrs, clientType}）及 {@code jti/sid/exp}。</li>
 * </ul>
 */
@Singleton
public class OidcJwtVerifier implements GatewayTokenVerifier, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(OidcJwtVerifier.class);
    public static final String DEFAULT_CLIENT_TYPE = "DEFAULT";
    private static final Set<String> FORBIDDEN_TEMP_TOKEN_USES = Set.of("temp", "pre_auth", "bind", "mfa", "refresh");

    private final GatewaySecurityConfig config;
    private final AsyncJwksKeySource jwksKeySource;
    private final GatewayOpcodeAuthorizer opcodeAuthorizer;
    private final LongSupplier epochSecondClock;
    private volatile Predicate<VerifiedPrincipal> revocationChecker = principal -> false;

    private final PublicKey parsedStaticPublicKey;
    private final JWKSet parsedStaticJwkSet;
    private final JWSVerifier hs256Verifier;

    @Inject
    public OidcJwtVerifier(GatewaySecurityConfig config, GatewayOpcodeAuthorizer opcodeAuthorizer) {
        this(
                config,
                new AsyncJwksKeySource(
                        config.getJwksUri(),
                        config.getOidcDiscoveryUri(),
                        config.getJwksUnknownKidCooldownMillis(),
                        System::currentTimeMillis),
                opcodeAuthorizer,
                () -> Instant.now().getEpochSecond());
        if (config.getJwtMode() == GatewaySecurityConfig.JwtMode.JWKS
                && ((config.getJwksUri() != null && !config.getJwksUri().isBlank())
                        || (config.getOidcDiscoveryUri() != null && !config.getOidcDiscoveryUri().isBlank()))) {
            this.jwksKeySource.startPeriodicRefresh(config.getJwksRefreshIntervalSeconds());
        }
    }

    public OidcJwtVerifier(
            GatewaySecurityConfig config,
            AsyncJwksKeySource jwksKeySource,
            GatewayOpcodeAuthorizer opcodeAuthorizer,
            LongSupplier epochSecondClock) {
        this.config = Objects.requireNonNull(config, "config");
        this.jwksKeySource = Objects.requireNonNull(jwksKeySource, "jwksKeySource");
        this.opcodeAuthorizer = Objects.requireNonNull(opcodeAuthorizer, "opcodeAuthorizer");
        this.epochSecondClock = Objects.requireNonNull(epochSecondClock, "epochSecondClock");

        PublicKey staticPk = null;
        JWKSet staticSet = null;
        JWSVerifier mac = null;
        if (config.getJwtMode() == GatewaySecurityConfig.JwtMode.PUBLIC_KEY) {
            String rawKey = config.getStaticPublicKey();
            if (rawKey != null && !rawKey.isBlank()) {
                String trimmed = rawKey.trim();
                if (trimmed.startsWith("{")) {
                    staticSet = parseStaticJwkOrSet(trimmed);
                } else {
                    staticPk = parsePemPublicKey(trimmed);
                }
            }
        } else if (config.getJwtMode() == GatewaySecurityConfig.JwtMode.HS256) {
            String secret = config.getHs256Secret();
            if (secret != null && !secret.isBlank()) {
                try {
                    mac = new MACVerifier(secret.getBytes(StandardCharsets.UTF_8));
                } catch (JOSEException e) {
                    throw new IllegalArgumentException("Invalid HS256 secret (must be >= 32 bytes)", e);
                }
            }
        }
        this.parsedStaticPublicKey = staticPk;
        this.parsedStaticJwkSet = staticSet;
        this.hs256Verifier = mac;
    }

    public void setRevocationChecker(Predicate<VerifiedPrincipal> revocationChecker) {
        this.revocationChecker = revocationChecker == null ? (p -> false) : revocationChecker;
    }

    public AsyncJwksKeySource getJwksKeySource() {
        return jwksKeySource;
    }

    @Override
    public Optional<VerifiedPrincipal> verifyAccessToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        String token = stripBearerPrefix(rawToken.trim());
        if (token.isEmpty()) {
            return Optional.empty();
        }

        try {
            SignedJWT signedJwt = SignedJWT.parse(token);
            JWSHeader header = signedJwt.getHeader();
            if (!verifySignature(signedJwt, header)) {
                return Optional.empty();
            }

            JWTClaimsSet claims = signedJwt.getJWTClaimsSet();
            if (!validateStandardAndHalfStateClaims(claims)) {
                return Optional.empty();
            }

            VerifiedPrincipal principal = extractPrincipal(claims);
            if (principal == null || revocationChecker.test(principal)) {
                return Optional.empty();
            }
            return Optional.of(principal);
        } catch (ParseException | JOSEException | RuntimeException e) {
            log.debug("Rejected OIDC JWT access token: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public boolean isAllowedOpcode(VerifiedPrincipal principal, int moduleId, int cmdId) {
        return opcodeAuthorizer.isAllowed(principal, moduleId, cmdId);
    }

    private boolean verifySignature(SignedJWT signedJwt, JWSHeader header) throws JOSEException {
        JWSAlgorithm alg = header.getAlgorithm();
        return switch (config.getJwtMode()) {
            case HS256 -> {
                if (!JWSAlgorithm.HS256.equals(alg) || hs256Verifier == null) {
                    yield false;
                }
                yield signedJwt.verify(hs256Verifier);
            }
            case PUBLIC_KEY -> {
                if (!isSupportedAsymmetricAlg(alg)) {
                    yield false;
                }
                if (parsedStaticJwkSet != null) {
                    JWK jwk = AsyncJwksKeySource.selectMatchingKey(parsedStaticJwkSet, header.getKeyID(), alg);
                    yield jwk != null && verifyWithJwk(signedJwt, alg, jwk);
                }
                yield parsedStaticPublicKey != null && verifyWithPublicKey(signedJwt, alg, parsedStaticPublicKey);
            }
            case JWKS -> {
                if (!isSupportedAsymmetricAlg(alg)) {
                    yield false;
                }
                JWK jwk = jwksKeySource.resolveKeyNonBlocking(header.getKeyID(), alg);
                yield jwk != null && verifyWithJwk(signedJwt, alg, jwk);
            }
        };
    }

    private static boolean isSupportedAsymmetricAlg(JWSAlgorithm alg) {
        return JWSAlgorithm.ES256.equals(alg) || JWSAlgorithm.RS256.equals(alg);
    }

    private static boolean verifyWithJwk(SignedJWT signedJwt, JWSAlgorithm alg, JWK jwk) throws JOSEException {
        if (JWSAlgorithm.ES256.equals(alg) && jwk instanceof ECKey ecKey) {
            if (!Curve.P_256.equals(ecKey.getCurve())) {
                return false;
            }
            return signedJwt.verify(new ECDSAVerifier(ecKey.toECPublicKey()));
        }
        if (JWSAlgorithm.RS256.equals(alg) && jwk instanceof RSAKey rsaKey) {
            return signedJwt.verify(new RSASSAVerifier(rsaKey.toRSAPublicKey()));
        }
        return false;
    }

    private static boolean verifyWithPublicKey(SignedJWT signedJwt, JWSAlgorithm alg, PublicKey publicKey)
            throws JOSEException {
        if (JWSAlgorithm.ES256.equals(alg) && publicKey instanceof ECPublicKey ecPk) {
            return signedJwt.verify(new ECDSAVerifier(ecPk));
        }
        if (JWSAlgorithm.RS256.equals(alg) && publicKey instanceof RSAPublicKey rsaPk) {
            return signedJwt.verify(new RSASSAVerifier(rsaPk));
        }
        return false;
    }

    private boolean validateStandardAndHalfStateClaims(JWTClaimsSet claims) {
        if (claims == null) {
            return false;
        }
        Map<String, Object> rawClaims = claims.getClaims();

        // 1. 强制拦截半态票据：bindTicket/bind_ticket、mfaPending/mfa_pending、token_use="temp"
        if (hasTruthyBindTicket(rawClaims.get("bindTicket"))
                || hasTruthyBindTicket(rawClaims.get("bind_ticket"))) {
            return false;
        }
        if (isPendingFlagTrue(rawClaims.get("mfaPending"))
                || isPendingFlagTrue(rawClaims.get("mfa_pending"))) {
            return false;
        }
        String tokenUse = firstNonBlankString(rawClaims.get("token_use"), rawClaims.get("tokenUse"));
        if (tokenUse != null && FORBIDDEN_TEMP_TOKEN_USES.contains(tokenUse.trim().toLowerCase(Locale.ROOT))) {
            return false;
        }

        // 2. 校验时间窗（exp 必填 + nbf 选填 + 时钟偏移宽容）
        Date exp = claims.getExpirationTime();
        if (exp == null) {
            return false;
        }
        long now = epochSecondClock.getAsLong();
        long skew = Math.max(0L, config.getClockSkewSeconds());
        if (exp.toInstant().getEpochSecond() + skew <= now) {
            return false;
        }
        Date nbf = claims.getNotBeforeTime();
        if (nbf != null && nbf.toInstant().getEpochSecond() - skew > now) {
            return false;
        }

        // 3. 校验可选 issuer / audience
        String expectedIss = config.getExpectedIssuer();
        if (expectedIss != null && !expectedIss.isBlank() && !expectedIss.equals(claims.getIssuer())) {
            return false;
        }
        String expectedAud = config.getExpectedAudience();
        if (expectedAud != null && !expectedAud.isBlank()) {
            List<String> aud = claims.getAudience();
            if (aud == null || !aud.contains(expectedAud)) {
                return false;
            }
        }
        return true;
    }

    private static VerifiedPrincipal extractPrincipal(JWTClaimsSet claims) {
        String sub = claims.getSubject();
        if (sub == null || sub.isBlank()) {
            return null;
        }
        final long userId;
        try {
            userId = Long.parseLong(sub.trim());
        } catch (NumberFormatException e) {
            return null;
        }

        Map<String, Object> raw = claims.getClaims();
        Long tenantId = toNullableLong(firstNonNull(raw.get("tenantId"), raw.get("tenant_id")));
        Set<Long> orgIds = toLongSet(firstNonNull(raw.get("orgIds"), raw.get("org_ids")));
        String appCode = defaultString(firstNonBlankString(raw.get("appCode"), raw.get("app_code")), "");
        Set<String> roles = toStringSet(raw.get("roles"));
        Set<String> perms = toStringSet(firstNonNull(raw.get("perms"), raw.get("permissions")));
        Map<String, Object> attrs = toObjectMap(firstNonNull(raw.get("attrs"), raw.get("attributes")));
        String clientType = defaultString(
                firstNonBlankString(raw.get("clientType"), raw.get("client_type")),
                DEFAULT_CLIENT_TYPE);
        String jti = defaultString(claims.getJWTID(), "");
        String sid = defaultString(firstNonBlankString(raw.get("sid"), raw.get("session_state")), "");
        long expSeconds = claims.getExpirationTime().toInstant().getEpochSecond();

        return new VerifiedPrincipal(
                userId,
                tenantId,
                orgIds,
                appCode,
                roles,
                perms,
                attrs,
                clientType,
                jti,
                sid,
                expSeconds);
    }

    private static String stripBearerPrefix(String token) {
        if (token.length() > 7 && token.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return token.substring(7).trim();
        }
        return token;
    }

    private static Object firstNonNull(Object first, Object second) {
        return first != null ? first : second;
    }

    private static String firstNonBlankString(Object first, Object second) {
        if (first != null && !String.valueOf(first).isBlank()) {
            return String.valueOf(first).trim();
        }
        if (second != null && !String.valueOf(second).isBlank()) {
            return String.valueOf(second).trim();
        }
        return null;
    }

    private static String defaultString(String val, String fallback) {
        return (val == null || val.isBlank()) ? fallback : val;
    }

    private static Long toNullableLong(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number num) {
            return num.longValue();
        }
        String str = String.valueOf(raw).trim();
        if (str.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(str);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static Set<Long> toLongSet(Object raw) {
        if (!(raw instanceof Collection<?> col) || col.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Long> out = new LinkedHashSet<>(col.size());
        for (Object item : col) {
            Long parsed = toNullableLong(item);
            if (parsed != null) {
                out.add(parsed);
            }
        }
        return Collections.unmodifiableSet(out);
    }

    private static Set<String> toStringSet(Object raw) {
        if (!(raw instanceof Collection<?> col) || col.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> out = new LinkedHashSet<>(col.size());
        for (Object item : col) {
            if (item != null) {
                String s = String.valueOf(item).trim();
                if (!s.isEmpty()) {
                    out.add(s);
                }
            }
        }
        return Collections.unmodifiableSet(out);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> toObjectMap(Object raw) {
        if (!(raw instanceof Map<?, ?> map) || map.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Object> copy = new LinkedHashMap<>(map.size());
        map.forEach((k, v) -> {
            if (k != null && v != null) {
                copy.put(String.valueOf(k), v);
            }
        });
        return Collections.unmodifiableMap(copy);
    }

    private static boolean hasTruthyBindTicket(Object raw) {
        if (raw == null || Boolean.FALSE.equals(raw)) {
            return false;
        }
        if (raw instanceof Number num) {
            return num.longValue() != 0L;
        }
        String s = String.valueOf(raw).trim();
        return !s.isEmpty() && !"false".equals(s.toLowerCase(Locale.ROOT)) && !"0".equals(s);
    }

    private static boolean isPendingFlagTrue(Object raw) {
        if (raw == null) {
            return false;
        }
        if (raw instanceof Boolean b) {
            return b;
        }
        if (raw instanceof Number num) {
            return num.longValue() != 0L;
        }
        String s = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        return "true".equals(s) || "1".equals(s);
    }

    private static JWKSet parseStaticJwkOrSet(String json) {
        try {
            if (json.contains("\"keys\"")) {
                return JWKSet.parse(json);
            }
            return new JWKSet(JWK.parse(json));
        } catch (ParseException e) {
            throw new IllegalArgumentException("Failed to parse static JWK/JWKSet JSON", e);
        }
    }

    private static PublicKey parsePemPublicKey(String pem) {
        String normalized = pem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] der = Base64.getDecoder().decode(normalized);
        X509EncodedKeySpec spec = new X509EncodedKeySpec(der);
        try {
            return KeyFactory.getInstance("EC").generatePublic(spec);
        } catch (Exception ignored) {
            try {
                return KeyFactory.getInstance("RSA").generatePublic(spec);
            } catch (Exception e) {
                throw new IllegalArgumentException("Unsupported X.509 PEM public key (expected EC or RSA)", e);
            }
        }
    }

    @PreDestroy
    @Override
    public void close() {
        jwksKeySource.close();
    }
}
