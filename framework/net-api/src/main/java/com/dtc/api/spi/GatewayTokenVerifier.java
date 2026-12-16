package com.dtc.api.spi;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

public interface GatewayTokenVerifier {
    record VerifiedPrincipal(
            long userId,
            @Nullable Long tenantId,
            @NotNull Set<Long> orgIds,
            @Nullable String appCode,
            @NotNull Set<String> roles,
            @NotNull Set<String> permissions,
            @NotNull Map<String, Object> attributes,
            @NotNull String clientType,
            @Nullable String jti,
            @Nullable String sid,
            long expiresAtEpochSeconds
    ) {}

    @NotNull
    Optional<VerifiedPrincipal> verifyAccessToken(@NotNull String rawToken);

    default boolean isAllowedOpcode(@NotNull VerifiedPrincipal principal, int moduleId, int cmdId) {
        return true;
    }
}
