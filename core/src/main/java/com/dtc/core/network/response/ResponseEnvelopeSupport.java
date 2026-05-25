package com.dtc.core.network.response;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.exception.ApiException;
import com.dtc.core.network.exception.GlobalExceptionHandler;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 统一响应收尾（协议无关）：识别 {@link ApiException}、走 i18n 与 {@link ApiResponse} 信封序列化。
 */
@Singleton
public class ResponseEnvelopeSupport {

    private final GlobalExceptionHandler globalExceptionHandler;
    private final ApiResponseConverter apiResponseConverter;

    @Inject
    public ResponseEnvelopeSupport(
            @NotNull GlobalExceptionHandler globalExceptionHandler,
            @NotNull ApiResponseConverter apiResponseConverter) {
        this.globalExceptionHandler = globalExceptionHandler;
        this.apiResponseConverter = apiResponseConverter;
    }

    @NotNull
    public ResponseEntity<String> handleException(@NotNull RequestEntity<?> request, @NotNull Throwable ex) {
        return globalExceptionHandler.handle(request, ex);
    }

    @NotNull
    public ResponseEntity<String> toEnvelope(@NotNull RequestEntity<?> request, @NotNull ResponseEntity<String> response) {
        if (isEnvelopeBody(response.getBody())) {
            return response;
        }
        return apiResponseConverter.convert(response, request.getHeader("Accept-Language"));
    }

    @NotNull
    public ResponseEntity<String> finalize(@NotNull RequestEntity<?> request, @NotNull ResponseEntity<String> response) {
        return toEnvelope(request, response);
    }

    public static boolean isEnvelopeBody(@Nullable String body) {
        if (body == null || body.isBlank()) {
            return false;
        }
        return body.stripLeading().startsWith("{\"code\"");
    }

    public static boolean isApiException(@Nullable Throwable ex) {
        return ex instanceof ApiException;
    }
}
