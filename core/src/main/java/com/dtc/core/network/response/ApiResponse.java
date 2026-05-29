package com.dtc.core.network.response;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.BusinessCode;
import com.dtc.core.network.ResponseEntity;

/**
 * 统一 API 响应信封（JSON 形态 {@code {code, msg, data, errors}}），对齐 GreResponse 设计。
 * <p>{@code msg} 通常为 {@link BusinessCode#getMessageKey()}，由 {@link com.dtc.core.network.i18n.I18nMessageHandler}
 * 在写出前解析为展示文案。
 */
public class ApiResponse<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final String DEFAULT_FAIL_MSG = "INTERNAL_ERROR";

    private int code;
    private String msg;
    @Nullable
    private T data;
    @Nullable
    private List<ErrorDetail> errors;

    public ApiResponse() {
    }

    public ApiResponse(int code, @Nullable String msg, @Nullable T data, @Nullable List<ErrorDetail> errors) {
        this.code = code;
        this.msg = msg;
        this.data = data;
        this.errors = errors;
    }

    public static class ErrorDetail implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private String code;
        private String message;
        @Nullable
        private List<String> params;

        public ErrorDetail() {
        }

        public ErrorDetail(@NotNull String code, @NotNull String message) {
            this.code = code;
            this.message = message;
        }

        public ErrorDetail(@NotNull String code, @NotNull String message, @Nullable List<String> params) {
            this.code = code;
            this.message = message;
            this.params = params;
        }

        public String getCode() {
            return code;
        }

        public void setCode(String code) {
            this.code = code;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        @Nullable
        public List<String> getParams() {
            return params;
        }

        public void setParams(@Nullable List<String> params) {
            this.params = params;
        }
    }

    // ---------- 工厂方法 ----------

    @NotNull
    public static <T> ApiResponse<T> ok() {
        return of(BusinessCode.SUCCESS);
    }

    @NotNull
    public static <T> ApiResponse<T> ok(@Nullable T data) {
        return of(BusinessCode.SUCCESS, data);
    }

    @NotNull
    public static <T> ApiResponse<T> ok(@NotNull String messageKey, @Nullable T data) {
        return new ApiResponse<>(BusinessCode.SUCCESS.getCode(), messageKey, data, null);
    }

    @NotNull
    public static <T> ApiResponse<T> fail() {
        return of(BusinessCode.INTERNAL_ERROR);
    }

    @NotNull
    public static <T> ApiResponse<T> fail(@NotNull String messageKey) {
        return new ApiResponse<>(BusinessCode.INTERNAL_ERROR.getCode(), messageKey, null, null);
    }

    @NotNull
    public static <T> ApiResponse<T> fail(int code, @NotNull String messageKey) {
        return new ApiResponse<>(code, messageKey, null, null);
    }

    @NotNull
    public static <T> ApiResponse<T> of(int code, @Nullable String messageKey, @Nullable T data) {
        return new ApiResponse<>(code, messageKey, data, null);
    }

    @NotNull
    public static <T> ApiResponse<T> of(@NotNull BusinessCode businessCode, @Nullable T data) {
        return new ApiResponse<>(businessCode.getCode(), businessCode.getMessageKey(), data, null);
    }

    @NotNull
    public static <T> ApiResponse<T> of(@NotNull BusinessCode businessCode) {
        return of(businessCode, null);
    }

    @NotNull
    public static <T> ApiResponse<T> of(@NotNull Optional<? extends T> optional) {
        Objects.requireNonNull(optional, "optional");
        if (optional.isPresent()) {
            return ok(optional.get());
        }
        return of(BusinessCode.NOT_FOUND);
    }

    @NotNull
    public static <T> ApiResponse<T> of(@NotNull Optional<? extends T> optional, @NotNull BusinessCode ifEmpty) {
        Objects.requireNonNull(optional, "optional");
        Objects.requireNonNull(ifEmpty, "ifEmpty");
        if (optional.isPresent()) {
            return ok(optional.get());
        }
        return of(ifEmpty);
    }

    @NotNull
    public static <T> ApiResponse<T> partialSuccess(@Nullable T data) {
        return of(BusinessCode.PARTIAL_SUCCESS, data);
    }

    @NotNull
    public static <T> ApiResponse<T> partialSuccess(@NotNull String messageKey, @Nullable T data) {
        Objects.requireNonNull(messageKey, "messageKey");
        return new ApiResponse<>(BusinessCode.PARTIAL_SUCCESS.getCode(), messageKey, data, null);
    }

    // ---------- 与 ResponseEntity 互转 ----------

    @NotNull
    public static <T> ApiResponse<T> fromResponseEntity(@NotNull ResponseEntity<T> entity) {
        List<ErrorDetail> apiErrors = null;
        if (entity.getErrors() != null && !entity.getErrors().isEmpty()) {
            apiErrors = new ArrayList<>();
            for (ResponseEntity.ErrorDetail e : entity.getErrors()) {
                apiErrors.add(new ErrorDetail(e.getCode(), e.getMessage(), e.getParams()));
            }
        }
        @SuppressWarnings("unchecked")
        T data = (T) entity.getBody();
        return new ApiResponse<>(entity.getBusinessCode(), entity.getMessage(), data, apiErrors);
    }

    @NotNull
    public ResponseEntity<String> toResponseEntity(@NotNull String protocol, int httpStatusCode,
            @NotNull String httpStatusMessage) {
        List<ResponseEntity.ErrorDetail> entityErrors = null;
        if (errors != null && !errors.isEmpty()) {
            entityErrors = new ArrayList<>();
            for (ErrorDetail e : errors) {
                entityErrors.add(new ResponseEntity.ErrorDetail(e.getCode(), e.getMessage(), e.getParams()));
            }
        }
        return new ResponseEntity.Builder<String>()
                .protocol(protocol)
                .statusCode(httpStatusCode)
                .statusMessage(httpStatusMessage)
                .businessCode(code)
                .message(msg != null ? msg : DEFAULT_FAIL_MSG)
                .errors(entityErrors)
                .contentType("application/json; charset=utf-8")
                .build();
    }

    // ---------- 工具方法 ----------

    public boolean isSuccess() {
        return code == BusinessCode.SUCCESS.getCode();
    }

    public boolean isPartialSuccess() {
        return code == BusinessCode.PARTIAL_SUCCESS.getCode();
    }

    public boolean isError() {
        return !isSuccess() && !isPartialSuccess();
    }

    public boolean isEmpty() {
        return data == null;
    }

    public boolean hasData() {
        return data != null;
    }

    @Nullable
    public T getDataOrDefault(@Nullable T defaultValue) {
        return isSuccess() && data != null ? data : defaultValue;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    @Nullable
    public T getData() {
        return data;
    }

    public void setData(@Nullable T data) {
        this.data = data;
    }

    @Nullable
    public List<ErrorDetail> getErrors() {
        return errors;
    }

    public void setErrors(@Nullable List<ErrorDetail> errors) {
        this.errors = errors;
    }
}
