package com.dtc.core.web.response;

/**
 * 业务错误码枚举
 * 定义所有业务错误码，支持国际化
 * 
 * <p>错误码设计原则：
 * <ul>
 *   <li>成功：200</li>
 *   <li>客户端错误：4xx</li>
 *   <li>服务器错误：5xx</li>
 *   <li>部分成功：505（用于批量操作场景）</li>
 * </ul>
 * 
 * <p>消息键（messageKey）用于国际化，对应资源文件中的键名
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public enum BusinessCode {
    
    // ========== 成功 ==========
    /**
     * 操作成功
     */
    SUCCESS(200, "BUSINESS_SUCCESS", "操作成功"),
    
    // ========== 客户端错误 4xx ==========
    /**
     * 无效参数
     */
    INVALID_PARAMETER(400, "INVALID_PARAMETER", "Invalid parameter"),
    
    /**
     * 参数验证失败
     */
    VALIDATION_ERROR(400, "VALIDATION_ERROR", "Validation failed"),
    
    /**
     * 未授权
     */
    UNAUTHORIZED(401, "UNAUTHORIZED", "Unauthorized"),
    
    /**
     * 禁止访问
     */
    FORBIDDEN(403, "FORBIDDEN", "Forbidden"),
    
    /**
     * 资源未找到
     */
    NOT_FOUND(404, "NOT_FOUND", "Resource not found"),
    
    /**
     * 方法不允许
     */
    METHOD_NOT_ALLOWED(405, "METHOD_NOT_ALLOWED", "Method not allowed"),
    
    /**
     * 资源冲突
     */
    CONFLICT(409, "CONFLICT", "Resource conflict"),
    
    /**
     * 无效状态
     */
    INVALID_STATE(422, "INVALID_STATE", "Invalid state"),
    
    // ========== 服务器错误 5xx ==========
    /**
     * 内部服务器错误
     */
    INTERNAL_ERROR(500, "INTERNAL_ERROR", "Internal server error"),
    
    /**
     * 服务不可用
     */
    SERVICE_UNAVAILABLE(503, "SERVICE_UNAVAILABLE", "Service unavailable"),
    
    /**
     * 数据库操作失败
     */
    DATABASE_ERROR(500, "DATABASE_ERROR", "Database operation failed"),
    
    // ========== 部分成功 ==========
    /**
     * 部分成功（用于批量操作场景）
     */
    PARTIAL_SUCCESS(505, "PARTIAL_SUCCESS", "Partial success");
    
    private final int code;
    private final String messageKey;
    private final String defaultMessage;
    
    BusinessCode(int code, String messageKey, String defaultMessage) {
        this.code = code;
        this.messageKey = messageKey;
        this.defaultMessage = defaultMessage;
    }
    
    /**
     * 获取错误码
     */
    public int getCode() {
        return code;
    }
    
    /**
     * 获取消息键（用于国际化）
     */
    public String getMessageKey() {
        return messageKey;
    }
    
    /**
     * 获取默认消息（当国际化消息不存在时使用）
     */
    public String getDefaultMessage() {
        return defaultMessage;
    }
    
    /**
     * 判断是否为成功状态
     */
    public boolean isSuccess() {
        return code == 200;
    }
    
    /**
     * 判断是否为客户端错误
     */
    public boolean isClientError() {
        return code >= 400 && code < 500;
    }
    
    /**
     * 判断是否为服务器错误
     */
    public boolean isServerError() {
        return code >= 500;
    }
    
    /**
     * 判断是否为部分成功
     */
    public boolean isPartialSuccess() {
        return code == 505;
    }
}
