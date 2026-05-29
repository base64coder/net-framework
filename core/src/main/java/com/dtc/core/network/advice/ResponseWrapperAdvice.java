package com.dtc.core.network.advice;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.i18n.I18nMessageHandler;
import jakarta.inject.Inject;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import jakarta.inject.Singleton;

import java.util.Locale;

/**
 * 响应包装 Advice
 * 所有协议在返回前统一包装为 ResponseEntity 格式
 * 
 * <p>拦截所有处理器方法的返回值，自动包装为 ResponseEntity：
 * <ul>
 *   <li>如果返回值已经是 ResponseEntity，处理国际化后返回</li>
 *   <li>其他情况，包装为 ResponseEntity（自动设置业务字段）</li>
 * </ul>
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
@Singleton
public class ResponseWrapperAdvice implements MethodInterceptor {
    
    @Nullable
    @Inject
    private I18nMessageHandler i18nHandler;
    
    @Override
    @NotNull
    public Object invoke(@NotNull MethodInvocation invocation) throws Throwable {
        // 执行原方法
        Object result = invocation.proceed();
        
        RequestEntity<?> request = extractRequest(invocation);
        
        // 如果已经是 ResponseEntity，处理国际化后返回
        if (result instanceof ResponseEntity) {
            ResponseEntity<?> responseEntity = (ResponseEntity<?>) result;
            return processResponseEntity(responseEntity, request);
        }
        
        // 其他情况，包装为 ResponseEntity（自动设置业务字段）
        return wrapToResponseEntity(result, request);
    }
    
    /**
     * 处理 ResponseEntity（国际化处理）
     */
    @NotNull
    private ResponseEntity<?> processResponseEntity(
            @NotNull ResponseEntity<?> responseEntity,
            @Nullable RequestEntity<?> request) {
        
        // 如果已经处理过国际化或没有国际化处理器，直接返回
        if (i18nHandler == null || request == null) {
            return responseEntity;
        }
        
        // 处理国际化
        Locale locale = parseLocale(request);
        ResponseEntity<?> processed = i18nHandler.processResponseEntity(responseEntity, locale);
        return processed != null ? processed : responseEntity;
    }
    
    /**
     * 包装普通对象为 ResponseEntity
     */
    @NotNull
    private ResponseEntity<Object> wrapToResponseEntity(
            @Nullable Object result,
            @Nullable RequestEntity<?> request) {
        
        ResponseEntity.Builder<Object> builder = new ResponseEntity.Builder<Object>()
            .ok()
            .body(result)
            .contentType("application/json")
            .protocol(request != null ? request.getProtocol() : "UNKNOWN");
        
        // 处理国际化（如果需要，可以在协议扩展层进行）
        
        return builder.build();
    }
    
    /**
     * 从方法调用中提取 RequestEntity
     */
    @Nullable
    private RequestEntity<?> extractRequest(@NotNull MethodInvocation invocation) {
        Object[] args = invocation.getArguments();
        if (args == null) {
            return null;
        }
        
        for (Object arg : args) {
            if (arg instanceof RequestEntity) {
                return (RequestEntity<?>) arg;
            }
        }
        
        return null;
    }
    
    /**
     * 从请求中解析 Locale
     */
    @NotNull
    private Locale parseLocale(@Nullable RequestEntity<?> request) {
        if (request == null) {
            return Locale.getDefault();
        }
        
        String acceptLanguage = request.getHeader("Accept-Language");
        return I18nMessageHandler.parseLocale(acceptLanguage);
    }
}
