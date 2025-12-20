package com.dtc.core.network.http;

import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.statistics.StatisticsCollector;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpVersion;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * HTTP服务器
 * 负责处理HTTP请求和响应，通过Netty服务器接收请求并分发处理
 * 注册路由和HTTP服务器的启动和停止通过NettyServer来管理
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class HttpServer extends ChannelInboundHandlerAdapter {

    private static final Logger log = LoggerFactory.getLogger(HttpServer.class);
    private final StatisticsCollector statisticsCollector;

    @Inject
    public HttpServer(@NotNull StatisticsCollector statisticsCollector) {
        this.statisticsCollector = statisticsCollector;
    }

    // ========== ChannelInboundHandlerAdapter 方法 ==========

    @Override
    public void channelActive(@NotNull ChannelHandlerContext ctx) throws Exception {
        statisticsCollector.onConnectionEstablished();
        log.debug("🔍 New HTTP connection established. Active connections: {}",
                statisticsCollector.getActiveConnections());
        super.channelActive(ctx);
    }

    @Override
    public void channelInactive(@NotNull ChannelHandlerContext ctx) throws Exception {
        statisticsCollector.onConnectionClosed();
        log.debug("🔍 HTTP connection closed. Active connections: {}", statisticsCollector.getActiveConnections());
        super.channelInactive(ctx);
    }

    @Override
    public void channelRead(@NotNull ChannelHandlerContext ctx, @NotNull Object msg) throws Exception {
        if (msg instanceof FullHttpRequest) {
            handleHttpRequest(ctx, (FullHttpRequest) msg);
        } else {
            log.warn("⚠️  Received unexpected message type: {}", msg.getClass().getSimpleName());
            ctx.fireChannelRead(msg);
        }
    }

    @Override
    public void exceptionCaught(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause) throws Exception {
        log.error("❌ HTTP server exception", cause);
        ctx.close();
    }

    // ========== HTTP请求处理方法 ==========

    /**
     * 处理HTTP请求
     * 
     * @param ctx     ChannelHandlerContext
     * @param request HTTP请求
     */
    private void handleHttpRequest(@NotNull ChannelHandlerContext ctx, @NotNull FullHttpRequest request) {
        long startTime = System.currentTimeMillis();
        statisticsCollector.onRequestStart();

        try {
            log.debug("📥 Received HTTP request: {} {}", request.method(), request.uri());

            // 创建HTTP请求实体
            RequestEntity<String> requestEntity = createRequestEntity(request);

            // 处理请求
            ResponseEntity<String> responseEntity = processRequest(requestEntity);

            // 发送响应
            sendResponse(ctx, responseEntity);
            log.debug("📤 Sent HTTP response: {}", responseEntity.getStatusCode());

            // 记录请求完成
            long processingTime = System.currentTimeMillis() - startTime;
            statisticsCollector.onRequestComplete(processingTime);

        } catch (Exception e) {
            log.error("❌ Failed to handle HTTP request", e);
            statisticsCollector.onRequestError();
            sendErrorResponse(ctx, HttpResponseStatus.INTERNAL_SERVER_ERROR, "Internal Server Error");
        }
    }

    /**
     * 创建HTTP请求实体
     * 
     * @param request Netty HTTP请求
     * @return RequestEntity对象
     */
    @NotNull
    private RequestEntity<String> createRequestEntity(@NotNull FullHttpRequest request) {
        // 提取查询参数
        Map<String, String> queryParams = new HashMap<>();
        String uri = request.uri();
        int queryIndex = uri.indexOf('?');
        String path = queryIndex >= 0 ? uri.substring(0, queryIndex) : uri;
        
        if (queryIndex >= 0) {
            String queryString = uri.substring(queryIndex + 1);
            String[] pairs = queryString.split("&");
            for (String pair : pairs) {
                int eqIndex = pair.indexOf('=');
                if (eqIndex > 0) {
                    String key = pair.substring(0, eqIndex);
                    String value = eqIndex < pair.length() - 1 ? pair.substring(eqIndex + 1) : "";
                    queryParams.put(key, value);
                }
            }
        }
        
        // 提取请求头
        Map<String, String> headers = new HashMap<>();
        request.headers().forEach(entry -> headers.put(entry.getKey().toLowerCase(), entry.getValue()));
        
        // 构建协议特定属性
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", request.method().name());
        protocolAttributes.put("uri", uri);
        protocolAttributes.put("version", request.protocolVersion());
        protocolAttributes.put("queryParameters", queryParams);
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        // 提取请求体
        String body = null;
        if (request.content() != null && request.content().readableBytes() > 0) {
            body = request.content().toString(java.nio.charset.StandardCharsets.UTF_8);
        }
        
        return new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path(path)
                .headers(headers)
                .body(body)
                .contentType(request.headers().get("Content-Type"))
                .clientId(null) // 可以通过路由管理器获取客户端ID
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 处理HTTP请求
     * 
     * @param request HTTP请求实体
     * @return HTTP响应实体
     */
    @NotNull
    private ResponseEntity<String> processRequest(@NotNull RequestEntity<String> request) {
        try {
            // 简单的请求处理，可以通过路由管理器实现更复杂的路由处理
            String path = request.getPath();

            if ("/health".equals(path)) {
                return createHealthResponse();
            } else if ("/status".equals(path)) {
                return createStatusResponse();
            } else if ("/".equals(path)) {
                return createWelcomeResponse();
            } else {
                return createNotFoundResponse();
            }

        } catch (Exception e) {
            log.error("❌ Failed to process request", e);
            return createErrorResponse(500, "Internal Server Error: " + e.getMessage());
        }
    }

    /**
     * 发送HTTP响应
     * 
     * @param ctx      ChannelHandlerContext
     * @param response HTTP响应实体
     */
    private void sendResponse(@NotNull ChannelHandlerContext ctx, @NotNull ResponseEntity<String> response) {
        try {
            // 简单的响应发送，可以通过路由管理器转换为Netty响应
            FullHttpResponse httpResponse = createNettyResponse(response);
            ctx.writeAndFlush(httpResponse);
            log.debug("📤 Sent HTTP response: {}", httpResponse.status());
        } catch (Exception e) {
            log.error("❌ Failed to send response", e);
            sendErrorResponse(ctx, HttpResponseStatus.INTERNAL_SERVER_ERROR, "Response Error");
        }
    }

    /**
     * 创建Netty HTTP响应
     */
    @NotNull
    private FullHttpResponse createNettyResponse(@NotNull ResponseEntity<String> response) {
        HttpResponseStatus status = HttpResponseStatus.valueOf(response.getStatusCode());
        FullHttpResponse httpResponse = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, status);

        // 设置响应头
        response.getHeaders().forEach((key, value) -> {
            httpResponse.headers().set(key, value);
        });

        // 设置内容类型
        String contentType = response.getContentType();
        if (contentType != null) {
            httpResponse.headers().set(HttpHeaderNames.CONTENT_TYPE, contentType);
        } else {
            httpResponse.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=UTF-8");
        }

        // 设置响应内容
        String content = response.getBody();
        if (content != null && !content.isEmpty()) {
            httpResponse.content().writeBytes(content.getBytes());
        }

        // 设置内容长度头部
        httpResponse.headers().set(HttpHeaderNames.CONTENT_LENGTH, httpResponse.content().readableBytes());

        return httpResponse;
    }

    // ========== 响应创建方法 ==========

    /**
     * 创建健康检查响应
     */
    @NotNull
    private ResponseEntity<String> createHealthResponse() {
        String content = "{\"status\":\"healthy\",\"timestamp\":" + System.currentTimeMillis() + "}";
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", 200);
        protocolAttributes.put("statusMessage", "OK");
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(200)
                .statusMessage("OK")
                .businessCode(200)
                .message("OK")
                .body(content)
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 创建状态响应
     */
    @NotNull
    private ResponseEntity<String> createStatusResponse() {
        String content = String.format("{\"status\":\"running\",\"activeConnections\":%d,\"timestamp\":%d}",
                statisticsCollector.getActiveConnections(), System.currentTimeMillis());
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", 200);
        protocolAttributes.put("statusMessage", "OK");
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(200)
                .statusMessage("OK")
                .businessCode(200)
                .message("OK")
                .body(content)
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 创建欢迎响应
     */
    @NotNull
    private ResponseEntity<String> createWelcomeResponse() {
        String content = "{\"message\":\"Welcome to Network Service Template HTTP API\",\"version\":\"1.0.0\"}";
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", 200);
        protocolAttributes.put("statusMessage", "OK");
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(200)
                .statusMessage("OK")
                .businessCode(200)
                .message("OK")
                .body(content)
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 创建404响应
     */
    @NotNull
    private ResponseEntity<String> createNotFoundResponse() {
        String content = "{\"error\":\"Not Found\",\"message\":\"The requested resource was not found\"}";
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", 404);
        protocolAttributes.put("statusMessage", "Not Found");
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(404)
                .statusMessage("Not Found")
                .businessCode(404)
                .message("The requested resource was not found")
                .body(content)
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 创建错误响应
     */
    @NotNull
    private ResponseEntity<String> createErrorResponse(int statusCode, String message) {
        String content = String.format("{\"error\":\"Server Error\",\"message\":\"%s\"}", message);
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", statusCode);
        protocolAttributes.put("statusMessage", "Server Error");
        
        return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(statusCode)
                .statusMessage("Server Error")
                .businessCode(statusCode)
                .message(message)
                .body(content)
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
    }

    /**
     * 发送错误响应
     * 
     * @param ctx     ChannelHandlerContext
     * @param status  响应状态
     * @param message 错误消息
     */
    private void sendErrorResponse(@NotNull ChannelHandlerContext ctx, @NotNull HttpResponseStatus status,
            @NotNull String message) {
        try {
            FullHttpResponse response = new DefaultFullHttpResponse(
                    HttpVersion.HTTP_1_1, status);
            response.headers().set(HttpHeaderNames.CONTENT_TYPE, "text/plain; charset=UTF-8");
            response.content().writeBytes(message.getBytes());
            response.headers().set(HttpHeaderNames.CONTENT_LENGTH, response.content().readableBytes());

            ctx.writeAndFlush(response);
        } catch (Exception e) {
            log.error("❌ Failed to send error response", e);
            ctx.close();
        }
    }

    // ========== 统计信息方法 ==========

    /**
     * 获取活动连接数
     * 
     * @return 活动连接数
     */
    public int getActiveConnections() {
        return statisticsCollector.getActiveConnections();
    }

    /**
     * 获取总客户端数
     * 
     * @return 总客户端数
     */
    public int getTotalClients() {
        return statisticsCollector.getTotalClients();
    }

    /**
     * 获取总请求数
     * 
     * @return 总请求数
     */
    public long getTotalRequests() {
        return statisticsCollector.getTotalRequests();
    }

    /**
     * 获取统计信息
     * 
     * @return 统计信息
     */
    @NotNull
    public StatisticsCollector.StatisticsInfo getStatistics() {
        return statisticsCollector.getStatistics();
    }
}
