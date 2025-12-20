package com.dtc.core.web;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.web.DeleteMapping;
import com.dtc.annotations.web.GetMapping;
import com.dtc.annotations.web.PostMapping;
import com.dtc.annotations.web.PutMapping;
import com.dtc.annotations.web.RequestMapping;
import com.dtc.annotations.web.RestController;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.http.HttpRouteManager;
import com.dtc.core.network.http.route.HttpRouteHandler;
import com.dtc.core.web.argument.HandlerMethodArgumentResolverComposite;
import com.dtc.core.web.exception.ExceptionHandlerResolver;
import com.dtc.core.web.response.ApiResponseConverter;
import com.dtc.core.web.validation.ValidationInterceptor;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Web控制器扫描器
 * 扫描并注册所有@RestController注解的控制器
 * Web 控制器扫描器，扫描并注册带有 @RestController 注解的控制器
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class WebControllerScanner {

    private static final Logger log = LoggerFactory.getLogger(WebControllerScanner.class);

    private final @NotNull HttpRouteManager routeManager;
    private final @NotNull BeanProvider beanProvider;
    private final @NotNull HandlerMethodArgumentResolverComposite argumentResolver;
    private final @NotNull ExceptionHandlerResolver exceptionHandlerResolver;
    private final @NotNull ValidationInterceptor validationInterceptor;
    private final @NotNull Map<String, HandlerMethod> handlerMethods = new ConcurrentHashMap<>();
    @Nullable
    private ApiResponseConverter apiResponseConverter;
    
    @Nullable
    private com.dtc.core.web.i18n.I18nMessageHandler i18nHandler;
    
    @Inject
    public WebControllerScanner(@NotNull HttpRouteManager routeManager,
                                @NotNull BeanProvider beanProvider,
                                @NotNull HandlerMethodArgumentResolverComposite argumentResolver,
                                @NotNull ExceptionHandlerResolver exceptionHandlerResolver,
                                @NotNull ValidationInterceptor validationInterceptor) {
        this.routeManager = routeManager;
        this.beanProvider = beanProvider;
        this.argumentResolver = argumentResolver;
        this.exceptionHandlerResolver = exceptionHandlerResolver;
        this.validationInterceptor = validationInterceptor;
    }
    
    /**
     * 设置 ApiResponseConverter（可选注入）
     */
    @Inject
    public void setApiResponseConverter(@Nullable ApiResponseConverter apiResponseConverter) {
        this.apiResponseConverter = apiResponseConverter;
    }
    
    /**
     * 设置 I18nMessageHandler（可选注入）
     */
    @Inject
    public void setI18nHandler(@Nullable com.dtc.core.web.i18n.I18nMessageHandler i18nHandler) {
        this.i18nHandler = i18nHandler;
    }

    /**
     * 扫描并注册所有控制器
     * 
     * @param basePackage 基础包名，如果为空则扫描所有已注册的Bean
     */
    public void scanAndRegister(@NotNull String basePackage) {
        log.info("🔍 Scanning for controllers in package: {}", basePackage);

        try {
            // 初始化异常处理器
            exceptionHandlerResolver.initialize();
            
            // 获取所有Bean
            Map<String, Object> beans = beanProvider.getAllBeans();
            
            int controllerCount = 0;
            int methodCount = 0;

            for (Map.Entry<String, Object> entry : beans.entrySet()) {
                Object bean = entry.getValue();
                if (bean == null) {
                    continue;
                }
                
                Class<?> beanType = bean.getClass();

                // 检查是否有@RestController注解
                if (beanType.isAnnotationPresent(RestController.class)) {
                    controllerCount++;
                    methodCount += registerController(bean, beanType);
                }
            }

            if (controllerCount > 0) {
                log.info("✅ Scanned and registered {} controllers with {} handler methods", controllerCount, methodCount);
            } else {
                log.info("ℹ️  No @RestController found in package: {}", basePackage);
            }

        } catch (Exception e) {
            log.error("❌ Failed to scan controllers", e);
            throw new RuntimeException("Failed to scan controllers", e);
        }
    }

    /**
     * 扫描并注册指定类型的控制器
     * 如果指定类型则只注册该控制器，否则扫描所有已注册的Bean
     * 
     * @param controllerClass 控制器类型
     * @param controllerInstance 控制器实例
     */
    public void registerController(@NotNull Class<?> controllerClass, @NotNull Object controllerInstance) {
        if (controllerClass.isAnnotationPresent(RestController.class)) {
            registerController(controllerInstance, controllerClass);
            log.info("✅ Registered controller: {}", controllerClass.getSimpleName());
        } else {
            log.warn("⚠️  Class {} is not annotated with @RestController", controllerClass.getName());
        }
    }

    /**
     * 注册控制器
     */
    private int registerController(@NotNull Object bean, @NotNull Class<?> controllerType) {
        RestController controllerAnnotation = controllerType.getAnnotation(RestController.class);
        String basePath = controllerAnnotation != null ? controllerAnnotation.value() : "";

        int methodCount = 0;
        Method[] methods = controllerType.getDeclaredMethods();

        for (Method method : methods) {
            // 检查方法是否有映射注解
            RequestMappingInfo mappingInfo = extractMappingInfo(method, basePath);
            if (mappingInfo != null) {
                registerHandlerMethod(bean, method, mappingInfo);
                methodCount++;
            }
        }

        return methodCount;
    }

    /**
     * 提取映射信息
     */
    @Nullable
    private RequestMappingInfo extractMappingInfo(@NotNull Method method, @NotNull String basePath) {
        // 检查@GetMapping
        if (method.isAnnotationPresent(GetMapping.class)) {
            GetMapping mapping = method.getAnnotation(GetMapping.class);
            String path = basePath + mapping.value();
            return new RequestMappingInfo("GET", path);
        }

        // 检查@PostMapping
        if (method.isAnnotationPresent(PostMapping.class)) {
            PostMapping mapping = method.getAnnotation(PostMapping.class);
            String path = basePath + mapping.value();
            return new RequestMappingInfo("POST", path);
        }

        // 检查@PutMapping
        if (method.isAnnotationPresent(PutMapping.class)) {
            PutMapping mapping = method.getAnnotation(PutMapping.class);
            String path = basePath + mapping.value();
            return new RequestMappingInfo("PUT", path);
        }

        // 检查@DeleteMapping
        if (method.isAnnotationPresent(DeleteMapping.class)) {
            DeleteMapping mapping = method.getAnnotation(DeleteMapping.class);
            String path = basePath + mapping.value();
            return new RequestMappingInfo("DELETE", path);
        }

        // 检查@RequestMapping
        if (method.isAnnotationPresent(RequestMapping.class)) {
            RequestMapping mapping = method.getAnnotation(RequestMapping.class);
            String path = basePath + mapping.value();
            RequestMapping.RequestMethod[] methods = mapping.method();
            if (methods.length > 0) {
                return new RequestMappingInfo(methods[0].name(), path);
            } else {
                return new RequestMappingInfo("GET", path);
            }
        }

        return null;
    }

    /**
     * 注册处理方法
     */
    private void registerHandlerMethod(@NotNull Object bean, @NotNull Method method, @NotNull RequestMappingInfo mappingInfo) {
        HandlerMethod handlerMethod = new HandlerMethod(bean, method);
        String routeKey = mappingInfo.getMethod() + ":" + mappingInfo.getPath();
        handlerMethods.put(routeKey, handlerMethod);

        // 创建路由处理器
        HttpRouteHandler routeHandler = createRouteHandler(handlerMethod);

        // 注册路由
        routeManager.registerRoute(mappingInfo.getMethod(), mappingInfo.getPath(), routeHandler);

        log.debug("✅ Registered handler method: {} {} -> {}", 
            mappingInfo.getMethod(), mappingInfo.getPath(), handlerMethod.getDescription());
    }

    /**
     * 创建路由处理器
     */
    @NotNull
    private HttpRouteHandler createRouteHandler(@NotNull HandlerMethod handlerMethod) {
        return request -> {
            try {
                // 解析方法参数
                Object[] args = resolveArguments(handlerMethod, request);
                
                // Bean Validation 验证
                validationInterceptor.validate(handlerMethod.getMethod(), args);

                // 调用处理方法
                Object result = handlerMethod.getMethod().invoke(handlerMethod.getBean(), args);

                // 处理返回值
                return handleReturnValue(result, request);

            } catch (jakarta.validation.ConstraintViolationException e) {
                // 验证异常，返回 400 Bad Request
                log.warn("Validation failed for handler: {}", handlerMethod.getDescription(), e);
                return exceptionHandlerResolver.resolveException(request, e);
            } catch (Exception e) {
                // 其他异常，使用异常处理器解析
                log.error("❌ Error invoking handler method: {}", handlerMethod.getDescription(), e);
                return exceptionHandlerResolver.resolveException(request, e);
            }
        };
    }

    /**
     * 解析方法参数
     */
    @NotNull
    private Object[] resolveArguments(@NotNull HandlerMethod handlerMethod, @NotNull RequestEntity<?> request) throws Exception {
        Parameter[] parameters = handlerMethod.getParameters();
        Object[] args = new Object[parameters.length];

        for (int i = 0; i < parameters.length; i++) {
            Parameter parameter = parameters[i];

            // 直接注入RequestEntity类型
            if (parameter.getType() == RequestEntity.class) {
                args[i] = request;
            } else if (argumentResolver.supportsParameter(parameter)) {
                args[i] = argumentResolver.resolveArgument(parameter, request);
            } else {
                args[i] = null;
            }
        }

        return args;
    }

    /**
     * 处理返回值
     */
    @NotNull
    private ResponseEntity<String> handleReturnValue(@Nullable Object returnValue, @NotNull RequestEntity<?> request) {
        if (returnValue == null) {
            return createSuccessResponse(200, null);
        }

        // 如果返回值是ResponseEntity类型，处理响应包装
        if (returnValue instanceof ResponseEntity) {
            ResponseEntity<?> responseEntity = (ResponseEntity<?>) returnValue;
            
            // 如果 ResponseEntity 已经包含业务字段（businessCode, message），直接使用
            // 否则需要包装 body 为业务响应格式
            ResponseEntity<?> processedEntity = responseEntity;
            
            // 如果 businessCode 未设置（为 -1 或等于 statusCode），需要设置
            if (responseEntity.getBusinessCode() == responseEntity.getStatusCode() && 
                responseEntity.getBusinessCode() != 200) {
                // 可能需要包装 body
                processedEntity = new ResponseEntity.Builder<>(responseEntity)
                    .businessCode(com.dtc.core.web.response.BusinessCode.SUCCESS.getCode())
                    .message(com.dtc.core.web.response.BusinessCode.SUCCESS.getMessageKey())
                    .build();
            }
            
            // 处理国际化
            if (i18nHandler != null) {
                String acceptLanguage = request.getHeaders().get("accept-language");
                java.util.Locale locale = com.dtc.core.web.i18n.I18nMessageHandler.parseLocale(acceptLanguage);
                processedEntity = i18nHandler.processResponseEntity(processedEntity, locale);
            }
            
            // 转换为 ResponseEntity<String>
            if (apiResponseConverter != null) {
                String acceptLanguage = request.getHeaders().get("accept-language");
                return apiResponseConverter.convert(processedEntity, acceptLanguage);
            } else {
                // 如果没有 converter，需要手动序列化 body 为 JSON 字符串
                try {
                    com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
                    String jsonBody = objectMapper.writeValueAsString(processedEntity.getBody());
                    // 手动构建 ResponseEntity<String>
                    return new ResponseEntity.Builder<String>()
                        .protocol(processedEntity.getProtocol())
                        .statusCode(processedEntity.getStatusCode())
                        .statusMessage(processedEntity.getStatusMessage())
                        .businessCode(processedEntity.getBusinessCode())
                        .message(processedEntity.getMessage())
                        .headers(processedEntity.getHeaders())
                        .body(jsonBody)
                        .contentType(processedEntity.getContentType())
                        .timestamp(processedEntity.getTimestamp())
                        .protocolAttributes(processedEntity.getProtocolAttributes())
                        .errors(processedEntity.getErrors())
                        .build();
                } catch (Exception e) {
                    log.error("Failed to serialize response body", e);
                    return createErrorResponse(500, "Failed to serialize response");
                }
            }
        }

        // 否则序列化为JSON响应（统一包装为ResponseEntity格式）
        try {
            // 统一响应包装：所有返回值都包装为 ResponseEntity
            ResponseEntity<Object> responseEntity = ResponseEntity.ok(returnValue);
            
            // 处理国际化
            if (i18nHandler != null) {
                String acceptLanguage = request.getHeaders().get("accept-language");
                java.util.Locale locale = com.dtc.core.web.i18n.I18nMessageHandler.parseLocale(acceptLanguage);
                responseEntity = i18nHandler.processResponseEntity(responseEntity, locale);
            }
            
            if (apiResponseConverter != null) {
                String acceptLanguage = request.getHeaders().get("accept-language");
                return apiResponseConverter.convert(responseEntity, acceptLanguage);
            } else {
                // 如果没有 converter，需要手动序列化 body 为 JSON 字符串
                try {
                    com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
                    String jsonBody = objectMapper.writeValueAsString(responseEntity.getBody());
                    // 手动构建 ResponseEntity<String>，因为 responseEntity 是 ResponseEntity<Object>
                    return new ResponseEntity.Builder<String>()
                        .protocol(responseEntity.getProtocol())
                        .statusCode(responseEntity.getStatusCode())
                        .statusMessage(responseEntity.getStatusMessage())
                        .businessCode(responseEntity.getBusinessCode())
                        .message(responseEntity.getMessage())
                        .headers(responseEntity.getHeaders())
                        .body(jsonBody)
                        .contentType(responseEntity.getContentType())
                        .timestamp(responseEntity.getTimestamp())
                        .protocolAttributes(responseEntity.getProtocolAttributes())
                        .errors(responseEntity.getErrors())
                        .build();
                } catch (Exception e) {
                    log.error("Failed to serialize response body", e);
                    return createErrorResponse(500, "Failed to serialize response");
                }
            }
        } catch (Exception e) {
            log.error("Failed to serialize return value", e);
            return createErrorResponse(500, "Failed to serialize response");
        }
    }

    /**
     * 创建成功响应
     */
    @NotNull
    private ResponseEntity<String> createSuccessResponse(int statusCode, @Nullable String body) {
        Map<String, Object> protocolAttributes = new java.util.HashMap<>();
        protocolAttributes.put("statusCode", statusCode);
        protocolAttributes.put("statusMessage", "OK");
        
        return new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(statusCode)
            .statusMessage("OK")
            .businessCode(statusCode)
            .message("OK")
            .body(body != null ? body : "")
            .contentType("application/json; charset=utf-8")
            .timestamp(System.currentTimeMillis())
            .protocolAttributes(protocolAttributes)
            .build();
    }

    /**
     * 创建错误响应
     */
    @NotNull
    private ResponseEntity<String> createErrorResponse(int statusCode, @NotNull String message) {
        Map<String, Object> protocolAttributes = new java.util.HashMap<>();
        protocolAttributes.put("statusCode", statusCode);
        protocolAttributes.put("statusMessage", message);
        
        try {
            com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();
            String json = objectMapper.writeValueAsString(Map.of("error", message));
            return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(statusCode)
                .statusMessage(message)
                .businessCode(statusCode)
                .message(message)
                .body(json)
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        } catch (Exception e) {
            return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(statusCode)
                .statusMessage(message)
                .businessCode(statusCode)
                .message(message)
                .body("{\"error\":\"" + message + "\"}")
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        }
    }

    /**
     * 请求映射信息
     */
    private static class RequestMappingInfo {
        private final String method;
        private final String path;

        public RequestMappingInfo(@NotNull String method, @NotNull String path) {
            this.method = method;
            this.path = path;
        }

        @NotNull
        public String getMethod() {
            return method;
        }

        @NotNull
        public String getPath() {
            return path;
        }
    }
}
