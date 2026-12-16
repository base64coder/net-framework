package com.dtc.core.network.exception;

import java.util.ArrayList;
import java.util.List;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.BusinessCode;
import com.dtc.core.network.ResponseEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 统一业务异常（协议无关）。HTTP、TCP、MQTT、WebSocket 等均应抛出本类型，
 * 由 {@link GlobalExceptionHandler} / {@link NetworkMessageExceptionSupport} 转为 {@link ResponseEntity} 并做 i18n。
 */
@JsonIgnoreProperties(value = {"cause", "stackTrace", "localizedMessage", "message", "suppressed"})
public class ApiException extends RuntimeException {

    @JsonIgnore
    @NotNull
    private BusinessCode businessCode;

    @JsonIgnore
    @Nullable
    private Object[] args;

    @JsonIgnore
    @Nullable
    private List<ResponseEntity.ErrorDetail> errorDetails;

    /**
     * 协议层状态码覆盖（HTTP 为 statusCode；非 HTTP 协议通常与 {@link BusinessCode#getCode()} 一致）。
     */
    @JsonIgnore
    @Nullable
    private Integer protocolStatusCode;

    public ApiException(@NotNull BusinessCode businessCode) {
        super();
        this.businessCode = businessCode;
    }

    public ApiException(@NotNull BusinessCode businessCode, @NotNull Throwable cause) {
        super(cause);
        this.businessCode = businessCode;
    }

    public ApiException(@NotNull BusinessCode businessCode, @Nullable Object... args) {
        this(businessCode);
        this.args = args;
    }

    public ApiException(@NotNull BusinessCode businessCode, @NotNull Throwable cause, @Nullable Object... args) {
        this(businessCode, cause);
        this.args = args;
    }

    public ApiException(@NotNull BusinessCode businessCode, @NotNull Integer protocolStatusCode) {
        this(businessCode);
        this.protocolStatusCode = protocolStatusCode;
    }

    public ApiException(@NotNull BusinessCode businessCode, @NotNull Integer protocolStatusCode,
            @Nullable Object... args) {
        this(businessCode, args);
        this.protocolStatusCode = protocolStatusCode;
    }

    public ApiException(@NotNull BusinessCode businessCode, @NotNull Integer protocolStatusCode,
            @NotNull Throwable cause, @Nullable Object... args) {
        this(businessCode, cause, args);
        this.protocolStatusCode = protocolStatusCode;
    }

    @NotNull
    public ApiException addError(@NotNull String code, @NotNull String message) {
        if (this.errorDetails == null) {
            this.errorDetails = new ArrayList<>();
        }
        this.errorDetails.add(new ResponseEntity.ErrorDetail(code, message));
        return this;
    }

    @NotNull
    public ApiException addError(@NotNull String code, @NotNull String message, @Nullable List<String> params) {
        if (this.errorDetails == null) {
            this.errorDetails = new ArrayList<>();
        }
        this.errorDetails.add(new ResponseEntity.ErrorDetail(code, message, params));
        return this;
    }

    /**
     * 协议层状态码：优先自定义值，否则使用业务码。
     */
    public int getProtocolStatusCode() {
        return protocolStatusCode != null ? protocolStatusCode : businessCode.getCode();
    }

    /**
     * HTTP 兼容别名，等同 {@link #getProtocolStatusCode()}。
     */
    public int getHttpStatus() {
        return getProtocolStatusCode();
    }

    @Nullable
    public Integer getProtocolStatusCodeRaw() {
        return protocolStatusCode;
    }

    /** @deprecated 使用 {@link #getProtocolStatusCodeRaw()} */
    @Deprecated
    @Nullable
    public Integer getHttpStatusRaw() {
        return protocolStatusCode;
    }

    public void setProtocolStatusCode(@Nullable Integer protocolStatusCode) {
        this.protocolStatusCode = protocolStatusCode;
    }

    @NotNull
    public BusinessCode getBusinessCode() {
        return businessCode;
    }

    public void setBusinessCode(@NotNull BusinessCode businessCode) {
        this.businessCode = businessCode;
    }

    @Nullable
    public Object[] getArgs() {
        return args;
    }

    public void setArgs(@Nullable Object[] args) {
        this.args = args;
    }

    @Nullable
    public List<ResponseEntity.ErrorDetail> getErrorDetails() {
        return errorDetails;
    }

    public void setErrorDetails(@Nullable List<ResponseEntity.ErrorDetail> errorDetails) {
        this.errorDetails = errorDetails;
    }
}
