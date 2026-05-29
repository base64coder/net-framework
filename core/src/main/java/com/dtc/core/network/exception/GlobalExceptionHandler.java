package com.dtc.core.network.exception;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.web.ControllerAdvice;
import com.dtc.annotations.web.ExceptionHandler;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.BusinessCode;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.i18n.I18nMessageHandler;
import com.dtc.core.network.response.ApiResponseConverter;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;

/**
 * 全局异常处理器（协议无关）。HTTP 通过 {@link ExceptionHandler} 接入；TCP/MQTT 等通过
 * {@link NetworkMessageExceptionSupport} 接入。
 */
@ControllerAdvice
@Singleton
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final Map<Class<? extends Throwable>, BusinessCode> EXCEPTION_MAPPINGS = new ConcurrentHashMap<>();

    static {
        registerExceptionMapping(IllegalArgumentException.class, BusinessCode.INVALID_PARAMETER);
        registerExceptionMapping(NullPointerException.class, BusinessCode.INTERNAL_ERROR);
        registerExceptionMapping(IllegalStateException.class, BusinessCode.INVALID_STATE);
        registerExceptionMapping(SecurityException.class, BusinessCode.UNAUTHORIZED);
    }

    @Nullable
    @Inject
    private I18nMessageHandler i18nHandler;

    @Nullable
    @Inject
    private ApiResponseConverter apiResponseConverter;

    public static void registerExceptionMapping(
            @NotNull Class<? extends Throwable> exceptionType,
            @NotNull BusinessCode businessCode) {
        EXCEPTION_MAPPINGS.put(exceptionType, businessCode);
    }

    @NotNull
    public ResponseEntity<String> handle(@NotNull RequestEntity<?> request, @NotNull Throwable ex) {
        Throwable root = com.dtc.core.network.netty.ChannelExceptions.rootCause(ex);
        if (root instanceof ApiException apiException) {
            return finalizeResponse(handleApiException(apiException, request), request);
        }
        if (root instanceof ConstraintViolationException violationException) {
            return finalizeResponse(handleConstraintViolation(violationException, request), request);
        }

        BusinessCode mapped = resolveBusinessCode(root);
        if (mapped != BusinessCode.INTERNAL_ERROR) {
            String detail = root.getMessage() != null ? root.getMessage() : mapped.getDefaultMessage();
            return finalizeResponse(handleApiException(new ApiException(mapped, detail), request), request);
        }

        return finalizeResponse(
                handleApiException(new ApiException(BusinessCode.INTERNAL_ERROR, root), request),
                request);
    }

    @ExceptionHandler(ApiException.class)
    @NotNull
    public ResponseEntity<String> onApiException(@NotNull ApiException ex, @NotNull RequestEntity<?> request) {
        logRequestError("ApiException", request, ex);
        return finalizeResponse(handleApiException(ex, request), request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    @NotNull
    public ResponseEntity<String> onConstraintViolation(
            @NotNull ConstraintViolationException ex,
            @NotNull RequestEntity<?> request) {
        logRequestError("ConstraintViolationException", request, ex);
        return finalizeResponse(handleConstraintViolation(ex, request), request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @NotNull
    public ResponseEntity<String> onIllegalArgument(
            @NotNull IllegalArgumentException ex,
            @NotNull RequestEntity<?> request) {
        return handle(request, ex);
    }

    @ExceptionHandler(Exception.class)
    @NotNull
    public ResponseEntity<String> onException(@NotNull Exception ex, @NotNull RequestEntity<?> request) {
        logRequestError("Exception", request, ex);
        return handle(request, ex);
    }

    @NotNull
    public <T> ResponseEntity<T> handleApiException(
            @NotNull ApiException ex,
            @Nullable RequestEntity<?> request) {

        Locale locale = parseLocale(request);

        if (i18nHandler != null) {
            ResponseEntity<T> processed = i18nHandler.processException(ex, locale);
            return enrichProtocol(processed, request);
        }

        int statusCode = ex.getProtocolStatusCode();
        ResponseEntity.Builder<T> builder = new ResponseEntity.Builder<T>()
                .statusCode(statusCode)
                .statusMessage(ex.getBusinessCode().getDefaultMessage())
                .businessCode(ex.getBusinessCode().getCode())
                .message(ex.getBusinessCode().getMessageKey())
                .contentType("application/json; charset=utf-8");

        if (ex.getErrorDetails() != null) {
            builder.errors(ex.getErrorDetails());
        }

        return enrichProtocol(builder.build(), request);
    }

    @NotNull
    public <T> ResponseEntity<T> handleGeneric(@NotNull Exception ex, @Nullable RequestEntity<?> request) {
        if (ex instanceof ApiException apiException) {
            return handleApiException(apiException, request);
        }
        return handleApiException(new ApiException(BusinessCode.INTERNAL_ERROR, ex), request);
    }

    @NotNull
    private ResponseEntity<String> handleConstraintViolation(
            @NotNull ConstraintViolationException ex,
            @NotNull RequestEntity<?> request) {

        List<ResponseEntity.ErrorDetail> errorDetails = new ArrayList<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String field = violation.getPropertyPath().toString();
            errorDetails.add(new ResponseEntity.ErrorDetail(
                    BusinessCode.VALIDATION_ERROR.getMessageKey(),
                    violation.getMessage(),
                    List.of(field)));
        }

        return new ResponseEntity.Builder<String>()
                .protocol(protocolOf(request))
                .statusCode(BusinessCode.VALIDATION_ERROR.getCode())
                .statusMessage("Validation Error")
                .businessCode(BusinessCode.VALIDATION_ERROR.getCode())
                .message(BusinessCode.VALIDATION_ERROR.getMessageKey())
                .errors(errorDetails)
                .contentType("application/json; charset=utf-8")
                .build();
    }

    @NotNull
    private ResponseEntity<String> finalizeResponse(
            @NotNull ResponseEntity<?> responseEntity,
            @NotNull RequestEntity<?> request) {

        ResponseEntity<?> processed = responseEntity;

        if (apiResponseConverter != null) {
            processed = apiResponseConverter.convert(responseEntity, parseLocale(request));
        } else if (i18nHandler != null) {
            ResponseEntity<?> i18nProcessed = i18nHandler.processResponseEntity(processed, parseLocale(request));
            if (i18nProcessed != null) {
                processed = i18nProcessed;
            }
        }

        @SuppressWarnings("unchecked")
        ResponseEntity<String> result = (ResponseEntity<String>) processed;

        if (result.getProtocol() == null || "UNKNOWN".equals(result.getProtocol())) {
            return new ResponseEntity.Builder<String>(result)
                    .protocol(protocolOf(request))
                    .build();
        }
        return result;
    }

    @NotNull
    private <T> ResponseEntity<T> enrichProtocol(@NotNull ResponseEntity<T> entity, @Nullable RequestEntity<?> request) {
        String protocol = protocolOf(request);
        if (entity.getProtocol() != null && !"UNKNOWN".equals(entity.getProtocol())) {
            protocol = entity.getProtocol();
        }
        return new ResponseEntity.Builder<T>(entity)
                .protocol(protocol)
                .contentType(entity.getContentType() != null ? entity.getContentType() : "application/json; charset=utf-8")
                .build();
    }

    @Nullable
    private static BusinessCode resolveBusinessCode(@NotNull Throwable ex) {
        BusinessCode exact = EXCEPTION_MAPPINGS.get(ex.getClass());
        if (exact != null) {
            return exact;
        }
        for (Map.Entry<Class<? extends Throwable>, BusinessCode> entry : EXCEPTION_MAPPINGS.entrySet()) {
            if (entry.getKey().isAssignableFrom(ex.getClass())) {
                return entry.getValue();
            }
        }
        return BusinessCode.INTERNAL_ERROR;
    }

    @NotNull
    private static Locale parseLocale(@Nullable RequestEntity<?> request) {
        if (request == null) {
            return Locale.getDefault();
        }
        return I18nMessageHandler.parseLocale(request.getHeader("Accept-Language"));
    }

    @NotNull
    private static String protocolOf(@Nullable RequestEntity<?> request) {
        return request != null && request.getProtocol() != null ? request.getProtocol() : "HTTP";
    }

    private void logRequestError(@NotNull String kind, @NotNull RequestEntity<?> request, @NotNull Throwable ex) {
        log.error("Handling {} for {} {} {}", kind, request.getProtocol(), request.getMethod(), request.getPath(), ex);
    }
}
