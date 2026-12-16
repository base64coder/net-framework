package com.dtc.gateway.abac;

import com.dtc.api.spi.GatewayTokenVerifier.VerifiedPrincipal;
import com.dtc.gateway.auth.GatewaySecurityConfig;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 网关热路径零 IO 边缘级 Opcode ABAC 判权器。
 * <ul>
 *   <li>当未开启 ABAC 且未注入策略快照时默认放行，交由后端服细粒度鉴权；</li>
 *   <li>当已开启 ABAC 或已加载运行时快照时，纯内存执行 {@code DENY 优先 + 显式 ALLOW 准入} 判定。</li>
 * </ul>
 */
@Singleton
public class GatewayOpcodeAuthorizer {

    private final GatewaySecurityConfig config;
    private final SafeAbacConditionEvaluator evaluator;
    private final AtomicReference<AbacPolicyRule.Snapshot> activeSnapshot = new AtomicReference<>();

    @Inject
    public GatewayOpcodeAuthorizer(GatewaySecurityConfig config, SafeAbacConditionEvaluator evaluator) {
        this.config = Objects.requireNonNull(config, "config");
        this.evaluator = Objects.requireNonNull(evaluator, "evaluator");
    }

    public void updateSnapshot(AbacPolicyRule.Snapshot snapshot) {
        this.activeSnapshot.set(snapshot);
    }

    public AbacPolicyRule.Snapshot getActiveSnapshot() {
        return activeSnapshot.get();
    }

    public SafeAbacConditionEvaluator getEvaluator() {
        return evaluator;
    }

    public boolean isAllowed(VerifiedPrincipal principal, int moduleId, int cmdId) {
        if (principal == null) {
            return false;
        }
        AbacPolicyRule.Snapshot snapshot = activeSnapshot.get();
        if (!config.isAbacEnabled() && snapshot == null) {
            return true;
        }
        // 支持 JWT permissions 直接携带 opcode:module:cmd 或 opcode:module:* 细粒度权限码
        String exactPerm = "opcode:" + moduleId + ":" + cmdId;
        String moduleWildcardPerm = "opcode:" + moduleId + ":*";
        if (snapshot == null) {
            Set<String> perms = principal.permissions();
            return perms != null && (perms.contains("*") || perms.contains("opcode:*:*")
                    || perms.contains(moduleWildcardPerm) || perms.contains(exactPerm));
        }

        SafeAbacConditionEvaluator.EvaluationContext evalCtx = null;
        boolean matchedAllow = false;

        for (AbacPolicyRule rule : snapshot.rules()) {
            if (!matchesTarget(rule, principal, moduleId, cmdId)) {
                continue;
            }
            if (rule.compiledCondition() != null) {
                if (evalCtx == null) {
                    evalCtx = buildContext(principal, moduleId, cmdId);
                }
                if (!rule.compiledCondition().evaluate(evalCtx)) {
                    continue;
                }
            }
            if (rule.effect() == AbacPolicyRule.Effect.DENY) {
                return false;
            }
            matchedAllow = true;
        }
        return matchedAllow;
    }

    private static boolean matchesTarget(AbacPolicyRule rule, VerifiedPrincipal principal, int moduleId, int cmdId) {
        if (!rule.matchesResource(moduleId, cmdId)) {
            return false;
        }
        if (rule.tenantId() != null && !Objects.equals(rule.tenantId(), principal.tenantId())) {
            return false;
        }
        if (rule.appCode() != null && !rule.appCode().isBlank() && !"*".equals(rule.appCode())) {
            if (!rule.appCode().equals(principal.appCode())) {
                return false;
            }
        }
        if (!rule.userIds().isEmpty() && !rule.userIds().contains(principal.userId())) {
            return false;
        }
        if (!rule.roles().isEmpty() && !rule.roles().contains("*")) {
            Set<String> userRoles = principal.roles();
            if (userRoles == null || userRoles.isEmpty()) {
                return false;
            }
            boolean hasAnyRole = false;
            for (String requiredRole : rule.roles()) {
                if (userRoles.contains(requiredRole)) {
                    hasAnyRole = true;
                    break;
                }
            }
            if (!hasAnyRole) {
                return false;
            }
        }
        return true;
    }

    public static SafeAbacConditionEvaluator.EvaluationContext buildContext(
            VerifiedPrincipal principal, int moduleId, int cmdId) {
        Map<String, Object> sub = new HashMap<>();
        if (principal.attributes() != null && !principal.attributes().isEmpty()) {
            // 先铺平 attrs（如 sub.vipTier），并保留 sub.attrs.<key> 双路径访问兼容
            sub.putAll(principal.attributes());
            sub.put("attrs", principal.attributes());
        }
        sub.put("userId", principal.userId());
        sub.put("tenantId", principal.tenantId());
        sub.put("orgIds", principal.orgIds());
        sub.put("appCode", principal.appCode());
        sub.put("roles", principal.roles());
        sub.put("perms", principal.permissions());
        sub.put("permissions", principal.permissions());
        sub.put("clientType", principal.clientType());

        Map<String, Object> res = Map.of(
                "moduleId", (long) moduleId,
                "cmdId", (long) cmdId,
                "opcode", "opcode:" + moduleId + ":" + cmdId
        );

        Map<String, Object> env = new HashMap<>(4);
        env.put("clientType", principal.clientType() == null ? "DEFAULT" : principal.clientType());
        env.put("appCode", principal.appCode() == null ? "" : principal.appCode());
        if (principal.tenantId() != null) {
            env.put("tenantId", principal.tenantId());
        }
        env.put("nowEpochSeconds", Instant.now().getEpochSecond());

        return new SafeAbacConditionEvaluator.EvaluationContext(sub, res, env);
    }
}
