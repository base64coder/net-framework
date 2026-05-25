package com.dtc.core.network;

/**
 * 业务错误码（协议无关）。
 * <p>HTTP 状态码、TCP/MQTT 等业务码均使用同一套枚举；协议层可再映射为各自传输语义。
 */
public enum BusinessCode {

    SUCCESS(200, "BUSINESS_SUCCESS", "操作成功"),

    INVALID_PARAMETER(400, "INVALID_PARAMETER", "Invalid parameter"),
    VALIDATION_ERROR(400, "VALIDATION_ERROR", "Validation failed"),
    UNAUTHORIZED(401, "UNAUTHORIZED", "Unauthorized"),
    FORBIDDEN(403, "FORBIDDEN", "Forbidden"),
    NOT_FOUND(404, "NOT_FOUND", "Resource not found"),
    METHOD_NOT_ALLOWED(405, "METHOD_NOT_ALLOWED", "Method not allowed"),
    CONFLICT(409, "CONFLICT", "Resource conflict"),
    INVALID_STATE(422, "INVALID_STATE", "Invalid state"),

    INTERNAL_ERROR(500, "INTERNAL_ERROR", "Internal server error"),
    SERVICE_UNAVAILABLE(503, "SERVICE_UNAVAILABLE", "Service unavailable"),
    DATABASE_ERROR(500, "DATABASE_ERROR", "Database operation failed"),

    PARTIAL_SUCCESS(505, "PARTIAL_SUCCESS", "Partial success");

    private final int code;
    private final String messageKey;
    private final String defaultMessage;

    BusinessCode(int code, String messageKey, String defaultMessage) {
        this.code = code;
        this.messageKey = messageKey;
        this.defaultMessage = defaultMessage;
    }

    public int getCode() {
        return code;
    }

    public String getMessageKey() {
        return messageKey;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }

    public boolean isSuccess() {
        return code == 200;
    }

    public boolean isClientError() {
        return code >= 400 && code < 500;
    }

    public boolean isServerError() {
        return code >= 500;
    }

    public boolean isPartialSuccess() {
        return code == 505;
    }
}
