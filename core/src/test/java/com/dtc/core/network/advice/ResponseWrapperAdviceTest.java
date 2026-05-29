package com.dtc.core.network.advice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.i18n.I18nMessageHandler;
import org.aopalliance.intercept.MethodInvocation;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * ResponseWrapperAdvice 单元测试
 */
class ResponseWrapperAdviceTest {
    
    @Mock
    private I18nMessageHandler i18nHandler;
    
    @Mock
    private MethodInvocation invocation;
    
    private ResponseWrapperAdvice advice;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        advice = new ResponseWrapperAdvice();
        // 使用反射设置 i18nHandler
        try {
            java.lang.reflect.Field field = ResponseWrapperAdvice.class.getDeclaredField("i18nHandler");
            field.setAccessible(true);
            field.set(advice, i18nHandler);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
    
    @Test
    void testInvoke_WithResponseEntity() throws Throwable {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .body("test data")
            .build();
        
        RequestEntity<?> request = createRequest("HTTP", "zh-CN");
        
        ResponseEntity<String> processedEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("操作成功")
            .body("test data")
            .build();
        
        when(invocation.proceed()).thenReturn(responseEntity);
        when(invocation.getArguments()).thenReturn(new Object[]{request});
        when(i18nHandler.processResponseEntity(eq(responseEntity), any(Locale.class)))
            .thenReturn(processedEntity);
        
        // 执行测试
        Object result = advice.invoke(invocation);
        
        // 验证
        assertNotNull(result);
        assertTrue(result instanceof ResponseEntity);
        ResponseEntity<?> resultEntity = (ResponseEntity<?>) result;
        assertEquals("操作成功", resultEntity.getMessage());
        
        verify(i18nHandler).processResponseEntity(eq(responseEntity), any(Locale.class));
    }
    
    @Test
    void testInvoke_WithResponseEntity_WithoutI18nHandler() throws Throwable {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .build();
        
        RequestEntity<?> request = createRequest("HTTP", "zh-CN");
        
        // 设置 i18nHandler 为 null
        try {
            java.lang.reflect.Field field = ResponseWrapperAdvice.class.getDeclaredField("i18nHandler");
            field.setAccessible(true);
            field.set(advice, null);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        
        when(invocation.proceed()).thenReturn(responseEntity);
        when(invocation.getArguments()).thenReturn(new Object[]{request});
        
        // 执行测试
        Object result = advice.invoke(invocation);
        
        // 验证（应该直接返回原响应实体）
        assertNotNull(result);
        assertTrue(result instanceof ResponseEntity);
        ResponseEntity<?> resultEntity = (ResponseEntity<?>) result;
        assertEquals("SUCCESS", resultEntity.getMessage());
    }
    
    @Test
    void testInvoke_WithResponseEntity_WithoutRequest() throws Throwable {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .build();
        
        when(invocation.proceed()).thenReturn(responseEntity);
        when(invocation.getArguments()).thenReturn(new Object[]{});
        
        // 执行测试
        Object result = advice.invoke(invocation);
        
        // 验证（没有请求，应该直接返回原响应实体）
        assertNotNull(result);
        assertTrue(result instanceof ResponseEntity);
        ResponseEntity<?> resultEntity = (ResponseEntity<?>) result;
        assertEquals("SUCCESS", resultEntity.getMessage());
    }
    
    @Test
    void testInvoke_WithPlainObject() throws Throwable {
        // 准备测试数据
        String plainObject = "test data";
        RequestEntity<?> request = createRequest("HTTP", "en-US");
        
        when(invocation.proceed()).thenReturn(plainObject);
        when(invocation.getArguments()).thenReturn(new Object[]{request});
        
        // 执行测试
        Object result = advice.invoke(invocation);
        
        // 验证（应该包装为 ResponseEntity）
        assertNotNull(result);
        assertTrue(result instanceof ResponseEntity);
        ResponseEntity<?> resultEntity = (ResponseEntity<?>) result;
        assertEquals(200, resultEntity.getStatusCode());
        assertEquals(200, resultEntity.getBusinessCode());
        assertEquals("test data", resultEntity.getBody());
        assertEquals("HTTP", resultEntity.getProtocol());
        assertEquals("application/json", resultEntity.getContentType());
    }
    
    @Test
    void testInvoke_WithNull() throws Throwable {
        // 准备测试数据
        RequestEntity<?> request = createRequest("HTTP", "en-US");
        
        when(invocation.proceed()).thenReturn(null);
        when(invocation.getArguments()).thenReturn(new Object[]{request});
        
        // 执行测试
        Object result = advice.invoke(invocation);
        
        // 验证（null 应该包装为 ResponseEntity）
        assertNotNull(result);
        assertTrue(result instanceof ResponseEntity);
        ResponseEntity<?> resultEntity = (ResponseEntity<?>) result;
        assertEquals(200, resultEntity.getStatusCode());
        assertNull(resultEntity.getBody());
    }
    
    @Test
    void testInvoke_WithPlainObject_WithoutRequest() throws Throwable {
        // 准备测试数据
        String plainObject = "test data";
        
        when(invocation.proceed()).thenReturn(plainObject);
        when(invocation.getArguments()).thenReturn(new Object[]{});
        
        // 执行测试
        Object result = advice.invoke(invocation);
        
        // 验证
        assertNotNull(result);
        assertTrue(result instanceof ResponseEntity);
        ResponseEntity<?> resultEntity = (ResponseEntity<?>) result;
        assertEquals("UNKNOWN", resultEntity.getProtocol());
    }
    
    /**
     * 创建测试请求
     */
    private RequestEntity<?> createRequest(String protocol, String acceptLanguage) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Accept-Language", acceptLanguage);
        
        return new RequestEntity.Builder<>()
            .protocol(protocol)
            .headers(headers)
            .build();
    }
}
