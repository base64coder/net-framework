package com.dtc.gateway.auth;

import com.dtc.api.spi.GatewayTokenVerifier.VerifiedPrincipal;
import com.dtc.gateway.abac.AbacExpressionException;
import com.dtc.gateway.abac.GatewayOpcodeAuthorizer;
import com.dtc.gateway.abac.GatewayPolicySnapshotSyncer;
import com.dtc.gateway.abac.SafeAbacConditionEvaluator;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证对接 {@code Cinaval IAM + ABAC} 的 OIDC {@code ES256/RS256/HS256} 验签、8 大同构 Claims 提取、
 * {@code kid} 密钥轮转与 10s 防击穿冷却容灾、半态票据（{@code bindTicket/mfaPending/temp}）强制拒止，
 * 以及零反射 {@link SafeAbacConditionEvaluator}（含 {@code <= 32} AST 节点上限硬熔断）。
 */
class OidcJwksAndAbacEvaluatorTest {

    @Test
    void verifiesEs256AndRs256TokensAndExtractsAllEightCinavalClaims() throws Exception {
        ECKey ecKey = new ECKeyGenerator(Curve.P_256).keyID("ec-active-1").generate();
        RSAKey rsaKey = new RSAKeyGenerator(2048).keyID("rsa-verify-1").generate();
        JWKSet publicJwkSet = new JWKSet(List.of(ecKey.toPublicJWK(), rsaKey.toPublicJWK()));

        long fixedNowSec = 1_800_000_000L;
        GatewaySecurityConfig config = new GatewaySecurityConfig()
                .setJwtMode(GatewaySecurityConfig.JwtMode.JWKS)
                .setExpectedIssuer("https://iam.cinaval.com")
                .setExpectedAudience("game-gateway");

        SafeAbacConditionEvaluator evaluator = new SafeAbacConditionEvaluator();
        GatewayOpcodeAuthorizer authorizer = new GatewayOpcodeAuthorizer(config, evaluator);
        AsyncJwksKeySource keySource = new AsyncJwksKeySource(
                "", "", 10_000L, System::currentTimeMillis, publicJwkSet, null);

        try (OidcJwtVerifier verifier = new OidcJwtVerifier(config, keySource, authorizer, () -> fixedNowSec)) {
            // 1. ES256 正式令牌验签与 8 大 Claims 同构提取
            JWTClaimsSet esClaims = new JWTClaimsSet.Builder()
                    .issuer("https://iam.cinaval.com")
                    .audience("game-gateway")
                    .subject("900100200300")
                    .jwtID("jti-es-001")
                    .expirationTime(Date.from(Instant.ofEpochSecond(fixedNowSec + 900)))
                    .claim("tenantId", 1088L)
                    .claim("orgIds", List.of(10L, 20L, 30L))
                    .claim("appCode", "cinaval-arena")
                    .claim("roles", List.of("PLAYER", "GUILD_LEADER"))
                    .claim("perms", List.of("room:join", "match:start"))
                    .claim("attrs", Map.of("vipTier", 3, "region", "APAC"))
                    .claim("clientType", "APP")
                    .claim("sid", "sid-device-app-01")
                    .build();

            String esToken = signJwt(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID("ec-active-1").build(),
                    esClaims, new ECDSASigner(ecKey));

            Optional<VerifiedPrincipal> esResult = verifier.verifyAccessToken("Bearer " + esToken);
            assertTrue(esResult.isPresent());
            VerifiedPrincipal p = esResult.get();
            assertEquals(900100200300L, p.userId());
            assertEquals(1088L, p.tenantId());
            assertEquals(Set.of(10L, 20L, 30L), p.orgIds());
            assertEquals("cinaval-arena", p.appCode());
            assertEquals(Set.of("PLAYER", "GUILD_LEADER"), p.roles());
            assertEquals(Set.of("room:join", "match:start"), p.permissions());
            assertEquals(3L, ((Number) p.attributes().get("vipTier")).longValue());
            assertEquals("APAC", p.attributes().get("region"));
            assertEquals("APP", p.clientType());
            assertEquals("jti-es-001", p.jti());
            assertEquals("sid-device-app-01", p.sid());
            assertEquals(fixedNowSec + 900, p.expiresAtEpochSeconds());

            // 2. RS256 令牌（含无 kid 按算法自动过滤选钥）且缺失 clientType 时自动兜底为 "DEFAULT"
            JWTClaimsSet rsaClaims = new JWTClaimsSet.Builder()
                    .issuer("https://iam.cinaval.com")
                    .audience("game-gateway")
                    .subject("778899")
                    .expirationTime(Date.from(Instant.ofEpochSecond(fixedNowSec + 600)))
                    .build();
            // JWKSet 首元素为 ECKey，此处故意不传 kid，验证按 JWSHeader(RS256) 自动命中第 2 个 RSAKey
            String rsaTokenNoKid = signJwt(new JWSHeader(JWSAlgorithm.RS256),
                    rsaClaims, new RSASSASigner(rsaKey));

            Optional<VerifiedPrincipal> rsaResult = verifier.verifyAccessToken(rsaTokenNoKid);
            assertTrue(rsaResult.isPresent());
            assertEquals(778899L, rsaResult.get().userId());
            assertEquals("DEFAULT", rsaResult.get().clientType());
        }
    }

