package com.dtc.core.network.http.middleware;

import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;

/**
 * 认证中间件抽象类
 * 处理 HTTP 请求的认证和授权
 * 
 * 开发者需要继承此类并实现以下抽象方法：
 * - {@link #isValidToken(String)} - 验证令牌
 * - {@link #isAdminToken(String)} - 检查是否为管理员令牌
 * 
 * 框架会自动从 IoC 容器中加载实现了此类的 Bean 实例。
 * 
 * 使用示例：
 * <pre>
 * &#64;Component
 * public class CustomAuthMiddleware extends AuthMiddleware {
 *     &#64;Override
 *     protected boolean isValidToken(String token) {
 *         // 实现自定义的令牌验证逻辑
 *         return jwtService.validate(token);
 *     }
 *     
 *     &#64;Override
 *     protected boolean isAdminToken(String token) {
 *         // 实现自定义的管理员检查逻辑
 *         return userService.isAdmin(token);
 *     }
 * }
 * </pre>
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public abstract class AuthMiddleware implements HttpMiddleware {

    private final String[] publicPaths;
    private final String[] adminPaths;

    /**
     * 默认构造函数
     * 使用默认的公开路径和管理员路径
     */
    protected AuthMiddleware() {
        this(new String[] { "/", "/health", "/status", "/api/info" }, new String[] { "/api/admin" });
    }

    /**
     * 构造函数
     * 
     * @param publicPaths 公开路径数组（不需要认证）
     * @param adminPaths 管理员路径数组（需要管理员权限）
     */
    protected AuthMiddleware(@NotNull String[] publicPaths, @NotNull String[] adminPaths) {
        this.publicPaths = publicPaths;
        this.adminPaths = adminPaths;
    }

    @Override
    public int getPriority() {
        return 30; // 认证中间件优先级较高
    }

    @Override
    @Nullable
    public ResponseEntity<String> beforeRequest(@NotNull RequestEntity<?> request) {
        String path = request.getPath();

        // 检查是否为公开路径
        if (isPublicPath(path)) {
            return null; // 允许访问
        }

        // 检查认证头
        String authHeader = request.getHeaders().get("authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return createUnauthorizedResponse("Missing or invalid authorization header");
        }

        String token = authHeader.substring(7);
        if (!isValidToken(token)) {
            return createUnauthorizedResponse("Invalid token");
        }

        // 检查管理员路径
        if (isAdminPath(path) && !isAdminToken(token)) {
            return createForbiddenResponse("Admin access required");
        }

        return null;
    }

    @Override
    @Nullable
    public ResponseEntity<String> afterRequest(@NotNull RequestEntity<?> request, @NotNull ResponseEntity<String> response) {
        // 子类可以重写此方法实现响应后的认证处理逻辑
        return null;
    }

    /**
     * 验证令牌（抽象方法，子类必须实现）
     * 
     * @param token 令牌字符串
     * @return 如果令牌有效返回 true，否则返回 false
     */
    protected abstract boolean isValidToken(@NotNull String token);

    /**
     * 检查是否为管理员令牌（抽象方法，子类必须实现）
     * 
     * @param token 令牌字符串
     * @return 如果是管理员令牌返回 true，否则返回 false
     */
    protected abstract boolean isAdminToken(@NotNull String token);

    /**
     * 检查是否为公开路径
     */
    protected boolean isPublicPath(@NotNull String path) {
        for (String publicPath : publicPaths) {
            if (path.equals(publicPath) || path.startsWith(publicPath + "/")) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查是否为管理员路径
     */
    protected boolean isAdminPath(@NotNull String path) {
        for (String adminPath : adminPaths) {
            if (path.startsWith(adminPath)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 创建未授权响应
     */
    @NotNull
    protected ResponseEntity<String> createUnauthorizedResponse(@NotNull String message) {
        Map<String, Object> protocolAttributes = new java.util.HashMap<>();
        protocolAttributes.put("statusCode", 401);
        protocolAttributes.put("statusMessage", "Unauthorized");
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(401)
                .statusMessage("Unauthorized")
                .businessCode(401)
                .message(message)
                .headers(new java.util.HashMap<>())
                .body("{\"error\":\"Unauthorized\",\"message\":\"" + message + "\"}")
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 创建禁止访问响应
     */
    @NotNull
    protected ResponseEntity<String> createForbiddenResponse(@NotNull String message) {
        Map<String, Object> protocolAttributes = new java.util.HashMap<>();
        protocolAttributes.put("statusCode", 403);
        protocolAttributes.put("statusMessage", "Forbidden");
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(403)
                .statusMessage("Forbidden")
                .businessCode(403)
                .message(message)
                .headers(new java.util.HashMap<>())
                .body("{\"error\":\"Forbidden\",\"message\":\"" + message + "\"}")
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }
}
