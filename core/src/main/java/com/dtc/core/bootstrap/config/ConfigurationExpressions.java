package com.dtc.core.bootstrap.config;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * {@code @Value("${key}")} / {@code @Value("${key:default}")} 的轻量等价实现，供 Guice {@code @Provides} 或构造逻辑显式解析。
 */
public final class ConfigurationExpressions {

    private ConfigurationExpressions() {
    }

    /**
     * 解析形如 {@code ${property.key}} 或 {@code ${property.key:default}} 的占位符；非占位符原样返回。
     */
    @Nullable
    public static String resolvePlaceholder(@NotNull ConfigurationService configurationService,
                                            @NotNull String expression) {
        String trimmed = expression.trim();
        if (!trimmed.startsWith("${") || !trimmed.endsWith("}")) {
            return trimmed;
        }
        String inner = trimmed.substring(2, trimmed.length() - 1);
        String key;
        String defaultValue = null;
        int colon = inner.indexOf(':');
        if (colon >= 0) {
            key = inner.substring(0, colon).trim();
            defaultValue = inner.substring(colon + 1);
        } else {
            key = inner.trim();
        }
        String value = configurationService.getConfiguration(key);
        return value != null ? value : defaultValue;
    }

    public static int resolveInt(@NotNull ConfigurationService configurationService,
                                 @NotNull String expression) {
        String s = resolvePlaceholder(configurationService, expression);
        if (s == null || s.isEmpty()) {
            throw new IllegalArgumentException("Missing int for expression: " + expression);
        }
        return Integer.parseInt(s.trim());
    }

    @NotNull
    public static String resolveRequiredString(@NotNull ConfigurationService configurationService,
                                               @NotNull String expression) {
        String s = resolvePlaceholder(configurationService, expression);
        if (s == null || s.isEmpty()) {
            throw new IllegalArgumentException("Missing string for expression: " + expression);
        }
        return s;
    }
}