    @Test
    void supportsStaticPemPublicKeyAndHs256Modes() throws Exception {
        long nowSec = 1_800_000_000L;
        ECKey ecKey = new ECKeyGenerator(Curve.P_256).keyID("pem-key").generate();
        String pem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8))
                        .encodeToString(ecKey.toECPublicKey().getEncoded())
                + "\n-----END PUBLIC KEY-----";

        GatewaySecurityConfig pemCfg = new GatewaySecurityConfig()
                .setJwtMode(GatewaySecurityConfig.JwtMode.PUBLIC_KEY)
                .setStaticPublicKey(pem);
        GatewayOpcodeAuthorizer authz = new GatewayOpcodeAuthorizer(pemCfg, new SafeAbacConditionEvaluator());

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("12345")
                .expirationTime(Date.from(Instant.ofEpochSecond(nowSec + 300)))
                .build();

        try (OidcJwtVerifier pemVerifier = new OidcJwtVerifier(
                pemCfg,
                new AsyncJwksKeySource("", "", 10_000L, System::currentTimeMillis),
                authz,
                () -> nowSec)) {
            String esToken = signJwt(new JWSHeader(JWSAlgorithm.ES256), claims, new ECDSASigner(ecKey));
            assertTrue(pemVerifier.verifyAccessToken(esToken).isPresent());
        }

        String secret = "cinaval-hs256-super-secret-key-at-least-32-bytes!";
        GatewaySecurityConfig hsCfg = new GatewaySecurityConfig()
                .setJwtMode(GatewaySecurityConfig.JwtMode.HS256)
                .setHs256Secret(secret);
        try (OidcJwtVerifier hsVerifier = new OidcJwtVerifier(
                hsCfg,
                new AsyncJwksKeySource("", "", 10_000L, System::currentTimeMillis),
                new GatewayOpcodeAuthorizer(hsCfg, new SafeAbacConditionEvaluator()),
                () -> nowSec)) {
            String hsToken = signJwt(new JWSHeader(JWSAlgorithm.HS256), claims,
                    new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
            assertTrue(hsVerifier.verifyAccessToken(hsToken).isPresent());
        }
    }

    @Test
    void enforcesTenSecondCooldownOnUnknownKidAndPreservesStaleCacheOnRemoteFailure() throws Exception {
        ECKey keyV1 = new ECKeyGenerator(Curve.P_256).keyID("kid-v1").generate();
        ECKey keyV2 = new ECKeyGenerator(Curve.P_256).keyID("kid-v2").generate();

        AtomicLong fakeMillis = new AtomicLong(100_000L);
        AtomicInteger remoteFetchCalls = new AtomicInteger(0);
        AtomicReference<CompletableFuture<String>> nextRemoteResponse = new AtomicReference<>();

        JWKSet initialSet = new JWKSet(keyV1.toPublicJWK());
        AsyncJwksKeySource keySource = new AsyncJwksKeySource(
                "",
                "",
                10_000L,
                fakeMillis::get,
                initialSet,
                () -> {
                    remoteFetchCalls.incrementAndGet();
                    return nextRemoteResponse.get();
                });

        long nowSec = 1_800_000_000L;
        GatewaySecurityConfig cfg = new GatewaySecurityConfig().setJwtMode(GatewaySecurityConfig.JwtMode.JWKS);
        OidcJwtVerifier verifier = new OidcJwtVerifier(
                cfg, keySource, new GatewayOpcodeAuthorizer(cfg, new SafeAbacConditionEvaluator()), () -> nowSec);

        JWTClaimsSet validClaims = new JWTClaimsSet.Builder()
                .subject("50001")
                .expirationTime(Date.from(Instant.ofEpochSecond(nowSec + 600)))
                .build();
        String tokenV1 = signJwt(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID("kid-v1").build(),
                validClaims, new ECDSASigner(keyV1));
        String tokenV2 = signJwt(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID("kid-v2").build(),
                validClaims, new ECDSASigner(keyV2));

        // 1. 远端故障模拟：第一次遇到未知 kid-v2 触发后台重拉，即使远端报错，旧 kid-v1 仍可正常验签容灾
        nextRemoteResponse.set(CompletableFuture.failedFuture(new RuntimeException("IAM endpoint timeout")));
        assertFalse(verifier.verifyAccessToken(tokenV2).isPresent());
        assertEquals(1, remoteFetchCalls.get());

        // 10s 冷却期内再连续打入 15 次未知 kid，绝不重复击穿远端！
        fakeMillis.addAndGet(5_000L);
        for (int i = 0; i < 15; i++) {
            assertFalse(verifier.verifyAccessToken("header.payload.sig").isPresent());
            assertFalse(verifier.verifyAccessToken(tokenV2).isPresent());
        }
        assertEquals(1, remoteFetchCalls.get(), "10s cooldown lock must block stampede refreshes");
        assertTrue(verifier.verifyAccessToken(tokenV1).isPresent(), "Stale cached keyV1 must remain usable");

        // 2. 跨过 10_000ms 冷却窗口，远端返回双公钥 (kid-v1 + kid-v2)，再次遇到 kid-v2 触发异步刷新生效
        fakeMillis.addAndGet(5_001L); // total +10_001ms
        String rotatedJson = new JWKSet(List.of(keyV1.toPublicJWK(), keyV2.toPublicJWK())).toString();
        nextRemoteResponse.set(CompletableFuture.completedFuture(rotatedJson));

        assertFalse(verifier.verifyAccessToken(tokenV2).isPresent()); // 触发非阻塞异步刷新
        assertEquals(2, remoteFetchCalls.get());
        // 异步 CompletableFuture 已完成原子切换，此刻新旧双钥均可通过验签！
        assertTrue(verifier.verifyAccessToken(tokenV2).isPresent(), "Rotated kid-v2 must verify after async refresh");
        assertTrue(verifier.verifyAccessToken(tokenV1).isPresent(), "Overlap kid-v1 must also verify");

        // 3. SingleFlight 在途复用：并发调用 refreshAsync() 共享同一个未完成请求，绝不重复发起第二次拉取
        CompletableFuture<String> pendingRemote = new CompletableFuture<>();
        nextRemoteResponse.set(pendingRemote);
        CompletableFuture<Boolean> flight1 = keySource.refreshAsync();
        CompletableFuture<Boolean> flight2 = keySource.refreshAsync();
        assertEquals(3, remoteFetchCalls.get(), "In-flight SingleFlight must reuse active refresh future");
        pendingRemote.complete(rotatedJson);
        assertTrue(flight1.join());
        assertTrue(flight2.join());
    }

    @Test
    void strictlyRejectsBindTicketMfaPendingTempUseAndNonNumericSub() throws Exception {
        ECKey ecKey = new ECKeyGenerator(Curve.P_256).keyID("k1").generate();
        long nowSec = 1_800_000_000L;
        GatewaySecurityConfig cfg = new GatewaySecurityConfig().setJwtMode(GatewaySecurityConfig.JwtMode.JWKS);
        AsyncJwksKeySource ks = new AsyncJwksKeySource(
                "", "", 10_000L, System::currentTimeMillis, new JWKSet(ecKey.toPublicJWK()), null);
        OidcJwtVerifier verifier = new OidcJwtVerifier(
                cfg, ks, new GatewayOpcodeAuthorizer(cfg, new SafeAbacConditionEvaluator()), () -> nowSec);
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.ES256).keyID("k1").build();
        ECDSASigner signer = new ECDSASigner(ecKey);

        // 1. 携带 bindTicket / bind_ticket 半态票据 -> 拒止
        String bindTicketJwt = signJwt(header, new JWTClaimsSet.Builder()
                .subject("10001")
                .expirationTime(Date.from(Instant.ofEpochSecond(nowSec + 300)))
                .claim("bindTicket", "bt_wechat_pending_991")
                .build(), signer);
        assertTrue(verifier.verifyAccessToken(bindTicketJwt).isEmpty());

        String snakeBindTicketJwt = signJwt(header, new JWTClaimsSet.Builder()
                .subject("10001")
                .expirationTime(Date.from(Instant.ofEpochSecond(nowSec + 300)))
                .claim("bind_ticket", "bt_snake_pending_992")
                .build(), signer);
        assertTrue(verifier.verifyAccessToken(snakeBindTicketJwt).isEmpty());

        // 2. 携带 mfaPending=true 或 mfa_pending=1 半态票据 -> 拒止
        String mfaPendingJwt = signJwt(header, new JWTClaimsSet.Builder()
                .subject("10001")
                .expirationTime(Date.from(Instant.ofEpochSecond(nowSec + 300)))
                .claim("mfaPending", true)
                .build(), signer);
        assertTrue(verifier.verifyAccessToken(mfaPendingJwt).isEmpty());

        String snakeNumericMfaJwt = signJwt(header, new JWTClaimsSet.Builder()
                .subject("10001")
                .expirationTime(Date.from(Instant.ofEpochSecond(nowSec + 300)))
                .claim("mfa_pending", 1)
                .build(), signer);
        assertTrue(verifier.verifyAccessToken(snakeNumericMfaJwt).isEmpty());

        // 3. 携带 token_use="temp" -> 拒止
        String tempTokenJwt = signJwt(header, new JWTClaimsSet.Builder()
                .subject("10001")
                .expirationTime(Date.from(Instant.ofEpochSecond(nowSec + 300)))
                .claim("token_use", "temp")
                .build(), signer);
        assertTrue(verifier.verifyAccessToken(tempTokenJwt).isEmpty());

        // 4. 非数值型 sub -> 拒止
        String nonNumericSubJwt = signJwt(header, new JWTClaimsSet.Builder()
                .subject("oauth_unbound_visitor")
                .expirationTime(Date.from(Instant.ofEpochSecond(nowSec + 300)))
                .build(), signer);
        assertTrue(verifier.verifyAccessToken(nonNumericSubJwt).isEmpty());
    }

    @Test
    void evaluatesEdgeAbacPoliciesAndBlocksExpressionsExceeding32AstNodes() {
        GatewaySecurityConfig cfg = new GatewaySecurityConfig()
                .setAbacEnabled(true)
                .setAbacAppCode("cinaval-arena");
        SafeAbacConditionEvaluator evaluator = new SafeAbacConditionEvaluator();
        GatewayOpcodeAuthorizer authorizer = new GatewayOpcodeAuthorizer(cfg, evaluator);
        GatewayPolicySnapshotSyncer syncer = new GatewayPolicySnapshotSyncer(cfg, authorizer);

        String snapshotJson = """
                {
                  "version": "v42",
                  "appCode": "cinaval-arena",
                  "rules": [
                    {
                      "id": "allow-vip-room",
                      "effect": "ALLOW",
                      "role": "PLAYER",
                      "resource": "opcode:4:101",
                      "cond": "sub.vipTier >= 2 && env.clientType in ['APP', 'WEB'] && !(sub.muted == true)"
                    },
                    {
                      "id": "deny-region-lock",
                      "effect": "DENY",
                      "resource": "opcode:4:*",
                      "cond": "sub.region not in ['APAC', 'EU']"
                    },
                    {
                      "id": "allow-basic-lobby",
                      "effect": "ALLOW",
                      "resource": "opcode:2:*",
                      "cond": "sub.roles contains 'PLAYER'"
                    }
                  ]
                }
                """;
        assertTrue(syncer.applySnapshotJson(snapshotJson, "\"v42\""));
        assertEquals("\"v42\"", syncer.getCurrentEtag());

        VerifiedPrincipal vipAppPlayer = new VerifiedPrincipal(
                1001L, 88L, Set.of(1L), "cinaval-arena",
                Set.of("PLAYER"), Set.of(),
                Map.of("vipTier", 3, "region", "APAC", "muted", false),
                "APP", "j1", "s1", 1_900_000_000L);

        VerifiedPrincipal lowVipPlayer = new VerifiedPrincipal(
                1002L, 88L, Set.of(1L), "cinaval-arena",
                Set.of("PLAYER"), Set.of(),
                Map.of("vipTier", 1, "region", "APAC"),
                "APP", "j2", "s2", 1_900_000_000L);

        VerifiedPrincipal blockedRegionVip = new VerifiedPrincipal(
                1003L, 88L, Set.of(1L), "cinaval-arena",
                Set.of("PLAYER"), Set.of(),
                Map.of("vipTier", 5, "region", "RESTRICTED"),
                "WEB", "j3", "s3", 1_900_000_000L);

        assertTrue(authorizer.isAllowed(vipAppPlayer, 4, 101), "VIP3 APP player in APAC must pass");
        assertTrue(authorizer.isAllowed(lowVipPlayer, 2, 10), "Basic lobby wildcard rule must pass");
        assertFalse(authorizer.isAllowed(lowVipPlayer, 4, 101), "VIP1 must be blocked by sub.vipTier >= 2");
        assertFalse(authorizer.isAllowed(blockedRegionVip, 4, 101), "DENY rule must override ALLOW");
        assertFalse(authorizer.isAllowed(vipAppPlayer, 9, 1), "Unmatched opcode must default-deny");

        // 强制校验：超过 32 个 AST 节点的复杂表达式立即熔断拒止
        StringBuilder oversized = new StringBuilder("sub.vipTier >= 1");
        for (int i = 0; i < 15; i++) {
            oversized.append(" && sub.vipTier >= ").append(i);
        }
        AbacExpressionException limitEx = assertThrows(
                AbacExpressionException.class,
                () -> evaluator.compile(oversized.toString()));
        assertTrue(limitEx.getMessage().contains("32"));

        // 强制校验：深层括号嵌套（> 32 层）立即熔断抛 AbacExpressionException，防止递归栈溢出
        String deepParens = "(".repeat(35) + "sub.vipTier >= 1" + ")".repeat(35);
        AbacExpressionException parenEx = assertThrows(
                AbacExpressionException.class,
                () -> evaluator.compile(deepParens));
        assertTrue(parenEx.getMessage().contains("nesting depth"));

        // 强制校验：非法命名空间或方法调用表达式注入立即拦截
        assertThrows(AbacExpressionException.class, () -> evaluator.compile("Runtime.getRuntime() == null"));
        assertThrows(AbacExpressionException.class, () -> evaluator.compile("sub.toString() == 'x'"));
    }

    private static String signJwt(JWSHeader header, JWTClaimsSet claims, JWSSigner signer) throws JOSEException {
        SignedJWT jwt = new SignedJWT(header, claims);
        jwt.sign(signer);
        return jwt.serialize();
    }
}
