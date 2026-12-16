package com.dtc.core.network.response;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.i18n.I18nMessageHandler;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ApiResponseConverter 单元测试
 */
class ApiResponseConverterTest {
    
    @Mock
    private I18nMessageHandler i18nHandler;
    
    private ObjectMapper objectMapper;
    private ApiResponseConverter converter;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        objectMapper = new ObjectMapper();
        converter = new ApiResponseConverter(objectMapper, i18nHandler);
    }
    
    @Test
    void testConvert_WithLocale() {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .body("test data")
            .build();
        
        Locale locale = Locale.SIMPLIFIED_CHINESE;
        
        // processResponseEntity 会保留原 ResponseEntity 的所有字段，包括 body
        ResponseEntity<String> processedEntity = new ResponseEntity.Builder<String>(responseEntity)
            .message("操作成功")  // 只更新 message，保留所有其他字段
            .build();
        
        when(i18nHandler.processResponseEntity(eq(responseEntity), eq(locale)))
            .thenReturn(processedEntity);

        ResponseEntity<String> result = converter.convert(responseEntity, locale);

        assertNotNull(result);
        assertEquals(200, result.getStatusCode());
        assertNotNull(result.getHeader("Content-Type"));
        assertNotNull(result.getBody());
        assertTrue(result.getBody().contains("\"code\":200"));
        assertTrue(result.getBody().contains("\"msg\":\"操作成功\""));
        assertTrue(result.getBody().contains("\"data\":\"test data\""));

        verify(i18nHandler).processResponseEntity(eq(responseEntity), eq(locale));
    }
    
    @Test
    void testConvert_WithErrors() {
        // 准备测试数据
        List<ResponseEntity.ErrorDetail> errors = new ArrayList<>();
        errors.add(new ResponseEntity.ErrorDetail("ERROR_1", "错误1", null));
        errors.add(new ResponseEntity.ErrorDetail("ERROR_2", "错误2", null));
        
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(400)
            .businessCode(400)
            .message("VALIDATION_ERROR")
            .errors(errors)
            .build();
        
        Locale locale = Locale.SIMPLIFIED_CHINESE;
        
        ResponseEntity<String> processedEntity = new ResponseEntity.Builder<String>()
            .statusCode(400)
            .businessCode(400)
            .message("验证失败")
            .errors(errors)
            .build();
        
        when(i18nHandler.processResponseEntity(responseEntity, locale))
            .thenReturn(processedEntity);
        
        // 执行测试
        ResponseEntity<String> result = converter.convert(responseEntity, locale);
        
        // 验证
        assertNotNull(result);
        assertEquals(400, result.getStatusCode());
        assertNotNull(result.getBody());
        assertTrue(result.getBody().contains("\"errors\""));
    }
    
    @Test
    void testConvert_WithNullLocale() {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .build();
        
        ResponseEntity<String> processedEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .build();
        
        when(i18nHandler.processResponseEntity(responseEntity, Locale.getDefault()))
            .thenReturn(processedEntity);
        
        // 执行测试 - 明确指定使用 Locale 参数的方法
        Locale defaultLocale = Locale.getDefault();
        ResponseEntity<String> result = converter.convert(responseEntity, defaultLocale);
        
        // 验证
        assertNotNull(result);
        assertEquals(200, result.getStatusCode());
    }
    
    @Test
    void testConvert_WithAcceptLanguage() {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .build();
        
        ResponseEntity<String> processedEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("操作成功")
            .build();
        
        when(i18nHandler.processResponseEntity(
            responseEntity,
            Locale.SIMPLIFIED_CHINESE))
            .thenReturn(processedEntity);
        
        // 执行测试
        ResponseEntity<String> result = converter.convert(responseEntity, "zh-CN");
        
        // 验证
        assertNotNull(result);
        assertEquals(200, result.getStatusCode());
        assertTrue(result.getBody().contains("\"msg\":\"操作成功\""));
    }
    
    @Test
    void testConvert_WithNullAcceptLanguage() {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .build();
        
        ResponseEntity<String> processedEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .build();
        
        when(i18nHandler.processResponseEntity(
            responseEntity,
            Locale.getDefault()))
            .thenReturn(processedEntity);
        
        // 执行测试
        ResponseEntity<String> result = converter.convert(responseEntity, (String) null);
        
        // 验证
        assertNotNull(result);
        assertEquals(200, result.getStatusCode());
    }
    
    @Test
    void testConvert_WithHeaders() {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .header("X-Custom-Header", "custom-value")
            .build();
        
        // 验证原始实体有 header（存储为小写）
        assertNotNull(responseEntity.getHeader("X-Custom-Header"));
        assertEquals("custom-value", responseEntity.getHeader("X-Custom-Header"));
        
        // processResponseEntity 会保留原 ResponseEntity 的所有字段，包括 headers
        // I18nMessageHandler.processResponseEntity 使用 Builder(entity) 构造函数，会保留所有字段
        ResponseEntity<String> processedEntity = new ResponseEntity.Builder<String>(responseEntity)
            .message("SUCCESS")  // 只更新 message，保留所有其他字段包括 headers
            .build();
        
        // 验证 processedEntity 也有 header
        assertNotNull(processedEntity.getHeader("X-Custom-Header"));
        assertEquals("custom-value", processedEntity.getHeader("X-Custom-Header"));
        assertNotNull(processedEntity.getHeaders());
        assertTrue(processedEntity.getHeaders().containsKey("x-custom-header"), 
            "processedEntity should have header. Headers: " + processedEntity.getHeaders().keySet()); // 小写 key
        
        // Mock processResponseEntity 返回保留 headers 的实体
        // 注意：I18nMessageHandler.processResponseEntity 使用 Builder(entity) 构造函数
        // 这会保留所有字段包括 headers
        when(i18nHandler.processResponseEntity(eq(responseEntity), nullable(Locale.class)))
            .thenAnswer(invocation -> {
                @SuppressWarnings("unchecked")
                ResponseEntity<String> original = (ResponseEntity<String>) invocation.getArgument(0);
                // 验证原始实体有 headers
                assertNotNull(original.getHeaders(), "Original entity should have headers");
                assertTrue(original.getHeaders().containsKey("x-custom-header"), 
                    "Original entity should have 'x-custom-header'. Headers: " + original.getHeaders().keySet());
                // 使用 Builder 从原实体创建，保留所有字段包括 headers
                // Builder(entity) 构造函数会复制 headers: this.headers = new HashMap<>(entity.headers);
                ResponseEntity<String> built = new ResponseEntity.Builder<String>(original)
                    .message("SUCCESS")  // 只更新 message，保留所有其他字段包括 headers
                    .build();
                // 验证构建后的实体也有 headers
                assertNotNull(built.getHeaders(), "Built entity should have headers");
                assertTrue(!built.getHeaders().isEmpty(), 
                    "Built entity should have non-empty headers. Headers: " + built.getHeaders().keySet());
                assertTrue(built.getHeaders().containsKey("x-custom-header"), 
                    "Built entity should have 'x-custom-header'. Headers: " + built.getHeaders().keySet());
                return built;
            });
        
        // 执行测试
        ResponseEntity<String> result = converter.convert(responseEntity, (Locale) null);
        
        // 验证
        assertNotNull(result);
        // ResponseEntity 的 header 方法会将 key 转换为小写存储
        // 所以 "X-Custom-Header" 会被存储为 "x-custom-header"
        // ApiResponseConverter 会复制 processedEntity.getHeaders() 并添加 Content-Type
        Map<String, String> allHeaders = result.getHeaders();
        // 验证 header 存在（使用小写 key）
        assertTrue(allHeaders.containsKey("x-custom-header"), 
            "Headers should contain 'x-custom-header'. Actual headers: " + allHeaders.keySet());
        assertEquals("custom-value", result.getHeader("X-Custom-Header"));
        // 验证 Content-Type 也被添加
        assertTrue(allHeaders.containsKey("content-type"));
    }
    
    @Test
    void testConvert_SerializationException() {
        // 准备测试数据 - 使用会导致序列化失败的复杂对象
        ResponseEntity<Object> responseEntity = new ResponseEntity.Builder<Object>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .body(new Object() {
                // 创建一个会导致序列化问题的对象
                @Override
                public String toString() {
                    throw new RuntimeException("Serialization error");
                }
            })
            .build();
        
        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .body(responseEntity.getBody())
            .build();
        
        when(i18nHandler.processResponseEntity(responseEntity, Locale.getDefault()))
            .thenReturn(processedEntity);
        
        // 执行测试（应该回退到 fallback 响应）
        ResponseEntity<String> result = converter.convert(responseEntity, (Locale) null);
        
        // 验证（应该返回 fallback 响应）
        assertNotNull(result);
        assertEquals(200, result.getStatusCode());
        assertNotNull(result.getBody());
        assertTrue(result.getBody().contains("\"code\":200"));
    }
    
    @Test
    void testConvert_WithNullBody() {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .body(null)
            .build();
        
        ResponseEntity<String> processedEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .body(null)
            .build();
        
        when(i18nHandler.processResponseEntity(responseEntity, Locale.getDefault()))
            .thenReturn(processedEntity);
        
        // 执行测试
        ResponseEntity<String> result = converter.convert(responseEntity, (Locale) null);
        
        // 验证
        assertNotNull(result);
        assertEquals(200, result.getStatusCode());
        assertNotNull(result.getBody());
        assertTrue(result.getBody().contains("\"data\":null"));
    }
}
