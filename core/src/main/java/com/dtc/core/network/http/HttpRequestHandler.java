package com.dtc.core.network.http;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.http.middleware.HttpMiddleware;
import com.dtc.core.network.http.route.HttpRoute;
import com.dtc.core.web.HandlerMethod;
import com.dtc.core.web.filter.FilterChain;
import com.dtc.core.web.filter.FilterRegistry;
import com.dtc.core.web.interceptor.HandlerInterceptorRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * HTTP 请求处理器
 * 处理 HTTP 请求的路由分发、中间件执行和响应生成
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class HttpRequestHandler{

    private static final Logger log = LoggerFactory.getLogger(HttpRequestHandler.class);

    private final HttpRouteManager routeManager;
    private final HttpMiddlewareManager middlewareManager;
    private final FilterRegistry filterRegistry;
    private final HandlerInterceptorRegistry interceptorRegistry;
    private final ObjectMapper objectMapper;
    private final AtomicLong processedRequests = new AtomicLong(0);
    private final AtomicLong errorCount = new AtomicLong(0);

    @Inject
    public HttpRequestHandler(@NotNull HttpRouteManager routeManager,
            @NotNull HttpMiddlewareManager middlewareManager,
            @NotNull FilterRegistry filterRegistry,
            @NotNull HandlerInterceptorRegistry interceptorRegistry) {
        this.routeManager = routeManager;
        this.middlewareManager = middlewareManager;
        this.filterRegistry = filterRegistry;
        this.interceptorRegistry = interceptorRegistry;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 处理 HTTP 请求
     * 
     * @param request HTTP 请求实体
     * @return HTTP 响应实体
     */
    @NotNull
    public ResponseEntity<String> handleRequest(@NotNull RequestEntity<?> request) {
        ResponseEntity<String> response = null;
        Exception exception = null;
        Object handler = null;
        
        try {
            processedRequests.incrementAndGet();

            Object method = request.getProtocolAttribute("method");
            String methodStr = method instanceof String ? (String) method : "UNKNOWN";
            log.debug("Processing HTTP request: {} {}", methodStr, request.getPath());

            // 创建响应对象（用于 Filter 和 Interceptor）
            Map<String, Object> protocolAttributes = new java.util.HashMap<>();
            protocolAttributes.put("statusCode", 200);
            protocolAttributes.put("statusMessage", "OK");
            final ResponseEntity<String>[] finalResponse = new ResponseEntity[] {
                new ResponseEntity.Builder<String>()
                    .protocol("HTTP")
                    .statusCode(200)
                    .statusMessage("OK")
                    .businessCode(200)
                    .message("OK")
                    .protocolAttributes(protocolAttributes)
                    .build()
            };

            // 执行 Filter 链（在请求处理之前）
            FilterChain targetChain = (req, resp) -> {
                // Filter 链执行完毕后，执行实际的请求处理逻辑
                finalResponse[0] = processRequestInternal(req);
            };
            
            filterRegistry.doFilter(request, finalResponse[0], targetChain);
            response = finalResponse[0];

            // 如果 Filter 链已经设置了响应，直接返回
            if (response.getStatusCode() != 200 || (response.getBody() != null && !response.getBody().isEmpty())) {
                return response;
            }

            // 执行实际的请求处理
            response = processRequestInternal(request);
            
            log.debug("HTTP request processed successfully: {} {} -> {}", methodStr, request.getPath(),
                    response.getStatusCode());

            return response;

        } catch (Exception e) {
            Object method = request.getProtocolAttribute("method");
            String methodStr = method instanceof String ? (String) method : "UNKNOWN";
            log.error("Error processing HTTP request: {} {}", methodStr, request.getPath(), e);
            errorCount.incrementAndGet();
            exception = e;
            if (response == null) {
                response = createInternalServerErrorResponse(e.getMessage());
            }
            return response;
        } finally {
            // 执行拦截器的 afterCompletion
            if (handler instanceof HandlerMethod) {
                HandlerMethod handlerMethod = (HandlerMethod) handler;
                try {
                    interceptorRegistry.applyAfterCompletion(request, response, handlerMethod, exception);
                } catch (Exception e) {
                    log.error("Error in interceptor afterCompletion", e);
                }
            }
        }
    }
    
    /**
     * 内部请求处理方法（在 Filter 链之后执行）
     */
    @NotNull
    private ResponseEntity<String> processRequestInternal(@NotNull RequestEntity<?> request) {
        Exception exception = null;
        Object handler = null;
        ResponseEntity<String> response = null;
        
        try {
            // 执行前置中间件
            ResponseEntity<String> preResponse = executePreMiddleware(request);
            if (preResponse != null) {
                return preResponse;
            }

            // 查找匹配的路由
            Object method = request.getProtocolAttribute("method");
            String methodStr = method instanceof String ? (String) method : "GET";
            HttpRoute route = routeManager.findRoute(methodStr, request.getPath());
            if (route == null) {
                return createNotFoundResponse(request);
            }

            // 提取路径参数
            extractPathParameters(request, route);

            // 获取处理器对象（用于 Interceptor）
            handler = route.getHandler();
            
            // 创建响应对象（用于 Interceptor）
            Map<String, Object> protocolAttributes = new java.util.HashMap<>();
            protocolAttributes.put("statusCode", 200);
            protocolAttributes.put("statusMessage", "OK");
            response = new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(200)
                .statusMessage("OK")
                .businessCode(200)
                .message("OK")
                .protocolAttributes(protocolAttributes)
                .build();
            
            // 执行拦截器的 preHandle
            if (handler instanceof HandlerMethod) {
                HandlerMethod handlerMethod = (HandlerMethod) handler;
                if (!interceptorRegistry.applyPreHandle(request, response, handlerMethod)) {
                    log.debug("Interceptor preHandle returned false, stopping execution");
                    return response;
                }
            }

            // 执行路由处理器
            ResponseEntity<String> routeResponse = route.getHandler().handle(request);
            if (routeResponse == null) {
                routeResponse = createInternalServerErrorResponse("Route handler returned null");
            }
            response = routeResponse;

            // 执行拦截器的 postHandle
            if (handler instanceof HandlerMethod) {
                HandlerMethod handlerMethod = (HandlerMethod) handler;
                interceptorRegistry.applyPostHandle(request, response, handlerMethod, response);
            }

            // 执行后置中间件
            response = executePostMiddleware(request, response);

            return response;

        } catch (Exception e) {
            log.error("Error in processRequestInternal", e);
            exception = e;
            if (response == null) {
                // 使用全局异常处理器
                response = com.dtc.core.web.exception.GlobalExceptionHandler.handleException(request, e);
            }
            return response;
        } finally {
            // 执行拦截器的 afterCompletion
            if (handler instanceof HandlerMethod) {
                HandlerMethod handlerMethod = (HandlerMethod) handler;
                try {
                    interceptorRegistry.applyAfterCompletion(request, response, handlerMethod, exception);
                } catch (Exception e) {
                    log.error("Error in interceptor afterCompletion", e);
                }
            }
        }
    }

    /**
     * 执行前置中间件
     */
    @Nullable
    private ResponseEntity<String> executePreMiddleware(@NotNull RequestEntity<?> request) {
        List<HttpMiddleware> middlewares = middlewareManager.getMiddlewares();

        for (HttpMiddleware middleware : middlewares) {
            try {
                ResponseEntity<String> response = middleware.beforeRequest(request);
                if (response != null) {
                    log.debug("Middleware {} intercepted request", middleware.getClass().getSimpleName());
                    return response;
                }
            } catch (Exception e) {
                log.error("Error in pre-middleware: {}", middleware.getClass().getSimpleName(), e);
                return createInternalServerErrorResponse("Middleware error: " + e.getMessage());
            }
        }

        return null;
    }

    /**
     * 执行后置中间件
     */
    @NotNull
    private ResponseEntity<String> executePostMiddleware(@NotNull RequestEntity<?> request, @NotNull ResponseEntity<String> response) {
        List<HttpMiddleware> middlewares = middlewareManager.getMiddlewares();

        ResponseEntity<String> currentResponse = response;

        for (HttpMiddleware middleware : middlewares) {
            try {
                ResponseEntity<String> newResponse = middleware.afterRequest(request, currentResponse);
                if (newResponse != null) {
                    currentResponse = newResponse;
                }
            } catch (Exception e) {
                log.error("Error in post-middleware: {}", middleware.getClass().getSimpleName(), e);
                // 继续执行其他中间件，不中断流程
            }
        }

        return currentResponse;
    }

    /**
     * 提取路径参数
     */
    private void extractPathParameters(@NotNull RequestEntity<?> request, @NotNull HttpRoute route) {
        Map<String, String> pathParams = route.extractPathParameters(request.getPath());
        if (pathParams != null && !pathParams.isEmpty()) {
            @SuppressWarnings("unchecked")
            Map<String, String> existingParams = (Map<String, String>) request.getProtocolAttribute("pathParameters");
            if (existingParams == null) {
                existingParams = new java.util.HashMap<>();
            }
            existingParams.putAll(pathParams);
            // 更新协议属性
            Map<String, Object> protocolAttributes = new java.util.HashMap<>(request.getProtocolAttributes());
            protocolAttributes.put("pathParameters", existingParams);
        }
    }

    /**
     * 解析 JSON 请求体
     */
    @Nullable
    public <T> T parseJsonBody(@NotNull RequestEntity<?> request, @NotNull Class<T> clazz) {
        String contentType = request.getContentType();
        if (contentType == null || !contentType.toLowerCase().contains("application/json") || request.getBody() == null) {
            return null;
        }

        try {
            String bodyStr = request.getBodyAsString();
            return objectMapper.readValue(bodyStr, clazz);
        } catch (Exception e) {
            log.error("Error parsing JSON body", e);
            return null;
        }
    }

    /**
     * 解析查询参数
     */
    @NotNull
    public Map<String, String> parseQueryParameters(@NotNull RequestEntity<?> request) {
        @SuppressWarnings("unchecked")
        Map<String, String> queryParams = (Map<String, String>) request.getProtocolAttribute("queryParameters");
        return queryParams != null ? queryParams : new java.util.HashMap<>();
    }

    /**
     * 解析表单参数
     */
    @NotNull
    public Map<String, String> parseFormParameters(@NotNull RequestEntity<?> request) {
        // 可以通过路由管理器解析表单参数
        return new java.util.HashMap<>();
    }

    /**
     * 验证请求
     */
    public boolean validateRequest(@NotNull RequestEntity<?> request) {
        // 基本验证
        Object method = request.getProtocolAttribute("method");
        if (method == null || request.getPath() == null) {
            return false;
        }

        // 检查必需的头部
        if (request.getHeaders().get("host") == null) {
            return false;
        }

        return true;
    }

    /**
     * 创建 404 响应
     */
    @NotNull
    private ResponseEntity<String> createNotFoundResponse(@NotNull RequestEntity<?> request) {
        Map<String, Object> protocolAttributes = new java.util.HashMap<>();
        protocolAttributes.put("statusCode", 404);
        protocolAttributes.put("statusMessage", "Not Found");
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(404)
                .statusMessage("Not Found")
                .businessCode(404)
                .message("The requested resource was not found")
                .headers(new java.util.HashMap<>())
                .body(createErrorJson("Not Found", "The requested resource was not found"))
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 创建 500 响应
     */
    @NotNull
    private ResponseEntity<String> createInternalServerErrorResponse(@Nullable String message) {
        Map<String, Object> protocolAttributes = new java.util.HashMap<>();
        protocolAttributes.put("statusCode", 500);
        protocolAttributes.put("statusMessage", "Internal Server Error");
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(500)
                .statusMessage("Internal Server Error")
                .businessCode(500)
                .message(message != null ? message : "Internal Server Error")
                .headers(new java.util.HashMap<>())
                .body(createErrorJson("Internal Server Error", message))
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 创建错误 JSON
     */
    @NotNull
    private String createErrorJson(@NotNull String error, @Nullable String message) {
        try {
            Map<String, Object> errorMap = new java.util.HashMap<>();
            errorMap.put("error", error);
            errorMap.put("message", message != null ? message : "");
            errorMap.put("timestamp", System.currentTimeMillis());
            return objectMapper.writeValueAsString(errorMap);
        } catch (Exception e) {
            return "{\"error\":\"" + error + "\",\"message\":\"" + (message != null ? message : "") + "\"}";
        }
    }

    /**
     * 获取处理器统计信息
     */
    @NotNull
    public HttpRequestStats getStats() {
        return new HttpRequestStats(processedRequests.get(), errorCount.get());
    }

    /**
     * HTTP 请求统计信息类
     */
    public static class HttpRequestStats {
        private final long processedRequests;
        private final long errorCount;

        public HttpRequestStats(long processedRequests, long errorCount) {
            this.processedRequests = processedRequests;
            this.errorCount = errorCount;
        }

        public long getProcessedRequests() {
            return processedRequests;
        }

        public long getErrorCount() {
            return errorCount;
        }

        public double getErrorRate() {
            return processedRequests > 0 ? (double) errorCount / processedRequests : 0.0;
        }

        @Override
        public String toString() {
            return String.format("HttpRequestStats{processed=%d, errors=%d, errorRate=%.2f%%}", processedRequests,
                    errorCount, getErrorRate() * 100);
        }
    }
}
