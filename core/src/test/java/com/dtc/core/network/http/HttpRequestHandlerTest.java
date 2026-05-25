package com.dtc.core.network.http;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.mockito.MockitoAnnotations;

import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.http.middleware.HttpMiddleware;
import com.dtc.core.network.http.route.HttpRoute;
import com.dtc.core.network.http.route.HttpRouteHandler;
import com.dtc.core.network.response.ResponseEnvelopeSupport;
import com.dtc.core.web.filter.FilterRegistry;
import com.dtc.core.web.interceptor.HandlerInterceptorRegistry;

/**
 * HTTP请求处理器测试
 */
@DisplayName("HTTP请求处理器测试")
public class HttpRequestHandlerTest {

    private HttpRouteManager routeManager;
    private HttpMiddlewareManager middlewareManager;
    private FilterRegistry filterRegistry;
    private HandlerInterceptorRegistry interceptorRegistry;
    private ResponseEnvelopeSupport responseEnvelopeSupport;
    private HttpRequestHandler requestHandler;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        routeManager = mock(HttpRouteManager.class);
        middlewareManager = mock(HttpMiddlewareManager.class);
        filterRegistry = mock(FilterRegistry.class);
        interceptorRegistry = mock(HandlerInterceptorRegistry.class);
        responseEnvelopeSupport = mock(ResponseEnvelopeSupport.class);
        when(responseEnvelopeSupport.finalize(any(), any())).thenAnswer(inv -> inv.getArgument(1));
        
        requestHandler = new HttpRequestHandler(
            routeManager,
            middlewareManager,
            filterRegistry,
            interceptorRegistry,
            responseEnvelopeSupport
        );
    }

    @Test
    @DisplayName("测试处理请求-找到路由")
    void testHandleRequest_WithRoute() {
        // 准备测试数据
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        protocolAttributes.put("queryParameters", new HashMap<String, String>());
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(new HashMap<>())
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();

        // Mock路由
        HttpRoute route = mock(HttpRoute.class);
        HttpRouteHandler handler = mock(HttpRouteHandler.class);
        when(route.getHandler()).thenReturn(handler);
        when(routeManager.findRoute("GET", "/test")).thenReturn(route);
        when(route.extractPathParameters("/test")).thenReturn(new HashMap<>());

        // Mock中间件
        List<HttpMiddleware> middlewares = new ArrayList<>();
        when(middlewareManager.getMiddlewares()).thenReturn(middlewares);

        // Mock拦截器
        try {
            when(interceptorRegistry.applyPreHandle(any(), any(), any())).thenReturn(true);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        // Mock处理器响应
        Map<String, Object> responseProtocolAttributes = new HashMap<>();
        responseProtocolAttributes.put("statusCode", 200);
        responseProtocolAttributes.put("statusMessage", "OK");
        
        ResponseEntity<String> handlerResponse = new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(200)
                .statusMessage("OK")
                .businessCode(200)
                .message("OK")
                .headers(new HashMap<>())
                .body("test response")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(responseProtocolAttributes)
                .build();
        
        when(handler.handle(any())).thenReturn(handlerResponse);

        // 执行测试
        ResponseEntity<String> response = requestHandler.handleRequest(request);

        // 验证
        assertNotNull(response);
        assertEquals(200, response.getStatusCode());
    }

    @Test
    @DisplayName("测试处理请求-未找到路由")
    void testHandleRequest_NoRoute() {
        // 准备测试数据
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        protocolAttributes.put("queryParameters", new HashMap<String, String>());
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/notfound")
                .headers(new HashMap<>())
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();

        // Mock未找到路由
        when(routeManager.findRoute("GET", "/notfound")).thenReturn(null);

        // Mock中间件
        List<HttpMiddleware> middlewares = new ArrayList<>();
        when(middlewareManager.getMiddlewares()).thenReturn(middlewares);

        // 执行测试
        ResponseEntity<String> response = requestHandler.handleRequest(request);

        // 验证
        assertNotNull(response);
        assertEquals(404, response.getStatusCode());
    }
}
