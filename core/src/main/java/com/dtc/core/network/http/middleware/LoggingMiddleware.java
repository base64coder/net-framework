package com.dtc.core.network.http.middleware;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;

/**
 * 日志记录中间件抽象类
 * 记录 HTTP 请求和响应的详细信息
 * 
 * 开发者可以继承此类并重写以下方法来自定义日志记录行为：
 * - {@link #logRequest(RequestEntity)} - 记录请求信息
 * - {@link #logResponse(RequestEntity, ResponseEntity)} - 记录响应信息
 * 
 * 框架会自动从 IoC 容器中加载实现了此类的 Bean 实例。
 * 
 * 使用示例：
 * <pre>
 * &#64;Component
 * public class CustomLoggingMiddleware extends LoggingMiddleware {
 *     &#64;Override
 *     protected void logRequest(RequestEntity&lt;?&gt; request) {
 *         // 实现自定义的请求日志记录逻辑
 *         customLogger.log("Request: " + request.getPath());
 *     }
 *     
 *     &#64;Override
 *     protected void logResponse(RequestEntity&lt;?&gt; request, ResponseEntity&lt;String&gt; response) {
 *         // 实现自定义的响应日志记录逻辑
 *         customLogger.log("Response: " + response.getStatusCode());
 *     }
 * }
 * </pre>
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public abstract class LoggingMiddleware implements HttpMiddleware {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    @Override
    public int getPriority() {
        return 20; // 日志记录优先级较低
    }

    @Override
    @Nullable
    public ResponseEntity<String> beforeRequest(@NotNull RequestEntity<?> request) {
        logRequest(request);
        return null;
    }

    @Override
    @Nullable
    public ResponseEntity<String> afterRequest(@NotNull RequestEntity<?> request, @NotNull ResponseEntity<String> response) {
        logResponse(request, response);
        return null;
    }

    /**
     * 记录请求信息（可重写）
     * 
     * @param request HTTP 请求实体
     */
    protected void logRequest(@NotNull RequestEntity<?> request) {
        Object method = request.getProtocolAttribute("method");
        String methodStr = method instanceof String ? (String) method : "UNKNOWN";
        log.info("📥 Received HTTP Request: {} {} from client {}", methodStr, request.getPath(),
                request.getClientId());

        // 记录请求详细信息
        if (log.isDebugEnabled()) {
            log.debug("Request details: {}", request);
            log.debug("Request headers: {}", request.getHeaders());
            if (request.getBody() != null) {
                log.debug("Request body: {}", request.getBody());
            }
        }
    }

    /**
     * 记录响应信息（可重写）
     * 
     * @param request HTTP 请求实体
     * @param response HTTP 响应实体
     */
    protected void logResponse(@NotNull RequestEntity<?> request, @NotNull ResponseEntity<String> response) {
        long duration = System.currentTimeMillis() - request.getTimestamp();
        Object method = request.getProtocolAttribute("method");
        String methodStr = method instanceof String ? (String) method : "UNKNOWN";
        log.info("📤 Sent HTTP Response: {} {} -> {} ({}ms)", methodStr, request.getPath(),
                response.getStatusCode(), duration);

        // 记录响应详细信息
        if (log.isDebugEnabled()) {
            log.debug("Response details: {}", response);
            log.debug("Response headers: {}", response.getHeaders());
            if (response.getBody() != null) {
                log.debug("Response body: {}", response.getBody());
            }
        }
    }
}
