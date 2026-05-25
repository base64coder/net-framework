package com.dtc.core.web.exception;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.web.ControllerAdvice;
import com.dtc.annotations.web.ExceptionHandler;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.exception.GlobalExceptionHandler;
import com.dtc.core.web.BeanProvider;

/**
 * 异常处理解析器
 * 扫描并管理所有 @ControllerAdvice 注解的异常处理器
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ExceptionHandlerResolver {
    
    private static final Logger log = LoggerFactory.getLogger(ExceptionHandlerResolver.class);
    
    private final @NotNull BeanProvider beanProvider;
    private final @Nullable GlobalExceptionHandler globalExceptionHandler;

    // 异常类型到处理方法的映射
    private final Map<Class<? extends Throwable>, ExceptionHandlerMethod> exceptionHandlers = new ConcurrentHashMap<>();
    
    // 按优先级排序的异常处理器列表（用于查找最匹配的处理器）
    private final List<ExceptionHandlerMethod> sortedHandlers = new ArrayList<>();
    
    public ExceptionHandlerResolver(@NotNull BeanProvider beanProvider) {
        this(beanProvider, null);
    }

    public ExceptionHandlerResolver(
            @NotNull BeanProvider beanProvider,
            @Nullable GlobalExceptionHandler globalExceptionHandler) {
        this.beanProvider = beanProvider;
        this.globalExceptionHandler = globalExceptionHandler;
    }
    
    /**
     * 初始化异常处理器
     * 扫描所有 @ControllerAdvice 注解的类
     */
    public void initialize() {
        log.info("🔍 Initializing exception handlers...");
        
        Map<String, Object> beans = beanProvider.getAllBeans();
        int handlerCount = 0;
        
        for (Map.Entry<String, Object> entry : beans.entrySet()) {
            Object bean = entry.getValue();
            if (bean == null) {
                continue;
            }
            
            Class<?> beanType = bean.getClass();
            
            // 检查是否有 @ControllerAdvice 注解
            if (beanType.isAnnotationPresent(ControllerAdvice.class)) {
                handlerCount += registerExceptionHandler(bean, beanType);
            }
        }
        
        // 按异常类型层次排序（子类优先）
        sortedHandlers.sort((h1, h2) -> {
            Class<? extends Throwable> t1 = h1.getExceptionType();
            Class<? extends Throwable> t2 = h2.getExceptionType();
            
            if (t1 == t2) {
                return 0;
            }
            
            // 如果 t1 是 t2 的子类，t1 优先
            if (t1.isAssignableFrom(t2)) {
                return 1;
            }
            
            // 如果 t2 是 t1 的子类，t2 优先
            if (t2.isAssignableFrom(t1)) {
                return -1;
            }
            
            return 0;
        });
        
        log.info("✅ Initialized {} exception handlers", handlerCount);
    }
    
    /**
     * 注册异常处理器
     */
    private int registerExceptionHandler(@NotNull Object bean, @NotNull Class<?> beanType) {
        int count = 0;
        Method[] methods = beanType.getDeclaredMethods();
        
        for (Method method : methods) {
            if (method.isAnnotationPresent(ExceptionHandler.class)) {
                ExceptionHandler annotation = method.getAnnotation(ExceptionHandler.class);
                Class<? extends Throwable>[] exceptionTypes = annotation.value();
                
                if (exceptionTypes.length == 0) {
                    // 如果没有指定异常类型，处理所有异常
                    @SuppressWarnings("unchecked")
                    Class<? extends Throwable>[] defaultTypes = new Class[]{Throwable.class};
                    exceptionTypes = defaultTypes;
                }
                
                for (Class<? extends Throwable> exceptionType : exceptionTypes) {
                    ExceptionHandlerMethod handlerMethod = new ExceptionHandlerMethod(bean, method, exceptionType);
                    exceptionHandlers.put(exceptionType, handlerMethod);
                    sortedHandlers.add(handlerMethod);
                    count++;
                    
                    log.debug("✅ Registered exception handler: {} -> {}", 
                        exceptionType.getSimpleName(), method.getName());
                }
            }
        }
        
        return count;
    }
    
    /**
     * 解析异常并返回响应
     */
    @NotNull
    public ResponseEntity<String> resolveException(@NotNull RequestEntity<?> request, @NotNull Throwable exception) {
        // 查找最匹配的异常处理器
        ExceptionHandlerMethod handler = findBestHandler(exception);
        
        if (handler != null) {
            try {
                return invokeHandler(handler, request, exception);
            } catch (ReflectiveOperationException | RuntimeException e) {
                log.error("❌ Error invoking exception handler", e);
                return createDefaultErrorResponse(request, exception);
            } catch (Exception e) {
                log.error("❌ Unexpected error invoking exception handler", e);
                return createDefaultErrorResponse(request, exception);
            }
        }
        
        // 如果没有找到处理器，使用默认处理
        return createDefaultErrorResponse(request, exception);
    }
    
    /**
     * 查找最匹配的异常处理器
     */
    @Nullable
    private ExceptionHandlerMethod findBestHandler(@NotNull Throwable exception) {
        Class<? extends Throwable> exceptionType = exception.getClass();
        
        // 首先查找精确匹配
        ExceptionHandlerMethod handler = exceptionHandlers.get(exceptionType);
        if (handler != null) {
            return handler;
        }
        
        // 然后查找父类匹配（按优先级排序）
        for (ExceptionHandlerMethod h : sortedHandlers) {
            if (h.getExceptionType().isAssignableFrom(exceptionType)) {
                return h;
            }
        }
        
        return null;
    }
    
    /**
     * 调用异常处理方法
     */
    @NotNull
    private ResponseEntity<String> invokeHandler(@NotNull ExceptionHandlerMethod handler, 
                                        @NotNull RequestEntity<?> request, 
                                        @NotNull Throwable exception) throws ReflectiveOperationException {
        Method method = handler.getMethod();
        Parameter[] parameters = method.getParameters();
        Object[] args = new Object[parameters.length];
        
        // 解析方法参数
        for (int i = 0; i < parameters.length; i++) {
            Parameter parameter = parameters[i];
            Class<?> paramType = parameter.getType();
            
            if (paramType.isAssignableFrom(exception.getClass())) {
                args[i] = exception;
            } else if (paramType == RequestEntity.class) {
                args[i] = request;
            } else {
                args[i] = null;
            }
        }
        
        // 调用方法（使用 ByteBuddy 优化）
        method.setAccessible(true);
        Object result;
        try {
            result = com.dtc.framework.beans.factory.bytecode.ReflectionUtils.invokeMethod(
                handler.getBean(), method, args);
        } catch (Throwable e) {
            throw new RuntimeException("Failed to invoke exception handler method", e);
        }
        
            // 处理返回值
        if (result instanceof ResponseEntity) {
            // 支持 ResponseEntity 返回值
            @SuppressWarnings("unchecked")
            ResponseEntity<String> response = (ResponseEntity<String>) result;
            return response;
        } else if (result != null) {
            // 序列化为 JSON，包装为 ResponseEntity
            try {
                com.fasterxml.jackson.databind.ObjectMapper objectMapper = 
                    new com.fasterxml.jackson.databind.ObjectMapper();
                String json = objectMapper.writeValueAsString(result);
                
                Map<String, Object> protocolAttributes = new java.util.HashMap<>();
                protocolAttributes.put("statusCode", 200);
                protocolAttributes.put("statusMessage", "OK");
                
                return new ResponseEntity.Builder<String>()
                    .protocol("HTTP")
                    .statusCode(200)
                    .statusMessage("OK")
                    .businessCode(200)
                    .message("OK")
                    .body(json)
                    .contentType("application/json; charset=utf-8")
                    .timestamp(System.currentTimeMillis())
                    .protocolAttributes(protocolAttributes)
                    .build();
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                log.error("Failed to serialize exception handler result", e);
                return createDefaultErrorResponse(request, 
                    new RuntimeException("Failed to serialize response", e));
            }
        } else {
            Map<String, Object> protocolAttributes = new java.util.HashMap<>();
            protocolAttributes.put("statusCode", 200);
            protocolAttributes.put("statusMessage", "OK");
            
            return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(200)
                .statusMessage("OK")
                .businessCode(200)
                .message("OK")
                .body("")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        }
    }
    
    /**
     * 创建默认错误响应
     */
    @NotNull
    private ResponseEntity<String> createDefaultErrorResponse(@NotNull RequestEntity<?> request, @NotNull Throwable exception) {
        if (globalExceptionHandler != null) {
            return globalExceptionHandler.handle(request, exception);
        }

        Map<String, Object> errorBody = new HashMap<>();
        errorBody.put("error", exception.getClass().getSimpleName());
        errorBody.put("message", exception.getMessage() != null ? exception.getMessage() : "Internal server error");
        errorBody.put("path", request.getPath());
        errorBody.put("timestamp", System.currentTimeMillis());
        
        // 开发环境可以包含堆栈信息
        if (isDevelopmentMode()) {
            errorBody.put("exception", exception.getClass().getName());
            errorBody.put("stackTrace", getStackTrace(exception));
        }
        
        Map<String, Object> protocolAttributes = new java.util.HashMap<>();
        protocolAttributes.put("statusCode", 500);
        protocolAttributes.put("statusMessage", "Internal Server Error");
        
        try {
            com.fasterxml.jackson.databind.ObjectMapper objectMapper = 
                new com.fasterxml.jackson.databind.ObjectMapper();
            String json = objectMapper.writeValueAsString(errorBody);
            return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(500)
                .statusMessage("Internal Server Error")
                .businessCode(500)
                .message(exception.getMessage() != null ? exception.getMessage() : "Internal server error")
                .headers(new java.util.HashMap<>())
                .body(json)
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        } catch (Exception e) {
            log.error("Failed to serialize error response", e);
            return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(500)
                .statusMessage("Internal Server Error")
                .businessCode(500)
                .message("Internal server error")
                .headers(new java.util.HashMap<>())
                .body("{\"error\":\"Internal server error\"}")
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        }
    }
    
    private boolean isDevelopmentMode() {
        String env = System.getProperty("app.environment", "production");
        return "development".equalsIgnoreCase(env) || "dev".equalsIgnoreCase(env);
    }
    
    private String getStackTrace(Throwable ex) {
        java.io.StringWriter sw = new java.io.StringWriter();
        java.io.PrintWriter pw = new java.io.PrintWriter(sw);
        ex.printStackTrace(pw);
        return sw.toString();
    }
    
    /**
     * 异常处理方法封装
     */
    private static class ExceptionHandlerMethod {
        private final Object bean;
        private final Method method;
        private final Class<? extends Throwable> exceptionType;
        
        public ExceptionHandlerMethod(@NotNull Object bean, 
                                     @NotNull Method method, 
                                     @NotNull Class<? extends Throwable> exceptionType) {
            this.bean = bean;
            this.method = method;
            this.exceptionType = exceptionType;
        }
        
        @NotNull
        public Object getBean() {
            return bean;
        }
        
        @NotNull
        public Method getMethod() {
            return method;
        }
        
        @NotNull
        public Class<? extends Throwable> getExceptionType() {
            return exceptionType;
        }
    }
}
