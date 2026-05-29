package com.dtc.core.network.i18n;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.exception.ApiException;
import com.dtc.core.network.BusinessCode;
import com.dtc.framework.context.MessageSource;

import jakarta.inject.Inject;

/**
 * 国际化消息处理器
 * 处理 ResponseEntity 和 ApiException 的国际化消息
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class I18nMessageHandler {
    
    private static final Logger log = LoggerFactory.getLogger(I18nMessageHandler.class);
    
    private final MessageSource messageSource;
    
    @Inject
    public I18nMessageHandler(@NotNull MessageSource messageSource) {
        this.messageSource = messageSource;
    }
    
    /**
     * 处理 ApiException，转换为 ResponseEntity
     * 
     * @param exception 异常对象
     * @param locale 语言环境
     * @return 响应实体
     */
    @NotNull
    public <T> ResponseEntity<T> processException(@NotNull ApiException exception, @Nullable Locale locale) {
        Locale localeToUse = locale != null ? locale : Locale.getDefault();
        BusinessCode businessCode = exception.getBusinessCode();
        
        // 处理主消息
        String messageKey = businessCode.getMessageKey();
        Object[] args = exception.getArgs();
        String localizedMessage = getLocalizedMessage(
            messageKey,
            args,
            businessCode.getDefaultMessage(),
            localeToUse
        );
        
        // 处理错误详情
        List<ResponseEntity.ErrorDetail> localizedErrors = null;
        if (exception.getErrorDetails() != null && !exception.getErrorDetails().isEmpty()) {
            localizedErrors = new ArrayList<>();
            for (ResponseEntity.ErrorDetail error : exception.getErrorDetails()) {
                String errorMessage = getLocalizedMessage(
                    error.getCode(),
                    error.getParams() != null ? error.getParams().toArray() : null,
                    error.getMessage(),
                    localeToUse
                );
                localizedErrors.add(new ResponseEntity.ErrorDetail(error.getCode(), errorMessage, error.getParams()));
            }
        }
        
        // 创建响应实体
        return new ResponseEntity.Builder<T>()
            .statusCode(exception.getHttpStatus())
            .businessCode(businessCode.getCode())
            .message(localizedMessage)
            .errors(localizedErrors)
            .build();
    }
    
    /**
     * 处理 ResponseEntity 的国际化消息
     * 将消息键转换为实际的国际化消息
     * 
     * @param responseEntity 响应实体
     * @param locale 语言环境
     * @return 处理后的响应实体（新实例）
     */
    @NotNull
    public <T> ResponseEntity<T> processResponseEntity(@NotNull ResponseEntity<T> responseEntity, @Nullable Locale locale) {
        Locale localeToUse = locale != null ? locale : Locale.getDefault();
        
        // 处理主消息
        String messageKey = responseEntity.getMessage();
        String localizedMessage = getLocalizedMessage(messageKey, null, messageKey, localeToUse);
        
        // 处理错误详情
        List<ResponseEntity.ErrorDetail> localizedErrors = null;
        if (responseEntity.getErrors() != null && !responseEntity.getErrors().isEmpty()) {
            localizedErrors = new ArrayList<>();
            for (ResponseEntity.ErrorDetail error : responseEntity.getErrors()) {
                String errorMessage = getLocalizedMessage(
                    error.getCode(),
                    error.getParams() != null ? error.getParams().toArray() : null,
                    error.getMessage(),
                    localeToUse
                );
                localizedErrors.add(new ResponseEntity.ErrorDetail(error.getCode(), errorMessage, error.getParams()));
            }
        }
        
        // 创建新的响应实体（避免修改原对象）
        return new ResponseEntity.Builder<T>(responseEntity)
            .message(localizedMessage)
            .errors(localizedErrors)
            .build();
    }
    
    /**
     * 获取国际化消息
     */
    @NotNull
    private String getLocalizedMessage(@NotNull String code, @Nullable Object[] args, 
                                      @NotNull String defaultMessage, @NotNull Locale locale) {
        try {
            String message = messageSource.getMessage(code, args, defaultMessage, locale);
            return message != null ? message : defaultMessage;
        } catch (Exception e) {
            log.warn("Failed to get localized message for code: {} with locale: {}", code, locale, e);
            return defaultMessage;
        }
    }
    
    /**
     * 从请求中解析 Locale
     * 可以从 Accept-Language 头或其他方式获取
     * 
     * @param acceptLanguage Accept-Language 头值
     * @return Locale
     */
    @NotNull
    public static Locale parseLocale(@Nullable String acceptLanguage) {
        if (acceptLanguage == null || acceptLanguage.trim().isEmpty()) {
            return Locale.getDefault();
        }
        
        // 解析 Accept-Language 头，例如：zh-CN,zh;q=0.9,en;q=0.8
        String[] parts = acceptLanguage.split(",");
        if (parts.length > 0) {
            String langTag = parts[0].trim().split(";")[0];
            try {
                // 支持 zh-CN, en-US 等格式
                if (langTag.contains("-")) {
                    String[] langParts = langTag.split("-");
                    return new Locale(langParts[0], langParts[1]);
                } else {
                    return new Locale(langTag);
                }
            } catch (Exception e) {
                log.debug("Failed to parse locale from: {}", langTag, e);
            }
        }
        
        return Locale.getDefault();
    }
}
