package com.dtc.core.network.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.web.exception.ApiException;
import com.dtc.core.web.i18n.I18nMessageHandler;
import com.dtc.core.web.response.BusinessCode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * GlobalExceptionHandler 单元测试
 */
class GlobalExceptionHandlerTest {
    
    @Mock
    private I18nMessageHandler i18nHandler;
    
    private GlobalExceptionHandler handler;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        handler = new GlobalExceptionHandler();
        // 使用反射设置 i18nHandler
        try {
            java.lang.reflect.Field field = GlobalExceptionHandler.class.getDeclaredField("i18nHandler");
            field.setAccessible(true);
            field.set(handler, i18nHandler);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
    
    @Test
    void testHandleApiException_WithI18nHandler() {
        // 准备测试数据
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND, 404);
        RequestEntity<?> request = createRequest("HTTP", "zh-CN");
        
        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
            .statusCode(404)
            .businessCode(BusinessCode.NOT_FOUND.getCode())
            .message("资源未找到")
            .build();
        
        when(i18nHandler.processException(ex, Locale.SIMPLIFIED_CHINESE))
            .thenReturn(processedEntity);
        
        // 执行测试
        ResponseEntity<Object> result = handler.handleApiException(ex, request);
        
        // 验证
        assertNotNull(result);
        assertEquals(404, result.getStatusCode());
        assertEquals(BusinessCode.NOT_FOUND.getCode(), result.getBusinessCode());
        assertEquals("资源未找到", result.getMessage());
        assertEquals("HTTP", result.getProtocol());
        assertEquals("application/json", result.getContentType());
        
        verify(i18nHandler).processException(ex, Locale.SIMPLIFIED_CHINESE);
    }
    
    @Test
    void testHandleApiException_WithoutI18nHandler() {
        // 准备测试数据
        ApiException ex = new ApiException(BusinessCode.INVALID_PARAMETER, 400);
        RequestEntity<?> request = createRequest("HTTP", "en-US");
        
        // 设置 i18nHandler 为 null
        try {
            java.lang.reflect.Field field = GlobalExceptionHandler.class.getDeclaredField("i18nHandler");
            field.setAccessible(true);
            field.set(handler, null);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        
        // 执行测试
        ResponseEntity<Object> result = handler.handleApiException(ex, request);
        
        // 验证
        assertNotNull(result);
        assertEquals(400, result.getStatusCode());
        assertEquals(BusinessCode.INVALID_PARAMETER.getCode(), result.getBusinessCode());
        assertEquals(BusinessCode.INVALID_PARAMETER.getMessageKey(), result.getMessage());
        assertEquals("HTTP", result.getProtocol());
        assertEquals("application/json", result.getContentType());
    }
    
    @Test
    void testHandleApiException_WithErrorDetails() {
        // 准备测试数据
        ApiException ex = new ApiException(BusinessCode.VALIDATION_ERROR, 400);
        ex.addError("FIELD_REQUIRED", "name字段是必需的");
        ex.addError("FIELD_INVALID", "email格式不正确");
        
        RequestEntity<?> request = createRequest("HTTP", "zh-CN");
        
        List<ResponseEntity.ErrorDetail> errorDetails = new ArrayList<>();
        errorDetails.add(new ResponseEntity.ErrorDetail("FIELD_REQUIRED", "name字段是必需的", null));
        errorDetails.add(new ResponseEntity.ErrorDetail("FIELD_INVALID", "email格式不正确", null));
        
        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
            .statusCode(400)
            .businessCode(BusinessCode.VALIDATION_ERROR.getCode())
            .message("验证失败")
            .errors(errorDetails)
            .build();
        
        when(i18nHandler.processException(ex, Locale.SIMPLIFIED_CHINESE))
            .thenReturn(processedEntity);
        
        // 执行测试
        ResponseEntity<Object> result = handler.handleApiException(ex, request);
        
        // 验证
        assertNotNull(result);
        assertEquals(400, result.getStatusCode());
        assertNotNull(result.getErrors());
        assertEquals(2, result.getErrors().size());
    }
    
    @Test
    void testHandleApiException_WithoutRequest() {
        // 准备测试数据
        ApiException ex = new ApiException(BusinessCode.INTERNAL_ERROR, 500);
        
        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
            .statusCode(500)
            .businessCode(BusinessCode.INTERNAL_ERROR.getCode())
            .message("内部服务器错误")
            .build();
        
        when(i18nHandler.processException(ex, Locale.getDefault()))
            .thenReturn(processedEntity);
        
        // 执行测试
        ResponseEntity<Object> result = handler.handleApiException(ex, null);
        
        // 验证
        assertNotNull(result);
        assertEquals(500, result.getStatusCode());
        assertEquals("UNKNOWN", result.getProtocol());
    }
    
    @Test
    void testHandleGeneric_WithApiException() {
        // 准备测试数据
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND, 404);
        RequestEntity<?> request = createRequest("HTTP", "en-US");
        
        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
            .statusCode(404)
            .businessCode(BusinessCode.NOT_FOUND.getCode())
            .message("Not Found")
            .protocol("HTTP")
            .contentType("application/json")
            .build();
        
        when(i18nHandler.processException(ex, Locale.US))
            .thenReturn(processedEntity);
        
        // 执行测试
        ResponseEntity<Object> result = handler.handleGeneric(ex, request);
        
        // 验证
        assertNotNull(result);
        assertEquals(404, result.getStatusCode());
        assertEquals(BusinessCode.NOT_FOUND.getCode(), result.getBusinessCode());
    }
    
    @Test
    void testHandleGeneric_WithGenericException() {
        // 准备测试数据
        RuntimeException ex = new RuntimeException("Test exception");
        RequestEntity<?> request = createRequest("HTTP", "en-US");
        
        ApiException apiException = new ApiException(BusinessCode.INTERNAL_ERROR, ex);
        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
            .statusCode(500)
            .businessCode(BusinessCode.INTERNAL_ERROR.getCode())
            .message("Internal Server Error")
            .protocol("HTTP")
            .contentType("application/json")
            .build();
        
        when(i18nHandler.processException(
            org.mockito.ArgumentMatchers.any(ApiException.class),
            org.mockito.ArgumentMatchers.eq(Locale.US)))
            .thenReturn(processedEntity);
        
        // 执行测试
        ResponseEntity<Object> result = handler.handleGeneric(ex, request);
        
        // 验证
        assertNotNull(result);
        assertEquals(500, result.getStatusCode());
        assertEquals(BusinessCode.INTERNAL_ERROR.getCode(), result.getBusinessCode());
    }
    
    @Test
    void testHandleGeneric_WithoutRequest() {
        // 准备测试数据
        IllegalArgumentException ex = new IllegalArgumentException("Invalid argument");
        
        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
            .statusCode(500)
            .businessCode(BusinessCode.INTERNAL_ERROR.getCode())
            .message("Internal Server Error")
            .build();
        
        when(i18nHandler.processException(
            org.mockito.ArgumentMatchers.any(ApiException.class),
            org.mockito.ArgumentMatchers.eq(Locale.getDefault())))
            .thenReturn(processedEntity);
        
        // 执行测试
        ResponseEntity<Object> result = handler.handleGeneric(ex, null);
        
        // 验证
        assertNotNull(result);
        assertEquals(500, result.getStatusCode());
        assertEquals("UNKNOWN", result.getProtocol());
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
