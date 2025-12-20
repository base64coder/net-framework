package com.dtc.core.web.exception;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.mockito.MockitoAnnotations;

import com.dtc.annotations.web.ControllerAdvice;
import com.dtc.annotations.web.ExceptionHandler;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.web.BeanProvider;

/**
 * 异常处理解析器测试
 */
class ExceptionHandlerResolverTest {
    
    @Mock
    private BeanProvider beanProvider;
    
    private ExceptionHandlerResolver resolver;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        resolver = new ExceptionHandlerResolver(beanProvider);
    }
    
    @Test
    void testResolveException_WithHandler() {
        // 准备测试数据
        TestExceptionHandler handler = new TestExceptionHandler();
        Map<String, Object> beans = new HashMap<>();
        beans.put("testHandler", handler);
        
        when(beanProvider.getAllBeans()).thenReturn(beans);
        
        // 初始化
        resolver.initialize();
        
        // 创建测试请求
        RequestEntity<?> request = mock(RequestEntity.class);
        when(request.getPath()).thenReturn("/test");
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        when(request.getProtocolAttribute("method")).thenReturn("GET");
        
        // 测试异常处理
        IllegalArgumentException exception = new IllegalArgumentException("Test exception");
        ResponseEntity<String> response = resolver.resolveException(request, exception);
        
        // 验证
        assertNotNull(response);
        assertEquals(400, response.getStatusCode());
        assertTrue(response.getBody().contains("Test exception"));
    }
    
    @Test
    void testResolveException_WithoutHandler() {
        // 准备测试数据
        Map<String, Object> beans = new HashMap<>();
        when(beanProvider.getAllBeans()).thenReturn(beans);
        
        // 初始化
        resolver.initialize();
        
        // 创建测试请求
        RequestEntity<?> request = mock(RequestEntity.class);
        when(request.getPath()).thenReturn("/test");
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        when(request.getProtocolAttribute("method")).thenReturn("GET");
        
        // 测试异常处理（没有处理器，应该使用默认处理）
        RuntimeException exception = new RuntimeException("Test exception");
        ResponseEntity<String> response = resolver.resolveException(request, exception);
        
        // 验证
        assertNotNull(response);
        assertEquals(500, response.getStatusCode());
        assertTrue(response.getBody().contains("Test exception"));
    }
    
    /**
     * 测试异常处理器
     */
    @ControllerAdvice
    static class TestExceptionHandler {
        
        @ExceptionHandler(IllegalArgumentException.class)
        public ResponseEntity<String> handleIllegalArgument(IllegalArgumentException ex, RequestEntity<?> request) {
            Map<String, Object> protocolAttributes = new HashMap<>();
            protocolAttributes.put("statusCode", 400);
            protocolAttributes.put("statusMessage", "Bad Request");
            return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(400)
                .statusMessage("Bad Request")
                .businessCode(400)
                .message(ex.getMessage())
                .body("{\"error\":\"" + ex.getMessage() + "\"}")
                .contentType("application/json; charset=utf-8")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        }
    }
}
