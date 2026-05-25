package com.dtc.core.messaging.handler;

import java.util.HashMap;
import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.http.HttpRequestDispatching;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.network.response.ResponseEnvelopeSupport;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.QueryStringDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * HTTP 消息处理器
 * 负责处理 HTTP 协议类型的消息
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class HttpMessageHandler {

    private static final Logger log = LoggerFactory.getLogger(HttpMessageHandler.class);

    private final HttpRequestDispatching<RequestEntity<String>, ResponseEntity<String>> requestDispatching;
    private final ResponseEnvelopeSupport responseEnvelopeSupport;

    @Inject
    public HttpMessageHandler(
            @NotNull HttpRequestDispatching<RequestEntity<String>, ResponseEntity<String>> requestDispatching,
            @NotNull ResponseEnvelopeSupport responseEnvelopeSupport) {
        this.requestDispatching = requestDispatching;
        this.responseEnvelopeSupport = responseEnvelopeSupport;
    }

    /**
     * 处理 HTTP 消息
     */
    public void handleMessage(@NotNull NetworkMessageEvent event) {
        log.debug("🔍 Processing HTTP message: {}", event.getEventId());

        try {
            Object message = event.getMessage();
            ChannelHandlerContext ctx = event.getChannelContext();

            if (message instanceof FullHttpRequest) {
                FullHttpRequest nettyRequest = (FullHttpRequest) message;
                log.debug("🔄 Converting FullHttpRequest to RequestEntity");

                // 转换 Netty FullHttpRequest 为 RequestEntity
                RequestEntity<String> requestEntity = convertToRequestEntity(nettyRequest);
                Object method = requestEntity.getProtocolAttribute("method");
                String methodStr = method instanceof String ? (String) method : "UNKNOWN";
                log.debug("✅ Successfully converted to RequestEntity: {} {}",
                        methodStr, requestEntity.getPath());

                // 使用HttpRequestHandler处理请求，通过路由管理器进行路由分发
                log.debug("🔄 Calling HTTP request dispatching");
                ResponseEntity<String> responseEntity = requestDispatching.dispatch(requestEntity);
                if (responseEntity == null) {
                    log.warn("HTTP dispatch returned null for {} {}", methodStr, requestEntity.getPath());
                    responseEntity = ResponseEntity.notFound("No handler matched");
                }
                log.debug("✅ Request handler returned response");

                responseEntity = responseEnvelopeSupport.finalize(requestEntity, responseEntity);

                // 发送响应 - 将ResponseEntity转换回Netty的FullHttpResponse
                log.debug("🔄 Sending response via ctx.writeAndFlush");
                FullHttpResponse nettyResponse = convertToNettyResponse(responseEntity);
                ctx.writeAndFlush(nettyResponse);
                log.debug("✅ Response sent successfully");

                log.debug("✅ HTTP request processed successfully: {} {}",
                        methodStr, requestEntity.getPath());

            } else {
                log.warn("⚠️  Unexpected message type in HTTP handler: {}",
                        message != null ? message.getClass().getSimpleName() : "null");
            }

        } catch (Exception e) {
            log.error("❌ Error processing HTTP message: {}", event.getEventId(), e);
            handleError(event, e);
        }
    }

    /**
     * 转换 Netty FullHttpRequest 为 RequestEntity
     */
    @NotNull
    private RequestEntity<String> convertToRequestEntity(@NotNull FullHttpRequest nettyRequest) {
        try {
            // 读取HTTP方法
            String method = nettyRequest.method().name();
            String uri = nettyRequest.uri();
            QueryStringDecoder queryDecoder = new QueryStringDecoder(uri);
            String path = queryDecoder.path();

            // 读取HTTP头部
            Map<String, String> headers = new HashMap<>();
            for (java.util.Map.Entry<String, String> entry : nettyRequest.headers()) {
                headers.put(entry.getKey().toLowerCase(), entry.getValue());
            }

            // 读取查询参数
            Map<String, String> queryParams = new HashMap<>();
            queryDecoder.parameters().forEach((key, values) -> {
                if (!values.isEmpty()) {
                    queryParams.put(key, values.get(0));
                }
            });

            // 读取请求体
            String body = null;
            if (nettyRequest.content() != null && nettyRequest.content().readableBytes() > 0) {
                try {
                    byte[] bodyBytes = new byte[nettyRequest.content().readableBytes()];
                    nettyRequest.content().getBytes(0, bodyBytes);
                    body = new String(bodyBytes, java.nio.charset.StandardCharsets.UTF_8);
                } catch (Exception e) {
                    log.warn("Failed to read request body: {}", e.getMessage());
                    body = null;
                }
            }

            // 读取内容类型
            String contentType = nettyRequest.headers().get("Content-Type");

            // 生成客户端ID
            String clientId = "client-" + System.currentTimeMillis();

            // 构建协议特定属性
            Map<String, Object> protocolAttributes = new HashMap<>();
            protocolAttributes.put("method", method);
            protocolAttributes.put("uri", uri);
            protocolAttributes.put("version", nettyRequest.protocolVersion());
            protocolAttributes.put("queryParameters", queryParams);
            protocolAttributes.put("pathParameters", new HashMap<String, String>());

            return new RequestEntity.Builder<String>()
                    .protocol("HTTP")
                    .path(path)
                    .headers(headers)
                    .body(body)
                    .contentType(contentType)
                    .clientId(clientId)
                    .timestamp(System.currentTimeMillis())
                    .protocolAttributes(protocolAttributes)
                    .build();
        } catch (Exception e) {
            log.error("Failed to convert FullHttpRequest to RequestEntity: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to convert FullHttpRequest to RequestEntity", e);
        }
    }

    /**
     * 从URI中提取路径
     */
    @NotNull
    private String extractPathFromUri(@NotNull String uri) {
        int queryIndex = uri.indexOf('?');
        return queryIndex >= 0 ? uri.substring(0, queryIndex) : uri;
    }

    /**
     * 将ResponseEntity转换回Netty的FullHttpResponse
     */
    @NotNull
    private FullHttpResponse convertToNettyResponse(@NotNull ResponseEntity<String> response) {
        try {
            io.netty.handler.codec.http.HttpResponseStatus status =
                io.netty.handler.codec.http.HttpResponseStatus.valueOf(response.getStatusCode());

            FullHttpResponse nettyResponse =
                new io.netty.handler.codec.http.DefaultFullHttpResponse(
                    io.netty.handler.codec.http.HttpVersion.HTTP_1_1,
                    status
                );

            // 设置响应头部
            if (response.getContentType() != null) {
                nettyResponse.headers().set(io.netty.handler.codec.http.HttpHeaderNames.CONTENT_TYPE, response.getContentType());
            }

            // 设置响应体
            String body = response.getBody();
            if (body != null && !body.isEmpty()) {
                byte[] bodyBytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                nettyResponse.content().writeBytes(bodyBytes);
            }

            // 设置内容长度头部
            nettyResponse.headers().set(io.netty.handler.codec.http.HttpHeaderNames.CONTENT_LENGTH,
                nettyResponse.content().readableBytes());

            // 设置其他响应头部
            if (response.getHeaders() != null) {
                for (java.util.Map.Entry<String, String> entry : response.getHeaders().entrySet()) {
                    nettyResponse.headers().set(entry.getKey(), entry.getValue());
                }
            }

            return nettyResponse;

        } catch (Exception e) {
            log.error("Failed to convert ResponseEntity to Netty FullHttpResponse: {}", e.getMessage(), e);
            // 返回错误响应
            io.netty.handler.codec.http.FullHttpResponse errorResponse =
                new io.netty.handler.codec.http.DefaultFullHttpResponse(
                    io.netty.handler.codec.http.HttpVersion.HTTP_1_1,
                    io.netty.handler.codec.http.HttpResponseStatus.INTERNAL_SERVER_ERROR
                );
            errorResponse.content().writeBytes("Internal Server Error".getBytes());
            errorResponse.headers().set(io.netty.handler.codec.http.HttpHeaderNames.CONTENT_LENGTH, 
                errorResponse.content().readableBytes());
            return errorResponse;
        }
    }

    /**
     * 处理错误
     */
    private void handleError(@NotNull NetworkMessageEvent event, @NotNull Exception error) {
        log.error("🔴 Error handling HTTP message: {}", event.getEventId(), error);

        try {
            ChannelHandlerContext ctx = event.getChannelContext();
            if (ctx == null || !ctx.channel().isActive()) {
                return;
            }

            RequestEntity<String> request = null;
            Object message = event.getMessage();
            if (message instanceof FullHttpRequest nettyRequest) {
                request = convertToRequestEntity(nettyRequest);
            } else {
                request = new RequestEntity.Builder<String>().protocol("HTTP").path("/").build();
            }

            ResponseEntity<String> errorEntity = responseEnvelopeSupport.handleException(request, error);
            FullHttpResponse nettyResponse = convertToNettyResponse(errorEntity);
            ctx.writeAndFlush(nettyResponse);
            log.debug("HTTP error response sent to client: {}", ctx.channel().remoteAddress());
        } catch (Exception e) {
            log.error("❌ Failed to send error response to HTTP client", e);
        }
    }
}
