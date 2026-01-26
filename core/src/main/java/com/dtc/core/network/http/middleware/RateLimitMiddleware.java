package com.dtc.core.network.http.middleware;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;

/**
 * 速率限制中间件抽象类
 * 根据客户端 IP 对请求进行速率限制
 * 
 * 开发者可以继承此类并重写以下方法来自定义速率限制行为：
 * - {@link #getClientIdentifier(RequestEntity)} - 获取客户端标识符（默认使用 clientId）
 * - {@link #shouldRateLimit(String, int, long)} - 判断是否应该进行速率限制
 * 
 * 框架会自动从 IoC 容器中加载实现了此类的 Bean 实例。
 * 
 * 使用示例：
 * <pre>
 * &#64;Component
 * public class CustomRateLimitMiddleware extends RateLimitMiddleware {
 *     public CustomRateLimitMiddleware() {
 *         super(200, 60000); // 每分钟 200 个请求
 *     }
 *     
 *     &#64;Override
 *     protected String getClientIdentifier(RequestEntity&lt;?&gt; request) {
 *         // 使用 IP 地址作为客户端标识符
 *         return request.getHeader("X-Forwarded-For");
 *     }
 * }
 * </pre>
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public abstract class RateLimitMiddleware implements HttpMiddleware {

    protected final int maxRequests;
    protected final long windowMs;
    protected final ConcurrentHashMap<String, RateLimitInfo> rateLimitMap = new ConcurrentHashMap<>();

    /**
     * 默认构造函数
     * 使用默认配置：每分钟 100 个请求
     */
    protected RateLimitMiddleware() {
        this(100, 60000); // 默认：每分钟 100 个请求
    }

    /**
     * 构造函数
     * 
     * @param maxRequests 时间窗口内允许的最大请求数
     * @param windowMs 时间窗口大小（毫秒）
     */
    protected RateLimitMiddleware(int maxRequests, long windowMs) {
        this.maxRequests = maxRequests;
        this.windowMs = windowMs;
    }

    @Override
    public int getPriority() {
        return 40; // 速率限制优先级较高
    }

    @Override
    @Nullable
    public ResponseEntity<String> beforeRequest(@NotNull RequestEntity<?> request) {
        String clientId = getClientIdentifier(request);
        long currentTime = System.currentTimeMillis();

        RateLimitInfo rateLimitInfo = rateLimitMap.computeIfAbsent(clientId, k -> new RateLimitInfo(currentTime));

        // 检查时间窗口是否过期
        if (currentTime - rateLimitInfo.getWindowStart() > windowMs) {
            // 重置时间窗口
            rateLimitInfo.reset(currentTime);
        }

        // 检查请求数量
        if (rateLimitInfo.getRequestCount() >= maxRequests) {
            if (shouldRateLimit(clientId, rateLimitInfo.getRequestCount(), windowMs)) {
                return createRateLimitResponse();
            }
        }

        // 增加请求计数
        rateLimitInfo.incrementRequest();

        return null;
    }

    @Override
    @Nullable
    public ResponseEntity<String> afterRequest(@NotNull RequestEntity<?> request, @NotNull ResponseEntity<String> response) {
        // 子类可以重写此方法实现响应后的速率限制处理逻辑
        return null;
    }

    /**
     * 获取客户端标识符（可重写）
     * 默认使用 request.getClientId()
     * 
     * @param request HTTP 请求实体
     * @return 客户端标识符
     */
    @NotNull
    protected String getClientIdentifier(@NotNull RequestEntity<?> request) {
        String clientId = request.getClientId();
        return clientId != null ? clientId : "unknown";
    }

    /**
     * 判断是否应该进行速率限制（可重写）
     * 默认当请求数达到 maxRequests 时进行限制
     * 
     * @param clientId 客户端标识符
     * @param requestCount 当前请求数
     * @param windowMs 时间窗口大小（毫秒）
     * @return 如果应该进行速率限制返回 true，否则返回 false
     */
    protected boolean shouldRateLimit(@NotNull String clientId, int requestCount, long windowMs) {
        return requestCount >= maxRequests;
    }

    /**
     * 创建速率限制响应
     */
    @NotNull
    protected ResponseEntity<String> createRateLimitResponse() {
        Map<String, String> headers = new java.util.HashMap<>();
        headers.put("Retry-After", String.valueOf(windowMs / 1000));
        
        Map<String, Object> protocolAttributes = new java.util.HashMap<>();
        protocolAttributes.put("statusCode", 429);
        protocolAttributes.put("statusMessage", "Too Many Requests");
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(429)
                .statusMessage("Too Many Requests")
                .businessCode(429)
                .message("Too many requests")
                .headers(headers)
                .body("{\"error\":\"Rate Limit Exceeded\",\"message\":\"Too many requests\"}")
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 清理过期的速率限制信息
     */
    public void cleanupExpiredEntries() {
        long currentTime = System.currentTimeMillis();
        rateLimitMap.entrySet().removeIf(entry -> currentTime - entry.getValue().getWindowStart() > windowMs);
    }

    /**
     * 获取活动客户端数量
     */
    public int getActiveClients() {
        return rateLimitMap.size();
    }

    /**
     * 速率限制信息
     */
    protected static class RateLimitInfo {
        private long windowStart;
        private final AtomicInteger requestCount = new AtomicInteger(0);

        public RateLimitInfo(long windowStart) {
            this.windowStart = windowStart;
        }

        public long getWindowStart() {
            return windowStart;
        }

        public int getRequestCount() {
            return requestCount.get();
        }

        public void incrementRequest() {
            requestCount.incrementAndGet();
        }

        public void reset(long newWindowStart) {
            this.windowStart = newWindowStart;
            requestCount.set(0);
        }
    }
}
