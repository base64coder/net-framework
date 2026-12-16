package com.dtc.gateway.abac;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * 边缘级 Opcode ABAC 策略规则与不可变快照模型。
 * 资源匹配格式支持：{@code "*"}, {@code "opcode:*:*"}, {@code "opcode:{module}:*"}, {@code "opcode:{module}:{cmd}"}。
 */
public record AbacPolicyRule(
        String id,
        Effect effect,
        Long tenantId,
        String appCode,
        Set<String> roles,
        Set<Long> userIds,
        String resource,
        String condition,
        SafeAbacConditionEvaluator.CompiledExpression compiledCondition) {

    public enum Effect {
        ALLOW,
        DENY
    }

    public AbacPolicyRule {
        effect = effect == null ? Effect.ALLOW : effect;
        roles = roles == null ? Collections.emptySet() : Set.copyOf(roles);
        userIds = userIds == null ? Collections.emptySet() : Set.copyOf(userIds);
        resource = (resource == null || resource.isBlank()) ? "*" : resource.trim();
    }

    public static AbacPolicyRule of(
            String id,
            Effect effect,
            Long tenantId,
            String appCode,
            Set<String> roles,
            Set<Long> userIds,
            String resource,
            String condition,
            SafeAbacConditionEvaluator evaluator) {
        SafeAbacConditionEvaluator.CompiledExpression compiled = null;
        if (condition != null && !condition.isBlank()) {
            compiled = evaluator.compile(condition);
        }
        return new AbacPolicyRule(id, effect, tenantId, appCode, roles, userIds, resource, condition, compiled);
    }

    public boolean matchesResource(int moduleId, int cmdId) {
        if ("*".equals(resource) || "opcode:*:*".equals(resource)) {
            return true;
        }
        String moduleWildcard = "opcode:" + moduleId + ":*";
        if (moduleWildcard.equals(resource)) {
            return true;
        }
        String exact = "opcode:" + moduleId + ":" + cmdId;
        return exact.equals(resource);
    }

    public record Snapshot(String version, String appCode, List<AbacPolicyRule> rules) {
        public Snapshot {
            rules = rules == null ? Collections.emptyList() : List.copyOf(rules);
        }
    }
}
