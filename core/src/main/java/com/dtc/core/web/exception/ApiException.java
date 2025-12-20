package com.dtc.core.web.exception;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.web.response.BusinessCode;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 统一业务异常类
 * 参考 GreException 设计，支持国际化
 * 
 * <p>使用示例：
 * <pre>
 * // 抛出无效参数异常
 * throw new ApiException(BusinessCode.INVALID_PARAMETER);
 * 
 * // 带参数的异常（用于国际化消息的参数替换）
 * throw new ApiException(BusinessCode.NOT_FOUND, userId);
 * 
 * // 带 cause 的异常（保留堆栈信息）
 * throw new ApiException(BusinessCode.INTERNAL_ERROR, cause);
 * 
 * // 自定义 HTTP 状态码
 * throw new ApiException(BusinessCode.DATABASE_ERROR, 502);
 * 
 * // 添加多个错误详情
 * ApiException ex = new ApiException(BusinessCode.VALIDATION_ERROR);
 * ex.addError("FIELD_REQUIRED", "name");
 * ex.addError("FIELD_INVALID", "email");
 * throw ex;
 * </pre>
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
@JsonIgnoreProperties(value = {"cause", "stackTrace", "localizedMessage", "message", "suppressed"})
public class ApiException extends RuntimeException {
    
    /**
     * 业务错误码
     */
    @JsonIgnore
    @NotNull
    private BusinessCode businessCode;
    
    /**
     * 国际化消息参数
     * 用于替换国际化消息中的占位符，例如：{0}, {1} 等
     */
    @JsonIgnore
    @Nullable
    private Object[] args;
    
    /**
     * 多个错误详情列表
     */
    @JsonIgnore
    @Nullable
    private List<ResponseEntity.ErrorDetail> errorDetails;
    
    /**
     * 自定义 HTTP 状态码（可选）
     * 如果指定了此字段，将优先使用此状态码，而不是使用 BusinessCode 的 code
     */
    @JsonIgnore
    @Nullable
    private Integer httpStatus;
    
    // ========== 构造函数 ==========
    
    /**
     * 使用 BusinessCode 创建异常
     */
    public ApiException(@NotNull BusinessCode businessCode) {
        super();
        this.businessCode = businessCode;
    }
    
    /**
     * 使用 BusinessCode 和原始异常创建异常
     */
    public ApiException(@NotNull BusinessCode businessCode, @NotNull Throwable cause) {
        super(cause);
        this.businessCode = businessCode;
    }
    
    /**
     * 使用 BusinessCode 和国际化参数创建异常
     */
    public ApiException(@NotNull BusinessCode businessCode, @Nullable Object... args) {
        this(businessCode);
        this.args = args;
    }
    
    /**
     * 使用 BusinessCode、原始异常和国际化参数创建异常
     */
    public ApiException(@NotNull BusinessCode businessCode, @NotNull Throwable cause, @Nullable Object... args) {
        this(businessCode, cause);
        this.args = args;
    }
    
    /**
     * 使用 BusinessCode 和自定义 HTTP 状态码创建异常
     */
    public ApiException(@NotNull BusinessCode businessCode, @NotNull Integer httpStatus) {
        this(businessCode);
        this.httpStatus = httpStatus;
    }
    
    /**
     * 使用 BusinessCode、自定义 HTTP 状态码和国际化参数创建异常
     */
    public ApiException(@NotNull BusinessCode businessCode, @NotNull Integer httpStatus, @Nullable Object... args) {
        this(businessCode, args);
        this.httpStatus = httpStatus;
    }
    
    /**
     * 使用 BusinessCode、自定义 HTTP 状态码、原始异常和国际化参数创建异常
     */
    public ApiException(@NotNull BusinessCode businessCode, @NotNull Integer httpStatus, 
                       @NotNull Throwable cause, @Nullable Object... args) {
        this(businessCode, cause, args);
        this.httpStatus = httpStatus;
    }
    
    // ========== 工具方法 ==========
    
    /**
     * 添加错误详情（用于构建多错误响应）
     * 
     * @param code 错误码（消息键）
     * @param message 已格式化的消息
     * @return 当前异常对象，支持链式调用
     */
    public ApiException addError(@NotNull String code, @NotNull String message) {
        if (this.errorDetails == null) {
            this.errorDetails = new ArrayList<>();
        }
        this.errorDetails.add(new ResponseEntity.ErrorDetail(code, message));
        return this;
    }
    
    /**
     * 添加错误详情（带参数）
     */
    public ApiException addError(@NotNull String code, @NotNull String message, @Nullable List<String> params) {
        if (this.errorDetails == null) {
            this.errorDetails = new ArrayList<>();
        }
        this.errorDetails.add(new ResponseEntity.ErrorDetail(code, message, params));
        return this;
    }
    
    /**
     * 获取 HTTP 状态码
     * 优先返回自定义的 httpStatus，否则返回 businessCode 的 code
     */
    public int getHttpStatus() {
        return httpStatus != null ? httpStatus : businessCode.getCode();
    }
    
    // ========== Getters and Setters ==========
    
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
    
    /**
     * 获取原始的 HTTP 状态码（可能为 null）
     */
    @Nullable
    public Integer getHttpStatusRaw() {
        return httpStatus;
    }
    
    public void setHttpStatus(@Nullable Integer httpStatus) {
        this.httpStatus = httpStatus;
    }
}
