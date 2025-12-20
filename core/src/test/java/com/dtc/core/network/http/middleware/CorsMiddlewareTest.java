package com.dtc.core.network.http.middleware;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.mockito.MockitoAnnotations;

import com.dtc.core.bootstrap.config.HttpServiceConfiguration;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;

/**
 * CORS中间件测试
 */
@DisplayName("CORS中间件测试")
public class CorsMiddlewareTest {

    private HttpServiceConfiguration httpConfig;
    private CorsMiddleware corsMiddleware;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        httpConfig = mock(HttpServiceConfiguration.class);
        corsMiddleware = new CorsMiddleware(httpConfig);
    }

    @Test
    @DisplayName("测试CORS未启用时返回null")
    void testCorsDisabled() {
        when(httpConfig.isCorsEnabled()).thenReturn(false);

        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(new HashMap<>())
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();

        ResponseEntity<String> response = corsMiddleware.beforeRequest(request);
        assertNull(response);
    }

    @Test
    @DisplayName("测试OPTIONS预检请求")
    void testPreflightRequest() {
        when(httpConfig.isCorsEnabled()).thenReturn(true);
        when(httpConfig.getCorsOrigins()).thenReturn("*");
        when(httpConfig.getCorsMethods()).thenReturn("GET, POST, PUT, DELETE, OPTIONS");
        when(httpConfig.getCorsHeaders()).thenReturn("Content-Type, Authorization");

        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "OPTIONS");
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(new HashMap<>())
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();

        ResponseEntity<String> response = corsMiddleware.beforeRequest(request);
        assertNotNull(response);
        assertEquals(200, response.getStatusCode());
        assertNotNull(response.getHeaders().get("access-control-allow-origin"));
        assertNotNull(response.getHeaders().get("access-control-allow-methods"));
    }

    @Test
    @DisplayName("测试添加CORS响应头")
    void testAddCorsHeaders() {
        when(httpConfig.isCorsEnabled()).thenReturn(true);
        when(httpConfig.getCorsOrigins()).thenReturn("*");
        when(httpConfig.getCorsMethods()).thenReturn("GET, POST");
        when(httpConfig.getCorsHeaders()).thenReturn("Content-Type");

        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(new HashMap<>())
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();

        Map<String, Object> responseProtocolAttributes = new HashMap<>();
        responseProtocolAttributes.put("statusCode", 200);
        responseProtocolAttributes.put("statusMessage", "OK");
        
        ResponseEntity<String> originalResponse = new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(200)
                .statusMessage("OK")
                .businessCode(200)
                .message("OK")
                .headers(new HashMap<>())
                .body("test")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(responseProtocolAttributes)
                .build();

        ResponseEntity<String> response = corsMiddleware.afterRequest(request, originalResponse);
        assertNotNull(response);
        assertNotNull(response.getHeaders().get("access-control-allow-origin"));
        assertNotNull(response.getHeaders().get("access-control-allow-methods"));
    }
}
